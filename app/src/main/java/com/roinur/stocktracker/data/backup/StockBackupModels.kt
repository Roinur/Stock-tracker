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

import java.net.URI
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object StockBackupFormat {
    const val FORMAT_ID = "com.roinur.stocktracker.backup"
    val ACCEPTED_FORMAT_IDS: Set<String> = setOf(
        FORMAT_ID,
        "com.example.saucestocktracker.backup",
    )
    const val APP_IDENTITY = "Stock Tracker"
    const val SCHEMA_VERSION = 1

    const val ARCHIVE_EXTENSION = ".stbackup.zip"
    const val ARCHIVE_MIME_TYPE = "application/zip"
    const val JSON_MIME_TYPE = "application/json"

    const val MANIFEST_ENTRY_NAME = "stock_backup.json"
    const val INTEGRITY_ENTRY_NAME = "integrity.json"
    const val IMAGES_DIR_PREFIX = "images/"
    const val INTEGRITY_ALGORITHM = "SHA-256"

    const val MAX_ARCHIVE_COMPRESSED_BYTES = 32L * 1024L * 1024L
    const val MAX_ARCHIVE_UNCOMPRESSED_BYTES = 48L * 1024L * 1024L
    const val MAX_MANIFEST_JSON_BYTES = 16 * 1024 * 1024
    const val MAX_INTEGRITY_JSON_BYTES = 256 * 1024
    const val MAX_ARCHIVE_ENTRY_COUNT = 512

    const val MAX_HOLDINGS = 5_000
    const val MAX_TRANSACTIONS = 100_000

    const val MAX_CUSTOM_IMAGE_COUNT = 256
    const val MAX_SINGLE_IMAGE_BYTES = 4 * 1024 * 1024
    const val MAX_TOTAL_IMAGE_BYTES = 32L * 1024L * 1024L

    const val MAX_PREFERENCES = 64
    const val MAX_PREFERENCE_KEY_LENGTH = 128
    const val MAX_PREFERENCE_VALUE_LENGTH = 4_096

    const val MAX_SYMBOL_LENGTH = 64
    const val MAX_COLLECTION_NAME_LENGTH = 200
    const val MAX_COMPANY_NAME_LENGTH = 500
    const val MAX_SOURCE_NAME_LENGTH = 500
    const val MAX_NOTES_LENGTH = 20_000
    const val MAX_THUMBNAIL_URL_LENGTH = 2_048
    const val MAX_TIMESTAMP_LENGTH = 64
    const val MAX_CASH_INTEREST_RATE_PERCENT = 1_000.0

    private val FILENAME_TIMESTAMP_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)

    fun defaultBackupFilename(now: LocalDateTime = LocalDateTime.now()): String {
        return "stocktracker_backup_${now.format(FILENAME_TIMESTAMP_FORMAT)}$ARCHIVE_EXTENSION"
    }
}

enum class StockBackupContainerFormat {
    ZIP_ARCHIVE,
    NATIVE_JSON,
}

enum class StockBackupErrorCode {
    INVALID_FORMAT,
    UNSUPPORTED_VERSION,
    CORRUPT_ARCHIVE,
    CHECKSUM_MISMATCH,
    SIZE_LIMIT_EXCEEDED,
    INVALID_SCHEMA,
    INVALID_HOLDING,
    INVALID_TRANSACTION,
    REFERENTIAL_INTEGRITY,
    INVALID_PREFERENCE,
    INVALID_IMAGE,
    UNSAFE_ARCHIVE_ENTRY,
}

class StockBackupException(
    val code: StockBackupErrorCode,
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)

