package com.car.rental

import java.io.Serializable

data class Booking(
    val bookingId: String = "",
    val carId: String = "",
    val carName: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val pickupDate: String = "",
    val returnDate: String = "",
    val pickupLocation: String = "",
    val notes: String = "",
    val status: String = STATUS_PENDING,
    val pricePerDay: Double = 500.0,
    val numberOfDays: Int = 0,
    val totalAmount: Double = 0.0,
    val downPaymentAmount: Double = 0.0,
    val paymentType: String = "", // "down_payment" or "full_payment"
    val paymentMethod: String = "",
    val paymentProofUrl: String = "",
    val paymentVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) : Serializable {

    fun toMap(): Map<String, Any?> {
        return mapOf(
            "bookingId" to bookingId,
            "carId" to carId,
            "carName" to carName,
            "userId" to userId,
            "userName" to userName,
            "userEmail" to userEmail,
            "pickupDate" to pickupDate,
            "returnDate" to returnDate,
            "pickupLocation" to pickupLocation,
            "notes" to notes,
            "status" to status,
            "pricePerDay" to pricePerDay,
            "numberOfDays" to numberOfDays,
            "totalAmount" to totalAmount,
            "downPaymentAmount" to downPaymentAmount,
            "paymentType" to paymentType,
            "paymentMethod" to paymentMethod,
            "paymentProofUrl" to paymentProofUrl,
            "paymentVerified" to paymentVerified,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt
        )
    }

    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_APPROVED = "approved"
        const val STATUS_DENIED = "denied"
        const val STATUS_RETURNED = "returned"
        const val STATUS_CANCELLED = "cancelled"

        fun statusLabels(): Map<String, String> = mapOf(
            STATUS_PENDING to "Pending",
            STATUS_APPROVED to "Approved",
            STATUS_DENIED to "Denied",
            STATUS_RETURNED to "Returned",
            STATUS_CANCELLED to "Cancelled"
        )
    }
}

