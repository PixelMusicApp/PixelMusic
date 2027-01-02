package com.saurav.pixelmusic.utils

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import com.google.gson.annotations.SerializedName
import com.saurav.pixelmusic.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class GithubRelease(
    @SerializedName("tag_name", alternate = ["version", "versionName", "tagName", "tag"])
    val tagName: String? = null,
    @SerializedName("assets")
    val assets: List<GithubAsset>? = null,
    @SerializedName("body", alternate = ["changelog", "description", "notes"])
    val body: String? = null,
    @SerializedName("download_url", alternate = ["browser_download_url", "url"])
    val downloadUrl: String? = null,
    @SerializedName("previous_release")
    val previousRelease: GithubRelease? = null
)

data class GithubAsset(
    @SerializedName("download_url", alternate = ["browser_download_url", "url"])
    val downloadUrl: String? = null,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("size")
    val size: Long? = null
)

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    data class Error(val message: String) : UpdateState()
    data class UpToDate(
        val versionName: String? = null,
        val downloadUrl: String? = null,
        val changelog: String? = null,
        val apkName: String? = null,
        val apkSizeBytes: Long? = null,
        val previousVersionName: String? = null,
        val previousDownloadUrl: String? = null,
        val previousChangelog: String? = null,
        val previousApkName: String? = null,
        val previousApkSizeBytes: Long? = null
    ) : UpdateState()
    data class Available(
        val versionName: String, 
        val downloadUrl: String,
        val changelog: String? = null,
        val apkName: String? = null,
        val apkSizeBytes: Long? = null,
        val previousVersionName: String? = null,
        val previousDownloadUrl: String? = null,
        val previousChangelog: String? = null,
        val previousApkName: String? = null,
        val previousApkSizeBytes: Long? = null
    ) : UpdateState()
}

object InAppUpdater {
    private const val TAG = "InAppUpdater"
    private const val CHUNK_SIZE_BYTES = 2L * 1024L * 1024L // 2 MB per parallel chunk (fewer round-trips on high-RTT mobile networks)
    private const val PARALLEL_CONNECTIONS = 8
    private const val MIN_PARALLEL_BYTES = 2L * 1024L * 1024L // 2 MB threshold for segmented download
    private const val CHUNK_MAX_RETRIES = 4
    private const val STREAM_BUFFER_SIZE = 128 * 1024

    private enum class ChunkProvider {
        OKHTTP_PRIMARY,
        HTTP_URL_CONNECTION,
        OKHTTP_SECONDARY
    }

