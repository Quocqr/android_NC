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
        try {
            val document = usersCollection.add(ures).await()
            return document.id
        }catch (e : Exception){
            e.printStackTrace()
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
                val folderRef = FirebaseManager.getFolderRef(User::class)
                val fileRef = folderRef.child("$id.$fileExtension")
                fileRef.putBytes(file).await()
                val downloadUrl = fileRef.downloadUrl.await().toString()

                val document = usersCollection.document(id)
                val documentSnapshot = document.get().await()
                // Xóa avatar cũ nếu có
                val avatarOld = documentSnapshot.getString("avatar")
                if (avatarOld != null) {
                    FirebaseManager.storage.getReferenceFromUrl(avatarOld).delete().await()
                }
                document.update("avatar", downloadUrl).await()
                return true

            }catch (e : Exception){
                log.e("updateAvatar", e.message.toString())
                return false
            }
    }


}