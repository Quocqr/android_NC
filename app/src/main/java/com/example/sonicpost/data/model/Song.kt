package com.example.sonicpost.data.model

import android.R
import com.google.firebase.firestore.DocumentId
import com.google.firebase.Timestamp

data class Song(
    val songId: String = "",
    val title: String = "",
    val artistId: String = "",
    val artistName: String? = null,
    val artistAvatar: String? = null,
    val text: String = "",
    val albumId: String? = null,
    val genreId: String = "",
    val photoUrl: String = "",
    val fileUrl: String = "",
    val duration: Long = 0L,
    val createAt: Timestamp = Timestamp.now(),
)
