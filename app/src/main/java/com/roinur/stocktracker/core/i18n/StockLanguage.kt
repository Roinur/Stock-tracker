package com.roinur.stocktracker.core.i18n

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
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
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

internal enum class StockLanguage {
    SYSTEM, ENGLISH, SWEDISH;

    fun locale(system: Locale): Locale = when (this) {
        SYSTEM -> system
        ENGLISH -> Locale.US
        SWEDISH -> Locale.forLanguageTag("sv-SE")
    }

    fun label(locale: Locale) = when (this) {
        SYSTEM -> locale.stockText("System language", "Systemspråk")
        ENGLISH -> "English"
        SWEDISH -> "Svenska"
    }
}

private const val LANGUAGE_PREF = "stock_language"
private fun Context.stockLanguagePrefs() = getSharedPreferences("nhtagbook_prefs", Context.MODE_PRIVATE)
private fun SharedPreferences.stockLanguage() =
    StockLanguage.entries.firstOrNull { it.name == getString(LANGUAGE_PREF, null) } ?: StockLanguage.SYSTEM

internal fun Context.selectedStockLanguage() = stockLanguagePrefs().stockLanguage()
internal fun Context.stockLocale(): Locale = selectedStockLanguage().locale(resources.configuration.locales[0])

internal fun Context.setStockLanguage(language: StockLanguage) {
    stockLanguagePrefs().edit().putString(LANGUAGE_PREF, language.name).apply()
    com.example.saucetracker.widget.StockWidgetProvider.refresh(this)
}

internal fun Locale.stockText(english: String, swedish: String): String =
    if (language == "sv") swedish else english

internal val LocalStockLocale = compositionLocalOf { Locale.US }

@Composable
internal fun ProvideStockLanguage(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.stockLanguagePrefs() }
    val deviceLocale = LocalConfiguration.current.locales[0]
    var language by remember(prefs) { mutableStateOf(prefs.stockLanguage()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == LANGUAGE_PREF || key == null) language = prefs.stockLanguage()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        language = prefs.stockLanguage()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    CompositionLocalProvider(LocalStockLocale provides language.locale(deviceLocale), content = content)
}

@Composable
internal fun stockText(english: String, swedish: String): String = LocalStockLocale.current.stockText(english, swedish)

@Composable
internal fun stockCollectionLabel(label: String): String = stockText(label, when (label.trim()) {
    "Show All", "Show all" -> "Visa alla"
    "Portfolio" -> "Portfölj"
    "Watchlist" -> "Bevakningslista"
    "Funds" -> "Fonder"
    "Cash" -> "Kontanter"
    else -> label
})

@Composable
internal fun StockChartRange.localizedLabel(): String = stockText(label, when (this) {
    StockChartRange.DAY -> "Dag"
    StockChartRange.WEEK -> "Vecka"
    StockChartRange.MONTH -> "Månad"
    StockChartRange.YEAR -> "År"
    StockChartRange.ALL -> "Alla"
})

@Composable
internal fun StockDisplayCurrency.localizedLabel(forTransaction: Boolean = false): String = when (this) {
    StockDisplayCurrency.AUTO -> if (forTransaction) {
        stockText("Auto (asset currency)", "Automatisk (tillgångens valuta)")
    } else {
        stockText("Auto", "Automatisk")
    }
    else -> label
}

@Composable
internal fun StockTransactionLayoutMode.localizedLabel(): String = when (this) {
    StockTransactionLayoutMode.CARDS -> stockText("Cards", "Kort")
    StockTransactionLayoutMode.TABLE -> stockText("Table", "Tabell")
}

@Composable
internal fun ThemeMode.localizedLabel(): String = when (this) {
    ThemeMode.SYSTEM -> stockText("System", "System")
    ThemeMode.LIGHT -> stockText("Light", "Ljust")
    ThemeMode.DARK -> stockText("Dark", "Mörkt")
}

@Composable
internal fun StockTransactionType.localizedLabel(): String = when (this) {
    StockTransactionType.BUY -> stockText("Buy", "Köp")
    StockTransactionType.SELL -> stockText("Sell", "Sälj")
    StockTransactionType.DIVIDEND -> stockText("Dividend", "Utdelning")
}

@Composable
internal fun StockValuationMetric.localizedLabel(): String = when (this) {
    StockValuationMetric.TRAILING_PE -> stockText("Trailing P/E", "P/E (TTM)")
    StockValuationMetric.FORWARD_PE -> stockText("Forward P/E", "P/E (framåt)")
    StockValuationMetric.PEG -> stockText("PEG ratio", "PEG-tal")
    StockValuationMetric.PRICE_SALES -> stockText("Price / Sales", "P/S")
}

@Composable
internal fun StockValuationMetric.localizedComparisonLabel(): String = when (this) {
    StockValuationMetric.TRAILING_PE -> stockText("Trailing P/E", "P/E (TTM)")
    StockValuationMetric.FORWARD_PE -> stockText("Fwd P/E", "P/E framåt")
    StockValuationMetric.PEG -> stockText("PEG ratio", "PEG-tal")
    StockValuationMetric.PRICE_SALES -> stockText("P / Sales", "P/S")
}

@Composable
internal fun stockMarketIndexSubtitle(subtitle: String): String = stockText(subtitle, when (subtitle.trim()) {
    "United States" -> "USA"
    "US Tech" -> "USA Tech"
    "US Industrials" -> "USA Industri"
    "FX Rate" -> "Valutakurs"
    "Germany" -> "Tyskland"
    "United Kingdom" -> "Storbritannien"
    "South Korea" -> "Sydkorea"
    "Europe" -> "Europa"
    "Commodity" -> "Råvara"
    "Crypto" -> "Krypto"
    else -> subtitle
})

@Composable
internal fun stockSortFieldLocalizedLabel(field: EntrySortField?): String = when (field) {
    EntrySortField.UPLOAD -> stockText("Return", "Avkastning")
    EntrySortField.PAGES -> stockText("Position value", "Innehavsvärde")
    EntrySortField.TITLE -> stockText("Name (A-Z)", "Namn (A-Ö)")
    EntrySortField.RATING -> stockText("Rating", "Betyg")
    EntrySortField.ADDED -> stockText("Recently added", "Senast tillagd")
    EntrySortField.CODE -> stockText("Ticker", "Ticker")
    EntrySortField.READ -> stockText("Collection", "Samling")
    null -> stockText("Default", "Standard")
}
