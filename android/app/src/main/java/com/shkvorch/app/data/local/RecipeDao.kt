package com.shkvorch.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY id")
    suspend fun getAll(): List<RecipeEntity>

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(recipes: List<RecipeEntity>)

    @Query("DELETE FROM recipes")
    suspend fun clear()

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): RecipeEntity?

    @Query("SELECT * FROM recipes WHERE category = :category ORDER BY id")
    suspend fun getByCategory(category: String): List<RecipeEntity>

    @Query("SELECT * FROM recipes WHERE category = :category AND timeMinutes <= :maxMinutes ORDER BY id")
    suspend fun getQuickByCategory(category: String, maxMinutes: Int): List<RecipeEntity>
}
