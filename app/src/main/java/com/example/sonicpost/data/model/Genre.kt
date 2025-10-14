package com.example.sonicpost.data.model

import com.google.firebase.firestore.DocumentId

data class Genre(
    @DocumentId val genreId: String = "",
    val title: String = ""
)