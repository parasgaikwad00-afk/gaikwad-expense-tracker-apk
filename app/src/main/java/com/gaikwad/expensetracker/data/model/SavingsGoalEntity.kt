package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val targetINR: Double,
    val savedINR: Double,
    val deadline: String? = null,
    val color: String = "#10B981",
    val updatedAt: Long = 0L
)
