package com.gaikwad.expensetracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gaikwad.expensetracker.data.model.QuickShortcutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickShortcutDao {
    @Query("SELECT * FROM quick_shortcuts")
    fun getAllShortcuts(): Flow<List<QuickShortcutEntity>>

    @Query("SELECT * FROM quick_shortcuts")
    suspend fun getAllShortcutsSnapshot(): List<QuickShortcutEntity>

    @Query("SELECT * FROM quick_shortcuts WHERE id = :id LIMIT 1")
    suspend fun getShortcutById(id: String): QuickShortcutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shortcut: QuickShortcutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shortcuts: List<QuickShortcutEntity>)

    @Delete
    suspend fun delete(shortcut: QuickShortcutEntity)

    @Query("DELETE FROM quick_shortcuts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM quick_shortcuts")
    suspend fun deleteAll()
}