enum class StockBackupImageFormat(
    val mimeType: String,
    val extension: String,
) {
    PNG("image/png", "png"),
    JPEG("image/jpeg", "jpg"),
    WEBP("image/webp", "webp"),
    GIF("image/gif", "gif"),
    ;

    companion object {
        private val PNG_MAGIC = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        private val GIF87A_MAGIC = "GIF87a".toByteArray(Charsets.US_ASCII)
        private val GIF89A_MAGIC = "GIF89a".toByteArray(Charsets.US_ASCII)
        private val RIFF_MAGIC = "RIFF".toByteArray(Charsets.US_ASCII)
        private val WEBP_MAGIC = "WEBP".toByteArray(Charsets.US_ASCII)

        fun detect(bytes: ByteArray): StockBackupImageFormat? {
            if (bytes.size >= 8 && bytes.startsWith(PNG_MAGIC)) {
                return PNG
            }
            if (bytes.size >= 4 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
            ) {
                return JPEG
            }
            if (bytes.size >= 12 &&
                bytes.startsWith(RIFF_MAGIC) &&
                bytes.matchesAt(8, WEBP_MAGIC)
            ) {
                return WEBP
            }
            if (bytes.size >= 6 && (bytes.startsWith(GIF87A_MAGIC) || bytes.startsWith(GIF89A_MAGIC))) {
                return GIF
            }
            return null
        }

        fun fromMimeAndExtension(mimeType: String, extension: String): StockBackupImageFormat? {
            val normalizedMime = mimeType.trim().lowercase(Locale.US)
            val normalizedExt = extension.trim().lowercase(Locale.US).removePrefix(".")
            return entries.firstOrNull { format ->
                format.mimeType == normalizedMime &&
                    (format.extension == normalizedExt || (format == JPEG && normalizedExt == "jpeg"))
            }
        }

        private fun ByteArray.startsWith(prefix: ByteArray): Boolean {
            return matchesAt(0, prefix)
        }

        private fun ByteArray.matchesAt(offset: Int, expected: ByteArray): Boolean {
            if (offset < 0 || offset + expected.size > size) return false
            for (index in expected.indices) {
                if (this[offset + index] != expected[index]) return false
            }
            return true
        }
    }
}

data class StockBackupCustomImage(
    val holdingId: Int,
    val mimeType: String,
    val extension: String,
    val bytes: ByteArray,
    val sha256: String = StockBackupIntegrity.sha256Hex(bytes),
) {
    val byteSize: Int
        get() = bytes.size

    val archiveEntryName: String
        get() = "${StockBackupFormat.IMAGES_DIR_PREFIX}holding_${holdingId}.${extension.lowercase(Locale.US)}"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StockBackupCustomImage) return false
        return holdingId == other.holdingId &&
            mimeType == other.mimeType &&
            extension == other.extension &&
            sha256 == other.sha256 &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = holdingId
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + extension.hashCode()
        result = 31 * result + sha256.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }

    override fun toString(): String {
        return "StockBackupCustomImage(holdingId=$holdingId, mimeType=$mimeType, extension=$extension, byteSize=${bytes.size}, sha256=$sha256)"
    }
}

