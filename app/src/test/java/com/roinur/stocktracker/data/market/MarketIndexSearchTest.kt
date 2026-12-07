package com.roinur.stocktracker.data.market

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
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
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.desktopbridge.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MarketIndexSearchTest {
    @Test fun recognizesYenAndSwedishKronaInEitherOrder() {
        assertEquals("JPYSEK=X", marketFxSymbol("yen to sek"))
        assertEquals("SEKJPY=X", marketFxSymbol("Swedish krona / Japanese yen"))
        assertEquals("JPYSEK=X", marketFxSymbol("JPY till krona"))
        assertNull(marketFxSymbol("not a rate"))
    }

    @Test fun retainsSavedSearchResultsWithoutAddingThemToDefaults() {
        val symbols = listOf("^KS11", "JPYSEK=X", "^GSPC")
        val specs = MarketIndexCatalog.resolveSelectedSpecs(symbols)
        assertEquals(symbols, specs.map { it.symbol })
        assertEquals("KOSPI", specs.first().shortName)
        assertFalse(MarketIndexCatalog.DEFAULT_INDICES.any { it.symbol == "^KS11" })
    }
}
