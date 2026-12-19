package com.gaikwad.expensetracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gaikwad.expensetracker.data.model.AppSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun getSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsSnapshot(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(settings: AppSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(settings: AppSettingsEntity)

    @Query("UPDATE app_settings SET isLocked = :isLocked WHERE id = 1")
    suspend fun setLocked(isLocked: Boolean)

    @Query("UPDATE app_settings SET privacyMode = :privacyMode, updatedAt = :updatedAt WHERE id = 1")
    suspend fun setPrivacyMode(privacyMode: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE app_settings SET currency = :currency, updatedAt = :updatedAt WHERE id = 1")
    suspend fun setCurrency(currency: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE app_settings SET monthlyBudgetINR = :budget, updatedAt = :updatedAt WHERE id = 1")
    suspend fun setMonthlyBudget(budget: Double, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE app_settings SET trackerName = :trackerName, currency = :currency, monthlyBudgetINR = :monthlyBudgetINR, privacyMode = :privacyMode, selectedTheme = :selectedTheme, updatedAt = :updatedAt WHERE id = 1")
    suspend fun updateSyncablePreferences(
        trackerName: String,
        currency: String,
        monthlyBudgetINR: Double,
        privacyMode: Boolean,
        selectedTheme: String,
        updatedAt: Long
    )

    @Query("UPDATE app_settings SET pinSalt = :pinSalt, pinHash = :pinHash, failedPinAttempts = 0, pinLockoutUntilMillis = 0 WHERE id = 1")
    suspend fun setPin(pinSalt: String?, pinHash: String?)

    @Query("UPDATE app_settings SET failedPinAttempts = :attempts, pinLockoutUntilMillis = :lockoutUntilMillis WHERE id = 1")
    suspend fun updatePinAttempts(attempts: Int, lockoutUntilMillis: Long)

    @Query("UPDATE app_settings SET upiDetectionEnabled = :enabled WHERE id = 1")
    suspend fun setUpiDetectionEnabled(enabled: Boolean)

    @Query("UPDATE app_settings SET biometricEnabled = :enabled WHERE id = 1")
    suspend fun setBiometricEnabled(enabled: Boolean)
}
