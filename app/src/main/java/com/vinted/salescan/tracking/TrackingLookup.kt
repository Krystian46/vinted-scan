package com.vinted.salescan.tracking

data class TrackingLookup(
    val raw: String,
    val trackingNumber: String,
    val carrier: Carrier
) {
    val preferredTracker: Carrier
        get() = if (carrier == Carrier.UNKNOWN) Carrier.PARCELS_APP else carrier
}
