package com.example.sonicpost.data.Repository
import com.example.sonicpost.data.model.User
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.CollectionReference
import kotlinx.coroutines.tasks.await
import android.util.Log as log

class UserRepository {

    val usersCollection: CollectionReference = FirebaseManager.getCollection(User::class)
    /**
     *  CREATE: Thêm một người dùng  mới vào Firestore.
     * @param một dối tượng người dùng .
     * @return ID của document mới được tạo, hoặc null nếu thất bại.
     */
    suspend fun addUser(ures: User): String? {
        // Đảm bảo rằng user object có uid hợp lệ trước khi ghi
        if (ures.uid.isEmpty()) {
            log.e("addUser", "User UID is empty, cannot add user to Firestore.")
            return null
        }
        try {
            // Dùng .document(uid).set() để tự chỉ định ID cho document
            usersCollection.document(ures.uid).set(ures).await()
            return ures.uid // Trả về chính uid đã sử dụng làm ID
        } catch (e : Exception){
            e.printStackTrace()
            log.e("addUser", e.message.toString())
            return null
        }
    }
    /**
     *  READ: Lấy danh sách  người dùng từ Firestore bằng id .
     *  @param id của người dùng
     *  @return một đối tượng người dùng .
     */
    suspend fun getUserById(userId: String): User? {
        try{
            val document = usersCollection.document(userId).get().await()
            return document.toObject(User::class.java)
        }catch (e : Exception){
            e.printStackTrace()
            return null
        }
    }
    /**
    *
    * */
    suspend fun getavtarById(userid: String): String{
        try{
            val document = usersCollection.document(userid).get().await()
            val user = document.toObject(User::class.java)
            return user?.avatar ?: ""
        }catch (e : Exception){
            log.e("getavtarById", e.message.toString())
            e.printStackTrace()
            return ""
        }

    }
    /**
     *  UPDATE: Cập nhật thông tin tên  người dùng trong Firestore.
     *  @param một đối tượng người dùng .
     *  @return true nếu cập nhật thành công, false nếu thất bại.
     */
     suspend fun updateName(id: String, name: String): Boolean {
         if(name.isEmpty()|| id.isEmpty()){
             log.e("updateName","name or id is empty")
             return false
         }
         try {

             val document = usersCollection.document(id)
             document.update("name", name).await()
             return true
         }catch (e : Exception){
             e.printStackTrace()
             return false
         }
    }
    /**
     * UPDATE : Cập nhật thông tin avatar  người dùng trong Firestore
     * @param một đối tượng người dùng, bao gồm cả avatar.
     * @return true nếu cập nhật thành công, false nếu thất bại.
     */
    suspend fun updateAvatar(id: String, file:ByteArray,fileExtension: String): Boolean {
            if (id.isEmpty()|| file.isEmpty()|| fileExtension.isEmpty()) {
                log.e("updateAvatar", "data is empty")
                return false
            }
            try {
                val folderRef = FirebaseManager.storage.reference.child("avatars").child(id)
                val fileRef = folderRef.child("avatar.${fileExtension}") // Đặt tên file cố định
                fileRef.putBytes(file).await()
                val downloadUrl = fileRef.downloadUrl.await().toString()

                val document = usersCollection.document(id)
                val documentSnapshot = document.get().await()
                // Xóa avatar cũ nếu có
                val avatarOld = documentSnapshot.getString("avatar")
                   //  Kiểm tra xem avatarOld có thực sự là một URL hợp lệ không
                if (!avatarOld.isNullOrEmpty()) {
                    try {
                        FirebaseManager.storage.getReferenceFromUrl(avatarOld).delete().await()
                    } catch (e: Exception) {
                        // Ghi log nếu xóa file cũ thất bại nhưng không làm dừng cả quá trình
                        log.w("updateAvatar", "Failed to delete old avatar: $avatarOld", e)
                    }
                }
                document.update("avatar", downloadUrl).await()
                return true

            }catch (e : Exception){
                log.e("updateAvatar", e.message.toString())
                return false
            }
    }


}