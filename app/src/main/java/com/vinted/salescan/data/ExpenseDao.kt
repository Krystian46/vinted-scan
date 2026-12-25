package com.vinted.salescan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun getAll(): List<Expense>

    @Insert
    fun insert(expense: Expense): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    fun deleteById(id: Long)
}
