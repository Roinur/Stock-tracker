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

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Bounded ZIP archive reader/writer and auto-detecting stream codec for Stock Tracker backups.
 *
 * Archive layout:
 * - stock_backup.json : versioned portfolio manifest (holdings, transactions, counters,
 *                       portable preferences, customImageManifest, contentFingerprint)
 * - images/holding_<id>.<ext> : verified raster custom image bytes
 * - integrity.json : envelope checksum verifying manifest SHA-256, byte length,
 *                    contentFingerprint, and custom image count
 */
object StockBackupArchive {
    private val prettyJson = Json { prettyPrint = true }
    private val compactJson = Json { prettyPrint = false }
    private val ZIP_LOCAL_FILE_HEADER = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private val safeImageEntryPattern = Regex("^images/holding_[1-9][0-9]{0,9}\\.(png|jpg|webp|gif)$")
    private val sha256HexPattern = Regex("^[0-9a-f]{64}$")

    fun writeZip(
        backup: StockPortfolioBackup,
        output: OutputStream,
    ): StockBackupWriteResult {
        val (manifestText, contentFingerprint) = StockBackupCodec.encodeManifestJson(backup, prettyPrint = true)
        val manifestBytes = manifestText.toByteArray(Charsets.UTF_8)
        val manifestSha256 = StockBackupIntegrity.sha256Hex(manifestBytes)

        val orderedImages = backup.customImages.values.sortedBy { it.holdingId }
        val integrityObj = buildJsonObject {
            put("format", StockBackupFormat.FORMAT_ID)
            put("schemaVersion", StockBackupFormat.SCHEMA_VERSION)
            put("algorithm", StockBackupFormat.INTEGRITY_ALGORITHM)
            put("manifestEntry", StockBackupFormat.MANIFEST_ENTRY_NAME)
            put("manifestByteSize", manifestBytes.size)
            put("manifestSha256", manifestSha256)
            put("contentFingerprint", contentFingerprint)
            put("imageCount", orderedImages.size)
        }
        val integrityBytes = prettyJson
            .encodeToString(JsonObject.serializer(), integrityObj)
            .toByteArray(Charsets.UTF_8)

        val boundedOut = BoundedCountingOutputStream(
            delegate = output,
            maxBytes = StockBackupFormat.MAX_ARCHIVE_COMPRESSED_BYTES,
        )
        val zipOut = ZipOutputStream(boundedOut)
        val entryTimestamp = backup.createdAtEpochMs.coerceAtLeast(0L)

        writeZipEntry(zipOut, StockBackupFormat.MANIFEST_ENTRY_NAME, manifestBytes, entryTimestamp)
        orderedImages.forEach { image ->
            writeZipEntry(zipOut, image.archiveEntryName, image.bytes, entryTimestamp)
        }
        writeZipEntry(zipOut, StockBackupFormat.INTEGRITY_ENTRY_NAME, integrityBytes, entryTimestamp)

        zipOut.finish()
        zipOut.flush()

        return StockBackupWriteResult(
            bytesWritten = boundedOut.bytesWritten,
            manifestSha256 = manifestSha256,
            contentFingerprint = contentFingerprint,
            holdingCount = backup.holdings.size,
            transactionCount = backup.transactions.size,
            customImageCount = orderedImages.size,
            preferenceCount = backup.portablePreferences.size,
        )
    }

    fun writeZipToBytes(backup: StockPortfolioBackup): Pair<ByteArray, StockBackupWriteResult> {
        val buffer = ByteArrayOutputStream()
        val result = writeZip(backup, buffer)
        return buffer.toByteArray() to result
    }

