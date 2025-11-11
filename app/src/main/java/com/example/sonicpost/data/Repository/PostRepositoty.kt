package com.example.sonicpost.data.Repository

import android.util.Log
import com.example.sonicpost.data.data.Post
import com.example.sonicpost.data.model.*
import com.google.android.gms.tasks.Tasks
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class PostFeedResult(
    val posts: List<Post>,
    val lastVisibleSnapshot: QuerySnapshot?
)
class PostRepository {

    private val firestoreDb = FirebaseManager.firestoreDb
    private val realtimeDb = FirebaseManager.realtimeDb

    // --- FIRESTORE COLLECTIONS (Dữ liệu tĩnh/ít thay đổi) ---
    private val songCol = FirebaseManager.getCollection(Song::class)
    private val artistCol = FirebaseManager.getCollection(Artist::class)
    private val userCol = FirebaseManager.getCollection(User::class)

    // --- REALTIME DATABASE REFERENCES (Dữ liệu tương tác thời gian thực) ---
    private val countersRef = realtimeDb.getReference("song_counters")
    private val likesRef = realtimeDb.getReference("likes_by_user")
    private val commentsRef = realtimeDb.getReference("comments")

    private val TAG = "PostRepository"

    // ========================================================================
    // 📖 READ và  TỔNG HỢP DỮ LIỆU (AGGREGATION)
    // ========================================================================

    /**
     * Lấy một bài Post đầy đủ dựa trên Song ID.
     * Kết hợp dữ liệu từ Song, Artist, User (Firestore) và Counters, Like Status (Realtime DB).
     */
    suspend fun getPost(songId: String, currentUserId: String? = null): Post? = coroutineScope {
        try {
            // 1. Tải dữ liệu song song để tối ưu tốc độ
            val songDeferred = async(Dispatchers.IO) {
                songCol.document(songId).get().await().toObject(Song::class.java)
            }
            val countersDeferred = async(Dispatchers.IO) { getSongCounter(songId) }
            val isLikedDeferred = async(Dispatchers.IO) {
                if (currentUserId != null) isSongLiked(currentUserId, songId) else false
            }

            val song = songDeferred.await() ?: return@coroutineScope null
            val counters = countersDeferred.await() ?: SongCounter()
            val isLiked = isLikedDeferred.await()

            // 2. Tải tiếp Artist và User nếu có
            val artist = if (song.artistId.isNotEmpty()) {
                artistCol.document(song.artistId).get().await().toObject(Artist::class.java)
            } else null

            val user = if (artist != null && artist.userId.isNotEmpty()) {
                userCol.document(artist.userId).get().await().toObject(User::class.java)
            } else null

            // 3. Tổng hợp thành đối tượng Post hoàn chỉnh
            combineToPost(song, artist, user, counters, isLiked)

        } catch (e: Exception) {
            Log.e(TAG, "Error getting post for song $songId: ${e.message}")
            null
        }
    }

