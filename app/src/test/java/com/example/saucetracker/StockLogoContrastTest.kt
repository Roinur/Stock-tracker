package com.example.saucetracker

import org.junit.Assert.assertEquals
import org.junit.Test

class StockLogoContrastTest {
    @Test fun weakDarkWordmarkIsNotHiddenByMajorityBrightArtwork() {
        val blackAndGreen = List(16) { 0.005f } + List(84) { 0.38f }
        assertEquals(1, preferredLogoBackdrop(blackAndGreen, listOf(0.022f, 0.88f, 0.015f)))
    }

    @Test fun weakLightWordmarkIsNotHiddenByMajorityDarkArtwork() {
        val whiteAndBlue = List(16) { 0.98f } + List(84) { 0.17f }
        assertEquals(2, preferredLogoBackdrop(whiteAndBlue, listOf(0.91f, 0.88f, 0.015f)))
    }

    @Test fun healthyContrastAndTransparentImagesKeepOriginalBackdrop() {
        val candidates = listOf(0.032f, 0.88f, 0.015f)
        assertEquals(0, preferredLogoBackdrop(List(100) { 0.91f }, candidates))
        assertEquals(0, preferredLogoBackdrop(emptyList(), candidates))
    }
}
