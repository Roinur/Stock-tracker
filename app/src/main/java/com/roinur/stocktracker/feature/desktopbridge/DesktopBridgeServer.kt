package com.roinur.stocktracker.feature.desktopbridge

import com.roinur.stocktracker.R
import com.example.saucetracker.widget.*
import com.roinur.stocktracker.app.*
import com.roinur.stocktracker.core.i18n.*
import com.roinur.stocktracker.core.media.*
import com.roinur.stocktracker.core.preferences.*
import com.roinur.stocktracker.core.security.*
import com.roinur.stocktracker.core.ui.*
import com.roinur.stocktracker.data.backup.*
import com.roinur.stocktracker.data.demo.*
import com.roinur.stocktracker.data.hub.*
import com.roinur.stocktracker.data.local.*
import com.roinur.stocktracker.data.market.*
import com.roinur.stocktracker.data.valuation.*
import com.roinur.stocktracker.feature.detail.*
import com.roinur.stocktracker.feature.overview.*
import com.roinur.stocktracker.feature.settings.*

import android.content.Context
import android.net.Uri
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.math.BigInteger
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.X509ExtendedKeyManager

data class DesktopBridgeState(
    val running: Boolean,
    val port: Int,
    val token: String,
    val baseUrl: String,
    val challengeCode: String
)

data class DesktopBridgeStartResult(
    val running: Boolean,
    val baseUrl: String,
    val message: String
)

