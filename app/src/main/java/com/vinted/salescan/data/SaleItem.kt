package com.vinted.salescan.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.vinted.salescan.tracking.Carrier

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey val barcode: String,
    val productName: String,
    val priceCents: Long,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val trackingNumber: String? = null,
    val carrier: String? = null,
    val purchasePriceCents: Long = 0,
    val shipByEpochDay: Long = 0
) {
    val itemStatus: ItemStatus
        get() = ItemStatus.fromStorage(status)

    val carrierType: Carrier?
        get() = carrier?.let { Carrier.fromStorage(it) }

    val netProfitCents: Long
        get() = priceCents - purchasePriceCents
}
