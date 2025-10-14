package com.example.sonicpost.data.model

data class Comment(
    var commentId: String = "", // Sẽ được gán từ key của DataSnapshot
    val userId: String = "",
    val text: String = "",
    val timestamp: Long = 0L
)

