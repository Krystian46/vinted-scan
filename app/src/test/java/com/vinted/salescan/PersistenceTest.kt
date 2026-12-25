package com.vinted.salescan

import androidx.test.core.app.ApplicationProvider
import com.vinted.salescan.data.AppDatabase
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.SaleRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class PersistenceTest {
    @Test
    fun dataSurvivesDatabaseReopen() {
        val context = ApplicationProvider.getApplicationContext<SalescanApp>()
        context.deleteDatabase(AppDatabase.NAME)

        val first = AppDatabase.builder(context, AppDatabase.NAME)
            .allowMainThreadQueries()
            .build()
        SaleRepository(first.saleItemDao(), first.expenseDao()).saveNew("PERS001", "Coat", 4500, ItemStatus.SENT)
        first.close()

        val second = AppDatabase.builder(context, AppDatabase.NAME)
            .allowMainThreadQueries()
            .build()
        val restored = SaleRepository(second.saleItemDao(), second.expenseDao()).findByBarcode("PERS001")
        second.close()
        context.deleteDatabase(AppDatabase.NAME)

        assertEquals("Coat", restored?.productName)
        assertEquals(4500L, restored?.priceCents)
        assertEquals(ItemStatus.SENT, restored?.itemStatus)
    }
}
