package com.example.sonicpost.data.Repository

import android.util.Log
import com.example.sonicpost.data.model.Song
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.FieldPath

class SongRepository  {

    private val songCollection = FirebaseManager.getCollection(Song::class)
    private val firestoreDb = FirebaseManager.firestoreDb
    private val TAG="SongRepository"

    // --- CREATE (Tạo mới) ---
    /**
     * Thêm một bài hát mới vào Firestore.
     * Firebase sẽ tự động tạo songId nếu không truyền vào (hoặc nếu @DocumentId trong data class là var).
     * Tuy nhiên, theo data class Song đã cho (val songId: String = ""), để đảm bảo ID được set
     * ngay khi tạo, thường thì ta sẽ để Firestore tự tạo document và ID sẽ được set sau khi upload
     * thành công (hoặc client tạo ID trước). Với data class hiện tại, ta để Firestore tự sinh ID.
     */
    suspend fun createSong(song: Song): String? {
        return try {
            val newDocumentRef = songCollection.add(song).await()
            Log.d(TAG, "Song created with ID: ${newDocumentRef.id}")
            newDocumentRef.id // Trả về ID của bài hát vừa tạo
        } catch (e: Exception) {
            Log.e(TAG, "Error creating song: $e")
            null
        }
    }

    // --- READ (Đọc/Lấy) ---

    /**
     * Lấy danh sách các bài hát (Song) dựa trên một danh sách các ID. (Đã có sẵn)
     */
    suspend fun getSongsForPlaylist(songIds: List<String>): List<Song> {
        if (songIds.isEmpty()) {
            return emptyList()
        }
        return try {
            songCollection
                .whereIn(FieldPath.documentId(), songIds)
                .get()
                .await()
                .toObjects(Song::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting songs for playlist: $e")
            emptyList()
        }
    }

    /**
     * Lấy thông tin 1 bài hát. (Đã có sẵn)
     * Cần thiết cho việc lấy photoUrl khi tạo/sửa playlist.
     */
    suspend fun getSong(songId: String): Song? {
        return try {
            // Thay đổi quyền truy cập từ private thành public nếu cần sử dụng bên ngoài Repository
            val documentSnapshot = songCollection.document(songId).get().await()
            documentSnapshot.toObject(Song::class.java)?.apply {
                // Đảm bảo songId trong đối tượng Song được set chính xác từ Document ID
                if (this.songId.isEmpty()) {
                    // Nếu songId trong data class được set là val và không thể thay đổi,
                    // ta có thể cần xây dựng lại đối tượng hoặc đảm bảo Firestore mapping đúng.
                    // Tuy nhiên, thường thì @DocumentId tự động ánh xạ.
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting single song: $e")
            null
        }
    }

    /**
     * Lấy tất cả bài hát từ collection (cần cẩn thận với collection lớn).
     */
    suspend fun getAllSongs(): List<Song> {
        return try {
            songCollection.get().await().toObjects(Song::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting all songs: $e")
            emptyList()
        }
    }

    // --- UPDATE (Cập nhật) ---
    /**
     * Cập nhật thông tin của một bài hát đã tồn tại.
     * Sử dụng set(song) với merge=false (mặc định) sẽ ghi đè toàn bộ document.
     * Tốt hơn nên dùng update() hoặc set(song) với merge=true.
     */
    suspend fun updateSong(song: Song): Boolean {
        if (song.songId.isEmpty()) {
            Log.e(TAG, "Cannot update song: songId is empty.")
            return false
        }
        return try {
            // Ghi đè toàn bộ document với dữ liệu mới từ đối tượng 'song'
            // Đảm bảo đối tượng 'song' có tất cả các trường cần thiết.
            songCollection.document(song.songId).set(song).await()
            Log.d(TAG, "Song updated successfully: ${song.songId}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error updating song ${song.songId}: $e")
            false
        }
    }

    // --- DELETE (Xóa) ---
    /**
     * Xóa một bài hát khỏi Firestore dựa trên ID.
     */
    suspend fun deleteSong(songId: String): Boolean {
        return try {
            songCollection.document(songId).delete().await()
            Log.d(TAG, "Song deleted successfully: $songId")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting song $songId: $e")
            false
        }
    }
}