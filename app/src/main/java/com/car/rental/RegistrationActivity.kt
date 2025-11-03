package com.car.rental

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.car.rental.admin.AdminDashboardActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.car.rental.FirebaseConfig
import java.util.*

class RegistrationActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var fullNameEditText: TextInputEditText
    private lateinit var birthdateEditText: TextInputEditText
    private lateinit var addressEditText: TextInputEditText
    private lateinit var emailEditText: TextInputEditText
    private lateinit var passwordEditText: TextInputEditText
    private lateinit var confirmPasswordEditText: TextInputEditText
    private lateinit var registerButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registration)

        // Initialize Firebase
        auth = FirebaseAuth.getInstance()

        // Match your XML IDs
        fullNameEditText = findViewById(R.id.etFullName)
        birthdateEditText = findViewById(R.id.etBirthdate)
        addressEditText = findViewById(R.id.etAddress)
        emailEditText = findViewById(R.id.etEmail)
        passwordEditText = findViewById(R.id.etPassword)
        confirmPasswordEditText = findViewById(R.id.etConfirmPassword)
        registerButton = findViewById(R.id.btnRegister)

        // DatePicker for Birthdate
        birthdateEditText.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePicker = DatePickerDialog(this, { _, y, m, d ->
                val formattedDate = "${m + 1}/$d/$y"
                birthdateEditText.setText(formattedDate)
            }, year, month, day)

            datePicker.show()
        }

        registerButton.setOnClickListener {
            val fullName = fullNameEditText.text.toString().trim()
            val birthdate = birthdateEditText.text.toString().trim()
            val address = addressEditText.text.toString().trim()
            val email = emailEditText.text.toString().trim()
            val password = passwordEditText.text.toString().trim()
            val confirmPassword = confirmPasswordEditText.text.toString().trim()

            if (fullName.isEmpty() || birthdate.isEmpty() || address.isEmpty() ||
                email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()
            ) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password != confirmPassword) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Create user with Firebase Auth
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        val userId = auth.currentUser?.uid ?: return@addOnCompleteListener

                        // Check if user is admin based on email
                        val isAdmin = isAdminEmail(email)

                        val userMap = mapOf(
                            "fullName" to fullName,
                            "birthdate" to birthdate,
                            "address" to address,
                            "email" to email,
                            "isAdmin" to isAdmin,
                            "role" to if (isAdmin) "admin" else "user",
                            "createdAt" to System.currentTimeMillis()
                        )

                        // Store user details in Realtime Database
                        FirebaseConfig.db().getReference("users")
                            .child(userId)
                            .setValue(userMap)
                            .addOnSuccessListener {
                                val roleMessage = if (isAdmin) "Admin account created successfully!" else "Registration successful!"
                                Toast.makeText(this, roleMessage, Toast.LENGTH_SHORT).show()

                                // Auto-login and redirect based on role
                                val user = auth.currentUser
                                if (user != null) {
                                    val intent = if (isAdmin) {
                                        Intent(this, AdminDashboardActivity::class.java)
                                    } else {
                                        Intent(this, MainActivity::class.java)
                                    }
                                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                    startActivity(intent)
                                    finish()
                                }
                            }
                            .addOnFailureListener {
                                Toast.makeText(this, "Failed to save user data.", Toast.LENGTH_SHORT).show()
                            }

                    } else {
                        Toast.makeText(
                            this,
                            "Registration failed: ${task.exception?.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
        }
    }

    /**
     * Checks if the email belongs to an admin account
     * @param email The email address to check
     * @return true if the email is an admin email, false otherwise
     */
    private fun isAdminEmail(email: String): Boolean {
        val adminEmails = listOf(
            "admin@carrental.com",
            "admin@gmail.com",
            "admin@carrental.com.ph",
            "admin@rental.com"
        )
        return adminEmails.contains(email.lowercase())
    }
}
