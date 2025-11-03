package com.car.rental.admin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.car.rental.Booking
import com.car.rental.FirebaseConfig
import com.car.rental.R
import com.car.rental.databinding.ActivityPaymentVerificationBinding
import com.car.rental.databinding.ItemPaymentVerificationBinding
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Locale

class PaymentVerificationActivity : AppCompatActivity() {

    private val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    private val inputDateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    private fun formatDate(dateString: String): String {
        return try {
            val date = inputDateFormatter.parse(dateString)
            if (date != null) {
                dateFormatter.format(date)
            } else {
                dateString
            }
        } catch (e: Exception) {
            dateString
        }
    }

    private lateinit var binding: ActivityPaymentVerificationBinding
    private lateinit var adapter: PaymentVerificationAdapter
    private lateinit var database: FirebaseDatabase
    private lateinit var bookingsRef: DatabaseReference
    private var bookingsListener: ValueEventListener? = null

    private val bookings = mutableListOf<Booking>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaymentVerificationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        database = FirebaseConfig.db()
        bookingsRef = database.getReference("bookings")

        adapter = PaymentVerificationAdapter(
            bookings,
            onVerifyPayment = { booking -> verifyPayment(booking) },
            onRejectPayment = { booking -> rejectPayment(booking) },
            formatDate = { dateString -> formatDate(dateString) }
        )

        binding.recyclerViewPayments.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewPayments.adapter = adapter

        loadBookings()
    }

    private fun loadBookings() {
        showLoading(true)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                bookings.clear()
                for (bookingSnapshot in snapshot.children) {
                    val booking = bookingSnapshot.getValue(Booking::class.java)
                    if (booking != null && booking.paymentProofUrl.isNotBlank() && !booking.paymentVerified) {
                        bookings.add(booking)
                    }
                }
                bookings.sortByDescending { it.createdAt }
                adapter.notifyDataSetChanged()
                showLoading(false)
            }

            override fun onCancelled(error: DatabaseError) {
                showLoading(false)
                Toast.makeText(this@PaymentVerificationActivity, "Failed to load payments.", Toast.LENGTH_LONG).show()
            }
        }
        bookingsListener = listener
        bookingsRef.addValueEventListener(listener)
    }

    private fun verifyPayment(booking: Booking) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Verify Payment")
            .setMessage("Are you sure you want to verify this payment?")
            .setPositiveButton("Verify") { _, _ ->
                bookingsRef.child(booking.bookingId).child("paymentVerified").setValue(true)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Payment verified successfully.", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { error ->
                        Toast.makeText(this, "Failed to verify payment: ${error.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun rejectPayment(booking: Booking) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Reject Payment")
            .setMessage("Are you sure you want to reject this payment? The user will need to upload a new proof.")
            .setPositiveButton("Reject") { _, _ ->
                bookingsRef.child(booking.bookingId).child("paymentProofUrl").setValue("")
                    .addOnSuccessListener {
                        Toast.makeText(this, "Payment rejected. User can upload a new proof.", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { error ->
                        Toast.makeText(this, "Failed to reject payment: ${error.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            binding.tvEmptyState.visibility = View.GONE
            binding.recyclerViewPayments.visibility = View.GONE
        } else {
            val hasData = bookings.isNotEmpty()
            binding.tvEmptyState.visibility = if (hasData) View.GONE else View.VISIBLE
            binding.recyclerViewPayments.visibility = if (hasData) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bookingsListener?.let { bookingsRef.removeEventListener(it) }
    }

    private class PaymentVerificationAdapter(
        private val items: List<Booking>,
        private val onVerifyPayment: (Booking) -> Unit,
        private val onRejectPayment: (Booking) -> Unit,
        private val formatDate: (String) -> String
    ) : RecyclerView.Adapter<PaymentVerificationAdapter.PaymentViewHolder>() {

        class PaymentViewHolder(val binding: ItemPaymentVerificationBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): PaymentViewHolder {
            val inflater = android.view.LayoutInflater.from(parent.context)
            val binding = ItemPaymentVerificationBinding.inflate(inflater, parent, false)
            return PaymentViewHolder(binding)
        }

        override fun onBindViewHolder(holder: PaymentViewHolder, position: Int) {
            val booking = items[position]
            val context = holder.itemView.context

            holder.binding.tvCarName.text = booking.carName
            holder.binding.tvUserName.text = booking.userName.ifBlank { "Unknown user" }
            holder.binding.tvUserEmail.text = booking.userEmail

            val formattedPickupDate = formatDate(booking.pickupDate)
            val formattedReturnDate = formatDate(booking.returnDate)
            holder.binding.tvDates.text = "$formattedPickupDate → $formattedReturnDate"
            holder.binding.tvPickupLocation.text = "Pickup: ${booking.pickupLocation}"

            val paymentTypeLabel = when (booking.paymentType) {
                "down_payment" -> "Down Payment (1/4)"
                "full_payment" -> "Full Payment"
                else -> "Not specified"
            }

            holder.binding.tvPaymentMethod.text = "Payment: ${booking.paymentMethod}"
            holder.binding.tvTotalAmount.text = "Total: ₱${String.format("%.2f", booking.totalAmount)}"
            holder.binding.tvNumberOfDays.text = "${booking.numberOfDays} days"

            // Show payment type and amount paid
            val paymentInfo = "$paymentTypeLabel - ₱${String.format("%.2f", booking.downPaymentAmount)}"
            holder.binding.tvPaymentType.text = paymentInfo

            // Load payment proof image
            if (booking.paymentProofUrl.isNotBlank()) {
                try {
                    if (booking.paymentProofUrl.startsWith("http")) {
                        Glide.with(context)
                            .load(booking.paymentProofUrl)
                            .into(holder.binding.ivProofOfPayment)
                    } else {
                        // Base64 image
                        val bytes = Base64.decode(booking.paymentProofUrl, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        holder.binding.ivProofOfPayment.setImageBitmap(bitmap)
                    }
                    holder.binding.ivProofOfPayment.visibility = View.VISIBLE
                } catch (e: Exception) {
                    holder.binding.ivProofOfPayment.visibility = View.GONE
                }
            } else {
                holder.binding.ivProofOfPayment.visibility = View.GONE
            }

            holder.binding.btnVerify.setOnClickListener { onVerifyPayment(booking) }
            holder.binding.btnReject.setOnClickListener { onRejectPayment(booking) }
        }

        override fun getItemCount(): Int = items.size
    }
}

