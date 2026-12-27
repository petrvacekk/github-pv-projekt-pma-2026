package com.example.ownly.data

import java.math.BigDecimal
import java.math.RoundingMode

data class WardrobeSummary(
    val itemCount: Long,
    val totalPriceInMinorUnits: Long,
    val categoryCount: Long,
    val pricedItemCount: Long
) {
    val averagePriceInMinorUnits: Long?
        get() {
            if (pricedItemCount == 0L) return null
            return BigDecimal.valueOf(totalPriceInMinorUnits)
                .divide(BigDecimal.valueOf(pricedItemCount), 0, RoundingMode.HALF_UP)
                .longValueExact()
        }
}
