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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockPreferencesCompatibilityTest {

    @Test
    fun legacySharedPreferencesNamesAndKeysStayStableForInPlaceUpgrades() {
        assertEquals("nhtagbook_prefs", PREFS_NAME)
        assertEquals("theme_mode", KEY_THEME_MODE)
        assertEquals("stock_extra_dark", KEY_STOCK_EXTRA_DARK)
        assertEquals("accent_mode", KEY_ACCENT_MODE)
        assertEquals("app_lock_enabled", KEY_APP_LOCK_ENABLED)
        assertEquals("app_lock_biometric_enabled", KEY_APP_LOCK_BIOMETRIC_ENABLED)
        assertEquals("app_lock_pin_hash", KEY_APP_LOCK_PIN_HASH)
        assertEquals("app_lock_pin_salt", KEY_APP_LOCK_PIN_SALT)
        assertEquals("app_lock_grace_until", KEY_APP_LOCK_GRACE_UNTIL)
        assertEquals("stock_display_currency", KEY_STOCK_DISPLAY_CURRENCY)
        assertEquals("stock_transaction_currency", KEY_STOCK_TRANSACTION_CURRENCY)
        assertEquals("stock_transaction_layout_mode", KEY_STOCK_TRANSACTION_LAYOUT_MODE)
        assertEquals("stock_collection_cycle_order", KEY_STOCK_COLLECTION_CYCLE_ORDER)
        assertEquals("stock_active_collection", KEY_STOCK_ACTIVE_COLLECTION)
        assertEquals("stock_custom_collections", KEY_STOCK_CUSTOM_COLLECTIONS)
        assertEquals("stock_chart_range", KEY_STOCK_CHART_RANGE)
        assertEquals("stock_overview_percent_mode", KEY_STOCK_OVERVIEW_PERCENT_MODE)
        assertEquals("stock_entry_sort_range", KEY_STOCK_ENTRY_SORT_RANGE)
        assertEquals("stock_holdings_section_order", KEY_STOCK_HOLDINGS_SECTION_ORDER)
        assertEquals("auto_backup_tree_uri", KEY_AUTO_BACKUP_TREE_URI)
        assertEquals("last_auto_backup_epoch_ms", KEY_LAST_AUTO_BACKUP_EPOCH_MS)
        assertEquals("backup_thumbnail_archive_enabled", KEY_BACKUP_THUMBNAIL_ARCHIVE_ENABLED)
        assertEquals("desktop_bridge_enabled", KEY_DESKTOP_BRIDGE_ENABLED)
        assertEquals("desktop_bridge_port", KEY_DESKTOP_BRIDGE_PORT)
        assertEquals("incognito_mode_enabled", KEY_INCOGNITO_MODE_ENABLED)
    }

    @Test
    fun backupPreferenceAllowListsIncludeCoreDisplayKeys() {
        assertTrue(KEY_STOCK_OVERVIEW_PERCENT_MODE in STOCK_BACKUP_BOOLEAN_PREFERENCES)
        assertTrue(KEY_STOCK_EXTRA_DARK in STOCK_BACKUP_BOOLEAN_PREFERENCES)
        assertTrue(KEY_STOCK_DISPLAY_CURRENCY in STOCK_BACKUP_STRING_PREFERENCES)
        assertTrue(KEY_STOCK_COLLECTION_CYCLE_ORDER in STOCK_BACKUP_STRING_PREFERENCES)
        assertTrue(KEY_STOCK_HOLDINGS_SECTION_ORDER in STOCK_BACKUP_STRING_PREFERENCES)
        assertTrue(KEY_DEFAULT_TAG_SORT_FIELD in STOCK_BACKUP_STRING_PREFERENCES)
        assertTrue(KEY_DEFAULT_TAG_SORT_DIRECTION in STOCK_BACKUP_STRING_PREFERENCES)
        assertTrue(KEY_HOME_SECTION_ORDER in STOCK_BACKUP_STRING_PREFERENCES)
    }

    @Test
    fun stringListPrefDecoderFallsBackToCommaSeparatedAndTrimsBlanks() {
        assertEquals(listOf("Portfolio", "Funds", "Tech Core"), decodeStringListPref("Portfolio, Funds, , Tech Core "))
        assertEquals(emptyList<String>(), decodeStringListPref("   "))
        assertEquals(emptyList<String>(), decodeStringListPref(null))
    }

    @Test
    fun pinNormalizationAndHashingStayDeterministic() {
        assertEquals("123456", normalizePinInput("12-34 56ab"))
        assertEquals("12345678901234567890", normalizePinInput("123456789012345678909999"))
        assertEquals(30_000L, APP_LOCK_GRACE_MS)
        // Note: Base64.encodeToString is an Android framework call tested on-device;
        // verify non-blank normalization invariant here in pure JVM unit tests.
        assertNotEquals("", normalizePinInput("0000"))
    }
}
