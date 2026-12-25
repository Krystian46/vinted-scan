package com.vinted.salescan.tracking

enum class Carrier(val storageValue: String, val label: String) {
    PARCELS_APP("parcelsapp", "ParcelsApp"),
    TRACK17("17track", "17TRACK"),
    MONDIAL_RELAY("mondial_relay", "Mondial Relay"),
    VINTED_GO("vinted_go", "Vinted Go"),
    LA_POSTE("la_poste", "La Poste"),
    CHRONOPOST("chronopost", "Chronopost"),
    BPOST("bpost", "bpost"),
    UPS("ups", "UPS"),
    DPD("dpd", "DPD"),
    GLS("gls", "GLS"),
    DHL("dhl", "DHL"),
    INPOST("inpost", "InPost"),
    RELAIS_COLIS("relais_colis", "Relais Colis"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromStorage(value: String?): Carrier {
            return entries.firstOrNull { it.storageValue == value } ?: UNKNOWN
        }

        fun trackerChoices(): List<Carrier> = listOf(
            PARCELS_APP,
            TRACK17,
            MONDIAL_RELAY,
            VINTED_GO,
            LA_POSTE,
            CHRONOPOST,
            BPOST,
            UPS,
            DPD,
            GLS,
            DHL,
            INPOST,
            RELAIS_COLIS
        )
    }
}
