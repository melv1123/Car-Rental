package com.car.rental

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.car.rental.databinding.ActivityPaymentBinding
import com.car.rental.FirebaseConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaymentBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var bookingsRef: DatabaseReference

    private var selectedCar: Car? = null
    private var pickupDate: String = ""
    private var returnDate: String = ""
    private var pickupLocation: String = ""
    private var notes: String = ""
    private var paymentMethod: String = ""
    private var numberOfDays: Int = 0
    private var totalAmount: Double = 0.0
    private var pricePerDay: Double = 500.0
    private var selectedImageUri: Uri? = null
    private var selectedPaymentType: String = "down_payment" // "down_payment" or "full_payment"
    private val coroutineScope = CoroutineScope(Dispatchers.Main)
    private val PICK_IMAGE_REQUEST = 1001
    private val MAX_IMAGE_BYTES_BEFORE_PROCESS = 10 * 1024 * 1024 // 10MB
    private val MAX_IMAGE_BYTES_AFTER_COMPRESS = 5 * 1024 * 1024 // 5MB

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        database = FirebaseConfig.db()
        bookingsRef = database.getReference("bookings")

        // Get data from intent
        selectedCar = intent.getSerializableExtra(EXTRA_CAR) as? Car
        pickupDate = intent.getStringExtra(EXTRA_PICKUP_DATE) ?: ""
        returnDate = intent.getStringExtra(EXTRA_RETURN_DATE) ?: ""
        pickupLocation = intent.getStringExtra(EXTRA_PICKUP_LOCATION) ?: ""
        notes = intent.getStringExtra(EXTRA_NOTES) ?: ""
        paymentMethod = intent.getStringExtra(EXTRA_PAYMENT_METHOD) ?: "GCash"
        numberOfDays = intent.getIntExtra(EXTRA_NUMBER_OF_DAYS, 0)
        totalAmount = intent.getDoubleExtra(EXTRA_TOTAL_AMOUNT, 0.0)
        pricePerDay = intent.getDoubleExtra(EXTRA_PRICE_PER_DAY, 500.0)

        if (selectedCar == null) {
            Toast.makeText(this, "Unable to load booking details.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        setupToolbar()
        populateBookingDetails()
        setupPaymentOptions()
        setupImageUpload()
        setupSubmit()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Payment"
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    private fun populateBookingDetails() {
        selectedCar?.let { car ->
            binding.tvCarName.text = "${car.brand} ${car.model}"
        }
        binding.tvPickupDate.text = pickupDate
        binding.tvReturnDate.text = returnDate
        binding.tvPickupLocation.text = pickupLocation
        binding.tvPaymentMethod.text = paymentMethod
        binding.tvNumberOfDays.text = "$numberOfDays days"
        binding.tvPricePerDay.text = "₱${String.format("%.2f", pricePerDay)}"
        binding.tvTotalAmount.text = "₱${String.format("%.2f", totalAmount)}"

        if (notes.isNotBlank()) {
            binding.tvNotes.text = notes
            binding.tvNotes.visibility = android.view.View.VISIBLE
            binding.labelNotes.visibility = android.view.View.VISIBLE
        } else {
            binding.tvNotes.visibility = android.view.View.GONE
            binding.labelNotes.visibility = android.view.View.GONE
        }
    }

    private fun setupPaymentOptions() {
        val downPayment = totalAmount / 4.0

        // Show/hide payment type options based on payment method
        if (paymentMethod == "GCash") {
            binding.rgPaymentType.visibility = View.VISIBLE
            binding.tvDownPaymentAmount.text = "₱${String.format("%.2f", downPayment)}"
            binding.tvFullPaymentAmount.text = "₱${String.format("%.2f", totalAmount)}"

            binding.rbDownPayment.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    selectedPaymentType = "down_payment"
                    binding.tvAmountToPay.text = "₱${String.format("%.2f", downPayment)}"
                }
            }

            binding.rbFullPayment.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    selectedPaymentType = "full_payment"
                    binding.tvAmountToPay.text = "₱${String.format("%.2f", totalAmount)}"
                }
            }

            // Set default to down payment
            binding.rbDownPayment.isChecked = true
            selectedPaymentType = "down_payment"
            binding.tvAmountToPay.text = "₱${String.format("%.2f", downPayment)}"
        } else {
            // Pay in Person - only down payment
            binding.rgPaymentType.visibility = View.GONE
            binding.tvPaymentTypeLabel.visibility = View.GONE
            selectedPaymentType = "down_payment"
            binding.tvAmountToPay.text = "₱${String.format("%.2f", downPayment)}"
            binding.tvAmountToPayLabel.text = "Down Payment Required (1/4):"
        }
    }

    private fun setupImageUpload() {
        binding.btnUploadProof.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK)
            intent.type = "image/*"
            startActivityForResult(intent, PICK_IMAGE_REQUEST)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK && data != null && data.data != null) {
            selectedImageUri = data.data
            binding.ivProofOfPayment.setImageURI(selectedImageUri)
            binding.ivProofOfPayment.visibility = View.VISIBLE
            binding.btnRemoveProof.visibility = View.VISIBLE
            binding.btnUploadProof.text = "Change Photo"
        }
    }

    private fun setupSubmit() {
        binding.btnRemoveProof.setOnClickListener {
            selectedImageUri = null
            binding.ivProofOfPayment.setImageURI(null)
            binding.ivProofOfPayment.visibility = View.GONE
            binding.btnRemoveProof.visibility = View.GONE
            binding.btnUploadProof.text = "Upload Proof of Payment"
        }

        binding.btnConfirmPayment.setOnClickListener {
            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(this, "Please log in to complete booking.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            // Calculate down payment amount
            val downPaymentAmount = if (selectedPaymentType == "down_payment") {
                totalAmount / 4.0
            } else {
                totalAmount
            }

            // Submit immediately - upload image if available, otherwise submit without proof
            if (selectedImageUri != null) {
                uploadImageAndCreateBooking(
                    pickupDate,
                    returnDate,
                    pickupLocation,
                    notes,
                    user.uid,
                    user.displayName.orEmpty(),
                    user.email.orEmpty(),
                    paymentMethod,
                    numberOfDays,
                    totalAmount,
                    downPaymentAmount,
                    selectedPaymentType
                )
            } else {
                // Submit immediately even without proof
                createBooking(
                    pickupDate,
                    returnDate,
                    pickupLocation,
                    notes,
                    user.uid,
                    user.displayName.orEmpty(),
                    user.email.orEmpty(),
                    paymentMethod,
                    numberOfDays,
                    totalAmount,
                    downPaymentAmount,
                    selectedPaymentType,
                    ""
                )
            }
        }
    }

    private fun uploadImageAndCreateBooking(
        pickupDate: String,
        returnDate: String,
        pickupLocation: String,
        notes: String,
        userId: String,
        userName: String,
        userEmail: String,
        paymentMethod: String,
        numberOfDays: Int,
        totalAmount: Double,
        downPaymentAmount: Double,
        paymentType: String
    ) {
        binding.btnConfirmPayment.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        coroutineScope.launch {
            try {
                val base64Image: String = withContext(Dispatchers.Default) {
                    val input = contentResolver.openInputStream(selectedImageUri!!)
                    val originalBytes = input?.readBytes() ?: ByteArray(0)
                    input?.close()

                    if (originalBytes.isEmpty()) throw IllegalArgumentException("Unable to read image data")

                    if (originalBytes.size > MAX_IMAGE_BYTES_BEFORE_PROCESS) {
                        throw IllegalArgumentException("Selected image is too large (>10MB). Please choose a smaller image.")
                    }

                    val originalBitmap = BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size)
                    val scaledBitmap = scaleBitmapMaintainingAspect(originalBitmap, 1280)
                    val baos = ByteArrayOutputStream()
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                    val compressed = baos.toByteArray()

                    if (compressed.size > MAX_IMAGE_BYTES_AFTER_COMPRESS) {
                        throw IllegalArgumentException("Image remains too large after compression (>5MB). Please choose a smaller image.")
                    }
                    Base64.encodeToString(compressed, Base64.NO_WRAP)
                }

                createBooking(
                    pickupDate,
                    returnDate,
                    pickupLocation,
                    notes,
                    userId,
                    userName,
                    userEmail,
                    paymentMethod,
                    numberOfDays,
                    totalAmount,
                    downPaymentAmount,
                    paymentType,
                    base64Image
                )
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                binding.btnConfirmPayment.isEnabled = true
                Toast.makeText(this@PaymentActivity, "Failed to process image: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun scaleBitmapMaintainingAspect(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= maxDimension && height <= maxDimension) {
            return bitmap
        }

        val scale = if (width > height) {
            maxDimension.toFloat() / width
        } else {
            maxDimension.toFloat() / height
        }

        val newWidth = (width * scale).toInt()
        val newHeight = (height * scale).toInt()

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun createBooking(
        pickupDate: String,
        returnDate: String,
        pickupLocation: String,
        notes: String,
        userId: String,
        userName: String,
        userEmail: String,
        paymentMethod: String,
        numberOfDays: Int,
        totalAmount: Double,
        downPaymentAmount: Double,
        paymentType: String,
        paymentProofUrl: String
    ) {
        val car = selectedCar ?: return
        val bookingId = bookingsRef.push().key ?: run {
            Toast.makeText(this, "Something went wrong. Please try again.", Toast.LENGTH_LONG).show()
            return
        }

        val booking = Booking(
            bookingId = bookingId,
            carId = car.carId,
            carName = "${car.brand} ${car.model}",
            userId = userId,
            userName = if (userName.isNotBlank()) userName else userEmail,
            userEmail = userEmail,
            pickupDate = pickupDate,
            returnDate = returnDate,
            pickupLocation = pickupLocation,
            notes = notes,
            status = Booking.STATUS_PENDING,
            pricePerDay = pricePerDay,
            numberOfDays = numberOfDays,
            totalAmount = totalAmount,
            downPaymentAmount = downPaymentAmount,
            paymentType = paymentType,
            paymentMethod = paymentMethod,
            paymentProofUrl = paymentProofUrl,
            paymentVerified = false
        )

        binding.progressBar.visibility = View.GONE
        binding.btnConfirmPayment.isEnabled = false

        bookingsRef.child(bookingId).setValue(booking.toMap())
            .addOnSuccessListener {
                Toast.makeText(this, "Booking submitted! Please wait for admin approval.", Toast.LENGTH_LONG).show()
                finish()
            }
            .addOnFailureListener { error ->
                binding.btnConfirmPayment.isEnabled = true
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to submit booking: ${error.message}", Toast.LENGTH_LONG).show()
            }
    }

    companion object {
        const val EXTRA_CAR = "extra_car"
        const val EXTRA_PICKUP_DATE = "extra_pickup_date"
        const val EXTRA_RETURN_DATE = "extra_return_date"
        const val EXTRA_PICKUP_LOCATION = "extra_pickup_location"
        const val EXTRA_NOTES = "extra_notes"
        const val EXTRA_PAYMENT_METHOD = "extra_payment_method"
        const val EXTRA_NUMBER_OF_DAYS = "extra_number_of_days"
        const val EXTRA_TOTAL_AMOUNT = "extra_total_amount"
        const val EXTRA_PRICE_PER_DAY = "extra_price_per_day"
    }
}

