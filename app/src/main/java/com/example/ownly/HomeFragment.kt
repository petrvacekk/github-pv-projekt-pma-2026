package com.example.ownly

import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.ownly.data.AppDatabase
import com.example.ownly.data.CategorySummary
import com.example.ownly.data.WardrobeSummary
import com.example.ownly.databinding.FragmentHomeBinding
import com.example.ownly.databinding.ItemCategorySummaryBinding
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

class HomeFragment : Fragment(R.layout.fragment_home) {
    private val categoryLabels by lazy {
        listOf(
            R.string.category_t_shirts,
            R.string.category_pants,
            R.string.category_hoodies,
            R.string.category_jackets,
            R.string.category_shoes,
            R.string.category_accessories
        ).associateBy { resources.getResourceEntryName(it) }
    }

    private val percentFormat = NumberFormat.getPercentInstance().apply {
        maximumFractionDigits = 1
    }

    private val priceFormat = NumberFormat.getNumberInstance(Locale.forLanguageTag("cs-CZ")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentHomeBinding.bind(view)
        ViewCompat.setAccessibilityHeading(binding.overviewTitle, true)
        ViewCompat.setAccessibilityHeading(binding.breakdownTitle, true)
        val clothingDao = AppDatabase.getDatabase(requireContext()).clothingDao()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    clothingDao.getWardrobeSummary(),
                    clothingDao.getCategorySummaries()
                ) { summary, categories -> summary to categories }
                    .distinctUntilChanged()
                    .collect { (summary, categories) -> binding.showDashboard(summary, categories) }
            }
        }
    }

    private fun FragmentHomeBinding.showDashboard(summary: WardrobeSummary, categories: List<CategorySummary>) {
        // The two Room queries can emit at different times after a write.
        val total = categories.sumOf { it.totalPriceInMinorUnits }
        if (total != summary.totalPriceInMinorUnits ||
            categories.size.toLong() != summary.categoryCount ||
            categories.sumOf { it.itemCount } != summary.itemCount
        ) return

        itemCount.text = formatItemCount(R.plurals.wardrobe_item_count, summary.itemCount)
        totalPurchaseValue.text = formatSummaryPrice(total)
        categoryCount.text = getString(R.string.category_count, summary.categoryCount)
        averageRecordedPrice.text = summary.averagePriceInMinorUnits?.let(::formatSummaryPrice)
            ?: getString(R.string.no_recorded_price)
        showCategories(categories, total)
    }

    private fun FragmentHomeBinding.showCategories(categories: List<CategorySummary>, total: Long) {
        categoryRows.removeAllViews()
        emptyCategories.isVisible = categories.isEmpty()
        breakdownTotal.isVisible = categories.isNotEmpty()
        if (categories.isEmpty()) return

        breakdownTotalPrice.text = totalPurchaseValue.text
        for (category in categories) {
            val row = ItemCategorySummaryBinding.inflate(layoutInflater, categoryRows, false)
            row.categoryName.setText(categoryLabels[category.category] ?: R.string.unknown_category)
            row.categoryItems.text = formatItemCount(R.plurals.category_item_count, category.itemCount)
            row.categoryPrice.text = formatSummaryPrice(category.totalPriceInMinorUnits)

            val share = category.shareInTenths(total)
            row.categoryProgress.progress = share ?: 0
            row.categoryShare.text = when {
                share == null -> getString(R.string.no_recorded_price)
                share == 0 && category.totalPriceInMinorUnits > 0L ->
                    getString(R.string.share_below_threshold, percentFormat.format(BigDecimal("0.001")))
                share == 1000 && category.totalPriceInMinorUnits < total ->
                    getString(R.string.share_above_threshold, percentFormat.format(BigDecimal("0.999")))
                else -> percentFormat.format(BigDecimal.valueOf(share.toLong(), 3))
            }
            categoryRows.addView(row.root)
        }
    }

    private fun formatItemCount(resource: Int, count: Long): String {
        val quantity = count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return resources.getQuantityString(resource, quantity, count)
    }

    private fun formatSummaryPrice(minorUnits: Long): String {
        val crowns = if (minorUnits == 0L) "0" else {
            priceFormat.format(BigDecimal.valueOf(minorUnits, 2)).replace('\u00A0', ' ')
        }
        return getString(R.string.price_czk, crowns)
    }
}