    fun readZipBytes(bytes: ByteArray): StockBackupDecodeResult {
        if (bytes.size.toLong() > StockBackupFormat.MAX_ARCHIVE_COMPRESSED_BYTES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup archive exceeds maximum compressed size (${StockBackupFormat.MAX_ARCHIVE_COMPRESSED_BYTES} bytes)."
            )
        }
        return readZip(ByteArrayInputStream(bytes))
    }

    fun readZip(input: InputStream): StockBackupDecodeResult {
        val boundedIn = BoundedCountingInputStream(
            delegate = input,
            maxBytes = StockBackupFormat.MAX_ARCHIVE_COMPRESSED_BYTES,
            limitMessage = "Backup archive exceeds maximum compressed size (${StockBackupFormat.MAX_ARCHIVE_COMPRESSED_BYTES} bytes).",
        )
        val pushback = PushbackInputStream(boundedIn, 8)
        val header = ByteArray(4)
        val headerRead = readFullyUpTo(pushback, header)
        if (headerRead < 4 || !header.contentEquals(ZIP_LOCAL_FILE_HEADER)) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "Input stream is not a valid Stock Tracker ZIP backup archive."
            )
        }
        pushback.unread(header, 0, headerRead)

        var manifestBytes: ByteArray? = null
        var integrityBytes: ByteArray? = null
        val imageEntries = LinkedHashMap<String, ByteArray>()
        val seenEntries = LinkedHashSet<String>()
        var entryCount = 0
        var totalUncompressedBytes = 0L
        var totalImageBytes = 0L

        val zipIn = ZipInputStream(pushback)
        while (true) {
            val entry = try {
                zipIn.nextEntry
            } catch (exc: Exception) {
                throw StockBackupException(
                    StockBackupErrorCode.CORRUPT_ARCHIVE,
                    "Failed to read ZIP backup entry: ${exc.message ?: "corrupt archive"}",
                    exc
                )
            } ?: break

            entryCount += 1
            if (entryCount > StockBackupFormat.MAX_ARCHIVE_ENTRY_COUNT) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Backup archive exceeds maximum entry count (${StockBackupFormat.MAX_ARCHIVE_ENTRY_COUNT})."
                )
            }

            val name = entry.name.orEmpty()
            validateArchiveEntryName(name, entry.isDirectory)

            if (entry.isDirectory) {
                zipIn.closeEntry()
                continue
            }

            if (!seenEntries.add(name)) {
                throw StockBackupException(
                    StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                    "Backup archive contains duplicate entry '$name'."
                )
            }

            val maxEntryBytes = when {
                name == StockBackupFormat.MANIFEST_ENTRY_NAME -> StockBackupFormat.MAX_MANIFEST_JSON_BYTES
                name == StockBackupFormat.INTEGRITY_ENTRY_NAME -> StockBackupFormat.MAX_INTEGRITY_JSON_BYTES
                else -> StockBackupFormat.MAX_SINGLE_IMAGE_BYTES
            }
            val remainingArchiveBudget = StockBackupFormat.MAX_ARCHIVE_UNCOMPRESSED_BYTES - totalUncompressedBytes
            if (remainingArchiveBudget <= 0L) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Backup archive exceeds maximum uncompressed size (${StockBackupFormat.MAX_ARCHIVE_UNCOMPRESSED_BYTES} bytes)."
                )
            }
            val effectiveMax = minOf(maxEntryBytes.toLong(), remainingArchiveBudget).toInt()
            val data = try {
                readBoundedEntryBytes(zipIn, effectiveMax, name).also {
                    zipIn.closeEntry()
                }
            } catch (exc: StockBackupException) {
                throw exc
            } catch (exc: Exception) {
                throw StockBackupException(
                    StockBackupErrorCode.CORRUPT_ARCHIVE,
                    "Failed to read ZIP entry '$name': ${exc.message ?: "corrupt or truncated archive"}",
                    exc
                )
            }
            totalUncompressedBytes += data.size.toLong()

            when {
                name == StockBackupFormat.MANIFEST_ENTRY_NAME -> manifestBytes = data
                name == StockBackupFormat.INTEGRITY_ENTRY_NAME -> integrityBytes = data
                else -> {
                    if (imageEntries.size >= StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT) {
                        throw StockBackupException(
                            StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                            "Backup archive exceeds maximum custom image count (${StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT})."
                        )
                    }
                    totalImageBytes += data.size.toLong()
                    if (totalImageBytes > StockBackupFormat.MAX_TOTAL_IMAGE_BYTES) {
                        throw StockBackupException(
                            StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                            "Backup archive custom images exceed total size limit (${StockBackupFormat.MAX_TOTAL_IMAGE_BYTES} bytes)."
                        )
                    }
                    imageEntries[name] = data
                }
            }
        }

        val resolvedManifestBytes = manifestBytes ?: throw StockBackupException(
            StockBackupErrorCode.CORRUPT_ARCHIVE,
            "Backup archive is missing '${StockBackupFormat.MANIFEST_ENTRY_NAME}'."
        )
        val resolvedIntegrityBytes = integrityBytes ?: throw StockBackupException(
            StockBackupErrorCode.CORRUPT_ARCHIVE,
            "Backup archive is missing '${StockBackupFormat.INTEGRITY_ENTRY_NAME}'."
        )

        val integrity = parseIntegrityEnvelope(resolvedIntegrityBytes)
        val actualManifestSha = StockBackupIntegrity.sha256Hex(resolvedManifestBytes)
        if (resolvedManifestBytes.size != integrity.manifestByteSize || actualManifestSha != integrity.manifestSha256) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup archive integrity check failed: manifest checksum mismatch. Nothing was restored."
            )
        }

        val manifestText = resolvedManifestBytes.toString(Charsets.UTF_8)
        val decodedManifest = StockBackupCodec.decodeManifestInternal(
            jsonText = manifestText,
            allowDeclaredImages = true,
        )

        if (decodedManifest.contentFingerprint != integrity.contentFingerprint) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup archive integrity check failed: envelope fingerprint mismatch. Nothing was restored."
            )
        }
        if (decodedManifest.declaredImages.size != integrity.imageCount) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup archive image count mismatch (envelope: ${integrity.imageCount}, manifest: ${decodedManifest.declaredImages.size})."
            )
        }
        if (imageEntries.size != decodedManifest.declaredImages.size) {
            throw StockBackupException(
                StockBackupErrorCode.CORRUPT_ARCHIVE,
                "Backup archive contains ${imageEntries.size} image file(s), but manifest declares ${decodedManifest.declaredImages.size}."
            )
        }

        val restoredImages = LinkedHashMap<Int, StockBackupCustomImage>(decodedManifest.declaredImages.size)
        decodedManifest.declaredImages.forEach { declared ->
            val rawBytes = imageEntries[declared.entryName] ?: throw StockBackupException(
                StockBackupErrorCode.CORRUPT_ARCHIVE,
                "Backup archive is missing declared image '${declared.entryName}'."
            )
            if (rawBytes.size != declared.byteSize) {
                throw StockBackupException(
                    StockBackupErrorCode.CHECKSUM_MISMATCH,
                    "Image '${declared.entryName}' size mismatch (expected ${declared.byteSize}, got ${rawBytes.size})."
                )
            }
            val actualImageSha = StockBackupIntegrity.sha256Hex(rawBytes)
            if (actualImageSha != declared.sha256) {
                throw StockBackupException(
                    StockBackupErrorCode.CHECKSUM_MISMATCH,
                    "Image '${declared.entryName}' SHA-256 checksum mismatch. Nothing was restored."
                )
            }
            val detected = StockBackupImageFormat.detect(rawBytes) ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "Image '${declared.entryName}' is not a valid PNG, JPEG, WEBP, or GIF image."
            )
            if (detected.mimeType != declared.mimeType || detected.extension != declared.extension) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Image '${declared.entryName}' content (${detected.mimeType}) does not match manifest metadata (${declared.mimeType})."
                )
            }
            restoredImages[declared.holdingId] = StockBackupCustomImage(
                holdingId = declared.holdingId,
                mimeType = declared.mimeType,
                extension = declared.extension,
                bytes = rawBytes,
                sha256 = actualImageSha,
            )
        }

        return StockBackupDecodeResult(
            backup = decodedManifest.backup.copy(customImages = restoredImages),
            containerFormat = StockBackupContainerFormat.ZIP_ARCHIVE,
            manifestSha256 = actualManifestSha,
            contentFingerprint = decodedManifest.contentFingerprint,
            skippedPreferenceKeys = decodedManifest.skippedPreferenceKeys,
            strippedThumbnailHoldingIds = decodedManifest.strippedThumbnailHoldingIds,
        )
    }

    /**
     * Auto-detects and decodes either a Stock Tracker ZIP backup archive or a standalone
     * Stock Tracker native JSON backup from [input].
     */
    fun readStream(input: InputStream): StockBackupDecodeResult {
        val pushback = PushbackInputStream(input, 64)
        val probe = ByteArray(64)
        val read = readFullyUpTo(pushback, probe)
        if (read <= 0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "The selected backup file is empty."
            )
        }
        val prefix = probe.copyOf(read)
        pushback.unread(prefix)

        return when (detectFormat(prefix)) {
            StockBackupContainerFormat.ZIP_ARCHIVE -> readZip(pushback)
            StockBackupContainerFormat.NATIVE_JSON -> {
                val jsonBytes = readBoundedStreamBytes(
                    input = pushback,
                    maxBytes = StockBackupFormat.MAX_MANIFEST_JSON_BYTES,
                    limitMessage = "Backup JSON exceeds maximum allowed size (${StockBackupFormat.MAX_MANIFEST_JSON_BYTES} bytes).",
                )
                StockBackupCodec.decodeJson(jsonBytes.toString(Charsets.UTF_8))
            }
            null -> throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "File is not a Stock Tracker native backup archive (.zip) or JSON backup."
            )
        }
    }

    fun readBytes(bytes: ByteArray): StockBackupDecodeResult {
        return readStream(ByteArrayInputStream(bytes))
    }

    fun detectFormat(prefixBytes: ByteArray): StockBackupContainerFormat? {
        if (prefixBytes.size >= 4 &&
            prefixBytes[0] == ZIP_LOCAL_FILE_HEADER[0] &&
            prefixBytes[1] == ZIP_LOCAL_FILE_HEADER[1] &&
            prefixBytes[2] == ZIP_LOCAL_FILE_HEADER[2] &&
            prefixBytes[3] == ZIP_LOCAL_FILE_HEADER[3]
        ) {
            return StockBackupContainerFormat.ZIP_ARCHIVE
        }
        var offset = 0
        if (prefixBytes.size >= 3 &&
            prefixBytes[0] == 0xEF.toByte() &&
            prefixBytes[1] == 0xBB.toByte() &&
            prefixBytes[2] == 0xBF.toByte()
        ) {
            offset = 3
        }
        while (offset < prefixBytes.size) {
            val ch = prefixBytes[offset].toInt().toChar()
            if (ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n') {
                offset += 1
            } else {
                return if (ch == '{') StockBackupContainerFormat.NATIVE_JSON else null
            }
        }
        return null
    }

    fun isNativeBackupPrefix(prefixBytes: ByteArray): Boolean {
        return detectFormat(prefixBytes) != null
    }

    /**
     * Read-back verification helper (mirrors Caffeine's validate-before-rotate safeguard).
     * Confirms [archiveBytes] decodes cleanly and matches [expectedBackup] losslessly.
     */
    fun verifyRoundTrip(
        expectedBackup: StockPortfolioBackup,
        archiveBytes: ByteArray,
    ): StockBackupDecodeResult {
        val expectedFingerprint = StockBackupCodec.computeContentFingerprint(expectedBackup)
        val decoded = readZipBytes(archiveBytes)
        if (decoded.contentFingerprint != expectedFingerprint) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup read-back verification failed: content fingerprint mismatch."
            )
        }
        val normalizedExpected = expectedBackup.copy(
            holdings = expectedBackup.holdings
                .map { holding ->
                    holding.copy(
                        symbol = StockRepository.normalizeSymbol(holding.symbol.trim()),
                        shares = normalizeZeroDouble(holding.shares),
                        buyPrice = normalizeZeroDouble(holding.buyPrice),
                        cashInterestRatePercent = normalizeZeroDouble(holding.cashInterestRatePercent),
                    )
                }
                .sortedBy { it.id },
            transactions = expectedBackup.transactions
                .map { tx ->
                    tx.copy(
                        shares = normalizeZeroDouble(tx.shares),
                        price = normalizeZeroDouble(tx.price),
                        fees = normalizeZeroDouble(tx.fees),
                    )
                }
                .sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id }),
            portablePreferences = expectedBackup.portablePreferences.entries
                .sortedBy { it.key }
                .associateTo(LinkedHashMap()) { it.key to it.value },
            customImages = expectedBackup.customImages.entries
                .sortedBy { it.key }
                .associateTo(LinkedHashMap()) { it.key to it.value },
        )
        if (decoded.backup != normalizedExpected) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup read-back verification failed: restored payload does not match source snapshot."
            )
        }
        return decoded
    }

    private data class IntegrityEnvelope(
        val manifestByteSize: Int,
        val manifestSha256: String,
        val contentFingerprint: String,
        val imageCount: Int,
    )

    private fun parseIntegrityEnvelope(bytes: ByteArray): IntegrityEnvelope {
        val rootElement = try {
            compactJson.parseToJsonElement(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))
        } catch (exc: Exception) {
            throw StockBackupException(
                StockBackupErrorCode.CORRUPT_ARCHIVE,
                "Backup integrity metadata is not valid JSON.",
                exc
            )
        }
        val root = rootElement as? JsonObject ?: throw StockBackupException(
            StockBackupErrorCode.CORRUPT_ARCHIVE,
            "Backup integrity metadata must be a JSON object."
        )
        val format = root.requireEnvelopeString("format")
        if (format != StockBackupFormat.FORMAT_ID) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "Backup archive integrity format '$format' does not match Stock Tracker."
            )
        }
        val schemaVersion = root.requireEnvelopeInt("schemaVersion")
        if (schemaVersion != StockBackupFormat.SCHEMA_VERSION) {
            throw StockBackupException(
                StockBackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported Stock Tracker archive version $schemaVersion."
            )
        }
        val algorithm = root.requireEnvelopeString("algorithm")
        if (algorithm != StockBackupFormat.INTEGRITY_ALGORITHM) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Unsupported archive integrity algorithm '$algorithm'."
            )
        }
        val manifestEntry = root.requireEnvelopeString("manifestEntry")
        if (manifestEntry != StockBackupFormat.MANIFEST_ENTRY_NAME) {
            throw StockBackupException(
                StockBackupErrorCode.CORRUPT_ARCHIVE,
                "Unexpected manifest entry reference '$manifestEntry'."
            )
        }
        val manifestByteSize = root.requireEnvelopeInt("manifestByteSize")
        if (manifestByteSize <= 0 || manifestByteSize > StockBackupFormat.MAX_MANIFEST_JSON_BYTES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Archive integrity manifestByteSize ($manifestByteSize) is out of bounds."
            )
        }
        val manifestSha256 = root.requireEnvelopeString("manifestSha256").lowercase(Locale.US)
        val contentFingerprint = root.requireEnvelopeString("contentFingerprint").lowercase(Locale.US)
        if (!sha256HexPattern.matches(manifestSha256) || !sha256HexPattern.matches(contentFingerprint)) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Archive integrity metadata contains malformed SHA-256 checksums."
            )
        }
        val imageCount = root.requireEnvelopeInt("imageCount")
        if (imageCount < 0 || imageCount > StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Archive integrity imageCount ($imageCount) is out of bounds."
            )
        }
        return IntegrityEnvelope(
            manifestByteSize = manifestByteSize,
            manifestSha256 = manifestSha256,
            contentFingerprint = contentFingerprint,
            imageCount = imageCount,
        )
    }

    private fun validateArchiveEntryName(name: String, isDirectory: Boolean) {
        if (name.isBlank() || name.length > 128) {
            throw StockBackupException(
                StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                "Archive contains an empty or overly long entry name."
            )
        }
        if (name.startsWith("/") || name.contains("\\") || name.contains("..") || name.indexOf('\u0000') >= 0) {
            throw StockBackupException(
                StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                "Archive contains unsafe path '$name'."
            )
        }
        if (isDirectory) {
            if (name != StockBackupFormat.IMAGES_DIR_PREFIX) {
                throw StockBackupException(
                    StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                    "Archive contains unexpected directory entry '$name'."
                )
            }
            return
        }
        val allowed = name == StockBackupFormat.MANIFEST_ENTRY_NAME ||
            name == StockBackupFormat.INTEGRITY_ENTRY_NAME ||
            safeImageEntryPattern.matches(name)
        if (!allowed) {
            throw StockBackupException(
                StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                "Archive contains unexpected entry '$name'."
            )
        }
    }

    private fun writeZipEntry(
        zipOut: ZipOutputStream,
        entryName: String,
        bytes: ByteArray,
        timestampMs: Long,
    ) {
        val entry = ZipEntry(entryName).apply {
            time = timestampMs
        }
        zipOut.putNextEntry(entry)
        zipOut.write(bytes)
        zipOut.closeEntry()
    }

    private fun readBoundedEntryBytes(
        zipIn: ZipInputStream,
        maxBytes: Int,
        entryName: String,
    ): ByteArray {
        return readBoundedStreamBytes(
            input = zipIn,
            maxBytes = maxBytes,
            limitMessage = "Archive entry '$entryName' exceeds maximum allowed size ($maxBytes bytes).",
        )
    }
}

