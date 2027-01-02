package com.example.ownly

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.ownly.data.AppDatabase
import com.example.ownly.data.CategorySummary
import com.example.ownly.data.ClothingItem
import com.example.ownly.data.WardrobeSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
class WardrobeSummaryRoomTest {
    @Test
    fun overflowingPriceDoesNotReplaceTheOriginalItem() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            CoroutineScope(Dispatchers.IO).future {
                val dao = database.clothingDao()
                val item = ClothingItem(name = "Shirt", category = "category_t_shirts",
                    description = "", purchasePriceInMinorUnits = 1)
                val original = item.copy(id = dao.insert(item))
                dao.save(item.copy(name = "Coat", purchasePriceInMinorUnits = Long.MAX_VALUE - 1))
                try {
                    dao.save(original.copy(purchasePriceInMinorUnits = 2))
                    fail("The wardrobe total would overflow")
                } catch (_: ArithmeticException) {
                    assertEquals(original, dao.getAllItems().first().last())
                    assertEquals(Long.MAX_VALUE, dao.getWardrobeSummary().first().totalPriceInMinorUnits)
                }
            }.get()
        } finally {
            database.close()
        }
    }

    @Test
    fun summaryUpdatesAfterEachChange() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            CoroutineScope(Dispatchers.IO).future {
                withTimeout(10_000) {
                    val dao = database.clothingDao()
                    val summaries = dao.getWardrobeSummary().produceIn(this)
                    val categories = dao.getCategorySummaries().produceIn(this)
                    try {
                        val empty = WardrobeSummary(0, 0, 0, 0)
                        val initial = summaries.receive()
                        assertEquals(empty, initial)
                        assertNull(initial.averagePriceInMinorUnits)
                        assertEquals(emptyList<CategorySummary>(), categories.receive())

                        val a = ClothingItem(name = "A", category = "category_t_shirts",
                            description = "", purchasePriceInMinorUnits = 100_000)
                        val b = ClothingItem(name = "B", category = "category_shoes",
                            description = "", purchasePriceInMinorUnits = 250_000)
                        val c = b.copy(name = "C", purchasePriceInMinorUnits = 0)

                        val savedA = a.copy(id = dao.insert(a))
                        assertEquals(WardrobeSummary(1, 100_000, 1, 1), summaries.receive())
                        val shirts = CategorySummary(a.category, 1, 100_000)
                        assertEquals(listOf(shirts), categories.receive())
                        val savedB = b.copy(id = dao.insert(b))
                        assertEquals(WardrobeSummary(2, 350_000, 2, 2), summaries.receive())
                        val shoes = CategorySummary(b.category, 1, 250_000)
                        assertEquals(listOf(shoes, shirts), categories.receive())
                        val savedC = c.copy(id = dao.insert(c))
                        val summary = summaries.receive()
                        assertEquals(WardrobeSummary(3, 350_000, 2, 2), summary)
                        assertEquals(175_000L, summary.averagePriceInMinorUnits)
                        assertEquals(listOf(shoes.copy(itemCount = 2), shirts), categories.receive())

                        val unpricedA = savedA.copy(purchasePriceInMinorUnits = 0)
                        dao.update(unpricedA)
                        assertEquals(WardrobeSummary(3, 250_000, 2, 1), summaries.receive())
                        assertEquals(
                            listOf(shoes.copy(itemCount = 2), shirts.copy(totalPriceInMinorUnits = 0)),
                            categories.receive()
                        )
                        dao.update(unpricedA.copy(category = b.category))
                        assertEquals(WardrobeSummary(3, 250_000, 1, 1), summaries.receive())
                        assertEquals(listOf(shoes.copy(itemCount = 3)), categories.receive())
                        dao.delete(savedB)
                        val unpriced = summaries.receive()
                        assertEquals(WardrobeSummary(2, 0, 1, 0), unpriced)
                        assertNull(unpriced.averagePriceInMinorUnits)
                        assertEquals(listOf(CategorySummary(b.category, 2, 0)), categories.receive())
                        dao.delete(savedC)
                        assertEquals(WardrobeSummary(1, 0, 1, 0), summaries.receive())
                        assertEquals(listOf(CategorySummary(b.category, 1, 0)), categories.receive())
                        dao.delete(savedA)
                        assertEquals(empty, summaries.receive())
                        assertEquals(emptyList<CategorySummary>(), categories.receive())
                    } finally {
                        categories.cancel()
                        summaries.cancel()
                    }
                }
            }.get()
        } finally {
            database.close()
        }
    }
}