data class StockPortfolioBackup(
    val schemaVersion: Int = StockBackupFormat.SCHEMA_VERSION,
    val format: String = StockBackupFormat.FORMAT_ID,
    val appIdentity: String = StockBackupFormat.APP_IDENTITY,
    val createdAtEpochMs: Long,
    val holdings: List<StockHolding>,
    val transactions: List<StockTransaction>,
    val nextHoldingId: Int,
    val nextTransactionId: Int,
    val portablePreferences: Map<String, String> = emptyMap(),
    val customImages: Map<Int, StockBackupCustomImage> = emptyMap(),
) {
    companion object {
        /**
         * Builds a portable, lossless snapshot from live Stock Tracker state.
         *
         * - Preserves original holding IDs, zero-share/watchlist positions, cash terms,
         *   notes, ratings, pinned flags, and original addedAt timestamps verbatim.
         * - Drops synthetic negative-ID transactions (in-memory fallbacks / auto-dividends)
         *   when [dropSyntheticTransactions] is true so no purchase dates are synthesized.
         * - Strips device-local URIs (content://, file://, etc.) from customThumbnailUrl;
         *   their image bytes belong in [customImages].
         * - Filters [portablePreferences] through [StockBackupPreferencesPolicy.filterPortablePreferences].
         */
        fun create(
            holdings: List<StockHolding>,
            transactions: List<StockTransaction>,
            nextHoldingId: Int? = null,
            nextTransactionId: Int? = null,
            portablePreferences: Map<String, String> = emptyMap(),
            customImages: Map<Int, StockBackupCustomImage> = emptyMap(),
            createdAtEpochMs: Long = System.currentTimeMillis(),
            dropSyntheticTransactions: Boolean = true,
        ): StockPortfolioBackup {
            val sanitizedHoldings = holdings
                .map { holding ->
                    val cleanedThumbnail = holding.customThumbnailUrl.trim().let { candidate ->
                        if (StockBackupPreferencesPolicy.isPortableThumbnailUrl(candidate)) candidate else ""
                    }
                    holding.copy(
                        symbol = holding.symbol.trim().let { raw ->
                            if (raw.isBlank()) raw else StockRepository.normalizeSymbol(raw)
                        },
                        shares = normalizeZeroDouble(holding.shares),
                        buyPrice = normalizeZeroDouble(holding.buyPrice),
                        cashInterestRatePercent = normalizeZeroDouble(holding.cashInterestRatePercent),
                        customThumbnailUrl = cleanedThumbnail,
                    )
                }
                .sortedBy { it.id }

            val persistedTransactions = transactions
                .let { list -> if (dropSyntheticTransactions) list.filter { it.id > 0 } else list }
                .map { tx ->
                    tx.copy(
                        shares = normalizeZeroDouble(tx.shares),
                        price = normalizeZeroDouble(tx.price),
                        fees = normalizeZeroDouble(tx.fees),
                    )
                }
                .sortedWith(compareBy<StockTransaction> { it.date }.thenBy { it.id })

            val computedNextHoldingId = maxOf(
                nextHoldingId ?: 1,
                (sanitizedHoldings.maxOfOrNull { it.id } ?: 0) + 1
            ).coerceAtLeast(1)

            val computedNextTransactionId = maxOf(
                nextTransactionId ?: 1,
                (persistedTransactions.filter { it.id > 0 }.maxOfOrNull { it.id } ?: 0) + 1
            ).coerceAtLeast(1)

            val filteredPreferences = StockBackupPreferencesPolicy.filterPortablePreferences(portablePreferences)
            val orderedImages = customImages.entries
                .sortedBy { it.key }
                .associateTo(LinkedHashMap()) { it.key to it.value }

            return StockPortfolioBackup(
                schemaVersion = StockBackupFormat.SCHEMA_VERSION,
                format = StockBackupFormat.FORMAT_ID,
                appIdentity = StockBackupFormat.APP_IDENTITY,
                createdAtEpochMs = createdAtEpochMs,
                holdings = sanitizedHoldings,
                transactions = persistedTransactions,
                nextHoldingId = computedNextHoldingId,
                nextTransactionId = computedNextTransactionId,
                portablePreferences = filteredPreferences,
                customImages = orderedImages,
            )
        }
    }
}

data class StockBackupDecodeResult(
    val backup: StockPortfolioBackup,
    val containerFormat: StockBackupContainerFormat,
    val manifestSha256: String,
    val contentFingerprint: String,
    val skippedPreferenceKeys: List<String> = emptyList(),
    val strippedThumbnailHoldingIds: Set<Int> = emptySet(),
)

data class StockBackupWriteResult(
    val bytesWritten: Long,
    val manifestSha256: String,
    val contentFingerprint: String,
    val holdingCount: Int,
    val transactionCount: Int,
    val customImageCount: Int,
    val preferenceCount: Int,
)

