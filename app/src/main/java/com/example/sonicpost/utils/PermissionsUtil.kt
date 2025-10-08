package com.example.sonicpost.utils

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

object PermissionsUtil {

    /**
     * Kiểm tra và yêu cầu quyền bằng System Permission Dialog.
     * Nếu người dùng từ chối → thông báo và thoát app.
     * Nếu tất cả quyền đã cấp → gọi onPermissionsGranted().
     */
    fun requestEssentialPermissions(
        activity: AppCompatActivity,
        onPermissionsGranted: () -> Unit
    ) {
        val permissions = mutableListOf<String>()

        // Quyền đọc file âm thanh
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.READ_MEDIA_AUDIO)
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        // Quyền Bluetooth (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            permissions.add(Manifest.permission.BLUETOOTH_SCAN)
        }

        // Lọc các quyền chưa được cấp
        val permissionsToRequest = permissions.filter {
            ContextCompat.checkSelfPermission(activity, it) != PackageManager.PERMISSION_GRANTED
        }

        // Nếu tất cả quyền đã được cấp → gọi callback
        if (permissionsToRequest.isEmpty()) {
            onPermissionsGranted()
            return
        }

        // Đăng ký launcher để gọi system permission dialog
        val requestPermissionLauncher: ActivityResultLauncher<Array<String>> =
            activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                val allGranted = result.all { it.value }
                if (allGranted) {
                    onPermissionsGranted()
                } else {
                    Toast.makeText(
                        activity,
                        "Bạn đã từ chối quyền. Ứng dụng sẽ thoát.",
                        Toast.LENGTH_LONG
                    ).show()
                    activity.finish() // ❌ Thoát app nếu người dùng từ chối
                }
            }

        // Gọi system permission dialog ngay
        requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
    }
}
