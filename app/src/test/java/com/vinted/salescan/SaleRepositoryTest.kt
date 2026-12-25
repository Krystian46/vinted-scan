package com.vinted.salescan

import androidx.test.core.app.ApplicationProvider
import com.vinted.salescan.data.AppDatabase
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.SaleRepository
import com.vinted.salescan.data.StatusFilter
import com.vinted.salescan.export.CsvExporter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class SaleRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: SaleRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<SalescanApp>()
        db = AppDatabase.createInMemory(context)
        repository = SaleRepository(db.saleItemDao(), db.expenseDao()) { 1_700_000_000_000L }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun newItemKeepsUserChosenStatus() {
        val saved = repository.saveNew("111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        assertEquals(ItemStatus.NOT_SENT, saved.itemStatus)
        val sent = repository.saveNew("222", "Jacket", 2000, ItemStatus.SENT)
        assertEquals(ItemStatus.SENT, sent.itemStatus)
    }

    @Test
    fun lookupAndDetailEditDoNotChangeStatus() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.SENT)
        val found = repository.findByBarcode("111")
        assertEquals(ItemStatus.SENT, found?.itemStatus)

        val updated = repository.updateDetails("111", "Blue jeans slim", 1600)
        assertEquals("Blue jeans slim", updated?.productName)
        assertEquals(1600L, updated?.priceCents)
        assertEquals(ItemStatus.SENT, updated?.itemStatus)
    }

    @Test
    fun statusChangesOnlyWhenExplicitlySet() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        val sent = repository.setStatus("111", ItemStatus.SENT)
        assertEquals(ItemStatus.SENT, sent?.itemStatus)
        val notSent = repository.setStatus("111", ItemStatus.NOT_SENT)
        assertEquals(ItemStatus.NOT_SENT, notSent?.itemStatus)
    }

    @Test
    fun searchAndStatusFilter() {
        repository.saveNew("AAA111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        repository.saveNew("BBB222", "Red dress", 2200, ItemStatus.SENT)
        repository.saveNew("CCC333", "Boots", 1550, ItemStatus.NOT_SENT)

        assertEquals(2, repository.search("15.50", StatusFilter.ALL).size)
        assertEquals(1, repository.search("dress", StatusFilter.ALL).size)
        assertEquals(1, repository.search("AAA", StatusFilter.ALL).size)
        assertEquals(2, repository.search("", StatusFilter.NOT_SENT).size)
        assertEquals(1, repository.search("", StatusFilter.SENT).size)
        assertEquals("Red dress", repository.search("", StatusFilter.SENT).single().productName)
    }

    @Test
    fun deleteRemovesItem() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        repository.delete("111")
        assertNull(repository.findByBarcode("111"))
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun attachingLabelDoesNotChangeStatus() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.SENT)
        val updated = repository.attachTracking("111", "12345678", "mondial_relay")
        assertEquals("12345678", updated?.trackingNumber)
        assertEquals("mondial_relay", updated?.carrier)
        assertEquals(ItemStatus.SENT, updated?.itemStatus)
        assertEquals(ItemStatus.SENT, repository.findByBarcode("111")?.itemStatus)
    }

    @Test
    fun csvIncludesTracking() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        repository.attachTracking("111", "6A12345678901", "la_poste")
        val csv = CsvExporter.toCsv(repository.getAll())
        assertTrue(csv.contains("6A12345678901,la_poste"))
        assertEquals(ItemStatus.NOT_SENT, repository.findByBarcode("111")?.itemStatus)
    }

    @Test
    fun zeroAndBlankPurchasePriceAreAccepted() {
        val saved = repository.saveNew("FREE1", "Gift scarf", 1200, ItemStatus.NOT_SENT, purchasePriceCents = 0)
        assertEquals(0L, saved.purchasePriceCents)
        assertEquals(1200L, saved.netProfitCents)
        val updated = repository.updateDetails("FREE1", "Gift scarf", 1200, purchasePriceCents = 0)
        assertEquals(0L, updated?.purchasePriceCents)
    }

    @Test
    fun statsSubtractItemCostsAndStandaloneExpenses() {
        repository.saveNew("111", "Blue jeans", 2000, ItemStatus.SENT, purchasePriceCents = 500)
        repository.saveNew("222", "Free top", 1500, ItemStatus.NOT_SENT, purchasePriceCents = 0)
        repository.addExpense("Shipping boxes", 300)
        val stats = repository.stats(com.vinted.salescan.data.StatsPeriod.ALL_TIME, 1_700_000_000_000L)
        assertEquals(3500L, stats.earningsCents)
        assertEquals(800L, stats.expensesCents)
        assertEquals(2700L, stats.netProfitCents)
        assertEquals(2, stats.totalItems)
        assertEquals(1, stats.sentCount)
        assertEquals(1, stats.notSentCount)
    }

    @Test
    fun csvIncludesPurchasePriceNetProfitAndShipBy() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.NOT_SENT, purchasePriceCents = 250)
        val item = repository.findByBarcode("111")!!
        val csv = CsvExporter.toCsv(listOf(item))
        assertTrue(csv.contains("purchase_price,net_profit,ship_by_date"))
        assertTrue(csv.contains("2.50,13.00," + com.vinted.salescan.data.BusinessDays.formatEpochDay(item.shipByEpochDay)))
    }

    @Test
    fun csvIncludesStatus() {
        repository.saveNew("111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        val csv = CsvExporter.toCsv(repository.getAll())
        assertTrue(csv.contains("barcode,product_name,price_eur,status,tracking_number,carrier,purchase_price,net_profit,ship_by_date"))
        assertTrue(csv.contains("111,Blue jeans,15.50,not_sent,,,0.00,15.50,"))
    }
}
