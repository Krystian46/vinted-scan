package com.vinted.salescan.scan

/**
 * DataWedge can deliver the same scan as both an intent and keystrokes.
 * Ignore a repeat of the same barcode inside a short window.
 */
class ScanDeduper(
    private val windowMs: Long = 800L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private var lastBarcode: String? = null
    private var lastAt: Long = 0L

    fun shouldAccept(barcode: String): Boolean {
        val now = clock()
        val duplicate = barcode == lastBarcode && now - lastAt < windowMs
        lastBarcode = barcode
        lastAt = now
        return !duplicate
    }
}
