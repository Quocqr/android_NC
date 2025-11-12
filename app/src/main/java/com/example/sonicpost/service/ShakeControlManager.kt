package com.example.sonicpost.utils

import android.content.Context
import android.content.Intent
import androidx.media3.session.MediaController
import com.example.sonicpost.service.ShakeDetectionService

/**
 * Quản lý trạng thái Shake Detection Service toàn app
 * Singleton pattern - dễ dàng truy cập từ mọi nơi
 */
object ShakeControlManager {

    private const val PREF_NAME = "shake_settings"
    private const val KEY_SHAKE_ENABLED = "shake_enabled"

    /**
     * Bật shake detection toàn app
     */
    fun enableShakeDetection(context: Context, mediaController: MediaController?) {
        if (!isShakeDetectionEnabled()) {
            // Lưu MediaController vào service
            ShakeDetectionService.setMediaController(mediaController)

            val intent = Intent(context, ShakeDetectionService::class.java).apply {
                action = ShakeDetectionService.ACTION_START
            }

            // Khởi động service
            context.startService(intent)

            // Lưu trạng thái vào SharedPreferences
            saveShakeState(context, true)
        }
    }

    /**
     * Tắt shake detection toàn app
     */
    fun disableShakeDetection(context: Context) {
        if (isShakeDetectionEnabled()) {
            val intent = Intent(context, ShakeDetectionService::class.java).apply {
                action = ShakeDetectionService.ACTION_STOP
            }

            context.startService(intent)

            // Lưu trạng thái vào SharedPreferences
            saveShakeState(context, false)
        }
    }

    /**
     * Chuyển đổi trạng thái (toggle)
     */
    fun toggleShakeDetection(context: Context, mediaController: MediaController?) {
        if (isShakeDetectionEnabled()) {
            disableShakeDetection(context)
        } else {
            enableShakeDetection(context, mediaController)
        }
    }

    /**
     * Kiểm tra trạng thái
     */
    fun isShakeDetectionEnabled(): Boolean {
        return ShakeDetectionService.isServiceRunning()
    }

    /**
     * Khởi tạo từ preference khi app start
     */
    fun initializeFromPreferences(context: Context, mediaController: MediaController?) {
        val preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val shouldEnable = preferences.getBoolean(KEY_SHAKE_ENABLED, true)

        if (shouldEnable && !isShakeDetectionEnabled()) {
            enableShakeDetection(context, mediaController)
        }
    }

    /**
     * Cập nhật MediaController (gọi khi controller thay đổi)
     */
    fun updateMediaController(mediaController: MediaController?) {
        ShakeDetectionService.setMediaController(mediaController)
    }

    /**
     * Lưu trạng thái vào SharedPreferences
     */
    private fun saveShakeState(context: Context, enabled: Boolean) {
        val preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        preferences.edit().putBoolean(KEY_SHAKE_ENABLED, enabled).apply()
    }
}