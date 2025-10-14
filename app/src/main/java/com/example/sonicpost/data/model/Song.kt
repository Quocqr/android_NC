package com.example.sonicpost.data.model

import com.google.firebase.firestore.DocumentId

data class Song(
    @DocumentId val songId: String = "",
    val title: String = "",
    val artistId: String = "",
    val albumId: String? = null, // Có thể null nếu là single
    val genreId: String = "",
    val fileUrl: String = "",
    val duration: Long = 0L // Lưu dưới dạng mili giây hoặc giây
)
