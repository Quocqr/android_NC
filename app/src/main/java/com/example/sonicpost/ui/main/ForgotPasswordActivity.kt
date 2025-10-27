package com.example.sonicpost.ui.main

import android.os.Bundle
import android.os.CountDownTimer
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.sonicpost.R
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth

class ForgotPasswordActivity : AppCompatActivity() {
    private lateinit var email : TextInputEditText
    private lateinit var send : Button
    private lateinit var back : ImageButton
    private lateinit var textcountDown: TextView
    private var countDownTimer: CountDownTimer? = null
    private val countdownDuration: Long = 60000
    private lateinit var auth : FirebaseAuth
    private  val TAG = "ForgotPasswordActivity"
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_forgot_password)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        initializeViews()
        setupClickListeners()

    }
    // khai báo biến
    private fun initializeViews(){
        email = findViewById(R.id.etEmail)
        send = findViewById(R.id.btnSend)
        back = findViewById(R.id.back_button)
        textcountDown = findViewById(R.id.tvCountdownTimer)
        auth = FirebaseAuth.getInstance()

    }
    private fun setupClickListeners(){
        back.setOnClickListener {
            onBackPressed()
        }
        send.setOnClickListener {
            val emailtext = email.text.toString()
            if (validateEmail(emailtext)) {
                sendPasswordResetEmail(emailtext)

            }

        }

    }
    private fun validateEmail(emailtext: String): Boolean {
        if (emailtext.isEmpty()) {
            email.error = "Email không được để trống"
            return false
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(emailtext).matches()) {
            email.error = "Email không hợp lệ"
            return false
        }
        email.error = null // Xóa lỗi nếu hợp lệ
        return true
    }
    private fun sendPasswordResetEmail(emailText: String) {
        send.isEnabled = false
        auth.sendPasswordResetEmail(emailText)
            .addOnCompleteListener { task ->
                if(task.isSuccessful){
                    Log.d(TAG, "Email sent.")
                    Toast.makeText(this@ForgotPasswordActivity, "đã gửi email thành công", Toast.LENGTH_SHORT).show()
                    startCountdown()
                }
                else{
                    Log.w(TAG, "sendPasswordResetEmail:failure", task.exception)
                    Toast.makeText(this@ForgotPasswordActivity, "email không đúng không tồn tai ", Toast.LENGTH_SHORT).show()
                }
            }
    }
    private fun startCountdown (){
        countDownTimer?.cancel()
        textcountDown.visibility= View.VISIBLE
        // vô hiêuj hóa nút gửi
        send.isEnabled = false
        // Khởi tạo và bắt đầu đếm ngược
        countDownTimer = object : CountDownTimer(countdownDuration, 1000){
            override fun onTick(millisUntilFinished: Long) {
                val secondsRemaining = millisUntilFinished / 1000
                textcountDown.text = "Bạn có thể gửi lại sau $secondsRemaining s"
            }
            override fun onFinish() {
                textcountDown.visibility = View.GONE
                send.isEnabled = true
            }

        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}