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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class StockBackupImageManifestEntry(
    val holdingId: Int,
    val entryName: String,
    val mimeType: String,
    val extension: String,
    val byteSize: Int,
    val sha256: String,
)

internal data class DecodedStockManifest(
    val backup: StockPortfolioBackup,
    val declaredImages: List<StockBackupImageManifestEntry>,
    val manifestSha256: String,
    val contentFingerprint: String,
    val skippedPreferenceKeys: List<String>,
    val strippedThumbnailHoldingIds: Set<Int>,
)

/**
 * Versioned, lossless native JSON manifest codec and validator for Stock Tracker backups.
 *
 * Uses kotlinx.serialization.json exclusively so encoding, decoding, validation, and
 * SHA-256 content fingerprinting work identically on Android and pure JVM unit tests.
 */
object StockBackupCodec {
    private val prettyJson = Json { prettyPrint = true }
    private val compactJson = Json { prettyPrint = false }
    private val sha256HexPattern = Regex("^[0-9a-f]{64}$")
    private val safeImageEntryPattern = Regex("^images/holding_[1-9][0-9]{0,9}\\.(png|jpg|webp|gif)$")

    fun validate(backup: StockPortfolioBackup) {
        if (backup.format !in StockBackupFormat.ACCEPTED_FORMAT_IDS) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "Unexpected backup format '${backup.format}'. Expected '${StockBackupFormat.FORMAT_ID}'."
            )
        }
        if (backup.schemaVersion != StockBackupFormat.SCHEMA_VERSION) {
            throw StockBackupException(
                StockBackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported Stock Tracker backup version ${backup.schemaVersion}."
            )
        }
        if (backup.appIdentity.isBlank() || backup.appIdentity.length > 100) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Backup app identity must be a non-blank string."
            )
        }
        if (backup.createdAtEpochMs < 0L) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Backup timestamp cannot be negative."
            )
        }
        if (backup.holdings.size > StockBackupFormat.MAX_HOLDINGS) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup exceeds maximum holding count (${StockBackupFormat.MAX_HOLDINGS})."
            )
        }
        if (backup.transactions.size > StockBackupFormat.MAX_TRANSACTIONS) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup exceeds maximum transaction count (${StockBackupFormat.MAX_TRANSACTIONS})."
            )
        }

        val holdingIds = LinkedHashSet<Int>(backup.holdings.size)
        backup.holdings.forEach { holding ->
            validateHolding(holding, allowNonPortableThumbnailUrl = false)
            if (!holdingIds.add(holding.id)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_HOLDING,
                    "Backup contains duplicate holding ID ${holding.id}."
                )
            }
        }

        val transactionIds = LinkedHashSet<Int>(backup.transactions.size)
        backup.transactions.forEach { tx ->
            validateTransaction(tx)
            if (!transactionIds.add(tx.id)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_TRANSACTION,
                    "Backup contains duplicate transaction ID ${tx.id}."
                )
            }
            if (tx.holdingId !in holdingIds) {
                throw StockBackupException(
                    StockBackupErrorCode.REFERENTIAL_INTEGRITY,
                    "Transaction ${tx.id} references missing holding ID ${tx.holdingId}."
                )
            }
        }

        val minNextHoldingId = (backup.holdings.maxOfOrNull { it.id } ?: 0) + 1
        if (backup.nextHoldingId < minNextHoldingId) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "nextHoldingId (${backup.nextHoldingId}) must be at least $minNextHoldingId."
            )
        }
        val minNextTransactionId = (backup.transactions.maxOfOrNull { it.id } ?: 0) + 1
        if (backup.nextTransactionId < minNextTransactionId) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "nextTransactionId (${backup.nextTransactionId}) must be at least $minNextTransactionId."
            )
        }

        validatePortablePreferencesForEncode(backup.portablePreferences)
        validateCustomImages(backup.customImages, holdingIds)
    }

    fun computeContentFingerprint(backup: StockPortfolioBackup): String {
        val imageManifestEntries = backup.customImages.values
            .sortedBy { it.holdingId }
            .map { image ->
                StockBackupImageManifestEntry(
                    holdingId = image.holdingId,
                    entryName = image.archiveEntryName,
                    mimeType = image.mimeType,
                    extension = image.extension,
                    byteSize = image.byteSize,
                    sha256 = image.sha256,
                )
            }
        val canonical = buildCanonicalPayloadObject(
            format = backup.format,
            appIdentity = backup.appIdentity,
            schemaVersion = backup.schemaVersion,
            holdings = backup.holdings.sortedBy { it.id },
            transactions = backup.transactions.sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id }),
            nextHoldingId = backup.nextHoldingId,
            nextTransactionId = backup.nextTransactionId,
            preferences = backup.portablePreferences,
            imageManifestEntries = imageManifestEntries,
        )
        return StockBackupIntegrity.sha256Hex(compactJson.encodeToString(JsonObject.serializer(), canonical))
    }

    /**
     * Encodes a standalone native Stock Tracker JSON backup (without binary custom images).
     * If [backup.customImages] is non-empty, use [StockBackupArchive.writeZip] so image bytes
     * are bundled losslessly alongside the manifest.
     */
    fun encodeJson(backup: StockPortfolioBackup, prettyPrint: Boolean = true): String {
        if (backup.customImages.isNotEmpty()) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Standalone JSON backup cannot embed ${backup.customImages.size} custom image(s); use StockBackupArchive.writeZip(...) instead."
            )
        }
        return encodeManifestJson(backup, prettyPrint = prettyPrint).first
    }

    /**
     * Decodes and validates a standalone native Stock Tracker JSON backup.
     */
    fun decodeJson(jsonText: String): StockBackupDecodeResult {
        val decoded = decodeManifestInternal(jsonText, allowDeclaredImages = false)
        return StockBackupDecodeResult(
            backup = decoded.backup,
            containerFormat = StockBackupContainerFormat.NATIVE_JSON,
            manifestSha256 = decoded.manifestSha256,
            contentFingerprint = decoded.contentFingerprint,
            skippedPreferenceKeys = decoded.skippedPreferenceKeys,
            strippedThumbnailHoldingIds = decoded.strippedThumbnailHoldingIds,
        )
    }

    internal fun encodeManifestJson(
        backup: StockPortfolioBackup,
        prettyPrint: Boolean = true,
    ): Pair<String, String> {
        validate(backup)
        val sortedHoldings = backup.holdings.sortedBy { it.id }
        val sortedTransactions = backup.transactions.sortedWith(
            compareBy<StockTransaction> { it.date }.thenBy { it.id }
        )
        val imageManifestEntries = backup.customImages.values
            .sortedBy { it.holdingId }
            .map { image ->
                StockBackupImageManifestEntry(
                    holdingId = image.holdingId,
                    entryName = image.archiveEntryName,
                    mimeType = image.mimeType,
                    extension = image.extension,
                    byteSize = image.byteSize,
                    sha256 = image.sha256,
                )
            }
        val fingerprint = StockBackupIntegrity.sha256Hex(
            compactJson.encodeToString(
                JsonObject.serializer(),
                buildCanonicalPayloadObject(
                    format = backup.format,
                    appIdentity = backup.appIdentity,
                    schemaVersion = backup.schemaVersion,
                    holdings = sortedHoldings,
                    transactions = sortedTransactions,
                    nextHoldingId = backup.nextHoldingId,
                    nextTransactionId = backup.nextTransactionId,
                    preferences = backup.portablePreferences,
                    imageManifestEntries = imageManifestEntries,
                )
            )
        )

        val root = buildJsonObject {
            put("format", backup.format)
            put("appIdentity", backup.appIdentity)
            put("schemaVersion", backup.schemaVersion)
            put("createdAtEpochMs", backup.createdAtEpochMs)
            put("counters", buildJsonObject {
                put("nextHoldingId", backup.nextHoldingId)
                put("nextTransactionId", backup.nextTransactionId)
            })
            put("holdings", buildHoldingsArray(sortedHoldings))
            put("transactions", buildTransactionsArray(sortedTransactions))
            put("portablePreferences", buildPreferencesObject(backup.portablePreferences))
            put("customImageManifest", buildImageManifestArray(imageManifestEntries))
            put("integrity", buildJsonObject {
                put("algorithm", StockBackupFormat.INTEGRITY_ALGORITHM)
                put("contentFingerprint", fingerprint)
            })
        }

        val serializer = if (prettyPrint) prettyJson else compactJson
        val encoded = serializer.encodeToString(JsonObject.serializer(), root)
        val byteSize = encoded.toByteArray(Charsets.UTF_8).size
        if (byteSize > StockBackupFormat.MAX_MANIFEST_JSON_BYTES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup manifest exceeds maximum size of ${StockBackupFormat.MAX_MANIFEST_JSON_BYTES} bytes."
            )
        }
        return encoded to fingerprint
    }

    internal fun decodeManifestInternal(
        jsonText: String,
        allowDeclaredImages: Boolean,
    ): DecodedStockManifest {
        val rawBytes = jsonText.toByteArray(Charsets.UTF_8)
        if (rawBytes.size > StockBackupFormat.MAX_MANIFEST_JSON_BYTES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup manifest exceeds maximum allowed size (${StockBackupFormat.MAX_MANIFEST_JSON_BYTES} bytes)."
            )
        }
        val manifestSha256 = StockBackupIntegrity.sha256Hex(rawBytes)
        val cleaned = jsonText.removePrefix("\uFEFF")
        val rootElement = try {
            compactJson.parseToJsonElement(cleaned)
        } catch (exc: Exception) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "Backup manifest is not valid JSON: ${exc.message ?: "parse error"}",
                exc
            )
        }
        val root = rootElement as? JsonObject ?: throw StockBackupException(
            StockBackupErrorCode.INVALID_FORMAT,
            "Backup manifest root must be a JSON object."
        )

        val format = root.requireString("format", StockBackupErrorCode.INVALID_FORMAT)
        if (format != StockBackupFormat.FORMAT_ID) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_FORMAT,
                "This file is not a Stock Tracker native backup (found format '$format')."
            )
        }

        val schemaVersion = root.requireInt("schemaVersion", StockBackupErrorCode.INVALID_SCHEMA)
        if (schemaVersion != StockBackupFormat.SCHEMA_VERSION) {
            throw StockBackupException(
                StockBackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported Stock Tracker backup schema version $schemaVersion (supported: ${StockBackupFormat.SCHEMA_VERSION})."
            )
        }

        val appIdentity = root.requireString("appIdentity", StockBackupErrorCode.INVALID_SCHEMA)
        if (appIdentity.isBlank() || appIdentity.length > 100) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Backup manifest has an invalid appIdentity."
            )
        }

        val createdAtEpochMs = root.requireLong("createdAtEpochMs", StockBackupErrorCode.INVALID_SCHEMA)
        if (createdAtEpochMs < 0L) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Backup createdAtEpochMs cannot be negative."
            )
        }

        val holdingsArray = root.requireArray("holdings", StockBackupErrorCode.INVALID_SCHEMA)
        if (holdingsArray.size > StockBackupFormat.MAX_HOLDINGS) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup contains too many holdings (${holdingsArray.size} > ${StockBackupFormat.MAX_HOLDINGS})."
            )
        }
        val rawHoldings = mutableListOf<StockHolding>()
        val holdingIds = LinkedHashSet<Int>(holdingsArray.size)
        for (index in holdingsArray.indices) {
            val obj = holdingsArray[index] as? JsonObject ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding at index $index must be a JSON object."
            )
            val holding = parseHolding(obj, index)
            if (!holdingIds.add(holding.id)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_HOLDING,
                    "Backup contains duplicate holding ID ${holding.id}."
                )
            }
            rawHoldings += holding
        }

        val transactionsArray = root.requireArray("transactions", StockBackupErrorCode.INVALID_SCHEMA)
        if (transactionsArray.size > StockBackupFormat.MAX_TRANSACTIONS) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup contains too many transactions (${transactionsArray.size} > ${StockBackupFormat.MAX_TRANSACTIONS})."
            )
        }
        val transactions = mutableListOf<StockTransaction>()
        val transactionIds = LinkedHashSet<Int>(transactionsArray.size)
        for (index in transactionsArray.indices) {
            val obj = transactionsArray[index] as? JsonObject ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction at index $index must be a JSON object."
            )
            val tx = parseTransaction(obj, index)
            if (!transactionIds.add(tx.id)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_TRANSACTION,
                    "Backup contains duplicate transaction ID ${tx.id}."
                )
            }
            if (tx.holdingId !in holdingIds) {
                throw StockBackupException(
                    StockBackupErrorCode.REFERENTIAL_INTEGRITY,
                    "Transaction ${tx.id} references unknown holding ID ${tx.holdingId}."
                )
            }
            transactions += tx
        }

        val countersObj = root.requireObject("counters", StockBackupErrorCode.INVALID_SCHEMA)
        val nextHoldingId = countersObj.requireInt("nextHoldingId", StockBackupErrorCode.INVALID_SCHEMA)
        val nextTransactionId = countersObj.requireInt("nextTransactionId", StockBackupErrorCode.INVALID_SCHEMA)
        val minNextHoldingId = (rawHoldings.maxOfOrNull { it.id } ?: 0) + 1
        if (nextHoldingId < minNextHoldingId) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Backup nextHoldingId ($nextHoldingId) is smaller than required minimum ($minNextHoldingId)."
            )
        }
        val minNextTransactionId = (transactions.maxOfOrNull { it.id } ?: 0) + 1
        if (nextTransactionId < minNextTransactionId) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Backup nextTransactionId ($nextTransactionId) is smaller than required minimum ($minNextTransactionId)."
            )
        }

        val rawPreferencesObj = root["portablePreferences"]?.let { element ->
            element as? JsonObject ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_PREFERENCE,
                "portablePreferences must be a JSON object of string key/value pairs."
            )
        } ?: JsonObject(emptyMap())
        if (rawPreferencesObj.size > StockBackupFormat.MAX_PREFERENCES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "portablePreferences exceeds maximum key count (${StockBackupFormat.MAX_PREFERENCES})."
            )
        }
        val rawPreferences = LinkedHashMap<String, String>(rawPreferencesObj.size)
        rawPreferencesObj.entries.sortedBy { it.key }.forEach { (key, element) ->
            if (key.isBlank() || key.length > StockBackupFormat.MAX_PREFERENCE_KEY_LENGTH) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_PREFERENCE,
                    "Invalid preference key length for '$key'."
                )
            }
            val prim = element as? JsonPrimitive
            if (prim == null || !prim.isString) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_PREFERENCE,
                    "Portable preference '$key' must have a JSON string value."
                )
            }
            val value = prim.content
            if (value.length > StockBackupFormat.MAX_PREFERENCE_VALUE_LENGTH) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Portable preference '$key' exceeds maximum value length (${StockBackupFormat.MAX_PREFERENCE_VALUE_LENGTH})."
                )
            }
            rawPreferences[key] = value
        }

        val imageManifestArray = root["customImageManifest"]?.let { element ->
            element as? JsonArray ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "customImageManifest must be a JSON array."
            )
        } ?: JsonArray(emptyList())
        if (imageManifestArray.size > StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup declares too many custom images (${imageManifestArray.size} > ${StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT})."
            )
        }
        val declaredImages = mutableListOf<StockBackupImageManifestEntry>()
        val imageHoldingIds = LinkedHashSet<Int>(imageManifestArray.size)
        val imageEntryNames = LinkedHashSet<String>(imageManifestArray.size)
        var declaredTotalImageBytes = 0L
        for (index in imageManifestArray.indices) {
            val obj = imageManifestArray[index] as? JsonObject ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "customImageManifest[$index] must be a JSON object."
            )
            val entry = parseImageManifestEntry(obj, index)
            if (entry.holdingId !in holdingIds) {
                throw StockBackupException(
                    StockBackupErrorCode.REFERENTIAL_INTEGRITY,
                    "Custom image entry '${entry.entryName}' references missing holding ID ${entry.holdingId}."
                )
            }
            if (!imageHoldingIds.add(entry.holdingId)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Duplicate custom image entry for holding ID ${entry.holdingId}."
                )
            }
            if (!imageEntryNames.add(entry.entryName)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Duplicate custom image archive path '${entry.entryName}'."
                )
            }
            declaredTotalImageBytes += entry.byteSize.toLong()
            if (declaredTotalImageBytes > StockBackupFormat.MAX_TOTAL_IMAGE_BYTES) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Declared custom images exceed total size limit (${StockBackupFormat.MAX_TOTAL_IMAGE_BYTES} bytes)."
                )
            }
            declaredImages += entry
        }

        if (!allowDeclaredImages && declaredImages.isNotEmpty()) {
            throw StockBackupException(
                StockBackupErrorCode.CORRUPT_ARCHIVE,
                "This JSON manifest references ${declaredImages.size} bundled custom image(s). Import the full .zip backup archive instead."
            )
        }

        val integrityObj = root.requireObject("integrity", StockBackupErrorCode.INVALID_SCHEMA)
        val algorithm = integrityObj.requireString("algorithm", StockBackupErrorCode.INVALID_SCHEMA)
        if (!algorithm.equals(StockBackupFormat.INTEGRITY_ALGORITHM, ignoreCase = false)) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_SCHEMA,
                "Unsupported integrity algorithm '$algorithm'."
            )
        }
        val expectedFingerprint = integrityObj.requireString("contentFingerprint", StockBackupErrorCode.INVALID_SCHEMA)
            .lowercase(Locale.US)
        if (!sha256HexPattern.matches(expectedFingerprint)) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup integrity fingerprint is malformed."
            )
        }

        val sortedRawHoldings = rawHoldings.sortedBy { it.id }
        val sortedTransactions = transactions.sortedWith(
            compareBy<StockTransaction> { it.date }.thenBy { it.id }
        )
        val sortedDeclaredImages = declaredImages.sortedBy { it.holdingId }
        val actualFingerprint = StockBackupIntegrity.sha256Hex(
            compactJson.encodeToString(
                JsonObject.serializer(),
                buildCanonicalPayloadObject(
                    format = format,
                    appIdentity = appIdentity,
                    schemaVersion = schemaVersion,
                    holdings = sortedRawHoldings,
                    transactions = sortedTransactions,
                    nextHoldingId = nextHoldingId,
                    nextTransactionId = nextTransactionId,
                    preferences = rawPreferences,
                    imageManifestEntries = sortedDeclaredImages,
                )
            )
        )
        if (actualFingerprint != expectedFingerprint) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "Backup integrity check failed: content fingerprint mismatch. Nothing was restored."
            )
        }

        // Sanitize after checksum verification so untrusted backups can never blindly restore
        // non-portable thumbnail URIs or non-allowlisted / sensitive / URI-bearing preferences.
        val strippedThumbnailHoldingIds = LinkedHashSet<Int>()
        val sanitizedHoldings = sortedRawHoldings.map { holding ->
            if (StockBackupPreferencesPolicy.isPortableThumbnailUrl(holding.customThumbnailUrl)) {
                holding
            } else {
                strippedThumbnailHoldingIds += holding.id
                holding.copy(customThumbnailUrl = "")
            }
        }
        val (safePreferences, skippedPreferenceKeys) = StockBackupPreferencesPolicy.partitionForRestore(rawPreferences)

        val backup = StockPortfolioBackup(
            schemaVersion = schemaVersion,
            format = format,
            appIdentity = appIdentity,
            createdAtEpochMs = createdAtEpochMs,
            holdings = sanitizedHoldings,
            transactions = sortedTransactions,
            nextHoldingId = nextHoldingId,
            nextTransactionId = nextTransactionId,
            portablePreferences = safePreferences,
            customImages = emptyMap(),
        )

        return DecodedStockManifest(
            backup = backup,
            declaredImages = sortedDeclaredImages,
            manifestSha256 = manifestSha256,
            contentFingerprint = actualFingerprint,
            skippedPreferenceKeys = skippedPreferenceKeys,
            strippedThumbnailHoldingIds = strippedThumbnailHoldingIds,
        )
    }

    private fun validateHolding(
        holding: StockHolding,
        allowNonPortableThumbnailUrl: Boolean,
    ) {
        if (holding.id <= 0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ID must be positive (got ${holding.id})."
            )
        }
        val trimmedSymbol = holding.symbol.trim()
        if (trimmedSymbol.isBlank() || trimmedSymbol.length > StockBackupFormat.MAX_SYMBOL_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} has an invalid symbol."
            )
        }
        if (!holding.shares.isFinite() || holding.shares < 0.0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} (${trimmedSymbol}) has invalid shares (${holding.shares})."
            )
        }
        if (!holding.buyPrice.isFinite() || holding.buyPrice < 0.0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} (${trimmedSymbol}) has invalid buyPrice (${holding.buyPrice})."
            )
        }
        if (holding.collectionName.length > StockBackupFormat.MAX_COLLECTION_NAME_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} collectionName exceeds maximum length."
            )
        }
        if (holding.companyName.length > StockBackupFormat.MAX_COMPANY_NAME_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} companyName exceeds maximum length."
            )
        }
        if (holding.sourceName.length > StockBackupFormat.MAX_SOURCE_NAME_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} sourceName exceeds maximum length."
            )
        }
        if (holding.notes.length > StockBackupFormat.MAX_NOTES_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} notes exceed maximum length (${StockBackupFormat.MAX_NOTES_LENGTH})."
            )
        }
        if (holding.customThumbnailUrl.length > StockBackupFormat.MAX_THUMBNAIL_URL_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} customThumbnailUrl exceeds maximum length."
            )
        }
        if (!allowNonPortableThumbnailUrl &&
            !StockBackupPreferencesPolicy.isPortableThumbnailUrl(holding.customThumbnailUrl)
        ) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} contains a non-portable customThumbnailUrl. Bundle local images in customImages instead."
            )
        }
        if (!holding.cashInterestRatePercent.isFinite() ||
            holding.cashInterestRatePercent < 0.0 ||
            holding.cashInterestRatePercent > StockBackupFormat.MAX_CASH_INTEREST_RATE_PERCENT
        ) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} has invalid cashInterestRatePercent (${holding.cashInterestRatePercent})."
            )
        }
        if (holding.rating !in 0..5) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} rating must be in 0..5 (got ${holding.rating})."
            )
        }
        if (holding.addedAt.length > StockBackupFormat.MAX_TIMESTAMP_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding ${holding.id} addedAt exceeds maximum length."
            )
        }
    }

    private fun validateTransaction(tx: StockTransaction) {
        if (tx.id <= 0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction ID must be positive (got ${tx.id}). Synthetic transactions must not be written."
            )
        }
        if (tx.holdingId <= 0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction ${tx.id} must reference a positive holdingId (got ${tx.holdingId})."
            )
        }
        if (!tx.shares.isFinite() || tx.shares <= 0.0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction ${tx.id} shares must be finite and greater than zero (got ${tx.shares})."
            )
        }
        if (!tx.price.isFinite() || tx.price < 0.0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction ${tx.id} price must be finite and non-negative (got ${tx.price})."
            )
        }
        if (!tx.fees.isFinite() || tx.fees < 0.0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction ${tx.id} fees must be finite and non-negative (got ${tx.fees})."
            )
        }
        if (tx.createdAt.length > StockBackupFormat.MAX_TIMESTAMP_LENGTH) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction ${tx.id} createdAt exceeds maximum length."
            )
        }
        tx.settlementCurrency?.let { code ->
            val trimmed = code.trim()
            if (trimmed.isBlank() || trimmed.length > 8) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_TRANSACTION,
                    "Transaction ${tx.id} has invalid settlementCurrency '$code'."
                )
            }
        }
        tx.settlementFxRate?.let { rate ->
            if (!rate.isFinite() || rate <= 0.0) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_TRANSACTION,
                    "Transaction ${tx.id} settlementFxRate must be finite and greater than zero (got $rate)."
                )
            }
        }
    }

    private fun validatePortablePreferencesForEncode(preferences: Map<String, String>) {
        if (preferences.size > StockBackupFormat.MAX_PREFERENCES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup exceeds maximum preference count (${StockBackupFormat.MAX_PREFERENCES})."
            )
        }
        preferences.forEach { (key, value) ->
            if (!StockBackupPreferencesPolicy.isAllowedKey(key)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_PREFERENCE,
                    "Preference key '$key' is not an allowlisted portable Stock Tracker preference."
                )
            }
            if (!StockBackupPreferencesPolicy.isSafePortableValue(value)) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_PREFERENCE,
                    "Preference '$key' contains an unsafe or oversized value."
                )
            }
        }
    }

    private fun validateCustomImages(
        images: Map<Int, StockBackupCustomImage>,
        holdingIds: Set<Int>,
    ) {
        if (images.size > StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "Backup exceeds maximum custom image count (${StockBackupFormat.MAX_CUSTOM_IMAGE_COUNT})."
            )
        }
        var totalBytes = 0L
        images.forEach { (keyHoldingId, image) ->
            if (keyHoldingId != image.holdingId) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Custom image map key ($keyHoldingId) does not match image.holdingId (${image.holdingId})."
                )
            }
            if (image.holdingId !in holdingIds) {
                throw StockBackupException(
                    StockBackupErrorCode.REFERENTIAL_INTEGRITY,
                    "Custom image references missing holding ID ${image.holdingId}."
                )
            }
            if (image.bytes.isEmpty()) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Custom image for holding ${image.holdingId} is empty."
                )
            }
            if (image.bytes.size > StockBackupFormat.MAX_SINGLE_IMAGE_BYTES) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Custom image for holding ${image.holdingId} exceeds maximum size (${StockBackupFormat.MAX_SINGLE_IMAGE_BYTES} bytes)."
                )
            }
            totalBytes += image.bytes.size.toLong()
            if (totalBytes > StockBackupFormat.MAX_TOTAL_IMAGE_BYTES) {
                throw StockBackupException(
                    StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                    "Total custom image size exceeds limit (${StockBackupFormat.MAX_TOTAL_IMAGE_BYTES} bytes)."
                )
            }
            val detected = StockBackupImageFormat.detect(image.bytes) ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "Custom image for holding ${image.holdingId} is not a supported raster image (PNG, JPEG, WEBP, GIF)."
            )
            val declared = StockBackupImageFormat.fromMimeAndExtension(image.mimeType, image.extension)
            if (declared == null || declared != detected) {
                throw StockBackupException(
                    StockBackupErrorCode.INVALID_IMAGE,
                    "Custom image for holding ${image.holdingId} header (${detected.mimeType}) does not match metadata (${image.mimeType}, .${image.extension})."
                )
            }
            if (!safeImageEntryPattern.matches(image.archiveEntryName)) {
                throw StockBackupException(
                    StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                    "Unsafe image archive entry name '${image.archiveEntryName}'."
                )
            }
            val actualSha = StockBackupIntegrity.sha256Hex(image.bytes)
            if (!image.sha256.equals(actualSha, ignoreCase = false)) {
                throw StockBackupException(
                    StockBackupErrorCode.CHECKSUM_MISMATCH,
                    "Custom image SHA-256 mismatch for holding ${image.holdingId}."
                )
            }
        }
    }

    private fun parseHolding(obj: JsonObject, index: Int): StockHolding {
        val id = obj.requireInt("id", StockBackupErrorCode.INVALID_HOLDING)
        val rawSymbol = obj.requireString("symbol", StockBackupErrorCode.INVALID_HOLDING).trim()
        if (rawSymbol.isBlank()) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding at index $index has a blank symbol."
            )
        }
        val symbol = StockRepository.normalizeSymbol(rawSymbol)
        val shares = normalizeZeroDouble(obj.requireDouble("shares", StockBackupErrorCode.INVALID_HOLDING))
        val buyPrice = normalizeZeroDouble(obj.requireDouble("buyPrice", StockBackupErrorCode.INVALID_HOLDING))
        val collectionName = obj.requireString("collectionName", StockBackupErrorCode.INVALID_HOLDING)
        val companyName = obj.requireString("companyName", StockBackupErrorCode.INVALID_HOLDING)
        val sourceName = obj.optString("sourceName", "", StockBackupErrorCode.INVALID_HOLDING)
        val notes = obj.optString("notes", "", StockBackupErrorCode.INVALID_HOLDING)
        val customThumbnailUrl = obj.optString("customThumbnailUrl", "", StockBackupErrorCode.INVALID_HOLDING)
        val cashInterestRatePercent = normalizeZeroDouble(
            obj.optDouble("cashInterestRatePercent", 0.0, StockBackupErrorCode.INVALID_HOLDING)
        )
        val rawCadence = obj.optString("cashInterestCadence", CashInterestCadence.YEARLY.name, StockBackupErrorCode.INVALID_HOLDING)
            .trim()
            .uppercase(Locale.US)
        val cashInterestCadence = CashInterestCadence.entries.firstOrNull { it.name == rawCadence }
            ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_HOLDING,
                "Holding $id has unknown cashInterestCadence '$rawCadence'."
            )
        val cashInterestCompound = obj.optBoolean("cashInterestCompound", true, StockBackupErrorCode.INVALID_HOLDING)
        val rating = obj.requireInt("rating", StockBackupErrorCode.INVALID_HOLDING)
        val pinned = obj.requireBoolean("pinned", StockBackupErrorCode.INVALID_HOLDING)
        val addedAt = obj.requireString("addedAt", StockBackupErrorCode.INVALID_HOLDING)

        return StockHolding(
            id = id,
            symbol = symbol,
            shares = shares,
            buyPrice = buyPrice,
            collectionName = collectionName,
            companyName = companyName,
            sourceName = sourceName,
            notes = notes,
            customThumbnailUrl = customThumbnailUrl,
            cashInterestRatePercent = cashInterestRatePercent,
            cashInterestCadence = cashInterestCadence,
            cashInterestCompound = cashInterestCompound,
            rating = rating,
            pinned = pinned,
            addedAt = addedAt,
        ).also { validateHolding(it, allowNonPortableThumbnailUrl = true) }
    }

    private fun parseTransaction(obj: JsonObject, index: Int): StockTransaction {
        val id = obj.requireInt("id", StockBackupErrorCode.INVALID_TRANSACTION)
        val holdingId = obj.requireInt("holdingId", StockBackupErrorCode.INVALID_TRANSACTION)
        val rawType = obj.requireString("type", StockBackupErrorCode.INVALID_TRANSACTION)
            .trim()
            .uppercase(Locale.US)
        val type = StockTransactionType.entries.firstOrNull { it.name == rawType }
            ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction at index $index has unknown type '$rawType'."
            )
        val shares = normalizeZeroDouble(obj.requireDouble("shares", StockBackupErrorCode.INVALID_TRANSACTION))
        val price = normalizeZeroDouble(obj.requireDouble("price", StockBackupErrorCode.INVALID_TRANSACTION))
        val fees = normalizeZeroDouble(obj.requireDouble("fees", StockBackupErrorCode.INVALID_TRANSACTION))
        val rawDate = obj.requireString("date", StockBackupErrorCode.INVALID_TRANSACTION).trim()
        val date = try {
            val parsed = LocalDate.parse(rawDate, DateTimeFormatter.ISO_LOCAL_DATE)
            if (parsed.toString() != rawDate) {
                throw IllegalArgumentException("Non-canonical ISO date '$rawDate'")
            }
            parsed
        } catch (exc: Exception) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_TRANSACTION,
                "Transaction $id has invalid ISO date '$rawDate'.",
                exc
            )
        }
        val createdAt = obj.requireString("createdAt", StockBackupErrorCode.INVALID_TRANSACTION)
        val settlementCurrency = obj.optString("settlementCurrency", "", StockBackupErrorCode.INVALID_TRANSACTION)
            .trim()
            .uppercase(Locale.US)
            .ifBlank { null }
        val settlementFxRate = if (obj.containsKey("settlementFxRate") && obj["settlementFxRate"] !is JsonNull) {
            obj.requireDouble("settlementFxRate", StockBackupErrorCode.INVALID_TRANSACTION)
                .takeIf { it.isFinite() && it > 0.0 }
                ?: throw StockBackupException(
                    StockBackupErrorCode.INVALID_TRANSACTION,
                    "Transaction $id has invalid settlementFxRate."
                )
        } else {
            null
        }

        return StockTransaction(
            id = id,
            holdingId = holdingId,
            type = type,
            shares = shares,
            price = price,
            date = date,
            fees = fees,
            createdAt = createdAt,
            settlementCurrency = settlementCurrency,
            settlementFxRate = settlementFxRate,
        ).also(::validateTransaction)
    }

    private fun parseImageManifestEntry(obj: JsonObject, index: Int): StockBackupImageManifestEntry {
        val holdingId = obj.requireInt("holdingId", StockBackupErrorCode.INVALID_IMAGE)
        if (holdingId <= 0) {
            throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "customImageManifest[$index] holdingId must be positive."
            )
        }
        val entryName = obj.requireString("entryName", StockBackupErrorCode.INVALID_IMAGE)
        if (!safeImageEntryPattern.matches(entryName)) {
            throw StockBackupException(
                StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                "customImageManifest[$index] has unsafe archive entry name '$entryName'."
            )
        }
        val mimeType = obj.requireString("mimeType", StockBackupErrorCode.INVALID_IMAGE).trim().lowercase(Locale.US)
        val extension = obj.requireString("extension", StockBackupErrorCode.INVALID_IMAGE).trim().lowercase(Locale.US)
        val format = StockBackupImageFormat.fromMimeAndExtension(mimeType, extension)
            ?: throw StockBackupException(
                StockBackupErrorCode.INVALID_IMAGE,
                "customImageManifest[$index] has unsupported image type ($mimeType / .$extension)."
            )
        val expectedEntryName = "${StockBackupFormat.IMAGES_DIR_PREFIX}holding_${holdingId}.${format.extension}"
        if (entryName != expectedEntryName) {
            throw StockBackupException(
                StockBackupErrorCode.UNSAFE_ARCHIVE_ENTRY,
                "customImageManifest[$index] entryName '$entryName' does not match expected '$expectedEntryName'."
            )
        }
        val byteSize = obj.requireInt("byteSize", StockBackupErrorCode.INVALID_IMAGE)
        if (byteSize <= 0 || byteSize > StockBackupFormat.MAX_SINGLE_IMAGE_BYTES) {
            throw StockBackupException(
                StockBackupErrorCode.SIZE_LIMIT_EXCEEDED,
                "customImageManifest[$index] byteSize ($byteSize) is out of allowed bounds."
            )
        }
        val sha256 = obj.requireString("sha256", StockBackupErrorCode.INVALID_IMAGE).lowercase(Locale.US)
        if (!sha256HexPattern.matches(sha256)) {
            throw StockBackupException(
                StockBackupErrorCode.CHECKSUM_MISMATCH,
                "customImageManifest[$index] has malformed SHA-256 digest."
            )
        }
        return StockBackupImageManifestEntry(
            holdingId = holdingId,
            entryName = entryName,
            mimeType = format.mimeType,
            extension = format.extension,
            byteSize = byteSize,
            sha256 = sha256,
        )
    }

    private fun buildCanonicalPayloadObject(
        format: String,
        appIdentity: String,
        schemaVersion: Int,
        holdings: List<StockHolding>,
        transactions: List<StockTransaction>,
        nextHoldingId: Int,
        nextTransactionId: Int,
        preferences: Map<String, String>,
        imageManifestEntries: List<StockBackupImageManifestEntry>,
    ): JsonObject = buildJsonObject {
        put("format", format)
        put("appIdentity", appIdentity)
        put("schemaVersion", schemaVersion)
        put("counters", buildJsonObject {
            put("nextHoldingId", nextHoldingId)
            put("nextTransactionId", nextTransactionId)
        })
        put("holdings", buildHoldingsArray(holdings))
        put("transactions", buildTransactionsArray(transactions))
        put("portablePreferences", buildPreferencesObject(preferences))
        put("customImageManifest", buildImageManifestArray(imageManifestEntries))
    }

    private fun buildHoldingsArray(holdings: List<StockHolding>): JsonArray = buildJsonArray {
        holdings.forEach { holding ->
            add(buildJsonObject {
                put("id", holding.id)
                put("symbol", StockRepository.normalizeSymbol(holding.symbol.trim()))
                put("shares", normalizeZeroDouble(holding.shares))
                put("buyPrice", normalizeZeroDouble(holding.buyPrice))
                put("collectionName", holding.collectionName)
                put("companyName", holding.companyName)
                put("sourceName", holding.sourceName)
                put("notes", holding.notes)
                put("customThumbnailUrl", holding.customThumbnailUrl)
                put("cashInterestRatePercent", normalizeZeroDouble(holding.cashInterestRatePercent))
                put("cashInterestCadence", holding.cashInterestCadence.name)
                put("cashInterestCompound", holding.cashInterestCompound)
                put("rating", holding.rating)
                put("pinned", holding.pinned)
                put("addedAt", holding.addedAt)
            })
        }
    }

    private fun buildTransactionsArray(transactions: List<StockTransaction>): JsonArray = buildJsonArray {
        transactions.forEach { tx ->
            add(buildJsonObject {
                put("id", tx.id)
                put("holdingId", tx.holdingId)
                put("type", tx.type.name)
                put("shares", normalizeZeroDouble(tx.shares))
                put("price", normalizeZeroDouble(tx.price))
                put("date", tx.date.toString())
                put("fees", normalizeZeroDouble(tx.fees))
                put("createdAt", tx.createdAt)
                tx.settlementCurrency?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }?.let {
                    put("settlementCurrency", it)
                }
                tx.settlementFxRate?.takeIf { it.isFinite() && it > 0.0 }?.let {
                    put("settlementFxRate", it)
                }
            })
        }
    }

    private fun buildPreferencesObject(preferences: Map<String, String>): JsonObject = buildJsonObject {
        preferences.entries.sortedBy { it.key }.forEach { (key, value) ->
            put(key, value)
        }
    }

    private fun buildImageManifestArray(entries: List<StockBackupImageManifestEntry>): JsonArray = buildJsonArray {
        entries.forEach { entry ->
            add(buildJsonObject {
                put("holdingId", entry.holdingId)
                put("entryName", entry.entryName)
                put("mimeType", entry.mimeType)
                put("extension", entry.extension)
                put("byteSize", entry.byteSize)
                put("sha256", entry.sha256)
            })
        }
    }
}