class DesktopBridgeServer(
    private val appContext: Context,
    private val stockDataProvider: StockBridgeDataProvider,
    private val onScreenBlackoutChanged: (Boolean) -> Unit = {},
    private val onAccentModeChanged: (String) -> Unit = {},
    private val onChallengeCodeChanged: (String) -> Unit = {},
    private val currentAccentMode: () -> String = { "AUTO" },
    private val tlsDirectoryProvider: () -> File = { File(appContext.filesDir, TLS_DIRECTORY_NAME) }
) {
    companion object {
        private const val TLS_DIRECTORY_NAME = "desktop_bridge_tls"
        private const val TLS_KEYSTORE_FILE = "stock_bridge_tls.p12"
        private const val TLS_PASSWORD_FILE = "stock_bridge_tls.pass"
        private const val TLS_KEY_ALIAS = "stock_desktop_bridge"
        private const val TLS_CERTIFICATE_LIFETIME_MS = 10L * 365L * 24L * 60L * 60L * 1000L
    }

    private data class PendingCryptoSession(
        val remoteAddress: String,
        val keyPair: KeyPair,
        val createdAtMs: Long
    )

    private val lock = Any()
    private val running = AtomicBoolean(false)
    private val workerPool = Executors.newCachedThreadPool()
    private val unlockedClients = linkedSetOf<String>()
    private val pendingCryptoSessions = mutableMapOf<String, PendingCryptoSession>()
    private val cryptoKeysByClient = mutableMapOf<String, ByteArray>()
    private val tlsContext: SSLContext by lazy { createTlsContext() }

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var acceptThread: Thread? = null
    @Volatile private var port: Int = 0
    @Volatile private var token: String = ""
    @Volatile private var baseUrl: String = ""
    @Volatile private var challengeCode: String = ""
    @Volatile private var unlockStage: Int = 0
    @Volatile private var unlockFailures: Int = 0
    @Volatile private var unlockLockedUntilMs: Long = 0L
    @Volatile private var screenBlackoutEnabled: Boolean = false

    fun state(): DesktopBridgeState {
        return DesktopBridgeState(
            running = running.get(),
            port = port,
            token = token,
            baseUrl = baseUrl,
            challengeCode = challengeCode
        )
    }

    fun start(preferredPort: Int = 17366): DesktopBridgeStartResult {
        synchronized(lock) {
            if (running.get()) {
                return DesktopBridgeStartResult(true, baseUrl, "Desktop bridge already running.")
            }
            val socket = bindTlsServerSocket(preferredPort)
                ?: return DesktopBridgeStartResult(false, "", "Could not start Desktop bridge TLS server.")

            port = socket.localPort
            token = generateToken()
            unlockStage = 0
            unlockFailures = 0
            unlockLockedUntilMs = 0L
            challengeCode = generateChallengeCode()
            onChallengeCodeChanged.invoke(challengeCode)
            baseUrl = "https://${resolveLocalIpv4Address()}:$port/"
            screenBlackoutEnabled = false
            onScreenBlackoutChanged.invoke(false)
            unlockedClients.clear()
            pendingCryptoSessions.clear()
            cryptoKeysByClient.clear()
            serverSocket = socket
            running.set(true)

            acceptThread = Thread({ acceptLoop(socket) }, "StockTrackerDesktopBridgeAccept").apply {
                isDaemon = true
                start()
            }
            return DesktopBridgeStartResult(true, baseUrl, "Desktop bridge running at $baseUrl")
        }
    }

    fun stop() {
        synchronized(lock) {
            running.set(false)
            runCatching { serverSocket?.close() }
            runCatching { acceptThread?.interrupt() }
            serverSocket = null
            acceptThread = null
            port = 0
            token = ""
            baseUrl = ""
            challengeCode = ""
            unlockStage = 0
            unlockFailures = 0
            unlockLockedUntilMs = 0L
            onChallengeCodeChanged.invoke("")
            screenBlackoutEnabled = false
            onScreenBlackoutChanged.invoke(false)
            unlockedClients.clear()
            pendingCryptoSessions.clear()
            cryptoKeysByClient.clear()
        }
    }

    private fun bindTlsServerSocket(preferredPort: Int): ServerSocket? {
        val start = preferredPort.coerceIn(1024, 65535)
        val candidates = buildList {
            for (offset in 0..12) add((start + offset).coerceAtMost(65535))
            add(0)
        }.distinct()
        candidates.forEach { candidate ->
            val socket = createTlsServerSocket(candidate)
            if (socket != null) return socket
        }
        return null
    }

    private fun createTlsServerSocket(port: Int): ServerSocket? {
        return runCatching {
            val socket = tlsContext.serverSocketFactory.createServerSocket() as SSLServerSocket
            socket.reuseAddress = true
            socket.enabledProtocols = socket.supportedProtocols.filter {
                it.equals("TLSv1.3", ignoreCase = true) || it.equals("TLSv1.2", ignoreCase = true)
            }.toTypedArray()
            socket.needClientAuth = false
            socket.bind(InetSocketAddress("0.0.0.0", port))
            socket
        }.getOrNull()
    }

    private fun createTlsContext(): SSLContext {
        val (keyStore, password) = loadOrCreateTlsKeyStore()
        val privateKey = keyStore.getKey(TLS_KEY_ALIAS, password) as PrivateKey
        val certificateChain = keyStore.getCertificateChain(TLS_KEY_ALIAS)
            .map { it as X509Certificate }
            .toTypedArray()
        val keyManager = object : X509ExtendedKeyManager() {
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?): String? = null
            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> = arrayOf(TLS_KEY_ALIAS)
            override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String = TLS_KEY_ALIAS
            override fun chooseEngineServerAlias(keyType: String?, issuers: Array<out Principal>?, engine: javax.net.ssl.SSLEngine?): String = TLS_KEY_ALIAS
            override fun getCertificateChain(alias: String?): Array<X509Certificate>? =
                if (alias == TLS_KEY_ALIAS) certificateChain.copyOf() else null
            override fun getPrivateKey(alias: String?): PrivateKey? =
                if (alias == TLS_KEY_ALIAS) privateKey else null
        }
        return SSLContext.getInstance("TLS").apply {
            init(arrayOf(keyManager), null, SecureRandom())
        }
    }

    private fun loadOrCreateTlsKeyStore(): Pair<KeyStore, CharArray> {
        val directory = tlsDirectoryProvider().apply { mkdirs() }
        val keyStoreFile = File(directory, TLS_KEYSTORE_FILE)
        val passwordFile = File(directory, TLS_PASSWORD_FILE)
        if (keyStoreFile.isFile && passwordFile.isFile) {
            val loaded = runCatching {
                val password = passwordFile.readText(Charsets.US_ASCII).trim().toCharArray()
                require(password.isNotEmpty())
                val keyStore = KeyStore.getInstance("PKCS12")
                keyStoreFile.inputStream().use { keyStore.load(it, password) }
                require(keyStore.isKeyEntry(TLS_KEY_ALIAS))
                keyStore to password
            }.getOrNull()
            if (loaded != null) return loaded
        }

        val password = generateToken(48).toCharArray()
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val now = System.currentTimeMillis()
        val subject = X500Name("CN=Stock Tracker Desktop Bridge")
        val serialNumber = BigInteger(160, SecureRandom()).coerceAtLeast(BigInteger.ONE)
        val certificateBuilder = JcaX509v3CertificateBuilder(
            subject,
            serialNumber,
            Date(now - 60_000L),
            Date(now + TLS_CERTIFICATE_LIFETIME_MS),
            subject,
            keyPair.public
        )
        val certificate = JcaX509CertificateConverter().getCertificate(
            certificateBuilder.build(
                JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
            )
        ).apply {
            checkValidity()
            verify(keyPair.public)
        }
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, password)
            setKeyEntry(TLS_KEY_ALIAS, keyPair.private, password, arrayOf(certificate))
        }
        val keyStoreTemp = File(directory, "$TLS_KEYSTORE_FILE.tmp")
        val passwordTemp = File(directory, "$TLS_PASSWORD_FILE.tmp")
        keyStoreTemp.outputStream().use { keyStore.store(it, password) }
        passwordTemp.writeText(String(password), Charsets.US_ASCII)
        if (!keyStoreTemp.renameTo(keyStoreFile)) {
            keyStoreTemp.copyTo(keyStoreFile, overwrite = true)
            keyStoreTemp.delete()
        }
        if (!passwordTemp.renameTo(passwordFile)) {
            passwordTemp.copyTo(passwordFile, overwrite = true)
            passwordTemp.delete()
        }
        return keyStore to password
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running.get()) {
            val clientSocket = runCatching { socket.accept() }.getOrNull() ?: continue
            workerPool.execute { handleClient(clientSocket) }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = 15_000
                val remote = normalizeClientAddress(runCatching { client.inetAddress?.hostAddress.orEmpty() }.getOrDefault(""))
                val request = parseHttpRequest(client.getInputStream(), remote) ?: return@runCatching
                val response = runCatching { routeRequest(request) }.getOrElse {
                    jsonResponse(500, JSONObject().put("ok", false).put("error", "Bridge request failed."))
                }
                writeHttpResponse(client, response)
            }
        }
    }

    private data class HttpRequest(
        val method: String,
        val path: String,
        val query: Map<String, String>,
        val headers: Map<String, String>,
        val body: String,
        val remoteAddress: String
    )

    private data class HttpResponse(
        val code: Int,
        val status: String,
        val contentType: String,
        val bodyBytes: ByteArray
    )

    private fun parseHttpRequest(input: InputStream, remoteAddress: String): HttpRequest? {
        val requestLine = readHttpLine(input)?.trim().orEmpty()
        if (requestLine.isBlank()) return null
        val parts = requestLine.split(" ")
        if (parts.size < 2) return null
        val method = parts[0].uppercase(Locale.US)
        val target = parts[1]

        val headers = linkedMapOf<String, String>()
        while (true) {
            val line = readHttpLine(input) ?: break
            if (line.isBlank()) break
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            headers[line.substring(0, idx).trim().lowercase(Locale.US)] = line.substring(idx + 1).trim()
        }

        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val bodyBytes = if (contentLength > 0) readExactBytes(input, contentLength) else ByteArray(0)
        val uri = runCatching { Uri.parse(target) }.getOrNull()
        val path = when {
            uri?.path.isNullOrBlank() && target.startsWith("/") -> target.substringBefore('?')
            else -> uri?.path
        }.orEmpty().ifBlank { "/" }
        val query = linkedMapOf<String, String>()
        uri?.queryParameterNames?.forEach { key -> query[key] = uri.getQueryParameter(key).orEmpty() }
        return HttpRequest(method, path, query, headers, bodyBytes.toString(Charsets.UTF_8), remoteAddress)
    }

    private fun readHttpLine(input: InputStream): String? {
        val out = ByteArrayOutputStream(128)
        var sawAny = false
        while (true) {
            val b = input.read()
            if (b == -1) return if (sawAny) out.toString(Charsets.UTF_8.name()) else null
            sawAny = true
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
            if (out.size() > 8192) break
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun readExactBytes(input: InputStream, len: Int): ByteArray {
        val out = ByteArray(len)
        var offset = 0
        while (offset < len) {
            val read = input.read(out, offset, len - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == len) out else out.copyOf(offset)
    }

    private fun normalizeClientAddress(raw: String): String {
        val value = raw.trim().lowercase(Locale.US).substringBefore('%')
        return if (value.isBlank()) "unknown" else value
    }

    private fun isClientUnlocked(remoteAddress: String): Boolean {
        synchronized(lock) { return unlockedClients.contains(normalizeClientAddress(remoteAddress)) }
    }

    private fun setClientUnlocked(remoteAddress: String) {
        synchronized(lock) { unlockedClients += normalizeClientAddress(remoteAddress) }
    }

    private fun clearClientCrypto(remoteAddress: String) {
        val normalized = normalizeClientAddress(remoteAddress)
        synchronized(lock) {
            cryptoKeysByClient.remove(normalized)
            val stale = pendingCryptoSessions.filterValues { it.remoteAddress == normalized }.keys.toList()
            stale.forEach { pendingCryptoSessions.remove(it) }
        }
    }

    private fun clientCryptoKey(remoteAddress: String): ByteArray? {
        synchronized(lock) { return cryptoKeysByClient[normalizeClientAddress(remoteAddress)] }
    }

    private fun rotateChallengeCode(): String {
        val next = generateChallengeCode()
        challengeCode = next
        onChallengeCodeChanged.invoke(next)
        return next
    }

    private fun lockoutSecondsForFailureCount(failures: Int): Int {
        return when {
            failures <= 1 -> 0
            failures == 2 -> 10
            failures == 3 -> 60
            failures == 4 -> 300
            else -> 900
        }
    }

    private fun routeRequest(request: HttpRequest): HttpResponse {
        if (request.path == "/health") {
            return jsonResponse(
                200,
                JSONObject()
                    .put("ok", true)
                    .put("app", "Stock Tracker")
                    .put("mode", "stock_portfolio_readonly")
                    .put("running", running.get())
                    .put("port", port)
            )
        }
        if (request.method == "GET" && (request.path == "/" || request.path == "/index.html")) {
            return htmlResponse(desktopHtml(token))
        }

        val providedToken = request.query["token"]
            ?: request.headers["x-stock-token"].orEmpty().ifBlank { request.headers["x-sauce-token"].orEmpty() }
        if (providedToken != token || token.isBlank()) {
            return jsonResponse(401, JSONObject().put("ok", false).put("error", "Unauthorized."))
        }

        if (request.method == "POST" && request.path == "/api/unlock") {
            val body = parseJson(request.body) ?: return badRequest("Invalid JSON body.")
            val candidate = body.optString("code", "").trim()
            if (candidate.isBlank()) return badRequest("Unlock code is required.")
            val now = System.currentTimeMillis()
            if (unlockLockedUntilMs > now) {
                val waitSeconds = ((unlockLockedUntilMs - now) + 999L) / 1000L
                return jsonResponse(
                    429,
                    JSONObject()
                        .put("ok", false)
                        .put("error", "Too many failed attempts. Try again in ${waitSeconds}s.")
                        .put("locked", true)
                        .put("wait_seconds", waitSeconds)
                )
            }
            if (candidate != challengeCode) {
                unlockStage = 0
                unlockFailures += 1
                val lockSeconds = lockoutSecondsForFailureCount(unlockFailures)
                unlockLockedUntilMs = if (lockSeconds > 0) now + lockSeconds * 1000L else 0L
                rotateChallengeCode()
                clearClientCrypto(request.remoteAddress)
                val waitSeconds = ((unlockLockedUntilMs - now).coerceAtLeast(0L) + 999L) / 1000L
                val error = if (waitSeconds > 0) {
                    "Incorrect code. Sequence reset. Locked for ${waitSeconds}s."
                } else {
                    "Incorrect code. Sequence reset."
                }
                return jsonResponse(
                    if (waitSeconds > 0) 429 else 403,
                    JSONObject()
                        .put("ok", false)
                        .put("error", error)
                        .put("locked", waitSeconds > 0)
                        .put("wait_seconds", waitSeconds)
                )
            }

            unlockStage += 1
            if (unlockStage < 3) {
                rotateChallengeCode()
                return jsonResponse(
                    200,
                    JSONObject()
                        .put("ok", true)
                        .put("unlocked", false)
                        .put("stage", unlockStage)
                        .put("total_rounds", 3)
                        .put("message", "Round $unlockStage/3 correct. Continue.")
                )
            }

            unlockStage = 0
            unlockFailures = 0
            unlockLockedUntilMs = 0L
            rotateChallengeCode()
            clearClientCrypto(request.remoteAddress)
            setClientUnlocked(request.remoteAddress)
            return jsonResponse(200, JSONObject().put("ok", true).put("unlocked", true).put("message", "Unlocked."))
        }

        if (request.method == "GET" && request.path == "/api/unlock-status") {
            val now = System.currentTimeMillis()
            val waitSeconds = if (unlockLockedUntilMs > now) ((unlockLockedUntilMs - now) + 999L) / 1000L else 0L
            if (challengeCode.isBlank()) {
                rotateChallengeCode()
            }
            val choices = JSONArray()
            if (waitSeconds == 0L) {
                buildUnlockChoices(challengeCode).forEach { choices.put(it) }
            }
            return jsonResponse(
                200,
                JSONObject()
                    .put("ok", true)
                    .put("unlocked", isClientUnlocked(request.remoteAddress))
                    .put("round", unlockStage + 1)
                    .put("total_rounds", 3)
                    .put("locked", waitSeconds > 0)
                    .put("wait_seconds", waitSeconds)
                    .put("choices", choices)
            )
        }

        if (request.path.startsWith("/api/") && !isClientUnlocked(request.remoteAddress)) {
            return jsonResponse(403, JSONObject().put("ok", false).put("error", "Bridge locked. Enter the on-device code."))
        }

        val collection = request.query["collection"]?.takeIf { it.isNotBlank() }
        return when {
            request.method == "GET" && request.path == "/api/state" -> buildStateResponse(request.remoteAddress, collection)
            request.method == "GET" && request.path == "/api/state-plain" -> buildStateResponsePlain(collection)
            request.method == "GET" && request.path == "/api/image" -> serveLocalImage(request.query["id"])
            request.method == "POST" && request.path == "/api/crypto/start" -> startCryptoSession(request.remoteAddress)
            request.method == "POST" && request.path == "/api/crypto/finish" -> finishCryptoSession(request.remoteAddress, request.body)
            request.method == "POST" && request.path == "/api/device/screen-blackout" -> updateScreenBlackout(request.body)
            request.method == "POST" && request.path == "/api/settings/accent-mode" -> updateAccentMode(request.body)
            request.path.startsWith("/api/entry/") ->
                jsonResponse(405, JSONObject().put("ok", false).put("error", "Stock Tracker Desktop Bridge is read-only."))
            else -> jsonResponse(404, JSONObject().put("ok", false).put("error", "Not found."))
        }
    }

    private fun buildStateResponse(remoteAddress: String, collection: String?): HttpResponse {
        val encryptionKey = clientCryptoKey(remoteAddress)
            ?: return jsonResponse(428, JSONObject().put("ok", false).put("error", "Encrypted session required."))
        return encryptJsonResponse(200, buildStatePayload(collection), encryptionKey)
    }

    private fun buildStateResponsePlain(collection: String?): HttpResponse {
        return jsonResponse(200, buildStatePayload(collection).put("enc", false))
    }

    private fun buildStatePayload(collection: String?): JSONObject {
        return JSONObject(stockDataProvider.buildPortfolioPayload(collection).toString())
            .put("bridge_screen_blackout", screenBlackoutEnabled)
            .put("bridge_accent_mode", currentAccentMode.invoke())
    }

    private fun serveLocalImage(rawId: String?): HttpResponse {
        val holdingId = rawId?.trim()?.toIntOrNull()
            ?: return badRequest("Invalid holding id.")
        val asset = stockDataProvider.loadLocalImage(holdingId)
            ?: return jsonResponse(404, JSONObject().put("ok", false).put("error", "Image not found."))
        return HttpResponse(200, "OK", asset.contentType, asset.bytes)
    }

    private fun startCryptoSession(remoteAddress: String): HttpResponse {
        val normalized = normalizeClientAddress(remoteAddress)
        val keyPair = runCatching {
            KeyPairGenerator.getInstance("EC").apply {
                initialize(ECGenParameterSpec("secp256r1"))
            }.generateKeyPair()
        }.getOrElse {
            return jsonResponse(500, JSONObject().put("ok", false).put("error", "Could not initialize crypto session."))
        }

        val sessionId = generateToken(24)
        synchronized(lock) {
            pendingCryptoSessions[sessionId] = PendingCryptoSession(
                remoteAddress = normalized,
                keyPair = keyPair,
                createdAtMs = System.currentTimeMillis()
            )
            cryptoKeysByClient.remove(normalized)
            val staleSessions = pendingCryptoSessions.filterValues {
                it.remoteAddress == normalized && it.createdAtMs < System.currentTimeMillis() - 120_000L
            }.keys.toList()
            staleSessions.forEach { pendingCryptoSessions.remove(it) }
        }

        return jsonResponse(
            200,
            JSONObject()
                .put("ok", true)
                .put("session_id", sessionId)
                .put("server_public", Base64.getEncoder().encodeToString(keyPair.public.encoded))
        )
    }

    private fun finishCryptoSession(remoteAddress: String, rawBody: String): HttpResponse {
        val body = parseJson(rawBody) ?: return badRequest("Invalid JSON body.")
        val sessionId = body.optString("session_id", "").trim()
        val clientPublicEncoded = body.optString("client_public", "").trim()
        if (sessionId.isBlank() || clientPublicEncoded.isBlank()) {
            return badRequest("session_id and client_public are required.")
        }

        val normalized = normalizeClientAddress(remoteAddress)
        val pending = synchronized(lock) { pendingCryptoSessions.remove(sessionId) }
            ?: return jsonResponse(403, JSONObject().put("ok", false).put("error", "Crypto session expired. Restart handshake."))
        if (pending.remoteAddress != normalized) {
            return jsonResponse(403, JSONObject().put("ok", false).put("error", "Crypto session does not match this client."))
        }

        val clientPublicKey = runCatching {
            val publicBytes = Base64.getDecoder().decode(clientPublicEncoded)
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(publicBytes))
        }.getOrElse {
            return jsonResponse(400, JSONObject().put("ok", false).put("error", "Invalid client public key."))
        }

        val sharedSecret = runCatching {
            KeyAgreement.getInstance("ECDH").apply {
                init(pending.keyPair.private)
                doPhase(clientPublicKey, true)
            }.generateSecret()
        }.getOrElse {
            return jsonResponse(500, JSONObject().put("ok", false).put("error", "Could not derive shared key."))
        }

        val tokenBytes = token.toByteArray(Charsets.UTF_8)
        val mixed = ByteArray(sharedSecret.size + tokenBytes.size).apply {
            System.arraycopy(sharedSecret, 0, this, 0, sharedSecret.size)
            System.arraycopy(tokenBytes, 0, this, sharedSecret.size, tokenBytes.size)
        }
        val aesKey = MessageDigest.getInstance("SHA-256").digest(mixed)
        synchronized(lock) {
            cryptoKeysByClient[normalized] = aesKey
        }
        return jsonResponse(200, JSONObject().put("ok", true).put("message", "Encrypted session ready."))
    }

    private fun updateScreenBlackout(rawBody: String): HttpResponse {
        val body = parseJson(rawBody) ?: return badRequest("Invalid JSON body.")
        val enabled = body.optBoolean("enabled", false)
        if (screenBlackoutEnabled == enabled) return jsonResponse(200, JSONObject().put("ok", true).put("enabled", enabled))
        screenBlackoutEnabled = enabled
        onScreenBlackoutChanged.invoke(enabled)
        return jsonResponse(200, JSONObject().put("ok", true).put("enabled", enabled))
    }

    private fun updateAccentMode(rawBody: String): HttpResponse {
        val body = parseJson(rawBody) ?: return badRequest("Invalid JSON body.")
        val mode = body.optString("mode", "").trim().ifBlank { body.optString("accent_mode", "").trim() }
        if (mode.isBlank()) return badRequest("Accent mode is required.")
        onAccentModeChanged.invoke(mode)
        return jsonResponse(200, JSONObject().put("ok", true).put("accent_mode", currentAccentMode.invoke()))
    }

    private fun parseJson(raw: String): JSONObject? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null
        return runCatching { JSONObject(cleaned) }.getOrNull()
    }

    private fun badRequest(message: String): HttpResponse {
        return jsonResponse(400, JSONObject().put("ok", false).put("error", message))
    }

    private fun jsonResponse(code: Int, payload: JSONObject): HttpResponse {
        return HttpResponse(code, httpStatusText(code), "application/json; charset=utf-8", payload.toString().toByteArray(Charsets.UTF_8))
    }

    private fun encryptJsonResponse(code: Int, payload: JSONObject, keyBytes: ByteArray): HttpResponse {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val encrypted = runCatching {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            }.doFinal(payload.toString().toByteArray(Charsets.UTF_8))
        }.getOrElse {
            return jsonResponse(500, JSONObject().put("ok", false).put("error", "Could not encrypt response."))
        }
        val wrapper = JSONObject()
            .put("ok", true)
            .put("enc", true)
            .put("iv", Base64.getEncoder().encodeToString(iv))
            .put("ct", Base64.getEncoder().encodeToString(encrypted))
        return jsonResponse(code, wrapper)
    }

    private fun htmlResponse(html: String): HttpResponse {
        return HttpResponse(200, "OK", "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
    }

    private fun writeHttpResponse(socket: Socket, response: HttpResponse) {
        val out = socket.getOutputStream()
        val header = buildString {
            append("HTTP/1.1 ${response.code} ${response.status}\r\n")
            append("Content-Type: ${response.contentType}\r\n")
            append("Content-Length: ${response.bodyBytes.size}\r\n")
            append("Connection: close\r\n")
            append("Cache-Control: no-store\r\n")
            append("\r\n")
        }.toByteArray(Charsets.UTF_8)
        out.write(header)
        out.write(response.bodyBytes)
        out.flush()
    }

    private fun resolveLocalIpv4Address(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            while (interfaces.hasMoreElements()) {
                val netIf = interfaces.nextElement() ?: continue
                if (!netIf.isUp || netIf.isLoopback || netIf.isVirtual) continue
                val addresses = netIf.inetAddresses ?: continue
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement() ?: continue
                    if (addr is Inet4Address) {
                        val host = addr.hostAddress.orEmpty()
                        if (host.isNotBlank() && host != "127.0.0.1") return@runCatching host
                    }
                }
            }
            null
        }.getOrNull() ?: "127.0.0.1"
    }

    private fun generateToken(length: Int = 32): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val random = SecureRandom()
        return buildString { repeat(length.coerceIn(12, 64)) { append(alphabet[random.nextInt(alphabet.length)]) } }
    }

    private fun generateChallengeCode(): String = (SecureRandom().nextInt(90) + 10).toString()

    private fun buildUnlockChoices(correctCode: String): List<String> {
        val random = SecureRandom()
        val set = linkedSetOf(correctCode)
        while (set.size < 3) set += (random.nextInt(90) + 10).toString()
        return set.shuffled(random)
    }

    private fun httpStatusText(code: Int): String {
        return when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            428 -> "Precondition Required"
            429 -> "Too Many Requests"
            500 -> "Internal Server Error"
            else -> "Error"
        }
    }

    private fun desktopHtml(activeToken: String): String {
        val safeToken = activeToken
            .replace("\\", "\\\\")
            .replace("'", "\\'")
        return STOCK_DESKTOP_BRIDGE_HTML.replace("__STOCK_TOKEN__", safeToken)
    }
}

