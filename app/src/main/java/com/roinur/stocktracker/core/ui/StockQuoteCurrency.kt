package com.roinur.stocktracker.core.ui

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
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
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private const val QUOTE_CURRENCY_PREF = "stock_quote_native_currency"
private fun Context.quoteCurrencyPreferences() = getSharedPreferences("nhtagbook_prefs", Context.MODE_PRIVATE)

internal val LocalStockNativeQuoteCurrency = compositionLocalOf { false }

internal fun Context.setStockNativeQuoteCurrency(enabled: Boolean) {
    quoteCurrencyPreferences().edit().putBoolean(QUOTE_CURRENCY_PREF, enabled).apply()
}

@Composable
internal fun ProvideStockQuoteCurrency(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.quoteCurrencyPreferences() }
    var native by remember(prefs) { mutableStateOf(prefs.getBoolean(QUOTE_CURRENCY_PREF, false)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == QUOTE_CURRENCY_PREF || key == null) native = prefs.getBoolean(QUOTE_CURRENCY_PREF, false)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        native = prefs.getBoolean(QUOTE_CURRENCY_PREF, false)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    CompositionLocalProvider(LocalStockNativeQuoteCurrency provides native, content = content)
}
