package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object UpiDetectionStatus {
    const val PENDING = "PENDING"
    const val CONFIRMED = "CONFIRMED"
    const val DISMISSED = "DISMISSED"
}

/**
 * Stores strictly sanitized, minimized UPI transaction detection metadata.
 * Raw notification bodies, OTPs, account numbers, and unrelated notification
 * content are never persisted.
 */
@Entity(
    tableName = "upi_detections",
    indices = [
        Index(value = ["upiRefId"]),
        Index(value = ["dedupeFingerprint"]),
        Index(value = ["status", "detectedAt"])
    ]
)
data class UpiDetectionEntity(
    @PrimaryKey
    val id: String,
    val sourcePackage: String,
    val appName: String,
    val amountINR: Double,
    val type: String, // "expense" | "income"
    val counterparty: String,
    val suggestedTitle: String,
    val suggestedCategory: String,
    val transactionDate: String, // "YYYY-MM-DD"
    val transactionTime: String, // "HH:mm"
    val detectedAt: Long,
    val upiRefId: String? = null,
    val dedupeFingerprint: String,
    val status: String = UpiDetectionStatus.PENDING,
    val confirmedTransactionId: String? = null,
    val resolvedAt: Long? = null
)
