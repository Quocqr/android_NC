package com.example.sonicpost.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.media3.session.MediaController
import com.example.sonicpost.R
import kotlin.math.sqrt
import kotlin.random.Random
import android.os.Looper

/**
 * Service chạy nền phát hiện lắc để điều khiển nhạc
 * - Lắc 2 lần: Tắt/Bật phát nhạc
 * - Lắc 3 lần: Chuyển bài hát ngẫu nhiên
 * - Chạy ngay cả khi màn hình tắt
 */
class ShakeDetectionService : Service(), SensorEventListener {

    private val TAG = "ShakeDetectionService"

    // Sensor
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null

    // Shake detection
    private var lastUpdate: Long = 0
    private var lastShakeTime: Long = 0
    private var shakeCount = 0

    // Configuration
    private val SHAKE_THRESHOLD = 20.0f
    private val SHAKE_TIMEOUT = 2000L // Reset sau 2 giây không lắc
    private val SHAKE_INTERVAL = 400L // Khoảng cách tối thiểu giữa các lần lắc

    // MediaController (được truyền từ bên ngoài)
    private var mediaController: MediaController? = null

    // Power management
    private lateinit var wakeLock: PowerManager.WakeLock

    companion object {
        const val ACTION_START = "ACTION_START_SHAKE_DETECTION"
        const val ACTION_STOP = "ACTION_STOP_SHAKE_DETECTION"
        const val ACTION_SET_CONTROLLER = "ACTION_SET_CONTROLLER"

        private const val NOTIFICATION_ID = 1235
        private const val CHANNEL_ID = "shake_control_channel"

        private var isRunning = false
        fun isServiceRunning(): Boolean = isRunning

        // Singleton để lưu MediaController
        private var sharedMediaController: MediaController? = null

        fun setMediaController(controller: MediaController?) {
            sharedMediaController = controller
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "ShakeDetectionService created")
        initializeSensors()
        createNotificationChannel()
    }

    private fun initializeSensors() {
        try {
            sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            if (accelerometer == null) {
                Log.w(TAG, "Thiết bị không hỗ trợ accelerometer")
            }

            // Khởi tạo wake lock
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "ShakeDetectionService::WakeLock"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khởi tạo sensor: ${e.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startShakeDetection()
            }
            ACTION_STOP -> {
                stopShakeDetection()
            }
        }
        return START_STICKY
    }

    private fun startShakeDetection() {
        Log.d(TAG, "🔵 startShakeDetection() called")

        try {
            if (accelerometer == null) {
                Log.e(TAG, "❌ Accelerometer NULL - Thiết bị không hỗ trợ")
                return
            }

            mediaController = sharedMediaController
            Log.d(TAG, "MediaController status: ${if (mediaController != null) "✅ Connected" else "❌ NULL"}")

            // Bắt đầu foreground service với exception handling
            try {
                startForeground(NOTIFICATION_ID, createNotification())
                Log.d(TAG, "✅ Foreground service started")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Failed to start foreground: ${e.message}")
                // Vẫn tiếp tục chạy dưới dạng background service nếu foreground thất bại
            }

            // Acquire wake lock
            if (!wakeLock.isHeld) {
                wakeLock.acquire(10 * 60 * 1000L)
                Log.d(TAG, "✅ WakeLock acquired")
            }

            // Đăng ký sensor
            val registered = sensorManager.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_UI
            )

            if (registered) {
                isRunning = true
                Log.d(TAG, "✅ Shake detection STARTED - Sensor registered")
            } else {
                Log.e(TAG, "❌ Failed to register sensor listener")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in startShakeDetection: ${e.message}")
        }
    }

    private fun startShakeDetectionInternal() {
        Log.d(TAG, "MediaController status: ${if (mediaController != null) "✅ Connected" else "❌ NULL"}")

        // Phần còn lại của startShakeDetection() hiện tại
        try {
            startForeground(NOTIFICATION_ID, createNotification())
            Log.d(TAG, "✅ Foreground service started")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to start foreground: ${e.message}")
            return
        }

        // Acquire wake lock
        if (!wakeLock.isHeld) {
            wakeLock.acquire(10 * 60 * 1000L)
            Log.d(TAG, "✅ WakeLock acquired")
        }

        // Đăng ký sensor
        val registered = sensorManager.registerListener(
            this,
            accelerometer,
            SensorManager.SENSOR_DELAY_UI
        )

        if (registered) {
            isRunning = true
            Log.d(TAG, "✅ Shake detection STARTED - Sensor registered")
        } else {
            Log.e(TAG, "❌ Failed to register sensor listener")
        }
    }

