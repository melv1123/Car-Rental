package com.car.rental.admin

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
import com.car.rental.R
import com.car.rental.MainActivity
import com.car.rental.LoginActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.car.rental.FirebaseConfig
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdminDashboardActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView
    private lateinit var toolbar: Toolbar
    private lateinit var navUserEmail: TextView
    private lateinit var cardAddCar: MaterialCardView
    private lateinit var cardManageCars: MaterialCardView
    private lateinit var cardViewBookings: MaterialCardView
    private lateinit var cardViewUsers: MaterialCardView
    private lateinit var tvTotalCars: TextView
    private lateinit var tvAvailableCars: TextView
    private lateinit var tvTotalBookings: TextView

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private var currentUser: FirebaseUser? = null
    private var carsListener: ValueEventListener? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_dashboard)

        // Initialize Firebase
        auth = FirebaseAuth.getInstance()
        database = FirebaseConfig.db()
        currentUser = auth.currentUser

        // Check if user is admin
        if (currentUser == null || !isAdminUser()) {
            Toast.makeText(this, "Access denied. Admin only.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Initialize Views
        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.nav_view)
        toolbar = findViewById(R.id.toolbar)
        cardAddCar = findViewById(R.id.cardAddCar)
        cardManageCars = findViewById(R.id.cardManageCars)
        cardViewBookings = findViewById(R.id.cardViewBookings)
        cardViewUsers = findViewById(R.id.cardViewUsers)
        tvTotalCars = findViewById(R.id.tvTotalCars)
        tvAvailableCars = findViewById(R.id.tvAvailableCars)
        tvTotalBookings = findViewById(R.id.tvTotalBookings)

        // Navigation header view
        val headerView = navigationView.getHeaderView(0)
        navUserEmail = headerView.findViewById(R.id.nav_user_email)
        navUserEmail.text = currentUser?.email ?: "Admin"

        // Setup Toolbar
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Admin Dashboard"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.ic_menu)

        // Drawer toggle setup
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()
        navigationView.setNavigationItemSelectedListener(this)

        // Card Click Listeners
        cardAddCar.setOnClickListener {
            startActivity(Intent(this, AddCarActivity::class.java))
        }

        cardManageCars.setOnClickListener {
            startActivity(Intent(this, ManageCarsActivity::class.java))
        }

        cardViewBookings.setOnClickListener {
            startActivity(Intent(this, ManageBookingsActivity::class.java))
        }

        cardViewUsers.setOnClickListener {
            Toast.makeText(this, "Users management coming soon!", Toast.LENGTH_SHORT).show()
        }

        // Load statistics
        loadStatistics()

        // Handle Back Button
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

    private fun loadStatistics() {
        val carsRef = database.getReference("cars")

        // Use single value event to avoid persistent listener that can cause ANR
        carsRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Process data in background thread to avoid blocking UI
                coroutineScope.launch {
                    val stats = withContext(Dispatchers.Default) {
                        var totalCars = 0
                        var availableCars = 0

                        // Process snapshot off main thread
                        for (carSnapshot in snapshot.children) {
                            totalCars++
                            val isAvailable = carSnapshot.child("isAvailable").getValue(Boolean::class.java) ?: false
                            if (isAvailable) {
                                availableCars++
                            }
                        }

                        Pair(totalCars, availableCars)
                    }

                    // Update UI on main thread
                    tvTotalCars.text = stats.first.toString()
                    tvAvailableCars.text = stats.second.toString()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@AdminDashboardActivity, "Failed to load statistics", Toast.LENGTH_SHORT).show()
            }
        })

        val bookingsRef = database.getReference("bookings")
        bookingsRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                tvTotalBookings.text = snapshot.childrenCount.toString()
            }

            override fun onCancelled(error: DatabaseError) {
                tvTotalBookings.text = "0"
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        // Clean up listener to prevent memory leaks
        carsListener?.let {
            database.getReference("cars").removeEventListener(it)
        }
    }

    private fun isAdminUser(): Boolean {
        // Check if user email is in admin list
        // For now, you can hardcode admin emails or check in database
        val adminEmails = listOf("admin@carrental.com", "admin@gmail.com")
        return currentUser?.email?.let { adminEmails.contains(it.lowercase()) } ?: false
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_home -> {
                if (this !is AdminDashboardActivity) {
                    startActivity(Intent(this, AdminDashboardActivity::class.java))
                    finish()
                }
            }
            R.id.nav_admin_panel -> {
                // Already on admin panel
            }
            R.id.nav_logout -> {
                logoutUser()
            }
            R.id.nav_user_mode -> {
                // Switch to user mode
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
        }
        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }

    private fun logoutUser() {
        try {
            auth.signOut()
            Toast.makeText(this, "Logged out successfully!", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "Logout failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}

