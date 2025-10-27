package com.example.sonicpost.utils

import android.app.Application
import android.content.pm.ApplicationInfo // Cần import dòng này
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class sonicpost : Application() {
    override fun onCreate() {
        super.onCreate()
        // Khởi tạo Firebase
        FirebaseApp.initializeApp(this)

        // Khởi tạo App Check
        val firebaseAppCheck = FirebaseAppCheck.getInstance()

        val isDebuggable = (applicationInfo.flags.and(ApplicationInfo.FLAG_DEBUGGABLE)) != 0


        //  Câu lệnh if này sẽ nhận 'isDebuggable' là true/false
        if (isDebuggable) {
            // Nếu là môi trường DEBUG (phát triển)
            firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        } else {
            // Nếu là môi trường RELEASE (phát hành)
            firebaseAppCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }
    }
}