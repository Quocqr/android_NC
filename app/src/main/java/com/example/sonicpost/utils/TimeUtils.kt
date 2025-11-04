package com.example.sonicpost.utils

import com.google.firebase.Timestamp
import java.util.concurrent.TimeUnit

object TimeUtils {
    fun getTimeAgo(createdAt: Timestamp?): String {
        if (createdAt == null) return ""
        val diff = System.currentTimeMillis() - createdAt.toDate().time

        val seconds = TimeUnit.MILLISECONDS.toSeconds(diff)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)

        return when {
            seconds < 60 -> "vừa xong"
            minutes < 60 -> "${minutes} phút trước"
            hours < 24 -> "${hours}h trước"
            days < 7 -> "${days} ngày trước"
            else -> "${days / 7} tuần trước"
        }
    }
}