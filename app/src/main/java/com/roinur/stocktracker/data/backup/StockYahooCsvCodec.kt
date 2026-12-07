package com.roinur.stocktracker.data.backup

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

internal data class YahooPortfolioCsvRow(
    val symbol: String,
    val tradeDate: LocalDate,
    val purchasePrice: Double,
    val quantity: Double,
    val commission: Double,
    val comment: String?,
    val transactionType: StockTransactionType,
    val settlementCurrency: String? = null,
    val settlementFxRate: Double? = null,
)


internal data class YahooPortfolioCsvPayload(
    val rows: List<YahooPortfolioCsvRow>,
    val skippedRows: Int,
    val hasExplicitCurrencyColumn: Boolean = false,
)


internal data class YahooPortfolioImportResult(
    val processedRows: Int,
    val importedRows: Int,
    val skippedRows: Int,
    val addedStocks: Int,
    val updatedStocks: Int,
    val refreshedSnapshots: Int,
    val preservedSellTransactions: Int,
    val droppedSellTransactions: Int,
    val selectedCode: Int?,
)


internal data class YahooPortfolioExportRow(
    val symbol: String,
    val currentPrice: Double?,
    val tradeDate: LocalDate,
    val purchasePrice: Double,
    val quantity: Double,
    val commission: Double,
    val comment: String?,
    val transactionType: StockTransactionType,
)


internal fun parseYahooPortfolioCsv(text: String): YahooPortfolioCsvPayload {
    val rows = parseCsvRows(text)
    if (rows.isEmpty()) {
        throw IllegalArgumentException("The selected file is empty.")
    }
    val header = rows.first()
    val normalizedHeaders = header.map(::normalizeCsvHeader)
    val symbolIndex = normalizedHeaders.indexOfFirst { it in setOf("symbol", "ticker") }
    val tradeDateIndex = normalizedHeaders.indexOf("tradedate").takeIf { it >= 0 }
        ?: normalizedHeaders.indexOf("purchasedate").takeIf { it >= 0 }
        ?: normalizedHeaders.indexOf("date").takeIf { it >= 0 }
    val purchasePriceIndex = normalizedHeaders.indexOfFirst {
        it in setOf("purchaseprice", "costpershare", "costshare", "price", "costbasispershare")
    }
    val quantityIndex = normalizedHeaders.indexOfFirst { it in setOf("quantity", "shares", "sharequantity") }
    val commissionIndex = normalizedHeaders.indexOfFirst { it in setOf("commission", "fees", "fee") }
    val commentIndex = normalizedHeaders.indexOfFirst { it in setOf("comment", "name", "company", "companyname") }
    val transactionTypeIndex = normalizedHeaders.indexOfFirst { it in setOf("transactiontype", "type", "tradetype") }
    val currencyIndex = normalizedHeaders.indexOfFirst {
        it in setOf("purchasecurrency", "settlementcurrency", "paidcurrency", "buycurrency", "tradecurrency", "currency")
    }
    val fxRateIndex = normalizedHeaders.indexOfFirst {
        it in setOf("fxrate", "exchangerate", "settlementfxrate")
    }

    if (symbolIndex < 0 || tradeDateIndex == null || purchasePriceIndex < 0 || quantityIndex < 0) {
        throw IllegalArgumentException(
            "This does not look like a Yahoo Finance portfolio CSV. Required columns: Symbol, Trade Date, Purchase Price, Quantity."
        )
    }
    val resolvedTradeDateIndex = tradeDateIndex

    var skippedRows = 0
    val parsedRows = buildList {
        for (rowIndex in 1 until rows.size) {
            val rawRow = rows[rowIndex]
            if (rawRow.all { it.isBlank() }) continue
            val symbol = rawRow.valueAt(symbolIndex).trim()
            val tradeDate = parsePortfolioCsvDate(rawRow.valueAt(resolvedTradeDateIndex))
            val purchasePrice = parsePortfolioCsvNumber(rawRow.valueAt(purchasePriceIndex))
            val quantity = parsePortfolioCsvNumber(rawRow.valueAt(quantityIndex))
            val commission = parsePortfolioCsvNumber(rawRow.valueAt(commissionIndex)).coerceAtLeast(0.0)
            val comment = rawRow.valueAt(commentIndex).trim().ifBlank { null }
            val transactionType = parsePortfolioCsvTransactionType(rawRow.valueAt(transactionTypeIndex))
            val rowCurrency = if (currencyIndex >= 0) {
                StockCurrencyConverter.normalizeCurrencyCode(rawRow.valueAt(currencyIndex))
            } else {
                null
            }
            val rowFxRate = if (fxRateIndex >= 0) {
                parsePortfolioCsvNumber(rawRow.valueAt(fxRateIndex)).takeIf { it.isFinite() && it > 0.0 }
            } else {
                null
            }
            if (symbol.isBlank() || tradeDate == null || !purchasePrice.isFinite() || purchasePrice < 0.0 || !quantity.isFinite() || quantity <= 0.0) {
                skippedRows += 1
                continue
            }
            add(
                YahooPortfolioCsvRow(
                    symbol = StockRepository.normalizeSymbol(symbol),
                    tradeDate = tradeDate,
                    purchasePrice = purchasePrice,
                    quantity = quantity,
                    commission = commission,
                    comment = comment,
                    transactionType = transactionType,
                    settlementCurrency = rowCurrency,
                    settlementFxRate = rowFxRate,
                )
            )
        }
    }

    if (parsedRows.isEmpty()) {
        throw IllegalArgumentException("No valid portfolio rows were found in that CSV.")
    }
    val hasExplicitCurrency = currencyIndex >= 0 && parsedRows.any { !it.settlementCurrency.isNullOrBlank() }
    return YahooPortfolioCsvPayload(
        rows = parsedRows,
        skippedRows = skippedRows,
        hasExplicitCurrencyColumn = hasExplicitCurrency,
    )
}


