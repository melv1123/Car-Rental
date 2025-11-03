package com.car.rental

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.navigation.NavigationView
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.car.rental.FirebaseConfig
import java.util.*

class ProfileActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView
    private lateinit var toolbar: Toolbar

    private lateinit var auth: FirebaseAuth
    private lateinit var fullNameEditText: TextInputEditText
    private lateinit var birthdateEditText: TextInputEditText
    private lateinit var addressEditText: TextInputEditText
    private lateinit var emailEditText: TextInputEditText
    private lateinit var saveButton: MaterialButton
    private lateinit var navUserEmail: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.nav_view)
        toolbar = findViewById(R.id.toolbar)

        // Set up toolbar
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.ic_menu)

        // Set up navigation drawer
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()
        navigationView.setNavigationItemSelectedListener(this)

        // Hide admin panel for non-admin users
        try {
            val adminItem = navigationView.menu.findItem(R.id.nav_admin_panel)
            adminItem?.isVisible = isAdminUser()
        } catch (_: Exception) {
            // ignore if menu item not present
        }

        val headerView = navigationView.getHeaderView(0)
        navUserEmail = headerView.findViewById(R.id.nav_user_email)

        // Initialize views
        fullNameEditText = findViewById(R.id.etFullName)
        birthdateEditText = findViewById(R.id.etBirthdate)
        addressEditText = findViewById(R.id.etAddress)
        emailEditText = findViewById(R.id.etEmail)
        saveButton = findViewById(R.id.btnSaveChanges)

        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        navUserEmail.text = user.email
        emailEditText.setText(user.email)

        // Set profile email in header
        val tvProfileEmail = findViewById<TextView>(R.id.tvProfileEmail)
        tvProfileEmail?.text = user.email

        val userRef = FirebaseConfig.db().getReference("users").child(user.uid)
        userRef.get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                fullNameEditText.setText(snapshot.child("fullName").value?.toString() ?: "")
                birthdateEditText.setText(snapshot.child("birthdate").value?.toString() ?: "")
                addressEditText.setText(snapshot.child("address").value?.toString() ?: "")
            }
        }

        // Date Picker for Birthdate
        birthdateEditText.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePicker = DatePickerDialog(this, { _, y, m, d ->
                birthdateEditText.setText("${m + 1}/$d/$y")
            }, year, month, day)
            datePicker.show()
        }

        // Save Profile Updates
        saveButton.setOnClickListener {
            val updatedData = mapOf(
                "fullName" to fullNameEditText.text.toString().trim(),
                "birthdate" to birthdateEditText.text.toString().trim(),
                "address" to addressEditText.text.toString().trim()
            )

            userRef.updateChildren(updatedData)
                .addOnSuccessListener {
                    Toast.makeText(this, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Failed to update profile", Toast.LENGTH_SHORT).show()
                }
        }
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_home -> startActivity(Intent(this, MainActivity::class.java))
            R.id.nav_profile -> drawerLayout.closeDrawer(GravityCompat.START)
            R.id.nav_booking -> startActivity(Intent(this, UserBookingsActivity::class.java))
            R.id.nav_contact -> Toast.makeText(this, "Contact feature coming soon!", Toast.LENGTH_SHORT).show()
            R.id.nav_admin_panel -> {
                if (isAdminUser()) {
                    startActivity(Intent(this, com.car.rental.admin.AdminDashboardActivity::class.java))
                } else {
                    Toast.makeText(this, "Access denied. Admin only.", Toast.LENGTH_SHORT).show()
                }
            }
            R.id.nav_logout -> {
                auth.signOut()
                Toast.makeText(this, "Logged out!", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }

    private fun isAdminUser(): Boolean {
        val currentUser = auth.currentUser
        val adminEmails = listOf("admin@carrental.com", "admin@gmail.com")
        return currentUser?.email?.let { adminEmails.contains(it.lowercase()) } ?: false
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            drawerLayout.openDrawer(GravityCompat.START)
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
