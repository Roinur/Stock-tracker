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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import java.net.URI

private const val ALPHABET_WORDMARK = "https://companieslogo.com/img/orig/GOOG_BIG-63cbd9c6.png?t=1760142758"

internal fun appStockLogoUrl(url: String): String {
    val source = runCatching { URI(url) }.getOrNull() ?: return url
    return if (source.host.equals("cdn.tickerlogos.com", ignoreCase = true) &&
        source.path?.trim('/')?.equals("abc.xyz", ignoreCase = true) == true
    ) ALPHABET_WORDMARK else url
}

private var alphabetWordmarkBitmap: Bitmap? = null

@Synchronized
internal fun bundledAlphabetWordmark(context: Context, effectiveUrl: String): Bitmap? {
    if (effectiveUrl.substringBefore('?') != ALPHABET_WORDMARK.substringBefore('?')) return null
    alphabetWordmarkBitmap?.let { return it }
    val vector = context.getDrawable(R.drawable.ic_stock_google_wordmark) ?: return null
    val bitmap = Bitmap.createBitmap(512, 168, Bitmap.Config.ARGB_8888)
    vector.setBounds(61, 20, 451, 148)
    vector.draw(Canvas(bitmap))
    alphabetWordmarkBitmap = bitmap
    return bitmap
}

internal fun stockLogoForApp(source: Bitmap): Bitmap {
    val edge = maxOf(source.width, source.height)
    val bitmap = if (edge <= 768) source else Bitmap.createScaledBitmap(
        source, (source.width * 768L / edge).toInt().coerceAtLeast(1),
        (source.height * 768L / edge).toInt().coerceAtLeast(1), true,
    )
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    if (!removeWhiteLogoMatte(pixels, bitmap.width, bitmap.height)) return source
    return Bitmap.createBitmap(pixels, bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
}

internal fun removeWhiteLogoMatte(pixels: IntArray, width: Int, height: Int): Boolean {
    fun opaque(color: Int) = color ushr 24 >= 128
    fun white(color: Int) = opaque(color) && (color shr 16 and 255) >= 245 &&
        (color shr 8 and 255) >= 245 && (color and 255) >= 245
    var left = width
    var right = -1
    var top = height
    var bottom = -1
    var hasInk = false
    for (i in pixels.indices) {
        val color = pixels[i]
        if (!opaque(color)) continue
        left = minOf(left, i % width)
        right = maxOf(right, i % width)
        top = minOf(top, i / width)
        bottom = maxOf(bottom, i / width)
        if (!white(color)) hasInk = true
    }
    if (!hasInk || right - left < 2 || bottom - top < 2) return false
    if (!listOf(top * width + left, top * width + right, bottom * width + left, bottom * width + right)
            .all { white(pixels[it]) }) return false

    // Remove only the matte connected to the outside, not isolated white features of the mark.
    val queue = IntArray(pixels.size)
    var head = 0
    var tail = 0
    fun enqueue(i: Int) {
        if (!white(pixels[i])) return
        pixels[i] = 0
        queue[tail++] = i
    }
    for (x in left..right) {
        enqueue(top * width + x)
        enqueue(bottom * width + x)
    }
    for (y in top..bottom) {
        enqueue(y * width + left)
        enqueue(y * width + right)
    }
    while (head < tail) {
        val i = queue[head++]
        val x = i % width
        val y = i / width
        if (x > left) enqueue(i - 1)
        if (x < right) enqueue(i + 1)
        if (y > top) enqueue(i - width)
        if (y < bottom) enqueue(i + width)
    }
    return tail > 0
}
