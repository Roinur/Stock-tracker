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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs

internal enum class StockFinancialMetric(val title: String, val reportedLabels: Set<String>, val estimateKey: String) {
    REVENUE("Revenue", setOf("Revenue", "Revenue Revenue Growth"), "revenue"),
    NET_INCOME("Net income", setOf("Net Income", "Net Income Net Income Growth"), "netIncome"),
    EPS("EPS", setOf("EPS", "EPS (Diluted)", "Earnings Per Share", "Earnings Per Share EPS Growth"), "eps"),
    FREE_CASH_FLOW("Free cash flow", setOf("Free Cash Flow", "Free Cash Flow Free Cash Flow Growth"), "freeCashFlow"),
}

internal data class FinancialQuarter(val label: String, val ending: LocalDate)
internal data class FinancialPoint(val quarter: FinancialQuarter, val amount: Double, val estimate: Boolean)
internal data class StockFinancialHistory(
    val currency: String,
    val series: Map<StockFinancialMetric, List<FinancialPoint>>,
    val forecastLookupFailed: Boolean = false,
)

private val tables = htmlElement("table")
private val rows = htmlElement("tr")
private val cells = htmlElement("t[dh]")
private fun htmlElement(tag: String) = Regex("""<$tag\b[^>]*>(.*?)</$tag>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val tags = Regex("<[^>]+>")
private val spaces = Regex("""\s+""")
private val reportDate = Regex("""[A-Z][a-z]{2} \d{1,2}, \d{4}""")
private val dateFormat = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US)
private val financialUnit = Regex("""\bFinancials in\s+(thousands|millions|billions)\s+([A-Z]{3})\b""")
private val quarterLabel = Regex("""Q[1-4] \d{4}""")
private fun text(html: String) = tags.replace(html, " ").replace("&nbsp;", " ").replace("&#160;", " ")
    .replace(spaces, " ").trim()

internal fun parseReportedFinancials(html: String): StockFinancialHistory? {
    val unit = financialUnit.find(text(html)) ?: return null
    val factor = when (unit.groupValues[1]) {
        "thousands" -> 1e3
        "millions" -> 1e6
        else -> 1e9
    }
    val result = mutableMapOf<StockFinancialMetric, List<FinancialPoint>>()
    for (table in tables.findAll(html)) {
        val values = rows.findAll(table.groupValues[1]).map { row ->
            cells.findAll(row.groupValues[1]).map { text(it.groupValues[1]) }.toList()
        }.filter { it.size > 1 }.toList()
        val labels = values.firstOrNull { it.first() == "Fiscal Quarter" }?.drop(1) ?: continue
        val dates = values.firstOrNull { it.first() == "Period Ending" }?.drop(1) ?: continue
        val quarters = labels.zip(dates).map { (label, rawDate) ->
            val date = reportDate.find(rawDate)?.value?.let { runCatching { LocalDate.parse(it, dateFormat) }.getOrNull() }
            if (quarterLabel.matches(label) && date != null) FinancialQuarter(label, date) else null
        }
        for (row in values) {
            val metric = StockFinancialMetric.entries.firstOrNull { row.first() in it.reportedLabels } ?: continue
            if (metric in result) continue
            val points = quarters.zip(row.drop(1)).mapNotNull { (quarter, raw) ->
                val value = raw.replace(",", "").replace('\u2212', '-').toDoubleOrNull()
                    ?.times(if (metric == StockFinancialMetric.EPS) 1.0 else factor)?.takeIf(Double::isFinite)
                if (quarter == null || value == null) null else FinancialPoint(quarter, value, estimate = false)
            }
            if (points.isNotEmpty()) result[metric] = points.distinctBy { it.quarter.label }.sortedBy { it.quarter.ending }
        }
    }
    return result.takeIf { it.isNotEmpty() }?.let { StockFinancialHistory(unit.groupValues[2], it) }
}

private val quarterBlocks = Regex("""\bquarterly:\{([^{}]{1,40000})\}""")
private fun financialArray(block: String, key: String): List<String?> {
    // Tokens are parsed as data; never evaluate the source's JavaScript.
    val content = Regex("""(?<!\w)""" + Regex.escape(key) + """:\[((?:"(?:\\.|[^"\\])*"|[^\]"])*)\]""")
        .find(block)?.groupValues?.get(1) ?: return emptyList()
    val array = runCatching { Json.parseToJsonElement("[$content]") as? JsonArray }.getOrNull()
        ?.takeIf { it.size <= 100 } ?: return emptyList()
    return array.map { (it as? JsonPrimitive)?.contentOrNull }
}

internal fun withFinancialEstimates(reported: StockFinancialHistory, html: String): StockFinancialHistory {
    val block = quarterBlocks.findAll(html).map { it.groupValues[1] }.firstOrNull {
        "lastDate:" in it && "fiscalQuarter:" in it && "revenue:[" in it
    } ?: return reported
    val lastReportedIndex = Regex("""\blastDate:(\d+)""").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: return reported
    val dates = financialArray(block, "dates")
    val quarters = financialArray(block, "fiscalQuarter")
    val years = financialArray(block, "fiscalYear")
    val latestReport = reported.series.values.flatten().maxOfOrNull { it.quarter.ending } ?: return reported
    if (lastReportedIndex !in dates.indices || quarters.size != dates.size || years.size != dates.size) return reported
    return reported.copy(series = reported.series.mapValues { (metric, actuals) ->
        val amounts = financialArray(block, metric.estimateKey)
        if (amounts.size != dates.size) return@mapValues actuals
        val actualByQuarter = actuals.associateBy { it.quarter.label }
        fun labelAt(i: Int) = quarters[i] + " " + years[i]
        // Check the forecast table's historical columns before sharing the statement's currency and scale.
        val overlap = (0..lastReportedIndex).mapNotNull { i ->
            val date = dates[i]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val actual = actualByQuarter[labelAt(i)] ?: return@mapNotNull null
            if (date != actual.quarter.ending) return@mapNotNull null
            val value = amounts[i]?.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null
            actual.amount to value
        }
        if (overlap.size < 2 || overlap.any { (statement, forecast) ->
            val rounding = if (metric == StockFinancialMetric.EPS) 0.015 else 1e6
            abs(statement - forecast) > maxOf(rounding, abs(statement) * 0.005)
        }) return@mapValues actuals
        val actualLabels = actuals.mapTo(hashSetOf()) { it.quarter.label }
        val future = (lastReportedIndex + 1 until dates.size).mapNotNull { i ->
            val date = dates[i]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
            val label = labelAt(i)
            val value = amounts.getOrNull(i)?.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null
            if (date <= latestReport || label in actualLabels || !quarterLabel.matches(label)) return@mapNotNull null
            FinancialPoint(FinancialQuarter(label, date), value, estimate = true)
        }
        (actuals + future.distinctBy { it.quarter.label }).sortedBy { it.quarter.ending }
    })
}