/**
 * Pure-JVM bounded custom image I/O and atomic directory restore helpers.
 * Safe for both Android runtime and pure JVM unit tests.
 */
object StockBackupCustomImageStorage {
    private val RESTORED_IMAGE_FILE_PATTERN = Regex("^holding_[1-9][0-9]{0,9}_[0-9a-f]{12}\\.(png|jpg|webp|gif)$")

    fun readBoundedImage(
        input: InputStream,
        holdingId: Int,
        maxBytes: Int = StockBackupFormat.MAX_SINGLE_IMAGE_BYTES,
    ): StockBackupCustomImage {
        if (holdingId <= 0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "Custom image holdingId must be positive (got $holdingId)."
            )
        }
        val safeMax = maxBytes.coerceIn(1, StockBackupFormat.MAX_SINGLE_IMAGE_BYTES)
        val bytes = readBoundedStreamBytes(
            input = input,
            maxBytes = safeMax,
            limitMessage = "Custom image for holding $holdingId exceeds maximum size ($safeMax bytes).",
        )
        if (bytes.isEmpty()) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "Custom image for holding $holdingId is empty."
            )
        }
        val detected = StockBackupImageFormat.detect(bytes) ?: throw StockBackupException(
            StockBackupErrorCode.INVALID_IMAGE,
            "Custom image for holding $holdingId is not a supported raster image (PNG, JPEG, WEBP, GIF)."
        )
        return StockBackupCustomImage(
            holdingId = holdingId,
            mimeType = detected.mimeType,
            extension = detected.extension,
            bytes = bytes,
            sha256 = StockBackupIntegrity.sha256Hex(bytes),
        )
    }

    /**
     * Validates and writes restored custom images into [targetDirectory] using temp-file
     * write + read-back checksum verification before moving them into place.
     */
    fun restoreImagesToDirectory(
        images: Map<Int, StockBackupCustomImage>,
        targetDirectory: File,
        cleanUnused: Boolean = true,
    ): Map<Int, File> {
        if (images.size > StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Too many custom images to restore (${images.size} > ${StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT})."
            )
        }
        var totalBytes = 0L
        val verifiedPlan = LinkedHashMap<Int, Pair<StockBackupCustomImage, StockBackupImageFormat>>(images.size)
        images.entries.sortedBy { it.key }.forEach { (holdingId, image) ->
            if (holdingId <= 0 || holdingId != image.holdingId) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Invalid custom image holding ID mapping ($holdingId vs ${image.holdingId})."
                )
            }
            if (image.bytes.isEmpty() || image.bytes.size > StockBackupFormat.MAX_SINGLE_IMAGE_BYTES) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Custom image for holding $holdingId size (${image.bytes.size}) is out of bounds."
                )
            }
            totalBytes += image.bytes.size.toLong()
            if (totalBytes > StockBackupFormat.MAX_TOTAL_IMAGE_BYTES) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Total custom image restore size exceeds limit (${StockBackupFormat.MAX_TOTAL_IMAGE_BYTES} bytes)."
                )
            }
            val detected = StockBackupImageFormat.detect(image.bytes) ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "Custom image for holding $holdingId has unsupported image bytes."
            )
            val actualSha = StockBackupIntegrity.sha256Hex(image.bytes)
            if (actualSha != image.sha256) {
                throw StockBackupException(
                    StockBackupErrorCode.CHECKSUM_MISMATCH,
                    "Custom image SHA-256 verification failed for holding $holdingId."
                )
            }
            verifiedPlan[holdingId] = image to detected
        }

        if (!targetDirectory.exists() && !targetDirectory.mkdirs()) {
            throw IOException("Could not create custom image directory: ${targetDirectory.absolutePath}")
        }
        val canonicalDir = targetDirectory.canonicalFile
        val installedFiles = LinkedHashMap<Int, File>(verifiedPlan.size)
        val installedNames = LinkedHashSet<String>(verifiedPlan.size)

        verifiedPlan.forEach { (holdingId, pair) ->
            val (image, format) = pair
            val fileName = "holding_${holdingId}_${image.sha256.take(12)}.${format.extension}"
            val targetFile = File(canonicalDir, fileName).canonicalFile
            if (targetFile.parentFile != canonicalDir) {
                throw StockBackupException(
                    StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                    "Refusing to write restored image outside target directory."
                )
            }
            if (!targetFile.exists() || targetFile.length() != image.bytes.size.toLong() ||
                StockBackupIntegrity.sha256Hex(targetFile.readBytes()) != image.sha256
            ) {
                val tempFile = File.createTempFile("stock_img_${holdingId}_", ".tmp", canonicalDir)
                try {
                    tempFile.outputStream().use { out ->
                        out.write(image.bytes)
                        out.flush()
                        runCatching { out.fd.sync() }
                    }
                    if (StockBackupIntegrity.sha256Hex(tempFile.readBytes()) != image.sha256) {
                        throw StockBackupException(
                            StockBackupErrorCode.CHECKSUM_MISMATCH,
                            "Restored image read-back verification failed for holding $holdingId."
                        )
                    }
                    if (targetFile.exists()) {
                        targetFile.delete()
                    }
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                } catch (exc: Throwable) {
                    tempFile.delete()
                    throw exc
                }
            }
            installedFiles[holdingId] = targetFile
            installedNames += fileName
        }

        if (cleanUnused) {
            canonicalDir.listFiles().orEmpty().forEach { existing ->
                if (existing.isFile &&
                    RESTORED_IMAGE_FILE_PATTERN.matches(existing.name) &&
                    existing.name !in installedNames
                ) {
                    existing.delete()
                }
            }
        }

        return installedFiles
    }

    fun applyRestoredImageFiles(
        holdings: List<StockHolding>,
        restoredFiles: Map<Int, File>,
    ): List<StockHolding> {
        if (restoredFiles.isEmpty()) return holdings
        val uriById = restoredFiles.mapValues { (_, file) -> file.toURI().toString() }
        return applyRestoredImageUriStrings(holdings, uriById)
    }

    fun applyRestoredImageUriStrings(
        holdings: List<StockHolding>,
        uriByHoldingId: Map<Int, String>,
    ): List<StockHolding> {
        if (uriByHoldingId.isEmpty()) return holdings
        return holdings.map { holding ->
            val restoredUri = uriByHoldingId[holding.id]
            if (restoredUri.isNullOrBlank()) holding else holding.copy(customThumbnailUrl = restoredUri)
        }
    }
}

