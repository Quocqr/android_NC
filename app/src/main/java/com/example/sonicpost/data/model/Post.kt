package com.example.sonicpost.data.model

import com.google.firebase.Timestamp

data class Post(
    var id: String = "",
    var userId: String = "",
    var userName: String = "",
    var userHandle: String = "", // @username
    var userAvatar: String? = null,
    var caption: String? = null,
    var imageUrl: String? = null,
    var musicUrl: String? = null,
    var musicTitle: String? = null,
    var artist: String? = null,
    var duration: String? = null,
    var createdAt: Timestamp? = null,
    var likes: Long = 0,
    var comments: Long = 0,
    var isLiked: Boolean = false,
    val artistId: String,
    val songId: String
)
