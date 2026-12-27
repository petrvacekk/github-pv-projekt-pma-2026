package com.example.ownly.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WardrobeSummaryTest {
    @Test
    fun categorySharesUseTheSamePrecisionAsTheProgressBar() {
        val category = CategorySummary("category_shoes", 1, 0)
        assertNull(category.shareInTenths(0))
        assertEquals(0, category.shareInTenths(100))
        assertEquals(1000, category.copy(totalPriceInMinorUnits = 100).shareInTenths(100))
        assertEquals(333, category.copy(totalPriceInMinorUnits = 1).shareInTenths(3))
        assertEquals(63, category.copy(totalPriceInMinorUnits = 1).shareInTenths(16))
        assertEquals(500, category.copy(totalPriceInMinorUnits = Long.MAX_VALUE / 2).shareInTenths(Long.MAX_VALUE))
    }

    @Test
    fun averageKeepsMinorUnitsAboveDoublePrecision() {
        val total = 9_007_199_254_740_993L
        assertEquals(4_503_599_627_370_497L, WardrobeSummary(2, total, 1, 2).averagePriceInMinorUnits)
    }

    @Test
    fun averageIsMissingWithoutPricedItems() {
        assertNull(WardrobeSummary(0, 0, 0, 0).averagePriceInMinorUnits)
        assertNull(WardrobeSummary(2, 0, 1, 0).averagePriceInMinorUnits)
    }

    @Test
    fun averageUsesOnlyPricedItemsAndRoundsToWholeMinorUnits() {
        assertEquals(175_000L, WardrobeSummary(3, 350_000, 2, 2).averagePriceInMinorUnits)
        assertEquals(101L, WardrobeSummary(2, 201, 1, 2).averagePriceInMinorUnits)
        assertEquals(100L, WardrobeSummary(3, 301, 1, 3).averagePriceInMinorUnits)
    }
}