private val STOCK_DESKTOP_BRIDGE_HTML = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>Stock Tracker Desktop Bridge</title>
<style>
  :root {
    --bg: #0c0f14;
    --surface: #141923;
    --surface-hi: #1b2230;
    --border: #273144;
    --text: #eef2f8;
    --muted: #98a4b8;
    --accent: #7aa7ff;
    --green: #3ddc84;
    --red: #ff6b72;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    background: var(--bg);
    color: var(--text);
    font: 14px/1.45 -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  }
  .wrap { max-width: 1180px; margin: 0 auto; padding: 20px; }
  header {
    display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between;
    gap: 12px; margin-bottom: 18px;
  }
  h1 { margin: 0; font-size: 20px; letter-spacing: -0.01em; }
  .badge {
    display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px;
    border-radius: 999px; background: var(--surface-hi); border: 1px solid var(--border);
    color: var(--muted); font-size: 12px;
  }
  .toolbar { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
  button, input {
    background: var(--surface-hi); color: var(--text); border: 1px solid var(--border);
    border-radius: 10px; padding: 8px 12px; font: inherit;
  }
  button { cursor: pointer; }
  button:hover { border-color: var(--accent); }
  button.active { background: color-mix(in srgb, var(--accent) 22%, var(--surface)); border-color: var(--accent); }
  .card {
    background: var(--surface); border: 1px solid var(--border); border-radius: 16px;
    padding: 16px; margin-bottom: 16px;
  }
  .grid { display: grid; gap: 12px; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); }
  .kpi-label { color: var(--muted); font-size: 12px; }
  .kpi-val { font-size: 20px; font-weight: 600; margin-top: 2px; }
  .pos { color: var(--green); }
  .neg { color: var(--red); }
  .muted { color: var(--muted); }
  .two-col { display: grid; gap: 16px; grid-template-columns: 1.45fr 1fr; }
  @media (max-width: 860px) { .two-col { grid-template-columns: 1fr; } }
  .pills { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
  .pill {
    display: inline-flex; align-items: center; gap: 6px; padding: 5px 10px;
    border-radius: 999px; background: var(--surface-hi); border: 1px solid var(--border);
    font-size: 12px; cursor: pointer;
  }
  .pill.active { border-color: var(--text); }
  .dot { width: 9px; height: 9px; border-radius: 50%; flex: none; }
  table { width: 100%; border-collapse: collapse; }
  th, td { text-align: left; padding: 9px 8px; border-bottom: 1px solid var(--border); }
  th { color: var(--muted); font-weight: 500; font-size: 12px; }
  td.num, th.num { text-align: right; font-variant-numeric: tabular-nums; }
  .thumb { width: 26px; height: 26px; border-radius: 6px; object-fit: cover; vertical-align: middle; margin-right: 8px; }
  .unlock-box { max-width: 420px; margin: 60px auto; text-align: center; }
  .choices { display: flex; justify-content: center; gap: 12px; margin: 16px 0; }
  .choices button { min-width: 82px; font-size: 18px; font-weight: 600; padding: 12px; }
  svg.chart { width: 100%; height: 240px; display: block; }
  .donut-wrap { display: flex; flex-direction: column; align-items: center; }
  .hidden { display: none !important; }
</style>
</head>
<body>
<div class="wrap">
  <div id="unlockView" class="card unlock-box">
    <h1>Stock Tracker Desktop Bridge</h1>
    <p class="muted">Match the 2-digit code shown on your phone (<span id="unlockRound">1/3</span>).</p>
    <div id="unlockChoices" class="choices"></div>
    <div id="unlockStatus" class="muted"></div>
  </div>

  <div id="appView" class="hidden">
    <header>
      <div>
        <h1>Stock Tracker</h1>
        <span class="badge" id="metaBadge">Read-only local bridge</span>
      </div>
      <div class="toolbar">
        <button id="refreshBtn" type="button">Refresh</button>
        <button id="blackoutBtn" type="button">Phone Screen Blackout: Off</button>
      </div>
    </header>

    <div id="collectionsBar" class="toolbar" style="margin-bottom:14px"></div>
    <div id="fxNote" class="card hidden" style="padding:10px 14px;color:var(--muted)"></div>

    <div class="card">
      <div class="grid" id="summaryGrid"></div>
    </div>

    <div class="two-col">
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
          <strong>Portfolio History</strong>
          <span id="chartRangeInfo" class="muted"></span>
        </div>
        <div id="historyChart"></div>
      </div>

      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
          <strong>Allocation</strong>
          <span id="allocFocus" class="muted"></span>
        </div>
        <div class="donut-wrap">
          <div id="donutChart"></div>
          <div id="allocPills" class="pills"></div>
        </div>
      </div>
    </div>

    <div class="card">
      <div style="display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:10px;margin-bottom:10px">
        <strong>Holdings</strong>
        <input id="searchInput" type="search" placeholder="Filter ticker, name, sector..." style="min-width:220px"/>
      </div>
      <div style="overflow-x:auto">
        <table>
          <thead>
            <tr>
              <th>Holding</th>
              <th>Collection</th>
              <th class="num">Shares</th>
              <th class="num">Price</th>
              <th class="num">Value</th>
              <th class="num">Unrealized P/L</th>
              <th class="num">Weight</th>
            </tr>
          </thead>
          <tbody id="holdingsBody"></tbody>
        </table>
      </div>
    </div>

    <div class="card">
      <strong style="display:block;margin-bottom:10px">Recent Activity</strong>
      <div style="overflow-x:auto">
        <table>
          <thead>
            <tr>
              <th>Date</th>
              <th>Holding</th>
              <th>Type</th>
              <th class="num">Shares</th>
              <th class="num">Price</th>
              <th class="num">Realized</th>
            </tr>
          </thead>
          <tbody id="activityBody"></tbody>
        </table>
      </div>
    </div>
  </div>
</div>

<script>
const TOKEN = '__STOCK_TOKEN__';
const PALETTE = ['#8FB4FF','#7ED4C7','#F5B971','#E792B8','#A7D96A','#C4A5FF','#FF9E7A','#83C9F4','#FFD166','#06D6A0','#EF476F','#118AB2'];
let cryptoKey = null;
let currentState = null;
let selectedCollection = null;
let selectedHoldingId = null;

function fmtMoney(value, currency) {
  if (typeof value !== 'number' || !isFinite(value)) return '-';
  const c = (currency || 'USD').toUpperCase();
  const prefix = c === 'USD' ? '$' : c === 'SEK' ? 'kr ' : c + ' ';
  const abs = Math.abs(value).toFixed(2);
  return (value < 0 ? '-' : '') + prefix + abs;
}
function fmtSignedMoney(value, currency) {
  if (typeof value !== 'number' || !isFinite(value)) return '-';
  return (value > 0 ? '+' : '') + fmtMoney(value, currency);
}
function esc(text) {
  return String(text ?? '').replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}

async function apiFetch(path, options = {}) {
  const sep = path.includes('?') ? '&' : '?';
  const res = await fetch(path + sep + 'token=' + encodeURIComponent(TOKEN), {
    ...options,
    headers: { 'Content-Type': 'application/json', 'X-Stock-Token': TOKEN, ...(options.headers || {}) }
  });
  return res.json();
}

function b64ToBytes(b64) {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}
function bytesToB64(buf) {
  const bytes = new Uint8Array(buf);
  let s = '';
  for (let i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
  return btoa(s);
}

async function establishCrypto() {
  if (!window.crypto || !window.crypto.subtle) return false;
  try {
    const start = await apiFetch('/api/crypto/start', { method: 'POST', body: '{}' });
    if (!start.ok) return false;
    const serverPubBytes = b64ToBytes(start.server_public);
    const serverPub = await crypto.subtle.importKey('spki', serverPubBytes, { name: 'ECDH', namedCurve: 'P-256' }, false, []);
    const clientPair = await crypto.subtle.generateKey({ name: 'ECDH', namedCurve: 'P-256' }, true, ['deriveBits']);
    const clientPub = await crypto.subtle.exportKey('spki', clientPair.publicKey);
    const sharedBits = await crypto.subtle.deriveBits({ name: 'ECDH', public: serverPub }, clientPair.privateKey, 256);
    const tokenBytes = new TextEncoder().encode(TOKEN);
    const sharedBytes = new Uint8Array(sharedBits);
    const mixed = new Uint8Array(sharedBytes.length + tokenBytes.length);
    mixed.set(sharedBytes, 0);
    mixed.set(tokenBytes, sharedBytes.length);
    const digest = await crypto.subtle.digest('SHA-256', mixed);
    const finish = await apiFetch('/api/crypto/finish', {
      method: 'POST',
      body: JSON.stringify({ session_id: start.session_id, client_public: bytesToB64(clientPub) })
    });
    if (!finish.ok) return false;
    cryptoKey = await crypto.subtle.importKey('raw', digest, { name: 'AES-GCM' }, false, ['decrypt']);
    return true;
  } catch (_) {
    cryptoKey = null;
    return false;
  }
}

async function loadUnlockStatus() {
  const data = await apiFetch('/api/unlock-status');
  if (data.unlocked) {
    document.getElementById('unlockView').classList.add('hidden');
    document.getElementById('appView').classList.remove('hidden');
    await establishCrypto();
    await loadPortfolio();
    return;
  }
  document.getElementById('unlockRound').textContent = (data.round || 1) + '/' + (data.total_rounds || 3);
  const choicesEl = document.getElementById('unlockChoices');
  choicesEl.innerHTML = '';
  if (data.locked) {
    document.getElementById('unlockStatus').textContent = 'Locked for ' + data.wait_seconds + 's.';
    setTimeout(loadUnlockStatus, 1500);
    return;
  }
  (data.choices || []).forEach(code => {
    const btn = document.createElement('button');
    btn.textContent = code;
    btn.onclick = async () => {
      const resp = await apiFetch('/api/unlock', { method: 'POST', body: JSON.stringify({ code }) });
      document.getElementById('unlockStatus').textContent = resp.message || resp.error || '';
      await loadUnlockStatus();
    };
    choicesEl.appendChild(btn);
  });
}

async function loadPortfolio() {
  const qs = selectedCollection ? '?collection=' + encodeURIComponent(selectedCollection) : '';
  let data = null;
  if (cryptoKey) {
    const enc = await apiFetch('/api/state' + qs);
    if (enc.ok && enc.enc) {
      const plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: b64ToBytes(enc.iv) }, cryptoKey, b64ToBytes(enc.ct));
      data = JSON.parse(new TextDecoder().decode(plain));
    }
  }
  if (!data) {
    data = await apiFetch('/api/state-plain' + qs);
  }
  if (!data || !data.ok) return;
  currentState = data;
  selectedCollection = data.active_collection;
  render();
}

