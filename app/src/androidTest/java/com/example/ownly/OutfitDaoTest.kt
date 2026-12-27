package com.example.ownly

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.ownly.data.AppDatabase
import com.example.ownly.data.ClothingItem
import com.example.ownly.data.Outfit
import com.example.ownly.data.OutfitWithItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.future.future
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OutfitDaoTest {
    private fun withDatabase(test: suspend (AppDatabase) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            CoroutineScope(Dispatchers.IO).future {
                withTimeout(10_000) { test(database) }
            }.get()
        } finally {
            database.close()
        }
    }

    @Test
    fun sharedClothingSurvivesOutfitDeletionAndLosesLinksOnClothingDeletion() {
        withDatabase { database ->
            val clothing = database.clothingDao()
            val outfits = database.outfitDao()
            val shirt = ClothingItem(
                name = "Shirt", category = "category_t_shirts", description = "",
                purchasePriceInMinorUnits = 50000, photoFileName = "shirt.jpg"
            )
            val savedShirt = shirt.copy(id = clothing.insert(shirt))
            val pants = shirt.copy(name = "Pants", category = "category_pants", photoFileName = null)
            val savedPants = pants.copy(id = clothing.insert(pants))
            val first = Outfit(name = "Work")
            val second = Outfit(name = "Weekend", description = "Casual")
            val firstId = outfits.insertWithItems(first, listOf(savedShirt.id, savedPants.id, savedShirt.id))
            val secondId = outfits.insertWithItems(second, listOf(savedShirt.id))
            val all = outfits.getAllOutfits().first()
            assertEquals(listOf(secondId, firstId), all.map { it.outfit.id })
            assertEquals(listOf(savedShirt), all[0].items)
            assertEquals(setOf(savedShirt, savedPants), all[1].items.toSet())
            assertEquals(2, all[1].items.size)

            outfits.delete(first.copy(id = firstId))
            assertNull(outfits.getOutfitWithItems(firstId).first())
            assertEquals(listOf(savedPants, savedShirt), clothing.getAllItems().first())
            assertEquals(listOf(savedShirt), outfits.getOutfitWithItems(secondId).first()?.items)

            clothing.delete(savedShirt)
            assertEquals(OutfitWithItems(second.copy(id = secondId), emptyList()), outfits.getAllOutfits().first().single())
            assertEquals(listOf(savedPants), clothing.getAllItems().first())
            database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM outfit_items").use { rows ->
                rows.moveToFirst()
                assertEquals(0, rows.getInt(0))
            }
        }
    }

    @Test
    fun flowReflectsChangesToOutfitAndClothing() {
        withDatabase { database ->
            val clothing = database.clothingDao()
            val outfits = database.outfitDao()
            val item = ClothingItem(name = "Shoes", category = "category_shoes", description = "",
                purchasePriceInMinorUnits = 0)
            val saved = item.copy(id = clothing.insert(item))
            val outfit = Outfit(name = "Original")
            val id = outfits.insertWithItems(outfit, emptyList())
            val changed = outfit.copy(id = id, name = "Changed", description = "New description")
            coroutineScope {
                val changes = outfits.getOutfitWithItems(id).produceIn(this)
                try {
                    assertEquals(OutfitWithItems(outfit.copy(id = id), emptyList()), changes.receive())
                    outfits.updateWithItems(changed, listOf(saved.id))
                    assertEquals(OutfitWithItems(changed, listOf(saved)), changes.receive())
                    val renamed = saved.copy(name = "Boots")
                    clothing.update(renamed)
                    assertEquals(OutfitWithItems(changed, listOf(renamed)), changes.receive())
                    outfits.updateWithItems(changed, emptyList())
                    assertEquals(OutfitWithItems(changed, emptyList()), changes.receive())
                    outfits.delete(changed)
                    assertNull(changes.receive())
                } finally {
                    changes.cancel()
                }
            }
        }
    }

    @Test
    fun invalidItemRollsBackOutfitAndLinks() {
        withDatabase { database ->
            val clothing = database.clothingDao()
            val outfits = database.outfitDao()
            val item = ClothingItem(name = "Shoes", category = "category_shoes", description = "",
                purchasePriceInMinorUnits = 0)
            val saved = item.copy(id = clothing.insert(item))
            val outfit = Outfit(name = "Original")
            val id = outfits.insertWithItems(outfit, listOf(saved.id))
            val original = OutfitWithItems(outfit.copy(id = id), listOf(saved))
            try {
                outfits.updateWithItems(original.outfit.copy(name = "Changed"), listOf(saved.id, Long.MAX_VALUE))
                fail("Missing clothing item should violate the foreign key")
            } catch (_: SQLiteConstraintException) {
                assertEquals(original, outfits.getOutfitWithItems(id).first())
            }
            try {
                outfits.insertWithItems(Outfit(name = "Invalid"), listOf(Long.MAX_VALUE))
                fail("Missing clothing item should violate the foreign key")
            } catch (_: SQLiteConstraintException) {
                assertEquals(listOf(original), outfits.getAllOutfits().first())
            }
        }
    }
}
