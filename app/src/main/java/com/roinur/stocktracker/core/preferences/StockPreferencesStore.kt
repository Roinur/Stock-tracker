package com.roinur.stocktracker.core.preferences

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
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

import org.json.JSONArray
import java.time.format.DateTimeFormatter

internal const val APP_TITLE = "Stock Tracker"
internal const val EXPORT_PREFIX = "StockTracker backup Date"
internal const val PREFS_NAME = "nhtagbook_prefs"
internal const val KEY_THEME_MODE = "theme_mode"
internal const val KEY_STOCK_EXTRA_DARK = "stock_extra_dark"
internal const val KEY_ACCENT_MODE = "accent_mode"
internal const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
internal const val KEY_APP_LOCK_BIOMETRIC_ENABLED = "app_lock_biometric_enabled"
internal const val KEY_APP_LOCK_PIN_HASH = "app_lock_pin_hash"
internal const val KEY_APP_LOCK_PIN_SALT = "app_lock_pin_salt"
internal const val KEY_APP_LOCK_GRACE_UNTIL = "app_lock_grace_until"
internal const val KEY_SHOW_THUMBNAILS = "show_thumbnails"
internal const val KEY_PURE_GALLERY_MODE = "pure_gallery_mode"
internal const val KEY_GALLERY_COLUMNS = "gallery_columns"
internal const val KEY_ENTRY_PIN_PRIORITY = "entry_pin_priority"
internal const val KEY_HOME_SECTION_ORDER = "home_section_order"
internal const val KEY_STOCK_HOLDINGS_SECTION_ORDER = "stock_holdings_section_order"
internal const val KEY_DEFAULT_ENTRY_SORT_FIELD = "default_entry_sort_field"
internal const val KEY_DEFAULT_ENTRY_SORT_DIRECTION = "default_entry_sort_direction"
internal const val KEY_DEFAULT_TAG_SORT_FIELD = "default_tag_sort_field"
internal const val KEY_DEFAULT_TAG_SORT_DIRECTION = "default_tag_sort_direction"
internal const val KEY_STOCK_DISPLAY_CURRENCY = "stock_display_currency"
internal const val KEY_STOCK_TRANSACTION_CURRENCY = "stock_transaction_currency"
internal const val KEY_STOCK_TRANSACTION_LAYOUT_MODE = "stock_transaction_layout_mode"
internal const val KEY_STOCK_TAG_BREAKDOWN_MODE = "stock_tag_breakdown_mode"
internal const val KEY_STOCK_COLLECTION_CYCLE_ORDER = "stock_collection_cycle_order"
internal const val KEY_STOCK_ACTIVE_COLLECTION = "stock_active_collection"
internal const val KEY_STOCK_CUSTOM_COLLECTIONS = "stock_custom_collections"
internal const val KEY_STOCK_CHART_RANGE = "stock_chart_range"
internal const val KEY_STOCK_OVERVIEW_PERCENT_MODE = "stock_overview_percent_mode"
internal const val KEY_STOCK_ENTRY_SORT_RANGE = "stock_entry_sort_range"
internal const val KEY_AUTO_BACKUP_TREE_URI = "auto_backup_tree_uri"
internal const val KEY_LAST_AUTO_BACKUP_EPOCH_MS = "last_auto_backup_epoch_ms"
internal const val KEY_DESKTOP_BRIDGE_ENABLED = "desktop_bridge_enabled"
internal const val KEY_DESKTOP_BRIDGE_PORT = "desktop_bridge_port"
internal const val KEY_INCOGNITO_MODE_ENABLED = "incognito_mode_enabled"
internal const val PROCEDURAL_BACKUP_FILENAME = "stocktracker_backup.csv"
internal const val PROCEDURAL_BACKUP_ARCHIVE_FILENAME = "stocktracker_backup.stbackup.zip"
internal const val DESKTOP_BRIDGE_DEFAULT_PORT = 17366
const val EXTRA_BROWSER_IMPORT_INPUT = "extra_browser_import_input"

internal val EXPORT_FILENAME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")

internal val STOCK_BACKUP_BOOLEAN_PREFERENCES = setOf(
    KEY_SHOW_THUMBNAILS,
    KEY_PURE_GALLERY_MODE,
    KEY_ENTRY_PIN_PRIORITY,
    KEY_STOCK_EXTRA_DARK,
    KEY_STOCK_OVERVIEW_PERCENT_MODE,
)

enum class TagSortField {
    COUNT,
    NAME,
    TYPE
}

internal val STOCK_BACKUP_STRING_PREFERENCES = setOf(
    KEY_THEME_MODE,
    KEY_ACCENT_MODE,
    KEY_STOCK_DISPLAY_CURRENCY,
    KEY_STOCK_TRANSACTION_CURRENCY,
    KEY_STOCK_TRANSACTION_LAYOUT_MODE,
    KEY_STOCK_COLLECTION_CYCLE_ORDER,
    KEY_STOCK_ACTIVE_COLLECTION,
    KEY_STOCK_CUSTOM_COLLECTIONS,
    KEY_STOCK_CHART_RANGE,
    KEY_STOCK_ENTRY_SORT_RANGE,
    KEY_HOME_SECTION_ORDER,
    KEY_STOCK_HOLDINGS_SECTION_ORDER,
    KEY_DEFAULT_ENTRY_SORT_FIELD,
    KEY_DEFAULT_ENTRY_SORT_DIRECTION,
    KEY_DEFAULT_TAG_SORT_FIELD,
    KEY_DEFAULT_TAG_SORT_DIRECTION,
)

internal fun decodeStringListPref(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index, "").trim()
                if (value.isNotBlank()) add(value)
            }
        }
    }.getOrElse {
        raw.split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }
}

internal fun encodeStringListPref(values: List<String>): String {
    val array = JSONArray()
    values.forEach { value ->
        val trimmed = value.trim()
        if (trimmed.isNotBlank()) array.put(trimmed)
    }
    return array.toString()
}
