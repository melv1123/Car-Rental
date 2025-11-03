package com.car.rental.admin

import android.content.Intent
import android.os.Bundle
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.car.rental.Car
import com.car.rental.R
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.car.rental.FirebaseConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ManageCarsActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var carsAdapter: CarsAdapter
    private lateinit var database: FirebaseDatabase
    private val carsList = mutableListOf<Car>()
    private var carsListener: ValueEventListener? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_cars)

        // Setup Toolbar
        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Manage Cars"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Initialize Firebase
        database = FirebaseConfig.db()

        // Setup RecyclerView
        recyclerView = findViewById(R.id.recyclerViewCars)
        recyclerView.layoutManager = LinearLayoutManager(this)
        carsAdapter = CarsAdapter(carsList) { car ->
            showCarOptions(car)
        }
        recyclerView.adapter = carsAdapter

        // Load cars
        loadCars()
    }

    private fun loadCars() {
        val carsRef = database.getReference("cars")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Process data in background thread
                coroutineScope.launch {
                    val loadedCars = withContext(Dispatchers.Default) {
                        val tempList = mutableListOf<Car>()
                        for (carSnapshot in snapshot.children) {
                            val car = carSnapshot.getValue(Car::class.java)
                            car?.let { tempList.add(it) }
                        }
                        tempList
                    }

                    // Update UI on main thread
                    carsList.clear()
                    carsList.addAll(loadedCars)
                    carsAdapter.notifyDataSetChanged()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@ManageCarsActivity, "Failed to load cars", Toast.LENGTH_SHORT).show()
            }
        }
        carsListener = listener
        carsRef.addValueEventListener(listener)
    }

    override fun onDestroy() {
        super.onDestroy()
        // Clean up listener
        carsListener?.let {
            database.getReference("cars").removeEventListener(it)
        }
    }

    private fun showCarOptions(car: Car) {
        val options = arrayOf("Edit", "Delete", "Toggle Availability")
        AlertDialog.Builder(this)
            .setTitle("${car.brand} ${car.model}")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        // Edit
                        val intent = Intent(this, AddCarActivity::class.java)
                        intent.putExtra("car", car)
                        startActivity(intent)
                        finish()
                    }
                    1 -> {
                        // Delete
                        deleteCar(car)
                    }
                    2 -> {
                        // Toggle Availability
                        toggleAvailability(car)
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteCar(car: Car) {
        AlertDialog.Builder(this)
            .setTitle("Delete Car")
            .setMessage("Are you sure you want to delete ${car.brand} ${car.model}?")
            .setPositiveButton("Delete") { _, _ ->
                database.reference.child("cars").child(car.carId).removeValue()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Car deleted successfully", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Failed to delete car", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun toggleAvailability(car: Car) {
        val updatedCar = car.copy(
            isAvailable = !car.isAvailable,
            updatedAt = System.currentTimeMillis()
        )
        database.reference.child("cars").child(car.carId).setValue(updatedCar.toMap())
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "Car ${if (updatedCar.isAvailable) "available" else "unavailable"}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to update availability", Toast.LENGTH_SHORT).show()
            }
    }

    class CarsAdapter(
        private val cars: List<Car>,
        private val onItemClick: (Car) -> Unit
    ) : RecyclerView.Adapter<CarsAdapter.CarViewHolder>() {

        class CarViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivCarImage: ImageView = itemView.findViewById(R.id.ivCarImage)
            val tvBrandModel: TextView = itemView.findViewById(R.id.tvBrandModel)
            val tvYear: TextView = itemView.findViewById(R.id.tvYear)
            val tvPrice: TextView = itemView.findViewById(R.id.tvPrice)
            val tvAvailability: TextView = itemView.findViewById(R.id.tvAvailability)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CarViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_car_manage, parent, false)
            return CarViewHolder(view)
        }

        override fun onBindViewHolder(holder: CarViewHolder, position: Int) {
            val car = cars[position]
            holder.tvBrandModel.text = "${car.brand} ${car.model}"
            holder.tvYear.text = car.year.toString()
            holder.tvPrice.text = "₱${car.pricePerDay}/day"
            holder.tvAvailability.text = if (car.isAvailable) "Available" else "Unavailable"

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

