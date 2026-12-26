package com.example.ownly

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.ownly.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class WardrobeMigrationTest {
    @Test
    fun migrationPreservesClothing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "wardrobe-test-${UUID.randomUUID()}.db"
        try {
            context.openOrCreateDatabase(name, 0, null).use { db ->
                db.execSQL("""
                    CREATE TABLE clothing_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL, category TEXT NOT NULL,
                        description TEXT NOT NULL, purchasePriceInMinorUnits INTEGER NOT NULL
                    )
                """)
                db.execSQL("INSERT INTO clothing_items VALUES (42, 'T-shirt', 'category_t_shirts', 'Cotton', 12950)")
                db.version = 1
            }
            val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.MIGRATION_1_2)
                .build()
            try {
                val db = room.openHelper.readableDatabase
                assertEquals(2, db.version)
                db.query("SELECT * FROM clothing_items").use { row ->
                    assertEquals(1, row.count)
                    assertTrue(row.moveToFirst())
                    assertEquals(42L, row.getLong(row.getColumnIndexOrThrow("id")))
                    assertEquals("T-shirt", row.getString(row.getColumnIndexOrThrow("name")))
                    assertEquals("category_t_shirts", row.getString(row.getColumnIndexOrThrow("category")))
                    assertEquals("Cotton", row.getString(row.getColumnIndexOrThrow("description")))
                    assertEquals(12950L, row.getLong(row.getColumnIndexOrThrow("purchasePriceInMinorUnits")))
                    assertTrue(row.isNull(row.getColumnIndexOrThrow("photoFileName")))
                }
            } finally {
                room.close()
            }
        } finally {
            SQLiteDatabase.deleteDatabase(context.getDatabasePath(name))
        }
    }
}
