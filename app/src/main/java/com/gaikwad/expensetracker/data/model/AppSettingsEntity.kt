package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val trackerName: String = "Gaikwad Expense Tracker",
    val currency: String = "INR",
    val monthlyBudgetINR: Double = 35000.0,
    val privacyMode: Boolean = false,
    val pinSalt: String? = null,
    val pinHash: String? = null,
    val isLocked: Boolean = false,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val selectedTheme: String = "emerald-finance",
    val welcomeDismissed: Boolean = false,
    val updatedAt: Long = 0L,
    val upiDetectionEnabled: Boolean = false,
    val biometricEnabled: Boolean = false
)
