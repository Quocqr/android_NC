package com.example.sonicpost.ui.main

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.UserRepository
import com.google.firebase.auth.FirebaseAuth




class RegisterActivity : AppCompatActivity() {
    private lateinit var UserRepository: UserRepository
    private lateinit var InputName: EditText
    private lateinit var InputEmail: EditText
    private lateinit var InputPassword: EditText
    private lateinit var InputConfirmPassword: EditText
    private lateinit var RegisterButton: Button
    private lateinit var RegisterGoogle: Button
    private lateinit var LoginLink: TextView
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // khởi tạo
        InputName = findViewById(R.id.InputName)
        InputEmail = findViewById(R.id.InputEmail)
        InputPassword = findViewById(R.id.InputPassword)
        InputConfirmPassword = findViewById(R.id.InputConfirmPassword)
        RegisterButton = findViewById(R.id.RegisterButton)
        RegisterGoogle = findViewById(R.id.RegisterGoogle)
        LoginLink = findViewById(R.id.LoginLink)
        auth = FirebaseAuth.getInstance()

        // sự kiện click
        RegisterButton.setOnClickListener {
            val name = InputName.text.toString()
            val email = InputEmail.text.toString()
            val password = InputPassword.text.toString()
            val confirmPassword = InputConfirmPassword.text.toString()
            val isValid = listOf(
                InputName to name,
                InputEmail to email,
                InputPassword to password,
                InputConfirmPassword to confirmPassword
            ).all { (input, value) ->
                if (value.isEmpty()) {
                    input.error = when (input) {
                        InputName -> "Vui lòng nhập tên"
                        InputEmail -> "Vui lòng nhập email"
                        InputPassword -> "Vui lòng nhập mật khẩu"
                        InputConfirmPassword -> "Vui lòng nhập lại mật khẩu"
                        else -> "Không được để trống"
                    }
                    false
                } else {
                    input.error = null
                    true
                }
            }

            if (!isValid) return@setOnClickListener

            if (password != confirmPassword) {
                InputConfirmPassword.error = "Mật khẩu không khớp"
                return@setOnClickListener
            }
            


        }
    }
}