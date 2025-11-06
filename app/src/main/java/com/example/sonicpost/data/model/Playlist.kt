package com.example.sonicpost.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import java.util.Date

data class Playlist(
    @DocumentId val playlistId: String = "",
    val userId: String = "",
    val name: String = "",
    val createdAt: Timestamp = Timestamp(Date()),
    val songIds: List<String> = emptyList(),
    val photoUrl: String = ""
)