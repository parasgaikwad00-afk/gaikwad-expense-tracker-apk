package com.gaikwad.expensetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object SyncEntityType {
    const val TRANSACTION = "transaction"
    const val GOAL = "goal"
    const val SHORTCUT = "shortcut"
    const val CATEGORY_BUDGET = "category_budget"
    const val SETTINGS = "settings"
}

object SyncOperation {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"
}

fun buildSyncKey(entityType: String, entityId: String): String = "$entityType:$entityId"

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey
    val queueKey: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val localUpdatedAt: Long,
    val queuedAt: Long,
    val retryCount: Int = 0,
    val lastError: String? = null
)

@Entity(tableName = "sync_tombstones")
data class SyncTombstoneEntity(
    @PrimaryKey
    val tombstoneKey: String,
    val entityType: String,
    val entityId: String,
    val deletedAt: Long
)

@Entity(tableName = "synced_keys")
data class SyncedKeyEntity(
    @PrimaryKey
    val syncedKey: String, // "$userUid:$entityType:$entityId"
    val userUid: String,
    val entityType: String,
    val entityId: String,
    val lastSyncedVersion: Long
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey
    val id: Int = 1,
    val lastSyncedUid: String? = null,
    val lastSyncedAt: Long? = null,
    val lastError: String? = null
)
