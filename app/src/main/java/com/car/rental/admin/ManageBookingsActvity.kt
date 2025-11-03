package com.car.rental.admin

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.car.rental.Booking
import com.car.rental.FirebaseConfig
import com.car.rental.R
import com.car.rental.databinding.ActivityManageBookingsBinding
import com.car.rental.databinding.ItemAdminBookingBinding
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Locale

class ManageBookingsActivity : AppCompatActivity() {

    private val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    private val inputDateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    private fun formatDate(dateString: String): String {
        return try {
            // Try to parse the date string
            val date = inputDateFormatter.parse(dateString)
            if (date != null) {
                dateFormatter.format(date)
            } else {
                dateString // Return original if parsing fails
            }
        } catch (e: Exception) {
            dateString // Return original if parsing fails
        }
    }

    private lateinit var binding: ActivityManageBookingsBinding
    private lateinit var adapter: AdminBookingsAdapter
    private lateinit var database: FirebaseDatabase
    private lateinit var bookingsRef: DatabaseReference
    private var bookingsListener: ValueEventListener? = null

    private val bookings = mutableListOf<Booking>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageBookingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        // Add payment verification button
        binding.toolbar.inflateMenu(R.menu.manage_bookings_menu)
        binding.toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.menu_payment_verification) {
                startActivity(android.content.Intent(this, PaymentVerificationActivity::class.java))
                true
            } else {
                false
            }
        }

        database = FirebaseConfig.db()
        bookingsRef = database.getReference("bookings")

        adapter = AdminBookingsAdapter(
            bookings,
            onUpdateStatus = { booking, newStatus -> confirmStatusUpdate(booking, newStatus) },
            onViewDetails = { booking -> showBookingDetails(booking) },
            formatDate = { dateString -> formatDate(dateString) }
        )

        binding.recyclerViewBookings.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewBookings.adapter = adapter

        loadBookings()
    }

    private fun loadBookings() {
        showLoading(true)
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
                Toast.makeText(this@ManageBookingsActivity, "Failed to load bookings.", Toast.LENGTH_LONG).show()
            }
        }
        bookingsListener = listener
        bookingsRef.addValueEventListener(listener)
    }

    private fun confirmStatusUpdate(booking: Booking, newStatus: String) {
        val currentStatus = booking.status
        if (currentStatus == newStatus) return

        val statusLabel = Booking.statusLabels()[newStatus] ?: newStatus
        bookingsRef.child(booking.bookingId).updateChildren(
            mapOf(
                "status" to newStatus,
                "updatedAt" to System.currentTimeMillis()
            )
        ).addOnSuccessListener {
            // Update car availability based on booking status
            val carsRef = database.getReference("cars")
            if (newStatus == Booking.STATUS_APPROVED) {
                // Mark car as unavailable when booking is approved
                carsRef.child(booking.carId).child("isAvailable").setValue(false)
            } else if (currentStatus == Booking.STATUS_APPROVED && newStatus != Booking.STATUS_APPROVED) {
                // If previously approved booking is changed, check if there are other approved bookings
                checkAndUpdateCarAvailability(booking.carId)
            }

            Toast.makeText(
                this,
                "Booking for ${booking.carName} marked as $statusLabel.",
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

    private fun showBookingDetails(booking: Booking) {
        val formattedPickupDate = formatDate(booking.pickupDate)
        val formattedReturnDate = formatDate(booking.returnDate)

        val paymentTypeLabel = when (booking.paymentType) {
            "down_payment" -> "Down Payment (1/4)"
            "full_payment" -> "Full Payment"
            else -> "Not specified"
        }

        val details = """
            Car: ${booking.carName}
            User: ${booking.userName.ifBlank { "Unknown" }}
            Email: ${booking.userEmail}
            
            Pickup Date: $formattedPickupDate
            Return Date: $formattedReturnDate
            Pickup Location: ${booking.pickupLocation}
            
            Number of Days: ${booking.numberOfDays}
            Price per Day: ₱${String.format("%.2f", booking.pricePerDay)}
            Total Amount: ₱${String.format("%.2f", booking.totalAmount)}
            Payment Type: $paymentTypeLabel
            Amount Paid: ₱${String.format("%.2f", booking.downPaymentAmount)}
            Payment Method: ${booking.paymentMethod.ifBlank { "Not specified" }}
            
            Notes: ${if (booking.notes.isNotBlank()) booking.notes else "None"}
            
            Status: ${Booking.statusLabels()[booking.status] ?: booking.status}
        """.trimIndent()

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Booking Details")
            .setMessage(details)
            .setPositiveButton("OK", null)
            .show()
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

    override fun onDestroy() {
        super.onDestroy()
        bookingsListener?.let { bookingsRef.removeEventListener(it) }
    }

    private class AdminBookingsAdapter(
        private val items: List<Booking>,
        private val onUpdateStatus: (Booking, String) -> Unit,
        private val onViewDetails: (Booking) -> Unit,
        private val formatDate: (String) -> String
    ) : RecyclerView.Adapter<AdminBookingsAdapter.BookingViewHolder>() {

        class BookingViewHolder(val binding: ItemAdminBookingBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): BookingViewHolder {
            val inflater = android.view.LayoutInflater.from(parent.context)
            val binding = ItemAdminBookingBinding.inflate(inflater, parent, false)
            return BookingViewHolder(binding)
        }

        override fun onBindViewHolder(holder: BookingViewHolder, position: Int) {
            val booking = items[position]
            val context = holder.itemView.context
            holder.binding.tvCarName.text = booking.carName
            holder.binding.tvUserName.text = booking.userName.ifBlank { "Unknown user" }
            holder.binding.tvUserEmail.text = booking.userEmail

            // Format dates properly
            val formattedPickupDate = formatDate(booking.pickupDate)
            val formattedReturnDate = formatDate(booking.returnDate)
            holder.binding.tvDates.text = "$formattedPickupDate → $formattedReturnDate"
            holder.binding.tvPickupLocation.text = "Pickup: ${booking.pickupLocation}"

            if (booking.notes.isNotBlank()) {
                holder.binding.tvNotes.visibility = View.VISIBLE
                holder.binding.tvNotes.text = "Notes: ${booking.notes}"
            } else {
                holder.binding.tvNotes.visibility = View.GONE
            }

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

            // Hide all action buttons if booking is returned, cancelled, or denied
            val isFinalStatus = booking.status == Booking.STATUS_RETURNED ||
                    booking.status == Booking.STATUS_CANCELLED ||
                    booking.status == Booking.STATUS_DENIED

            if (isFinalStatus) {
                holder.binding.btnApprove.visibility = View.GONE
                holder.binding.btnDeny.visibility = View.GONE
                holder.binding.btnMarkPending.visibility = View.GONE
            } else {
                holder.binding.btnApprove.visibility = if (booking.status == Booking.STATUS_APPROVED) View.GONE else View.VISIBLE
                holder.binding.btnDeny.visibility = if (booking.status == Booking.STATUS_DENIED) View.GONE else View.VISIBLE
                holder.binding.btnMarkPending.visibility = if (booking.status == Booking.STATUS_PENDING) View.GONE else View.VISIBLE
            }

            // Make card clickable to view details
            holder.itemView.setOnClickListener {
                onViewDetails(booking)
            }

            holder.binding.btnApprove.setOnClickListener { onUpdateStatus(booking, Booking.STATUS_APPROVED) }
            holder.binding.btnDeny.setOnClickListener { onUpdateStatus(booking, Booking.STATUS_DENIED) }
            holder.binding.btnMarkPending.setOnClickListener { onUpdateStatus(booking, Booking.STATUS_PENDING) }
        }

        override fun getItemCount(): Int = items.size
    }
}

