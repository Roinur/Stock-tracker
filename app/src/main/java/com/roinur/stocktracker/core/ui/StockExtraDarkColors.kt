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

// Extra-dark AMOLED color palette.

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

internal val EXTRA_DARK_BACKGROUND = Color(0xFF0B0A12)

/** Book Tracker's opt-in dark surfaces; wallpaper/custom accents stay intact. */
internal fun applyExtraDarkMode(
    baseScheme: ColorScheme,
    isDark: Boolean,
    enabled: Boolean
): ColorScheme = if (isDark && enabled) baseScheme.copy(
    background = EXTRA_DARK_BACKGROUND,
    onBackground = Color(0xFFE5E1EF),
    surface = Color(0xFF14121E),
    onSurface = Color(0xFFE5E1EF),
    onSurfaceVariant = Color(0xFFB9B3CC),
    surfaceVariant = Color(0xFF201D2C),
    surfaceContainerLowest = Color(0xFF09080F),
    surfaceContainerLow = Color(0xFF11101A),
    surfaceContainer = Color(0xFF181620),
    surfaceContainerHigh = Color(0xFF211E2B),
    surfaceContainerHighest = Color(0xFF2A2735),
    outline = Color(0xFF716A83),
    outlineVariant = Color(0xFF302B40)
) else baseScheme
