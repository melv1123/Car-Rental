package com.car.rental

import android.content.Intent
import android.os.Bundle
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.car.rental.FirebaseConfig
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BrowseCarsActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView
    private lateinit var toolbar: Toolbar
    private lateinit var recyclerView: RecyclerView
    private lateinit var carsAdapter: CarBrowseAdapter
    private lateinit var database: FirebaseDatabase
    private val carsList = mutableListOf<Car>()
    private var carsListener: ValueEventListener? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_browse_cars)

        // Initialize Firebase
        database = FirebaseConfig.db()

        // Initialize UI components
        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.nav_view)
        toolbar = findViewById(R.id.toolbar)
        recyclerView = findViewById(R.id.recyclerViewCars)

        // Setup toolbar
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Browse Cars"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.ic_menu)

        // Setup drawer toggle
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

        // Setup RecyclerView
        recyclerView.layoutManager = LinearLayoutManager(this)
        carsAdapter = CarBrowseAdapter(carsList) { car ->
            val intent = Intent(this, BookingFormActivity::class.java).apply {
                putExtra(BookingFormActivity.EXTRA_CAR, car)
            }
            startActivity(intent)
        }
        recyclerView.adapter = carsAdapter

        // Load cars
        loadCars()

        // Handle back button for drawer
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

    private fun loadCars() {
        val carsRef = database.getReference("cars")
        val bookingsRef = database.getReference("bookings")

        // Load bookings first to check availability
        bookingsRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(bookingsSnapshot: DataSnapshot) {
                // Get approved booking car IDs
                val approvedCarIds = mutableSetOf<String>()
                val pendingCarIds = mutableSetOf<String>()

                for (bookingSnapshot in bookingsSnapshot.children) {
                    val booking = bookingSnapshot.getValue(Booking::class.java)
                    if (booking != null) {
                        when (booking.status) {
                            Booking.STATUS_APPROVED -> approvedCarIds.add(booking.carId)
                            Booking.STATUS_PENDING -> pendingCarIds.add(booking.carId)
                        }
                    }
                }

                // Now load cars
                val listener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        coroutineScope.launch {
                            val loadedCars: List<CarWithBookingStatus> = withContext(Dispatchers.Default) {
                                val tempList = mutableListOf<CarWithBookingStatus>()
                                for (carSnapshot in snapshot.children) {
                                    try {
                                        val car = carSnapshot.getValue(Car::class.java)
                                        if (car != null && car.isAvailable) {
                                            // Hide cars with approved bookings
                                            if (!approvedCarIds.contains(car.carId)) {
                                                val hasPendingBooking = pendingCarIds.contains(car.carId)
                                                tempList.add(CarWithBookingStatus(car, hasPendingBooking))
                                            }
                                        }
                                    } catch (e: Exception) {
                                        continue
                                    }
                                }
                                tempList
                            }

                            // Update UI on main thread
                            carsList.clear()
                            carsList.addAll(loadedCars.map { it.car })
                            carsAdapter.setBookingStatuses(loadedCars.associate { it.car.carId to it.hasPendingBooking })
                            carsAdapter.notifyDataSetChanged()
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        Toast.makeText(this@BrowseCarsActivity, "Failed to load cars", Toast.LENGTH_SHORT).show()
                    }
                }
                carsListener = listener
                carsRef.addValueEventListener(listener)
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@BrowseCarsActivity, "Failed to load bookings", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private data class CarWithBookingStatus(val car: Car, val hasPendingBooking: Boolean)

    private fun isAdminUser(): Boolean {
        val currentUser = FirebaseAuth.getInstance().currentUser
        val adminEmails = listOf("admin@carrental.com", "admin@gmail.com")
        return currentUser?.email?.let { adminEmails.contains(it.lowercase()) } ?: false
    }

    override fun onDestroy() {
        super.onDestroy()
        // Clean up listener
        carsListener?.let {
            database.getReference("cars").removeEventListener(it)
        }
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_home -> {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            R.id.nav_booking -> {
                startActivity(Intent(this, UserBookingsActivity::class.java))
            }
            R.id.nav_profile -> {
                startActivity(Intent(this, ProfileActivity::class.java))
            }
            R.id.nav_contact -> {
                Toast.makeText(this, "Contact feature coming soon!", Toast.LENGTH_SHORT).show()
            }
            R.id.nav_admin_panel -> {
                if (isAdminUser()) {
                    startActivity(Intent(this, com.car.rental.admin.AdminDashboardActivity::class.java))
                } else {
                    Toast.makeText(this, "Access denied. Admin only.", Toast.LENGTH_SHORT).show()
                }
            }
            R.id.nav_logout -> {
                FirebaseAuth.getInstance().signOut()
                Toast.makeText(this, "Logged out successfully!", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
        }
        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }

    class CarBrowseAdapter(
        private val cars: List<Car>,
        private val onItemClick: (Car) -> Unit
    ) : RecyclerView.Adapter<CarBrowseAdapter.CarViewHolder>() {

        private val bookingStatuses = mutableMapOf<String, Boolean>()

        fun setBookingStatuses(statuses: Map<String, Boolean>) {
            bookingStatuses.clear()
            bookingStatuses.putAll(statuses)
            notifyDataSetChanged()
        }

        class CarViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivCarImage: ImageView = itemView.findViewById(R.id.ivCarImage)
            val tvBrandModel: TextView = itemView.findViewById(R.id.tvBrandModel)
            val tvYear: TextView = itemView.findViewById(R.id.tvYear)
            val tvPrice: TextView = itemView.findViewById(R.id.tvPrice)
            val tvLocation: TextView = itemView.findViewById(R.id.tvLocation)
            val tvFuelType: TextView = itemView.findViewById(R.id.tvFuelType)
            val tvSeats: TextView = itemView.findViewById(R.id.tvSeats)
            val tvBookingStatus: TextView? = itemView.findViewById(R.id.tvBookingStatus)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CarViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_car_browse, parent, false)
            return CarViewHolder(view)
        }

        override fun onBindViewHolder(holder: CarViewHolder, position: Int) {
            val car = cars[position]
            holder.tvBrandModel.text = "${car.brand} ${car.model}"
            holder.tvYear.text = car.year.toString()
            holder.tvPrice.text = "₱${car.pricePerDay}/day"
            holder.tvLocation.text = car.location
            holder.tvFuelType.text = car.fuelType
            holder.tvSeats.text = "${car.seats} seats"

            // Show booking status if car has pending booking
            val hasPendingBooking = bookingStatuses[car.carId] == true
            holder.tvBookingStatus?.visibility = if (hasPendingBooking) View.VISIBLE else View.GONE

            // Support both URL and Base64-encoded images
            if (car.imageUrl.startsWith("http")) {
                Glide.with(holder.itemView.context)
                    .load(car.imageUrl)
                    .placeholder(R.drawable.ic_car_logo)
                    .into(holder.ivCarImage)
            } else {
                try {
                    val bytes = Base64.decode(car.imageUrl, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    holder.ivCarImage.setImageBitmap(bitmap)
                } catch (_: Exception) {
                    holder.ivCarImage.setImageResource(R.drawable.ic_car_logo)
                }
            }

            holder.itemView.setOnClickListener {
                onItemClick(car)
            }
        }

        override fun getItemCount() = cars.size
    }
}