    private fun buildClient(forceHttp11: Boolean = false): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply {
                maxRequests = 48
                maxRequestsPerHost = 16
            })
            .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .fastFallback(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
        if (forceHttp11) {
            // Force independent TCP sockets per parallel worker instead of multiplexing all chunks onto 1 HTTP/2 stream
            builder.protocols(listOf(Protocol.HTTP_1_1))
        }
        return builder.build()
    }

    private val client = buildClient(forceHttp11 = false)
    private val chunkClientPrimary = buildClient(forceHttp11 = true)
    private val chunkClientSecondary = buildClient(forceHttp11 = true)

    // Update middleman (Cloudflare Worker): the app never talks to GitHub
    // directly, so a decompiled APK reveals no repo and no token.
    // Test builds get "?channel=test" appended by the Test.yaml workflow.
    private const val UPDATE_CHECK_URL = "https://pixelmusic-updater.atappu805.workers.dev/updater/check"

    /**
     * Parses release JSON directly via org.json so R8 Full Mode / ProGuard
     * minification can never strip or obfuscate model fields or constructors.
     */
    private fun parseGithubRelease(json: JSONObject): GithubRelease {
        fun JSONObject.firstNonBlankString(vararg keys: String): String? {
            for (key in keys) {
                if (!has(key) || isNull(key)) continue
                val value = optString(key, "").trim()
                if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                    return value
                }
            }
            return null
        }

        val assetsList = mutableListOf<GithubAsset>()
        val assetsArray: JSONArray? = json.optJSONArray("assets")
        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val obj = assetsArray.optJSONObject(i) ?: continue
                val assetUrl = obj.firstNonBlankString("download_url", "browser_download_url", "url")
                val assetName = obj.firstNonBlankString("name")
                val assetSize = if (obj.has("size") && !obj.isNull("size")) obj.optLong("size", -1L).takeIf { it > 0L } else null
                assetsList.add(
                    GithubAsset(
                        downloadUrl = assetUrl,
                        name = assetName,
                        size = assetSize
                    )
                )
            }
        }

        val previousObj = json.optJSONObject("previous_release")
        return GithubRelease(
            tagName = json.firstNonBlankString("tag_name", "version", "versionName", "tagName", "tag"),
            assets = assetsList,
            body = json.firstNonBlankString("body", "changelog", "description", "notes"),
            downloadUrl = json.firstNonBlankString("download_url", "browser_download_url", "url"),
            previousRelease = previousObj?.let { parseGithubRelease(it) }
        )
    }

    private fun resolveDownloadDir(context: Context): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.cacheDir, "apk_updates")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private const val UPDATE_PREFS_NAME = "PixelMusicUpdatePrefs"
    private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
    private const val KEY_CACHED_UPDATE_JSON = "cached_update_json"
    private const val KEY_CACHED_FOR_VERSION = "cached_for_version"
    private const val DAILY_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    @Volatile
    private var appContext: Context? = null

    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchLock = Any()
    private var prefetchedVersion: String? = null
    private var prefetchedCheck: Deferred<UpdateState>? = null
    @Volatile
    private var prefetchedResult: UpdateState? = null

    val latestUpdateState = MutableStateFlow<UpdateState?>(null)
    val openUpdateSheetEvent = MutableStateFlow(false)

    fun init(context: Context) {
        val app = context.applicationContext
        if (appContext != null) return
        appContext = app
        hydrateCachedState(app, BuildConfig.VERSION_NAME)
    }

    private fun hydrateCachedState(context: Context, currentVersion: String) {
        runCatching {
            val prefs = context.getSharedPreferences(UPDATE_PREFS_NAME, Context.MODE_PRIVATE)
            val cachedVer = prefs.getString(KEY_CACHED_FOR_VERSION, null)
            val cachedJson = prefs.getString(KEY_CACHED_UPDATE_JSON, null)
            if (cachedVer == currentVersion && !cachedJson.isNullOrBlank()) {
                val parsed = buildStateFromReleaseJson(cachedJson, currentVersion)
                if (parsed != null) {
                    latestUpdateState.value = parsed
                    prefetchedResult = parsed
                }
            }
        }
    }

    private fun persistCheckResult(currentVersion: String, rawJson: String) {
        val ctx = appContext ?: return
        runCatching {
            ctx.getSharedPreferences(UPDATE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_AUTO_CHECK_MS, System.currentTimeMillis())
                .putString(KEY_CACHED_FOR_VERSION, currentVersion)
                .putString(KEY_CACHED_UPDATE_JSON, rawJson)
                .apply()
        }
    }

    fun isDailyCheckDue(currentVersion: String): Boolean {
        val ctx = appContext ?: return false
        val prefs = ctx.getSharedPreferences(UPDATE_PREFS_NAME, Context.MODE_PRIVATE)
        val cachedVer = prefs.getString(KEY_CACHED_FOR_VERSION, null)
        if (cachedVer != currentVersion) return true
        val lastCheckMs = prefs.getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
        if (lastCheckMs <= 0L) return true
        return (System.currentTimeMillis() - lastCheckMs) >= DAILY_CHECK_INTERVAL_MS
    }

    /**
     * Kicks off the single daily automatic update check on app launch only if 24 hours
     * have elapsed since the last check. Otherwise reuses the cached result with 0 network calls.
     */
    fun prefetchUpdateCheck(currentVersion: String) {
        synchronized(prefetchLock) {
            if (!isDailyCheckDue(currentVersion)) return
            val existing = prefetchedCheck
            val alreadyUsable = prefetchedVersion == currentVersion && existing != null && (
                existing.isActive ||
                    (existing.isCompleted && !existing.isCancelled && prefetchedResult !is UpdateState.Error)
            )
            if (alreadyUsable) return
            prefetchedVersion = currentVersion
            prefetchedResult = null
            prefetchedCheck = prefetchScope.async {
                checkForUpdate(currentVersion, forceRefresh = false).also { result ->
                    prefetchedResult = result
                }
            }
        }
    }

    /**
     * Awaits an in-flight daily prefetch if one was due, or returns the cached state without
     * issuing any network request.
     */
    suspend fun awaitPrefetchedOrCached(currentVersion: String): UpdateState? {
        val deferred = synchronized(prefetchLock) {
            if (prefetchedVersion == currentVersion) prefetchedCheck else null
        }
        if (deferred != null) {
            val result = runCatching { deferred.await() }.getOrNull()
            if (result != null && result !is UpdateState.Error) {
                return result
            }
        }
        return latestUpdateState.value
    }

    /**
     * Strict once-per-24-hours gate used by background WorkManager so periodic runs never
     * double-check on a day the app already checked.
     */
    suspend fun checkForUpdateOncePerDay(currentVersion: String): UpdateState? {
        if (!isDailyCheckDue(currentVersion)) {
            return latestUpdateState.value
        }
        return checkForUpdate(currentVersion, forceRefresh = false)
    }

    private fun buildStateFromReleaseJson(body: String, currentVersion: String): UpdateState? {
        val release = parseGithubRelease(JSONObject(body))
        val tagName = release.tagName
        if (tagName.isNullOrBlank()) return null

        val isUpdate = isNewerVersion(tagName, currentVersion)
        val apkAssets = release.assets?.filter { it.name?.endsWith(".apk", ignoreCase = true) == true } ?: emptyList()
        val apkAsset = selectBestApkForDevice(apkAssets)
        val downloadUrl = apkAsset?.downloadUrl ?: release.downloadUrl
        val resolvedApkName = resolveApkFileName(downloadUrl, tagName, apkAsset?.name)
        val resolvedApkSize = apkAsset?.size?.takeIf { it > 0L }

        val prevRel = release.previousRelease
        val prevTag = prevRel?.tagName?.takeIf { it.isNotBlank() }
        val prevApkAssets = prevRel?.assets?.filter { it.name?.endsWith(".apk", ignoreCase = true) == true } ?: emptyList()
        val prevApkAsset = selectBestApkForDevice(prevApkAssets)
        val prevDownloadUrl = prevApkAsset?.downloadUrl ?: prevRel?.downloadUrl
        val prevApkName = prevTag?.let { resolveApkFileName(prevDownloadUrl, it, prevApkAsset?.name) }
        val prevApkSize = prevApkAsset?.size?.takeIf { it > 0L }

        if (!downloadUrl.isNullOrBlank()) {
            currentDownloadUrl = downloadUrl
        }
        currentVersionName = tagName
        currentChangelog = release.body
        currentApkDisplayName = resolvedApkName
        if (resolvedApkSize != null && totalBytes <= 0L) {
            totalBytes = resolvedApkSize
        }

        return if (isUpdate && !downloadUrl.isNullOrBlank()) {
            UpdateState.Available(
                versionName = tagName,
                downloadUrl = downloadUrl,
                changelog = release.body,
                apkName = resolvedApkName,
                apkSizeBytes = resolvedApkSize,
                previousVersionName = prevTag,
                previousDownloadUrl = prevDownloadUrl,
                previousChangelog = prevRel?.body,
                previousApkName = prevApkName,
                previousApkSizeBytes = prevApkSize
            )
        } else {
            UpdateState.UpToDate(
                versionName = tagName,
                downloadUrl = downloadUrl,
                changelog = release.body,
                apkName = resolvedApkName,
                apkSizeBytes = resolvedApkSize,
                previousVersionName = prevTag,
                previousDownloadUrl = prevDownloadUrl,
                previousChangelog = prevRel?.body,
                previousApkName = prevApkName,
                previousApkSizeBytes = prevApkSize
            )
        }
    }

    fun requestOpenUpdateSheet() {
        openUpdateSheetEvent.value = true
    }

    fun consumeOpenUpdateSheetEvent() {
        openUpdateSheetEvent.value = false
    }

    fun getDeviceArchitecture(): String {
        return android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
    }

    private fun sanitizeApkBasename(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val base = File(raw.replace('\\', '/')).name.trim()
        if (base.isBlank() || base == "." || base == ".." || base.contains("..")) return null
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return cleaned.takeIf { it.endsWith(".apk", ignoreCase = true) && it.length > 4 }
    }

    private fun resolveSafeApkFile(context: Context, fileName: String): File {
        val dir = resolveDownloadDir(context)
        val safeName = sanitizeApkBasename(fileName) ?: "PixelMusic-update.apk"
        val candidate = File(dir, safeName)
        val canonicalDir = dir.canonicalPath
        val canonicalCandidate = candidate.canonicalPath
        if (!canonicalCandidate.startsWith(canonicalDir + File.separator)) {
            throw SecurityException("Refusing APK path outside download directory: $fileName")
        }
        return candidate
    }

    @Suppress("DEPRECATION")
    private fun verifyApkSigningCertMatches(context: Context, apkFile: File): Boolean {
        return runCatching {
            val pm = context.packageManager
            val installedDigests: Set<String>
            val apkDigests: Set<String>
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                val installedInfo = pm.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                )
                val apkInfo = pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                ) ?: return false
                if (apkInfo.packageName != context.packageName) return false
                val installedSigs = installedInfo.signingInfo?.apkContentsSigners.orEmpty()
                val apkSigs = apkInfo.signingInfo?.apkContentsSigners.orEmpty()
                installedDigests = installedSigs.map { sha256Bytes(it.toByteArray()) }.toSet()
                apkDigests = apkSigs.map { sha256Bytes(it.toByteArray()) }.toSet()
            } else {
                val installedInfo = pm.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_SIGNATURES
                )
                val apkInfo = pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    android.content.pm.PackageManager.GET_SIGNATURES
                ) ?: return false
                if (apkInfo.packageName != context.packageName) return false
                installedDigests = installedInfo.signatures.orEmpty().map { sha256Bytes(it.toByteArray()) }.toSet()
                apkDigests = apkInfo.signatures.orEmpty().map { sha256Bytes(it.toByteArray()) }.toSet()
            }
            installedDigests.isNotEmpty() && apkDigests.isNotEmpty() && installedDigests == apkDigests
        }.getOrDefault(false)
    }

    private fun sha256Bytes(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun resolveApkFileName(
        downloadUrl: String?,
        versionName: String,
        assetName: String? = null
    ): String {
        sanitizeApkBasename(assetName)?.let { return it }
        val fromUrl = downloadUrl
            ?.substringBefore("?")
            ?.substringAfterLast("/")
        sanitizeApkBasename(fromUrl)?.let { return it }
        val arch = getDeviceArchitecture().replace(Regex("[^A-Za-z0-9._-]"), "_")
        val cleanVer = versionName.ifBlank { "latest" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "PixelMusic-$arch-$cleanVer.apk"
    }

    private fun extractVersionParts(raw: String): List<Int> {
        val normalized = raw.trim()
            .replaceFirst(Regex("^(?:offline|ytm|online)-", RegexOption.IGNORE_CASE), "")
            .removePrefix("v")
            .removePrefix("V")
        val core = normalized
            .substringBefore("-")
            .substringBefore("+")
            .replace(Regex("[^0-9.]"), "")
            .trim('.')
        if (core.isBlank()) return emptyList()
        return core.split('.').mapNotNull { it.toIntOrNull() }
    }

    fun isNewerVersion(latest: String?, current: String?): Boolean {
        if (latest.isNullOrBlank() || current.isNullOrBlank()) return false

        val isLatestTest = latest.contains("test-build", ignoreCase = true)
        val isCurrentTest = current.contains("test-build", ignoreCase = true)

        if (isLatestTest && isCurrentTest) {
            val numLatest = latest.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0
            val numCurrent = current.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0
            return numLatest > numCurrent
        }

        if (isLatestTest != isCurrentTest) {
            return false
        }

        val partsL = extractVersionParts(latest)
        val partsC = extractVersionParts(current)

        if (partsL.isEmpty() || partsC.isEmpty()) return false

        val maxLen = maxOf(partsL.size, partsC.size)
        for (i in 0 until maxLen) {
            val vL = partsL.getOrElse(i) { 0 }
            val vC = partsC.getOrElse(i) { 0 }
            if (vL > vC) return true
            if (vL < vC) return false
        }
        return false
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        forceRefresh: Boolean = false
    ): UpdateState = withContext(Dispatchers.IO) {
        try {
            val baseUrl = if (UPDATE_CHECK_URL.contains("?")) {
                UPDATE_CHECK_URL
            } else if (currentVersion.contains("test-build", ignoreCase = true)) {
                "$UPDATE_CHECK_URL?channel=test"
            } else if (BuildConfig.UPDATE_CHANNEL.isNotBlank()) {
                "$UPDATE_CHECK_URL?channel=${BuildConfig.UPDATE_CHANNEL}"
            } else {
                UPDATE_CHECK_URL
            }
            val targetUrl = if (forceRefresh) {
                val sep = if (baseUrl.contains("?")) "&" else "?"
                "$baseUrl${sep}_t=${System.currentTimeMillis()}"
            } else {
                baseUrl
            }

            val request = Request.Builder()
                .url(targetUrl)
                .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "PixelMusic/$currentVersion (Android)")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Update check failed: HTTP ${response.code} for $targetUrl")
                    return@withContext UpdateState.Error("Update server returned HTTP ${response.code}")
                }
                val body = response.body.string()
                if (body.isBlank()) {
                    Log.w(TAG, "Update check returned empty body for $targetUrl")
                    return@withContext UpdateState.Error("Empty response from update server")
                }

                val parsedState = buildStateFromReleaseJson(body, currentVersion)
                if (parsedState == null) {
                    Log.w(TAG, "Update check missing tag_name in response")
                    return@withContext UpdateState.Error("Invalid update metadata")
                }
                persistCheckResult(currentVersion, body)
                latestUpdateState.value = parsedState
                return@withContext parsedState
            }
        } catch (e: Exception) {
            Log.w(TAG, "Update check exception: ${e.message}", e)
            return@withContext UpdateState.Error(e.message ?: "Could not reach update server")
        }
    }

    private fun selectBestApkForDevice(assets: List<GithubAsset>): GithubAsset? {
        val validAssets = assets.filter { !it.downloadUrl.isNullOrBlank() }
        if (validAssets.isEmpty()) return null
        if (validAssets.size == 1) return validAssets.first() 

        val deviceAbis = android.os.Build.SUPPORTED_ABIS.map { it.lowercase() }

        for (abi in deviceAbis) {
            val abiMatch = when {
                abi.contains("arm64") -> validAssets.firstOrNull { it.name?.contains("arm64", ignoreCase = true) == true || it.name?.contains("v8a", ignoreCase = true) == true }
                abi.contains("v7") -> validAssets.firstOrNull { it.name?.contains("armv7", ignoreCase = true) == true || it.name?.contains("v7a", ignoreCase = true) == true }
                abi.contains("x86_64") -> validAssets.firstOrNull { it.name?.contains("x86_64", ignoreCase = true) == true }
                abi.contains("x86") -> validAssets.firstOrNull { it.name?.contains("x86", ignoreCase = true) == true }
                else -> null
            }
            if (abiMatch != null) return abiMatch
        }

        val universalMatch = validAssets.firstOrNull { it.name?.contains("universal", ignoreCase = true) == true }
        if (universalMatch != null) return universalMatch

        return validAssets.first()
    }

    sealed class GlobalDownloadState {
        object Idle : GlobalDownloadState()
        data class Downloading(val progress: Float, val isPaused: Boolean, val versionName: String, val totalBytes: Long, val downloadedBytes: Long) : GlobalDownloadState()
        data class Finished(val apkFile: File, val versionName: String) : GlobalDownloadState()
        data class Error(val message: String) : GlobalDownloadState()
    }

    private val updaterScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var downloadJob: kotlinx.coroutines.Job? = null
    
    val downloadState = MutableStateFlow<GlobalDownloadState>(GlobalDownloadState.Idle)
    
    private var currentDownloadUrl: String? = null
    private var currentFileName: String? = null
    private var currentVersionName: String? = null
    private var currentApkDisplayName: String? = null
    private var currentChangelog: String? = null
    private var downloadedBytes = 0L
    private var totalBytes = 0L
    private var chunkedDownloadUrl: String? = null
    private var totalChunkCount = 0
    private val completedChunkIndices = Collections.synchronizedSet(mutableSetOf<Int>())
    private val completedChunkBytes = AtomicLong(0L)

    private data class ChunkProbeResult(
        val directUrl: String,
        val totalBytes: Long
    )

    private fun resetChunkTracking() {
        chunkedDownloadUrl = null
        totalChunkCount = 0
        completedChunkIndices.clear()
        completedChunkBytes.set(0L)
    }

    private fun probeRangeSupport(url: String): ChunkProbeResult? {
        val probeRanges = listOf("bytes=0-0", "bytes=0-1023")
        for (rangeHeader in probeRanges) {
            try {
                val probeReq = Request.Builder()
                    .url(url)
                    .header("User-Agent", "PixelMusic (Android)")
                    .header("Accept-Encoding", "identity")
                    .header("Range", rangeHeader)
                    .build()
                chunkClientPrimary.newCall(probeReq).execute().use { resp ->
                    val directUrl = resp.request.url.toString().ifBlank { url }
                    if (resp.code == 206) {
                        val total = resp.header("Content-Range")
                            ?.substringAfter("/", "")
                            ?.trim()
                            ?.toLongOrNull()
                            ?: return null
                        if (total < MIN_PARALLEL_BYTES) return null
                        return ChunkProbeResult(directUrl = directUrl, totalBytes = total)
                    }
                    // Some proxies return 200 on bytes=0-0 even when Range is advertised via Accept-Ranges
                    if (resp.code == 200 &&
                        resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                    ) {
                        val contentLen = resp.header("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                        if (contentLen >= MIN_PARALLEL_BYTES) {
                            return ChunkProbeResult(directUrl = directUrl, totalBytes = contentLen)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Range probe ($rangeHeader) failed: ${e.message}")
            }
        }
        Log.w(TAG, "Range probe unsupported, falling back to single-stream download")
        return null
    }

    private fun downloadChunkViaHttpUrlConnection(
        targetUrl: String,
        chunkStart: Long,
        chunkEnd: Long,
        buffer: ByteArray,
        channel: java.nio.channels.FileChannel,
        isActiveCheck: () -> Boolean,
        onBytesWritten: (Int) -> Unit
    ): Long {
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PixelMusic (Android)")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("Range", "bytes=$chunkStart-$chunkEnd")
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_PARTIAL) {
                throw IOException("HttpURLConnection expected HTTP 206, got $code")
            }
            var writePos = chunkStart
            var chunkWritten = 0L
            conn.inputStream.use { stream ->
                while (isActiveCheck()) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    if (read == 0) continue
                    val byteBuf = ByteBuffer.wrap(buffer, 0, read)
                    while (byteBuf.hasRemaining()) {
                        writePos += channel.write(byteBuf, writePos)
                    }
                    chunkWritten += read
                    onBytesWritten(read)
                }
            }
            return chunkWritten
        } finally {
            conn.disconnect()
        }
    }

    fun getResolvedDownloadUrl(): String? = when (val state = latestUpdateState.value) {
        is UpdateState.Available -> state.downloadUrl
        is UpdateState.UpToDate -> state.downloadUrl ?: currentDownloadUrl
        else -> currentDownloadUrl
    }

    fun getResolvedVersionName(): String? = when (val state = latestUpdateState.value) {
        is UpdateState.Available -> state.versionName
        is UpdateState.UpToDate -> state.versionName ?: currentVersionName
        else -> currentVersionName
    }

    fun getResolvedChangelog(): String? = when (val state = latestUpdateState.value) {
        is UpdateState.Available -> state.changelog
        is UpdateState.UpToDate -> state.changelog ?: currentChangelog
        else -> currentChangelog
    }

    fun getResolvedApkName(): String? = when (val state = latestUpdateState.value) {
        is UpdateState.Available -> state.apkName ?: currentApkDisplayName
        is UpdateState.UpToDate -> state.apkName ?: currentApkDisplayName
        else -> currentApkDisplayName
    }

    fun getResolvedApkSizeBytes(): Long? = when (val state = latestUpdateState.value) {
        is UpdateState.Available -> state.apkSizeBytes ?: totalBytes.takeIf { it > 0L }
        is UpdateState.UpToDate -> state.apkSizeBytes ?: totalBytes.takeIf { it > 0L }
        else -> totalBytes.takeIf { it > 0L }
    }

    private var isReceiverRegistered = false
    private val actionReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                "PIXELMUSIC_PAUSE" -> pauseDownload()
                "PIXELMUSIC_RESUME" -> resumeDownload(context)
                "PIXELMUSIC_CANCEL" -> cancelDownload(context)
            }
        }
    }

    private fun registerReceiverIfNeeded(context: Context) {
        if (!isReceiverRegistered) {
            val filter = android.content.IntentFilter().apply {
                addAction("PIXELMUSIC_PAUSE")
                addAction("PIXELMUSIC_RESUME")
                addAction("PIXELMUSIC_CANCEL")
            }
            androidx.core.content.ContextCompat.registerReceiver(
                context.applicationContext, 
                actionReceiver, 
                filter, 
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isReceiverRegistered = true
        }
    }

    private fun buildOpenUpdateSheetPendingIntent(context: Context): android.app.PendingIntent {
        val openIntent = Intent(context, com.saurav.pixelmusic.MainActivity::class.java).apply {
            action = "OPEN_UPDATE_SHEET"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_UPDATE_SHEET", true)
        }
        return android.app.PendingIntent.getActivity(
            context,
            4,
            openIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val UPDATE_PROGRESS_CHANNEL_ID = "app_updates_progress"

    fun createNotificationChannel(context: Context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val channel = android.app.NotificationChannel(
                "app_updates", 
                "App Updates", 
                android.app.NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when a new app update is available or ready to install"
            }
            val progressChannel = android.app.NotificationChannel(
                UPDATE_PROGRESS_CHANNEL_ID,
                "App Update Downloads",
                android.app.NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent progress notifications while downloading app updates"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
            notificationManager.createNotificationChannel(progressChannel)
        }
    }

    fun startOrResumeDownload(
        context: Context,
        url: String,
        versionName: String,
        apkName: String? = null,
        changelog: String? = null
    ) {
        val parsedUri = runCatching { android.net.Uri.parse(url.trim()) }.getOrNull()
        if (url.isBlank() || parsedUri == null || !parsedUri.scheme.equals("https", ignoreCase = true) || parsedUri.host.isNullOrBlank()) {
            downloadState.value = GlobalDownloadState.Error("Update URL must use HTTPS")
            return
        }
        if (downloadJob?.isActive == true) return
        
        appContext = context.applicationContext
        createNotificationChannel(appContext!!)
        registerReceiverIfNeeded(appContext!!)

        if (currentDownloadUrl != null && currentDownloadUrl != url) {
            downloadedBytes = 0L
            totalBytes = 0L
            resetChunkTracking()
        }

        currentDownloadUrl = url
        currentVersionName = versionName
        if (!apkName.isNullOrBlank()) currentApkDisplayName = apkName
        if (!changelog.isNullOrBlank()) currentChangelog = changelog
        currentFileName = resolveApkFileName(url, versionName, apkName)
        val file = resolveSafeApkFile(context, currentFileName!!)

        fun finishDownload() {
            if (!verifyApkSigningCertMatches(appContext!!, file)) {
                if (file.exists()) file.delete()
                downloadedBytes = 0L
                totalBytes = 0L
                resetChunkTracking()
                downloadState.value = GlobalDownloadState.Error("Update APK signature verification failed")
                return
            }
            downloadState.value = GlobalDownloadState.Finished(file, versionName)
            
            try {
                val authority = "${appContext!!.packageName}.provider"
                val apkUri = FileProvider.getUriForFile(appContext!!, authority, file)
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                }

                val pendingInstall = android.app.PendingIntent.getActivity(
                    appContext, 0, installIntent, 
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                
                val finishedNotif = androidx.core.app.NotificationCompat.Builder(appContext!!, "app_updates")
                    .setSmallIcon(com.saurav.pixelmusic.R.drawable.monochrome_player)
                    .setContentTitle("Download Complete")
                    .setContentText("Tap to install PixelMusic $versionName")
                    .setContentIntent(pendingInstall)
                    .addAction(android.R.drawable.stat_sys_download_done, "Install", pendingInstall)
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                    .build()
                    
                val notificationManager = appContext!!.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                notificationManager.cancel(999)
                notificationManager.notify(999, finishedNotif)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (downloadState.value is GlobalDownloadState.Finished && file.exists()) {
            return
        }

        downloadState.value = GlobalDownloadState.Downloading(
            progress = if (totalBytes > 0) downloadedBytes.toFloat() / totalBytes.toFloat() else 0f, 
            isPaused = false,
            versionName = versionName,
            totalBytes = totalBytes,
            downloadedBytes = downloadedBytes
        )

        downloadJob = updaterScope.launch {
            try {
                val notificationManager = appContext!!.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                val notifId = 999
                val pauseIntent = android.app.PendingIntent.getBroadcast(
                    appContext, 1,
                    Intent("PIXELMUSIC_PAUSE").setPackage(appContext!!.packageName),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                val cancelIntent = android.app.PendingIntent.getBroadcast(
                    appContext, 3,
                    Intent("PIXELMUSIC_CANCEL").setPackage(appContext!!.packageName),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                val pendingOpenIntent = buildOpenUpdateSheetPendingIntent(appContext!!)
                val lastEmitTime = AtomicLong(0L)
                val lastNotifTime = AtomicLong(0L)

                fun emitProgress(currentBytes: Long, force: Boolean = false) {
                    val clampedBytes = if (totalBytes > 0L) currentBytes.coerceIn(0L, totalBytes) else currentBytes.coerceAtLeast(0L)
                    downloadedBytes = clampedBytes
                    val now = System.currentTimeMillis()
                    val prevEmit = lastEmitTime.get()
                    if (!force && now - prevEmit <= 150L) return
                    if (!force && !lastEmitTime.compareAndSet(prevEmit, now)) return
                    if (force) lastEmitTime.set(now)

                    val progress = if (totalBytes > 0L) (clampedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    downloadState.value = GlobalDownloadState.Downloading(progress, false, versionName, totalBytes, clampedBytes)

                    val prevNotif = lastNotifTime.get()
                    if (force || prevNotif == 0L || now - prevNotif >= 750L) {
                        if (force || lastNotifTime.compareAndSet(prevNotif, now)) {
                            if (force) lastNotifTime.set(now)
                            val totalMb = totalBytes / (1024f * 1024f)
                            val downMb = clampedBytes / (1024f * 1024f)
                            val mbString = if (totalBytes > 0L) {
                                String.format(Locale.US, "%.1f / %.1f MB", downMb, totalMb)
                            } else {
                                String.format(Locale.US, "%.1f MB downloaded", downMb)
                            }

                            val notif = androidx.core.app.NotificationCompat.Builder(appContext!!, UPDATE_PROGRESS_CHANNEL_ID)
                                .setSmallIcon(android.R.drawable.stat_sys_download)
                                .setContentTitle("Downloading Update $versionName")
                                .setContentText(mbString)
                                .setProgress(100, (progress * 100).toInt(), totalBytes <= 0L)
                                .setContentIntent(pendingOpenIntent)
                                .addAction(android.R.drawable.ic_media_pause, "Pause", pauseIntent)
                                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
                                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
                                .setCategory(androidx.core.app.NotificationCompat.CATEGORY_PROGRESS)
                                .setOnlyAlertOnce(true)
                                .setSilent(true)
                                .setOngoing(true)
                                .build()
                            notificationManager.notify(notifId, notif)
                        }
                    }
                }

                // Try 8-connection parallel 1 MB segmented Range download first
                val probe = probeRangeSupport(url)
                if (probe != null && isActive) {
                    val expectedTotal = probe.totalBytes
                    val chunkCount = ((expectedTotal + CHUNK_SIZE_BYTES - 1L) / CHUNK_SIZE_BYTES).toInt()
                    val canResumeChunks = chunkedDownloadUrl == url &&
                        totalBytes == expectedTotal &&
                        totalChunkCount == chunkCount &&
                        file.exists() &&
                        file.length() == expectedTotal

                    if (!canResumeChunks) {
                        if (file.exists()) file.delete()
                        resetChunkTracking()
                        chunkedDownloadUrl = url
                        totalBytes = expectedTotal
                        totalChunkCount = chunkCount
                        downloadedBytes = 0L
                    }

                    val pendingChunks = ArrayDeque<Int>()
                    var resumedBytes = 0L
                    for (idx in 0 until chunkCount) {
                        val cStart = idx.toLong() * CHUNK_SIZE_BYTES
                        val cEnd = minOf(expectedTotal - 1L, cStart + CHUNK_SIZE_BYTES - 1L)
                        val cLen = cEnd - cStart + 1L
                        if (completedChunkIndices.contains(idx)) {
                            resumedBytes += cLen
                        } else {
                            pendingChunks.addLast(idx)
                        }
                    }
                    completedChunkBytes.set(resumedBytes)
                    emitProgress(resumedBytes, force = true)

                    if (pendingChunks.isEmpty() && file.exists() && file.length() == expectedTotal) {
                        resetChunkTracking()
                        downloadedBytes = expectedTotal
                        finishDownload()
                        return@launch
                    }

                    val liveBytes = AtomicLong(resumedBytes)
                    val activeDirectUrl = AtomicReference(probe.directUrl)
                    val queueLock = Any()

                    RandomAccessFile(file, "rw").use { raf ->
                        if (raf.length() != expectedTotal) {
                            raf.setLength(expectedTotal)
                        }
                        val channel = raf.channel
                        val workerCount = minOf(PARALLEL_CONNECTIONS, pendingChunks.size.coerceAtLeast(1))
                        Log.i(TAG, "Starting $workerCount-socket parallel HTTP/1.1 APK download ($chunkCount x ${CHUNK_SIZE_BYTES / (1024 * 1024)}MB chunks, ${expectedTotal / (1024 * 1024)} MB)")

                        coroutineScope {
                            repeat(workerCount) { workerId ->
                                launch(Dispatchers.IO) {
                                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                                    val preferredProvider = when (workerId % 3) {
                                        0 -> ChunkProvider.OKHTTP_PRIMARY
                                        1 -> ChunkProvider.OKHTTP_SECONDARY
                                        else -> ChunkProvider.HTTP_URL_CONNECTION
                                    }
                                    val providerOrder = when (preferredProvider) {
                                        ChunkProvider.OKHTTP_PRIMARY -> listOf(
                                            ChunkProvider.OKHTTP_PRIMARY,
                                            ChunkProvider.HTTP_URL_CONNECTION,
                                            ChunkProvider.OKHTTP_SECONDARY
                                        )
                                        ChunkProvider.OKHTTP_SECONDARY -> listOf(
                                            ChunkProvider.OKHTTP_SECONDARY,
                                            ChunkProvider.HTTP_URL_CONNECTION,
                                            ChunkProvider.OKHTTP_PRIMARY
                                        )
                                        ChunkProvider.HTTP_URL_CONNECTION -> listOf(
                                            ChunkProvider.HTTP_URL_CONNECTION,
                                            ChunkProvider.OKHTTP_PRIMARY,
                                            ChunkProvider.OKHTTP_SECONDARY
                                        )
                                    }

                                    while (isActive) {
                                        val chunkIndex = synchronized(queueLock) {
                                            if (pendingChunks.isEmpty()) null else pendingChunks.removeFirst()
                                        } ?: break

                                        val chunkStart = chunkIndex.toLong() * CHUNK_SIZE_BYTES
                                        val chunkEnd = minOf(expectedTotal - 1L, chunkStart + CHUNK_SIZE_BYTES - 1L)
                                        val expectedLen = chunkEnd - chunkStart + 1L

                                        var succeeded = false
                                        var lastErr: Exception? = null

                                        for (attempt in 1..CHUNK_MAX_RETRIES) {
                                            if (!isActive) throw CancellationException()
                                            var chunkWritten = 0L
                                            val provider = providerOrder[(attempt - 1) % providerOrder.size]
                                            try {
                                                // Hit direct CDN URL first; fall back to original URL on final retry if a signed redirect expired
                                                val targetUrl = if (attempt < CHUNK_MAX_RETRIES) activeDirectUrl.get() else url

                                                if (provider == ChunkProvider.HTTP_URL_CONNECTION) {
                                                    chunkWritten = downloadChunkViaHttpUrlConnection(
                                                        targetUrl = targetUrl,
                                                        chunkStart = chunkStart,
                                                        chunkEnd = chunkEnd,
                                                        buffer = buffer,
                                                        channel = channel,
                                                        isActiveCheck = { isActive }
                                                    ) { read ->
                                                        val totalNow = liveBytes.addAndGet(read.toLong())
                                                        emitProgress(totalNow)
                                                    }
                                                } else {
                                                    val httpClient = if (provider == ChunkProvider.OKHTTP_PRIMARY) {
                                                        chunkClientPrimary
                                                    } else {
                                                        chunkClientSecondary
                                                    }
                                                    val chunkReq = Request.Builder()
                                                        .url(targetUrl)
                                                        .header("User-Agent", "PixelMusic (Android)")
                                                        .header("Accept-Encoding", "identity")
                                                        .header("Range", "bytes=$chunkStart-$chunkEnd")
                                                        .build()

                                                    httpClient.newCall(chunkReq).execute().use { resp ->
                                                        if (resp.code != 206) {
                                                            throw IOException("Expected HTTP 206 for chunk $chunkIndex, got ${resp.code}")
                                                        }
                                                        val bodyStream = resp.body.byteStream()
                                                        var writePos = chunkStart
                                                        while (isActive) {
                                                            val read = bodyStream.read(buffer)
                                                            if (read < 0) break
                                                            if (read == 0) continue
                                                            val byteBuf = ByteBuffer.wrap(buffer, 0, read)
                                                            while (byteBuf.hasRemaining()) {
                                                                writePos += channel.write(byteBuf, writePos)
                                                            }
                                                            chunkWritten += read
                                                            val totalNow = liveBytes.addAndGet(read.toLong())
                                                            emitProgress(totalNow)
                                                        }
                                                    }
                                                }

                                                if (!isActive) {
                                                    if (chunkWritten > 0L) liveBytes.addAndGet(-chunkWritten)
                                                    throw CancellationException()
                                                }

                                                if (chunkWritten != expectedLen) {
                                                    if (chunkWritten > 0L) liveBytes.addAndGet(-chunkWritten)
                                                    throw IOException("Incomplete chunk $chunkIndex: got $chunkWritten / $expectedLen bytes")
                                                }

                                                completedChunkIndices.add(chunkIndex)
                                                completedChunkBytes.addAndGet(expectedLen)
                                                succeeded = true
                                                break
                                            } catch (e: CancellationException) {
                                                if (chunkWritten > 0L) liveBytes.addAndGet(-chunkWritten)
                                                throw e
                                            } catch (e: Exception) {
                                                if (chunkWritten > 0L) liveBytes.addAndGet(-chunkWritten)
                                                lastErr = e
                                                // If a signed CDN redirect expired mid-download, refresh it once for all workers
                                                val msg = e.message.orEmpty()
                                                if (msg.contains("403") || msg.contains("410") || msg.contains("404")) {
                                                    probeRangeSupport(url)?.directUrl?.let { refreshed ->
                                                        activeDirectUrl.set(refreshed)
                                                    }
                                                }
                                                if (attempt < CHUNK_MAX_RETRIES) {
                                                    delay(300L * attempt)
                                                }
                                            }
                                        }

                                        if (!succeeded) {
                                            throw lastErr ?: IOException("Failed to download update chunk #${chunkIndex + 1}")
                                        }
                                    }
                                }
                            }
                        }
                        channel.force(false)
                    }

                    if (isActive) {
                        val isComplete = file.exists() &&
                            file.length() == expectedTotal &&
                            completedChunkIndices.size == chunkCount
                        if (isComplete) {
                            downloadedBytes = expectedTotal
                            resetChunkTracking()
                            finishDownload()
                        } else {
                            downloadState.value = GlobalDownloadState.Error("Download interrupted before finishing. Tap Retry to resume.")
                        }
                    }
                    return@launch
                }

                // Fallback: single-stream sequential download (when server doesn't support HTTP 206 Range or file < 2 MB)
                resetChunkTracking()
                val requestBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "PixelMusic (Android)")
                
                if (file.exists() && downloadedBytes > 0) {
                    if (totalBytes > 0 && downloadedBytes >= totalBytes) {
                        finishDownload()
                        return@launch
                    }
                    requestBuilder.addHeader("Range", "bytes=$downloadedBytes-")
                } else {
                    file.delete()
                    downloadedBytes = 0L
                }

                var initialResponse = client.newCall(requestBuilder.build()).execute()
                if (initialResponse.code == 416 && downloadedBytes > 0L) {
                    // Range no longer valid (e.g. file replaced on server) — restart cleanly
                    initialResponse.close()
                    file.delete()
                    downloadedBytes = 0L
                    totalBytes = 0L
                    val freshRequest = Request.Builder()
                        .url(url)
                        .header("User-Agent", "PixelMusic (Android)")
                        .build()
                    initialResponse = client.newCall(freshRequest).execute()
                }

                initialResponse.use { response ->
                    if (!response.isSuccessful) {
                        downloadState.value = GlobalDownloadState.Error("Server rejected download (HTTP ${response.code}). Please retry.")
                        return@launch
                    }

                    val isPartial = response.code == 206
                    if (!isPartial) {
                        if (downloadedBytes > 0L) {
                            file.delete()
                            downloadedBytes = 0L
                        }
                        val len = response.body.contentLength()
                        if (len > 0L) totalBytes = len
                    } else {
                        val rangeTotal = response.header("Content-Range")
                            ?.substringAfter("/", "")
                            ?.toLongOrNull()
                        if (rangeTotal != null && rangeTotal > 0L) {
                            totalBytes = rangeTotal
                        } else if (totalBytes <= 0L) {
                            val len = response.body.contentLength()
                            if (len > 0L) totalBytes = len + downloadedBytes
                        }
                    }

                    val inputStream = response.body.byteStream()
                    java.io.FileOutputStream(file, isPartial && downloadedBytes > 0).use { outputStream ->
                        val buffer = ByteArray(STREAM_BUFFER_SIZE)
                        var bytes = inputStream.read(buffer)
                        var written = downloadedBytes

                        while (bytes >= 0) {
                            if (!isActive) break

                            outputStream.write(buffer, 0, bytes)
                            written += bytes
                            emitProgress(written)

                            if (totalBytes > 0L && written >= totalBytes) {
                                break
                            }

                            bytes = inputStream.read(buffer)
                        }
                        outputStream.flush()
                    }

                    // Verify complete download before marking Finished
                    if (isActive) {
                        val isComplete = file.exists() && file.length() > 0L && (totalBytes <= 0L || downloadedBytes >= totalBytes)
                        if (isComplete) {
                            finishDownload()
                        } else {
                            downloadState.value = GlobalDownloadState.Error("Download interrupted before finishing. Tap Retry to resume.")
                        }
                    }
                }

            } catch (e: Exception) {
                if (e !is CancellationException) {
                    downloadState.value = GlobalDownloadState.Error(e.message ?: "Download failed")
                }
            }
        }
    }

    fun resumeDownload(context: Context) {
        if (currentDownloadUrl != null && currentVersionName != null) {
            startOrResumeDownload(context, currentDownloadUrl!!, currentVersionName!!)
        }
    }

    fun pauseDownload() {
        downloadJob?.cancel() // This safely exits the while loop due to !isActive
        if (totalChunkCount > 0) {
            downloadedBytes = completedChunkBytes.get()
        }
        currentVersionName?.let {
            val progress = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
            downloadState.value = GlobalDownloadState.Downloading(progress, isPaused = true, versionName = it, totalBytes = totalBytes, downloadedBytes = downloadedBytes)
            
            if (appContext != null) {
                val notificationManager = appContext!!.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                val resumeIntent = android.app.PendingIntent.getBroadcast(appContext, 2, Intent("PIXELMUSIC_RESUME").setPackage(appContext!!.packageName), android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
                val cancelIntent = android.app.PendingIntent.getBroadcast(appContext, 3, Intent("PIXELMUSIC_CANCEL").setPackage(appContext!!.packageName), android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
                val pendingOpenIntent = buildOpenUpdateSheetPendingIntent(appContext!!)

                val pausedNotif = androidx.core.app.NotificationCompat.Builder(appContext!!, UPDATE_PROGRESS_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("Update Paused ($it)")
                    .setProgress(100, (progress * 100).toInt(), false)
                    .setContentIntent(pendingOpenIntent)
                    .addAction(android.R.drawable.ic_media_play, "Resume", resumeIntent)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
                    .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
                    .setCategory(androidx.core.app.NotificationCompat.CATEGORY_PROGRESS)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setOngoing(true)
                    .build()
                notificationManager.notify(999, pausedNotif)
            }
        }
    }

    fun cancelDownload(context: Context) {
        downloadJob?.cancel()
        currentFileName?.let {
            runCatching { resolveSafeApkFile(context, it) }.getOrNull()?.let { file ->
                if (file.exists()) file.delete()
            }
        }
        downloadedBytes = 0L
        totalBytes = 0L
        resetChunkTracking()
        downloadState.value = GlobalDownloadState.Idle
        
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.cancel(999)
    }

    fun deleteApk(context: Context) {
        currentFileName?.let {
            runCatching { resolveSafeApkFile(context, it) }.getOrNull()?.let { file ->
                if (file.exists()) file.delete()
            }
        }
        downloadedBytes = 0L
        totalBytes = 0L
        resetChunkTracking()
        downloadState.value = GlobalDownloadState.Idle
    }

    fun installApk(context: Context, file: File) {
        if (file.exists()) {
            try {
                if (!verifyApkSigningCertMatches(context, file)) {
                    file.delete()
                    downloadState.value = GlobalDownloadState.Error("Update APK signature verification failed")
                    com.saurav.pixelmusic.presentation.components.PixelToast.makeText(
                        context,
                        "Update APK signature does not match installed app",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    return
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    if (!context.packageManager.canRequestPackageInstalls()) {
                        com.saurav.pixelmusic.presentation.components.PixelToast.makeText(
                            context,
                            "Please allow installing unknown apps to update",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        val settingsIntent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                            data = android.net.Uri.parse("package:${context.packageName}")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(settingsIntent)
                        return
                    }
                }
                val authority = "${context.packageName}.provider"
                val apkUri = FileProvider.getUriForFile(context, authority, file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                e.printStackTrace()
                com.saurav.pixelmusic.presentation.components.PixelToast.makeText(
                    context,
                    "Failed to open installer: ${e.message}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
