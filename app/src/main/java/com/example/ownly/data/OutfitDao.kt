package com.example.ownly.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class OutfitDao {
    @Transaction
    @Query("SELECT * FROM outfits ORDER BY id DESC")
    abstract fun getAllOutfits(): Flow<List<OutfitWithItems>>

    @Transaction
    @Query("SELECT * FROM outfits WHERE id = :outfitId")
    abstract fun getOutfitWithItems(outfitId: Long): Flow<OutfitWithItems?>

    @Insert
    abstract suspend fun insert(outfit: Outfit): Long

    @Update
    abstract suspend fun update(outfit: Outfit): Int

    @Delete
    abstract suspend fun delete(outfit: Outfit): Int

    @Insert
    protected abstract suspend fun insertLinks(links: List<OutfitItemCrossRef>)

    @Query("DELETE FROM outfit_items WHERE outfitId = :outfitId")
    protected abstract suspend fun deleteLinks(outfitId: Long)

    @Transaction
    open suspend fun insertWithItems(outfit: Outfit, clothingItemIds: List<Long>): Long {
        val outfitId = insert(outfit)
        insertLinks(clothingItemIds.distinct().map { OutfitItemCrossRef(outfitId, it) })
        return outfitId
    }

    @Transaction
    open suspend fun updateWithItems(outfit: Outfit, clothingItemIds: List<Long>) {
        check(update(outfit) == 1) { "Outfit does not exist" }
        deleteLinks(outfit.id)
        insertLinks(clothingItemIds.distinct().map { OutfitItemCrossRef(outfit.id, it) })
    }
}
