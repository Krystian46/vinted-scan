package com.vinted.salescan

import android.content.Intent
import com.vinted.salescan.scan.BarcodeNormalizer
import com.vinted.salescan.scan.DataWedge
import com.vinted.salescan.scan.ScanDeduper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class BarcodeNormalizerTest {
    @Test
    fun trimsAndRejectsEmpty() {
        assertEquals("ABC123", BarcodeNormalizer.normalize("  ABC123\r\n"))
        assertNull(BarcodeNormalizer.normalize("   "))
        assertNull(BarcodeNormalizer.normalize(null))
    }
}

class ScanDeduperTest {
    @Test
    fun dropsImmediateDuplicate() {
        var now = 1_000L
        val deduper = ScanDeduper(windowMs = 800L, clock = { now })
        assertTrue(deduper.shouldAccept("111"))
        now = 1_200L
        assertFalse(deduper.shouldAccept("111"))
        now = 2_100L
        assertTrue(deduper.shouldAccept("111"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class DataWedgeExtractTest {
    @Test
    fun readsSymbolExtra() {
        val intent = Intent(DataWedge.SCAN_ACTION)
            .putExtra(DataWedge.EXTRA_DATA_STRING, "5901234123457")
        assertEquals("5901234123457", DataWedge.extractBarcode(intent))
    }

    @Test
    fun readsLegacyExtra() {
        val intent = Intent(DataWedge.SCAN_ACTION)
            .putExtra(DataWedge.EXTRA_DATA_STRING_LEGACY, "LEGACY99")
        assertEquals("LEGACY99", DataWedge.extractBarcode(intent))
    }
}
