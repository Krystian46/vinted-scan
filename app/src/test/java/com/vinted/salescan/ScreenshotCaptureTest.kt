package com.vinted.salescan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.Button
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import com.vinted.salescan.data.AppDatabase
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.SaleRepository
import com.vinted.salescan.tracking.Carrier
import com.vinted.salescan.tracking.TrackingActivity
import com.vinted.salescan.tracking.TrackingLookup
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [27], application = SalescanApp::class, qualifiers = "w480dp-h800dp-port")
class ScreenshotCaptureTest {
    private lateinit var db: AppDatabase
    private lateinit var controller: ActivityController<MainActivity>
    private lateinit var activity: MainActivity
    private val outDir = File("/opt/cursor/artifacts")

    @Before
    fun setUp() {
        AppExecutors.runSynchronously = true
        val app = ApplicationProvider.getApplicationContext<SalescanApp>()
        db = AppDatabase.createInMemory(app)
        val repository = SaleRepository(db.saleItemDao(), db.expenseDao())
        repository.saveNew("BBB222", "Red dress", 2200, ItemStatus.SENT, purchasePriceCents = 400)
        repository.saveNew("CCC333", "Wool scarf", 1200, ItemStatus.NOT_SENT, purchasePriceCents = 0)
        repository.addExpense("Shipping boxes", 500)
        app.replaceRepositoryForTests(repository, db)
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
        assumeTrue("Artifact directory is not available", outDir.exists() || outDir.mkdirs())
    }

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
        db.close()
        AppExecutors.runSynchronously = false
    }

    @Test
    fun captureCoreScreens() {
        capture("scan_ready.png")

        activity.findViewById<EditText>(R.id.manualBarcodeInput).setText("5901234123457")
        activity.findViewById<Button>(R.id.lookUpButton).performClick()
        activity.findViewById<EditText>(R.id.nameInput).setText("Blue jeans")
        activity.findViewById<EditText>(R.id.priceInput).setText("15.50")
        activity.findViewById<EditText>(R.id.purchasePriceInput).setText("0.00")
        capture("new_item_form_not_sent.png")
        capture("new_item_form_zero_cost.png")

        activity.findViewById<EditText>(R.id.nameInput).setText("Blue jeans")
        activity.findViewById<EditText>(R.id.priceInput).setText("15.50")
        activity.findViewById<EditText>(R.id.purchasePriceInput).setText("0")
        activity.findViewById<Button>(R.id.saveButton).performClick()
        capture("saved_item_not_sent.png")

        activity.findViewById<Button>(R.id.resultToggleStatusButton).performClick()
        capture("saved_item_sent.png")

        activity.findViewById<Button>(R.id.tabSavedButton).performClick()
        capture("saved_list.png")
        capture("saved_list_countdown_profit.png")

        activity.findViewById<Button>(R.id.tabStatsButton).performClick()
        capture("stats_screen.png")

        activity.findViewById<Button>(R.id.filterNotSentButton).performClick()
        capture("filter_not_sent.png")

        activity.findViewById<Button>(R.id.tabScanButton).performClick()
        activity.onBarcodeScanned("BBB222")
        capture("saved_item_track_button.png")

        activity.findViewById<Button>(R.id.tabTrackButton).performClick()
        capture("track_label_screen.png")

        val tracking = Robolectric.buildActivity(
            TrackingActivity::class.java,
            TrackingActivity.intent(
                activity,
                TrackingLookup("6A12345678901", "6A12345678901", Carrier.LA_POSTE),
                allowLink = true
            )
        ).setup().get()
        capture(tracking, "tracking_screen.png")
    }

    private fun capture(name: String) {
        capture(activity, name)
    }

    private fun capture(target: android.app.Activity, name: String) {
        val view = target.window.decorView
        val width = 480
        val height = 800
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(outDir, name)).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }
}
