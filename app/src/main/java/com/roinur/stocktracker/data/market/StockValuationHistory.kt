package com.roinur.stocktracker.data.market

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
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal typealias StockValuationHistory = Map<StockValuationMetric, List<StockHistoricalPoint>>

internal enum class StockValuationMetric(val label: String, val comparisonLabel: String, val providerRow: String) {
    TRAILING_PE("Trailing P/E", "Trailing P/E", "PE Ratio"),
    FORWARD_PE("Forward P/E", "Fwd P/E", "Forward PE"),
    PEG("PEG ratio", "PEG ratio", "PEG Ratio"),
    PRICE_SALES("Price / Sales", "P / Sales", "PS Ratio"),
}

private val valuationRows = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val valuationCells = Regex("""<t[dh]\b[^>]*>(.*?)</t[dh]>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val valuationTag = Regex("<[^>]+>")
private val valuationDate = Regex("""[A-Z][a-z]{2} \d{1,2}, \d{4}""")
private val valuationDateFormat = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US)

internal fun parseStockValuationHistory(html: String): Map<StockValuationMetric, List<StockHistoricalPoint>> {
    var dates = emptyList<LocalDate?>()
    val result = mutableMapOf<StockValuationMetric, List<StockHistoricalPoint>>()
    for (row in valuationRows.findAll(html)) {
        val cells = valuationCells.findAll(row.groupValues[1])
            .map { valuationTag.replace(it.groupValues[1], "").replace("&nbsp;", " ").trim() }.toList()
        val label = cells.firstOrNull() ?: continue
        if (label.equals("Period Ending", ignoreCase = true)) {
            dates = cells.drop(1).map { cell ->
                valuationDate.find(cell)?.value?.let { runCatching { LocalDate.parse(it, valuationDateFormat) }.getOrNull() }
            }
            continue
        }
        val metric = StockValuationMetric.entries.firstOrNull { it.providerRow.equals(label, ignoreCase = true) } ?: continue
        if (metric in result || dates.isEmpty()) continue
        val points = dates.zip(cells.drop(1)).mapNotNull { (date, value) ->
            val ratio = value.replace(",", "").replace('\u2212', '-').toDoubleOrNull()?.takeIf(Double::isFinite)
            if (date != null && ratio != null) StockHistoricalPoint(date, ratio) else null
        }.distinctBy { it.date }.sortedBy { it.date }
        if (points.isNotEmpty()) result[metric] = points
    }
    return result
}
