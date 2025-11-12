package com.example.sonicpost.data.data

import com.google.firebase.Timestamp

data class Post(
    var id: String = "",
    var userId: String = "",
    var artistId: String="",
    var songId : String="",
    var userName: String = "",
    var userAvatar: String? = null,
    var caption: String? = null,
    var imageUrl: String? = null,
    var musicUrl: String? = null,
    var musicTitle: String? = null,
    var artist: String = "",
    var duration: String? = null,
    var createdAt: Timestamp? = null,
    var likes: Long = 0,
    var comments: Long = 0,
    var isLiked: Boolean = false,
    //thêm field likedBy nếu bạn dùng tính năng “thích bài viết”
    val likedBy: MutableList<String> = mutableListOf()
)