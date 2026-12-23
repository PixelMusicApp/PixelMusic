package com.saurav.pixelmusic.data.addon

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import timber.log.Timber
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

enum class ZarzProvider(
    val id: String,
    val displayName: String,
    val appVersion: String,
    val ticketProvider: String
) {
    TIDAL(
        id = "tidal",
        displayName = "Tidal",
        appVersion = "tidal-web@1.2.5",
        ticketProvider = "tid"
    ),
    QOBUZ(
        id = "qobuz",
        displayName = "Qobuz",
        appVersion = "qobuz-web@1.2.21",
        ticketProvider = "qbz"
    )
}

sealed interface ZarzSessionState {
    data object Idle : ZarzSessionState
    data object Verifying : ZarzSessionState
    data class NeedsVerification(val authUrl: String) : ZarzSessionState
    data class Active(val expiresAtMs: Long) : ZarzSessionState
    data class Failed(val message: String) : ZarzSessionState
}

data class ZarzHttpResponse(
    val code: Int,
    val body: String,
    val isSuccessful: Boolean
)

@Singleton
class ZarzSessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "ZarzSessionManager"
        private const val PREFS_NAME = "zarz_sessions_secure"
        private const val FALLBACK_PREFS_NAME = "zarz_sessions_fallback"
        private const val API_V2_ROOT = "https://api.zarz.moe/v2"
        private const val SCHEME_LABEL = "ZARZ-HMAC-V1"
        private const val PLATFORM = "extension"
        private const val TIME_WINDOW_SECONDS = 300L
        private const val REFRESH_THRESHOLD_MS = 60 * 60 * 1000L // 1 hour before expiry
        private const val DEFAULT_SESSION_TTL_MS = 24 * 60 * 60 * 1000L
        const val CALLBACK_SCHEME_PREFIX = "mornye://session-grant"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val UTC_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                .withZone(ZoneOffset.UTC)
    }

    private data class StoredSession(
        val sessionId: String,
        val sessionSecret: String,
        val expiresAtMs: Long
    )

    private val secureRandom = SecureRandom()
    private val providerMutexes = ZarzProvider.entries.associateWith { Mutex() }
    private val downloadMutexes = ZarzProvider.entries.associateWith { Mutex() }
    private val cooldownUntilMs = ConcurrentHashMap<ZarzProvider, Long>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse { error ->
            Timber.tag(TAG).w(error, "Falling back to standard SharedPreferences for Zarz sessions")
            context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    private val stateFlows: Map<ZarzProvider, MutableStateFlow<ZarzSessionState>> =
        ZarzProvider.entries.associateWith { provider ->
            val stored = readSession(provider)
            val initial = if (stored != null && stored.expiresAtMs > System.currentTimeMillis()) {
                ZarzSessionState.Active(stored.expiresAtMs)
            } else {
                ZarzSessionState.Idle
            }
            MutableStateFlow(initial)
        }

    fun stateFlow(provider: ZarzProvider): StateFlow<ZarzSessionState> =
        stateFlows.getValue(provider).asStateFlow()

    fun hasActiveSession(provider: ZarzProvider): Boolean {
        val stored = readSession(provider) ?: return false
        return stored.expiresAtMs > System.currentTimeMillis()
    }

    fun isInCooldown(provider: ZarzProvider): Boolean {
        val until = cooldownUntilMs[provider] ?: return false
        if (System.currentTimeMillis() >= until) {
            cooldownUntilMs.remove(provider, until)
            return false
        }
        return true
    }

    suspend fun <T> withDownloadLock(provider: ZarzProvider, block: suspend () -> T): T =
        downloadMutexes.getValue(provider).withLock { block() }

    private fun applyCooldown(provider: ZarzProvider, retryAfterMs: Long) {
        val target = System.currentTimeMillis() + retryAfterMs
        cooldownUntilMs.compute(provider) { _, existing ->
            if (existing != null && existing > target) existing else target
        }
    }

    private fun parseRetryAfterMs(body: String, defaultSeconds: Long): Long {
        val seconds = runCatching {
            val root = JSONObject(body)
            val data = root.optJSONObject("data")
            listOf(
                root.optLong("retry_after_seconds", 0L),
                root.optLong("retry_after", 0L),
                data?.optLong("retry_after_seconds", 0L) ?: 0L,
                data?.optLong("retry_after", 0L) ?: 0L
            ).firstOrNull { it > 0L }
        }.getOrNull() ?: defaultSeconds
        return seconds.coerceIn(3L, 120L) * 1000L
    }

    private fun getOrCreateInstallId(provider: ZarzProvider): String {
        val key = "install_id_${provider.id}"
        val existing = prefs.getString(key, null)?.trim()
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(key, created).apply()
        return created
    }

    private fun readSession(provider: ZarzProvider): StoredSession? {
        val id = prefs.getString("session_id_${provider.id}", null)?.trim().orEmpty()
        val secret = prefs.getString("session_secret_${provider.id}", null)?.trim().orEmpty()
        val expiresAt = prefs.getLong("expires_at_${provider.id}", 0L)
        if (id.isBlank() || secret.isBlank() || expiresAt <= 0L) return null
        return StoredSession(id, secret, expiresAt)
    }

    private fun saveSession(provider: ZarzProvider, session: StoredSession) {
        prefs.edit()
            .putString("session_id_${provider.id}", session.sessionId)
            .putString("session_secret_${provider.id}", session.sessionSecret)
            .putLong("expires_at_${provider.id}", session.expiresAtMs)
            .apply()
        cooldownUntilMs.remove(provider)
        stateFlows.getValue(provider).value = ZarzSessionState.Active(session.expiresAtMs)
    }

    fun clearSession(provider: ZarzProvider) {
        cooldownUntilMs.remove(provider)
        prefs.edit()
            .remove("session_id_${provider.id}")
            .remove("session_secret_${provider.id}")
            .remove("expires_at_${provider.id}")
            .apply()
        stateFlows.getValue(provider).value = ZarzSessionState.Idle
    }

    suspend fun bootstrap(provider: ZarzProvider, force: Boolean = false): ZarzSessionState =
        withContext(Dispatchers.IO) {
            providerMutexes.getValue(provider).withLock {
                val now = System.currentTimeMillis()
                val existing = readSession(provider)
                if (!force && existing != null && existing.expiresAtMs > now) {
                    if (existing.expiresAtMs - now <= REFRESH_THRESHOLD_MS) {
                        val refreshed = refreshSessionLocked(provider, existing)
                        if (refreshed != null) {
                            return@withLock ZarzSessionState.Active(refreshed.expiresAtMs)
                        }
                    }
                    val active = ZarzSessionState.Active(existing.expiresAtMs)
                    stateFlows.getValue(provider).value = active
                    return@withLock active
                }

                stateFlows.getValue(provider).value = ZarzSessionState.Verifying
                val installId = getOrCreateInstallId(provider)
                val url = "$API_V2_ROOT/bootstrap".toHttpUrlOrNull()!!.newBuilder()
                    .addQueryParameter("app_version", provider.appVersion)
                    .addQueryParameter("install_id", installId)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mornye/${provider.appVersion}")
                    .get()
                    .build()

                val result = runCatching {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body.string().trim()
                        if (!response.isSuccessful) {
                            return@use ZarzSessionState.Failed("HTTP ${response.code}")
                        }
                        parseBootstrapResponse(provider, body)
                    }
                }.getOrElse { error ->
                    Timber.tag(TAG).w(error, "Bootstrap failed for %s", provider.id)
                    ZarzSessionState.Failed(error.message ?: "Network error")
                }

                stateFlows.getValue(provider).value = result
                result
            }
        }

    suspend fun completeGrant(provider: ZarzProvider, grant: String): ZarzSessionState =
        withContext(Dispatchers.IO) {
            val cleanGrant = grant.trim()
            if (cleanGrant.isBlank()) {
                val failed = ZarzSessionState.Failed("Empty verification grant")
                stateFlows.getValue(provider).value = failed
                return@withContext failed
            }
            providerMutexes.getValue(provider).withLock {
                stateFlows.getValue(provider).value = ZarzSessionState.Verifying
                val installId = getOrCreateInstallId(provider)
                val payload = JSONObject().apply {
                    put("grant", cleanGrant)
                    put("install_id", installId)
                    put("app_version", provider.appVersion)
                    put("platform", PLATFORM)
                }.toString()

                val request = Request.Builder()
                    .url("$API_V2_ROOT/session/exchange")
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mornye/${provider.appVersion}")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                val result = runCatching {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body.string().trim()
                        if (!response.isSuccessful) {
                            Timber.tag(TAG).w("Grant exchange failed for %s: HTTP %d %s", provider.id, response.code, body.take(200))
                            return@use ZarzSessionState.Failed("Exchange failed (HTTP ${response.code})")
                        }
                        val session = parseSessionFromJson(body)
                        if (session != null) {
                            saveSession(provider, session)
                            ZarzSessionState.Active(session.expiresAtMs)
                        } else {
                            ZarzSessionState.Failed("Invalid session response")
                        }
                    }
                }.getOrElse { error ->
                    Timber.tag(TAG).w(error, "Grant exchange error for %s", provider.id)
                    ZarzSessionState.Failed(error.message ?: "Network error")
                }

                stateFlows.getValue(provider).value = result
                result
            }
        }

    suspend fun requestDownloadTicket(provider: ZarzProvider, resourceIdentifier: String): String? {
        if (isInCooldown(provider)) return null
        val resourceHash = sha256Hex("${provider.ticketProvider}:track:${resourceIdentifier.lowercase(Locale.US)}")
        val payload = JSONObject().apply {
            put("capability", "download_ticket")
            put("provider", provider.ticketProvider)
            put("resource_hash", resourceHash)
        }.toString()

        val response = signedRequest(
            provider = provider,
            method = "POST",
            url = "$API_V2_ROOT/tickets",
            jsonBody = payload
        ) ?: return null

        if (!response.isSuccessful) {
            Log.w(TAG, "Ticket request failed for ${provider.id}: HTTP ${response.code} ${response.body.take(180)}")
            return null
        }

        return runCatching {
            val root = JSONObject(response.body)
            val data = root.optJSONObject("data")
            listOf(
                root.optString("ticket_id"),
                root.optString("ticket"),
                data?.optString("ticket_id").orEmpty(),
                data?.optString("ticket").orEmpty()
            ).firstOrNull { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun signedRequest(
        provider: ZarzProvider,
        method: String,
        url: String,
        jsonBody: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): ZarzHttpResponse? = withContext(Dispatchers.IO) {
        if (isInCooldown(provider)) return@withContext null
        val session = ensureFreshSession(provider) ?: return@withContext null
        val response = executeSignedRequest(provider, session, method, url, jsonBody, extraHeaders)
            ?: return@withContext null

        when {
            response.code == 401 -> {
                Log.w(TAG, "Signed request got HTTP 401 for ${provider.id} on ${url.substringBefore('?')}; invalidating session")
                clearSession(provider)
                stateFlows.getValue(provider).value = ZarzSessionState.Failed("Session expired")
            }
            response.code == 428 || (!response.isSuccessful && response.body.contains("VERIFY_REQUIRED", ignoreCase = true)) -> {
                Log.w(TAG, "Signed request got HTTP ${response.code} (VERIFY_REQUIRED) for ${provider.id} on ${url.substringBefore('?')}; invalidating session")
                clearSession(provider)
                stateFlows.getValue(provider).value = ZarzSessionState.Failed("Verification required")
            }
            response.code == 429 || response.code == 503 -> {
                val defaultSec = if (response.code == 503) 10L else 8L
                val retryAfterMs = parseRetryAfterMs(response.body, defaultSec)
                applyCooldown(provider, retryAfterMs)
                Log.w(
                    TAG,
                    "Signed $method ${url.substringBefore('?')} throttled/unavailable for ${provider.id}: HTTP ${response.code} (cooldown ${retryAfterMs / 1000L}s) ${response.body.take(180)}"
                )
            }
            !response.isSuccessful -> {
                Log.w(TAG, "Signed $method ${url.substringBefore('?')} failed for ${provider.id}: HTTP ${response.code} ${response.body.take(180)}")
            }
        }
        response
    }

    private suspend fun ensureFreshSession(provider: ZarzProvider): StoredSession? {
        val now = System.currentTimeMillis()
        val current = readSession(provider) ?: return null
        if (current.expiresAtMs <= now) {
            clearSession(provider)
            stateFlows.getValue(provider).value = ZarzSessionState.Failed("Session expired")
            return null
        }
        if (current.expiresAtMs - now > REFRESH_THRESHOLD_MS) {
            return current
        }
        return providerMutexes.getValue(provider).withLock {
            val rechecked = readSession(provider) ?: return@withLock null
            val currentNow = System.currentTimeMillis()
            if (rechecked.expiresAtMs <= currentNow) {
                clearSession(provider)
                return@withLock null
            }
            if (rechecked.expiresAtMs - currentNow > REFRESH_THRESHOLD_MS) {
                return@withLock rechecked
            }
            refreshSessionLocked(provider, rechecked) ?: rechecked
        }
    }

    private fun refreshSessionLocked(provider: ZarzProvider, current: StoredSession): StoredSession? {
        val installId = getOrCreateInstallId(provider)
        val payload = JSONObject().apply {
            put("install_id", installId)
        }.toString()
        val response = executeSignedRequest(
            provider = provider,
            session = current,
            method = "POST",
            url = "$API_V2_ROOT/session/refresh",
            jsonBody = payload
        ) ?: return null

        if (!response.isSuccessful) {
            Timber.tag(TAG).w("Session refresh failed for %s: HTTP %d", provider.id, response.code)
            return null
        }
        val refreshed = parseSessionFromJson(response.body) ?: return null
        saveSession(provider, refreshed)
        return refreshed
    }

    private fun executeSignedRequest(
        provider: ZarzProvider,
        session: StoredSession,
        method: String,
        url: String,
        jsonBody: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): ZarzHttpResponse? {
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        val upperMethod = method.uppercase(Locale.US)
        val bodyBytes = jsonBody?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
        val bodyHash = sha256Hex(bodyBytes)
        val now = Instant.now()
        val timestamp = UTC_FORMATTER.format(now)
        val nonce = randomHex(16)
        val window = now.epochSecond / TIME_WINDOW_SECONDS

        val rollingKey = base64UrlNoPad(
            hmacSha256(
                key = session.sessionSecret.toByteArray(Charsets.UTF_8),
                data = "$window:${session.sessionId}".toByteArray(Charsets.UTF_8)
            )
        )
        val canonical = listOf(
            SCHEME_LABEL,
            upperMethod,
            httpUrl.encodedPath,
            "",
            bodyHash,
            timestamp,
            nonce,
            session.sessionId,
            provider.appVersion,
            PLATFORM
        ).joinToString("\n")
        val signature = base64UrlNoPad(
            hmacSha256(
                key = rollingKey.toByteArray(Charsets.UTF_8),
                data = canonical.toByteArray(Charsets.UTF_8)
            )
        )

        val requestBuilder = Request.Builder()
            .url(httpUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "Mornye/${provider.appVersion}")
            .header("X-Zarz-Session", session.sessionId)
            .header("X-Zarz-Timestamp", timestamp)
            .header("X-Zarz-Nonce", nonce)
            .header("X-Zarz-Body-SHA256", bodyHash)
            .header("X-Zarz-Signature", signature)
            .header("X-Zarz-App-Version", provider.appVersion)
            .header("X-Zarz-Platform", PLATFORM)

        extraHeaders.forEach { (key, value) ->
            requestBuilder.header(key, value)
        }

        if (upperMethod == "GET" || upperMethod == "HEAD") {
            requestBuilder.method(upperMethod, null)
        } else {
            requestBuilder.method(upperMethod, (jsonBody ?: "").toRequestBody(JSON_MEDIA_TYPE))
        }

        return runCatching {
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                ZarzHttpResponse(
                    code = response.code,
                    body = response.body.string().trim(),
                    isSuccessful = response.isSuccessful
                )
            }
        }.getOrElse { error ->
            Timber.tag(TAG).w(error, "Signed %s %s failed for %s", upperMethod, httpUrl.encodedPath, provider.id)
            null
        }
    }

    private fun parseBootstrapResponse(provider: ZarzProvider, body: String): ZarzSessionState {
        val directSession = parseSessionFromJson(body)
        if (directSession != null) {
            saveSession(provider, directSession)
            return ZarzSessionState.Active(directSession.expiresAtMs)
        }
        val root = JSONObject(body)
        val data = root.optJSONObject("data") ?: root
        val directUrl = listOf(
            data.optString("auth_url"),
            data.optString("challenge_url"),
            data.optString("verification_url"),
            data.optString("url"),
            root.optString("auth_url"),
            root.optString("challenge_url")
        ).firstOrNull { it.startsWith("http://") || it.startsWith("https://") }

        if (!directUrl.isNullOrBlank()) {
            return ZarzSessionState.NeedsVerification(directUrl)
        }

        val challengeId = data.optString("challenge_id").ifBlank { data.optString("id") }
        val state = data.optString("state")
        if (challengeId.isNotBlank()) {
            val cb = buildString {
                append(CALLBACK_SCHEME_PREFIX)
                append("?cb_version=v2grant")
                if (state.isNotBlank()) {
                    append("&state=")
                    append(Uri.encode(state))
                }
            }
            val builtUrl = "$API_V2_ROOT/challenge?id=${Uri.encode(challengeId)}&cb=${Uri.encode(cb)}"
            return ZarzSessionState.NeedsVerification(builtUrl)
        }

        return ZarzSessionState.Failed("Verification URL unavailable")
    }

    private fun parseSessionFromJson(body: String): StoredSession? {
        return runCatching {
            val root = JSONObject(body)
            val data = root.optJSONObject("data") ?: root
            val sessionId = data.optString("session_id").ifBlank { root.optString("session_id") }.trim()
            val sessionSecret = data.optString("session_secret").ifBlank { root.optString("session_secret") }.trim()
            if (sessionId.isBlank() || sessionSecret.isBlank()) return@runCatching null

            val expiresRaw = data.optString("expires_at").ifBlank { root.optString("expires_at") }.trim()
            val expiresAtMs = runCatching {
                if (expiresRaw.isNotBlank()) Instant.parse(expiresRaw).toEpochMilli() else 0L
            }.getOrDefault(0L).takeIf { it > System.currentTimeMillis() }
                ?: (System.currentTimeMillis() + DEFAULT_SESSION_TTL_MS)

            StoredSession(
                sessionId = sessionId,
                sessionSecret = sessionSecret,
                expiresAtMs = expiresAtMs
            )
        }.getOrNull()
    }

    private fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(digest.size * 2) {
            for (b in digest) {
                append("%02x".format(Locale.US, b))
            }
        }
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun base64UrlNoPad(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun randomHex(numBytes: Int): String {
        val bytes = ByteArray(numBytes)
        secureRandom.nextBytes(bytes)
        return buildString(numBytes * 2) {
            for (b in bytes) {
                append("%02x".format(Locale.US, b))
            }
        }
    }
}
