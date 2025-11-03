package com.car.rental

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.car.rental.admin.AdminDashboardActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.FirebaseDatabase
import com.car.rental.FirebaseConfig

class MainActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView
    private lateinit var toolbar: Toolbar
    private lateinit var btnBrowseCars: MaterialButton
    private lateinit var navUserEmail: TextView

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private var currentUser: FirebaseUser? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // ✅ Initialize Firebase
        auth = FirebaseAuth.getInstance()
        database = FirebaseConfig.db()
        currentUser = auth.currentUser

        // ✅ Initialize Views
        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.nav_view)
        toolbar = findViewById(R.id.toolbar)
        btnBrowseCars = findViewById(R.id.btnBrowseCars)

        // ✅ Navigation header view (email text)
        val headerView = navigationView.getHeaderView(0)
        navUserEmail = headerView.findViewById(R.id.nav_user_email)

        // ✅ Display user email or guest
        navUserEmail.text = currentUser?.email ?: "Guest User"

        // ✅ Setup Toolbar
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.ic_menu)

        // ✅ Drawer toggle setup
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()
        navigationView.setNavigationItemSelectedListener(this)

        // ✅ Show/Hide Admin Panel based on user role
        try {
            val adminItem = navigationView.menu.findItem(R.id.nav_admin_panel)
            adminItem?.isVisible = isAdminUser()
        } catch (_: Exception) {
            // ignore if menu item not present
        }

        // ✅ Browse Cars Button
        btnBrowseCars.setOnClickListener {
            if (currentUser != null) {
                val intent = Intent(this, BrowseCarsActivity::class.java)
                startActivity(intent)
            } else {
                Toast.makeText(this, "Please log in to browse cars.", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, LoginActivity::class.java))
            }
        }

        // ✅ Handle Back Button (Drawer)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    // ✅ Navigation Drawer Item Actions
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_home -> {
                if (this !is MainActivity) {
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
            }

            R.id.nav_booking -> {
                if (this !is BrowseCarsActivity) {
                    startActivity(Intent(this, BrowseCarsActivity::class.java))
                }
            }

            R.id.nav_contact -> {
                Toast.makeText(this, "Contact feature coming soon!", Toast.LENGTH_SHORT).show()
            }

            R.id.nav_profile -> {
                if (this !is ProfileActivity) {
                    startActivity(Intent(this, ProfileActivity::class.java))
                }
            }

            R.id.nav_admin_panel -> {
                // Check if user is admin
                if (isAdminUser()) {
                    startActivity(Intent(this, AdminDashboardActivity::class.java))
                } else {
                    Toast.makeText(this, "Access denied. Admin only.", Toast.LENGTH_SHORT).show()
                }
            }

            R.id.nav_logout -> {
                logoutUser()
            }
        }

        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }

    // ✅ Check if user is admin
    private fun isAdminUser(): Boolean {
        val adminEmails = listOf("admin@carrental.com", "admin@gmail.com")
        return currentUser?.email?.let { adminEmails.contains(it.lowercase()) } ?: false
    }

    // ✅ Proper logout function
    private fun logoutUser() {
        try {
            auth.signOut()
            Toast.makeText(this, "Logged out successfully!", Toast.LENGTH_SHORT).show()

            // Clear back stack so user can't go back to MainActivity
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "Logout failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}

// ✅ User data class (unchanged)
data class User(
    val fullName: String = "",
    val email: String = "",
    val password: String = "", // Empty for Firebase Auth users
    val uid: String = "", // Firebase Auth UID
    val createdAt: Long = System.currentTimeMillis(),
    val lastLogin: Long = System.currentTimeMillis()
)
