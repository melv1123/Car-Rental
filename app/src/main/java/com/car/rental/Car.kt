package com.car.rental

import java.io.Serializable

data class Car(
    val carId: String = "",
    val brand: String = "",
    val model: String = "",
    val year: Int = 2024,
    val color: String = "",
    val pricePerDay: Double = 0.0,
    val location: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val isAvailable: Boolean = true,
    val mileage: Int = 0,
    val fuelType: String = "Petrol", // Petrol, Diesel, Electric, Hybrid
    val transmission: String = "Automatic", // Automatic, Manual
    val seats: Int = 5,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) : Serializable {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "carId" to carId,
            "brand" to brand,
            "model" to model,
            "year" to year,
            "color" to color,
            "pricePerDay" to pricePerDay,
            "location" to location,
            "description" to description,
            "imageUrl" to imageUrl,
            "isAvailable" to isAvailable,
            "mileage" to mileage,
            "fuelType" to fuelType,
            "transmission" to transmission,
            "seats" to seats,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt
        )
    }
}