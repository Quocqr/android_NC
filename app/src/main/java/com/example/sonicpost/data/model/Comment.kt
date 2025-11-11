package com.example.sonicpost.data.model

import com.google.firebase.database.Exclude

data class Comment(

    @get:Exclude
    var commentId: String = "",

    val userId: String = "",
    val userName: String = "",
    val text: String = "",
    val createdAt: Long = 0L // Quy tắc của bạn yêu cầu .isNumber()
)