private fun JsonObject.requireString(key: String, errorCode: StockBackupErrorCode): String {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required string field '$key'.")
    val prim = element as? JsonPrimitive
    if (prim == null || !prim.isString) {
        throw StockBackupException(errorCode, "Field '$key' must be a JSON string.")
    }
    return prim.content
}

private fun JsonObject.optString(key: String, default: String, errorCode: StockBackupErrorCode): String {
    val element = this[key] ?: return default
    if (element is JsonNull) return default
    val prim = element as? JsonPrimitive
    if (prim == null || !prim.isString) {
        throw StockBackupException(errorCode, "Field '$key' must be a JSON string.")
    }
    return prim.content
}

private fun JsonObject.requireInt(key: String, errorCode: StockBackupErrorCode): Int {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required integer field '$key'.")
    return element.toStrictInt(key, errorCode)
}

private fun JsonObject.requireLong(key: String, errorCode: StockBackupErrorCode): Long {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required integer field '$key'.")
    val prim = element as? JsonPrimitive
    if (prim == null || prim.isString || prim is JsonNull) {
        throw StockBackupException(errorCode, "Field '$key' must be a JSON integer.")
    }
    return prim.content.toLongOrNull()
        ?: throw StockBackupException(errorCode, "Field '$key' must be a valid 64-bit integer.")
}

