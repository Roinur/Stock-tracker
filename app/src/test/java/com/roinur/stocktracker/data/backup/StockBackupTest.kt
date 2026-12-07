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

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StockBackupTest {

    // Minimal valid 1x1 PNG header + bytes for testing raster validation
    private val samplePngBytes = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x02, 0x00, 0x00, 0x00, 0x90.toByte(), 0x77, 0x53,
        0xDE.toByte()
    )

    // Minimal JPEG SOI + APP0 prefix
    private val sampleJpegBytes = byteArrayOf(
        0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
        0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
    )

    private fun samplePortfolio(): StockPortfolioBackup {
        val stockHolding = StockHolding(
            id = 4,
            symbol = "AAPL.US",
            shares = 12.5,
            buyPrice = 171.25,
            collectionName = "Portfolio",
            companyName = "Apple Inc.",
            sourceName = "Avanza ISK",
            notes = "Core holding\nKeep long term",
            customThumbnailUrl = "content://com.android.providers.media.documents/document/image%3A99",
            cashInterestRatePercent = 0.0,
            cashInterestCadence = CashInterestCadence.YEARLY,
            cashInterestCompound = true,
            rating = 5,
            pinned = true,
            addedAt = "2024-02-14 09:30:00",
        )
        val watchlistHolding = StockHolding(
            id = 9,
            symbol = "MSFT.US",
            shares = 0.0,
            buyPrice = 0.0,
            collectionName = "Watchlist",
            companyName = "Microsoft Corporation",
            sourceName = "",
            notes = "Watching entry",
            customThumbnailUrl = "https://cdn.tickerlogos.com/microsoft.com",
            cashInterestRatePercent = 0.0,
            cashInterestCadence = CashInterestCadence.YEARLY,
            cashInterestCompound = true,
            rating = 3,
            pinned = false,
            addedAt = "2024-05-01 18:10:00",
        )
        val cashHolding = StockHolding(
            id = 15,
            symbol = "CASH.SEK.15",
            shares = 75_000.0,
            buyPrice = 1.0,
            collectionName = "Cash",
            companyName = "Buffer Account",
            sourceName = "SBAB",
            notes = "Emergency savings",
            customThumbnailUrl = "",
            cashInterestRatePercent = 3.65,
            cashInterestCadence = CashInterestCadence.MONTHLY,
            cashInterestCompound = false,
            rating = 0,
            pinned = true,
            addedAt = "2024-03-01 00:00:00",
        )
        val legacyFundHolding = StockHolding(
            id = 21,
            symbol = "SE0000740698",
            shares = 40.0,
            buyPrice = 398.4,
            collectionName = "Funds",
            companyName = "Länsförsäkringar Global Index",
            sourceName = "LF",
            notes = "Legacy holding without explicit transactions",
            customThumbnailUrl = "",
            cashInterestRatePercent = 0.0,
            cashInterestCadence = CashInterestCadence.YEARLY,
            cashInterestCompound = true,
            rating = 4,
            pinned = false,
            addedAt = "2023-11-20 07:45:00",
        )

        val transactions = listOf(
            StockTransaction(
                id = 10,
                holdingId = 4,
                type = StockTransactionType.BUY,
                shares = 15.0,
                price = 170.0,
                date = LocalDate.of(2024, 2, 14),
                fees = 1.5,
                createdAt = "2024-02-14 09:30:00",
            ),
            StockTransaction(
                id = 11,
                holdingId = 4,
                type = StockTransactionType.DIVIDEND,
                shares = 15.0,
                price = 0.25,
                date = LocalDate.of(2024, 5, 16),
                fees = 0.0,
                createdAt = "2024-05-16 12:00:00",
            ),
            StockTransaction(
                id = 12,
                holdingId = 4,
                type = StockTransactionType.SELL,
                shares = 2.5,
                price = 210.5,
                date = LocalDate.of(2024, 8, 2),
                fees = 1.0,
                createdAt = "2024-08-02 15:20:00",
            ),
            // Synthetic in-memory fallback transaction must be dropped, never serialized as a real purchase
            StockTransaction(
                id = -21,
                holdingId = 21,
                type = StockTransactionType.BUY,
                shares = 40.0,
                price = 398.4,
                date = LocalDate.of(2026, 1, 1),
                fees = 0.0,
                createdAt = "2023-11-20 07:45:00",
            ),
        )

        val rawPreferences = mapOf(
            StockBackupPreferencesPolicy.PREF_STOCK_DISPLAY_CURRENCY to "SEK",
            StockBackupPreferencesPolicy.PREF_STOCK_CHART_RANGE to "YEAR",
            StockBackupPreferencesPolicy.PREF_STOCK_CUSTOM_COLLECTIONS to """["Core","Dividend"]""",
            StockBackupPreferencesPolicy.PREF_SELECTED_SYMBOL to "AAPL.US",
            StockBackupPreferencesPolicy.PREF_THEME_MODE to "DARK",
            // Sensitive / device-local prefs must be filtered out automatically by create()
            "app_lock_pin_hash" to "deadbeef",
            "app_lock_pin_salt" to "salt123",
            "auto_backup_tree_uri" to "content://com.android.externalstorage.documents/tree/primary%3ABackup",
            "desktop_bridge_enabled" to "true",
            "account_email" to "user@example.com",
        )

        val customImages = mapOf(
            4 to StockBackupCustomImage(
                holdingId = 4,
                mimeType = "image/png",
                extension = "png",
                bytes = samplePngBytes,
            ),
            15 to StockBackupCustomImage(
                holdingId = 15,
                mimeType = "image/jpeg",
                extension = "jpg",
                bytes = sampleJpegBytes,
            ),
        )

        return StockPortfolioBackup.create(
            holdings = listOf(legacyFundHolding, cashHolding, watchlistHolding, stockHolding),
            transactions = transactions,
            nextHoldingId = 25,
            nextTransactionId = 30,
            portablePreferences = rawPreferences,
            customImages = customImages,
            createdAtEpochMs = 1_732_665_600_000L,
        )
    }

    @Test
    fun zipRoundTripPreservesAllHoldingsTransactionsPreferencesAndCustomImagesLosslessly() {
        val original = samplePortfolio()

        // Verify create() stripped device-local content:// URI, dropped synthetic tx, and filtered sensitive prefs
        assertEquals("", original.holdings.single { it.id == 4 }.customThumbnailUrl)
        assertEquals("https://cdn.tickerlogos.com/microsoft.com", original.holdings.single { it.id == 9 }.customThumbnailUrl)
        assertEquals(listOf(10, 11, 12), original.transactions.map { it.id })
        assertFalse("app_lock_pin_hash" in original.portablePreferences)
        assertFalse("auto_backup_tree_uri" in original.portablePreferences)
        assertFalse("account_email" in original.portablePreferences)

        val (zipBytes, writeResult) = StockBackupArchive.writeZipToBytes(original)
        assertEquals(4, writeResult.holdingCount)
        assertEquals(3, writeResult.transactionCount)
        assertEquals(2, writeResult.customImageCount)
        assertEquals(5, writeResult.preferenceCount)
        assertEquals(zipBytes.size.toLong(), writeResult.bytesWritten)

        // Auto-detect stream decoder handles ZIP
        val decoded = StockBackupArchive.readBytes(zipBytes)
        assertEquals(StockBackupContainerFormat.ZIP_ARCHIVE, decoded.containerFormat)
        assertEquals(writeResult.manifestSha256, decoded.manifestSha256)
        assertEquals(writeResult.contentFingerprint, decoded.contentFingerprint)
        assertTrue(decoded.skippedPreferenceKeys.isEmpty())
        assertTrue(decoded.strippedThumbnailHoldingIds.isEmpty())
        assertEquals(original, decoded.backup)

        // Verify original IDs, watchlist zero-share holding, cash terms, dividends, and dates verbatim
        val restoredWatchlist = decoded.backup.holdings.single { it.id == 9 }
        assertEquals(0.0, restoredWatchlist.shares, 0.0)
        assertEquals("Watchlist", restoredWatchlist.collectionName)
        assertEquals("2024-05-01 18:10:00", restoredWatchlist.addedAt)

        val restoredCash = decoded.backup.holdings.single { it.id == 15 }
        assertEquals("CASH.SEK.15", restoredCash.symbol)
        assertEquals("SBAB", restoredCash.sourceName)
        assertEquals(3.65, restoredCash.cashInterestRatePercent, 0.0)
        assertEquals(CashInterestCadence.MONTHLY, restoredCash.cashInterestCadence)
        assertFalse(restoredCash.cashInterestCompound)

        val restoredLegacyFund = decoded.backup.holdings.single { it.id == 21 }
        assertEquals("SE0000740698", restoredLegacyFund.symbol)
        assertEquals("2023-11-20 07:45:00", restoredLegacyFund.addedAt)
        assertTrue(decoded.backup.transactions.none { it.holdingId == 21 })

        val restoredDividend = decoded.backup.transactions.single { it.id == 11 }
        assertEquals(StockTransactionType.DIVIDEND, restoredDividend.type)
        assertEquals(LocalDate.of(2024, 5, 16), restoredDividend.date)
        assertEquals(0.25, restoredDividend.price, 0.0)

        assertArrayEquals(samplePngBytes, decoded.backup.customImages[4]?.bytes)
        assertArrayEquals(sampleJpegBytes, decoded.backup.customImages[15]?.bytes)

        // Read-back verification passes
        StockBackupArchive.verifyRoundTrip(original, zipBytes)
    }

    @Test
    fun supportsIntentionalEmptyPortfolioBackupAndStableFingerprintAcrossTimestamps() {
        val emptyA = StockPortfolioBackup.create(
            holdings = emptyList(),
            transactions = emptyList(),
            createdAtEpochMs = 1_700_000_000_000L,
        )
        val emptyB = emptyA.copy(createdAtEpochMs = 1_800_000_000_000L)

        val jsonText = StockBackupCodec.encodeJson(emptyA)
        val decodedJson = StockBackupArchive.readBytes(jsonText.toByteArray(Charsets.UTF_8))
        assertEquals(StockBackupContainerFormat.NATIVE_JSON, decodedJson.containerFormat)
        assertEquals(emptyA, decodedJson.backup)

        val (zipBytes, _) = StockBackupArchive.writeZipToBytes(emptyB)
        val decodedZip = StockBackupArchive.readZipBytes(zipBytes)
        assertEquals(emptyB, decodedZip.backup)
        assertEquals(decodedJson.contentFingerprint, decodedZip.contentFingerprint)
    }

    @Test
    fun rejectsTamperedManifestChecksumInZipArchive() {
        val (zipBytes, _) = StockBackupArchive.writeZipToBytes(samplePortfolio())
        val tampered = replaceZipEntry(zipBytes, StockBackupFormat.MANIFEST_ENTRY_NAME) { originalBytes ->
            originalBytes.toString(Charsets.UTF_8).replace("Apple Inc.", "Tampered Inc.").toByteArray(Charsets.UTF_8)
        }
        val exc = assertBackupFails(StockBackupErrorCode.CHECKSUM_MISMATCH) {
            StockBackupArchive.readZipBytes(tampered)
        }
        assertTrue(exc.message.orEmpty().contains("checksum", ignoreCase = true))
    }

    @Test
    fun rejectsTamperedImageBytesInZipArchive() {
        val (zipBytes, _) = StockBackupArchive.writeZipToBytes(samplePortfolio())
        val tampered = replaceZipEntry(zipBytes, "images/holding_4.png") { originalBytes ->
            originalBytes.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 0xFF).toByte() }
        }
        assertBackupFails(StockBackupErrorCode.CHECKSUM_MISMATCH) {
            StockBackupArchive.readZipBytes(tampered)
        }
    }

    @Test
    fun rejectsFutureSchemaVersion() {
        val backup = StockPortfolioBackup.create(holdings = emptyList(), transactions = emptyList(), createdAtEpochMs = 1000L)
        val futureJson = StockBackupCodec.encodeJson(backup).replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertBackupFails(StockBackupErrorCode.UNSUPPORTED_VERSION) {
            StockBackupCodec.decodeJson(futureJson)
        }
    }

    @Test
    fun rejectsDanglingTransactionHoldingReferenceAndDuplicateIds() {
        val holding = StockHolding(
            id = 1,
            symbol = "AAPL.US",
            shares = 1.0,
            buyPrice = 100.0,
            collectionName = "Portfolio",
            companyName = "Apple",
            rating = 0,
            pinned = false,
            addedAt = "2024-01-01 00:00:00",
        )
        val orphanTx = StockTransaction(
            id = 1,
            holdingId = 999,
            type = StockTransactionType.BUY,
            shares = 1.0,
            price = 100.0,
            date = LocalDate.of(2024, 1, 1),
            fees = 0.0,
            createdAt = "2024-01-01 00:00:00",
        )
        val orphanBackup = StockPortfolioBackup(
            createdAtEpochMs = 1000L,
            holdings = listOf(holding),
            transactions = listOf(orphanTx),
            nextHoldingId = 2,
            nextTransactionId = 2,
        )
        assertBackupFails(StockBackupErrorCode.REFERENTIAL_INTEGRITY) {
            StockBackupCodec.encodeJson(orphanBackup)
        }

        val dupBackup = StockPortfolioBackup(
            createdAtEpochMs = 1000L,
            holdings = listOf(holding, holding),
            transactions = emptyList(),
            nextHoldingId = 2,
            nextTransactionId = 1,
        )
        assertBackupFails(StockBackupErrorCode.INVALID_HOLDING) {
            StockBackupCodec.encodeJson(dupBackup)
        }
    }

    @Test
    fun rejectsDirectEncodingOfForbiddenPreferencesOrDeviceLocalThumbnailUri() {
        val unsafePrefBackup = StockPortfolioBackup(
            createdAtEpochMs = 1000L,
            holdings = emptyList(),
            transactions = emptyList(),
            nextHoldingId = 1,
            nextTransactionId = 1,
            portablePreferences = mapOf("auto_backup_tree_uri" to "content://tree/1"),
        )
        assertBackupFails(StockBackupErrorCode.INVALID_PREFERENCE) {
            StockBackupCodec.encodeJson(unsafePrefBackup)
        }

        val unsafeThumbBackup = StockPortfolioBackup(
            createdAtEpochMs = 1000L,
            holdings = listOf(
                StockHolding(
                    id = 1,
                    symbol = "AAPL.US",
                    shares = 1.0,
                    buyPrice = 100.0,
                    collectionName = "Portfolio",
                    companyName = "Apple",
                    customThumbnailUrl = "file:///data/data/secret.png",
                    rating = 0,
                    pinned = false,
                    addedAt = "2024-01-01 00:00:00",
                )
            ),
            transactions = emptyList(),
            nextHoldingId = 2,
            nextTransactionId = 1,
        )
        assertBackupFails(StockBackupErrorCode.INVALID_HOLDING) {
            StockBackupCodec.encodeJson(unsafeThumbBackup)
        }
    }

    @Test
    fun decoderStripsUntrustedPreferencesAndDeviceUrisEvenWhenChecksumMatches() {
        // Craft a syntactically valid manifest with matching fingerprint containing forbidden prefs & content:// URI
        val canonicalPayload = """{"format":"${StockBackupFormat.FORMAT_ID}","appIdentity":"${StockBackupFormat.APP_IDENTITY}","schemaVersion":1,"counters":{"nextHoldingId":2,"nextTransactionId":1},"holdings":[{"id":1,"symbol":"AAPL.US","shares":0.0,"buyPrice":0.0,"collectionName":"Watchlist","companyName":"Apple","sourceName":"","notes":"","customThumbnailUrl":"content://evil/image","cashInterestRatePercent":0.0,"cashInterestCadence":"YEARLY","cashInterestCompound":true,"rating":0,"pinned":false,"addedAt":"2024-01-01 00:00:00"}],"transactions":[],"portablePreferences":{"account_token":"secret","auto_backup_tree_uri":"content://tree/1","stock_display_currency":"USD"},"customImageManifest":[]}"""
        val fingerprint = StockBackupIntegrity.sha256Hex(canonicalPayload)
        val craftedManifest = """{
            "format": "${StockBackupFormat.FORMAT_ID}",
            "appIdentity": "${StockBackupFormat.APP_IDENTITY}",
            "schemaVersion": 1,
            "createdAtEpochMs": 1000,
            "counters": {"nextHoldingId": 2, "nextTransactionId": 1},
            "holdings": [{
                "id": 1,
                "symbol": "AAPL.US",
                "shares": 0.0,
                "buyPrice": 0.0,
                "collectionName": "Watchlist",
                "companyName": "Apple",
                "sourceName": "",
                "notes": "",
                "customThumbnailUrl": "content://evil/image",
                "cashInterestRatePercent": 0.0,
                "cashInterestCadence": "YEARLY",
                "cashInterestCompound": true,
                "rating": 0,
                "pinned": false,
                "addedAt": "2024-01-01 00:00:00"
            }],
            "transactions": [],
            "portablePreferences": {
                "account_token": "secret",
                "auto_backup_tree_uri": "content://tree/1",
                "stock_display_currency": "USD"
            },
            "customImageManifest": [],
            "integrity": {
                "algorithm": "SHA-256",
                "contentFingerprint": "$fingerprint"
            }
        }"""

        val decoded = StockBackupCodec.decodeJson(craftedManifest)
        assertEquals(mapOf("stock_display_currency" to "USD"), decoded.backup.portablePreferences)
        assertEquals(listOf("account_token", "auto_backup_tree_uri"), decoded.skippedPreferenceKeys)
        assertEquals("", decoded.backup.holdings.single().customThumbnailUrl)
        assertEquals(setOf(1), decoded.strippedThumbnailHoldingIds)
    }

    @Test
    fun rejectsZipPathTraversalAndNonImagePayloads() {
        val traversalZip = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zos ->
                zos.putNextEntry(ZipEntry("../evil.txt"))
                zos.write("nope".toByteArray())
                zos.closeEntry()
            }
            out.toByteArray()
        }
        assertBackupFails(StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY) {
            StockBackupArchive.readZipBytes(traversalZip)
        }

        assertBackupFails(StockBackupErrorCode.INVALID_IMAGE) {
            StockBackupCustomImageStorage.readBoundedImage(
                input = ByteArrayInputStream("not an image".toByteArray()),
                holdingId = 1,
            )
        }

        assertBackupFails(StockBackupErrorCode.SIZE_LIMIT_EXCEEDED) {
            StockBackupCustomImageStorage.readBoundedImage(
                input = ByteArrayInputStream(samplePngBytes),
                holdingId = 1,
                maxBytes = 10,
            )
        }
    }

    @Test
    fun restoresCustomImagesAtomicallyToDirectoryAndCleansUnusedFiles() {
        val tempDir = Files.createTempDirectory("stock_backup_images_test").toFile()
        try {
            val staleFile = File(tempDir, "holding_99_abcdef012345.png").apply {
                writeBytes(samplePngBytes)
            }
            val original = samplePortfolio()
            val (zipBytes, _) = StockBackupArchive.writeZipToBytes(original)
            val decoded = StockBackupArchive.readZipBytes(zipBytes)

            val restoredFiles = StockBackupCustomImageStorage.restoreImagesToDirectory(
                images = decoded.backup.customImages,
                targetDirectory = tempDir,
                cleanUnused = true,
            )
            assertEquals(setOf(4, 15), restoredFiles.keys)
            assertArrayEquals(samplePngBytes, restoredFiles.getValue(4).readBytes())
            assertArrayEquals(sampleJpegBytes, restoredFiles.getValue(15).readBytes())
            assertFalse("Stale restored image should be cleaned up", staleFile.exists())

            val updatedHoldings = StockBackupCustomImageStorage.applyRestoredImageFiles(
                holdings = decoded.backup.holdings,
                restoredFiles = restoredFiles,
            )
            val restoredAppleUrl = updatedHoldings.single { it.id == 4 }.customThumbnailUrl
            assertTrue(restoredAppleUrl.startsWith("file:"))
            assertNotEquals("", restoredAppleUrl)
            // Untouched remote URL on watchlist holding stays intact
            assertEquals(
                "https://cdn.tickerlogos.com/microsoft.com",
                updatedHoldings.single { it.id == 9 }.customThumbnailUrl
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun replaceZipEntry(
        originalZip: ByteArray,
        targetName: String,
        transform: (ByteArray) -> ByteArray,
    ): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>()
        java.util.zip.ZipInputStream(ByteArrayInputStream(originalZip)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries[entry.name] = zis.readBytes()
                zis.closeEntry()
            }
        }
        val current = entries[targetName] ?: error("Entry $targetName not found")
        entries[targetName] = transform(current)
        return ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zos ->
                entries.forEach { (name, data) ->
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(data)
                    zos.closeEntry()
                }
            }
            out.toByteArray()
        }
    }

    private fun assertBackupFails(
        expectedCode: StockBackupErrorCode,
        block: () -> Unit,
    ): StockBackupException {
        try {
            block()
            fail("Expected StockBackupException with code $expectedCode")
        } catch (exc: StockBackupException) {
            assertEquals(expectedCode, exc.code)
            return exc
        }
        throw AssertionError("Unreachable")
    }
}
