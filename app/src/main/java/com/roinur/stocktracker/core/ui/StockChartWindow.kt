package com.roinur.stocktracker.core.ui

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.demo.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.LocalDate

internal fun StockChartRange.boundary(end: LocalDate, windowsBack: Int): LocalDate = when (this) {
    StockChartRange.DAY -> end.minusDays(windowsBack.toLong())
    StockChartRange.WEEK -> end.minusWeeks(windowsBack.toLong())
    StockChartRange.MONTH -> end.minusMonths(windowsBack.toLong())
    StockChartRange.YEAR -> end.minusYears(windowsBack.toLong())
    StockChartRange.ALL -> end
}

internal inline fun <T> List<T>.previousChartWindow(
    range: StockChartRange,
    windowsBack: Int,
    dateOf: (T) -> LocalDate,
): List<T> {
    if (isEmpty() || range == StockChartRange.ALL) return emptyList()
    // On the daily chart, step through actual trading dates, not weekends.
    if (range == StockChartRange.DAY) {
        val endIndex = lastIndex - windowsBack
        return if (endIndex > 0) subList(endIndex - 1, endIndex + 1) else emptyList()
    }
    val latest = dateOf(last())
    val start = range.boundary(latest, windowsBack + 1)
    val end = range.boundary(latest, windowsBack)
    val beforeStart = indexOfLast { dateOf(it) <= start }
    val last = indexOfLast { dateOf(it) <= end }
    val first = beforeStart.coerceAtLeast(0)
    return if (last > first) subList(first, last + 1) else emptyList()
}

/** Returns a view over chronologically sorted, immutable chart data. */
internal inline fun <T> List<T>.chartWindow(
    range: StockChartRange,
    anchor: LocalDate?,
    dateOf: (T) -> LocalDate
): List<T> {
    if (size < 2) return this
    val latest = dateOf(last())
    val start = when (range) {
        StockChartRange.DAY -> latest.minusDays(1)
        StockChartRange.WEEK -> latest.minusWeeks(1)
        StockChartRange.MONTH -> latest.minusMonths(1)
        StockChartRange.YEAR -> latest.minusYears(1)
        StockChartRange.ALL -> anchor ?: return this
    }
    var low = 0
    var high = size
    while (low < high) {
        val mid = low + (high - low) / 2
        if (dateOf(this[mid]) < start) low = mid + 1 else high = mid
    }
    // Keep the existing two-point fallback for short periods / market holidays.
    val first = if (range == StockChartRange.MONTH && low in 1 until size && dateOf(this[low]) > start) low - 1 else low
    return subList(first.coerceAtMost(size - 2), size)
}