    private fun stopShakeDetection() {
        // Hủy đăng ký sensor
        sensorManager.unregisterListener(this)

        // Release wake lock
        if (wakeLock.isHeld) {
            wakeLock.release()
        }

        // Dừng foreground service
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()

        isRunning = false
        Log.d(TAG, "Shake detection STOPPED")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Điều khiển bằng cảm biến lắc",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Lắc 2 lần: Tắt/Bật | Lắc 3 lần: Bài ngẫu nhiên"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Điều khiển bằng lắc đang bật")
            .setContentText("2 lần: Tắt/Bật | 3 lần: Bài ngẫu nhiên")
            .setSmallIcon(R.drawable.ic_music_note)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopShakeDetection()
        Log.d(TAG, "ShakeDetectionService destroyed")
    }

    // --- SensorEventListener Implementation ---

    override fun onSensorChanged(event: SensorEvent?) {
        event?.let { sensorEvent ->
            if (sensorEvent.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                detectShake(sensorEvent.values[0], sensorEvent.values[1], sensorEvent.values[2])
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Không cần xử lý
    }

    /**
     * Phát hiện lắc dựa trên gia tốc
     */
    private fun detectShake(x: Float, y: Float, z: Float) {
        val currentTime = System.currentTimeMillis()

        // Giới hạn tần số xử lý (tránh quá tải)
        if ((currentTime - lastUpdate) < 100) return

        lastUpdate = currentTime

        // Tính độ lớn gia tốc (bỏ qua trọng lực)
        val acceleration = sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH

        // Nếu vượt ngưỡng lắc
        if (acceleration > SHAKE_THRESHOLD) {

            // Kiểm tra timeout (reset nếu quá lâu không lắc)
            if ((currentTime - lastShakeTime) > SHAKE_TIMEOUT) {
                shakeCount = 0
            }

            // Kiểm tra khoảng cách giữa các lần lắc (chống spam)
            if ((currentTime - lastShakeTime) < SHAKE_INTERVAL) {
                return // Bỏ qua nếu lắc quá nhanh
            }

            lastShakeTime = currentTime
            shakeCount++

            Log.d(TAG, "Lắc phát hiện - Số lần: $shakeCount")

            // Xử lý khi đủ 2 lần lắc → TẮT/BẬT PHÁT NHẠC
            if (shakeCount == 1) {
                Log.d(TAG, "Đủ 2 lần lắc → TẮT/BẬT PHÁT NHẠC")
                togglePlayPause()
                // KHÔNG reset ở đây, vì có thể lắc thêm lần thứ 3
            }

            // Xử lý khi đủ 3 lần lắc → CHUYỂN BÀI NGẪU NHIÊN
            if (shakeCount >= 3) {
                Log.d(TAG, "Đủ 3 lần lắc → CHUYỂN BÀI NGẪU NHIÊN")
                playRandomSong()
                resetShakeCount() // Reset sau khi xử lý
            }
        }
    }

    /**
     * Tắt/Bật phát nhạc
     */
    private fun togglePlayPause() {
        val controller = mediaController ?: sharedMediaController
        Log.d(TAG, "togglePlayPause - Controller: $controller")

        if (controller == null) {
            Log.w(TAG, "MediaController null, không thể toggle play/pause")
            Log.d(TAG, "Shared MediaController: $sharedMediaController")
            return
        }

        if (controller.isPlaying) {
            Log.d(TAG, "Đang phát → PAUSE")
            controller.pause()
        } else {
            Log.d(TAG, "Đang dừng → PLAY")
            controller.play()
        }
    }

    /**
     * Chuyển bài hát ngẫu nhiên
     */
    private fun playRandomSong() {
        val controller = mediaController
        if (controller == null) {
            Log.w(TAG, "MediaController null, không thể chuyển bài")
            return
        }

        val mediaItemCount = controller.mediaItemCount
        if (mediaItemCount > 1) {
            val currentIndex = controller.currentMediaItemIndex
            var randomIndex: Int

            // Đảm bảo randomIndex khác currentIndex
            do {
                randomIndex = Random.nextInt(mediaItemCount)
            } while (randomIndex == currentIndex && mediaItemCount > 1)

            Log.d(TAG, "Chuyển từ bài $currentIndex → bài $randomIndex")
            controller.seekTo(randomIndex, 0L)
        } else {
            Log.d(TAG, "Không đủ bài hát để chuyển ngẫu nhiên")
        }
    }

    /**
     * Reset bộ đếm lắc
     */
    private fun resetShakeCount() {
        shakeCount = 0
    }
}