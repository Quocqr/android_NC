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
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.util.Log as log
import com.google.firebase.auth.FirebaseUser
class RegisterActivity : AppCompatActivity() {

    // SỬA LỖI: Gom hết các biến lateinit lên đầu để dễ quản lý
    private lateinit var userRepository: UserRepository
    private lateinit var inputName: TextInputEditText
    private lateinit var inputEmail: TextInputEditText
    private lateinit var inputPassword: TextInputEditText
    private lateinit var inputConfirmPassword: TextInputEditText
    private lateinit var registerButton: Button
    private lateinit var registerGoogle: Button
    private lateinit var loginLink: TextView
    private lateinit var credentialManager: CredentialManager
    private lateinit var auth: FirebaseAuth


    private val TAG = "GoogleSignIn"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // enableEdgeToEdge() // Dòng này có thể không cần thiết nếu bạn đã xử lý padding
        setContentView(R.layout.activity_register)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        //  Khởi tạo tất cả các biến cần thiết tại đây
        initializeViews()
        initializeFirebase()
        initializeGoogleSignIn()

        // Gán sự kiện click
        setupClickListeners()
    }

    private fun initializeViews() {
        inputName = findViewById(R.id.InputName)
        inputEmail = findViewById(R.id.InputEmail)
        inputPassword = findViewById(R.id.InputPassword)
        inputConfirmPassword = findViewById(R.id.InputConfirmPassword)
        registerButton = findViewById(R.id.RegisterButton)
        registerGoogle = findViewById(R.id.RegisterGoogle)
        loginLink = findViewById(R.id.LoginLink)
    }

    private fun initializeFirebase() {
        auth = FirebaseAuth.getInstance()
        userRepository = UserRepository()  //Khởi tạo UserRepository
    }

    private fun initializeGoogleSignIn() {
        credentialManager = CredentialManager.create(this)
    }

    private fun setupClickListeners() {
        registerButton.setOnClickListener {
            handleRegisterWithEmail()
        }

        // SỬA LẠI HOÀN TOÀN SỰ KIỆN CLICK NÀY
        registerGoogle.setOnClickListener {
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

                    val result = credentialManager.getCredential(
                        context = this@RegisterActivity,
                        request = request
                    )

                    val credential = result.credential
                    if (credential is GoogleIdTokenCredential) {
                        firebaseAuthWithGoogle(credential.idToken)
                    } else {
                        log.w(TAG, "Credential type is not GoogleIdTokenCredential")
                        Toast.makeText(this@RegisterActivity, "Lỗi đăng ký Google.", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: GetCredentialException) {
                    log.w(TAG, "GetCredentialException", e)
                    //Toast.makeText(this@RegisterActivity, "Đăng ký Google bị hủy hoặc thất bại.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        loginLink.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun handleRegisterWithEmail() {
        val name = inputName.text.toString().trim()
        val email = inputEmail.text.toString().trim()
        val password = inputPassword.text.toString()
        val confirmPassword = inputConfirmPassword.text.toString()

        // Validate input fields
        if (name.isEmpty()) {
            inputName.error = "Vui lòng nhập tên"
            return
        }
        if (email.isEmpty()) {
            inputEmail.error = "Vui lòng nhập email"
            return
        }
        if (password.isEmpty()) {
            inputPassword.error = "Vui lòng nhập mật khẩu"
            return
        }
        if (confirmPassword.isEmpty()) {
            inputConfirmPassword.error = "Vui lòng nhập lại mật khẩu"
            return
        }
        if (password != confirmPassword) {
            inputConfirmPassword.error = "Mật khẩu không khớp"
            return
        }

        registerUser(name, email, password)
    }

    private fun registerUser(name: String, email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val firebaseUser = auth.currentUser
                // Thêm một bước kiểm tra để đảm bảo an toàn
                if (firebaseUser == null) {
                    log.e("Register", "User creation successful but currentUser is null.")
                    Toast.makeText(this, "Đã xảy ra lỗi không xác định.", Toast.LENGTH_LONG).show()
                    return@addOnCompleteListener
                }

                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()

                // Cập nhật profile. Dù thành công hay thất bại, ta vẫn sẽ tiến hành lưu vào Firestore.
                firebaseUser.updateProfile(profileUpdates).addOnCompleteListener { updateTask ->
                    if (!updateTask.isSuccessful) {
                        // Ghi log cảnh báo nếu cập nhật profile thất bại, nhưng không dừng lại.
                        log.w("Register", "Failed to update user profile.", updateTask.exception)
                    } else {
                        log.d("Register", "User profile updated successfully.")
                    }

                    // SỬA LỖI: Luôn khởi chạy coroutine để lưu vào Firestore sau khi việc cập nhật profile hoàn tất.
                    // Bằng cách này, `saveUserToFirestore` luôn được gọi trong một coroutine scope hợp lệ.
                    lifecycleScope.launch {
                        if (saveUserToFirestore(firebaseUser)) {
                            // Lưu thành công -> Điều hướng
                            Toast.makeText(this@RegisterActivity, "Đăng ký thành công", Toast.LENGTH_SHORT).show()
                            goToHomeActivity()
                        } else {
                            // Lưu thất bại -> Hiển thị lỗi
                            Toast.makeText(this@RegisterActivity, "Lỗi khi lưu thông tin người dùng", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } else {
                log.w("Register", "createUserWithEmail:failure", task.exception)
                Toast.makeText(this, "Đăng ký thất bại: ${task.exception?.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val firebaseUser = auth.currentUser
                    if (firebaseUser != null) {
                        lifecycleScope.launch {
                            if (saveUserToFirestore(firebaseUser)) {
                                Toast.makeText(this@RegisterActivity, "Đăng nhập và lưu thông tin thành công", Toast.LENGTH_SHORT).show()
                                goToHomeActivity()
                            } else {
                                Toast.makeText(this@RegisterActivity, "Lỗi khi lưu thông tin người dùng", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                    log.w(TAG, "signInWithCredential:failure", task.exception)
                    Toast.makeText(this, "Xác thực Firebase thất bại.", Toast.LENGTH_SHORT).show()
                }
            }
         }
    }

    // Sửa đổi trong RegisterActivity.kt
    private suspend fun saveUserToFirestore(firebaseUser: FirebaseUser): Boolean {

        val newUser = User(
            uid = firebaseUser.uid,
            email = firebaseUser.email ?: "",
            name = firebaseUser.displayName ?: "",
            avatar = firebaseUser.photoUrl?.toString() ?: ""
        )

        return withContext(Dispatchers.IO) {
            try {
                val user = userRepository.getUserById(firebaseUser.uid)
                if (user != null) {
                    //log.d("Register", "User already exists in Firestore")
                    return@withContext true // Trả về true
                }
                val newUserId = userRepository.addUser(newUser)
                if (newUserId != null) {
                    log.d("Register", "User added to Firestore successfully")
                    true // Trả về true nếu thành công
                } else {
                    log.e("Register", "Failed to add user to Firestore, addUser returned null")
                    false // Trả về false nếu thất bại
                }
            } catch (e: Exception) {
                log.e("Register", "Exception when adding user to Firestore", e)
                false // Trả về false nếu có lỗi
            }
        }
    }

    private fun goToHomeActivity() {
        val intent = Intent(this@RegisterActivity, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}