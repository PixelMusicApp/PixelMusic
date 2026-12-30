package com.saurav.pixelmusic.data.image

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import coil3.BitmapImage
import coil3.Extras
import coil3.getExtra
import coil3.imageLoader
import coil3.intercept.Interceptor
import coil3.memory.MemoryCache
import coil3.network.HttpException
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Dimension
import coil3.size.Size
import com.saurav.pixelmusic.data.preferences.AlbumArtQuality
import com.saurav.pixelmusic.presentation.components.SmartImageCache
import com.saurav.pixelmusic.utils.LocalArtworkUri
import com.saurav.pixelmusic.utils.ThumbnailUrlUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Unified Coil 3 image pipeline interceptor that:
 * 1. Inspects Coil's measured layout size & aspect ratio (`chain.size`) and snaps remote URLs
 *    to canonical WebP + aspect-ratio buckets (like YouTube Music) for showcase, home, library,
 *    explore, playlist, album, and artist surfaces.
 * 2. Coalesces concurrent requests for the same canonical key with a per-key [Mutex].
 * 3. Handles WebP -> JPEG / resolution step-down fallbacks, offline disk-cache fallbacks
 *    (including higher cached buckets), and transient network retries (1s / 3s backoff) so
 *    artwork tiles don't stay blank on momentary drops or server 429/5xx responses.
 * 4. Emits structured logcat telemetry under `PM-ImagePipeline` for live inspection.
 */
