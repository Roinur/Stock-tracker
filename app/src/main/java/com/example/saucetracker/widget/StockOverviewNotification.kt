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

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.ZonedDateTime

internal object StockOverviewNotification {
    private const val CHANNEL = "stock_overview"
    private const val ID = 73102
    private const val PREF = "overview_notification"

    fun optedIn(context: Context) = context.stockWidgetPreferences().getBoolean(PREF, false)

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE &&
            (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }

    fun enabled(context: Context) = optedIn(context) && allowed(context)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.stockWidgetPreferences().edit().putBoolean(PREF, enabled).apply()
        if (enabled) {
            StockWidgetRefreshWorker.schedule(context)
            StockWidgetFxWorker.request(context)
        } else {
            cancel(context)
            if (!StockWidgetProvider.hasWidgets(context)) StockWidgetRefreshWorker.cancel(context)
        }
        StockWidgetProvider.refresh(context)
    }

    @Synchronized
    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(ID)
    }

    fun update(context: Context) {
        if (!enabled(context) || stockWidgetHidden(context)) {
            cancel(context)
            return
        }
        val now = ZonedDateTime.now()
        val locale = context.stockLocale()
        fun tr(english: String, swedish: String) = locale.stockText(english, swedish)
        val data = StockWidgetData(context)
        val day = data.todaySummary(now)
        val (extended, count) = data.sessionSummary()
        val today = day.savings?.let { widgetMoney(it, day.currency, locale, signed = true) }
        val extendedText = extended?.let {
            val amount = widgetMoney(it.change, it.currency, locale, signed = true)
            "${tr("Extended hours", "Utanför ordinarie handel")}: $amount (${it.covered}/$count)"
        }
        val headline = today?.let { "${tr("Savings today", "Sparandet idag")}: $it" }
            ?: extendedText ?: tr("No recent market data", "Inga aktuella marknadsdata")
        val details = buildList {
            add(headline)
            if (today != null) {
                add("${tr("Portfolio", "Portfölj")}: ${widgetMoney(day.portfolio, day.currency, locale, signed = true)}")
                add("${tr("Funds", "Fonder")}: ${widgetMoney(day.funds, day.currency, locale, signed = true)}")
                if (day.covered != day.count) add("${day.covered}/${day.count} ${tr("holdings with today's data", "innehav med dagens data")}")
                extendedText?.let { add(it) }
            }
        }.joinToString("\n")
        val manager = context.getSystemService(NotificationManager::class.java)
        val launch = PendingIntent.getActivity(context, ID, Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        synchronized(this) {
            if (!enabled(context) || stockWidgetHidden(context)) return
            manager.createNotificationChannel(NotificationChannel(CHANNEL, tr("Portfolio overview", "Portföljöversikt"), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false); lockscreenVisibility = Notification.VISIBILITY_SECRET })
            manager.notify(ID, Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notifications_24)
                .setContentTitle(widgetGreeting(now, locale))
                .setContentText(headline)
                .setStyle(Notification.BigTextStyle().bigText(details))
                .setContentIntent(launch)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setLocalOnly(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .build())
        }
    }
}
