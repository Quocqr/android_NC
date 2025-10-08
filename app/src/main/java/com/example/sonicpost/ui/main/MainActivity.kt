package com.example.sonicpost.ui.main

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import com.google.firebase.database.FirebaseDatabase
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.sonicpost.R
import com.example.sonicpost.utils.PermissionsUtil

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        PermissionsUtil.requestEssentialPermissions(this){
            if (isNetworkAvailable(this)){
                checkFirebaseConnection { isConnected ->
                    if (isConnected) {
                        Toast.makeText(this, "Kết nối đến máy chủ thành công.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(
                            this,
                            "Không thể kết nối đến máy chủ. Vui lòng kiểm tra kết nối mạng.",
                            Toast.LENGTH_LONG
                        ).show()
                        finish()
                    }
                }
            } else {
                Toast.makeText(
                    this,
                    "Không có kết nối mạng. Vui lòng kiểm tra kết nối mạng.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }
    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false

        return when {
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }
    fun checkFirebaseConnection(onResult: (Boolean) -> Unit) {
        val database = FirebaseDatabase.getInstance()
        val connectedRef = database.getReference(".info/connected")
        connectedRef.get().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }
}