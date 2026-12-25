package com.vinted.salescan.data

/**
 * Local persistence for scanned Vinted sales.
 *
 * Status is stored exactly as the user chose it. Lookups, scans, name/price
 * edits, tracking, and exports never change [SaleItem.status].
 */
class SaleRepository(
    private val dao: SaleItemDao,
    private val expenseDao: ExpenseDao,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    fun findByBarcode(barcode: String): SaleItem? = dao.findByBarcode(barcode)

    fun getAll(): List<SaleItem> = dao.getAll()

    fun getExpenses(): List<Expense> = expenseDao.getAll()

    fun saveNew(
        barcode: String,
        productName: String,
        priceCents: Long,
        status: ItemStatus,
        purchasePriceCents: Long = 0,
        shipByEpochDay: Long? = null
    ): SaleItem {
        val now = clock()
        val item = SaleItem(
            barcode = barcode,
            productName = productName.trim(),
            priceCents = priceCents,
            status = status.storageValue,
            createdAt = now,
            updatedAt = now,
            trackingNumber = null,
            carrier = null,
            purchasePriceCents = purchasePriceCents.coerceAtLeast(0),
            shipByEpochDay = shipByEpochDay ?: BusinessDays.defaultShipByEpochDay(now)
        )
        dao.upsert(item)
        return item
    }

    /**
     * Updates name, prices, and ship-by date. Status stays unchanged unless
     * [status] is provided because the user explicitly picked a new value.
     */
    fun updateDetails(
        barcode: String,
        productName: String,
        priceCents: Long,
        status: ItemStatus? = null,
        purchasePriceCents: Long? = null,
        shipByEpochDay: Long? = null
    ): SaleItem? {
        val existing = dao.findByBarcode(barcode) ?: return null
        val updated = existing.copy(
            productName = productName.trim(),
            priceCents = priceCents,
            status = status?.storageValue ?: existing.status,
            updatedAt = clock(),
            trackingNumber = existing.trackingNumber,
            carrier = existing.carrier,
            purchasePriceCents = (purchasePriceCents ?: existing.purchasePriceCents).coerceAtLeast(0),
            shipByEpochDay = shipByEpochDay ?: existing.shipByEpochDay
        )
        dao.update(updated)
        return updated
    }

    fun setStatus(barcode: String, status: ItemStatus): SaleItem? {
        val existing = dao.findByBarcode(barcode) ?: return null
        if (existing.itemStatus == status) {
            return existing
        }
        val updated = existing.copy(
            status = status.storageValue,
            updatedAt = clock()
        )
        dao.update(updated)
        return updated
    }

    /**
     * Attaches a shipping label. Status is left exactly as the user set it.
     */
    fun attachTracking(barcode: String, trackingNumber: String, carrier: String): SaleItem? {
        val existing = dao.findByBarcode(barcode) ?: return null
        val updated = existing.copy(
            trackingNumber = trackingNumber,
            carrier = carrier,
            updatedAt = clock(),
            status = existing.status
        )
        dao.update(updated)
        return updated
    }

    fun delete(barcode: String) {
        dao.deleteByBarcode(barcode)
    }

    fun addExpense(label: String, amountCents: Long): Expense {
        val expense = Expense(
            label = label.trim(),
            amountCents = amountCents,
            createdAt = clock()
        )
        val id = expenseDao.insert(expense)
        return expense.copy(id = id)
    }

    fun deleteExpense(id: Long) {
        expenseDao.deleteById(id)
    }

    fun search(query: String, statusFilter: StatusFilter): List<SaleItem> {
        val needle = query.trim().lowercase()
        return dao.getAll().filter { item ->
            val statusOk = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.NOT_SENT -> item.itemStatus == ItemStatus.NOT_SENT
                StatusFilter.SENT -> item.itemStatus == ItemStatus.SENT
            }
            if (!statusOk) {
                return@filter false
            }
            if (needle.isEmpty()) {
                return@filter true
            }
            val priceText = PriceFormat.centsToPlain(item.priceCents)
            item.barcode.lowercase().contains(needle) ||
                item.productName.lowercase().contains(needle) ||
                priceText.contains(needle) ||
                PriceFormat.centsToEuro(item.priceCents).lowercase().contains(needle) ||
                item.trackingNumber.orEmpty().lowercase().contains(needle) ||
                item.carrier.orEmpty().lowercase().contains(needle)
        }
    }

    fun stats(period: StatsPeriod, todayMillis: Long = clock()): FinanceStats {
        val today = BusinessDays.epochDay(todayMillis)
        val startMillis = when (period) {
            StatsPeriod.ALL_TIME -> Long.MIN_VALUE
            StatsPeriod.THIS_MONTH -> BusinessDays.millisAtStartOfDay(
                BusinessDays.startOfMonthEpochDay(today)
            )
            StatsPeriod.THIS_WEEK -> BusinessDays.millisAtStartOfDay(
                BusinessDays.startOfWeekEpochDay(today)
            )
        }
        val items = dao.getAll().filter { period == StatsPeriod.ALL_TIME || it.createdAt >= startMillis }
        val extra = expenseDao.getAll().filter { period == StatsPeriod.ALL_TIME || it.createdAt >= startMillis }
        val earnings = items.sumOf { it.priceCents }
        val itemCosts = items.sumOf { it.purchasePriceCents }
        val extraCosts = extra.sumOf { it.amountCents }
        val expenses = itemCosts + extraCosts
        val sent = items.count { it.itemStatus == ItemStatus.SENT }
        val notSent = items.count { it.itemStatus == ItemStatus.NOT_SENT }
        val urgent = items.count { ShippingCountdown.isUrgentOrOverdue(it, today) }
        return FinanceStats(
            earningsCents = earnings,
            itemCostCents = itemCosts,
            extraExpenseCents = extraCosts,
            expensesCents = expenses,
            netProfitCents = earnings - expenses,
            totalItems = items.size,
            sentCount = sent,
            notSentCount = notSent,
            urgentOrOverdueCount = urgent
        )
    }
}

enum class StatusFilter {
    ALL,
    NOT_SENT,
    SENT
}