internal fun buildOpenStockExportRows(
    holdings: List<StockHolding>,
    snapshots: Map<String, StockSnapshot>,
    transactions: List<StockTransaction>,
): List<YahooPortfolioExportRow> {
    return holdings
        .sortedBy { StockRepository.displayTicker(it.symbol) }
        .flatMap { holding ->
            val normalizedSymbol = StockRepository.normalizeSymbol(holding.symbol)
            val snapshot = snapshots[normalizedSymbol]
            val comment = (snapshot?.name ?: holding.companyName).ifBlank { null }
            val holdingTransactions = transactions
                .filter { it.holdingId == holding.id && it.type != StockTransactionType.DIVIDEND }
                .sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })
            if (holdingTransactions.isEmpty() && holding.shares > 0.0) {
                listOf(
                    YahooPortfolioExportRow(
                        symbol = StockRepository.displayTicker(holding.symbol),
                        currentPrice = snapshot?.price,
                        tradeDate = parseStockHoldingDate(holding.addedAt) ?: LocalDate.now(),
                        purchasePrice = holding.buyPrice.coerceAtLeast(0.0),
                        quantity = holding.shares.coerceAtLeast(0.0),
                        commission = 0.0,
                        comment = comment,
                        transactionType = StockTransactionType.BUY,
                    )
                )
            } else {
                holdingTransactions.map { transaction ->
                    YahooPortfolioExportRow(
                        symbol = StockRepository.displayTicker(holding.symbol),
                        currentPrice = snapshot?.price,
                        tradeDate = transaction.date,
                        purchasePrice = transaction.price,
                        quantity = transaction.shares,
                        commission = transaction.fees,
                        comment = comment,
                        transactionType = transaction.type,
                    )
                }
            }
        }
}