function render() {
  const st = currentState;
  if (!st) return;
  const cur = st.display_currency || 'USD';
  document.getElementById('metaBadge').textContent = 'Read-only • ' + st.active_collection_label + ' • ' + cur + ' • ' + st.generated_at;
  document.getElementById('blackoutBtn').textContent = 'Phone Screen Blackout: ' + (st.bridge_screen_blackout ? 'On' : 'Off');

  const colBar = document.getElementById('collectionsBar');
  colBar.innerHTML = '';
  (st.collections || []).forEach(col => {
    const btn = document.createElement('button');
    btn.textContent = col.label;
    if (col.id === st.active_collection) btn.className = 'active';
    btn.onclick = () => { selectedCollection = col.id; loadPortfolio(); };
    colBar.appendChild(btn);
  });

  const s = st.summary || {};
  const fxNote = document.getElementById('fxNote');
  if ((s.unconverted_currencies || []).length > 0) {
    fxNote.classList.remove('hidden');
    fxNote.textContent = 'FX rate unavailable for: ' + s.unconverted_currencies.join(', ') + ' (excluded from totals).';
  } else {
    fxNote.classList.add('hidden');
  }

  const kpis = [
    ['Total Value', fmtMoney(s.total_value, cur), ''],
    ['Cost Basis', fmtMoney(s.cost_basis, cur), ''],
    ['Unrealized P/L', fmtSignedMoney(s.unrealized_pnl, cur), (s.unrealized_pnl || 0) >= 0 ? 'pos' : 'neg'],
    ['Realized P/L', fmtSignedMoney(s.realized_pnl, cur), (s.realized_pnl || 0) >= 0 ? 'pos' : 'neg'],
    ['Dividends', fmtMoney(s.dividends, cur), ''],
    ['Holdings', (s.stocks_count || 0) + ' stocks · ' + (s.funds_count || 0) + ' funds · ' + (s.cash_count || 0) + ' cash', 'muted']
  ];
  document.getElementById('summaryGrid').innerHTML = kpis.map(([label, val, cls]) =>
    '<div><div class="kpi-label">' + esc(label) + '</div><div class="kpi-val ' + cls + '">' + esc(val) + '</div></div>'
  ).join('');

  renderHistory(st.history || [], cur);
  renderAllocation(st.positions || [], cur);
  renderHoldings(st.positions || [], cur);
  renderActivity(st.recent_activity || []);
}

