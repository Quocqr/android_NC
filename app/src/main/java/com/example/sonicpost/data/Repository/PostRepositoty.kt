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

    private val songCol = FirebaseManager.getCollection(Song::class)
    private val artistCol = FirebaseManager.getCollection(Artist::class)
    private val userCol = FirebaseManager.getCollection(User::class)

    private val countersRef = realtimeDb.getReference("song_counters")
    private val likesRef = realtimeDb.getReference("likes_by_user")
    private val commentsRef = realtimeDb.getReference("comments")

    private val TAG = "PostRepository"

    // ========================================================================
    // 📖 READ và  TỔNG HỢP DỮ LIỆU
    // ========================================================================

    /**
     * Lấy một bài Post đầy đủ dựa trên Song ID.
     */
    suspend fun getPost(songId: String, currentUserId: String? = null): Post? = coroutineScope {
        try {
            val songDoc = songCol.document(songId).get().await()
            val song = songDoc.toObject(Song::class.java)?.apply {
                this.songId = songDoc.id // ⚡ Gán ID Firestore
            } ?: return@coroutineScope null

            val countersDeferred = async(Dispatchers.IO) { getSongCounter(song.songId) }
            val isLikedDeferred = async(Dispatchers.IO) {
                if (currentUserId != null) isSongLiked(currentUserId, song.songId) else false
            }

            val counters = countersDeferred.await() ?: SongCounter()
            val isLiked = isLikedDeferred.await()

            val artist = if (song.artistId.isNotEmpty()) {
                artistCol.document(song.artistId).get().await().toObject(Artist::class.java)
            } else null

            val user = if (artist != null && artist.userId.isNotEmpty()) {
                userCol.document(artist.userId).get().await().toObject(User::class.java)
            } else null

            combineToPost(song, artist, user, counters, isLiked)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting post for song $songId: ${e.message}")
            null
        }
    }

    /**
     * Lấy danh sách Post (News Feed)
     */
    suspend fun getFeed(
        limit: Int = 20,
        startAfter: DocumentSnapshot? = null,
        currentUserId: String? = null
    ): PostFeedResult = coroutineScope {
        try {
            var query = songCol.orderBy("createAt", Query.Direction.DESCENDING)
            if (startAfter != null) query = query.startAfter(startAfter)

            val snapshot = query.limit(limit.toLong()).get().await()
            if (snapshot.isEmpty) return@coroutineScope PostFeedResult(emptyList(), snapshot)

            val songs = snapshot.documents.mapNotNull { doc ->
                doc.toObject(Song::class.java)?.apply { songId = doc.id } // ⚡ Gán ID Firestore
            }

            val artistIds = songs.map { it.artistId }.filter { it.isNotEmpty() }.distinct()
            val songIds = songs.map { it.songId }

            val artistsDeferred = async { fetchArtistsByIds(artistIds) }
            val countersDeferred = async { fetchCountersByIds(songIds) }
            val likesDeferred = async {
                if (currentUserId != null) fetchUserLikesForSongs(currentUserId, songIds) else emptyMap()
            }

            val artistsMap = artistsDeferred.await()
            val countersMap = countersDeferred.await()
            val likesMap = likesDeferred.await()

            val userIds = artistsMap.values.map { it.userId }.filter { it.isNotEmpty() }.distinct()
            val usersMap = fetchUsersByIds(userIds)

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

    // --- HELPER FUNCTIONS ---

    private fun combineToPost(song: Song, artist: Artist?, user: User?, counter: SongCounter, isLiked: Boolean): Post {
        return Post(
            id = song.songId,
            userId = artist?.userId ?: "",
            artistId = song.artistId,
            songId = song.songId,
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
        songIds.map { id -> id to async { getSongCounter(id) } }
            .associate { it.first to (it.second.await() ?: SongCounter()) }
    }

    private suspend fun fetchUserLikesForSongs(userId: String, songIds: List<String>): Map<String, Boolean> {
        return try {
            val snapshot = likesRef.child(userId).get().await()
            val likedMap = snapshot.value as? Map<String, Boolean> ?: emptyMap()
            songIds.associateWith { likedMap[it] == true }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    // ========================================================================
    // INTERACTIONS (REALTIME DATABASE)
    // ========================================================================

    suspend fun isSongLiked(userId: String, songId: String): Boolean {
        return try {
            val snapshot = likesRef.child(userId).child(songId).get().await()
            snapshot.exists() && snapshot.value == true
        } catch (e: Exception) { false }
    }

    suspend fun likePost(userId: String, songId: String): Boolean {
        if (songId.isBlank()) return false
        return try {
            likesRef.child(userId).child(songId).setValue(true).await()
            incrementCounter(songId, "likesCount", 1)
            true
        } catch (e: Exception) { false }
    }

    suspend fun unlikePost(userId: String, songId: String): Boolean {
        if (songId.isBlank()) return false
        return try {
            likesRef.child(userId).child(songId).removeValue().await()
            incrementCounter(songId, "likesCount", -1)
            true
        } catch (e: Exception) { false }
    }

    suspend fun addComment(postId: String, comment: Comment): Boolean {
        if (postId.isBlank()) return false
        return try {
            commentsRef.child(postId).push().setValue(comment).await()
            incrementCounter(postId, "commentsCount", 1)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error adding comment", e)
            false
        }
    }

    suspend fun deleteComment(postId: String, commentId: String): Boolean {
        if (postId.isBlank()) return false
        return try {
            commentsRef.child(postId).child(commentId).removeValue().await()
            incrementCounter(postId, "commentsCount", -1)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting comment", e)
            false
        }
    }

    fun getCommentsFlow(postId: String): Flow<List<Comment>> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val comments = snapshot.children.mapNotNull { child ->
                    child.getValue(Comment::class.java)?.apply {
                        commentId = child.key ?: ""
                    }
                }.reversed()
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

    private suspend fun getSongCounter(songId: String): SongCounter? {
        if (songId.isBlank()) return null
        return try {
            countersRef.child(songId).get().await().getValue(SongCounter::class.java)
        } catch (e: Exception) { null }
    }

    private suspend fun incrementCounter(songId: String, field: String, value: Long) {
        if (songId.isBlank()) {
            Log.e(TAG, "⚠️ Skipped incrementCounter: songId is blank")
            return
        }

        try {
            countersRef.child(songId).runTransaction(object : com.google.firebase.database.Transaction.Handler {
                override fun doTransaction(currentData: com.google.firebase.database.MutableData): com.google.firebase.database.Transaction.Result {
                    val counter = currentData.getValue(SongCounter::class.java) ?: SongCounter()
                    when (field) {
                        "likesCount" -> currentData.child("likesCount").value = (counter.likesCount + value).coerceAtLeast(0L)
                        "playsCount" -> currentData.child("playsCount").value = (counter.playsCount + value).coerceAtLeast(0L)
                        "commentsCount" -> currentData.child("commentsCount").value = (counter.commentsCount + value).coerceAtLeast(0L)
                    }
                    return com.google.firebase.database.Transaction.success(currentData)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    if (error != null) Log.e(TAG, "Counter transaction failed", error.toException())
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error executing counter transaction", e)
        }
    }
}
