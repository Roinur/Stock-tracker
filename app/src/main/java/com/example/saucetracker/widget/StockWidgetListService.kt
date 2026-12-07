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
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.ui.graphics.Color
import java.text.NumberFormat

class StockWidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        StockWidgetRows(applicationContext, StockWidgetPage.entries.getOrElse(intent.getIntExtra("page", 0)) { StockWidgetPage.HOME })
}

private class StockWidgetRows(private val context: Context, private val page: StockWidgetPage) :
    RemoteViewsService.RemoteViewsFactory {
    private var rows = emptyList<StockWidgetRow>()

    override fun onCreate() = Unit
    override fun onDataSetChanged() {
        rows = if (stockWidgetHidden(context) || page == StockWidgetPage.HOME) emptyList() else StockWidgetData(context).rows(page)
    }
    override fun onDestroy() { rows = emptyList() }
    override fun getCount() = if (stockWidgetHidden(context)) 0 else rows.size
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 1
    override fun getItemId(position: Int) = rows.getOrNull(position)?.id?.toLong() ?: -1L
    override fun hasStableIds() = true

    override fun getViewAt(position: Int): RemoteViews? {
        if (stockWidgetHidden(context)) return null
        val row = rows.getOrNull(position) ?: return null
        return stockWidgetRowView(context, row)
    }
}

internal fun stockWidgetRowView(context: Context, row: StockWidgetRow, allowLogo: Boolean = true): RemoteViews {
        val palette = stockWidgetPalette(context)
        val locale = context.stockLocale()
        val logo = if (allowLogo && stockWidgetAppPrefs(context).getBoolean("show_thumbnails", true)) {
            row.logoUrl?.let { stockWidgetCachedLogo(context, it) }
        } else null
        val percent = row.percent?.let {
            val formatted = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 2 }.format(it / 100)
            (if (it > 0) "+" else "") + formatted
        }
        val delta = row.change?.let { widgetMoney(it, row.currency, locale, signed = true) }
        val deltaText = when {
            delta != null && percent != null && row.currency != null -> "$delta ($percent)"
            percent != null -> percent
            else -> "—"
        }
        return RemoteViews(context.packageName, R.layout.stock_widget_row).apply {
            val baseBadge = if (palette.dark) R.drawable.stock_widget_badge_dark else R.drawable.stock_widget_badge_light
            val badge = if (logo != null && row.logoUrl?.let(::isStockLogoThumbnailUrl) == true) {
                val base = if (palette.dark) Color(0xFF332625) else Color(0xFFEADDD7)
                when (stockLogoBackdrop(logo, base)) {
                    stockLightLogoBackdrop -> R.drawable.stock_widget_logo_backdrop_light
                    stockDarkLogoBackdrop -> R.drawable.stock_widget_logo_backdrop_dark
                    else -> baseBadge
                }
            } else baseBadge
            setInt(R.id.stock_widget_ticker_tile, "setBackgroundResource", badge)
            setTextViewText(R.id.stock_widget_ticker_tile, if (logo != null) "" else row.ticker.take(3))
            setTextColor(R.id.stock_widget_ticker_tile, palette.secondary)
            if (logo != null) setImageViewBitmap(R.id.stock_widget_logo, logo)
            setViewVisibility(R.id.stock_widget_logo, if (logo != null) View.VISIBLE else View.GONE)
            setInt(R.id.stock_widget_divider, "setBackgroundColor", if (palette.dark) 0xFF3D302E.toInt() else 0xFFE0D1CB.toInt())
            setTextViewText(R.id.stock_widget_ticker, row.ticker)
            setTextViewText(R.id.stock_widget_name, row.name)
            setTextViewText(R.id.stock_widget_note, row.note)
            setTextViewText(R.id.stock_widget_value, widgetMoney(row.value, row.currency, locale))
            setTextViewText(R.id.stock_widget_change, deltaText)
            setTextColor(R.id.stock_widget_ticker, palette.primary)
            setTextColor(R.id.stock_widget_name, palette.secondary)
            setTextColor(R.id.stock_widget_note, palette.secondary)
            setTextColor(R.id.stock_widget_value, palette.primary)
            setTextColor(R.id.stock_widget_change, palette.trend(row.percent))
        }
}
