package com.car.rental.admin

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.car.rental.Car
import com.car.rental.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.car.rental.FirebaseConfig
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.storage.FirebaseStorage
import java.util.*
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddCarActivity : AppCompatActivity() {

    private lateinit var etBrand: TextInputEditText
    private lateinit var etModel: TextInputEditText
    private lateinit var etYear: TextInputEditText
    private lateinit var etColor: TextInputEditText
    private lateinit var etPricePerDay: TextInputEditText
    private lateinit var etLocation: TextInputEditText
    private lateinit var etDescription: TextInputEditText
    private lateinit var etMileage: TextInputEditText
    private lateinit var etSeats: TextInputEditText
    private lateinit var spinnerFuelType: Spinner
    private lateinit var spinnerTransmission: Spinner
    private lateinit var btnSelectImage: MaterialButton
    private lateinit var btnUploadCar: MaterialButton
    private lateinit var ivCarImage: ImageView
    private lateinit var progressBar: ProgressBar

    private var selectedImageUri: Uri? = null
    private lateinit var database: FirebaseDatabase
    private lateinit var storage: FirebaseStorage
    private var existingCar: Car? = null
    private var isEditMode = false
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_car)

        // Initialize Firebase
        database = FirebaseConfig.db()
        // Use default bucket from google-services.json
        storage = FirebaseStorage.getInstance()

        // Initialize Views
        etBrand = findViewById(R.id.etBrand)
        etModel = findViewById(R.id.etModel)
        etYear = findViewById(R.id.etYear)
        etColor = findViewById(R.id.etColor)
        etPricePerDay = findViewById(R.id.etPricePerDay)
        etLocation = findViewById(R.id.etLocation)
        etDescription = findViewById(R.id.etDescription)
        etMileage = findViewById(R.id.etMileage)
        etSeats = findViewById(R.id.etSeats)
        spinnerFuelType = findViewById(R.id.spinnerFuelType)
        spinnerTransmission = findViewById(R.id.spinnerTransmission)
        btnSelectImage = findViewById(R.id.btnSelectImage)
        btnUploadCar = findViewById(R.id.btnUploadCar)
        ivCarImage = findViewById(R.id.ivCarImage)
        progressBar = findViewById(R.id.progressBar)

        // Check if editing existing car
        existingCar = intent.getSerializableExtra("car") as? Car
        isEditMode = existingCar != null

        // Setup Toolbar
        supportActionBar?.title = if (isEditMode) "Edit Car" else "Add New Car"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Setup Spinners
        val fuelAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, fuelTypes)
        fuelAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerFuelType.adapter = fuelAdapter

        val transmissionAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, transmissionTypes)
        transmissionAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerTransmission.adapter = transmissionAdapter

        // Load existing car data if editing
        if (isEditMode && existingCar != null) {
            loadCarData(existingCar!!)
        }

        // Select Image
        btnSelectImage.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT)
            intent.type = "image/*"
            startActivityForResult(intent, PICK_IMAGE_REQUEST)
        }

        // Upload/Update Car
        btnUploadCar.text = if (isEditMode) "Update Car" else "Upload Car"
        btnUploadCar.setOnClickListener {
            uploadCar()
        }
    }

    private fun loadCarData(car: Car) {
        etBrand.setText(car.brand)
        etModel.setText(car.model)
        etYear.setText(car.year.toString())
        etColor.setText(car.color)
        etPricePerDay.setText(car.pricePerDay.toString())
        etLocation.setText(car.location)
        etDescription.setText(car.description)
        etMileage.setText(car.mileage.toString())
        etSeats.setText(car.seats.toString())

        // Set spinner selections - FIXED: Use indexOf instead of getPosition
        val fuelPosition = fuelTypes.indexOf(car.fuelType)
        if (fuelPosition >= 0) spinnerFuelType.setSelection(fuelPosition)

        val transmissionPosition = transmissionTypes.indexOf(car.transmission)
        if (transmissionPosition >= 0) spinnerTransmission.setSelection(transmissionPosition)

        // Load existing image (supports URL or Base64 string)
        if (car.imageUrl.isNotEmpty()) {
            if (car.imageUrl.startsWith("http")) {
                Glide.with(this)
                    .load(car.imageUrl)
                    .into(ivCarImage)
            } else {
                try {
                    val bytes = Base64.decode(car.imageUrl, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ivCarImage.setImageBitmap(bitmap)
                } catch (_: Exception) { }
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK && data != null && data.data != null) {
            selectedImageUri = data.data
            ivCarImage.setImageURI(selectedImageUri)
        }
    }

    private fun uploadCar() {
        // Validate inputs
        val brand = etBrand.text.toString().trim()
        val model = etModel.text.toString().trim()
        val yearStr = etYear.text.toString().trim()
        val color = etColor.text.toString().trim()
        val priceStr = etPricePerDay.text.toString().trim()
        // Temporarily remove location usage
        val location = ""
        val description = etDescription.text.toString().trim()
        val mileageStr = etMileage.text.toString().trim()
        val seatsStr = etSeats.text.toString().trim()

        if (brand.isEmpty() || model.isEmpty() || yearStr.isEmpty() || color.isEmpty() ||
            priceStr.isEmpty() || mileageStr.isEmpty() || seatsStr.isEmpty()
        ) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        val year = yearStr.toIntOrNull()
        val price = priceStr.toDoubleOrNull()
        val mileage = mileageStr.toIntOrNull()
        val seats = seatsStr.toIntOrNull()

        if (year == null || price == null || mileage == null || seats == null) {
            Toast.makeText(this, "Please enter valid numbers", Toast.LENGTH_SHORT).show()
            return
        }

        // Check if image is required (only for new cars)
        if (!isEditMode && selectedImageUri == null) {
            Toast.makeText(this, "Please select a car image", Toast.LENGTH_SHORT).show()
            return
        }

        // Show progress
        progressBar.visibility = ProgressBar.VISIBLE
        btnUploadCar.isEnabled = false

        // If editing and no new image selected, use existing image
        val existingImageUrl = existingCar?.imageUrl ?: ""

        if (selectedImageUri != null) {
            // Revert to Base64 storage: compress on background, encode to Base64, save string to DB
            coroutineScope.launch {
                try {
                    val base64Image: String = withContext(Dispatchers.Default) {
                        val input = contentResolver.openInputStream(selectedImageUri!!)
                        val originalBytes = input?.readBytes() ?: ByteArray(0)
                        input?.close()

                        if (originalBytes.isEmpty()) throw IllegalArgumentException("Unable to read image data")

                        // Pre-limit check
                        if (originalBytes.size > MAX_IMAGE_BYTES_BEFORE_PROCESS) {
                            throw IllegalArgumentException("Selected image is too large (>"+MAX_IMAGE_MB_BEFORE_PROCESS+"MB). Please choose a smaller image.")
                        }

                        val originalBitmap = BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size)
                        val scaledBitmap = scaleBitmapMaintainingAspect(originalBitmap, 1280)
                        val baos = ByteArrayOutputStream()
                        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                        val compressed = baos.toByteArray()

                        // Post-limit check to stay under RTDB limit
                        if (compressed.size > MAX_IMAGE_BYTES_AFTER_COMPRESS) {
                            throw IllegalArgumentException("Image remains too large after compression (>"+MAX_IMAGE_MB_AFTER_COMPRESS+"MB). Please choose a smaller image.")
                        }
                        Base64.encodeToString(compressed, Base64.NO_WRAP)
                    }

                    saveCarToDatabase(base64Image, brand, model, year, color, price, location, description, mileage, seats)
                } catch (e: Exception) {
                    progressBar.visibility = ProgressBar.GONE
                    btnUploadCar.isEnabled = true
                    btnUploadCar.text = "Upload Car"
                    Toast.makeText(this@AddCarActivity, "Failed to process image: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            // Use existing image
            saveCarToDatabase(existingImageUrl, brand, model, year, color, price, location, description, mileage, seats)
        }
    }

    private fun saveCarToDatabase(
        imageUrl: String,
        brand: String,
        model: String,
        year: Int,
        color: String,
        price: Double,
        location: String,
        description: String,
        mileage: Int,
        seats: Int
    ) {
        val carId = existingCar?.carId ?: (database.reference.push().key ?: UUID.randomUUID().toString())
        val car = Car(
            carId = carId,
            brand = brand,
            model = model,
            year = year,
            color = color,
            pricePerDay = price,
            location = location,
            description = description,
            imageUrl = imageUrl,
            isAvailable = existingCar?.isAvailable ?: true,
            mileage = mileage,
            fuelType = spinnerFuelType.selectedItem.toString(),
            transmission = spinnerTransmission.selectedItem.toString(),
            seats = seats,
            createdAt = existingCar?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

        // Save to database
        database.reference.child("cars").child(carId).setValue(car.toMap())
            .addOnSuccessListener {
                progressBar.visibility = ProgressBar.GONE
                btnUploadCar.isEnabled = true
                btnUploadCar.text = "Upload Car"
                Toast.makeText(this, if (isEditMode) "Car updated successfully!" else "Car uploaded successfully!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                progressBar.visibility = ProgressBar.GONE
                btnUploadCar.isEnabled = true
                btnUploadCar.text = "Upload Car"
                Toast.makeText(this, "Failed to ${if (isEditMode) "update" else "upload"} car: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    companion object {
        private const val PICK_IMAGE_REQUEST = 1
        private val fuelTypes = arrayOf("Petrol", "Diesel", "Electric", "Hybrid")
        private val transmissionTypes = arrayOf("Automatic", "Manual")

        // Limits (in bytes and MB for easy messaging)
        private const val MAX_IMAGE_BYTES_BEFORE_PROCESS = 8 * 1024 * 1024 // 8MB pre-check
        private const val MAX_IMAGE_BYTES_AFTER_COMPRESS = 9 * 1024 * 1024 // 9MB post-check
        private const val MAX_IMAGE_MB_BEFORE_PROCESS = 8
        private const val MAX_IMAGE_MB_AFTER_COMPRESS = 9
    }

    private fun scaleBitmapMaintainingAspect(source: Bitmap, maxSize: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxSize && height <= maxSize) return source
        val ratio = width.toFloat() / height.toFloat()
        val (newWidth, newHeight) = if (ratio > 1) {
            // Landscape
            maxSize to (maxSize / ratio).toInt()
        } else {
            // Portrait
            (maxSize * ratio).toInt() to maxSize
        }
        return Bitmap.createScaledBitmap(source, newWidth, newHeight, true)
    }
}

