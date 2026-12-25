package com.vinted.salescan

import android.content.Intent
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.vinted.salescan.data.AppDatabase
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.SaleRepository
import com.vinted.salescan.scan.DataWedge
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = SalescanApp::class)
class MainActivityFlowTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: SaleRepository
    private lateinit var controller: ActivityController<MainActivity>
    private lateinit var activity: MainActivity

    @Before
    fun setUp() {
        AppExecutors.runSynchronously = true
        val app = ApplicationProvider.getApplicationContext<SalescanApp>()
        db = AppDatabase.createInMemory(app)
        repository = SaleRepository(db.saleItemDao(), db.expenseDao())
        app.replaceRepositoryForTests(repository, db)
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
    }

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
        db.close()
        AppExecutors.runSynchronously = false
    }

    @Test
    fun newScanDefaultsToNotSentAndCanBeSaved() {
        activity.onBarcodeScanned("5901234123457")
        assertEquals(ItemStatus.NOT_SENT, selectedFormStatus())
        activity.findViewById<EditText>(R.id.nameInput).setText("Blue jeans")
        activity.findViewById<EditText>(R.id.priceInput).setText("15,50")
        activity.findViewById<Button>(R.id.saveButton).performClick()

        val saved = repository.findByBarcode("5901234123457")
        assertNotNull(saved)
        assertEquals("Blue jeans", saved!!.productName)
        assertEquals(1550L, saved.priceCents)
        assertEquals(ItemStatus.NOT_SENT, saved.itemStatus)
        assertEquals("Not sent", activity.findViewById<TextView>(R.id.resultStatus).text.toString())
        assertEquals("€15.50", activity.findViewById<TextView>(R.id.resultPrice).text.toString())
        assertEquals(0L, saved.purchasePriceCents)
        assertEquals("Net €15.50", activity.findViewById<TextView>(R.id.resultNet).text.toString())
    }

    @Test
    fun blankAndZeroPurchasePriceAreAccepted() {
        activity.onBarcodeScanned("FREE001")
        activity.findViewById<EditText>(R.id.nameInput).setText("Gift scarf")
        activity.findViewById<EditText>(R.id.priceInput).setText("12.00")
        activity.findViewById<EditText>(R.id.purchasePriceInput).setText("")
        activity.findViewById<Button>(R.id.saveButton).performClick()
        assertEquals(0L, repository.findByBarcode("FREE001")?.purchasePriceCents)

        activity.onBarcodeScanned("FREE002")
        activity.findViewById<EditText>(R.id.nameInput).setText("Free top")
        activity.findViewById<EditText>(R.id.priceInput).setText("8")
        activity.findViewById<EditText>(R.id.purchasePriceInput).setText("0")
        activity.findViewById<Button>(R.id.saveButton).performClick()
        assertEquals(0L, repository.findByBarcode("FREE002")?.purchasePriceCents)

        activity.onBarcodeScanned("FREE003")
        activity.findViewById<EditText>(R.id.nameInput).setText("Free jeans")
        activity.findViewById<EditText>(R.id.priceInput).setText("10")
        activity.findViewById<EditText>(R.id.purchasePriceInput).setText("0.00")
        activity.findViewById<Button>(R.id.saveButton).performClick()
        assertEquals(0L, repository.findByBarcode("FREE003")?.purchasePriceCents)
        assertEquals(ItemStatus.NOT_SENT, repository.findByBarcode("FREE003")?.itemStatus)
    }

    @Test
    fun statsIncludeCostsAndStandaloneExpenses() {
        repository.saveNew("STAT1", "Coat", 4000, ItemStatus.SENT, purchasePriceCents = 1000)
        activity.addExpenseForTests("Tape", 250)
        activity.findViewById<Button>(R.id.tabStatsButton).performClick()
        assertEquals("€40.00", activity.findViewById<TextView>(R.id.statsEarnings).text.toString())
        assertEquals("€12.50", activity.findViewById<TextView>(R.id.statsExpenses).text.toString())
        assertEquals("€27.50", activity.findViewById<TextView>(R.id.statsNetProfit).text.toString())
    }

    @Test
    fun userCanSaveNewItemAsSent() {
        activity.onBarcodeScanned("SENT001")
        activity.findViewById<EditText>(R.id.nameInput).setText("Jacket")
        activity.findViewById<EditText>(R.id.priceInput).setText("20")
        activity.findViewById<RadioButton>(R.id.statusSentRadio).isChecked = true
        activity.findViewById<Button>(R.id.saveButton).performClick()

        assertEquals(ItemStatus.SENT, repository.findByBarcode("SENT001")?.itemStatus)
        assertEquals("Sent", activity.findViewById<TextView>(R.id.resultStatus).text.toString())
    }

    @Test
    fun scanningSavedItemDoesNotChangeStatus() {
        repository.saveNew("KEEP001", "Boots", 3000, ItemStatus.SENT)
        activity.onBarcodeScanned("KEEP001")
        assertEquals(ItemStatus.SENT, repository.findByBarcode("KEEP001")?.itemStatus)
        assertEquals("Boots", activity.findViewById<TextView>(R.id.resultName).text.toString())
        assertEquals("Sent", activity.findViewById<TextView>(R.id.resultStatus).text.toString())
    }

    @Test
    fun editingNameAndPriceKeepsStatusUnlessUserChangesIt() {
        repository.saveNew("EDIT001", "Boots", 3000, ItemStatus.SENT)
        activity.onBarcodeScanned("EDIT001")
        activity.findViewById<Button>(R.id.resultEditButton).performClick()
        activity.findViewById<EditText>(R.id.nameInput).setText("Leather boots")
        activity.findViewById<EditText>(R.id.priceInput).setText("32.00")
        activity.findViewById<Button>(R.id.saveButton).performClick()

        val updated = repository.findByBarcode("EDIT001")
        assertEquals("Leather boots", updated?.productName)
        assertEquals(3200L, updated?.priceCents)
        assertEquals(ItemStatus.SENT, updated?.itemStatus)
    }

    @Test
    fun markSentFromScanScreenAndListFilter() {
        repository.saveNew("LIST001", "Scarf", 800, ItemStatus.NOT_SENT)
        activity.onBarcodeScanned("LIST001")
        activity.findViewById<Button>(R.id.resultToggleStatusButton).performClick()
        assertEquals(ItemStatus.SENT, repository.findByBarcode("LIST001")?.itemStatus)

        activity.findViewById<Button>(R.id.tabSavedButton).performClick()
        activity.findViewById<Button>(R.id.filterNotSentButton).performClick()
        assertEquals(
            android.view.View.VISIBLE,
            activity.findViewById<TextView>(R.id.emptyListLabel).visibility
        )

        activity.findViewById<Button>(R.id.filterSentButton).performClick()
        assertEquals(
            android.view.View.GONE,
            activity.findViewById<TextView>(R.id.emptyListLabel).visibility
        )
    }

    @Test
    fun searchFindsByNameBarcodeAndPrice() {
        repository.saveNew("AAA111", "Blue jeans", 1550, ItemStatus.NOT_SENT)
        repository.saveNew("BBB222", "Red dress", 2200, ItemStatus.SENT)
        activity.findViewById<Button>(R.id.tabSavedButton).performClick()
        activity.findViewById<EditText>(R.id.searchInput).setText("dress")
        assertEquals(
            android.view.View.GONE,
            activity.findViewById<TextView>(R.id.emptyListLabel).visibility
        )
        activity.findViewById<EditText>(R.id.searchInput).setText("no-such-item")
        assertEquals(
            android.view.View.VISIBLE,
            activity.findViewById<TextView>(R.id.emptyListLabel).visibility
        )
    }

    @Test
    fun manualEntryLooksUpBarcode() {
        activity.findViewById<EditText>(R.id.manualBarcodeInput).setText("MANUAL1")
        activity.findViewById<Button>(R.id.lookUpButton).performClick()
        assertTrue(activity.findViewById<TextView>(R.id.formBarcode).text.contains("MANUAL1"))
    }

    @Test
    fun dataWedgeIntentOpensSavedItem() {
        repository.saveNew("DW001", "Hat", 999, ItemStatus.NOT_SENT)
        val intent = Intent(activity, MainActivity::class.java).apply {
            action = DataWedge.SCAN_ACTION
            putExtra(DataWedge.EXTRA_DATA_STRING, "DW001")
        }
        controller.newIntent(intent)
        assertEquals("Hat", activity.findViewById<TextView>(R.id.resultName).text.toString())
        assertEquals(ItemStatus.NOT_SENT, repository.findByBarcode("DW001")?.itemStatus)
    }

    @Test
    fun quickTrackScanDoesNotCreateItemOrChangeStatus() {
        repository.saveNew("KEEP002", "Hat", 999, ItemStatus.SENT)
        activity.findViewById<Button>(R.id.tabTrackButton).performClick()
        activity.onBarcodeScanned("1Z999AA10123456784")
        assertEquals(1, repository.getAll().size)
        assertEquals(ItemStatus.SENT, repository.findByBarcode("KEEP002")?.itemStatus)
        assertEquals(null, repository.findByBarcode("1Z999AA10123456784"))
    }

    @Test
    fun attachingShippingLabelDoesNotChangeStatus() {
        repository.saveNew("SHIP001", "Scarf", 800, ItemStatus.SENT)
        activity.onBarcodeScanned("SHIP001")
        activity.startAttachModeForTests("SHIP001")
        activity.onBarcodeScanned("1Z999AA10123456784")

        val updated = repository.findByBarcode("SHIP001")
        assertEquals("1Z999AA10123456784", updated?.trackingNumber)
        assertEquals("ups", updated?.carrier)
        assertEquals(ItemStatus.SENT, updated?.itemStatus)
    }

    @Test
    fun deleteRemovesSavedItem() {
        repository.saveNew("DEL001", "Belt", 500, ItemStatus.NOT_SENT)
        activity.onBarcodeScanned("DEL001")
        activity.findViewById<Button>(R.id.resultDeleteButton).performClick()
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(null, repository.findByBarcode("DEL001"))
    }

    private fun selectedFormStatus(): ItemStatus {
        return if (activity.findViewById<RadioButton>(R.id.statusSentRadio).isChecked) {
            ItemStatus.SENT
        } else {
            ItemStatus.NOT_SENT
        }
    }
}