function renderHistory(points, cur) {
  const el = document.getElementById('historyChart');
  const info = document.getElementById('chartRangeInfo');
  if (points.length < 2) {
    info.textContent = '';
    el.innerHTML = '<div class="muted" style="padding:40px 0;text-align:center">Not enough history points yet.</div>';
    return;
  }
  const vals = points.map(p => p.value);
  const minV = Math.min(...vals);
  const maxV = Math.max(...vals);
  const span = Math.max(maxV - minV, 0.01);
  const first = vals[0], last = vals[vals.length - 1];
  const color = last >= first ? 'var(--green)' : 'var(--red)';
  const pct = first > 0 ? (((last - first) / first) * 100).toFixed(2) : '0.00';
  info.textContent = points[0].date + ' → ' + points[points.length - 1].date + ' (' + (last >= first ? '+' : '') + pct + '%)';

  const w = 640, h = 220, pad = 16;
  const coords = points.map((p, i) => {
    const x = pad + (i / (points.length - 1)) * (w - pad * 2);
    const y = h - pad - ((p.value - minV) / span) * (h - pad * 2);
    return x.toFixed(1) + ',' + y.toFixed(1);
  });
  const area = coords.join(' ') + ' ' + (w - pad) + ',' + (h - pad) + ' ' + pad + ',' + (h - pad);
  el.innerHTML = '<svg class="chart" viewBox="0 0 ' + w + ' ' + h + '" preserveAspectRatio="none">' +
    '<polygon points="' + area + '" fill="' + color + '" fill-opacity="0.14"/>' +
    '<polyline fill="none" stroke="' + color + '" stroke-width="2.5" points="' + coords.join(' ') + '"/>' +
    '</svg>';
}

