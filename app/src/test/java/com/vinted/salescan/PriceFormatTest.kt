package com.vinted.salescan

import com.vinted.salescan.data.PriceFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceFormatTest {
    @Test
    fun parsesDotAndCommaDecimals() {
        assertEquals(1250L, PriceFormat.parseEuroToCents("12.50"))
        assertEquals(1250L, PriceFormat.parseEuroToCents("12,50"))
        assertEquals(1200L, PriceFormat.parseEuroToCents("12"))
        assertEquals(1250L, PriceFormat.parseEuroToCents("€12.50"))
    }

    @Test
    fun rejectsInvalidPrices() {
        assertNull(PriceFormat.parseEuroToCents(""))
        assertNull(PriceFormat.parseEuroToCents("abc"))
        assertNull(PriceFormat.parseEuroToCents("-1"))
    }

    @Test
    fun formatsEuro() {
        assertEquals("€12.50", PriceFormat.centsToEuro(1250))
        assertEquals("0.05", PriceFormat.centsToPlain(5))
        assertEquals("-€1.50", PriceFormat.centsToEuro(-150))
    }

    @Test
    fun purchasePriceAcceptsZeroAndBlank() {
        assertEquals(0L, PriceFormat.parsePurchasePriceToCents(""))
        assertEquals(0L, PriceFormat.parsePurchasePriceToCents("   "))
        assertEquals(0L, PriceFormat.parsePurchasePriceToCents("0"))
        assertEquals(0L, PriceFormat.parsePurchasePriceToCents("0.00"))
        assertEquals(0L, PriceFormat.parsePurchasePriceToCents("0,00"))
        assertEquals(250L, PriceFormat.parsePurchasePriceToCents("2.50"))
        assertNull(PriceFormat.parsePurchasePriceToCents("abc"))
        assertEquals(0L, PriceFormat.parseEuroToCents("0"))
        assertEquals(0L, PriceFormat.parseEuroToCents("0.00"))
    }
}
