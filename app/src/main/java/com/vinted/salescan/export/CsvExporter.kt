package com.vinted.salescan.export

import com.vinted.salescan.data.BusinessDays
import com.vinted.salescan.data.PriceFormat
import com.vinted.salescan.data.SaleItem

object CsvExporter {
    fun toCsv(items: List<SaleItem>): String {
        val builder = StringBuilder()
        builder.append(
            "barcode,product_name,price_eur,status,tracking_number,carrier," +
                "purchase_price,net_profit,ship_by_date,created_at,updated_at\n"
        )
        for (item in items) {
            builder.append(escape(item.barcode)).append(',')
            builder.append(escape(item.productName)).append(',')
            builder.append(PriceFormat.centsToPlain(item.priceCents)).append(',')
            builder.append(item.itemStatus.storageValue).append(',')
            builder.append(escape(item.trackingNumber.orEmpty())).append(',')
            builder.append(escape(item.carrier.orEmpty())).append(',')
            builder.append(PriceFormat.centsToPlain(item.purchasePriceCents)).append(',')
            builder.append(PriceFormat.centsToPlain(item.netProfitCents)).append(',')
            builder.append(BusinessDays.formatEpochDay(item.shipByEpochDay)).append(',')
            builder.append(item.createdAt).append(',')
            builder.append(item.updatedAt).append('\n')
        }
        return builder.toString()
    }

    private fun escape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