function renderAllocation(positions, cur) {
  const rows = positions.filter(p => p.converted && p.allocation_percent > 0);
  const donutEl = document.getElementById('donutChart');
  const pillsEl = document.getElementById('allocPills');
  const focusEl = document.getElementById('allocFocus');
  if (rows.length === 0) {
    donutEl.innerHTML = '<div class="muted" style="padding:32px 0">No active allocation.</div>';
    pillsEl.innerHTML = '';
    focusEl.textContent = '';
    return;
  }
  if (!rows.some(r => r.id === selectedHoldingId)) selectedHoldingId = rows[0].id;
  const focused = rows.find(r => r.id === selectedHoldingId) || rows[0];
  focusEl.textContent = focused.display_symbol + ' · ' + focused.allocation_percent.toFixed(1) + '% · ' + fmtMoney(focused.displayed_value, cur);

  const r = 74, c = 2 * Math.PI * r;
  let offset = 0;
  const circles = rows.map((row, idx) => {
    const color = PALETTE[(idx * 5) % PALETTE.length];
    const seg = (row.allocation_percent / 100) * c;
    const strokeW = row.id === focused.id ? 26 : 21;
    const circle = '<circle cx="100" cy="100" r="' + r + '" fill="none" stroke="' + color + '" stroke-width="' + strokeW + '" stroke-dasharray="' + seg.toFixed(2) + ' ' + (c - seg).toFixed(2) + '" stroke-dashoffset="' + (-offset).toFixed(2) + '" transform="rotate(-90 100 100)"/>';
    offset += seg;
    return circle;
  }).join('');
  donutEl.innerHTML = '<svg width="200" height="200" viewBox="0 0 200 200">' + circles +
    '<text x="100" y="96" text-anchor="middle" fill="#eef2f8" font-size="14" font-weight="600">' + esc(focused.display_symbol) + '</text>' +
    '<text x="100" y="116" text-anchor="middle" fill="#98a4b8" font-size="12">' + focused.allocation_percent.toFixed(1) + '%</text>' +
    '</svg>';

  pillsEl.innerHTML = '';
  rows.forEach((row, idx) => {
    const color = PALETTE[(idx * 5) % PALETTE.length];
    const pill = document.createElement('button');
    pill.type = 'button';
    pill.className = 'pill' + (row.id === focused.id ? ' active' : '');
    pill.innerHTML = '<span class="dot" style="background:' + color + '"></span>' + esc(row.display_symbol) + ' ' + row.allocation_percent.toFixed(1) + '%';
    pill.onclick = () => { selectedHoldingId = row.id; renderAllocation(positions, cur); };
    pillsEl.appendChild(pill);
  });
}

