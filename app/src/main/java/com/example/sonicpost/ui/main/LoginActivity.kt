package com.example.sonicpost.ui.main

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.UserRepository
import com.example.sonicpost.data.model.User
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.gms.common.api.ApiException
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import android.util.Log as log

class LoginActivity : AppCompatActivity() {

    // --- Khai báo biến ---
    private lateinit var inputEmail: TextInputEditText
    private lateinit var inputPassword: TextInputEditText
    private lateinit var forgotPassword: TextView
    private lateinit var loginButton: Button
    private lateinit var loginGoogle: Button
    private lateinit var registerLink: TextView

    private lateinit var auth: FirebaseAuth

    private lateinit var credentialManager: CredentialManager

    private lateinit var userRepository: UserRepository

    private val TAG = "GoogleSignIn"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // --- Gọi các hàm khởi tạo ---
        initializeViews()
        initializeFirebase()
        initializeGoogleSignIn()
        setupClickListeners()
    }


    // --- Các hàm khởi tạo ---
    private fun initializeViews() {
        // SỬA LỖI: Đổi kiểu thành TextInputEditText để khớp với XML
        inputEmail = findViewById(R.id.InputEmail)
        inputPassword = findViewById(R.id.InputPassword)
        forgotPassword = findViewById(R.id.ForgotPassword)
        loginButton = findViewById(R.id.LoginButton)
        loginGoogle = findViewById(R.id.LoginGoogle)
        registerLink = findViewById(R.id.RegisterLink)
    }

    private fun initializeFirebase() {
        auth = FirebaseAuth.getInstance()
        userRepository = UserRepository()
    }

    private fun initializeGoogleSignIn() {
        credentialManager = CredentialManager.create(this)
    }


    // --- Gán sự kiện click ---
    private fun setupClickListeners() {
        registerLink.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        loginButton.setOnClickListener {
            handleEmailPasswordLogin()
        }
        forgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }

        // login google
        loginGoogle.setOnClickListener {
            // Khởi chạy coroutine để gọi Credential Manager
            lifecycleScope.launch {
                try {
                    // 1. Tạo tùy chọn đăng nhập Google (Google ID Option)
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false) // false = hiển thị tất cả tài khoản Google trên máy
                        .setServerClientId(getString(R.string.default_web_client_id))
                        .build()

                    // 2. Xây dựng yêu cầu GetCredentialRequest
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption) // Thêm tùy chọn Google vào yêu cầu
                        .build()

                    // 3. Gọi API (thay thế cho signInLauncher.launch)
                    val result = credentialManager.getCredential(
                        context = this@LoginActivity,
                        request = request
                    )

                    // 4. Xử lý kết quả
                    val credential = result.credential
                    if (credential is GoogleIdTokenCredential) {
                        val idToken = credential.idToken

                        // gọi hàm kiểm tra dã liên kết với google chưa

                            // Gọi hàm cũ của bạn với idToken lấy được
                        firebaseAuthWithGoogle(idToken)


                    } else {
                        log.w(TAG, "Credential type is not GoogleIdTokenCredential")
                        Toast.makeText(this@LoginActivity, "Lỗi đăng nhập Google.", Toast.LENGTH_SHORT).show()
                    }

                } catch (e: GetCredentialException) {
                    // Xử lý các lỗi, ví dụ như người dùng nhấn "Hủy"
                    log.w(TAG, "GetCredentialException", e)
                    Toast.makeText(this@LoginActivity, "Đăng nhập Google bị hủy hoặc thất bại.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // --- Các hàm xử lý logic ---
    // hàm sử lý đăng nhập bằng email và mật khẩu
    private fun handleEmailPasswordLogin() {
        val email = inputEmail.text.toString().trim()
        val password = inputPassword.text.toString()

        if (email.isEmpty()) {
            inputEmail.error = "Vui lòng nhập email"
            return
        }
        if (password.isEmpty()) {
            inputPassword.error = "Vui lòng nhập mật khẩu"
            return
        }

        // SỬA LỖI: Sửa lại hàm login cho đúng cách hoạt động bất đồng bộ
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    // Đăng nhập thành công, cập nhật UI
                    log.d("login", "signInWithEmail:success")
                    val user = auth.currentUser
                    // kiểm tra đã tồn tại trong user đã tồn tại trong Firestore
                    if(user!=null) {
                        updateUI()
                    }

                } else {
                    // Nếu đăng nhập thất bại, hiển thị thông báo.
                    log.w("login", "signInWithEmail:failure", task.exception)
                    Toast.makeText(
                        this@LoginActivity, "Đăng nhập thất bại ",
                        Toast.LENGTH_SHORT
                    ).show()

                }
            }
    }

    //  Hàm xử lý xác thực với Firebase sau khi đăng nhập Google thành công

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    log.d(TAG, "signInWithCredential:success")
                    val user = auth.currentUser
                    if (user != null) {
                        // Khởi chạy coroutine để xử lý việc với Firestore
                        lifecycleScope.launch {
                            // Gọi hàm suspend và chờ nó hoàn thành
                            checkAndAddUserToFirestore(user)

                            // SAU KHI hoàn thành, mới cập nhật UI và điều hướng
                            updateUI()
                        }
                    }
                } else {
                    log.w(TAG, "signInWithCredential:failure", task.exception)
                    Toast.makeText(this, "Xác thực Firebase thất bại.", Toast.LENGTH_SHORT).show()
                }
            }
    }
// cập nhật ui khi đăng nhập thành công
    private fun updateUI() {
            Toast.makeText(this, "Chào mừng", Toast.LENGTH_SHORT).show()
            // CHÚ Ý: Chuyển sang HomeActivity hoặc MainActivity tùy theo tên bạn đặt
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()

    }
    // kiểm tra người dùng tồn tại trong data không
    private suspend fun checkAndAddUserToFirestore(firebaseUser: FirebaseUser) {
        // Chuyển sang context IO để thực hiện thao tác mạng/database
        withContext(Dispatchers.IO) {
            try {
                val user = userRepository.getUserById(firebaseUser.uid)
                if (user == null) {
                    // Nếu người dùng chưa tồn tại trong Firestore, thêm mới
                    val newUser = User(
                        uid = firebaseUser.uid,
                        email = firebaseUser.email ?: "",
                        name = firebaseUser.displayName ?: "",
                        avatar = firebaseUser.photoUrl?.toString() ?: ""
                    )
                    val newUserId = userRepository.addUser(newUser)
                    if (newUserId == null) {
                        log.e(TAG, "Failed to add user to Firestore")
                    } else {
                        log.d(TAG, "New user added to Firestore with ID: $newUserId")
                    }
                } else {
                    // --- SỬA LỖI: Thêm khối 'else' ---
                    // Người dùng đã tồn tại. Ghi log hoặc không làm gì cả.
                    log.d(TAG, "User ${firebaseUser.uid} already exists.")
                }
            } catch (e: Exception) {
                log.e("Login", "Failed to check/add user in Firestore", e)
                // Ở đây bạn có thể throw lỗi hoặc xử lý để báo cho UI
            }
        }
    }

}