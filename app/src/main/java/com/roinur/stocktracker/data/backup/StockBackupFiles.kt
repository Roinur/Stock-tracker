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
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal class StockBackupFiles(private val context: Context, private val store: StockLocalStore) {
    private val recoveryFile = File(context.noBackupFilesDir, "stock-portfolio-before-restore.zip")

    fun hasRecoveryCopy(): Boolean = recoveryFile.isFile

    fun export(
        uri: Uri,
        holdings: List<StockHolding>,
        transactions: List<StockTransaction>,
        preferences: Map<String, String>,
        allowSkippedImages: Boolean = false
    ) {
        val backup = capture(holdings, transactions, preferences, allowSkippedImages = allowSkippedImages)
        withVerifiedArchive(backup) { staged ->
            val output = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: context.contentResolver.openOutputStream(uri, "w")
                ?: error("Could not open the selected file for writing.")
            staged.inputStream().use { input -> output.use { input.copyTo(it) } }
        }
    }

    fun read(uri: Uri?): StockPortfolioBackup {
        val input = if (uri == null) recoveryFile.inputStream()
            else context.contentResolver.openInputStream(uri)
                ?: error("Could not open the selected backup.")
        return input.buffered().use { StockBackupArchive.readStream(it).backup }.also { backup ->
            backup.customImages.values.forEach { image ->
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(image.bytes, 0, image.byteSize, bounds)
                check(bounds.outWidth > 0 && bounds.outHeight > 0) { "A custom image could not be decoded." }
            }
        }
    }

    fun saveRecoveryCopy(
        holdings: List<StockHolding>,
        transactions: List<StockTransaction>,
        preferences: Map<String, String>
    ) {
        val backup = capture(holdings, transactions, preferences)
        withVerifiedArchive(backup) { staged ->
            Files.move(
                staged.toPath(), recoveryFile.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    private fun withVerifiedArchive(backup: StockPortfolioBackup, useArchive: (File) -> Unit) {
        val staged = File.createTempFile("stock-backup-", ".zip", context.noBackupFilesDir)
        try {
            staged.outputStream().use { output ->
                StockBackupArchive.writeZip(backup, output)
                output.fd.sync()
            }
            staged.inputStream().buffered().use { StockBackupArchive.readZip(it) }
            useArchive(staged)
        } finally {
            staged.delete()
        }
    }

    fun restoreImages(backup: StockPortfolioBackup): List<StockHolding> {
        val urls = StockBackupImageBridge.restoreImagesForApp(context, backup.customImages, cleanUnused = false)
        return StockBackupCustomImageStorage.applyRestoredImageUriStrings(backup.holdings, urls)
    }

    private fun capture(
        holdings: List<StockHolding>,
        transactions: List<StockTransaction>,
        preferences: Map<String, String>,
        allowSkippedImages: Boolean = false
    ): StockPortfolioBackup {
        val collection = StockBackupImageBridge.collectCustomImages(context, holdings)
        if (!allowSkippedImages) {
            check(collection.skippedHoldingIds.isEmpty()) {
                val names = holdings.filter { it.id in collection.skippedHoldingIds }.take(3)
                    .joinToString { it.companyName.ifBlank { it.symbol } }
                "Could not include custom images for $names. Check file access and image size."
            }
        }
        return StockPortfolioBackup.create(
            holdings = holdings,
            transactions = transactions,
            nextHoldingId = store.nextHoldingId(holdings),
            nextTransactionId = store.nextTransactionId(transactions),
            portablePreferences = preferences,
            customImages = collection.images
        )
    }
}

internal fun stockBackupImageFile(context: Context, uri: Uri): File? {
    if (uri.scheme != "file") return null
    val path = uri.path ?: return null
    val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
    val imageDirectory = StockBackupImageBridge.customImagesDirectory(context).canonicalFile
    return file.takeIf { it.parentFile == imageDirectory && it.isFile }
}