object StockBackupIntegrity {
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(StockBackupFormat.INTEGRITY_ALGORITHM)
        return bytesToHex(digest.digest(bytes))
    }

    fun sha256Hex(text: String): String {
        return sha256Hex(text.toByteArray(Charsets.UTF_8))
    }

    internal fun bytesToHex(bytes: ByteArray): String {
        val out = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            out.append(HEX_CHARS[value ushr 4])
            out.append(HEX_CHARS[value and 0x0F])
        }
        return out.toString()
    }

    private const val HEX_CHARS = "0123456789abcdef"
}

/**
 * Explicit allowlist + defense-in-depth denylist for portable Stock Tracker preferences.
 * Guarantees account identifiers, secrets/PINs, bridge settings, and device-local URIs
 * are never exported or restored blindly.
 */
object StockBackupPreferencesPolicy {
    const val PREF_STOCK_DISPLAY_CURRENCY = "stock_display_currency"
    const val PREF_STOCK_TRANSACTION_CURRENCY = "stock_transaction_currency"
    const val PREF_STOCK_TRANSACTION_LAYOUT_MODE = "stock_transaction_layout_mode"
    const val PREF_STOCK_TAG_BREAKDOWN_MODE = "stock_tag_breakdown_mode"
    const val PREF_STOCK_COLLECTION_CYCLE_ORDER = "stock_collection_cycle_order"
    const val PREF_STOCK_ACTIVE_COLLECTION = "stock_active_collection"
    const val PREF_STOCK_CUSTOM_COLLECTIONS = "stock_custom_collections"
    const val PREF_STOCK_CHART_RANGE = "stock_chart_range"
    const val PREF_STOCK_ENTRY_SORT_RANGE = "stock_entry_sort_range"
    const val PREF_SELECTED_SYMBOL = "selected_symbol"
    const val PREF_THEME_MODE = "theme_mode"
    const val PREF_ACCENT_MODE = "accent_mode"
    const val PREF_SHOW_THUMBNAILS = "show_thumbnails"
    const val PREF_PURE_GALLERY_MODE = "pure_gallery_mode"
    const val PREF_GALLERY_COLUMNS = "gallery_columns"
    const val PREF_STOCK_EXTRA_DARK = "stock_extra_dark"
    const val PREF_HOME_SECTION_ORDER = "home_section_order"
    const val PREF_STOCK_HOLDINGS_SECTION_ORDER = "stock_holdings_section_order"
    const val PREF_ENTRY_PIN_PRIORITY = "entry_pin_priority"
    const val PREF_DEFAULT_ENTRY_SORT_FIELD = "default_entry_sort_field"
    const val PREF_DEFAULT_ENTRY_SORT_DIRECTION = "default_entry_sort_direction"
    const val PREF_DEFAULT_TAG_SORT_FIELD = "default_tag_sort_field"
    const val PREF_DEFAULT_TAG_SORT_DIRECTION = "default_tag_sort_direction"

    val ALLOWED_KEYS: Set<String> = linkedSetOf(
        PREF_STOCK_DISPLAY_CURRENCY,
        PREF_STOCK_TRANSACTION_CURRENCY,
        PREF_STOCK_TRANSACTION_LAYOUT_MODE,
        PREF_STOCK_TAG_BREAKDOWN_MODE,
        PREF_STOCK_COLLECTION_CYCLE_ORDER,
        PREF_STOCK_ACTIVE_COLLECTION,
        PREF_STOCK_CUSTOM_COLLECTIONS,
        PREF_STOCK_CHART_RANGE,
        PREF_STOCK_ENTRY_SORT_RANGE,
        PREF_SELECTED_SYMBOL,
        PREF_THEME_MODE,
        PREF_ACCENT_MODE,
        PREF_SHOW_THUMBNAILS,
        PREF_PURE_GALLERY_MODE,
        PREF_GALLERY_COLUMNS,
        PREF_STOCK_EXTRA_DARK,
        PREF_HOME_SECTION_ORDER,
        PREF_STOCK_HOLDINGS_SECTION_ORDER,
        PREF_ENTRY_PIN_PRIORITY,
        PREF_DEFAULT_ENTRY_SORT_FIELD,
        PREF_DEFAULT_ENTRY_SORT_DIRECTION,
        PREF_DEFAULT_TAG_SORT_FIELD,
        PREF_DEFAULT_TAG_SORT_DIRECTION,
    )

