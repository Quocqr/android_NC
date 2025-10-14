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
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private val TAG = "MainActivityPreCheck"

    private lateinit var auth: FirebaseAuth
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var hasNavigated = false // Biến cờ để đảm bảo chỉ chuyển màn hình 1 lần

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
        createAuthStateListener()

        // Yêu cầu quyền và bắt đầu quá trình
        PermissionsUtil.requestEssentialPermissions(this) {
            if (isNetworkAvailable(this)) {
                Log.d(TAG, "Mạng có sẵn. Bắt đầu đăng nhập ẩn danh...")
                // Bắt đầu đăng nhập, AuthStateListener sẽ xử lý phần còn lại
                auth.signInAnonymously().addOnFailureListener { exception ->
                    Log.e(TAG, "Đăng nhập ẩn danh thất bại!", exception)
                    Toast.makeText(this, "Lỗi xác thực, không thể tiếp tục.", Toast.LENGTH_LONG).show()
                    finish()
                }
            } else {
                Toast.makeText(this, "Không có kết nối mạng.", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun createAuthStateListener() {
        authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            // Khi người dùng đã đăng nhập ẩn danh thành công và chưa chuyển màn hình
            if (user != null && !hasNavigated) {
                hasNavigated = true // Đánh dấu đã chuyển màn hình
                Log.d(TAG, "AuthStateListener: User đã được xác thực ẩn danh! UID: ${user.uid}. Chuyển đến LoginActivity.")

                // Chuyển ngay đến LoginActivity và đóng màn hình hiện tại
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        authStateListener?.let { auth.addAuthStateListener(it) }
    }

    override fun onStop() {
        super.onStop()
        authStateListener?.let { auth.removeAuthStateListener(it) }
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

    // Hàm checkFirebaseConnection đã được xóa hoàn toàn
}