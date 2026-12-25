package com.vinted.salescan.scan

object BarcodeNormalizer {
    fun normalize(raw: String?): String? {
        if (raw == null) {
            return null
        }
        val cleaned = raw
            .replace("\u0000", "")
            .replace("\r", "")
            .replace("\n", "")
            .trim()
        return cleaned.ifEmpty { null }
    }
}
