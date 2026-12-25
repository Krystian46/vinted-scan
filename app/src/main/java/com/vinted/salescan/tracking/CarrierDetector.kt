package com.vinted.salescan.tracking

/**
 * Reads a shipping-label barcode and picks a European carrier.
 * GS1 / routing prefixes are stripped when a known tracking number sits inside them.
 */
object CarrierDetector {
    private val s10 = Regex("[A-Z]{2}[0-9]{9}[A-Z]{2}")
    private val ups = Regex("1Z[0-9A-Z]{16}")
    private val colissimo = Regex("[0-9][A-Z][0-9A-Z]{11}")
    private val dhl = Regex("(?:JJD|JD|GM)[0-9A-Z]{8,}")
    private val digits26 = Regex("[0-9]{26}")
    private val digits24 = Regex("[0-9]{24}")

    fun detect(raw: String): TrackingLookup {
        val cleaned = clean(raw)
        val numberAndCarrier = identify(cleaned)
        return TrackingLookup(
            raw = raw.trim(),
            trackingNumber = numberAndCarrier.first,
            carrier = numberAndCarrier.second
        )
    }

    fun clean(raw: String): String {
        var value = raw.trim().uppercase()
        value = value.replace("\u001d", "").replace("\u001e", "")
        if (value.length > 3 && value.startsWith("]") && value[1].isLetter()) {
            value = value.substring(3)
        }
        if (value.startsWith("%")) {
            value = value.substring(1)
        }
        value = value.replace(" ", "")
            .replace("-", "")
            .replace("(", "")
            .replace(")", "")
            .replace("%", "")
        return value
    }

    private fun identify(value: String): Pair<String, Carrier> {
        if (value.isEmpty()) {
            return "" to Carrier.UNKNOWN
        }
        exactMatch(value)?.let { return it }
        embeddedMatch(value)?.let { return it }
        return value to Carrier.UNKNOWN
    }

    private fun exactMatch(value: String): Pair<String, Carrier>? {
        if (ups.matches(value)) {
            return value to Carrier.UPS
        }
        if (value.startsWith("VINTEDGO") || (value.startsWith("VG") && value.length >= 6)) {
            return value to Carrier.VINTED_GO
        }
        if (s10.matches(value)) {
            return value to carrierForS10(value)
        }
        if (colissimo.matches(value)) {
            return value to Carrier.LA_POSTE
        }
        if (dhl.matches(value) || value.startsWith("JJD") || value.startsWith("JD") || value.startsWith("GM")) {
            return value to Carrier.DHL
        }
        if (value.length == 26 && value.all { it.isDigit() }) {
            return value.substring(2, 10) to Carrier.MONDIAL_RELAY
        }
        if (value.length == 24 && value.all { it.isDigit() }) {
            return if (value.startsWith("32")) {
                value to Carrier.BPOST
            } else {
                value to Carrier.INPOST
            }
        }
        if (value.length == 14 && value.all { it.isDigit() }) {
            return value to Carrier.DPD
        }
        if ((value.length == 11 || value.length == 12) && value.all { it.isDigit() }) {
            return if (value.startsWith("90")) {
                value to Carrier.RELAIS_COLIS
            } else {
                value to Carrier.GLS
            }
        }
        if (value.length == 10 && value.all { it.isDigit() }) {
            return value to Carrier.DHL
        }
        if (value.length == 8 && value.all { it.isDigit() }) {
            return value to Carrier.MONDIAL_RELAY
        }
        return null
    }

    private fun embeddedMatch(value: String): Pair<String, Carrier>? {
        ups.find(value)?.let { return it.value to Carrier.UPS }
        s10.find(value)?.let { return it.value to carrierForS10(it.value) }
        colissimo.find(value)?.let { return it.value to Carrier.LA_POSTE }
        dhl.find(value)?.let { return it.value to Carrier.DHL }
        digits26.find(value)?.let { match ->
            return match.value.substring(2, 10) to Carrier.MONDIAL_RELAY
        }
        digits24.find(value)?.let { match ->
            return if (match.value.startsWith("32")) {
                match.value to Carrier.BPOST
            } else {
                match.value to Carrier.INPOST
            }
        }
        return null
    }

    private fun carrierForS10(number: String): Carrier {
        val country = number.takeLast(2)
        val service = number.take(2)
        return when {
            country == "BE" -> Carrier.BPOST
            country == "FR" && service.startsWith("X") -> Carrier.CHRONOPOST
            else -> Carrier.LA_POSTE
        }
    }
}