internal fun buildYahooPortfolioCsvText(rows: List<YahooPortfolioExportRow>): String {
    val header = listOf(
        "Symbol",
        "Current Price",
        "Date",
        "Time",
        "Change",
        "Open",
        "High",
        "Low",
        "Volume",
        "Trade Date",
        "Purchase Price",
        "Quantity",
        "Commission",
        "High Limit",
        "Low Limit",
        "Comment",
        "Transaction Type",
    )
    fun row(vararg values: Any?): String = values.joinToString(",") { csvEscape(it) }

    return buildString {
        appendLine(row(*header.toTypedArray()))
        val now = LocalDateTime.now()
        val dateText = now.format(DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US))
        val timeText = now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
        rows.forEach { exportRow ->
            appendLine(
                row(
                    exportRow.symbol,
                    exportRow.currentPrice?.let { String.format(Locale.US, "%.4f", it) },
                    dateText,
                    timeText,
                    null,
                    null,
                    null,
                    null,
                    null,
                    exportRow.tradeDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                    String.format(Locale.US, "%.6f", exportRow.purchasePrice),
                    String.format(Locale.US, "%.6f", exportRow.quantity),
                    String.format(Locale.US, "%.6f", exportRow.commission.coerceAtLeast(0.0)),
                    null,
                    null,
                    exportRow.comment,
                    exportRow.transactionType.name,
                )
            )
        }
    }
}


private fun parseCsvRows(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentCell = StringBuilder()
    var inQuotes = false
    var index = 0

    fun flushCell() {
        currentRow += currentCell.toString()
        currentCell.clear()
    }

    fun flushRow() {
        flushCell()
        rows += currentRow.toList()
        currentRow.clear()
    }

    while (index < text.length) {
        val char = text[index]
        when {
            inQuotes && char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                currentCell.append('"')
                index += 1
            }
            char == '"' -> inQuotes = !inQuotes
            !inQuotes && char == ',' -> flushCell()
            !inQuotes && char == '\n' -> flushRow()
            !inQuotes && char == '\r' -> Unit
            else -> currentCell.append(char)
        }
        index += 1
    }
    if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
        flushRow()
    }
    return rows
}


private fun normalizeCsvHeader(raw: String): String {
    return raw
        .trim()
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]"), "")
}


private fun parsePortfolioCsvNumber(raw: String?): Double {
    val cleaned = raw
        ?.trim()
        .orEmpty()
        .replace("$", "")
        .replace("€", "")
        .replace("£", "")
        .replace("%", "")
        .replace(" ", "")
    if (cleaned.isBlank()) return 0.0
    val normalized = when {
        cleaned.contains(',') && cleaned.contains('.') -> cleaned.replace(",", "")
        cleaned.contains(',') -> cleaned.replace(',', '.')
        else -> cleaned
    }
    return normalized.toDoubleOrNull() ?: Double.NaN
}


private fun parsePortfolioCsvDate(raw: String?): LocalDate? {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return null
    val formats = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.BASIC_ISO_DATE,
        DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US),
        DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US),
        DateTimeFormatter.ofPattern("M/d/yy", Locale.US),
        DateTimeFormatter.ofPattern("yyyy/M/d", Locale.US),
        DateTimeFormatter.ofPattern("d/M/yyyy", Locale.US),
    )
    return formats.firstNotNullOfOrNull { formatter ->
        runCatching { LocalDate.parse(value, formatter) }.getOrNull()
    }
}


private fun parseStockHoldingDate(raw: String): LocalDate? {
    val candidate = raw.trim()
    if (candidate.isBlank()) return null
    return runCatching {
        LocalDate.parse(candidate.substringBefore(' '), DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()
}


private fun parsePortfolioCsvTransactionType(raw: String?): StockTransactionType {
    return when (raw?.trim()?.uppercase(Locale.US)) {
        "SELL" -> StockTransactionType.SELL
        "DIVIDEND" -> StockTransactionType.DIVIDEND
        else -> StockTransactionType.BUY
    }
}


private fun List<String>.valueAt(index: Int): String {
    return if (index in indices) this[index] else ""
}
