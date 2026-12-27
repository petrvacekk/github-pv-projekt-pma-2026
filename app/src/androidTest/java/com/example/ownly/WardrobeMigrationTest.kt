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
    fun migrationFromVersion1PreservesClothing() {
        verifyMigration(1)
    }

    @Test
    fun migrationFromVersion2PreservesPhotoName() {
        verifyMigration(2)
    }

    private fun verifyMigration(startVersion: Int) {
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
                if (startVersion == 2) {
                    db.execSQL("ALTER TABLE clothing_items ADD COLUMN photoFileName TEXT")
                    db.execSQL("UPDATE clothing_items SET photoFileName = 'shirt.jpg' WHERE id = 42")
                }
                db.version = startVersion
            }
            val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
                .build()
            try {
                val db = room.openHelper.readableDatabase
                assertEquals(3, db.version)
                db.query("SELECT * FROM clothing_items").use { row ->
                    assertEquals(1, row.count)
                    assertTrue(row.moveToFirst())
                    assertEquals(42L, row.getLong(row.getColumnIndexOrThrow("id")))
                    assertEquals("T-shirt", row.getString(row.getColumnIndexOrThrow("name")))
                    assertEquals("category_t_shirts", row.getString(row.getColumnIndexOrThrow("category")))
                    assertEquals("Cotton", row.getString(row.getColumnIndexOrThrow("description")))
                    assertEquals(12950L, row.getLong(row.getColumnIndexOrThrow("purchasePriceInMinorUnits")))
                    val expectedPhoto = if (startVersion == 2) "shirt.jpg" else null
                    assertEquals(expectedPhoto, row.getString(row.getColumnIndexOrThrow("photoFileName")))
                }
                db.execSQL("INSERT INTO outfits (name) VALUES ('Weekend')")
                db.execSQL("INSERT INTO outfit_items VALUES (1, 42)")
                db.execSQL("DELETE FROM outfits WHERE id = 1")
                db.query("SELECT COUNT(*) FROM outfit_items").use { rows ->
                    assertTrue(rows.moveToFirst())
                    assertEquals(0, rows.getInt(0))
                }
                db.query("SELECT COUNT(*) FROM clothing_items").use { rows ->
                    assertTrue(rows.moveToFirst())
                    assertEquals(1, rows.getInt(0))
                }
            } finally {
                room.close()
            }
        } finally {
            SQLiteDatabase.deleteDatabase(context.getDatabasePath(name))
        }
    }
}
