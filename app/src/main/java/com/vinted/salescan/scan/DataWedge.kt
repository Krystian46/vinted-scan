package com.vinted.salescan.scan

import android.content.Context
import android.content.Intent
import android.os.Bundle

object DataWedge {
    const val SCAN_ACTION = "be.krystian.salescan.SCAN"
    const val PROFILE_NAME = "VintedScan"
    const val EXTRA_DATA_STRING = "com.symbol.datawedge.data_string"
    const val EXTRA_DATA_STRING_LEGACY = "com.motorolasolutions.emdk.datawedge.data_string"
    const val EXTRA_LABEL_TYPE = "com.symbol.datawedge.label_type"
    const val EXTRA_SOURCE = "com.symbol.datawedge.source"

    private const val DW_PACKAGE = "com.symbol.datawedge"
    private const val DW_API_ACTION = "com.symbol.datawedge.api.ACTION"
    private const val DW_CREATE_PROFILE = "com.symbol.datawedge.api.CREATE_PROFILE"
    private const val DW_SET_CONFIG = "com.symbol.datawedge.api.SET_CONFIG"

    fun extractBarcode(intent: Intent?): String? {
        if (intent == null) {
            return null
        }
        val candidates = listOf(
            intent.getStringExtra(EXTRA_DATA_STRING),
            intent.getStringExtra(EXTRA_DATA_STRING_LEGACY),
            intent.getStringExtra("barcode_string"),
            intent.getStringExtra("barcode"),
            intent.dataString
        )
        return candidates.firstNotNullOfOrNull { BarcodeNormalizer.normalize(it) }
    }

    fun configureProfile(context: Context) {
        send(context, Intent(DW_API_ACTION).putExtra(DW_CREATE_PROFILE, PROFILE_NAME))

        val profileConfig = Bundle().apply {
            putString("PROFILE_NAME", PROFILE_NAME)
            putString("PROFILE_ENABLED", "true")
            putString("CONFIG_MODE", "CREATE_IF_NOT_EXIST")
        }

        val barcodeConfig = Bundle().apply {
            putString("PLUGIN_NAME", "BARCODE")
            putString("RESET_CONFIG", "true")
            putBundle(
                "PARAM_LIST",
                Bundle().apply {
                    putString("scanner_selection", "auto")
                    putString("scanner_input_enabled", "true")
                }
            )
        }

        val intentConfig = Bundle().apply {
            putString("PLUGIN_NAME", "INTENT")
            putString("RESET_CONFIG", "true")
            putBundle(
                "PARAM_LIST",
                Bundle().apply {
                    putString("intent_output_enabled", "true")
                    putString("intent_action", SCAN_ACTION)
                    putString("intent_category", "android.intent.category.DEFAULT")
                    putInt("intent_delivery", 2)
                }
            )
        }

        val keystrokeConfig = Bundle().apply {
            putString("PLUGIN_NAME", "KEYSTROKE")
            putString("RESET_CONFIG", "true")
            putBundle(
                "PARAM_LIST",
                Bundle().apply {
                    putString("keystroke_output_enabled", "true")
                    putString("keystroke_action_char", "13")
                }
            )
        }

        val appConfig = Bundle().apply {
            putString("PACKAGE_NAME", context.packageName)
            putStringArray("ACTIVITY_LIST", arrayOf("*"))
        }

        profileConfig.putParcelableArrayList(
            "PLUGIN_CONFIG",
            arrayListOf(barcodeConfig, intentConfig, keystrokeConfig)
        )
        profileConfig.putParcelableArray("APP_LIST", arrayOf(appConfig))

        send(context, Intent(DW_API_ACTION).putExtra(DW_SET_CONFIG, profileConfig))
    }

    private fun send(context: Context, intent: Intent) {
        intent.setPackage(DW_PACKAGE)
        try {
            context.sendBroadcast(intent)
        } catch (_: Exception) {
            // DataWedge is absent on emulators and non-Zebra phones.
        }
    }
}
