package com.example.sonicpost.data.Repository

import android.util.Log
import com.example.sonicpost.data.model.Artist
import com.google.firebase.firestore.CollectionReference
import kotlinx.coroutines.tasks.await
import java.lang.Exception
import java.lang.IllegalArgumentException


class ArtistRepository {

    private val artistsCollection: CollectionReference = FirebaseManager.getCollection(Artist::class)

    /**
     * Tạo nghệ sĩ mới với điều kiện kiểm tra userId.
     * Chỉ tạo nếu userId chưa được liên kết với bất kỳ nghệ sĩ nào.
     *
     * @return Result chứa ID (String) của nghệ sĩ mới, hoặc Exception nếu thất bại,
     * hoặc UserIdAlreadyLinkedException nếu userId đã tồn tại.
     */
    suspend fun createArtistForUser(artist: Artist): Result<String> {
        if (artist.userId.isBlank()) {
            return Result.failure(IllegalArgumentException("User ID không được để trống khi tạo nghệ sĩ"))
        }

        return try {
            val existingArtistResult = getArtistByUserId(artist.userId)

            if (existingArtistResult.isSuccess) {
                val existingArtist = existingArtistResult.getOrNull()
                if (existingArtist != null) {
                    // 🆕 Ném ra lỗi tùy chỉnh thay vì lỗi Exception chung
                    return Result.failure(
                        UserIdAlreadyLinkedException("User ID ${artist.userId} đã được liên kết với nghệ sĩ (ID: ${existingArtist.artistId}).")
                    )
                } else {
                    // Hợp lệ, tiến hành tạo mới
                    val documentReference = artistsCollection.add(artist).await()
                    Result.success(documentReference.id)
                }
            } else {
                return Result.failure(existingArtistResult.exceptionOrNull() ?: Exception("Lỗi khi kiểm tra User ID"))
            }

        } catch (e: Exception) {
            Log.e("ArtistRepository", "Lỗi khi tạo nghệ sĩ", e)
            Result.failure(e)
        }
    }

    /**
     * Lấy thông tin một nghệ sĩ bằng ID của nghệ sĩ (artistId).
     */
    suspend fun getArtist(artistId: String): Result<Artist?> {
        return try {
            val document = artistsCollection.document(artistId).get().await()
            val artist = document.toObject(Artist::class.java)
            Result.success(artist)
        } catch (e: Exception) {
            Log.e("ArtistRepository", "Lỗi khi lấy thông tin nghệ sĩ", e)
            Result.failure(e)
        }
    }

    /**
     * Cập nhật thông tin của một nghệ sĩ đã có.
     */
    suspend fun updateArtist(artist: Artist): Result<Unit> {
        if (artist.artistId.isBlank()) {
            return Result.failure(IllegalArgumentException("Artist ID không được để trống khi cập nhật"))
        }
        return try {
            artistsCollection.document(artist.artistId).set(artist).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ArtistRepository", "Lỗi khi cập nhật nghệ sĩ", e)
            Result.failure(e)
        }
    }

    /**
     * Xóa một nghệ sĩ khỏi Firestore bằng artistId.
     */
    suspend fun deleteArtist(artistId: String): Result<Unit> {
        return try {
            artistsCollection.document(artistId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {

            Result.failure(e)
        }
    }

    /**
     * Lấy thông tin nghệ sĩ bằng userId.
     */
    suspend fun getArtistByUserId(userId: String): Result<Artist?> {
        return try {
            val querySnapshot = artistsCollection
                .whereEqualTo("userId", userId)
                .limit(1)
                .get()
                .await()

            if (querySnapshot.isEmpty) {
                Result.success(null) // Không tìm thấy
            } else {
                val artist = querySnapshot.documents.first().toObject(Artist::class.java)
                Result.success(artist)
            }
        } catch (e: Exception) {
            Log.e("ArtistRepository", "Lỗi khi lấy nghệ sĩ bằng userId", e)
            Result.failure(e)
        }
    }

    /**
     * Lấy tên của nghệ sĩ bằng ID của nghệ sĩ (artistId).
     */
    suspend fun getArtistName(artistId: String): Result<String?> {
        return try {
            val document = artistsCollection.document(artistId).get().await()
            val artistName = document.getString("name") // Chỉ lấy trường "name"
            Result.success(artistName)
        } catch (e: Exception) {
            Log.e("ArtistRepository", "Lỗi khi lấy tên nghệ sĩ", e)
            Result.failure(e)
        }
    }
}
class UserIdAlreadyLinkedException(message: String) : Exception(message)