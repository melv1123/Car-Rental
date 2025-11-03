package com.car.rental

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.car.rental.databinding.ActivityUserBookingsBinding
import com.car.rental.databinding.ItemUserBookingBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class UserBookingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserBookingsBinding
    private lateinit var adapter: UserBookingsAdapter
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var bookingsRef: DatabaseReference
    private var bookingsListener: ValueEventListener? = null

    private val bookings = mutableListOf<Booking>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserBookingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Toast.makeText(this, "Please log in to view your bookings.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        database = FirebaseConfig.db()
        bookingsRef = database.getReference("bookings")

        adapter = UserBookingsAdapter(
            bookings,
            onReturnEarly = { booking -> handleReturnEarly(booking) },
            onCancel = { booking -> handleCancel(booking) }
        )
        binding.recyclerViewBookings.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewBookings.adapter = adapter

        loadBookings(currentUser.uid)
    }

    private fun loadBookings(userId: String) {
        showLoading(true)
        val query = bookingsRef.orderByChild("userId").equalTo(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                bookings.clear()
                for (bookingSnapshot in snapshot.children) {
                    val booking = bookingSnapshot.getValue(Booking::class.java)
                    if (booking != null) {
                        bookings.add(booking)
                    }
                }
                bookings.sortByDescending { it.createdAt }
                adapter.notifyDataSetChanged()
                showLoading(false)
            }

            override fun onCancelled(error: DatabaseError) {
                showLoading(false)
                Toast.makeText(this@UserBookingsActivity, "Failed to load bookings.", Toast.LENGTH_LONG).show()
            }
        }
        bookingsListener = listener
        query.addValueEventListener(listener)
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            binding.tvEmptyState.visibility = View.GONE
            binding.recyclerViewBookings.visibility = View.GONE
        } else {
            val hasData = bookings.isNotEmpty()
            binding.tvEmptyState.visibility = if (hasData) View.GONE else View.VISIBLE
            binding.recyclerViewBookings.visibility = if (hasData) View.VISIBLE else View.GONE
        }
    }

    private fun handleReturnEarly(booking: Booking) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Return Car Early")
            .setMessage("Are you sure you want to return ${booking.carName} early?")
            .setPositiveButton("Yes") { _, _ ->
                updateBookingStatus(booking, Booking.STATUS_RETURNED)
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun handleCancel(booking: Booking) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Cancel Booking")
            .setMessage("Are you sure you want to cancel your booking for ${booking.carName}?")
            .setPositiveButton("Yes") { _, _ ->
                updateBookingStatus(booking, Booking.STATUS_CANCELLED)
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun updateBookingStatus(booking: Booking, newStatus: String) {
        bookingsRef.child(booking.bookingId).updateChildren(
            mapOf(
                "status" to newStatus,
                "updatedAt" to System.currentTimeMillis()
            )
        ).addOnSuccessListener {
            // Update car availability - make car available again
            val carsRef = database.getReference("cars")
            carsRef.child(booking.carId).child("isAvailable").setValue(true)

            // Check if there are other approved bookings for this car
            checkAndUpdateCarAvailability(booking.carId)

            val statusLabel = Booking.statusLabels()[newStatus] ?: newStatus
            Toast.makeText(
                this,
                "Booking $statusLabel successfully.",
                Toast.LENGTH_SHORT
            ).show()
        }.addOnFailureListener { error ->
            Toast.makeText(
                this,
                "Failed to update booking: ${error.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun checkAndUpdateCarAvailability(carId: String) {
        val bookingsRef = database.getReference("bookings")
        bookingsRef.orderByChild("carId").equalTo(carId)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var hasApprovedBooking = false
                    for (bookingSnapshot in snapshot.children) {
                        val booking = bookingSnapshot.getValue(Booking::class.java)
                        if (booking?.status == Booking.STATUS_APPROVED) {
                            hasApprovedBooking = true
                            break
                        }
                    }
                    // Update car availability
                    database.getReference("cars").child(carId)
                        .child("isAvailable").setValue(!hasApprovedBooking)
                }

                override fun onCancelled(error: DatabaseError) {
                    // Ignore error
                }
            })
    }

    override fun onDestroy() {
        super.onDestroy()
        bookingsListener?.let { listener ->
            bookingsRef.removeEventListener(listener)
        }
    }

    private class UserBookingsAdapter(
        private val items: List<Booking>,
        private val onReturnEarly: (Booking) -> Unit,
        private val onCancel: (Booking) -> Unit
    ) : RecyclerView.Adapter<UserBookingsAdapter.BookingViewHolder>() {

        class BookingViewHolder(val binding: ItemUserBookingBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): BookingViewHolder {
            val inflater = android.view.LayoutInflater.from(parent.context)
            val binding = ItemUserBookingBinding.inflate(inflater, parent, false)
            return BookingViewHolder(binding)
        }

        override fun onBindViewHolder(holder: BookingViewHolder, position: Int) {
            val booking = items[position]
            holder.binding.tvCarName.text = booking.carName
            holder.binding.tvDates.text = "${booking.pickupDate} → ${booking.returnDate}"
            holder.binding.tvPickupLocation.text = "Pickup: ${booking.pickupLocation}"

            val context = holder.itemView.context
            val statusLabel = Booking.statusLabels()[booking.status] ?: booking.status.replaceFirstChar { it.uppercase() }
            holder.binding.tvStatus.text = statusLabel

            val colorRes = when (booking.status) {
                Booking.STATUS_APPROVED -> R.color.success_color
                Booking.STATUS_DENIED -> R.color.error_color
                Booking.STATUS_RETURNED -> R.color.info_color
                Booking.STATUS_CANCELLED -> R.color.error_color
                else -> R.color.info_color
            }

            val background = holder.binding.tvStatus.background.mutate()
            DrawableCompat.setTint(background, ContextCompat.getColor(context, colorRes))
            holder.binding.tvStatus.background = background

            // Show action buttons only for approved bookings
            val isApproved = booking.status == Booking.STATUS_APPROVED
            holder.binding.llActionButtons.visibility = if (isApproved) View.VISIBLE else View.GONE

            holder.binding.btnReturnEarly.setOnClickListener {
                onReturnEarly(booking)
            }

            holder.binding.btnCancel.setOnClickListener {
                onCancel(booking)
            }
        }

        override fun getItemCount(): Int = items.size
    }
}

