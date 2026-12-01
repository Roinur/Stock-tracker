package com.example.saucetracker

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
