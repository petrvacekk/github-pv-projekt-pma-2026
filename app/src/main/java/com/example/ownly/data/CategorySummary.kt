package com.example.ownly.data

import java.math.BigDecimal
import java.math.RoundingMode

data class CategorySummary(
    val category: String,
    val itemCount: Long,
    val totalPriceInMinorUnits: Long
) {
    // The progress bar and its label both use tenths of a percent.
    fun shareInTenths(total: Long): Int? {
        if (total <= 0L) return null
        return BigDecimal.valueOf(totalPriceInMinorUnits)
            .movePointRight(3)
            .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP)
            .intValueExact()
    }
}
