package com.vinted.salescan

import com.vinted.salescan.data.BusinessDays
import com.vinted.salescan.data.CountdownUrgency
import com.vinted.salescan.data.ItemStatus
import com.vinted.salescan.data.SaleItem
import com.vinted.salescan.data.ShippingCountdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BusinessDaysTest {
    @Test
    fun fiveBusinessDaysSkipWeekendFromFriday() {
        val friday = BusinessDays.epochDay(2026, Calendar.DECEMBER, 25)
        val shipBy = BusinessDays.addBusinessDays(friday, 5)
        assertEquals("2027-01-01", BusinessDays.formatEpochDay(shipBy))
    }

    @Test
    fun fiveBusinessDaysFromSaturdayLandOnFriday() {
        val saturday = BusinessDays.epochDay(2026, Calendar.DECEMBER, 26)
        val shipBy = BusinessDays.addBusinessDays(saturday, 5)
        assertEquals("2027-01-01", BusinessDays.formatEpochDay(shipBy))
    }

    @Test
    fun fiveBusinessDaysFromWednesdayCrossWeekend() {
        val wednesday = BusinessDays.epochDay(2026, Calendar.DECEMBER, 23)
        val shipBy = BusinessDays.addBusinessDays(wednesday, 5)
        assertEquals("2026-12-30", BusinessDays.formatEpochDay(shipBy))
    }

    @Test
    fun defaultShipByUsesCreatedTimestamp() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz)
        cal.clear()
        cal.set(2026, Calendar.DECEMBER, 25, 15, 0, 0)
        val shipBy = BusinessDays.defaultShipByEpochDay(cal.timeInMillis, tz)
        assertEquals("2027-01-01", BusinessDays.formatEpochDay(shipBy))
    }

    @Test
    fun countdownLabelsAndHidesWhenSent() {
        val today = BusinessDays.epochDay(2026, Calendar.DECEMBER, 25)
        val notSent = item(ItemStatus.NOT_SENT, BusinessDays.epochDay(2026, Calendar.DECEMBER, 31))
        val soon = item(ItemStatus.NOT_SENT, BusinessDays.epochDay(2026, Calendar.DECEMBER, 28))
        val due = item(ItemStatus.NOT_SENT, today)
        val overdue = item(ItemStatus.NOT_SENT, BusinessDays.epochDay(2026, Calendar.DECEMBER, 23))
        val sent = item(ItemStatus.SENT, today)

        assertEquals("4 business days left", ShippingCountdown.from(notSent, today)?.label)
        assertEquals(CountdownUrgency.OK, ShippingCountdown.from(notSent, today)?.urgency)
        assertEquals("1 business day left", ShippingCountdown.from(soon, today)?.label)
        assertEquals(CountdownUrgency.SOON, ShippingCountdown.from(soon, today)?.urgency)
        assertEquals("Ship today", ShippingCountdown.from(due, today)?.label)
        assertEquals("Overdue by 2 d", ShippingCountdown.from(overdue, today)?.label)
        assertEquals(CountdownUrgency.OVERDUE, ShippingCountdown.from(overdue, today)?.urgency)
        assertNull(ShippingCountdown.from(sent, today))
    }

    private fun item(status: ItemStatus, shipBy: Long): SaleItem {
        return SaleItem(
            barcode = "X",
            productName = "Item",
            priceCents = 1000,
            status = status.storageValue,
            createdAt = 1L,
            updatedAt = 1L,
            shipByEpochDay = shipBy
        )
    }
}
