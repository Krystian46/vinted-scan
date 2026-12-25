package com.vinted.salescan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface SaleItemDao {
    @Query("SELECT * FROM sale_items WHERE barcode = :barcode LIMIT 1")
    fun findByBarcode(barcode: String): SaleItem?

    @Query("SELECT * FROM sale_items ORDER BY updatedAt DESC")
    fun getAll(): List<SaleItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(item: SaleItem)

    @Update
    fun update(item: SaleItem)

    @Query("DELETE FROM sale_items WHERE barcode = :barcode")
    fun deleteByBarcode(barcode: String)

    @Query("SELECT COUNT(*) FROM sale_items")
    fun count(): Int
}
