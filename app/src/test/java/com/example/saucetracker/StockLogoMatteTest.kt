package com.example.saucetracker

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
