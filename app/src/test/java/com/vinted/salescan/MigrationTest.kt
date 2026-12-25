package com.vinted.salescan

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.vinted.salescan.data.AppDatabase
import com.vinted.salescan.data.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class MigrationTest {
    @Test
    fun migratesVersion1ItemsWithoutLosingStatus() {
        val context = ApplicationProvider.getApplicationContext<SalescanApp>()
        val name = "migration_v1.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(file, null).use { sqlite ->
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `sale_items` (" +
                    "`barcode` TEXT NOT NULL, " +
                    "`productName` TEXT NOT NULL, " +
                    "`priceCents` INTEGER NOT NULL, " +
                    "`status` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`barcode`))"
            )
            sqlite.execSQL(
                "INSERT INTO sale_items (barcode, productName, priceCents, status, createdAt, updatedAt) " +
                    "VALUES ('KEEP001', 'Coat', 4500, 'sent', 1, 2)"
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)"
            )
            sqlite.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                    "VALUES(42, '14f483b765ebe916a393166068bc0b7c')"
            )
            sqlite.version = 1
        }

        val db = AppDatabase.builder(context, name)
            .allowMainThreadQueries()
            .build()
        val item = db.saleItemDao().findByBarcode("KEEP001")
        db.close()
        context.deleteDatabase(name)

        assertEquals("Coat", item?.productName)
        assertEquals(4500L, item?.priceCents)
        assertEquals(ItemStatus.SENT, item?.itemStatus)
        assertNull(item?.trackingNumber)
        assertNull(item?.carrier)
        assertEquals(0L, item?.purchasePriceCents)
        assertTrue((item?.shipByEpochDay ?: 0L) > 0L)
    }

    @Test
    fun migratesVersion2ItemsPreservingTrackingAndDefaultingCost() {
        val context = ApplicationProvider.getApplicationContext<SalescanApp>()
        val name = "migration_v2.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val createdAt = 1_700_000_000_000L

        SQLiteDatabase.openOrCreateDatabase(file, null).use { sqlite ->
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `sale_items` (" +
                    "`barcode` TEXT NOT NULL, " +
                    "`productName` TEXT NOT NULL, " +
                    "`priceCents` INTEGER NOT NULL, " +
                    "`status` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "`trackingNumber` TEXT, " +
                    "`carrier` TEXT, " +
                    "PRIMARY KEY(`barcode`))"
            )
            sqlite.execSQL(
                "INSERT INTO sale_items (barcode, productName, priceCents, status, createdAt, updatedAt, trackingNumber, carrier) " +
                    "VALUES ('KEEP002', 'Boots', 3200, 'not_sent', $createdAt, $createdAt, '6A12345678901', 'la_poste')"
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)"
            )
            sqlite.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                    "VALUES(42, '8fda3d4c5d78d2b22d0de078fc484a92')"
            )
            sqlite.version = 2
        }

        val db = AppDatabase.builder(context, name)
            .allowMainThreadQueries()
            .build()
        val item = db.saleItemDao().findByBarcode("KEEP002")
        val expenses = db.expenseDao().getAll()
        db.close()
        context.deleteDatabase(name)

        assertEquals("Boots", item?.productName)
        assertEquals(3200L, item?.priceCents)
        assertEquals(ItemStatus.NOT_SENT, item?.itemStatus)
        assertEquals("6A12345678901", item?.trackingNumber)
        assertEquals("la_poste", item?.carrier)
        assertEquals(0L, item?.purchasePriceCents)
        assertEquals(
            com.vinted.salescan.data.BusinessDays.defaultShipByEpochDay(createdAt),
            item?.shipByEpochDay
        )
        assertTrue(expenses.isEmpty())
    }
}
