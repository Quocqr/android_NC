package com.example.sonicpost.data.model

import com.google.firebase.firestore.DocumentId

data class Artist(
    @DocumentId val artistId: String = "",
    val name: String = "",
    val bio: String = "",
    val userId: String = "" // ID của user nếu nghệ sĩ này có tài khoản
)