package com.example.sonicpost.data.Repository

import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ktx.database
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.google.firebase.storage.ktx.storage
import kotlin.reflect.KClass

/**
 * Một object singleton để quản lý việc khởi tạo và truy cập
 * vào các dịch vụ của Firebase như Firestore và Realtime Database.
 */
object FirebaseManager {

    // Khởi tạo Firestore một cách "lười biếng" (chỉ khi được gọi lần đầu)
    val firestoreDb: FirebaseFirestore by lazy { Firebase.firestore }

    // Khởi tạo Realtime Database một cách "lười biếng"
    val realtimeDb: FirebaseDatabase by lazy { Firebase.database }

    val storage: FirebaseStorage by lazy { Firebase.storage }

    /**
     * Lấy tham chiếu đến một Collection trong Firestore.
     * Tên collection được tự động tạo ra từ tên của data class.
     * Ví dụ: data class 'Song' -> collection 'songs'.
     *
     * @param T Loại data class đại diện cho document.
     * @param modelClass Lớp của data class (ví dụ: Song::class).
     * @return Một CollectionReference trỏ đến collection tương ứng.
     */
    fun <T : Any> getCollection(modelClass: KClass<T>): CollectionReference {
        // Lấy tên class (ví dụ: "Song"), chuyển thành chữ thường ("song") và thêm "s"
        val collectionName = modelClass.simpleName!!.lowercase() + "s"
        return firestoreDb.collection(collectionName)
    }

    /**
     * Lấy tham chiếu đến một Node trong Realtime Database.
     * Tên node được tự động tạo ra từ tên của data class.
     * Ví dụ: data class 'User' -> node 'users'.
     *
     * @param T Loại data class đại diện cho dữ liệu trong node.
     * @param modelClass Lớp của data class (ví dụ: User::class).
     * @return Một DatabaseReference trỏ đến node tương ứng.
     */
    fun <T : Any> getNode(modelClass: KClass<T>): DatabaseReference {
        // Tương tự như với Firestore
        val nodeName = modelClass.simpleName!!.lowercase() + "s"
        return realtimeDb.getReference(nodeName)
    }
    // --- Cloud Storage ---
    /**
     * 🆕 Lấy tham chiếu đến thư mục gốc (root) của Cloud Storage.
     * @return StorageReference trỏ đến root.
     */
    fun getRootRef(): StorageReference {
        return storage.reference
    }

    /**
     * 🆕 Lấy tham chiếu đến một thư mục con trong Storage.
     * Tên thư mục được tự động tạo ra từ tên của data class.
     * Ví dụ: data class 'Song' -> thư mục 'songs/'.
     */
    fun <T : Any> getFolderRef(modelClass: KClass<T>): StorageReference {
        val folderName = modelClass.simpleName!!.lowercase() + "s"
        return storage.reference.child(folderName)
    }

    /**
     * 🆕 Lấy tham chiếu đến một file cụ thể trong một thư mục con.
     * @param folderName Tên của thư mục chứa file.
     * @param fileName Tên của file (ví dụ: "song_xyz.mp3").
     * @return StorageReference trỏ đến file cụ thể.
     */
    fun getFileRef(folderName: String, fileName: String): StorageReference {
        return storage.reference.child(folderName).child(fileName)
    }
}