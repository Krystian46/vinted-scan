package com.vinted.salescan.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SaleItem::class, Expense::class], version = 3, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun saleItemDao(): SaleItemDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        const val NAME = "vinted_scan.db"

        fun create(context: Context): AppDatabase {
            return builder(context, NAME).build()
        }

        fun createInMemory(context: Context): AppDatabase {
            return Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java)
                .allowMainThreadQueries()
                .addMigrations(Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3)
                .build()
        }

        fun builder(context: Context, name: String): Builder<AppDatabase> {
            return Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .addMigrations(Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3)
        }
    }
}
