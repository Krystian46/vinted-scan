package com.vinted.salescan.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {
    /**
     * Adds optional shipping-label fields. Existing rows keep their barcode,
     * name, price, and Sent / Not sent status.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE sale_items ADD COLUMN trackingNumber TEXT")
            db.execSQL("ALTER TABLE sale_items ADD COLUMN carrier TEXT")
        }
    }

    /**
     * Adds purchase price, shipping deadline, and standalone expenses.
     * Existing items keep their saved data. Cost defaults to 0. Ship-by is
     * five business days after the original createdAt timestamp.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE sale_items ADD COLUMN purchasePriceCents INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE sale_items ADD COLUMN shipByEpochDay INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `expenses` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`label` TEXT NOT NULL, " +
                    "`amountCents` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
            db.query("SELECT barcode, createdAt FROM sale_items").use { cursor ->
                val barcodeIndex = cursor.getColumnIndex("barcode")
                val createdIndex = cursor.getColumnIndex("createdAt")
                while (cursor.moveToNext()) {
                    val barcode = cursor.getString(barcodeIndex)
                    val createdAt = cursor.getLong(createdIndex)
                    val shipBy = BusinessDays.defaultShipByEpochDay(createdAt)
                    db.execSQL(
                        "UPDATE sale_items SET shipByEpochDay = ? WHERE barcode = ?",
                        arrayOf(shipBy, barcode)
                    )
                }
            }
        }
    }
}
