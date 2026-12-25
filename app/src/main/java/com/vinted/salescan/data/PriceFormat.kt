package com.vinted.salescan.data

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object PriceFormat {
    fun parseEuroToCents(raw: String): Long? {
        val cleaned = raw.trim()
            .replace("€", "")
            .replace("EUR", "", ignoreCase = true)
            .replace(" ", "")
            .replace(",", ".")
        if (cleaned.isEmpty()) {
            return null
        }
        return try {
            val value = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            if (value < BigDecimal.ZERO) {
                null
            } else {
                value.movePointRight(2).longValueExact()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Purchase price: blank, 0, and 0.00 are valid and stored as 0 cents.
     */
    fun parsePurchasePriceToCents(raw: String): Long? {
        if (raw.trim().isEmpty()) {
            return 0L
        }
        return parseEuroToCents(raw)
    }

    fun centsToPlain(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val absolute = abs(cents)
        val euros = absolute / 100
        val remainder = (absolute % 100).toString().padStart(2, '0')
        return "$sign$euros.$remainder"
    }

    fun centsToEuro(cents: Long): String {
        return if (cents < 0) {
            "-€${centsToPlain(-cents)}"
        } else {
            "€${centsToPlain(cents)}"
        }
    }
}
