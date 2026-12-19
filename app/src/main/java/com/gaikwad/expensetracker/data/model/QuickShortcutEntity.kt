package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quick_shortcuts")
data class QuickShortcutEntity(
    @PrimaryKey
    val id: String,
    val label: String,
    val amountINR: Double,
    val category: String,
    val paymentMethod: String,
    val updatedAt: Long = 0L
)
