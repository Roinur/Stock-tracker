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

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

internal fun stockWidgetAppPrefs(context: Context) = context.getSharedPreferences("nhtagbook_prefs", Context.MODE_PRIVATE)
internal fun stockWidgetHidden(context: Context) = stockWidgetAppPrefs(context).let {
    it.getBoolean("incognito_mode_enabled", false) || it.getBoolean("app_lock_enabled", false)
}

internal data class StockWidgetPalette(val dark: Boolean) {
    val primary = if (dark) 0xFFF4EAE5.toInt() else 0xFF282222.toInt()
    val secondary = if (dark) 0xFFBAACA7.toInt() else 0xFF645955.toInt()
    val up = if (dark) 0xFF45DC83.toInt() else 0xFF08783D.toInt()
    val down = if (dark) 0xFFFF6A6A.toInt() else 0xFFB72930.toInt()
    fun trend(change: Double?) = when {
        change == null || change == 0.0 -> secondary
        change < 0.0 -> down
        else -> up
    }
}

internal fun stockWidgetPalette(context: Context): StockWidgetPalette {
    val mode = stockWidgetAppPrefs(context).getString("theme_mode", "SYSTEM")
    val systemDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    return StockWidgetPalette(mode == "DARK" || mode != "LIGHT" && systemDark)
}

private fun pageFor(context: Context, id: Int): StockWidgetPage =
    StockWidgetPage.entries.getOrElse(context.stockWidgetPreferences().getInt("page_$id", 0)) { StockWidgetPage.HOME }

class StockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == NEXT_PAGE || action == PREVIOUS_PAGE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            if (id !in widgetIds(context)) return
            val pending = goAsync()
            worker.execute {
                try {
                    val current = pageFor(context, id)
                    val destination = if (action == PREVIOUS_PAGE) current.previous() else current.next()
                    context.stockWidgetPreferences().edit().putInt("page_$id", destination.ordinal).apply()
                    update(context, intArrayOf(id))
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
        StockWidgetRefreshWorker.schedule(context)
        StockWidgetFxWorker.request(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    override fun onRestored(context: Context, oldIds: IntArray, newIds: IntArray) {
        val edit = context.stockWidgetPreferences().edit()
        oldIds.zip(newIds).forEach { (old, new) ->
            edit.putInt("page_$new", pageFor(context, old).ordinal)
            if (old != new) edit.remove("page_$old")
        }
        edit.apply()
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = context.stockWidgetPreferences().edit()
        ids.forEach { edit.remove("page_$it") }
        edit.apply()
    }

    override fun onDisabled(context: Context) {
        if (!StockOverviewNotification.enabled(context)) {
            StockWidgetRefreshWorker.cancel(context)
            context.stockWidgetPreferences().edit().remove("quotes").apply()
        }
    }

    companion object {
        private const val NEXT_PAGE = "com.roinur.stocktracker.widget.NEXT_PAGE"
        private const val PREVIOUS_PAGE = "com.roinur.stocktracker.widget.PREVIOUS_PAGE"
        private val worker = Executors.newSingleThreadScheduledExecutor()
        private val deliveryLock = Any()
        private var refreshTask: ScheduledFuture<*>? = null
        private var observer: SharedPreferences.OnSharedPreferenceChangeListener? = null

        private fun component(context: Context) = ComponentName(context, StockWidgetProvider::class.java)
        private fun widgetIds(context: Context) = AppWidgetManager.getInstance(context).getAppWidgetIds(component(context))
        internal fun hasWidgets(context: Context) = widgetIds(context).isNotEmpty()
        internal fun hasDataConsumers(context: Context) = hasWidgets(context) || StockOverviewNotification.enabled(context)

        internal fun installObservers(context: Context) {
            val app = context.applicationContext
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                val themePrefs = stockWidgetAppPrefs(app)
                if (prefs !== themePrefs || key in setOf("theme_mode", "stock_display_currency", "show_thumbnails", null)) {
                    refresh(app)
                } else if (key in setOf("incognito_mode_enabled", "app_lock_enabled")) {
                    if (stockWidgetHidden(app)) {
                        StockOverviewNotification.cancel(app)
                        update(app, widgetIds(app))
                    }
                    refresh(app)
                }
            }
            observer = listener
            stockWidgetAppPrefs(app).registerOnSharedPreferenceChangeListener(listener)
            app.getSharedPreferences("stock_tracker_backend", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(listener)
            if (hasDataConsumers(app)) {
                StockWidgetRefreshWorker.schedule(app)
                refresh(app)
            }
        }

        @Synchronized
        internal fun refresh(context: Context) {
            val app = context.applicationContext
            refreshTask?.cancel(false)
            refreshTask = worker.schedule({
                StockOverviewNotification.update(app)
                update(app, widgetIds(app))
            }, 200, TimeUnit.MILLISECONDS)
        }

        internal fun requestPin(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            if (manager.isRequestPinAppWidgetSupported) manager.requestPinAppWidget(component(context), null, null)
            else {
                val msg = context.stockLocale().stockText(
                    "Add Stock Tracker from your launcher widget picker.",
                    "Lägg till Stock Tracker via hemskärmens widgetväljare."
                )
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }

        private fun update(context: Context, ids: IntArray) {
            if (ids.isEmpty()) return
            val manager = AppWidgetManager.getInstance(context)
            val hidden = stockWidgetHidden(context)
            val now = ZonedDateTime.now()
            val data by lazy { StockWidgetData(context) }
            val summary by lazy { data.sessionSummary() }
            val day by lazy { data.todaySummary(now) }
            val rowsByPage = mutableMapOf<StockWidgetPage, List<StockWidgetRow>>()
            val locale = context.stockLocale()
            fun tr(english: String, swedish: String) = locale.stockText(english, swedish)
            val palette = stockWidgetPalette(context)
            val background = if (!hidden && StockWidgetBackground.exists(context)) {
                StockWidgetBackground.render(context, palette.dark, stockWidgetSettings(context).matchTrackerHubOverlay)
            } else null
            for (id in ids) {
                val page = pageFor(context, id)
                val rows = if (!hidden && page != StockWidgetPage.HOME && Build.VERSION.SDK_INT >= 31) {
                    rowsByPage.getOrPut(page) { data.rows(page) }
                } else null
                // Keep large collections streamable rather than exceeding the Binder payload limit.
                val inlineRows = rows?.takeIf { it.size <= 160 }
                val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220)
                val fontScale = context.resources.configuration.fontScale
                val compact = (height - 56) / fontScale < 134
                val views = RemoteViews(context.packageName, R.layout.stock_widget).apply {
                    setInt(R.id.stock_widget_root, "setBackgroundResource", if (palette.dark) R.drawable.stock_widget_dark else R.drawable.stock_widget_light)
                    setImageViewBitmap(R.id.stock_widget_background_image, background)
                    setViewVisibility(R.id.stock_widget_background_image, if (background == null) View.GONE else View.VISIBLE)
                    setTextColor(R.id.stock_widget_page, palette.primary)
                    setInt(R.id.stock_widget_page, "setBackgroundResource",
                        if (palette.dark) R.drawable.stock_widget_title_dark else R.drawable.stock_widget_title_light)
                    setTextColor(R.id.stock_widget_empty, palette.secondary)
                    setTextViewText(R.id.stock_widget_page, page.localizedTitle(locale))
                    fun bindArrow(view: Int, action: String, label: String) {
                        setInt(view, "setBackgroundResource",
                            if (palette.dark) R.drawable.stock_widget_control_dark else R.drawable.stock_widget_control_light)
                        setImageViewResource(view, if (palette.dark) R.drawable.stock_widget_next else R.drawable.stock_widget_next_light)
                        setContentDescription(view, label)
                        val move = Intent(context, StockWidgetProvider::class.java).setAction(action)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        setOnClickPendingIntent(view, PendingIntent.getBroadcast(context, id, move,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                    }
                    bindArrow(R.id.stock_widget_previous, PREVIOUS_PAGE, "${tr("Previous", "Föregående")}: ${page.previous().localizedTitle(locale)}")
                    bindArrow(R.id.stock_widget_next, NEXT_PAGE, "${tr("Show", "Visa")} ${page.next().localizedTitle(locale)}")
                    val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    setOnClickPendingIntent(R.id.stock_widget_page,
                        PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                    val showHome = hidden || page == StockWidgetPage.HOME
                    setViewVisibility(R.id.stock_widget_intro, if (showHome) View.VISIBLE else View.GONE)
                    setViewVisibility(R.id.stock_widget_list, if (showHome) View.GONE else View.VISIBLE)
                    setViewVisibility(R.id.stock_widget_empty, View.GONE)
                    if (showHome) {
                        val (movement, count) = if (hidden) null to 0 else summary
                        val today = if (hidden) null else day.takeIf { it.savings != null }
                        val headline = today?.savings ?: movement?.change
                        val currency = today?.currency ?: movement?.currency
                        setTextViewText(R.id.stock_widget_greeting, widgetGreeting(now, locale))
                        setViewVisibility(R.id.stock_widget_greeting, if (compact && today != null) View.GONE else View.VISIBLE)
                        setTextColor(R.id.stock_widget_greeting, palette.primary)
                        setTextColor(R.id.stock_widget_movement, palette.trend(headline))
                        val headlineSize = if (compact) 24f else 34f
                        setTextViewTextSize(R.id.stock_widget_movement, TypedValue.COMPLEX_UNIT_SP, headlineSize)
                        setInt(R.id.stock_widget_caption, "setMaxLines", if (compact && today != null) 1 else 2)
                        setTextColor(R.id.stock_widget_caption, palette.secondary)
                        setTextViewText(R.id.stock_widget_movement, widgetMoney(headline, currency, locale, signed = true))
                        val caption = when {
                            hidden -> tr("Portfolio hidden for privacy", "Portföljen är dold")
                            today != null -> "${tr("Savings today", "Sparandet idag")} · ${today.covered}/${today.count} ${tr("holdings", "innehav")}"
                            count == 0 -> tr("No open positions", "Inga öppna positioner")
                            movement == null -> tr("No recent extended-hours quotes", "Inga aktuella kurser utanför ordinarie handel")
                            else -> {
                                val time = DateTimeFormatter.ofPattern("HH:mm", locale).withZone(ZoneId.systemDefault())
                                    .format(Instant.ofEpochSecond(movement.time))
                                "${tr("Extended hours", "Utanför ordinarie handel")} · ${movement.covered}/$count ${tr("holdings", "innehav")} · $time"
                            }
                        }
                        setTextViewText(R.id.stock_widget_caption, caption)
                        setInt(R.id.stock_widget_home_rule, "setBackgroundColor",
                            if (palette.dark) 0xFF3D302E.toInt() else 0xFFE0D1CB.toInt())
                        setViewVisibility(R.id.stock_widget_home_rule, if (today != null) View.VISIBLE else View.GONE)
                        setViewVisibility(R.id.stock_widget_breakdown, if (today != null) View.VISIBLE else View.GONE)
                        if (today != null) {
                            setTextViewText(R.id.stock_widget_portfolio_label, StockWidgetPage.PORTFOLIO.localizedTitle(locale))
                            setTextViewText(R.id.stock_widget_funds_label, StockWidgetPage.FUNDS.localizedTitle(locale))
                            setTextColor(R.id.stock_widget_portfolio_label, palette.secondary)
                            setTextColor(R.id.stock_widget_funds_label, palette.secondary)
                            setTextColor(R.id.stock_widget_portfolio_value, palette.trend(today.portfolio))
                            setTextColor(R.id.stock_widget_funds_value, palette.trend(today.funds))
                            setTextViewText(R.id.stock_widget_portfolio_value, widgetMoney(today.portfolio, currency, locale, signed = true))
                            setTextViewText(R.id.stock_widget_funds_value, widgetMoney(today.funds, currency, locale, signed = true))
                        }
                        setViewVisibility(R.id.stock_widget_extended, if (!compact && today != null && movement != null) View.VISIBLE else View.GONE)
                        if (!compact && today != null && movement != null) {
                            val value = widgetMoney(movement.change, movement.currency, locale, signed = true)
                            setTextViewText(R.id.stock_widget_extended, "${tr("Extended hours", "Utanför ordinarie handel")}: $value")
                            setTextColor(R.id.stock_widget_extended, palette.trend(movement.change))
                        }
                    } else {
                        setViewVisibility(R.id.stock_widget_home_rule, View.GONE)
                        setViewVisibility(R.id.stock_widget_breakdown, View.GONE)
                        setViewVisibility(R.id.stock_widget_extended, View.GONE)
                        setTextViewText(R.id.stock_widget_empty, tr("No holdings on this page", "Inga innehav på den här sidan"))
                        if (Build.VERSION.SDK_INT >= 31 && inlineRows != null) {
                            val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
                            inlineRows.forEachIndexed { i, row ->
                                items.addItem(row.id.toLong(), stockWidgetRowView(context, row, allowLogo = i < 12))
                            }
                            setRemoteAdapter(R.id.stock_widget_list, items.build())
                        } else {
                            val adapter = Intent(context, StockWidgetListService::class.java)
                                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                                .putExtra("page", page.ordinal)
                                .setData(Uri.parse("stock-widget://rows/$id/${page.ordinal}"))
                            setRemoteAdapter(R.id.stock_widget_list, adapter)
                        }
                        setEmptyView(R.id.stock_widget_list, R.id.stock_widget_empty)
                    }
                }
                // A slow render started just before a privacy change must not replace the hidden view.
                synchronized(deliveryLock) {
                    if (!hidden && stockWidgetHidden(context)) return
                    manager.updateAppWidget(id, views)
                    if (!hidden && page != StockWidgetPage.HOME && inlineRows == null) {
                        manager.notifyAppWidgetViewDataChanged(id, R.id.stock_widget_list)
                    }
                }
            }
        }
    }
}
