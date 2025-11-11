package com.example.sonicpost.data.data

import com.google.firebase.firestore.DocumentId

data class BasicPlaylist(
    @DocumentId  val playlistId: String = "",
    val userId: String = "",
    val name: String = "",
    val photoUrl: String = ""
)
