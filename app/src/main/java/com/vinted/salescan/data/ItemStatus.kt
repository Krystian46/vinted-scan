package com.vinted.salescan.data

/**
 * Shipping status chosen only by the user.
 * The app never infers or changes this value on its own.
 */
enum class ItemStatus(val storageValue: String) {
    NOT_SENT("not_sent"),
    SENT("sent");

    companion object {
        fun fromStorage(value: String?): ItemStatus {
            return entries.firstOrNull { it.storageValue == value } ?: NOT_SENT
        }
    }
}
