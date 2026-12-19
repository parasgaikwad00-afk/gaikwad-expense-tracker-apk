package com.gaikwad.expensetracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gaikwad.expensetracker.data.model.CategoryBudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryBudgetDao {
    @Query("SELECT * FROM category_budgets")
    fun getAllCategoryBudgets(): Flow<List<CategoryBudgetEntity>>

    @Query("SELECT * FROM category_budgets")
    suspend fun getAllCategoryBudgetsSnapshot(): List<CategoryBudgetEntity>

    @Query("SELECT * FROM category_budgets WHERE category = :category LIMIT 1")
    suspend fun getBudgetByCategory(category: String): CategoryBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(categoryBudget: CategoryBudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categoryBudgets: List<CategoryBudgetEntity>)

    @Query("DELETE FROM category_budgets WHERE category = :category")
    suspend fun deleteByCategory(category: String)

    @Query("DELETE FROM category_budgets")
    suspend fun deleteAll()
}
