package com.roinur.stocktracker.data.backup

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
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
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.util.Locale

data class StockCustomImageCollectionResult(
    val images: Map<Int, StockBackupCustomImage>,
    val skippedHoldingIds: List<Int> = emptyList(),
)

/**
 * Android Context/Uri bridge for collecting and restoring holding custom images
 * during native Stock Tracker backup export/import.
 */
object StockBackupImageBridge {
    private const val CUSTOM_IMAGES_DIR_NAME = "stock_custom_images"

    fun customImagesDirectory(context: Context): File {
        return File(context.applicationContext.filesDir, CUSTOM_IMAGES_DIR_NAME)
    }

    /**
     * Reads bounded raster image bytes for holdings with local custom thumbnails
     * (content:// URIs or app-private file:// URIs). Remote http(s) URLs are left
     * in [StockHolding.customThumbnailUrl] and not downloaded here.
     */
    fun collectCustomImages(
        context: Context,
        holdings: List<StockHolding>,
    ): StockCustomImageCollectionResult {
        val appContext = context.applicationContext
        val collected = LinkedHashMap<Int, StockBackupCustomImage>()
        val skipped = mutableListOf<Int>()
        var totalBytes = 0L

        holdings.sortedBy { it.id }.forEach { holding ->
            val rawUrl = holding.customThumbnailUrl.trim()
            if (holding.id <= 0 || rawUrl.isEmpty()) return@forEach
            if (StockBackupPreferencesPolicy.isPortableThumbnailUrl(rawUrl)) return@forEach

            if (collected.size >= StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT) {
                skipped += holding.id
                return@forEach
            }

            val stream = openSafeLocalImageStream(appContext, rawUrl)
            if (stream == null) {
                skipped += holding.id
                return@forEach
            }

            val remainingBudget = StockBackupFormat.MAX_TOTAL_IMAGE_BYTES - totalBytes
            if (remainingBudget <= 0L) {
                runCatching { stream.close() }
                skipped += holding.id
                return@forEach
            }

            val maxForEntry = minOf(StockBackupFormat.MAX_SINGLE_IMAGE_BYTES.toLong(), remainingBudget).toInt()
            val image = runCatching {
                stream.use { input ->
                    StockBackupCustomImageStorage.readBoundedImage(
                        input = input,
                        holdingId = holding.id,
                        maxBytes = maxForEntry,
                    )
                }
            }.getOrNull()

            if (image != null) {
                collected[holding.id] = image
                totalBytes += image.byteSize.toLong()
            } else {
                skipped += holding.id
            }
        }

        return StockCustomImageCollectionResult(
            images = collected,
            skippedHoldingIds = skipped,
        )
    }

    /**
     * Restores verified custom image bytes into app-private storage and returns a map of
     * holdingId -> file:// URI string ready to apply via
     * [StockBackupCustomImageStorage.applyRestoredImageUriStrings].
     */
    fun restoreImagesForApp(
        context: Context,
        images: Map<Int, StockBackupCustomImage>,
        cleanUnused: Boolean = true,
    ): Map<Int, String> {
        val dir = customImagesDirectory(context)
        val restoredFiles = StockBackupCustomImageStorage.restoreImagesToDirectory(
            images = images,
            targetDirectory = dir,
            cleanUnused = cleanUnused,
        )
        return restoredFiles.mapValues { (_, file) -> Uri.fromFile(file).toString() }
    }

    private fun openSafeLocalImageStream(appContext: Context, rawUrl: String): InputStream? {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
        return when (uri.scheme?.lowercase(Locale.US)) {
            "content" -> runCatching { appContext.contentResolver.openInputStream(uri) }.getOrNull()
            "file" -> {
                val path = uri.path?.takeIf { it.isNotBlank() } ?: return null
                val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
                if (!file.isFile || !isInsideAppPrivateStorage(appContext, file)) return null
                runCatching { file.inputStream() }.getOrNull()
            }
            else -> null
        }
    }

    private fun isInsideAppPrivateStorage(appContext: Context, canonicalFile: File): Boolean {
        val allowedRoots = listOfNotNull(
            runCatching { appContext.filesDir.canonicalFile }.getOrNull(),
            runCatching { appContext.cacheDir.canonicalFile }.getOrNull(),
        )
        val filePath = canonicalFile.path
        return allowedRoots.any { root ->
            val rootPath = root.path
            filePath == rootPath || filePath.startsWith(rootPath + File.separator)
        }
    }
}
