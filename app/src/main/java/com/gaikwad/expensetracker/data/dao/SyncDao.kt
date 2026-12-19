package com.gaikwad.expensetracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gaikwad.expensetracker.data.model.SyncMetadataEntity
import com.gaikwad.expensetracker.data.model.SyncQueueEntity
import com.gaikwad.expensetracker.data.model.SyncTombstoneEntity
import com.gaikwad.expensetracker.data.model.SyncedKeyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
    // Queue
    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observeQueueCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue")
    suspend fun getQueueCount(): Int

    @Query("SELECT * FROM sync_queue ORDER BY queuedAt ASC")
    suspend fun getAllQueueItems(): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE queueKey = :key LIMIT 1")
    suspend fun getQueueItem(key: String): SyncQueueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueItem(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE queueKey = :key")
    suspend fun deleteQueueItem(key: String)

    @Query("DELETE FROM sync_queue")
    suspend fun clearQueue()

    // Tombstones
    @Query("SELECT * FROM sync_tombstones WHERE tombstoneKey = :key LIMIT 1")
    suspend fun getTombstone(key: String): SyncTombstoneEntity?

    @Query("SELECT * FROM sync_tombstones WHERE entityType = :entityType")
    suspend fun getTombstonesByType(entityType: String): List<SyncTombstoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTombstone(tombstone: SyncTombstoneEntity)

    @Query("DELETE FROM sync_tombstones WHERE tombstoneKey = :key")
    suspend fun deleteTombstone(key: String)

    @Query("DELETE FROM sync_tombstones")
    suspend fun clearTombstones()

    // Synced Keys
    @Query("SELECT * FROM synced_keys WHERE userUid = :userUid AND entityType = :entityType")
    suspend fun getSyncedKeys(userUid: String, entityType: String): List<SyncedKeyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncedKey(item: SyncedKeyEntity)

    @Query("DELETE FROM synced_keys WHERE syncedKey = :syncedKey")
    suspend fun deleteSyncedKey(syncedKey: String)

    @Query("DELETE FROM synced_keys WHERE userUid = :userUid")
    suspend fun clearSyncedKeysForUser(userUid: String)

    // Metadata
    @Query("SELECT * FROM sync_metadata WHERE id = 1 LIMIT 1")
    fun observeMetadata(): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM sync_metadata WHERE id = 1 LIMIT 1")
    suspend fun getMetadataSnapshot(): SyncMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(metadata: SyncMetadataEntity)
}
