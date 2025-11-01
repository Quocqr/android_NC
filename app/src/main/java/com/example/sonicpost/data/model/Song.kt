package com.example.sonicpost.data.model

import android.R
import com.google.firebase.firestore.DocumentId
import com.google.firebase.Timestamp

data class Song(
    @DocumentId val songId: String = "",
    val title: String = "",
    val artistId: String = "",
    val text: String="",
    val albumId: String? = null, // Có thể null nếu là single
    val genreId: String = "",
    val photoUrl: String = "",
    val fileUrl: String = "",
    val duration: Long = 0L ,// Lưu dưới dạng mili giây hoặc giây
    val createAt:Timestamp = Timestamp.now(),
)
