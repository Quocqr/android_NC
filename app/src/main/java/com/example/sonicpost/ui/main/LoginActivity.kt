package com.example.sonicpost.ui.main

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DisplayContext
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.sonicpost.R
import com.google.firebase.auth.FirebaseAuth
import com.example.sonicpost.data.Repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.util.Log as log


class LoginActivity : AppCompatActivity() {
    private lateinit var InputEmail: EditText
    private lateinit var InputPassword: EditText
    private lateinit var ForgotPassword: TextView
    private lateinit var LoginButton: Button
    private lateinit var LoginGoogle: Button
    private lateinit var RegisterLink: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        InputEmail = findViewById(R.id.InputEmail)
        InputPassword = findViewById(R.id.InputPassword)
        //ForgotPassword = findViewById(R.id.ForgotPassword)
        LoginButton = findViewById(R.id.LoginButton)
        LoginGoogle = findViewById(R.id.LoginGoogle)
        RegisterLink = findViewById(R.id.RegisterLink)

        //sự kiện click
        RegisterLink.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        LoginButton.setOnClickListener {
            //kiểm tra đầu vào
            val email = InputEmail.text.toString()
            val password = InputPassword.text.toString()
            if (email.isEmpty() ) {
                InputEmail.error = "Vui lòng nhập email"
                return@setOnClickListener
            }else{
                InputEmail.error = null
            }
            if (password.isEmpty()) {
                InputPassword.error = "Vui lòng nhập mật khẩu"
                return@setOnClickListener
            }else {
                InputPassword.error = null
            }

            // chinh
            val auth = login(email, password)
            if (auth) {
                startActivity(Intent(this, HomeActivity::class.java))
                finish()
            } else {
                log.e("login", "login failed")
            }

        }

    }
    private  fun login(email: String, password: String): Boolean {
        val auth= FirebaseAuth.getInstance()
            try {
                val user = auth.signInWithEmailAndPassword(email, password)
                if (user.isSuccessful) {
                    return true
                }
                else {
                    return false
                }
            } catch (e: Exception) {
                log.e("login", e.message.toString())
                    return false

            }


    }

}