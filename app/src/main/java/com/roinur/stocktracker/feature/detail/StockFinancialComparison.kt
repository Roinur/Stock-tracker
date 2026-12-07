package com.roinur.stocktracker.feature.detail

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.demo.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.Context
import androidx.compose.runtime.Composable

internal enum class StockFinancialBarLayout {
    STACKED, GROUPED;

    @Composable
    fun localizedLabel() = when (this) {
        STACKED -> stockText("Stacked", "Staplade")
        GROUPED -> stockText("Side by side", "Sida vid sida")
    }
}

private const val FINANCIAL_BARS_PREF = "stock_financial_bar_layout"
private fun Context.financialBarPreferences() = getSharedPreferences("nhtagbook_prefs", Context.MODE_PRIVATE)

internal fun Context.stockFinancialBarLayout(): StockFinancialBarLayout =
    financialBarPreferences().getString(FINANCIAL_BARS_PREF, null)?.let { stored ->
        StockFinancialBarLayout.entries.firstOrNull { it.name == stored }
    } ?: StockFinancialBarLayout.STACKED

internal fun Context.setStockFinancialBarLayout(layout: StockFinancialBarLayout) {
    financialBarPreferences().edit().putString(FINANCIAL_BARS_PREF, layout.name).apply()
}

internal data class FinancialBar(val seriesIndex: Int, val point: FinancialPoint, val base: Double, val tip: Double)
internal data class FinancialBarQuarter(
    val year: Int,
    val quarter: Int,
    val bars: List<FinancialBar>,
    val part: Int,
    val parts: Int,
) {
    val label: String get() = "Q$quarter $year" + if (parts > 1) " ($part/$parts)" else ""
}

internal fun financialQuarterChange(
    current: FinancialPoint,
    history: List<FinancialPoint>,
    quartersBack: Int,
): Double? {
    fun key(point: FinancialPoint): Int? {
        val label = point.quarter.label
        val quarter = label.getOrNull(1)?.digitToIntOrNull()?.takeIf { it in 1..4 } ?: return null
        val year = label.substringAfter(' ').toIntOrNull() ?: return null
        return year * 4 + quarter - 1
    }
    val target = (key(current) ?: return null) - quartersBack
    val base = history.filter { !it.estimate && key(it) == target }
        .maxByOrNull { it.quarter.ending }?.amount?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    return ((current.amount - base) / base).takeIf(Double::isFinite)
}

// Group by calendar quarter of the fiscal end date, not the company's fiscal label.
internal fun financialBarQuarters(
    series: List<List<FinancialPoint>>,
    layout: StockFinancialBarLayout,
): List<FinancialBarQuarter> {
    val calendar = sortedMapOf<Int, MutableList<Pair<Int, FinancialPoint>>>()
    series.forEachIndexed { index, points ->
        points.filter { it.amount.isFinite() }.groupBy { it.quarter.label }.values.forEach { sameQuarter ->
            val point = sameQuarter.maxWith(compareBy<FinancialPoint> { !it.estimate }.thenBy { it.quarter.ending })
            val date = point.quarter.ending
            val key = date.year * 4 + (date.monthValue - 1) / 3
            calendar.getOrPut(key) { mutableListOf() }.add(index to point)
        }
    }
    return calendar.flatMap { (key, entries) ->
        val bySeries = entries.groupBy({ it.first }, { it.second })
            .mapValues { (_, points) -> points.sortedBy { it.quarter.ending } }
        val parts = bySeries.values.maxOf { it.size }
        List(parts) { slot ->
            var positive = 0.0
            var negative = 0.0
            val bars = bySeries.mapNotNull { (index, points) ->
                // Align each company's last observation in this calendar quarter in the last slot.
                val point = points.getOrNull(slot + points.size - parts) ?: return@mapNotNull null
                val base = if (layout == StockFinancialBarLayout.GROUPED) 0.0
                else if (point.amount >= 0.0) positive else negative
                val tip = base + point.amount
                if (layout == StockFinancialBarLayout.STACKED) {
                    if (point.amount >= 0.0) positive = tip else negative = tip
                }
                FinancialBar(index, point, base, tip)
            }
            FinancialBarQuarter(key / 4, key % 4 + 1, bars, slot + 1, parts)
        }
    }
}