private fun JsonObject.requireDouble(key: String, errorCode: StockBackupErrorCode): Double {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required numeric field '$key'.")
    return element.toStrictDouble(key, errorCode)
}

private fun JsonObject.optDouble(key: String, default: Double, errorCode: StockBackupErrorCode): Double {
    val element = this[key] ?: return default
    if (element is JsonNull) return default
    return element.toStrictDouble(key, errorCode)
}

private fun JsonObject.requireBoolean(key: String, errorCode: StockBackupErrorCode): Boolean {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required boolean field '$key'.")
    return element.toStrictBoolean(key, errorCode)
}

private fun JsonObject.optBoolean(key: String, default: Boolean, errorCode: StockBackupErrorCode): Boolean {
    val element = this[key] ?: return default
    if (element is JsonNull) return default
    return element.toStrictBoolean(key, errorCode)
}

private fun JsonObject.requireArray(key: String, errorCode: StockBackupErrorCode): JsonArray {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required array field '$key'.")
    return element as? JsonArray ?: throw StockBackupException(errorCode, "Field '$key' must be a JSON array.")
}

private fun JsonObject.requireObject(key: String, errorCode: StockBackupErrorCode): JsonObject {
    val element = this[key] ?: throw StockBackupException(errorCode, "Missing required object field '$key'.")
    return element as? JsonObject ?: throw StockBackupException(errorCode, "Field '$key' must be a JSON object.")
}

