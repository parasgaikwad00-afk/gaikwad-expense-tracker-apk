package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["date", "createdAt"]),
        Index(value = ["category"]),
        Index(value = ["type"])
    ]
)
data class TransactionEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val amountINR: Double,
    val type: String, // "expense" | "income"
    val category: String,
    val paymentMethod: String,
    val date: String, // "YYYY-MM-DD"
    val recurringMonthly: Boolean = false,
    val notes: String? = null,
    val receiptImage: String? = null,
    val taxDeductible: Boolean = false,
    val reimbursable: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long? = null
)
