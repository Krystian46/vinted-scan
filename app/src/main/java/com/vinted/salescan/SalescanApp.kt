package com.vinted.salescan

import android.app.Application
import com.vinted.salescan.data.AppDatabase
import com.vinted.salescan.data.SaleRepository

class SalescanApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var repository: SaleRepository
        private set

    override fun onCreate() {
        super.onCreate()
        if (!::repository.isInitialized) {
            database = AppDatabase.create(this)
            repository = SaleRepository(database.saleItemDao(), database.expenseDao())
        }
    }

    fun replaceRepositoryForTests(repository: SaleRepository, database: AppDatabase) {
        this.repository = repository
        this.database = database
    }
}
