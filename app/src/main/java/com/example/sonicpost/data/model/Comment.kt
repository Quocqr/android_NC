package com.example.sonicpost.data.model

data class Comment(
    val userId: String = "",
    val text: String = "",
    val userName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)