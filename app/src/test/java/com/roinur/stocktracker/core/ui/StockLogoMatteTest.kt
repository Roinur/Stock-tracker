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

import org.junit.Assert.*
import org.junit.Test

class StockLogoMatteTest {
    @Test fun appUsesTransparentAlphabetOriginalWithoutRewritingOtherSources() {
        assertTrue(appStockLogoUrl("https://cdn.tickerlogos.com/abc.xyz").contains("GOOG_BIG-"))
        for (url in listOf("https://cdn.tickerlogos.com/nvidia.com", "content://photos/abc.xyz")) {
            assertEquals(url, appStockLogoUrl(url))
        }
    }

    @Test fun removesOutsideWhiteButKeepsWhiteInsideTheMark() {
        val white = -1
        val ink = 0xFFDE222C.toInt()
        val pixels = intArrayOf(
            white, white, white, white, white,
            white, ink, ink, ink, white,
            white, ink, white, ink, white,
            white, ink, ink, ink, white,
            white, white, white, white, white,
        )
        assertTrue(removeWhiteLogoMatte(pixels, 5, 5))
        assertEquals(0, pixels[0])
        assertEquals(ink, pixels[6])
        assertEquals(white, pixels[12])
    }

    @Test fun transparentArtworkIsNotEdited() {
        val pixels = intArrayOf(0, -1, 0, -1, 0xFF000000.toInt(), -1, 0, -1, 0)
        val before = pixels.copyOf()
        assertFalse(removeWhiteLogoMatte(pixels, 3, 3))
        assertArrayEquals(before, pixels)
    }
}
