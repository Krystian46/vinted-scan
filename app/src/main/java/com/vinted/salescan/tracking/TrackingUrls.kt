package com.vinted.salescan.tracking

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object TrackingUrls {
    fun url(carrier: Carrier, trackingNumber: String): String {
        val number = URLEncoder.encode(trackingNumber, StandardCharsets.UTF_8.name()).replace("+", "%20")
        return when (carrier) {
            Carrier.MONDIAL_RELAY ->
                "https://www.mondialrelay.fr/suivi-de-colis/?numeroExpedition=$number"
            Carrier.VINTED_GO ->
                "https://vintedgo.com/fr/tracking?country=fr&region=europe&tracking_code=$number"
            Carrier.LA_POSTE ->
                "https://www.laposte.fr/outils/suivre-vos-envois?code=$number"
            Carrier.CHRONOPOST ->
                "https://www.chronopost.fr/tracking-no-cms/suivi-page?listeNumerosLT=$number"
            Carrier.BPOST ->
                "https://track.bpost.cloud/btr/web/#/search?itemCode=$number"
            Carrier.UPS ->
                "https://www.ups.com/track?loc=fr_FR&tracknum=$number"
            Carrier.DPD ->
                "https://trace.dpd.fr/fr/trace/$number"
            Carrier.GLS ->
                "https://gls-group.eu/FR/fr/suivi-colis.html?match=$number"
            Carrier.DHL ->
                "https://www.dhl.com/fr-fr/home/tracking.html?tracking-id=$number&submit=1"
            Carrier.INPOST ->
                "https://inpost.pl/sledzenie-przesylek?number=$number"
            Carrier.RELAIS_COLIS ->
                "https://www.relaiscolis.com/colis/suivre?num=$number"
            Carrier.TRACK17 ->
                "https://t.17track.net/fr#nums=$number"
            Carrier.PARCELS_APP, Carrier.UNKNOWN ->
                "https://parcelsapp.com/fr/tracking/$number"
        }
    }
}