class ArtworkSingleFlightInterceptor(
    private val context: Context? = null
) : Interceptor {

    companion object {
        const val LOG_TAG = "PM-ImagePipeline"
        val EXTRA_QUALITY = Extras.Key<String?>(default = null)
        val EXTRA_HIGH_RES = Extras.Key<Boolean>(default = false)
        val EXTRA_DECODER_REASON = Extras.Key<String?>(default = null)
        val EXTRA_EXPLICIT_BUCKET = Extras.Key<String?>(default = null)

        const val HW_LANE_PERMITS = 3
        const val SW_LANE_PERMITS = 2

        private val RETRY_WAITS_MS = longArrayOf(1_000L, 3_000L)
    }

    private val keyLocks = ConcurrentHashMap<String, Mutex>()

    private fun lockFor(key: String): Mutex {
        if (keyLocks.size > 512) {
            val iterator = keyLocks.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (!entry.value.isLocked) {
                    iterator.remove()
                }
            }
        }
        return keyLocks.computeIfAbsent(key) { Mutex() }
    }

    private fun formatMeasuredSize(size: Size): String {
        val w = (size.width as? Dimension.Pixels)?.px
        val h = (size.height as? Dimension.Pixels)?.px
        return if (w != null && h != null && h > 0) {
            val ratio = String.format(Locale.US, "%.2f", w.toFloat() / h.toFloat())
            "${w}x${h}($ratio)"
        } else {
            "ORIGINAL"
        }
    }

    private fun detectUrlFormat(url: String): String {
        return when {
            LocalArtworkUri.isLocalArtworkUri(url) || url.startsWith("content://") || url.startsWith("file://") -> "LOCAL"
            url.contains("-rw") || url.contains(".webp", ignoreCase = true) || url.contains("/vi_webp/") -> "WEBP"
            url.contains("-rj") || url.contains(".jpg", ignoreCase = true) || url.contains(".jpeg", ignoreCase = true) -> "JPG"
            url.contains(".png", ignoreCase = true) -> "PNG"
            else -> "RAW"
        }
    }

    private fun describeResult(result: ImageResult): String {
        return when (result) {
            is SuccessResult -> {
                val bmp = (result.image as? BitmapImage)?.bitmap
                val cfg = if (bmp != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == android.graphics.Bitmap.Config.HARDWARE) {
                        "HARDWARE"
                    } else {
                        bmp.config?.name ?: "UNKNOWN"
                    }
                } else {
                    result.image.javaClass.simpleName
                }
                val px = if (bmp != null) "${bmp.width}x${bmp.height}" else "${result.image.width}x${result.image.height}"
                "src=${result.dataSource.name} cfg=$cfg decoded=$px"
            }
            is ErrorResult -> "ERROR(${result.throwable.javaClass.simpleName}: ${result.throwable.message})"
        }
    }

    private fun shortUrl(url: String): String {
        return if (url.length <= 120) url else "${url.take(60)}...${url.takeLast(55)}"
    }

    private fun worthAnotherTry(error: Throwable): Boolean = when (error) {
        is IOException -> true
        is HttpException -> error.response.code.let { it == 408 || it == 429 || it >= 500 }
        else -> false
    }

    private fun higherSquareBuckets(bucket: ThumbnailUrlUtils.ArtworkBucket): List<ThumbnailUrlUtils.ArtworkBucket> =
        when (bucket) {
            ThumbnailUrlUtils.ArtworkBucket.LIST_COMPACT -> listOf(
                ThumbnailUrlUtils.ArtworkBucket.LIST_STANDARD,
                ThumbnailUrlUtils.ArtworkBucket.CARD_SQUARE,
                ThumbnailUrlUtils.ArtworkBucket.CARD_LARGE,
                ThumbnailUrlUtils.ArtworkBucket.FULL_SQUARE
            )
            ThumbnailUrlUtils.ArtworkBucket.LIST_STANDARD -> listOf(
                ThumbnailUrlUtils.ArtworkBucket.CARD_SQUARE,
                ThumbnailUrlUtils.ArtworkBucket.CARD_LARGE,
                ThumbnailUrlUtils.ArtworkBucket.FULL_SQUARE
            )
            ThumbnailUrlUtils.ArtworkBucket.CARD_SQUARE -> listOf(
                ThumbnailUrlUtils.ArtworkBucket.CARD_LARGE,
                ThumbnailUrlUtils.ArtworkBucket.FULL_SQUARE
            )
            ThumbnailUrlUtils.ArtworkBucket.CARD_LARGE -> listOf(
                ThumbnailUrlUtils.ArtworkBucket.FULL_SQUARE
            )
            else -> emptyList()
        }

    private suspend fun tryOfflineDiskFallback(
        chain: Interceptor.Chain,
        normalizedRequest: coil3.request.ImageRequest,
        optimizedUrl: String,
        bucket: ThumbnailUrlUtils.ArtworkBucket
    ): SuccessResult? {
        if (!normalizedRequest.diskCachePolicy.readEnabled || !normalizedRequest.networkCachePolicy.readEnabled) {
            return null
        }
        val offlineReq = normalizedRequest.newBuilder()
            .networkCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.READ_ONLY)
            .build()
        (chain.withRequest(offlineReq).proceed() as? SuccessResult)?.let { return it }

        for (candidateBucket in higherSquareBuckets(bucket)) {
            val candidateUrl = ThumbnailUrlUtils.optimizeArtworkUrl(optimizedUrl, candidateBucket, preferWebp = true)
                ?: continue
            val candidateKey = ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(candidateUrl, candidateBucket)
                ?: continue
            val candidateReq = offlineReq.newBuilder()
                .data(candidateUrl)
                .diskCacheKey(candidateKey)
                .build()
            (chain.withRequest(candidateReq).proceed() as? SuccessResult)?.let { return it }
        }
        return null
    }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val startMs = SystemClock.elapsedRealtime()
        val originalRequest = chain.request
        val measuredSize = chain.size
        val rawData = originalRequest.data
        val rawUrl = when (rawData) {
            is String -> rawData
            is Uri -> rawData.toString()
            is coil3.Uri -> rawData.toString()
            else -> null
        }

        val allowHw = originalRequest.allowHardware
        val lane = if (allowHw) "HW" else "SW"
        val decoderReason = originalRequest.getExtra(EXTRA_DECODER_REASON)
            ?: if (allowHw) "display" else "caller_sw"

        // Local artwork / non-HTTP URIs: DualLaneBitmapDecoderFactory handles HW/SW decode isolation.
        if (rawUrl.isNullOrBlank() ||
            LocalArtworkUri.isLocalArtworkUri(rawUrl) ||
            (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://") && !rawUrl.startsWith("//"))
        ) {
            val loader = context?.imageLoader
            val memoryCache = loader?.memoryCache
            val requestedMemKey = originalRequest.memoryCacheKey
            val isMemHit = memoryCache != null &&
                originalRequest.memoryCachePolicy.readEnabled &&
                requestedMemKey != null &&
                memoryCache[MemoryCache.Key(requestedMemKey)] != null

            val result = chain.proceed()
            if (!rawUrl.isNullOrBlank() && !isMemHit) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                Log.i(
                    LOG_TAG,
                    "LOCAL | lane=$lane($decoderReason) measured=${formatMeasuredSize(measuredSize)} " +
                        "${describeResult(result)} ms=$elapsed uri=${shortUrl(rawUrl)}"
                )
            }
            return result
        }

        // Fast path: if this exact request is already warm in MemoryCache, skip locking and lane gates.
        val loader = context?.imageLoader
        val memoryCache = loader?.memoryCache
        val requestedMemKey = originalRequest.memoryCacheKey
        if (memoryCache != null &&
            originalRequest.memoryCachePolicy.readEnabled &&
            requestedMemKey != null &&
            memoryCache[MemoryCache.Key(requestedMemKey)] != null
        ) {
            return chain.proceed()
        }

        // Determine quality tier & whether surface is high-res (Now Playing / AOD / Full)
        val explicitQualityParam = originalRequest.getExtra(EXTRA_QUALITY)
        val isHighResSurface = originalRequest.getExtra(EXTRA_HIGH_RES)
        val requestedQuality = when {
            explicitQualityParam != null -> AlbumArtQuality.fromString(explicitQualityParam)
            originalRequest.diskCacheKey?.endsWith("_q${AlbumArtQuality.LOW.maxSize}") == true -> AlbumArtQuality.LOW
            originalRequest.diskCacheKey?.endsWith("_q${AlbumArtQuality.HIGH.maxSize}") == true -> AlbumArtQuality.HIGH
            rawUrl.contains("=w360") || rawUrl.contains("=s360") || rawUrl.contains("/w360") ||
                rawUrl.contains("hqdefault") || rawUrl.contains("mqdefault") -> AlbumArtQuality.LOW
            else -> SmartImageCache.getEffectiveQuality()
        }

        // Resolve canonical WebP + aspect-ratio bucket from explicit bucket extra or measured Compose bounds
        val explicitBucketName = originalRequest.getExtra(EXTRA_EXPLICIT_BUCKET)
        val bucket = explicitBucketName?.let { name ->
            runCatching { ThumbnailUrlUtils.ArtworkBucket.valueOf(name) }.getOrNull()
        } ?: ThumbnailUrlUtils.resolveBucket(
            measuredSize = measuredSize,
            quality = requestedQuality,
            isHighResSurface = isHighResSurface
        )

        val optimizedUrl = ThumbnailUrlUtils.optimizeArtworkUrl(rawUrl, bucket, preferWebp = true) ?: rawUrl
        val canonicalKey = ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(optimizedUrl, bucket)
            ?: optimizedUrl
        val formatTag = detectUrlFormat(optimizedUrl)

        // Fast path on canonical memory key (or higher-res square bucket already warm in RAM)
        // before touching DiskCache or acquiring a per-key Mutex.
        if (memoryCache != null && originalRequest.memoryCachePolicy.readEnabled) {
            val directHit = memoryCache[MemoryCache.Key(canonicalKey)] != null
            val reusableHigherKey = if (!directHit) {
                higherSquareBuckets(bucket).firstNotNullOfOrNull { candidateBucket ->
                    val candidateKey = ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(optimizedUrl, candidateBucket)
                    if (candidateKey != null && memoryCache[MemoryCache.Key(candidateKey)] != null) {
                        candidateKey
                    } else {
                        null
                    }
                }
            } else {
                null
            }

            val hitKey = if (directHit) canonicalKey else reusableHigherKey
            if (hitKey != null) {
                val fastRequest = originalRequest.newBuilder()
                    .data(optimizedUrl)
                    .diskCacheKey(canonicalKey)
                    .memoryCacheKey(hitKey)
                    .build()
                val result = chain.withRequest(fastRequest).proceed()
                val elapsed = SystemClock.elapsedRealtime() - startMs
                val tag = if (directHit) "HIT" else "REUSE_HIGHER"
                Log.i(
                    LOG_TAG,
                    "$tag | lane=$lane($decoderReason) measured=${formatMeasuredSize(measuredSize)} " +
                        "bucket=${bucket.name}(${bucket.tag}) fmt=$formatTag ${describeResult(result)} ms=$elapsed"
                )
                return result
            }
        }

        val targetMemoryCacheKey = originalRequest.memoryCacheKey ?: canonicalKey
        val normalizedRequest = originalRequest.newBuilder()
            .data(optimizedUrl)
            .diskCacheKey(canonicalKey)
            .memoryCacheKey(targetMemoryCacheKey)
            .build()

        val mutex = lockFor(canonicalKey)
        return mutex.withLock {
            var usedFallback = false
            var retries = 0
            var finalUrl = optimizedUrl
            var result = chain.withRequest(normalizedRequest).proceed()

            if (result is ErrorResult) {
                // 1. Offline / transient error: serve any already-cached disk entry immediately
                if (worthAnotherTry(result.throwable)) {
                    tryOfflineDiskFallback(chain, normalizedRequest, optimizedUrl, bucket)?.let { diskHit ->
                        val elapsed = SystemClock.elapsedRealtime() - startMs
                        Log.i(
                            LOG_TAG,
                            "OFFLINE_DISK | lane=$lane($decoderReason) measured=${formatMeasuredSize(measuredSize)} " +
                                "bucket=${bucket.name}(${bucket.tag}) fmt=$formatTag ${describeResult(diskHit)} ms=$elapsed"
                        )
                        return@withLock diskHit
                    }
                }

                // 2. WebP -> JPEG / resolution step-down URL fallbacks (e.g. 404 on maxresdefault or -rw)
                val fallbacks = ThumbnailUrlUtils.getFallbackArtworkUrls(optimizedUrl)
                for (fallbackUrl in fallbacks) {
                    val fallbackRequest = normalizedRequest.newBuilder()
                        .data(fallbackUrl)
                        .diskCacheKey(canonicalKey)
                        .memoryCacheKey(targetMemoryCacheKey)
                        .build()
                    result = chain.withRequest(fallbackRequest).proceed()
                    if (result !is ErrorResult) {
                        usedFallback = true
                        finalUrl = fallbackUrl
                        break
                    }
                }

                // 3. Transient network / 408 / 429 / 5xx backoff retries (Mochy ImageRetry pattern)
                for (waitMs in RETRY_WAITS_MS) {
                    val err = result as? ErrorResult ?: break
                    if (!worthAnotherTry(err.throwable)) break
                    delay(waitMs)
                    retries++
                    result = chain.withRequest(normalizedRequest).proceed()
                }
            }

            val elapsed = SystemClock.elapsedRealtime() - startMs
            val finalFmt = detectUrlFormat(finalUrl)
            val fallbackNote = if (usedFallback) " fallback=true" else ""
            val retryNote = if (retries > 0) " retries=$retries" else ""
            Log.i(
                LOG_TAG,
                "LOAD | lane=$lane($decoderReason) measured=${formatMeasuredSize(measuredSize)} " +
                    "bucket=${bucket.name}(${bucket.tag}) fmt=$finalFmt$fallbackNote$retryNote " +
                    "${describeResult(result)} ms=$elapsed url=${shortUrl(finalUrl)}"
            )
            result
        }
    }
}