    private val SENSITIVE_KEY_TOKENS = listOf(
        "token",
        "secret",
        "password",
        "passwd",
        "pin_hash",
        "pin_salt",
        "salt",
        "hash",
        "auth",
        "oauth",
        "account",
        "email",
        "cookie",
        "session",
        "credential",
        "private",
        "api_key",
        "apikey",
        "uri",
        "url",
        "tree",
        "folder",
        "path",
        "file",
        "biometric",
        "app_lock",
        "bridge",
        "device",
    )

    private val FORBIDDEN_URI_SCHEME_PATTERN = Regex(
        "(?i)\\b(content|file|android\\.resource|javascript|data|intent)://"
    )

    private val FORBIDDEN_SCHEME_PREFIXES = listOf(
        "content:",
        "file:",
        "android.resource:",
        "javascript:",
        "data:",
        "intent:",
    )

    fun isForbiddenOrSensitiveKey(key: String): Boolean {
        val lower = key.trim().lowercase(Locale.US)
        if (lower.isBlank()) return true
        return SENSITIVE_KEY_TOKENS.any { token -> token in lower }
    }

    fun isAllowedKey(key: String): Boolean {
        val trimmed = key.trim()
        if (trimmed.isEmpty() || trimmed.length > StockBackupFormat.MAX_PREFERENCE_KEY_LENGTH) {
            return false
        }
        return trimmed in ALLOWED_KEYS && !isForbiddenOrSensitiveKey(trimmed)
    }

    fun isSafePortableValue(value: String): Boolean {
        if (value.length > StockBackupFormat.MAX_PREFERENCE_VALUE_LENGTH) return false
        if (value.indexOf('\u0000') >= 0) return false
        val trimmedLower = value.trim().lowercase(Locale.US)
        if (FORBIDDEN_SCHEME_PREFIXES.any { trimmedLower.startsWith(it) }) return false
        if (FORBIDDEN_URI_SCHEME_PATTERN.containsMatchIn(value)) return false
        return true
    }

    fun filterPortablePreferences(raw: Map<String, String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        raw.entries
            .sortedBy { it.key }
            .forEach { (key, value) ->
                if (isAllowedKey(key) && isSafePortableValue(value)) {
                    out[key] = value
                }
            }
        return out
    }

    fun partitionForRestore(raw: Map<String, String>): Pair<Map<String, String>, List<String>> {
        val allowed = LinkedHashMap<String, String>()
        val skipped = mutableListOf<String>()
        raw.entries
            .sortedBy { it.key }
            .forEach { (key, value) ->
                if (isAllowedKey(key) && isSafePortableValue(value)) {
                    allowed[key] = value
                } else {
                    skipped += key
                }
            }
        return allowed to skipped
    }

    /**
     * Only empty strings or portable http(s) URLs with a non-blank host are allowed
     * directly in holding.customThumbnailUrl. Device-local content:// or file:// URIs
     * must be transported as verified image bytes in [StockPortfolioBackup.customImages].
     */
    fun isPortableThumbnailUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length > StockBackupFormat.MAX_THUMBNAIL_URL_LENGTH) return false
        if (trimmed.indexOf('\u0000') >= 0) return false
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.US) ?: return false
        if (scheme != "http" && scheme != "https") return false
        return !parsed.host.isNullOrBlank()
    }
}

internal fun normalizeZeroDouble(value: Double): Double {
    return if (value == 0.0) 0.0 else value
}