private fun JsonElement.toStrictInt(key: String, errorCode: StockBackupErrorCode): Int {
    val prim = this as? JsonPrimitive
    if (prim == null || prim.isString || prim is JsonNull) {
        throw StockBackupException(errorCode, "Field '$key' must be a JSON integer.")
    }
    return prim.content.toIntOrNull()
        ?: throw StockBackupException(errorCode, "Field '$key' must be a valid 32-bit integer.")
}

private fun JsonElement.toStrictDouble(key: String, errorCode: StockBackupErrorCode): Double {
    val prim = this as? JsonPrimitive
    if (prim == null || prim.isString || prim is JsonNull) {
        throw StockBackupException(errorCode, "Field '$key' must be a JSON number.")
    }
    val parsed = prim.content.toDoubleOrNull()
        ?: throw StockBackupException(errorCode, "Field '$key' must be a valid number.")
    if (!parsed.isFinite()) {
        throw StockBackupException(errorCode, "Field '$key' must be finite.")
    }
    return parsed
}

private fun JsonElement.toStrictBoolean(key: String, errorCode: StockBackupErrorCode): Boolean {
    val prim = this as? JsonPrimitive
    if (prim == null || prim.isString || prim is JsonNull) {
        throw StockBackupException(errorCode, "Field '$key' must be a JSON boolean.")
    }
    return when (prim.content) {
        "true" -> true
        "false" -> false
        else -> throw StockBackupException(errorCode, "Field '$key' must be true or false.")
    }
}
