package com.example.sonicpost.data.Repository

import android.util.Log
import com.example.sonicpost.data.data.BasicPlaylist
import com.example.sonicpost.data.model.Playlist
import com.example.sonicpost.data.model.Song
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await

/**
 * Repository quản lý tất cả dữ liệu liên quan đến Playlist.
 * Nó giao tiếp với FirebaseManager để lấy/cập nhật dữ liệu.
 */
class PlaylistRepository {


    private val playlistCollection = FirebaseManager.getCollection(Playlist::class)
    private val songCollection = FirebaseManager.getCollection(Song::class)

    private val firestoreDb = FirebaseManager.firestoreDb
    private val TAG = "PlaylistRepository"


    private val likesRef = FirebaseManager.realtimeDb.getReference("likes_by_user")

    // --- CÁC HÀM CƠ BẢN  ---

    /**
     * Lấy thông tin chi tiết của một playlist từ Firestore.
     */
    suspend fun getPlaylist(playlistId: String): Playlist? {
        return try {
            playlistCollection.document(playlistId)
                .get()
                .await() // Chờ cho đến khi có kết quả
                .toObject(Playlist::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting playlist: $e")
            null
        }
    }
//    suspend fun getPlaylistBasic(): BasicPlaylist? {
//        return try {
//            playlistCollection.document(playlistId)
//                .get()
//                .await() // Chờ cho đến khi có kết quả
//                .toObject(BasicPlaylist::class.java)
//        } catch (e: Exception) {
//            Log.e(TAG, "Error getting playlist: $e")
//            null
//        }
//    }
     //=== HÀM NỘI BỘ KHI CHƯA CÓ CRUD CỦA SONG ===
    /**
     * Lấy danh sách các bài hát (Song) dựa trên một danh sách các ID.
     */
    suspend fun getSongsForPlaylist(songIds: List<String>): List<Song> {
        if (songIds.isEmpty()) {
            return emptyList()
        }
        return try {
            songCollection
                .whereIn(com.google.firebase.firestore.FieldPath.documentId(), songIds)
                .get()
                .await()
                .toObjects(Song::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting songs for playlist: $e")
            emptyList()
        }
    }

    /**
     *  Lấy thông tin 1 bài hát.
     * Cần thiết cho việc lấy photoUrl khi tạo/sửa playlist.
     */
    private suspend fun getSong(songId: String): Song? {
        return try {
            songCollection.document(songId).get().await().toObject(Song::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting single song: $e")
            null
        }
    }
    //====KẾT THÚC NỘI BỘ ===//

    // --- QUẢN LÝ "LIKES" (REALTIME DATABASE) ---

    /**
     * Kiểm tra trạng thái "like" của MỘT bài hát (VẪN GIỮ LẠI).
     */
    suspend fun isSongLiked(userId: String, songId: String): Boolean {
        return try {
            val snapshot = likesRef
                .child(userId)
                .child(songId)
                .get()
                .await()
            snapshot.exists() && snapshot.value == true
        } catch (e: Exception) {
            Log.e(TAG, "Error checking like status: $e")
            false
        }
    }

    /**
     * 🆕 MỚI: Lấy danh sách ID của tất cả các bài hát user đã "like".
     * Đây là hàm bạn yêu cầu.
     */
    suspend fun getLikedSongIds(userId: String): List<String> {
        return try {
            val snapshot = likesRef
                .child(userId)
                .get()
                .await()

            if (!snapshot.exists()) {
                return emptyList()
            }
            // Lấy value dưới dạng Map, sau đó chỉ lấy 'keys' (là các songId)
            val likedMap = snapshot.value as? Map<String, @JvmSuppressWildcards Any>
            likedMap?.keys?.toList() ?: emptyList()

        } catch (e: Exception) {
            Log.e(TAG, "Error getting liked song IDs: $e")
            emptyList()
        }
    }

    /**
     * Thêm một bài hát vào danh sách yêu thích (like) trên Realtime Database.
     */
    suspend fun likeSong(userId: String, songId: String): Boolean {
        return try {
            likesRef.child(userId).child(songId).setValue(true).await()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error liking song: $e")
            false
        }
    }

    /**
     * Xóa một bài hát khỏi danh sách yêu thích (unlike) trên Realtime Database.
     */
    suspend fun unlikeSong(userId: String, songId: String): Boolean {
        return try {
            likesRef.child(userId).child(songId).removeValue().await()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error unliking song: $e")
            false
        }
    }

    // --- QUẢN LÝ PLAYLIST (FIRESTORE) ---

    /**
     * Tạo một playlist mới (phải có bài hát đầu tiên).
     * Tự động lấy photoUrl từ bài hát đó.
     * @param name Tên của playlist mới.
     * @param userId ID của người dùng tạo playlist.
     * @param firstSongId ID của bài hát đầu tiên thêm vào playlist.
     * @return ID của playlist mới nếu thành công, null nếu thất bại.
     */
    suspend fun createPlaylist(name: String, userId: String, firstSongId: String): String? {
        return try {
            // 1. Lấy thông tin bài hát đầu tiên
            val firstSong = getSong(firstSongId)
                ?: throw Exception("Song $firstSongId not found.")

            // 2. Tạo đối tượng Playlist (với photoUrl từ bài hát)
            val newPlaylist = Playlist(
                userId = userId,
                name = name,
                songIds = listOf(firstSongId), // Thêm bài hát đầu tiên
                photoUrl = firstSong.photoUrl  // Lấy photoUrl của bài hát
                // createdAt dùng giá trị mặc định
            )

            // 3. Thêm vào Firestore
            val documentRef = playlistCollection.add(newPlaylist).await()
            documentRef.id // Trả về ID của document mới
        } catch (e: Exception) {
            Log.e(TAG, "Error creating playlist: $e")
            null
        }
    }

    /**
     *  Lấy tất cả playlist (Playlist, Name, PhotoUrl) của một User.
     */
    suspend fun getPlaylistsByUserId(userId: String): List<Playlist> {
        return try {
            playlistCollection.whereEqualTo("userId", userId)
                .get()
                .await()
                .toObjects(Playlist::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting playlists by user: $e")
            emptyList()
        }
    }
    // hàm lấy dữ liệu cho   dialog trong post adapter
    suspend fun getPlaylistsByUserIdFordialod(userId: String): List<BasicPlaylist> {
        return try {
            playlistCollection.whereEqualTo("userId", userId)
                .get()
                .await()
                .toObjects(BasicPlaylist::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting playlists by user: $e")
            emptyList()
        }
    }

    /**
     * Sửa tên (đổi tên) một playlist đã có.
     */
    suspend fun renamePlaylist(playlistId: String, newName: String): Boolean {
        return try {
            playlistCollection.document(playlistId).update("name", newName).await()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error renaming playlist: $e")
            false
        }
    }
    /**
     * Xóa hoàn toàn một playlist khỏi Firestore.
     */
    suspend fun deletePlaylist(playlistId: String): Boolean {
        return try {
            playlistCollection.document(playlistId).delete().await()
            Log.d(TAG, "Playlist deleted: $playlistId")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting playlist: $e")
            false
        }
    }

    /**
     * Thêm một bài hát vào một playlist trên Firestore.
     */
    suspend fun addSongToPlaylist(playlistId: String, songId: String): Boolean {
        return try {
            playlistCollection.document(playlistId).update(
                "songIds", FieldValue.arrayUnion(songId)
            ).await()
            true
        } catch (e: Exception)
        {
            Log.e(TAG, "Error adding song to playlist: $e")
            false
        }
    }

    /**
     * Xóa một bài hát khỏi playlist (Transaction).
     * - Nếu danh sách rỗng -> Xóa playlist.
     * - Nếu xóa bài hát đầu tiên -> Cập nhật photoUrl.
     */
    suspend fun removeSongFromPlaylist(playlistId: String, songIdToRemove: String): Boolean {
        return try {
            firestoreDb.runTransaction { transaction ->
                val playlistRef = playlistCollection.document(playlistId)
                val playlistDoc = transaction.get(playlistRef)
                val playlist = playlistDoc.toObject(Playlist::class.java)
                    ?: throw Exception("Playlist not found")

                val currentSongIds = playlist.songIds

                // 1. Tạo danh sách mới không chứa bài hát cần xóa
                val newList = currentSongIds.filter { it != songIdToRemove }

                // 2. KIỂM TRA: Nếu danh sách mới rỗng
                if (newList.isEmpty()) {
                    // Xóa luôn playlist
                    transaction.delete(playlistRef)
                } else {
                    // 3. KIỂM TRA: Nếu danh sách không rỗng, xem bài hát đầu tiên có thay đổi không
                    val oldFirstSongId = currentSongIds.firstOrNull()
                    val newFirstSongId = newList.firstOrNull()

                    if (oldFirstSongId != newFirstSongId && newFirstSongId != null) {
                        // Bài hát đầu tiên đã thay đổi -> Cần cập nhật photoUrl
                        val songRef = songCollection.document(newFirstSongId)
                        val songDoc = transaction.get(songRef) // Đọc trong transaction
                        val newPhotoUrl = songDoc.getString("photoUrl") ?: ""

                        // Cập nhật cả songIds và photoUrl
                        transaction.update(playlistRef, mapOf(
                            "songIds" to newList,
                            "photoUrl" to newPhotoUrl
                        ))
                    } else {
                        // Bài hát đầu tiên không đổi -> Chỉ cập nhật songIds
                        transaction.update(playlistRef, "songIds", newList)
                    }
                }
                // Transaction thành công (không cần trả về gì)
            }.await() // Chờ transaction hoàn tất
            true // Trả về true nếu transaction thành công
        } catch (e: Exception) {
            Log.e(TAG, "Error in transaction removeSongFromPlaylist: $e")
            false // Trả về false nếu có lỗi
        }
    }
}