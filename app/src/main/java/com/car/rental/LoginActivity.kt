package com.car.rental

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.car.rental.admin.AdminDashboardActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

class LoginActivity : AppCompatActivity() {

    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var btnLogin: MaterialButton
    private lateinit var btnRegister: TextView
    private lateinit var btnForgotPassword: TextView
    private lateinit var progressBar: ProgressBar

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()

        // Initialize views
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)
        btnRegister = findViewById(R.id.btnRegister)
        btnForgotPassword = findViewById(R.id.btnForgotPassword)
        progressBar = findViewById(R.id.progressBar)

        // Click listeners
        btnLogin.setOnClickListener { loginUser() }

        btnRegister.setOnClickListener {
            startActivity(Intent(this, RegistrationActivity::class.java))
        }

        btnForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }

        // Auto-login if user already authenticated
        auth.currentUser?.let { user ->
            redirectUserBasedOnRole(user)
        }
    }

    private fun loginUser() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        when {
            email.isEmpty() -> {
                etEmail.error = "Please enter email"
                etEmail.requestFocus()
            }
            password.isEmpty() -> {
                etPassword.error = "Please enter password"
                etPassword.requestFocus()
            }
            password.length < 6 -> {
                etPassword.error = "Password should be at least 6 characters"
                etPassword.requestFocus()
            }
            else -> {
                progressBar.visibility = View.VISIBLE
                btnLogin.isEnabled = false

                auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this) { task ->
                        progressBar.visibility = View.GONE
                        btnLogin.isEnabled = true

                        if (task.isSuccessful) {
                            val user = auth.currentUser
                            if (user != null) {
                                showToast("Login successful!")
                                redirectUserBasedOnRole(user)
                            }
                        } else {
                            showToast("Login failed: ${task.exception?.message}")
                        }
                    }
            }
        }
    }

    /**
     * Checks if the user is an admin based on their email address
     * @param user The Firebase user to check
     * @return true if the user is an admin, false otherwise
     */
    private fun isAdminUser(user: FirebaseUser?): Boolean {
        if (user == null) return false

        // List of admin emails
        val adminEmails = listOf(
            "admin@carrental.com",
            "admin@gmail.com",
            "admin@carrental.com.ph",
            "admin@rental.com"
        )

        val userEmail = user.email?.lowercase() ?: return false
        return adminEmails.contains(userEmail)
    }

    /**
     * Redirects the user to the appropriate activity based on their role
     * @param user The Firebase user to redirect
     */
    private fun redirectUserBasedOnRole(user: FirebaseUser) {
        val intent = if (isAdminUser(user)) {
            // Redirect to Admin Dashboard if user is admin
            Intent(this, AdminDashboardActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        } else {
            // Redirect to Main Activity if user is regular user
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        }

        startActivity(intent)
        finish()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