private fun readFullyUpTo(input: InputStream, destination: ByteArray): Int {
    var total = 0
    while (total < destination.size) {
        val count = input.read(destination, total, destination.size - total)
        if (count < 0) break
        total += count
    }
    return total
}

internal fun readBoundedStreamBytes(
    input: InputStream,
    maxBytes: Int,
    limitMessage: String,
): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8_192)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        if (total > maxBytes) {
            throw StockBackupException(StockBackupErrorCode.SIZE_LIMIT_EXCEEDED, limitMessage)
        }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private class BoundedCountingInputStream(
    delegate: InputStream,
    private val maxBytes: Long,
    private val limitMessage: String,
) : FilterInputStream(delegate) {
    private var bytesRead: Long = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) {
            bytesRead += 1L
            if (bytesRead > maxBytes) {
                throw StockBackupException(StockBackupErrorCode.SIZE_LIMIT_EXCEEDED, limitMessage)
            }
        }
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) {
            bytesRead += count.toLong()
            if (bytesRead > maxBytes) {
                throw StockBackupException(StockBackupErrorCode.SIZE_LIMIT_EXCEEDED, limitMessage)
            }
        }
        return count
    }
}

private class BoundedCountingOutputStream(
    delegate: OutputStream,
    private val maxBytes: Long,
) : FilterOutputStream(delegate) {
    var bytesWritten: Long = 0L
        private set

    override fun write(b: Int) {
        bytesWritten += 1L
        if (bytesWritten > maxBytes) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup archive exceeds maximum compressed size ($maxBytes bytes)."
            )
        }
        out.write(b)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        bytesWritten += len.toLong()
        if (bytesWritten > maxBytes) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup archive exceeds maximum compressed size ($maxBytes bytes)."
            )
        }
        out.write(b, off, len)
    }
}

private fun JsonObject.requireEnvelopeString(key: String): String {
    val element = this[key] ?: throw StockBackupException(
        StockBackupErrorCode.CORRUPT_ARCHIVE,
        "Archive integrity metadata missing '$key'."
    )
    val prim = element as? JsonPrimitive
    if (prim == null || !prim.isString) {
        throw StockBackupException(
            StockBackupErrorCode.CORRUPT_ARCHIVE,
            "Archive integrity field '$key' must be a string."
        )
    }
    return prim.content
}

private fun JsonObject.requireEnvelopeInt(key: String): Int {
    val element = this[key] ?: throw StockBackupException(
        StockBackupErrorCode.CORRUPT_ARCHIVE,
        "Archive integrity metadata missing '$key'."
    )
    val prim = element as? JsonPrimitive
    if (prim == null || prim.isString || prim is JsonNull) {
        throw StockBackupException(
            StockBackupErrorCode.CORRUPT_ARCHIVE,
            "Archive integrity field '$key' must be an integer."
        )
    }
    return prim.content.toIntOrNull() ?: throw StockBackupException(
        StockBackupErrorCode.CORRUPT_ARCHIVE,
        "Archive integrity field '$key' is not a valid integer."
    )
}
