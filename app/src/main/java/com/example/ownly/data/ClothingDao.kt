package com.example.ownly.data

import android.database.sqlite.SQLiteException
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClothingDao {
    @Query("SELECT * FROM clothing_items ORDER BY id DESC")
    fun getAllItems(): Flow<List<ClothingItem>>

    @Query("""
        SELECT
            COUNT(*) AS itemCount,
            COALESCE(SUM(purchasePriceInMinorUnits), 0) AS totalPriceInMinorUnits,
            COUNT(DISTINCT category) AS categoryCount,
            COUNT(CASE WHEN purchasePriceInMinorUnits > 0 THEN 1 END) AS pricedItemCount
        FROM clothing_items
    """)
    fun getWardrobeSummary(): Flow<WardrobeSummary>

    @Query("""
        SELECT
            category,
            COUNT(*) AS itemCount,
            COALESCE(SUM(purchasePriceInMinorUnits), 0) AS totalPriceInMinorUnits
        FROM clothing_items
        GROUP BY category
        ORDER BY totalPriceInMinorUnits DESC, itemCount DESC, category ASC
    """)
    fun getCategorySummaries(): Flow<List<CategorySummary>>

    @Query("""
        SELECT * FROM clothing_items
        WHERE (:category IS NULL OR category = :category)
        AND (
            :search = ''
            OR name LIKE '%' || :search || '%'
            OR description LIKE '%' || :search || '%'
        )
        ORDER BY id DESC
    """)
    fun searchItems(search: String, category: String?): Flow<List<ClothingItem>>

    @Query("SELECT EXISTS(SELECT 1 FROM clothing_items WHERE :category IS NULL OR category = :category)")
    suspend fun hasItems(category: String?): Boolean

    @Query("SELECT COALESCE(SUM(purchasePriceInMinorUnits), 0) FROM clothing_items WHERE id != :itemId")
    suspend fun totalWithout(itemId: Long): Long

    @Transaction
    suspend fun save(item: ClothingItem) {
        // Check the future SQLite SUM before committing the change.
        Math.addExact(totalWithout(item.id), item.purchasePriceInMinorUnits)
        if (item.id == 0L) {
            insert(item)
        } else if (update(item) != 1) {
            throw SQLiteException("Item no longer exists")
        }
    }

    @Insert
    suspend fun insert(item: ClothingItem): Long

    @Update
    suspend fun update(item: ClothingItem): Int

    @Delete
    suspend fun delete(item: ClothingItem): Int
}
