package com.vinted.salescan

import android.app.DatePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.vinted.salescan.data.BusinessDays
import com.vinted.salescan.data.CountdownUrgency
import com.vinted.salescan.data.Expense
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.PriceFormat
import com.vinted.salescan.data.SaleItem
import com.vinted.salescan.data.SaleRepository
import com.vinted.salescan.data.ShippingCountdown
import com.vinted.salescan.data.StatsPeriod
import com.vinted.salescan.data.StatusFilter
import com.vinted.salescan.databinding.ActivityMainBinding
import com.vinted.salescan.export.CsvExporter
import com.vinted.salescan.scan.BarcodeNormalizer
import com.vinted.salescan.scan.DataWedge
import com.vinted.salescan.scan.ScanDeduper
import com.vinted.salescan.tracking.CarrierDetector
import com.vinted.salescan.tracking.TrackingActivity
import com.vinted.salescan.ui.SaleItemAdapter
import java.io.File
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: SaleRepository
    private lateinit var adapter: SaleItemAdapter

    private val deduper = ScanDeduper()
    private val wedgeBuffer = StringBuilder()

    private var currentItem: SaleItem? = null
    private var formBarcode: String? = null
    private var formIsNew: Boolean = true
    private var statusFilter: StatusFilter = StatusFilter.ALL
    private var statsPeriod: StatsPeriod = StatsPeriod.ALL_TIME
    private var formShipByEpochDay: Long = 0
    private var receiverRegistered = false
    private var attachTargetBarcode: String? = null

    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            DataWedge.extractBarcode(intent)?.let { onBarcodeScanned(it) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = (application as SalescanApp).repository
        adapter = SaleItemAdapter(
            onOpen = { item -> showSavedItem(item) },
            onToggleStatus = { item -> toggleStatus(item) },
            onTrack = { item -> showTrackChoices(item) }
        )
        binding.itemsList.layoutManager = LinearLayoutManager(this)
        binding.itemsList.adapter = adapter

        bindUi()
        DataWedge.configureProfile(this)
        handleIncomingIntent(intent)
        showScanPanel()
        refreshList()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        registerScanReceiver()
        refocusWedgeIfIdle()
    }

    override fun onPause() {
        unregisterScanReceiver()
        super.onPause()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (shouldCaptureWedgeKeys() && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_TAB -> {
                    submitWedgeBuffer()
                    return true
                }
                else -> {
                    val unicode = event.unicodeChar
                    if (unicode != 0) {
                        wedgeBuffer.append(unicode.toChar())
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun bindUi() {
        binding.helpButton.setOnClickListener { showHelp() }
        binding.lookUpButton.setOnClickListener { submitManualBarcode() }
        binding.manualBarcodeInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitManualBarcode()
                true
            } else {
                false
            }
        }
        binding.tabScanButton.setOnClickListener { showScanPanel() }
        binding.tabTrackButton.setOnClickListener { showTrackPanel() }
        binding.tabSavedButton.setOnClickListener { showListPanel() }
        binding.tabStatsButton.setOnClickListener { showStatsPanel() }
        binding.periodAllButton.setOnClickListener { setStatsPeriod(StatsPeriod.ALL_TIME) }
        binding.periodMonthButton.setOnClickListener { setStatsPeriod(StatsPeriod.THIS_MONTH) }
        binding.periodWeekButton.setOnClickListener { setStatsPeriod(StatsPeriod.THIS_WEEK) }
        binding.addExpenseButton.setOnClickListener { showAddExpenseDialog() }
        binding.changeShipByButton.setOnClickListener { pickShipByDate() }
        binding.scanShippingLabelButton.setOnClickListener { showTrackPanel() }
        binding.trackLookUpButton.setOnClickListener { submitManualTracking() }
        binding.trackManualInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitManualTracking()
                true
            } else {
                false
            }
        }
        binding.cancelScanModeButton.setOnClickListener { cancelAttachMode() }
        binding.resultTrackButton.setOnClickListener {
            currentItem?.let { showTrackChoices(it) }
        }
        binding.formTrackButton.setOnClickListener {
            currentItem?.let { showTrackChoices(it) }
        }
        binding.resultToggleStatusButton.setOnClickListener {
            currentItem?.let { toggleStatus(it) }
        }
        binding.resultEditButton.setOnClickListener {
            currentItem?.let { openForm(it.barcode, isNew = false, existing = it) }
        }
        binding.resultDeleteButton.setOnClickListener {
            currentItem?.let { confirmDelete(it.barcode) }
        }
        binding.saveButton.setOnClickListener { saveForm() }
        binding.cancelFormButton.setOnClickListener { closeForm() }
        binding.formDeleteButton.setOnClickListener {
            formBarcode?.let { confirmDelete(it) }
        }
        binding.filterAllButton.setOnClickListener { setFilter(StatusFilter.ALL) }
        binding.filterNotSentButton.setOnClickListener { setFilter(StatusFilter.NOT_SENT) }
        binding.filterSentButton.setOnClickListener { setFilter(StatusFilter.SENT) }
        binding.exportButton.setOnClickListener { exportCsv() }
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                refreshList()
            }
        })
        binding.wedgeInput.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_DONE || enter) {
                val text = binding.wedgeInput.text?.toString().orEmpty()
                binding.wedgeInput.setText("")
                BarcodeNormalizer.normalize(text)?.let { onBarcodeScanned(it) }
                true
            } else {
                false
            }
        }
        binding.wedgeInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val value = s?.toString().orEmpty()
                if (value.contains('\n') || value.contains('\r')) {
                    binding.wedgeInput.setText("")
                    BarcodeNormalizer.normalize(value)?.let { onBarcodeScanned(it) }
                }
            }
        })
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == DataWedge.SCAN_ACTION) {
            DataWedge.extractBarcode(intent)?.let { onBarcodeScanned(it) }
        }
    }

    private fun registerScanReceiver() {
        if (receiverRegistered) {
            return
        }
        val filter = IntentFilter().apply {
            addAction(DataWedge.SCAN_ACTION)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(scanReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(scanReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun unregisterScanReceiver() {
        if (!receiverRegistered) {
            return
        }
        unregisterReceiver(scanReceiver)
        receiverRegistered = false
    }

    fun onBarcodeScanned(raw: String) {
        val barcode = BarcodeNormalizer.normalize(raw) ?: return
        if (!deduper.shouldAccept(barcode)) {
            return
        }
        if (attachTargetBarcode != null) {
            attachScannedLabel(barcode)
            return
        }
        if (binding.trackPanel.visibility == View.VISIBLE) {
            openTracking(barcode, allowLink = true)
            return
        }
        AppExecutors.io {
            val existing = repository.findByBarcode(barcode)
            AppExecutors.main {
                if (existing == null) {
                    openForm(barcode, isNew = true, existing = null)
                } else {
                    showSavedItem(existing)
                }
            }
        }
    }

    private fun attachScannedLabel(raw: String) {
        val target = attachTargetBarcode ?: return
        val lookup = CarrierDetector.detect(raw)
        if (lookup.trackingNumber.isBlank()) {
            toast(getString(R.string.error_tracking))
            return
        }
        AppExecutors.io {
            val updated = repository.attachTracking(
                target,
                lookup.trackingNumber,
                lookup.carrier.storageValue
            )
            AppExecutors.main {
                attachTargetBarcode = null
                updateAttachBanner()
                if (updated != null) {
                    toast(getString(R.string.label_attached))
                    showSavedItem(updated)
                    startActivity(TrackingActivity.intent(this, lookup, allowLink = false))
                }
            }
        }
    }

    private fun openTracking(raw: String, allowLink: Boolean) {
        val lookup = CarrierDetector.detect(raw)
        if (lookup.trackingNumber.isBlank()) {
            toast(getString(R.string.error_tracking))
            return
        }
        startActivity(TrackingActivity.intent(this, lookup, allowLink))
    }

    private fun submitManualTracking() {
        val value = BarcodeNormalizer.normalize(binding.trackManualInput.text?.toString())
        if (value == null) {
            toast(getString(R.string.error_tracking))
            return
        }
        binding.trackManualInput.setText("")
        openTracking(value, allowLink = true)
    }

    private fun showTrackChoices(item: SaleItem) {
        val options = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()
        if (!item.trackingNumber.isNullOrBlank()) {
            options.add(getString(R.string.track_attached_label))
            actions.add {
                openTracking(item.trackingNumber!!, allowLink = false)
            }
        }
        options.add(getString(R.string.track_this_barcode))
        actions.add { openTracking(item.barcode, allowLink = false) }
        options.add(getString(R.string.scan_shipping_label))
        actions.add { startAttachMode(item) }
        AlertDialog.Builder(this)
            .setTitle(R.string.track)
            .setItems(options.toTypedArray()) { _, which -> actions[which].invoke() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    fun startAttachModeForTests(barcode: String) {
        repository.findByBarcode(barcode)?.let { startAttachMode(it) }
    }

    private fun startAttachMode(item: SaleItem) {
        currentItem = item
        attachTargetBarcode = item.barcode
        showScanPanel()
        updateAttachBanner()
    }

    private fun cancelAttachMode() {
        attachTargetBarcode = null
        updateAttachBanner()
    }

    private fun updateAttachBanner() {
        val attaching = attachTargetBarcode != null
        binding.scanModeBanner.visibility = if (attaching) View.VISIBLE else View.GONE
        binding.cancelScanModeButton.visibility = if (attaching) View.VISIBLE else View.GONE
        if (attaching) {
            val name = currentItem?.productName ?: attachTargetBarcode
            binding.scanModeBanner.text = getString(R.string.attach_label_banner) + "\n" + name
        }
    }

    private fun submitManualBarcode() {
        val barcode = BarcodeNormalizer.normalize(binding.manualBarcodeInput.text?.toString())
        if (barcode == null) {
            toast(getString(R.string.error_barcode))
            return
        }
        binding.manualBarcodeInput.setText("")
        onBarcodeScanned(barcode)
    }

    private fun submitWedgeBuffer() {
        val barcode = BarcodeNormalizer.normalize(wedgeBuffer.toString())
        wedgeBuffer.setLength(0)
        if (barcode != null) {
            onBarcodeScanned(barcode)
        }
    }

    private fun showSavedItem(item: SaleItem) {
        currentItem = item
        formBarcode = null
        binding.formPanel.visibility = View.GONE
        binding.trackPanel.visibility = View.GONE
        binding.statsPanel.visibility = View.GONE
        binding.scanPanel.visibility = View.VISIBLE
        binding.listPanel.visibility = View.GONE
        binding.bottomBar.visibility = View.VISIBLE
        binding.resultEmpty.visibility = View.GONE
        binding.resultDetails.visibility = View.VISIBLE
        binding.resultName.text = item.productName
        binding.resultBarcode.text = getString(R.string.barcode_label) + ": " + item.barcode
        binding.resultPrice.text = PriceFormat.centsToEuro(item.priceCents)
        binding.resultMoney.text = getString(R.string.sale_label) + " " +
            PriceFormat.centsToEuro(item.priceCents) + " · " +
            getString(R.string.cost_label) + " " +
            PriceFormat.centsToEuro(item.purchasePriceCents)
        binding.resultNet.text = getString(R.string.net_label) + " " +
            PriceFormat.centsToEuro(item.netProfitCents)
        binding.resultShippingLabel.text = if (item.trackingNumber.isNullOrBlank()) {
            getString(R.string.no_shipping_label)
        } else {
            getString(R.string.shipping_label) + ": " + item.trackingNumber
        }
        bindStatusBadge(binding.resultStatus, item.itemStatus)
        bindCountdown(binding.resultCountdown, item)
        binding.resultToggleStatusButton.text = getString(
            if (item.itemStatus == ItemStatus.SENT) R.string.mark_not_sent else R.string.mark_sent
        )
        highlightTabs(Tab.SCAN)
        refreshList()
        refocusWedgeIfIdle()
    }

    private fun openForm(barcode: String, isNew: Boolean, existing: SaleItem?) {
        formBarcode = barcode
        formIsNew = isNew
        currentItem = existing
        binding.scanPanel.visibility = View.GONE
        binding.listPanel.visibility = View.GONE
        binding.trackPanel.visibility = View.GONE
        binding.statsPanel.visibility = View.GONE
        binding.formPanel.visibility = View.VISIBLE
        binding.bottomBar.visibility = View.GONE
        binding.formTrackButton.visibility = if (isNew) View.GONE else View.VISIBLE
        binding.formTitle.setText(if (isNew) R.string.new_item_title else R.string.edit_item_title)
        binding.formBarcode.text = getString(R.string.barcode_label) + ": " + barcode
        binding.nameInput.setText(existing?.productName.orEmpty())
        binding.priceInput.setText(existing?.let { PriceFormat.centsToPlain(it.priceCents) }.orEmpty())
        binding.purchasePriceInput.setText(
            PriceFormat.centsToPlain(existing?.purchasePriceCents ?: 0L)
        )
        formShipByEpochDay = existing?.shipByEpochDay
            ?: BusinessDays.defaultShipByEpochDay(System.currentTimeMillis())
        bindShipByLabel()
        val status = existing?.itemStatus ?: ItemStatus.NOT_SENT
        binding.statusNotSentRadio.isChecked = status == ItemStatus.NOT_SENT
        binding.statusSentRadio.isChecked = status == ItemStatus.SENT
        binding.formDeleteButton.visibility = if (isNew) View.GONE else View.VISIBLE
        binding.nameInput.requestFocus()
    }

    private fun closeForm() {
        formBarcode = null
        if (currentItem != null) {
            showSavedItem(currentItem!!)
        } else {
            showScanPanel()
        }
    }

    private fun saveForm() {
        val barcode = formBarcode ?: return
        val name = binding.nameInput.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            toast(getString(R.string.error_name))
            return
        }
        val cents = PriceFormat.parseEuroToCents(binding.priceInput.text?.toString().orEmpty())
        if (cents == null) {
            toast(getString(R.string.error_price))
            return
        }
        val purchaseCents = PriceFormat.parsePurchasePriceToCents(
            binding.purchasePriceInput.text?.toString().orEmpty()
        )
        if (purchaseCents == null) {
            toast(getString(R.string.error_purchase_price))
            return
        }
        val chosenStatus = if (binding.statusSentRadio.isChecked) ItemStatus.SENT else ItemStatus.NOT_SENT
        val shipBy = formShipByEpochDay
        AppExecutors.io {
            val saved = if (formIsNew) {
                repository.saveNew(barcode, name, cents, chosenStatus, purchaseCents, shipBy)
            } else {
                repository.updateDetails(barcode, name, cents, chosenStatus, purchaseCents, shipBy)
            }
            AppExecutors.main {
                if (saved != null) {
                    toast(getString(R.string.saved))
                    showSavedItem(saved)
                }
            }
        }
    }

    private fun toggleStatus(item: SaleItem) {
        val next = if (item.itemStatus == ItemStatus.SENT) ItemStatus.NOT_SENT else ItemStatus.SENT
        AppExecutors.io {
            val updated = repository.setStatus(item.barcode, next)
            AppExecutors.main {
                if (updated != null) {
                    toast(getString(R.string.status_updated))
                    if (currentItem?.barcode == updated.barcode) {
                        currentItem = updated
                    }
                    if (binding.listPanel.visibility == View.VISIBLE) {
                        refreshList()
                    } else if (binding.formPanel.visibility != View.VISIBLE && currentItem != null) {
                        showSavedItem(currentItem!!)
                    } else {
                        refreshList()
                    }
                }
            }
        }
    }

    private fun confirmDelete(barcode: String) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(R.string.delete_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                AppExecutors.io {
                    repository.delete(barcode)
                    AppExecutors.main {
                        if (currentItem?.barcode == barcode) {
                            currentItem = null
                        }
                        formBarcode = null
                        toast(getString(R.string.deleted))
                        showScanPanel()
                        refreshList()
                    }
                }
            }
            .show()
    }

    private fun showScanPanel() {
        binding.formPanel.visibility = View.GONE
        binding.listPanel.visibility = View.GONE
        binding.trackPanel.visibility = View.GONE
        binding.statsPanel.visibility = View.GONE
        binding.scanPanel.visibility = View.VISIBLE
        binding.bottomBar.visibility = View.VISIBLE
        highlightTabs(Tab.SCAN)
        updateAttachBanner()
        if (currentItem == null) {
            binding.resultEmpty.visibility = View.VISIBLE
            binding.resultDetails.visibility = View.GONE
        }
        refocusWedgeIfIdle()
    }

    private fun showTrackPanel() {
        attachTargetBarcode = null
        updateAttachBanner()
        binding.formPanel.visibility = View.GONE
        binding.scanPanel.visibility = View.GONE
        binding.listPanel.visibility = View.GONE
        binding.statsPanel.visibility = View.GONE
        binding.trackPanel.visibility = View.VISIBLE
        binding.bottomBar.visibility = View.VISIBLE
        highlightTabs(Tab.TRACK)
        refocusWedgeIfIdle()
    }

    private fun showListPanel() {
        binding.formPanel.visibility = View.GONE
        binding.scanPanel.visibility = View.GONE
        binding.trackPanel.visibility = View.GONE
        binding.statsPanel.visibility = View.GONE
        binding.listPanel.visibility = View.VISIBLE
        binding.bottomBar.visibility = View.VISIBLE
        highlightTabs(Tab.SAVED)
        refreshList()
        refocusWedgeIfIdle()
    }

    private fun setFilter(filter: StatusFilter) {
        statusFilter = filter
        refreshList()
    }

    private fun refreshList() {
        val query = binding.searchInput.text?.toString().orEmpty()
        AppExecutors.io {
            val allCount = repository.getAll().size
            val items = repository.search(query, statusFilter)
            AppExecutors.main {
                adapter.submit(items)
                val empty = items.isEmpty()
                binding.emptyListLabel.visibility = if (empty) View.VISIBLE else View.GONE
                binding.emptyListLabel.setText(
                    if (allCount == 0) R.string.empty_list else R.string.empty_filter
                )
                highlightFilterButtons()
            }
        }
    }

    private fun showStatsPanel() {
        attachTargetBarcode = null
        updateAttachBanner()
        binding.formPanel.visibility = View.GONE
        binding.scanPanel.visibility = View.GONE
        binding.trackPanel.visibility = View.GONE
        binding.listPanel.visibility = View.GONE
        binding.statsPanel.visibility = View.VISIBLE
        binding.bottomBar.visibility = View.VISIBLE
        highlightTabs(Tab.STATS)
        refreshStats()
    }

    private fun setStatsPeriod(period: StatsPeriod) {
        statsPeriod = period
        refreshStats()
    }

    private fun refreshStats() {
        AppExecutors.io {
            val stats = repository.stats(statsPeriod)
            val expenses = repository.getExpenses().filter { expense ->
                statsPeriod == StatsPeriod.ALL_TIME || expenseInPeriod(expense, statsPeriod)
            }
            AppExecutors.main {
                binding.statsEarnings.text = PriceFormat.centsToEuro(stats.earningsCents)
                binding.statsExpenses.text = PriceFormat.centsToEuro(stats.expensesCents)
                binding.statsExpenseBreakdown.text =
                    getString(R.string.item_costs_label) + " " +
                        PriceFormat.centsToEuro(stats.itemCostCents) + " · " +
                        getString(R.string.extra_expenses_label) + " " +
                        PriceFormat.centsToEuro(stats.extraExpenseCents)
                binding.statsNetProfit.text = PriceFormat.centsToEuro(stats.netProfitCents)
                binding.statsTotalItems.text = getString(R.string.count_total) + ": " + stats.totalItems
                binding.statsSentCount.text = getString(R.string.count_sent) + ": " + stats.sentCount
                binding.statsNotSentCount.text = getString(R.string.count_not_sent) + ": " + stats.notSentCount
                binding.statsUrgentCount.text =
                    getString(R.string.count_urgent) + ": " + stats.urgentOrOverdueCount
                binding.periodAllButton.alpha = if (statsPeriod == StatsPeriod.ALL_TIME) 1f else 0.65f
                binding.periodMonthButton.alpha = if (statsPeriod == StatsPeriod.THIS_MONTH) 1f else 0.65f
                binding.periodWeekButton.alpha = if (statsPeriod == StatsPeriod.THIS_WEEK) 1f else 0.65f
                bindExpenseList(expenses)
            }
        }
    }

    private fun expenseInPeriod(expense: Expense, period: StatsPeriod): Boolean {
        val today = BusinessDays.epochDay(System.currentTimeMillis())
        val start = when (period) {
            StatsPeriod.ALL_TIME -> Long.MIN_VALUE
            StatsPeriod.THIS_MONTH -> BusinessDays.millisAtStartOfDay(BusinessDays.startOfMonthEpochDay(today))
            StatsPeriod.THIS_WEEK -> BusinessDays.millisAtStartOfDay(BusinessDays.startOfWeekEpochDay(today))
        }
        return expense.createdAt >= start
    }

    private fun bindExpenseList(expenses: List<Expense>) {
        binding.expenseList.removeAllViews()
        binding.emptyExpensesLabel.visibility = if (expenses.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        for (expense in expenses) {
            val row = inflater.inflate(R.layout.item_expense, binding.expenseList, false)
            row.findViewById<TextView>(R.id.expenseLabel).text = expense.label
            row.findViewById<TextView>(R.id.expenseAmount).text = PriceFormat.centsToEuro(expense.amountCents)
            row.findViewById<Button>(R.id.deleteExpenseButton).setOnClickListener {
                confirmDeleteExpense(expense)
            }
            binding.expenseList.addView(row)
        }
    }

    private fun showAddExpenseDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_expense, null)
        AlertDialog.Builder(this)
            .setTitle(R.string.add_expense)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val label = view.findViewById<TextView>(R.id.expenseLabelInput).text?.toString()?.trim().orEmpty()
                val amount = PriceFormat.parseEuroToCents(
                    view.findViewById<TextView>(R.id.expenseAmountInput).text?.toString().orEmpty()
                )
                if (label.isEmpty()) {
                    toast(getString(R.string.error_expense_label))
                    return@setPositiveButton
                }
                if (amount == null) {
                    toast(getString(R.string.error_expense_amount))
                    return@setPositiveButton
                }
                AppExecutors.io {
                    repository.addExpense(label, amount)
                    AppExecutors.main {
                        toast(getString(R.string.expense_added))
                        refreshStats()
                    }
                }
            }
            .show()
    }

    fun addExpenseForTests(label: String, amountCents: Long) {
        repository.addExpense(label, amountCents)
        refreshStats()
    }

    private fun confirmDeleteExpense(expense: Expense) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_expense_title)
            .setMessage(expense.label + " · " + PriceFormat.centsToEuro(expense.amountCents))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                AppExecutors.io {
                    repository.deleteExpense(expense.id)
                    AppExecutors.main {
                        toast(getString(R.string.expense_deleted))
                        refreshStats()
                    }
                }
            }
            .show()
    }

    private fun pickShipByDate() {
        val cal = BusinessDays.calendarForEpochDay(
            if (formShipByEpochDay == 0L) {
                BusinessDays.defaultShipByEpochDay(System.currentTimeMillis())
            } else {
                formShipByEpochDay
            }
        )
        DatePickerDialog(
            this,
            { _, year, month, day ->
                formShipByEpochDay = BusinessDays.epochDay(year, month, day)
                bindShipByLabel()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun bindShipByLabel() {
        binding.formShipBy.text = getString(R.string.ship_by_label) + ": " +
            BusinessDays.formatEpochDay(formShipByEpochDay)
    }

    private fun bindCountdown(view: TextView, item: SaleItem) {
        val countdown = ShippingCountdown.from(item, BusinessDays.epochDay(System.currentTimeMillis()))
        if (countdown == null) {
            view.visibility = View.GONE
            return
        }
        view.visibility = View.VISIBLE
        view.text = countdown.label
        when (countdown.urgency) {
            CountdownUrgency.OK -> {
                view.setBackgroundResource(R.drawable.bg_countdown_ok)
                view.setTextColor(ContextCompat.getColor(this, R.color.sent_text))
            }
            CountdownUrgency.SOON -> {
                view.setBackgroundResource(R.drawable.bg_countdown_soon)
                view.setTextColor(ContextCompat.getColor(this, R.color.soon_text))
            }
            CountdownUrgency.OVERDUE -> {
                view.setBackgroundResource(R.drawable.bg_countdown_overdue)
                view.setTextColor(ContextCompat.getColor(this, R.color.overdue_text))
            }
        }
    }

    private fun highlightTabs(tab: Tab) {
        binding.tabScanButton.alpha = if (tab == Tab.SCAN) 1f else 0.7f
        binding.tabTrackButton.alpha = if (tab == Tab.TRACK) 1f else 0.7f
        binding.tabSavedButton.alpha = if (tab == Tab.SAVED) 1f else 0.7f
        binding.tabStatsButton.alpha = if (tab == Tab.STATS) 1f else 0.7f
    }

    private enum class Tab { SCAN, TRACK, SAVED, STATS }

    private fun highlightFilterButtons() {
        binding.filterAllButton.alpha = if (statusFilter == StatusFilter.ALL) 1f else 0.65f
        binding.filterNotSentButton.alpha = if (statusFilter == StatusFilter.NOT_SENT) 1f else 0.65f
        binding.filterSentButton.alpha = if (statusFilter == StatusFilter.SENT) 1f else 0.65f
    }

    private fun bindStatusBadge(view: android.widget.TextView, status: ItemStatus) {
        val sent = status == ItemStatus.SENT
        view.setText(if (sent) R.string.status_sent else R.string.status_not_sent)
        view.setBackgroundResource(if (sent) R.drawable.bg_status_sent else R.drawable.bg_status_not_sent)
        view.setTextColor(
            androidx.core.content.ContextCompat.getColor(
                this,
                if (sent) R.color.sent_text else R.color.not_sent_text
            )
        )
    }

    private fun exportCsv() {
        AppExecutors.io {
            try {
                val csv = CsvExporter.toCsv(repository.getAll())
                val dir = File(cacheDir, "exports").apply { mkdirs() }
                val file = File(dir, "vinted-sales.csv")
                file.writeText(csv)
                AppExecutors.main {
                    val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(share, getString(R.string.export_csv)))
                    toast(getString(R.string.export_done))
                }
            } catch (_: Exception) {
                AppExecutors.main { toast(getString(R.string.export_failed)) }
            }
        }
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_title)
            .setMessage(R.string.help_body)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun shouldCaptureWedgeKeys(): Boolean {
        if (binding.formPanel.visibility == View.VISIBLE) {
            return false
        }
        val focused = currentFocus
        if (focused === binding.manualBarcodeInput ||
            focused === binding.searchInput ||
            focused === binding.trackManualInput
        ) {
            return false
        }
        return true
    }

    private fun refocusWedgeIfIdle() {
        if (binding.formPanel.visibility == View.VISIBLE) {
            return
        }
        val focused = currentFocus
        if (focused === binding.manualBarcodeInput ||
            focused === binding.searchInput ||
            focused === binding.trackManualInput
        ) {
            return
        }
        binding.wedgeInput.requestFocus()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
