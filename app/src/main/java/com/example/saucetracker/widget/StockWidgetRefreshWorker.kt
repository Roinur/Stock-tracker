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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class StockWidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!StockWidgetProvider.hasDataConsumers(context) || stockWidgetHidden(context)) return Result.success()
        val localStore = StockLocalStore(context)
        val holdings = localStore.loadHoldings().filterNot { isCashSymbol(it.symbol) }
        val symbols = holdings.map { StockRepository.normalizeSymbol(it.symbol) }.distinct()
        val funds = holdings.filter(::widgetFund).mapTo(hashSetOf()) { StockRepository.normalizeSymbol(it.symbol) }
        val cached = loadWidgetQuotes(context).filterKeys { it in symbols }.toMutableMap()
        // Rotate through large lists. All rows are displayed regardless of this network budget.
        val refresh = symbols.sortedBy { cached[it]?.fetchedAt ?: 0L }.take(24)
        val repo = StockRepository()
        for (batch in refresh.chunked(6)) {
            if (isStopped || stockWidgetHidden(context)) return Result.success()
            val fetchedRaw = coroutineScope {
                batch.map { symbol ->
                    async {
                        val fund = symbol in funds
                        val regular = async {
                            try {
                                repo.fetchQuickQuote(symbol) ?: if (fund) {
                                    repo.fetchSnapshot(symbol).getOrNull()?.let { snap ->
                                        val navDate = snap.fundNavDate()
                                        val nowEpoch = snap.lastUpdateEpochSec ?: Instant.now().epochSecond
                                        StockRepository.StockQuickQuote(
                                            symbol = symbol,
                                            price = snap.price,
                                            changePercent = snap.changePercent,
                                            lastUpdateEpochSec = nowEpoch,
                                            latestPoint = navDate?.let { StockHistoricalPoint(date = it, close = snap.price) }
                                                ?: snap.history.lastOrNull(),
                                            currency = snap.currency,
                                            fundPriceDate = navDate,
                                            fundSnapshot = snap.copy(symbol = symbol, lastUpdateEpochSec = nowEpoch),
                                        )
                                    }
                                } else {
                                    null
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Throwable) {
                                null
                            }
                        }
                        val session = async {
                            if (fund) {
                                null
                            } else {
                                try {
                                    repo.fetchExtendedQuote(symbol)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Throwable) {
                                    null
                                }
                            }
                        }
                        val daily = regular.await()?.takeIf { it.price.isFinite() && it.price > 0 }
                        val extended = session.await()
                        val navDate = (daily?.fundPriceDate ?: daily?.latestPoint?.date)?.takeIf { fund }
                        Triple(symbol, daily to navDate, extended)
                    }
                }.awaitAll()
            }
            val observedToday = LocalDate.now()
            val batchFundDates = buildMap {
                fetchedRaw.forEach { (symbol, dailyPair, _) ->
                    dailyPair.second?.let { put(symbol, it) }
                }
            }
            val batchFundSnapshots = buildMap {
                fetchedRaw.forEach { (symbol, dailyPair, _) ->
                    val (daily, navDate) = dailyPair
                    val fundSnap = daily?.fundSnapshot
                    if (symbol in funds && fundSnap != null) {
                        put(
                            symbol,
                            fundSnap.copy(
                                symbol = symbol,
                                price = daily.price,
                                changePercent = daily.changePercent ?: fundSnap.changePercent,
                                currency = daily.currency ?: fundSnap.currency,
                                lastUpdateEpochSec = daily.lastUpdateEpochSec ?: fundSnap.lastUpdateEpochSec,
                            ) to navDate
                        )
                    }
                }
            }
            val observations = localStore.recordFundNavObservations(batchFundDates, observedToday = observedToday)
            if (batchFundSnapshots.isNotEmpty()) {
                localStore.mergeFundSnapshotsIntoCache(batchFundSnapshots)
            }
            val nowEpoch = Instant.now().epochSecond
            val fetched = fetchedRaw.map { (symbol, dailyPair, extended) ->
                val (daily, navDate) = dailyPair
                val fund = symbol in funds
                val matchingObs = observations[symbol]?.takeIf { it.priceDate == navDate }
                val visibleDate = if (fund && navDate != null) matchingObs?.visibleDate else null
                symbol to WidgetQuotes(
                    regular = newestWidgetQuote(cached[symbol]?.regular, daily?.let {
                        WidgetRegularQuote(
                            price = it.price,
                            percent = it.changePercent,
                            currency = it.currency,
                            time = it.lastUpdateEpochSec,
                            fundPriceDate = navDate,
                            fundVisibleDate = visibleDate,
                        )
                    }, fund),
                    session = extended?.let {
                        WidgetSessionQuote(it.changeAmount, it.currency, it.preMarket, it.epochSeconds, it.validUntilEpochSeconds)
                    } ?: cached[symbol]?.session?.takeIf { it.validUntil > nowEpoch },
                    fetchedAt = nowEpoch,
                )
            }
            cached.putAll(fetched)
        }
        if (!stockWidgetHidden(context) && StockWidgetProvider.hasDataConsumers(context)) {
            saveWidgetQuotes(context, cached)
            StockWidgetProvider.refresh(context)
            StockWidgetFxWorker.request(context)
        }
        return Result.success()
    }

    companion object {
        private const val WORK = "stock_widget_market_data"

        internal fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<StockWidgetRefreshWorker>(30, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            )
        }

        internal fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK)
        }
    }
}