    /**
     * Lấy danh sách Post (News Feed) với kỹ thuật Batch Fetching.
     */
    suspend fun getFeed(limit: Int = 20, startAfter: DocumentSnapshot? = null, currentUserId: String? = null): PostFeedResult = coroutineScope {
        try {
            // 1. Lấy danh sách bài hát mới nhất từ Firestore
            var query = songCol.orderBy("createAt", Query.Direction.DESCENDING)
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }
            val snapshot = query.limit(limit.toLong()).get().await()
            val songs = snapshot.toObjects(Song::class.java)

            if (songs.isEmpty()){ return@coroutineScope PostFeedResult(emptyList(), snapshot)}

            // 2. Chuẩn bị danh sách ID để tải hàng loạt
            val artistIds = songs.map { it.artistId }.filter { it.isNotEmpty() }.distinct()
            val songIds = songs.map { it.songId }

            // 3. Tải hàng loạt (Batch Fetch) song song
            val artistsDeferred = async(Dispatchers.IO) { fetchArtistsByIds(artistIds) }
            val countersDeferred = async(Dispatchers.IO) { fetchCountersByIds(songIds) }
            val likesDeferred = async(Dispatchers.IO) {
                if (currentUserId != null) fetchUserLikesForSongs(currentUserId, songIds) else emptyMap()
            }

            val artistsMap = artistsDeferred.await()
            val countersMap = countersDeferred.await()
            val likesMap = likesDeferred.await()

            // 4. Tải Users dựa trên danh sách Artists vừa lấy được
            val userIds = artistsMap.values.map { it.userId }.filter { it.isNotEmpty() }.distinct()
            val usersMap = fetchUsersByIds(userIds)

            // 5. Ghép dữ liệu (In-memory join)
            val posts = songs.map { song ->

                val artist = artistsMap[song.artistId]
                val user = artist?.let { usersMap[it.userId] }
                val counter = countersMap[song.songId] ?: SongCounter()
                val isLiked = likesMap[song.songId] ?: false
                combineToPost(song, artist, user, counter, isLiked)
            }
            PostFeedResult(posts, snapshot)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting feed: ${e.message}")
            PostFeedResult(emptyList(), null)
        }
    }

    // --- HELPER FUNCTIONS (PRIVATE) ---

    private fun combineToPost(song: Song, artist: Artist?, user: User?, counter: SongCounter, isLiked: Boolean): Post {
        return Post(
            id = song.songId,
            userId = artist?.userId ?: "",
            artistId = song.artistId,
            songId= song.songId,
            userName = user?.name ?: "Unknown User",
            userAvatar = user?.avatar,
            caption = song.text,
            imageUrl = song.photoUrl,
            musicUrl = song.fileUrl,
            musicTitle = song.title,
            artist = artist?.name ?: "Unknown Artist",
            duration = song.duration.toString(),
            createdAt = song.createAt,
            likes = counter.likesCount,
            comments = counter.commentsCount,
            isLiked = isLiked
        )
    }

    private suspend fun fetchArtistsByIds(ids: List<String>): Map<String, Artist> {
        if (ids.isEmpty()) return emptyMap()
        return try {
            // Firestore 'IN' query giới hạn 10 phần tử, cần chia nhỏ
            ids.chunked(10).map { chunk ->
                artistCol.whereIn(FieldPath.documentId(), chunk).get()
            }.let { tasks ->
                Tasks.whenAllSuccess<QuerySnapshot>(tasks).await()
            }.flatMap { it.toObjects(Artist::class.java) }
                .associateBy { it.artistId }
        } catch (e: Exception) {
            Log.e(TAG, "Error batch fetching artists", e)
            emptyMap()
        }
    }

    private suspend fun fetchUsersByIds(ids: List<String>): Map<String, User> {
        if (ids.isEmpty()) return emptyMap()
        return try {
            ids.chunked(10).map { chunk ->
                userCol.whereIn("uid", chunk).get()
            }.let { tasks ->
                Tasks.whenAllSuccess<QuerySnapshot>(tasks).await()
            }.flatMap { it.toObjects(User::class.java) }
                .associateBy { it.uid }
        } catch (e: Exception) {
            Log.e(TAG, "Error batch fetching users", e)
            emptyMap()
        }
    }

    private suspend fun fetchCountersByIds(songIds: List<String>): Map<String, SongCounter> = coroutineScope {
        // Realtime DB không có query 'IN' mạnh mẽ, tải song song từng item
        songIds.map { id -> id to async(Dispatchers.IO) { getSongCounter(id) } }
            .associate { it.first to (it.second.await() ?: SongCounter()) }
    }

    private suspend fun fetchUserLikesForSongs(userId: String, songIds: List<String>): Map<String, Boolean> {
        return try {
            // Tải toàn bộ node likes của user 1 lần cho nhanh
            val snapshot = likesRef.child(userId).get().await()
            val likedMap = snapshot.value as? Map<String, Boolean> ?: emptyMap()
            songIds.associateWith { likedMap[it] == true }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    // ========================================================================
    //  INTERACTIONS (REALTIME DATABASE)
    // ========================================================================

    // --- LIKES ---
    suspend fun isSongLiked(userId: String, songId: String): Boolean {
        return try {
            val snapshot = likesRef.child(userId).child(songId).get().await()
            snapshot.exists() && snapshot.value == true
        } catch (e: Exception) { false }
    }

    suspend fun likePost(userId: String, songId: String): Boolean {
        return try {
            likesRef.child(userId).child(songId).setValue(true).await()
            incrementCounter(songId, "likesCount", 1)
            true
        } catch (e: Exception) { false }
    }

    suspend fun unlikePost(userId: String, songId: String): Boolean {
        return try {
            likesRef.child(userId).child(songId).removeValue().await()
            incrementCounter(songId, "likesCount", -1)
            true
        } catch (e: Exception) { false }
    }

    // --- COMMENTS (REALTIME DATABASE) ---

    /**
     * Thêm một bình luận mới vào Realtime Database.
     */
    suspend fun addComment(postId: String, comment: Comment): Boolean {
        return try {
            // push() tạo ra một key unique có thứ tự thời gian
            commentsRef.child(postId).push().setValue(comment).await()
            // CẬP NHẬT: Tăng bộ đếm comment
            incrementCounter(postId, "commentsCount", 1)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error adding comment", e)
            false
        }
    }

    /**
     * Xóa một bình luận
     */
    suspend fun deleteComment(postId: String, commentId: String): Boolean {
        return try {
            commentsRef.child(postId).child(commentId).removeValue().await()
            // CẬP NHẬT: Giảm bộ đếm comment
            incrementCounter(postId, "commentsCount", -1)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting comment", e)
            false
        }
    }

    /**
     * Lấy Flow danh sách bình luận, tự động cập nhật khi có thay đổi.
     */
    fun getCommentsFlow(postId: String): Flow<List<Comment>> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val comments = mutableListOf<Comment>()
                for (childSnapshot in snapshot.children) {
                    childSnapshot.getValue(Comment::class.java)?.let { comment ->
                        comment.commentId = childSnapshot.key ?: "" // Gán ID từ key
                        comments.add(comment)
                    }
                }
                // đảo ngược danh sách
                comments.reverse()
                trySend(comments)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Error fetching comments flow", error.toException())
                close(error.toException())
            }
        }

        val query = commentsRef.child(postId)
        query.addValueEventListener(listener)

        awaitClose { query.removeEventListener(listener) }
    }

    // --- COUNTERS (PLAYS / LIKES / COMMENTS) ---

    private suspend fun getSongCounter(songId: String): SongCounter? {
        return try {
            countersRef.child(songId).get().await().getValue(SongCounter::class.java)
        } catch (e: Exception) { null }
    }

    /**
     * Tăng/giảm bộ đếm an toàn bằng Transaction.
     */
    private suspend fun incrementCounter(songId: String, field: String, value: Long) {
        try {
            countersRef.child(songId).runTransaction(object : com.google.firebase.database.Transaction.Handler {
                override fun doTransaction(currentData: com.google.firebase.database.MutableData): com.google.firebase.database.Transaction.Result {
                    // Giả định bạn có data class SongCounter(val likesCount: Long = 0L, val playsCount: Long = 0L, val commentsCount: Long = 0L)
                    val counter = currentData.getValue(SongCounter::class.java) ?: SongCounter()
                    when (field) {
                        "likesCount" -> currentData.value = counter.copy(likesCount = (counter.likesCount + value).coerceAtLeast(0L))
                        "playsCount" -> currentData.value = counter.copy(playsCount = (counter.playsCount + value).coerceAtLeast(0L))
                        // CẬP NHẬT: Kích hoạt bộ đếm comment
                        "commentsCount" -> currentData.value = counter.copy(commentsCount = (counter.commentsCount + value).coerceAtLeast(0L))
                    }
                    return com.google.firebase.database.Transaction.success(currentData)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, currentData: DataSnapshot?) {
                    if (error != null) Log.e(TAG, "Counter transaction failed", error.toException())
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error executing counter transaction", e)
        }
    }
}