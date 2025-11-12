package com.example.sonicpost.data.model

data class SongCounter(
    val playsCount: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val likedUsers: Map<String, Boolean> = emptyMap() // ✅ thêm dòng này
)