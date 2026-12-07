package com.roinur.stocktracker.data.hub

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
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.security.MessageDigest
import kotlin.math.abs

class TrackerHubStatsProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val app = context ?: return null
        if (method != "get_overview_snapshot" || callingPackage != HUB_PACKAGE || !isTrustedHub(app)) return null
        val days = sortedMapOf<LocalDate, Day>()
        val count = readStats(app, days)
        val rows = JSONArray()
        days.forEach { (date, stats) ->
            rows.put(JSONObject().put("d", date.toString()).put("p", stats.primary)
                .put("s", stats.secondary).put("e", stats.events)
                .put("m", JSONObject().apply { stats.metrics.forEach { (key, value) -> put(key, value) } }))
        }
        val payload = JSONObject().put("format", "com.roinur.trackerhub.live_snapshot").put("version", 1)
            .put("source", "stock").put("totalLibraryCount", count).put("days", rows).toString()
        return if (payload.length <= 240_000) Bundle().apply { putString("json", payload) } else null
    }

    @Suppress("DEPRECATION")
    private fun isTrustedHub(app: Context): Boolean {
        val certificate = HUB_CERT.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val manager = app.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= 28) {
                manager.hasSigningCertificate(HUB_PACKAGE, certificate, PackageManager.CERT_INPUT_SHA256)
            } else {
                val signatures = manager.getPackageInfo(HUB_PACKAGE, PackageManager.GET_SIGNATURES).signatures
                signatures?.any { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).contentEquals(certificate) } == true
            }
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun readStats(app: Context, days: MutableMap<LocalDate, Day>): Int {
        val store = StockLocalStore(app)
        val holdings = store.loadHoldings()
        val holdingsById = holdings.associateBy { it.id }
        val quotes = store.loadSnapshotCache()
        val converter = StockCurrencyConverter(store.loadExchangeRates(), store.loadHistoricalExchangeRates())
        val transactions = store.loadTransactions(holdings)
        transactions.forEach { transaction ->
            val day = days.getOrPut(transaction.date) { Day() }
            day.events++
            val symbol = holdingsById[transaction.holdingId]?.symbol ?: return@forEach
            val currency = StockCurrencyConverter.normalizeCurrencyCode(transaction.settlementCurrency)
                ?: StockPortfolioValuationEngine.inferCurrency(symbol, quotes[symbol]?.currency)
                ?: return@forEach
            val rate = converter.resolveRateOnDate(currency, "SEK", transaction.date) ?: return@forEach
            val amount = abs(transaction.shares * transaction.price * rate)
            if (transaction.type == StockTransactionType.DIVIDEND) day.primary += amount else day.secondary += amount
        }
        val scopes = mapOf(
            "stock_portfolio" to holdings.filter {
                it.collectionName.trim().equals("Portfolio", true) ||
                    it.collectionName.isBlank() && it.shares > 0 && !isCashSymbol(it.symbol)
            },
            "stock_funds" to holdings.filter { it.collectionName.trim().equals("Funds", true) },
            "stock_all" to holdings
        )
        for ((key, positions) in scopes) {
            val positionIds = positions.mapTo(hashSetOf()) { it.id }
            val scopeTransactions = transactions.filter { it.holdingId in positionIds }
            val valuations = StockPortfolioValuationEngine.buildPortfolioHistory(
                positions, quotes, scopeTransactions, "SEK", converter
            )
            for ((date, value) in valuations) {
                if (value.isFinite() && value >= 0.0) {
                    days.getOrPut(date) { Day() }.metrics[key] = value
                }
            }
        }
        return holdings.count { it.shares > 0.0 }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    private data class Day(var primary: Double = 0.0, var secondary: Double = 0.0, var events: Int = 0, val metrics: MutableMap<String, Double> = mutableMapOf())

    companion object {
        private const val HUB_PACKAGE = "com.roinur.trackerhub"
        private const val HUB_CERT = "8579aed68d35d45887c7caa23efb01649597575f3785bbbf626d323607800cca"
    }
}

