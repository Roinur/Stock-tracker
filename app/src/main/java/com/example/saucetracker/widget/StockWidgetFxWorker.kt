package com.example.saucetracker.widget

import com.roinur.stocktracker.R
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
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class StockWidgetFxWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val target = stockWidgetSettings(context).currency.currencyCode ?: return Result.success()
        if (!allowed(context)) return Result.success()
        val store = StockLocalStore(context)
        val snapshots = store.loadSnapshotCache()
        val quotes = loadWidgetQuotes(context)
        val sources = store.loadHoldings().asSequence().filterNot { isCashSymbol(it.symbol) }.mapNotNull {
            val symbol = StockRepository.normalizeSymbol(it.symbol)
            StockPortfolioValuationEngine.inferCurrency(symbol, snapshots[symbol]?.currency ?: quotes[symbol]?.regular?.currency)
        }.filter { it != target }.distinct().toList()
        val repository = StockRepository()
        val rates = mutableMapOf<String, Double>()
        for (batch in sources.chunked(6)) {
            if (!allowed(context)) return Result.success()
            val quotes = coroutineScope {
                batch.map { from ->
                    async {
                        repository.fetchExchangeRate(from, target).getOrNull()
                            ?.takeIf { it.isFinite() && it > 0 }?.let { "$from->$target" to it }
                    }
                }.awaitAll().filterNotNull()
            }
            rates.putAll(quotes)
        }
        if (rates.isNotEmpty() && allowed(context) && stockWidgetSettings(context).currency.currencyCode == target) {
            saveStockWidgetFxRates(context, stockWidgetFxRates(context) + rates)
            StockWidgetProvider.refresh(context)
        }
        if (rates.size < sources.size && runAttemptCount == 0 && allowed(context) &&
            stockWidgetSettings(context).currency.currencyCode == target
        ) return Result.retry()
        return Result.success()
    }

    companion object {
        private const val WORK = "stock_widget_display_fx"

        private fun allowed(context: Context) = StockWidgetProvider.hasDataConsumers(context) && !stockWidgetHidden(context)

        internal fun request(context: Context, replace: Boolean = false) {
            if (!allowed(context)) return
            val manager = WorkManager.getInstance(context)
            if (stockWidgetSettings(context).currency.currencyCode == null) {
                manager.cancelUniqueWork(WORK)
                return
            }
            manager.enqueueUniqueWork(WORK, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<StockWidgetFxWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build())
        }
    }
}