function renderHoldings(positions, cur) {
  const q = (document.getElementById('searchInput').value || '').trim().toLowerCase();
  const filtered = positions.filter(p => {
    if (!q) return true;
    return [p.display_symbol, p.symbol, p.name, p.collection, p.sector, p.industry, p.source_name]
      .some(v => String(v || '').toLowerCase().includes(q));
  });
  document.getElementById('holdingsBody').innerHTML = filtered.map(p => {
    const rowCur = p.converted ? cur : (p.source_currency || cur);
    const pnlCls = (p.unrealized_pnl || 0) >= 0 ? 'pos' : 'neg';
    const img = p.has_local_image ? '<img class="thumb" src="/api/image?id=' + p.id + '&token=' + encodeURIComponent(TOKEN) + '" alt=""/>' : '';
    return '<tr>' +
      '<td>' + img + '<strong>' + esc(p.display_symbol) + '</strong><div class="muted" style="font-size:12px">' + esc(p.name) + '</div></td>' +
      '<td>' + esc(p.collection) + '</td>' +
      '<td class="num">' + Number(p.shares || 0).toFixed(2).replace(/\.?0+$/, '') + '</td>' +
      '<td class="num">' + fmtMoney(p.price, p.source_currency || rowCur) + '</td>' +
      '<td class="num">' + fmtMoney(p.displayed_value, rowCur) + '</td>' +
      '<td class="num ' + pnlCls + '">' + fmtSignedMoney(p.unrealized_pnl, rowCur) + '</td>' +
      '<td class="num">' + (p.converted ? p.allocation_percent.toFixed(1) + '%' : '-') + '</td>' +
      '</tr>';
  }).join('');
}

