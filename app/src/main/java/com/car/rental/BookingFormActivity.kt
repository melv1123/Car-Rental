package com.car.rental

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.car.rental.databinding.ActivityBookingFormBinding
import com.car.rental.FirebaseConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BookingFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookingFormBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var bookingsRef: DatabaseReference

    private val dateFormatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    private var selectedCar: Car? = null
    private var pricePerDay: Double = 500.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityBookingFormBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        database = FirebaseConfig.db()
        bookingsRef = database.getReference("bookings")

        selectedCar = intent.getSerializableExtra(EXTRA_CAR) as? Car
        if (selectedCar == null) {
            Toast.makeText(this, "Unable to load selected car.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        pricePerDay = selectedCar?.pricePerDay ?: 500.0

        setupToolbar()
        populateCarInfo()
        setupDatePickers()
        setupSubmit()
        setupPriceCalculation()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Book ${selectedCar?.brand ?: ""}"
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    private fun populateCarInfo() {
        selectedCar?.let { car ->
            binding.tvCarName.text = "${car.brand} ${car.model}"
            binding.tvCarPrice.text = "₱${String.format("%.2f", pricePerDay)}/day"
        }
        binding.tvPricePerDay.text = "₱${String.format("%.2f", pricePerDay)}"
    }

    private fun setupPriceCalculation() {
        // Calculate when dates change
        binding.etPickupDate.setOnFocusChangeListener { _, _ -> calculatePrice() }
        binding.etReturnDate.setOnFocusChangeListener { _, _ -> calculatePrice() }

        // Also calculate when text changes
        binding.etPickupDate.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { calculatePrice() }
        })

        binding.etReturnDate.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { calculatePrice() }
        })
    }

    private fun calculatePrice() {
        val pickupDateText = binding.etPickupDate.text?.toString()?.trim()
        val returnDateText = binding.etReturnDate.text?.toString()?.trim()

        if (pickupDateText.isNullOrEmpty() || returnDateText.isNullOrEmpty()) {
            binding.tvNumberOfDays.text = "0"
            binding.tvTotalAmount.text = "₱0.00"
            return
        }

        try {
            val pickupDate = dateFormatter.parse(pickupDateText)
            val returnDate = dateFormatter.parse(returnDateText)

            if (pickupDate != null && returnDate != null) {
                val days = ((returnDate.time - pickupDate.time) / (1000 * 60 * 60 * 24)).toInt() + 1
                if (days > 0) {
                    val total = pricePerDay * days
                    binding.tvNumberOfDays.text = days.toString()
                    binding.tvTotalAmount.text = "₱${String.format("%.2f", total)}"
                } else {
                    binding.tvNumberOfDays.text = "0"
                    binding.tvTotalAmount.text = "₱0.00"
                }
            }
        } catch (e: Exception) {
            binding.tvNumberOfDays.text = "0"
            binding.tvTotalAmount.text = "₱0.00"
        }
    }

    private fun setupDatePickers() {
        binding.etPickupDate.setOnClickListener {
            showDatePicker(isReturnDate = false) { date ->
                binding.etPickupDate.setText(date)
                // Clear return date if it's before the new pickup date
                val returnDateText = binding.etReturnDate.text?.toString()?.trim()
                if (!returnDateText.isNullOrEmpty()) {
                    try {
                        val pickupDate = dateFormatter.parse(date)
                        val returnDate = dateFormatter.parse(returnDateText)
                        if (pickupDate != null && returnDate != null && returnDate.before(pickupDate)) {
                            binding.etReturnDate.text?.clear()
                        }
                    } catch (e: Exception) {
                        // Ignore parsing errors
                    }
                }
            }
        }

        binding.etReturnDate.setOnClickListener {
            showDatePicker(isReturnDate = true) { date ->
                binding.etReturnDate.setText(date)
            }
        }
    }

    private fun showDatePicker(isReturnDate: Boolean, onDateSelected: (String) -> Unit) {
        val calendar = Calendar.getInstance()
        val maxDate = Calendar.getInstance().apply {
            add(Calendar.MONTH, 2) // 2 months ahead
        }

        // For return date, min date should be pickup date or today
        var minDate = calendar.timeInMillis
        if (isReturnDate) {
            val pickupDateText = binding.etPickupDate.text?.toString()?.trim()
            if (!pickupDateText.isNullOrEmpty()) {
                try {
                    val pickupDate = dateFormatter.parse(pickupDateText)
                    if (pickupDate != null) {
                        val pickupCalendar = Calendar.getInstance().apply {
                            time = pickupDate
                        }
                        minDate = pickupCalendar.timeInMillis
                    }
                } catch (e: Exception) {
                    // If parsing fails, use today as min date
                }
            }
        }

        val datePickerDialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val chosen = Calendar.getInstance()
                chosen.set(Calendar.YEAR, year)
                chosen.set(Calendar.MONTH, month)
                chosen.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                onDateSelected(dateFormatter.format(chosen.time))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        // Set min date
        datePickerDialog.datePicker.minDate = minDate
        // Set max date to 2 months from now
        datePickerDialog.datePicker.maxDate = maxDate.timeInMillis

        datePickerDialog.show()
    }

    private fun setupSubmit() {
        binding.btnSubmitBooking.setOnClickListener {
            val pickupDate = binding.etPickupDate.text?.toString()?.trim().orEmpty()
            val returnDate = binding.etReturnDate.text?.toString()?.trim().orEmpty()
            val pickupLocation = binding.etPickupLocation.text?.toString()?.trim().orEmpty()
            val notes = binding.etNotes.text?.toString()?.trim().orEmpty()

            if (pickupDate.isEmpty()) {
                binding.inputPickupDate.error = "Please select a pickup date"
                return@setOnClickListener
            } else {
                binding.inputPickupDate.error = null
            }

            if (returnDate.isEmpty()) {
                binding.inputReturnDate.error = "Please select a return date"
                return@setOnClickListener
            } else {
                binding.inputReturnDate.error = null
            }

            // Validate return date is after pickup date
            var numberOfDays = 0
            try {
                val pickupDateParsed = dateFormatter.parse(pickupDate)
                val returnDateParsed = dateFormatter.parse(returnDate)
                if (pickupDateParsed != null && returnDateParsed != null) {
                    if (returnDateParsed.before(pickupDateParsed) || returnDateParsed == pickupDateParsed) {
                        binding.inputReturnDate.error = "Return date must be after pickup date"
                        return@setOnClickListener
                    }
                    numberOfDays = ((returnDateParsed.time - pickupDateParsed.time) / (1000 * 60 * 60 * 24)).toInt() + 1
                }
            } catch (e: Exception) {
                // If parsing fails, continue (dates are already in correct format)
            }

            if (pickupLocation.isEmpty()) {
                binding.inputPickupLocation.error = "Please enter a pickup location"
                return@setOnClickListener
            } else {
                binding.inputPickupLocation.error = null
            }

            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(this, "Please log in to place a booking.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            // Get payment method
            val paymentMethod = when (binding.rgPaymentMethod.checkedRadioButtonId) {
                binding.rbGcash.id -> "GCash"
                binding.rbPayInPerson.id -> "Pay in Person"
                else -> "GCash"
            }

            val totalAmount = pricePerDay * numberOfDays

            // Navigate to payment page
            val intent = Intent(this, PaymentActivity::class.java)
            intent.putExtra(PaymentActivity.EXTRA_CAR, selectedCar)
            intent.putExtra(PaymentActivity.EXTRA_PICKUP_DATE, pickupDate)
            intent.putExtra(PaymentActivity.EXTRA_RETURN_DATE, returnDate)
            intent.putExtra(PaymentActivity.EXTRA_PICKUP_LOCATION, pickupLocation)
            intent.putExtra(PaymentActivity.EXTRA_NOTES, notes)
            intent.putExtra(PaymentActivity.EXTRA_PAYMENT_METHOD, paymentMethod)
            intent.putExtra(PaymentActivity.EXTRA_NUMBER_OF_DAYS, numberOfDays)
            intent.putExtra(PaymentActivity.EXTRA_TOTAL_AMOUNT, totalAmount)
            intent.putExtra(PaymentActivity.EXTRA_PRICE_PER_DAY, pricePerDay)
            startActivity(intent)
        }
    }

    companion object {
        const val EXTRA_CAR = "extra_car"
    }
}

