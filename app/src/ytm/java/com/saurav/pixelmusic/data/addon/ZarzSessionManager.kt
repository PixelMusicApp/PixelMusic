package com.saurav.pixelmusic.data.addon

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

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
        private const val SILENT_CHALLENGE_TIMEOUT_MS = 30_000L
        private const val SILENT_RETRY_COOLDOWN_MS = 5 * 60 * 1000L
        const val CALLBACK_SCHEME_PREFIX = "mornye://session-grant"
        private val SILENT_FOCUS_TURNSTILE_JS = """
            (function() {
              try {
                var style = document.createElement('style');
                style.textContent = [
                  'header, footer, nav, .donations, .projects, .copy-fallback, .hero-icon, .brand-shape { display: none !important; }'
                ].join('\n');
                (document.head || document.documentElement).appendChild(style);
                function focusTurnstile() {
                  var el = document.querySelector('.cf-turnstile, [id*="turnstile"], iframe[src*="challenges.cloudflare.com"]');
                  if (el && typeof el.scrollIntoView === 'function') {
                    el.scrollIntoView({ behavior: 'instant', block: 'center', inline: 'center' });
                  }
                }
                focusTurnstile();
                setTimeout(focusTurnstile, 1500);
                setTimeout(focusTurnstile, 3500);
                setTimeout(focusTurnstile, 6000);
              } catch (e) {}
            })();
        """.trimIndent()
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
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val providerMutexes = ZarzProvider.entries.associateWith { Mutex() }
    private val downloadMutexes = ZarzProvider.entries.associateWith { Mutex() }
    private val silentChallengeMutex = Mutex()
    private val cooldownUntilMs = ConcurrentHashMap<ZarzProvider, Long>()
    private val silentBlockedUntilMs = ConcurrentHashMap<ZarzProvider, Long>()
    private val silentInFlight = ZarzProvider.entries.associateWith { AtomicBoolean(false) }
    private val pendingActivityRetry = ZarzProvider.entries.associateWith { AtomicBoolean(false) }

    @Volatile
    private var currentActivityRef: WeakReference<Activity>? = null

    fun registerActiveActivity(activity: Activity) {
        if (!activity.isFinishing && !activity.isDestroyed) {
            currentActivityRef = WeakReference(activity)
        }
    }

    init {
        (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityResumed(activity: Activity) {
                    currentActivityRef = WeakReference(activity)
                    ZarzProvider.entries.forEach { provider ->
                        if (pendingActivityRetry.getValue(provider).compareAndSet(true, false) &&
                            !hasActiveSession(provider)
                        ) {
                            triggerBackgroundPrewarm(provider, forceRefresh = true)
                        }
                    }
                }

                override fun onActivityPaused(activity: Activity) {
                    if (currentActivityRef?.get() === activity) {
                        currentActivityRef = null
                    }
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                    if (currentActivityRef?.get() == null) {
                        currentActivityRef = WeakReference(activity)
                    }
                }

                override fun onActivityStarted(activity: Activity) {
                    currentActivityRef = WeakReference(activity)
                }

                override fun onActivityStopped(activity: Activity) {}
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

                override fun onActivityDestroyed(activity: Activity) {
                    if (currentActivityRef?.get() === activity) {
                        currentActivityRef = null
                    }
                }
            }
        )
    }

    private val httpClient: OkHttpClient by lazy {
        com.saurav.pixelmusic.data.network.NetworkProxyConfig.applyTo(OkHttpClient.Builder())
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    @Suppress("DEPRECATION")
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

    fun applyProviderCooldown(provider: ZarzProvider, body: String, defaultSeconds: Long = 10L) {
        val retryAfterMs = parseRetryAfterMs(body, defaultSeconds)
        applyCooldown(provider, retryAfterMs)
    }

    fun triggerBackgroundPrewarm(provider: ZarzProvider, forceRefresh: Boolean = false) {
        if (hasActiveSession(provider)) return
        if (forceRefresh) {
            silentBlockedUntilMs.remove(provider)
        } else {
            val blockedUntil = silentBlockedUntilMs[provider] ?: 0L
            if (System.currentTimeMillis() < blockedUntil) return
        }
        if (!silentInFlight.getValue(provider).compareAndSet(false, true)) return

        backgroundScope.launch {
            try {
                silentChallengeMutex.withLock {
                    if (hasActiveSession(provider)) return@withLock
                    val bootstrapState = bootstrap(provider, force = false)
                    if (bootstrapState is ZarzSessionState.NeedsVerification) {
                        Log.i(TAG, "Starting silent background verification for ${provider.id}")
                        stateFlows.getValue(provider).value = ZarzSessionState.Verifying
                        val grant = solveSilentChallenge(provider, bootstrapState.authUrl)
                        if (!grant.isNullOrBlank()) {
                            Log.i(TAG, "Silent verification obtained grant for ${provider.id}")
                            completeGrant(provider, grant)
                        } else {
                            Log.w(TAG, "Silent verification did not complete for ${provider.id}; manual verify available")
                            silentBlockedUntilMs[provider] = System.currentTimeMillis() + SILENT_RETRY_COOLDOWN_MS
                            stateFlows.getValue(provider).value = bootstrapState
                        }
                    }
                }
            } catch (error: Throwable) {
                Log.w(TAG, "Background prewarm error for ${provider.id}: ${error.message}")
            } finally {
                silentInFlight.getValue(provider).set(false)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun solveSilentChallenge(provider: ZarzProvider, authUrl: String): String? {
        return withTimeoutOrNull(SILENT_CHALLENGE_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val finished = AtomicBoolean(false)
                    var webView: WebView? = null

                    fun finish(grant: String?) {
                        if (!finished.compareAndSet(false, true)) return
                        val viewToDestroy = webView
                        webView = null
                        if (viewToDestroy != null) {
                            destroyWebViewSafely(viewToDestroy)
                        }
                        if (cont.isActive) {
                            cont.resume(grant)
                        }
                    }

                    val activeActivity = currentActivityRef?.get()
                        ?.takeIf { !it.isFinishing && !it.isDestroyed }
                    val hostDecorView = activeActivity?.window?.decorView as? ViewGroup
                    val attachedToWindow = hostDecorView != null
                    if (!attachedToWindow) {
                        pendingActivityRetry.getValue(provider).set(true)
                    }

                    val created = runCatching { WebView(activeActivity ?: context) }.getOrElse {
                        finish(null)
                        return@suspendCancellableCoroutine
                    }
                    webView = created

                    cont.invokeOnCancellation {
                        val viewToDestroy = webView
                        webView = null
                        if (viewToDestroy != null) {
                            viewToDestroy.post { destroyWebViewSafely(viewToDestroy) }
                        }
                    }

                    runCatching {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(created, true)
                    }

                    created.setBackgroundColor(Color.TRANSPARENT)
                    created.isFocusable = false
                    created.isFocusableInTouchMode = false
                    created.isClickable = false
                    created.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    created.setOnTouchListener { _, _ -> false }

                    if (hostDecorView != null) {
                        created.alpha = 0.01f
                        val density = activeActivity.resources.displayMetrics.density
                        val lp = FrameLayout.LayoutParams(
                            (360 * density).toInt().coerceAtLeast(360),
                            (420 * density).toInt().coerceAtLeast(420)
                        )
                        runCatching { hostDecorView.addView(created, lp) }
                            .onFailure {
                                created.layout(0, 0, 360, 420)
                                pendingActivityRetry.getValue(provider).set(true)
                            }
                    } else {
                        created.layout(0, 0, 360, 420)
                    }
                    created.onResume()

                    created.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        allowContentAccess = false
                        allowFileAccess = false
                        javaScriptCanOpenWindowsAutomatically = true
                    }

                    fun tryHandleCallback(url: String?): Boolean {
                        if (url.isNullOrBlank()) return false
                        if (!url.startsWith(CALLBACK_SCHEME_PREFIX, ignoreCase = true)) return false
                        val grant = runCatching { Uri.parse(url).getQueryParameter("grant") }
                            .getOrNull()
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                        finish(grant)
                        return true
                    }

                    created.webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                Log.w(TAG, "Silent WebView console error for ${provider.id}: ${consoleMessage.message()}")
                            }
                            return super.onConsoleMessage(consoleMessage)
                        }
                    }

                    created.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean = tryHandleCallback(request?.url?.toString())

                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: android.graphics.Bitmap?
                        ) {
                            if (tryHandleCallback(url)) {
                                view?.stopLoading()
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (!tryHandleCallback(url)) {
                                view?.evaluateJavascript(SILENT_FOCUS_TURNSTILE_JS, null)
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            Log.w(TAG, "Silent WebView HTTP ${errorResponse?.statusCode} for ${provider.id} (${request?.url})")
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                val failingUrl = request.url?.toString().orEmpty()
                                if (!failingUrl.startsWith(CALLBACK_SCHEME_PREFIX, ignoreCase = true)) {
                                    Log.w(TAG, "Silent WebView error for ${provider.id}: ${error?.description}")
                                    if (!attachedToWindow) {
                                        pendingActivityRetry.getValue(provider).set(true)
                                    }
                                    finish(null)
                                }
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            Log.w(TAG, "Silent WebView renderer crashed for ${provider.id}")
                            finish(null)
                            return true
                        }
                    }

                    created.postDelayed({
                        if (!finished.get() && webView === created) {
                            created.loadUrl(authUrl)
                        }
                    }, 120L)
                }
            }
        }
    }

    private fun destroyWebViewSafely(webView: WebView) {
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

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

    private fun isRetryableSameOperation503(response: ZarzHttpResponse): Boolean {
        if (response.code != 503 || response.body.isBlank()) return false
        return runCatching {
            val root = JSONObject(response.body)
            val code = root.optString("code").trim()
            val origin = root.optString("origin").trim()
            val retryable = root.optBoolean("retryable", false)
            val retryMode = root.optString("retry_mode").trim()
            code.equals("PROVIDER_UNAVAILABLE", ignoreCase = true) &&
                origin.equals("provider", ignoreCase = true) &&
                retryable &&
                retryMode.equals("same_operation", ignoreCase = true)
        }.getOrDefault(false)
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
        var response = executeSignedRequest(provider, session, method, url, jsonBody, extraHeaders)
            ?: return@withContext null

        val retryWaitMs = when {
            isRetryableSameOperation503(response) ->
                parseRetryAfterMs(response.body, 10L).coerceIn(2_000L, 12_000L)
            response.code == 429 && response.body.contains("V2_BUSY", ignoreCase = true) -> {
                val parsed = parseRetryAfterMs(response.body, 5L)
                if (parsed <= 10_000L) parsed.coerceAtLeast(2_000L) else null
            }
            else -> null
        }
        if (retryWaitMs != null) {
            Log.w(
                TAG,
                "Signed $method ${url.substringBefore('?')} got retryable HTTP ${response.code} for ${provider.id}; retrying in ${retryWaitMs / 1000L}s"
            )
            delay(retryWaitMs)
            val latestSession = ensureFreshSession(provider) ?: session
            response = executeSignedRequest(provider, latestSession, method, url, jsonBody, extraHeaders)
                ?: return@withContext null
        }

        when {
            response.code == 401 -> {
                Log.w(TAG, "Signed request got HTTP 401 for ${provider.id} on ${url.substringBefore('?')}; invalidating session")
                clearSession(provider)
                stateFlows.getValue(provider).value = ZarzSessionState.Failed("Session expired")
                triggerBackgroundPrewarm(provider, forceRefresh = false)
            }
            response.code == 428 || (!response.isSuccessful && response.body.contains("VERIFY_REQUIRED", ignoreCase = true)) -> {
                Log.w(TAG, "Signed request got HTTP ${response.code} (VERIFY_REQUIRED) for ${provider.id} on ${url.substringBefore('?')}; invalidating session")
                clearSession(provider)
                stateFlows.getValue(provider).value = ZarzSessionState.Failed("Verification required")
                triggerBackgroundPrewarm(provider, forceRefresh = false)
            }
            response.code == 429 -> {
                val retryAfterMs = parseRetryAfterMs(response.body, 8L)
                applyCooldown(provider, retryAfterMs)
                Log.w(
                    TAG,
                    "Signed $method ${url.substringBefore('?')} throttled for ${provider.id}: HTTP 429 (cooldown ${retryAfterMs / 1000L}s) ${response.body.take(180)}"
                )
            }
            response.code == 503 -> {
                Log.w(
                    TAG,
                    "Signed $method ${url.substringBefore('?')} unavailable for ${provider.id}: HTTP 503 ${response.body.take(180)}"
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
