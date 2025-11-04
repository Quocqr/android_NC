package com.example.sonicpost.ui.main

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.sonicpost.R
import com.example.sonicpost.utils.PermissionsUtil
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.lifecycleScope // Cần import nếu chưa có
import com.example.sonicpost.ui.HomeFeedActivity
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private val TAG = "MainActivityPreCheck"

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        auth = FirebaseAuth.getInstance()


        // Yêu cầu quyền và bắt đầu quá trình
        PermissionsUtil.requestEssentialPermissions(this) {
            if (isNetworkAvailable(this)) {
                Log.d(TAG, "Mạng có sẵn")
                // Kiểm tra xem người dùng đã đăng nhập từ trước chưa
                val currentUser = auth.currentUser
                if (currentUser != null) {
                    // ...

                    // dùng để test
                     //signOut() // Gọi hàm mới ở đây nếu bạn muốn test

                    // chính thức
                    startActivity(Intent(this, HomeFeedActivity::class.java))
                    finish()
                }else{
                    // chuyên sang màn hình login
                    startActivity(Intent(this, LoginActivity::class.java))
                    finish()
                }

            } else {

                Toast.makeText(this, "Không có kết nối mạng.", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
    private fun signOut() {
        lifecycleScope.launch {
            // 1. Đăng xuất khỏi Firebase
            auth.signOut()

            // 2. Đăng xuất khỏi Credential Manager (Google)
            try {
                val credentialManager = CredentialManager.create(this@MainActivity)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear credential state", e)
            }

            // 3. Quay về màn hình Login
            startActivity(Intent(this@MainActivity, LoginActivity::class.java))
            finish()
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
}