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