function renderActivity(rows) {
  document.getElementById('activityBody').innerHTML = rows.map(r => {
    const gain = r.realized_gain == null ? '-' : fmtSignedMoney(r.realized_gain, r.currency);
    return '<tr>' +
      '<td>' + esc(r.date) + '</td>' +
      '<td><strong>' + esc(r.symbol) + '</strong> <span class="muted">' + esc(r.name) + '</span></td>' +
      '<td>' + esc(r.type) + '</td>' +
      '<td class="num">' + Number(r.shares || 0).toFixed(2).replace(/\.?0+$/, '') + '</td>' +
      '<td class="num">' + fmtMoney(r.price, r.currency) + '</td>' +
      '<td class="num">' + gain + '</td>' +
      '</tr>';
  }).join('');
}

document.getElementById('refreshBtn').onclick = loadPortfolio;
document.getElementById('searchInput').oninput = () => currentState && renderHoldings(currentState.positions || [], currentState.display_currency || 'USD');
document.getElementById('blackoutBtn').onclick = async () => {
  const next = !(currentState && currentState.bridge_screen_blackout);
  await apiFetch('/api/device/screen-blackout', { method: 'POST', body: JSON.stringify({ enabled: next }) });
  await loadPortfolio();
};

loadUnlockStatus();
</script>
</body>
</html>
""".trimIndent()
