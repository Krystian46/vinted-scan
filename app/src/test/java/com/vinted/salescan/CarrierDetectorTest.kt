package com.vinted.salescan

import com.vinted.salescan.tracking.Carrier
import com.vinted.salescan.tracking.CarrierDetector
import com.vinted.salescan.tracking.TrackingUrls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierDetectorTest {
    @Test
    fun detectsUps() {
        val lookup = CarrierDetector.detect("1Z999AA10123456784")
        assertEquals(Carrier.UPS, lookup.carrier)
        assertEquals("1Z999AA10123456784", lookup.trackingNumber)
    }

    @Test
    fun extractsMondialRelayShipmentFrom26DigitLabel() {
        val lookup = CarrierDetector.detect("12123456780101006623123454")
        assertEquals(Carrier.MONDIAL_RELAY, lookup.carrier)
        assertEquals("12345678", lookup.trackingNumber)
    }

    @Test
    fun detectsMondialRelayEightDigitNumber() {
        val lookup = CarrierDetector.detect("26742247")
        assertEquals(Carrier.MONDIAL_RELAY, lookup.carrier)
        assertEquals("26742247", lookup.trackingNumber)
    }

    @Test
    fun detectsColissimoAndChronopostAndBpost() {
        assertEquals(Carrier.LA_POSTE, CarrierDetector.detect("6A12345678901").carrier)
        assertEquals("6A12345678901", CarrierDetector.detect("6A12345678901").trackingNumber)
        assertEquals(Carrier.CHRONOPOST, CarrierDetector.detect("XY123456789FR").carrier)
        assertEquals(Carrier.BPOST, CarrierDetector.detect("CD123456789BE").carrier)
    }

    @Test
    fun detectsVintedGoDpdGlsAndInpost() {
        assertEquals(Carrier.VINTED_GO, CarrierDetector.detect("VG123456789").carrier)
        assertEquals(Carrier.DPD, CarrierDetector.detect("12345678901234").carrier)
        assertEquals(Carrier.GLS, CarrierDetector.detect("12345678901").carrier)
        assertEquals(Carrier.INPOST, CarrierDetector.detect("123456789012345678901234").carrier)
        assertEquals(Carrier.RELAIS_COLIS, CarrierDetector.detect("901234567890").carrier)
        assertEquals(Carrier.DHL, CarrierDetector.detect("JJD0001234567890123").carrier)
    }

    @Test
    fun extractsTrackingFromRoutingBarcode() {
        val lookup = CarrierDetector.detect("%00941236A12345678901")
        assertEquals(Carrier.LA_POSTE, lookup.carrier)
        assertEquals("6A12345678901", lookup.trackingNumber)
    }

    @Test
    fun stripsAimPrefix() {
        val lookup = CarrierDetector.detect("]C11Z999AA10123456784")
        assertEquals(Carrier.UPS, lookup.carrier)
    }

    @Test
    fun unknownFallsBackToParcelsApp() {
        val lookup = CarrierDetector.detect("UNKNOWN99")
        assertEquals(Carrier.UNKNOWN, lookup.carrier)
        assertEquals(Carrier.PARCELS_APP, lookup.preferredTracker)
        assertTrue(TrackingUrls.url(lookup.preferredTracker, lookup.trackingNumber).startsWith("https://parcelsapp.com/fr/tracking/"))
    }

    @Test
    fun buildsFrenchTrackingUrls() {
        assertTrue(TrackingUrls.url(Carrier.MONDIAL_RELAY, "12345678").contains("mondialrelay.fr"))
        assertTrue(TrackingUrls.url(Carrier.LA_POSTE, "6A12345678901").contains("laposte.fr"))
        assertTrue(TrackingUrls.url(Carrier.CHRONOPOST, "XY123456789FR").contains("chronopost.fr"))
        assertTrue(TrackingUrls.url(Carrier.BPOST, "CD123456789BE").contains("bpost"))
        assertTrue(TrackingUrls.url(Carrier.UPS, "1Z999AA10123456784").contains("ups.com"))
        assertTrue(TrackingUrls.url(Carrier.DPD, "12345678901234").contains("dpd.fr"))
        assertTrue(TrackingUrls.url(Carrier.GLS, "12345678901").contains("gls-group.eu"))
        assertTrue(TrackingUrls.url(Carrier.DHL, "1234567890").contains("dhl.com"))
        assertTrue(TrackingUrls.url(Carrier.VINTED_GO, "VG123456").contains("vintedgo.com"))
        assertTrue(TrackingUrls.url(Carrier.TRACK17, "ABC").contains("17track.net"))
        assertTrue(TrackingUrls.url(Carrier.INPOST, "123456789012345678901234").contains("inpost"))
        assertTrue(TrackingUrls.url(Carrier.RELAIS_COLIS, "901234567890").contains("relaiscolis.com"))
    }
}
