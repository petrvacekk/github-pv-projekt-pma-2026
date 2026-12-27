package com.example.ownly.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ClothingItem::class, Outfit::class, OutfitItemCrossRef::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clothingDao(): ClothingDao
    abstract fun outfitDao(): OutfitDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clothing_items ADD COLUMN photoFileName TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE outfits (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT
                    )
                """)
                db.execSQL("""
                    CREATE TABLE outfit_items (
                        outfitId INTEGER NOT NULL,
                        clothingItemId INTEGER NOT NULL,
                        PRIMARY KEY (outfitId, clothingItemId),
                        FOREIGN KEY (outfitId) REFERENCES outfits(id) ON DELETE CASCADE,
                        FOREIGN KEY (clothingItemId) REFERENCES clothing_items(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX index_outfit_items_clothingItemId ON outfit_items(clothingItemId)")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ownly.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
        }
    }
}
