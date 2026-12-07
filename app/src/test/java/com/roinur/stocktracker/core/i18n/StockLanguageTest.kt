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

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class StockLanguageTest {
    @Test fun explicitLanguageOverridesDeviceLanguage() {
        val device = Locale.forLanguageTag("sv-SE")
        assertEquals(Locale.US, StockLanguage.ENGLISH.locale(device))
        assertEquals("sv-SE", StockLanguage.SWEDISH.locale(Locale.US).toLanguageTag())
        assertEquals(device, StockLanguage.SYSTEM.locale(device))
    }

    @Test fun widgetAndSharedCopyUseTheEffectiveLanguage() {
        val swedish = StockLanguage.SWEDISH.locale(Locale.US)
        assertEquals("Portfölj", StockWidgetPage.PORTFOLIO.localizedTitle(swedish))
        assertEquals("Widget", swedish.stockText("Home widget", "Widget"))
        assertEquals("Watchlist", StockWidgetPage.WATCHLIST.localizedTitle(Locale.US))
    }
}
