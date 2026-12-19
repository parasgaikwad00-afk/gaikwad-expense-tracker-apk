package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey
    val category: String,
    val budgetINR: Double,
    val updatedAt: Long = 0L
)
