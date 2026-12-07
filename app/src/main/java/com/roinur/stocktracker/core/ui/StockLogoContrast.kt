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

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal val stockLightLogoBackdrop = Color(0xFFF4F1EF)
internal val stockDarkLogoBackdrop = Color(0xFF211E1C)

internal fun stockLogoBackdrop(bitmap: Bitmap, current: Color): Color {
    val columns = minOf(bitmap.width, 64)
    val rows = minOf(bitmap.height, 64)
    val luminances = buildList {
        for (row in 0 until rows) for (column in 0 until columns) {
            val pixel = Color(bitmap.getPixel(
                ((column + 0.5f) * bitmap.width / columns).toInt(),
                ((row + 0.5f) * bitmap.height / rows).toInt(),
            ))
            if (pixel.alpha >= 0.75f) add(pixel.luminance())
        }
    }
    val backdrops = listOf(current, stockLightLogoBackdrop, stockDarkLogoBackdrop)
    return backdrops[preferredLogoBackdrop(luminances, backdrops.map { it.luminance() })]
}

internal fun preferredLogoBackdrop(ink: List<Float>, backdrops: List<Float>): Int {
    if (ink.isEmpty()) return 0
    fun contrasts(base: Float): List<Float> = ink.map { pixel ->
        (maxOf(pixel, base) + 0.05f) / (minOf(pixel, base) + 0.05f)
    }
    fun score(values: List<Float>): Double {
        // Score the weakest tenth separately so a bright icon cannot hide low-contrast lettering.
        val tail = values.sorted().take((values.size / 10).coerceAtLeast(1))
        return 0.8 * tail.average() + 0.2 * values.map { it.coerceAtMost(4.5f) }.average()
    }
    val current = contrasts(backdrops.first())
    if (current.count { it < 3f } * 10 <= current.size) return 0
    val scores = listOf(score(current)) + backdrops.drop(1).map { score(contrasts(it)) }
    val best = scores.indices.maxBy { scores[it] }
    return if (scores[best] >= scores.first() + 0.15) best else 0
}
