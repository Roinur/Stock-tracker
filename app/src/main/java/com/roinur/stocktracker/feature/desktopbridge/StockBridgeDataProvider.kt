package com.roinur.stocktracker.feature.desktopbridge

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
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.Context
import android.net.Uri
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class StockBridgeImageAsset(
    val contentType: String,
    val bytes: ByteArray,
)

data class StockBridgeSnapshotInput(
    val holdings: List<StockHolding>,
    val transactions: List<StockTransaction>,
    val snapshots: Map<String, StockSnapshot>,
    val activeCollection: String,
    val availableCollections: List<String>,
    val preferredCurrency: String?,
    val exchangeRates: Map<String, Double>,
    val cashInterestForHolding: (StockHolding) -> Double = { 0.0 },
)

interface StockBridgeDataProvider {
    fun buildPortfolioPayload(collectionOverride: String? = null): JsonObject
    fun loadLocalImage(holdingId: Int): StockBridgeImageAsset?
}

class LocalStockBridgeDataProvider(
    private val appContext: Context,
    private val repository: StockRepository,
    private val snapshotInputProvider: () -> StockBridgeSnapshotInput,
) : StockBridgeDataProvider {

    override fun buildPortfolioPayload(collectionOverride: String?): JsonObject {
        val input = snapshotInputProvider()
        val selectedCollection = collectionOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: input.activeCollection
        val filteredHoldings = if (selectedCollection.equals(SHOW_ALL_COLLECTION, ignoreCase = true)) {
            input.holdings
        } else {
            input.holdings.filter { it.collectionName.equals(selectedCollection, ignoreCase = true) }
        }
        val filteredIds = filteredHoldings.mapTo(linkedSetOf(), StockHolding::id)
        val filteredTransactions = input.transactions.filter { it.holdingId in filteredIds }

        val dividendHistoryByHoldingId = filteredHoldings.associate { holding ->
            holding.id to input.snapshots[StockRepository.normalizeSymbol(holding.symbol)]?.dividendHistory.orEmpty()
        }
        val metricsByHoldingId = repository.buildHoldingMetrics(filteredTransactions, dividendHistoryByHoldingId)
        val baseSummary = repository.buildPortfolioSummaryFromMetrics(
            holdings = filteredHoldings,
            snapshots = input.snapshots,
            metricsByHoldingId = metricsByHoldingId,
        )
        val summaryWithCashInterest = baseSummary.copy(
            positions = baseSummary.positions.map { position ->
                if (isCashSymbol(position.holding.symbol)) {
                    val interest = input.cashInterestForHolding(position.holding).coerceAtLeast(0.0)
                    position.copy(
                        realizedPnL = position.realizedPnL + interest,
                        dividendIncome = position.dividendIncome + interest,
                    )
                } else {
                    position
                }
            }
        )
        val converter = StockCurrencyConverter(input.exchangeRates)
        val valuation = StockPortfolioValuationEngine.evaluatePortfolio(
            positions = summaryWithCashInterest.positions,
            preferredCurrency = input.preferredCurrency,
            converter = converter,
            isCashPosition = { isCashSymbol(it.holding.symbol) },
        )
        val historyPoints = StockPortfolioValuationEngine.buildPortfolioHistory(
            holdings = filteredHoldings,
            snapshots = input.snapshots,
            transactions = filteredTransactions,
            preferredCurrency = input.preferredCurrency,
            converter = converter,
        )
        val activityRows = repository.buildPortfolioActivityRowsFromMetrics(
            holdings = filteredHoldings,
            snapshots = input.snapshots,
            metricsByHoldingId = metricsByHoldingId,
        ).take(MAX_ACTIVITY_ROWS)

        return encodePortfolioPayload(
            selectedCollection = selectedCollection,
            availableCollections = input.availableCollections,
            valuation = valuation,
            historyPoints = historyPoints,
            activityRows = activityRows,
            hasLocalImage = ::hasSafeLocalImage,
        )
    }

    override fun loadLocalImage(holdingId: Int): StockBridgeImageAsset? {
        val holding = snapshotInputProvider().holdings.firstOrNull { it.id == holdingId } ?: return null
        val file = safeInternalImageFile(holding.customThumbnailUrl) ?: return null
        val bytes = runCatching { file.inputStream().use(::readBoundedBytes) }.getOrNull() ?: return null
        val contentType = detectImageContentType(bytes) ?: return null
        return StockBridgeImageAsset(contentType = contentType, bytes = bytes)
    }

    private fun hasSafeLocalImage(holding: StockHolding): Boolean {
        return safeInternalImageFile(holding.customThumbnailUrl) != null
    }

    private fun safeInternalImageFile(rawUrl: String): File? {
        val cleaned = rawUrl.trim()
        if (!cleaned.startsWith("file://", ignoreCase = true)) return null
        val path = runCatching { Uri.parse(cleaned).path }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val allowedRoot = File(appContext.filesDir, "stock_custom_images").canonicalFile
            val candidate = File(path).canonicalFile
            if (candidate.path.startsWith(allowedRoot.path + File.separator) && candidate.isFile) {
                candidate
            } else {
                null
            }
        }.getOrNull()
    }

    private fun readBoundedBytes(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > MAX_IMAGE_BYTES) return null
            out.write(buf, 0, n)
        }
        val bytes = out.toByteArray()
        return bytes.takeIf { it.isNotEmpty() }
    }

    companion object {
        private const val SHOW_ALL_COLLECTION = "__show_all__"
        private const val MAX_ACTIVITY_ROWS = 80
        private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024

        internal fun encodePortfolioPayload(
            selectedCollection: String,
            availableCollections: List<String>,
            valuation: StockPortfolioValuation,
            historyPoints: List<StockHistoricalPoint>,
            activityRows: List<StockPortfolioActivityRow>,
            hasLocalImage: (StockHolding) -> Boolean = { false },
        ): JsonObject {
            val positions = valuation.positions
            val cashCount = positions.count { isCashSymbol(it.position.holding.symbol) }
            val fundCount = positions.count { it.position.holding.collectionName.equals("Funds", ignoreCase = true) }
            val stockCount = (positions.size - cashCount - fundCount).coerceAtLeast(0)
            val allocationTotal = valuation.totalValue.coerceAtLeast(0.0)

            return buildJsonObject {
                put("ok", true)
                put("app", "Stock Tracker")
                put("mode", "stock_portfolio_readonly")
                put("generated_at", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)))
                put("active_collection", selectedCollection)
                put("active_collection_label", if (selectedCollection == SHOW_ALL_COLLECTION) "Show All" else selectedCollection)
                put("display_currency", valuation.targetCurrency ?: "USD")
                put(
                    "collections",
                    buildJsonArray {
                        availableCollections.forEach { id ->
                            add(
                                buildJsonObject {
                                    put("id", id)
                                    put("label", if (id == SHOW_ALL_COLLECTION) "Show All" else id)
                                }
                            )
                        }
                    }
                )
                put(
                    "summary",
                    buildJsonObject {
                        put("total_value", valuation.totalValue)
                        put("cost_basis", valuation.totalCostBasis)
                        put("unrealized_pnl", valuation.totalUnrealizedPnL)
                        put("realized_pnl", valuation.totalRealizedPnL)
                        put("dividends", valuation.stockDividendIncome)
                        put("interest", valuation.cashInterestIncome)
                        put("holdings_count", positions.size)
                        put("stocks_count", stockCount)
                        put("funds_count", fundCount)
                        put("cash_count", cashCount)
                        put(
                            "unconverted_currencies",
                            buildJsonArray {
                                valuation.unconvertedCurrencies.sorted().forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                            }
                        )
                    }
                )
                put(
                    "positions",
                    buildJsonArray {
                        positions
                            .sortedByDescending { if (it.converted) it.currentValue else -1.0 }
                            .forEach { valued ->
                                val pos = valued.position
                                val holding = pos.holding
                                val snapshot = pos.snapshot
                                val kind = when {
                                    isCashSymbol(holding.symbol) -> "cash"
                                    holding.collectionName.equals("Funds", ignoreCase = true) ||
                                        StockRepository.looksLikeIsin(holding.symbol) -> "fund"
                                    else -> "stock"
                                }
                                val allocationPercent = if (valued.converted && allocationTotal > 0.0) {
                                    (valued.currentValue.coerceAtLeast(0.0) / allocationTotal) * 100.0
                                } else {
                                    0.0
                                }
                                val displaySymbol = when {
                                    kind == "cash" -> holding.sourceName.ifBlank { holding.companyName.ifBlank { "Cash" } }
                                    else -> snapshot?.displaySymbol ?: StockRepository.displayTicker(holding.symbol)
                                }
                                val displayName = snapshot?.name?.ifBlank { holding.companyName }
                                    ?: holding.companyName.ifBlank { displaySymbol }

                                add(
                                    buildJsonObject {
                                        put("id", holding.id)
                                        put("symbol", holding.symbol)
                                        put("display_symbol", displaySymbol)
                                        put("name", displayName)
                                        put("collection", holding.collectionName)
                                        put("kind", kind)
                                        put("shares", holding.shares)
                                        put("buy_price", holding.buyPrice)
                                        put("price", snapshot?.price ?: holding.buyPrice)
                                        val changePct = snapshot?.changePercent
                                        if (changePct != null && changePct.isFinite()) put("change_percent", changePct) else put("change_percent", JsonNull)
                                        if (valued.sourceCurrency != null) put("source_currency", valued.sourceCurrency) else put("source_currency", JsonNull)
                                        put("converted", valued.converted)
                                        put("native_value", pos.currentValue)
                                        put("displayed_value", if (valued.converted) valued.currentValue else pos.currentValue)
                                        put("cost_basis", if (valued.converted) valued.costBasis else pos.costBasis)
                                        put("unrealized_pnl", if (valued.converted) valued.unrealizedPnL else pos.unrealizedPnL)
                                        put("realized_pnl", if (valued.converted) valued.realizedPnL else pos.realizedPnL)
                                        put("dividend_income", if (valued.converted) valued.dividendIncome else pos.dividendIncome)
                                        put("allocation_percent", allocationPercent)
                                        snapshot?.sector?.let { put("sector", it) } ?: put("sector", JsonNull)
                                        snapshot?.industry?.let { put("industry", it) } ?: put("industry", JsonNull)
                                        snapshot?.country?.let { put("country", it) } ?: put("country", JsonNull)
                                        snapshot?.exchange?.let { put("exchange", it) } ?: put("exchange", JsonNull)
                                        put("source_name", holding.sourceName)
                                        put("pinned", holding.pinned)
                                        put("rating", holding.rating)
                                        put("has_local_image", hasLocalImage(holding))
                                    }
                                )
                            }
                    }
                )
                put(
                    "history",
                    buildJsonArray {
                        historyPoints.forEach { point ->
                            add(
                                buildJsonObject {
                                    put("date", point.date.toString())
                                    put("value", point.close)
                                }
                            )
                        }
                    }
                )
                put(
                    "recent_activity",
                    buildJsonArray {
                        activityRows.forEach { row ->
                            val tx = row.computed.transaction
                            add(
                                buildJsonObject {
                                    put("holding_id", row.holdingId)
                                    put("date", tx.date.toString())
                                    put("symbol", row.displaySymbol)
                                    put("name", row.companyName)
                                    put("type", tx.type.name)
                                    put("shares", tx.shares)
                                    put("price", tx.price)
                                    put("fees", tx.fees)
                                    row.currency?.let { put("currency", it) } ?: put("currency", JsonNull)
                                    val gain = row.computed.realizedGain
                                    if (gain != null && gain.isFinite()) put("realized_gain", gain) else put("realized_gain", JsonNull)
                                }
                            )
                        }
                    }
                )
            }
        }

        internal fun detectImageContentType(bytes: ByteArray): String? {
            if (bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() &&
                bytes[3] == 0x47.toByte() &&
                bytes[4] == 0x0D.toByte() &&
                bytes[5] == 0x0A.toByte() &&
                bytes[6] == 0x1A.toByte() &&
                bytes[7] == 0x0A.toByte()
            ) {
                return "image/png"
            }
            if (bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
            ) {
                return "image/jpeg"
            }
            if (bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()
            ) {
                return "image/webp"
            }
            return null
        }
    }
}
