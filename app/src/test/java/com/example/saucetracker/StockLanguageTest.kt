package com.example.saucetracker

import com.example.saucetracker.widget.StockWidgetPage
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
