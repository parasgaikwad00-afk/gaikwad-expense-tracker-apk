package com.gaikwad.expensetracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UpiDetectionDao {
    @Query("SELECT * FROM upi_detections WHERE status = 'PENDING' ORDER BY detectedAt DESC")
    fun observePendingDetections(): Flow<List<UpiDetectionEntity>>

    @Query("SELECT * FROM upi_detections ORDER BY detectedAt DESC LIMIT 100")
    fun observeDetectionHistory(): Flow<List<UpiDetectionEntity>>

    @Query("SELECT * FROM upi_detections WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UpiDetectionEntity?

    @Query("SELECT * FROM upi_detections WHERE upiRefId = :upiRefId LIMIT 1")
    suspend fun findByUpiRefId(upiRefId: String): UpiDetectionEntity?

    @Query("SELECT * FROM upi_detections WHERE dedupeFingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): UpiDetectionEntity?

    @Query(
        """
        SELECT * FROM upi_detections
        WHERE type = :type
          AND amountINR BETWEEN :minAmount AND :maxAmount
          AND LOWER(TRIM(counterparty)) = :counterpartyLower
          AND detectedAt BETWEEN :windowStartMillis AND :windowEndMillis
        LIMIT 1
        """
    )
    suspend fun findRecentMatchingFallback(
        type: String,
        minAmount: Double,
        maxAmount: Double,
        counterpartyLower: String,
        windowStartMillis: Long,
        windowEndMillis: Long
    ): UpiDetectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(detection: UpiDetectionEntity)

    @Query("UPDATE upi_detections SET status = :status, confirmedTransactionId = :confirmedTransactionId, resolvedAt = :resolvedAt WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
        confirmedTransactionId: String?,
        resolvedAt: Long
    )

    @Query("DELETE FROM upi_detections WHERE status != 'PENDING'")
    suspend fun clearResolvedHistory()

    @Query("DELETE FROM upi_detections")
    suspend fun deleteAll()
}
