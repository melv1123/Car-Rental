package com.car.rental

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var btnResetPassword: Button
    private lateinit var btnBackToLogin: TextView // ← FIXED HERE
    private lateinit var progressBar: ProgressBar

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forgot_password)

        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()

        // Initialize views
        etEmail = findViewById(R.id.etEmail)
        btnResetPassword = findViewById(R.id.btnResetPassword)
        btnBackToLogin = findViewById(R.id.btnBackToLogin) // ← FIXED HERE
        progressBar = findViewById(R.id.progressBar)

        // Set click listeners
        btnResetPassword.setOnClickListener {
            resetPassword()
        }

        btnBackToLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun resetPassword() {
        val email = etEmail.text.toString().trim()

        when {
            email.isEmpty() -> {
                etEmail.error = "Please enter email"
                etEmail.requestFocus()
            }
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                etEmail.error = "Please enter a valid email"
                etEmail.requestFocus()
            }
            else -> {
                progressBar.visibility = android.view.View.VISIBLE
                btnResetPassword.isEnabled = false

                auth.sendPasswordResetEmail(email)
                    .addOnCompleteListener(this) { task ->
                        progressBar.visibility = android.view.View.GONE
                        btnResetPassword.isEnabled = true

                        if (task.isSuccessful) {
                            showToast("Password reset email sent successfully!")
                            showToast("Please check your email for further instructions.")
                            startActivity(Intent(this, LoginActivity::class.java))
                            finish()
                        } else {
                            showToast("Failed to send reset email: ${task.exception?.message}")
                        }
                    }
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
