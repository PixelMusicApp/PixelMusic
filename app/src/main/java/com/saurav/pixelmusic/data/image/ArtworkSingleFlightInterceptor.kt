package com.saurav.pixelmusic.data.image

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import coil.imageLoader
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Dimension
import coil.size.Size
import com.saurav.pixelmusic.data.preferences.AlbumArtQuality
import com.saurav.pixelmusic.presentation.components.SmartImageCache
import com.saurav.pixelmusic.utils.LocalArtworkUri
import com.saurav.pixelmusic.utils.ThumbnailUrlUtils
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Unified image pipeline interceptor that:
 * 1. Inspects Coil's measured layout size & aspect ratio (`chain.size`) and snaps remote URLs
 *    to canonical WebP + aspect-ratio buckets (like YouTube Music) for showcase, home, library,
 *    explore, playlist, album, and artist surfaces.
 * 2. Separates hardware (`Bitmap.Config.HARDWARE`, fast UI lane) and software (`ARGB_8888`,
 *    isolated CPU/blur/Palette/notification/prefetch lane) decode execution via independent
 *    [Semaphore] gates so heavy software decodes never starve scrolling UI thumbnails.
 * 3. Coalesces concurrent requests for the same canonical key with a per-key [Mutex] and
 *    handles WebP -> JPEG / resolution step-down fallbacks transparently.
 * 4. Emits structured logcat telemetry under `PM-ImagePipeline` for live inspection.
 */
class ArtworkSingleFlightInterceptor(
    private val context: Context? = null
) : Interceptor {

    companion object {
        const val LOG_TAG = "PM-ImagePipeline"
        const val PARAM_QUALITY = "pm_quality"
        const val PARAM_HIGH_RES = "pm_high_res"
        const val PARAM_DECODER_REASON = "pm_decoder_reason"
        const val PARAM_EXPLICIT_BUCKET = "pm_bucket"

        const val HW_LANE_PERMITS = 3
        const val SW_LANE_PERMITS = 2
    }

    private val keyLocks = ConcurrentHashMap<String, Mutex>()
    private val hardwareDecodeGate = Semaphore(permits = HW_LANE_PERMITS)
    private val softwareDecodeGate = Semaphore(permits = SW_LANE_PERMITS)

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
                val bmp = (result.drawable as? BitmapDrawable)?.bitmap
                val cfg = if (bmp != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == android.graphics.Bitmap.Config.HARDWARE) {
                        "HARDWARE"
                    } else {
                        bmp.config?.name ?: "UNKNOWN"
                    }
                } else {
                    result.drawable.javaClass.simpleName
                }
                val px = if (bmp != null) "${bmp.width}x${bmp.height}" else "n/a"
                "src=${result.dataSource.name} cfg=$cfg decoded=$px"
            }
            is ErrorResult -> "ERROR(${result.throwable.javaClass.simpleName}: ${result.throwable.message})"
        }
    }

    private fun shortUrl(url: String): String {
        return if (url.length <= 120) url else "${url.take(60)}...${url.takeLast(55)}"
    }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val startMs = SystemClock.elapsedRealtime()
        val originalRequest = chain.request
        val measuredSize = chain.size
        val rawData = originalRequest.data
        val rawUrl = when (rawData) {
            is String -> rawData
            is Uri -> rawData.toString()
            else -> null
        }

        val allowHw = originalRequest.allowHardware
        val lane = if (allowHw) "HW" else "SW"
        val decoderReason = originalRequest.parameters.value<String>(PARAM_DECODER_REASON)
            ?: if (allowHw) "display" else "caller_sw"
        val decodeGate = if (allowHw) hardwareDecodeGate else softwareDecodeGate

        // Local artwork / non-HTTP URIs: still route through separate HW/SW decoder lanes & log.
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
                memoryCache[requestedMemKey] != null

            val result = if (isMemHit) {
                chain.proceed(originalRequest)
            } else {
                decodeGate.withPermit { chain.proceed(originalRequest) }
            }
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
            memoryCache[requestedMemKey] != null
        ) {
            return chain.proceed(originalRequest)
        }

        // Determine quality tier & whether surface is high-res (Now Playing / AOD / Full)
        val explicitQualityParam = originalRequest.parameters.value<String>(PARAM_QUALITY)
        val isHighResSurface = originalRequest.parameters.value<Boolean>(PARAM_HIGH_RES) == true
        val requestedQuality = when {
            explicitQualityParam != null -> AlbumArtQuality.fromString(explicitQualityParam)
            originalRequest.diskCacheKey?.endsWith("_q${AlbumArtQuality.LOW.maxSize}") == true -> AlbumArtQuality.LOW
            originalRequest.diskCacheKey?.endsWith("_q${AlbumArtQuality.HIGH.maxSize}") == true -> AlbumArtQuality.HIGH
            rawUrl.contains("=w360") || rawUrl.contains("=s360") || rawUrl.contains("/w360") ||
                rawUrl.contains("hqdefault") || rawUrl.contains("mqdefault") -> AlbumArtQuality.LOW
            else -> SmartImageCache.getEffectiveQuality()
        }

        // Resolve canonical WebP + aspect-ratio bucket from explicit bucket parameter or measured Compose bounds
        val explicitBucketName = originalRequest.parameters.value<String>(PARAM_EXPLICIT_BUCKET)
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
            val directHit = memoryCache[coil.memory.MemoryCache.Key(canonicalKey)] != null
            val reusableHigherKey = if (!directHit) {
                val higherBuckets = when (bucket) {
                    ThumbnailUrlUtils.ArtworkBucket.LIST_COMPACT -> listOf(
                        ThumbnailUrlUtils.ArtworkBucket.LIST_STANDARD,
                        ThumbnailUrlUtils.ArtworkBucket.CARD_SQUARE,
                        ThumbnailUrlUtils.ArtworkBucket.FULL_SQUARE
                    )
                    ThumbnailUrlUtils.ArtworkBucket.LIST_STANDARD -> listOf(
                        ThumbnailUrlUtils.ArtworkBucket.CARD_SQUARE,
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
                higherBuckets.firstNotNullOfOrNull { candidateBucket ->
                    val candidateKey = ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(optimizedUrl, candidateBucket)
                    if (candidateKey != null && memoryCache[coil.memory.MemoryCache.Key(candidateKey)] != null) {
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
                val result = chain.proceed(fastRequest)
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

        val targetMemoryCacheKey = originalRequest.memoryCacheKey ?: coil.memory.MemoryCache.Key(canonicalKey)
        val normalizedRequest = originalRequest.newBuilder()
            .data(optimizedUrl)
            .diskCacheKey(canonicalKey)
            .memoryCacheKey(targetMemoryCacheKey)
            .build()

        val mutex = lockFor(canonicalKey)
        return mutex.withLock {
            var usedFallback = false
            var finalUrl = optimizedUrl
            var result = decodeGate.withPermit {
                chain.proceed(normalizedRequest)
            }
            if (result is ErrorResult) {
                val fallbacks = ThumbnailUrlUtils.getFallbackArtworkUrls(optimizedUrl)
                for (fallbackUrl in fallbacks) {
                    val fallbackRequest = normalizedRequest.newBuilder()
                        .data(fallbackUrl)
                        .diskCacheKey(canonicalKey)
                        .memoryCacheKey(targetMemoryCacheKey)
                        .build()
                    result = decodeGate.withPermit {
                        chain.proceed(fallbackRequest)
                    }
                    if (result !is ErrorResult) {
                        usedFallback = true
                        finalUrl = fallbackUrl
                        break
                    }
                }
            }
            val elapsed = SystemClock.elapsedRealtime() - startMs
            val finalFmt = detectUrlFormat(finalUrl)
            val fallbackNote = if (usedFallback) " fallback=true" else ""
            Log.i(
                LOG_TAG,
                "LOAD | lane=$lane($decoderReason) measured=${formatMeasuredSize(measuredSize)} " +
                    "bucket=${bucket.name}(${bucket.tag}) fmt=$finalFmt$fallbackNote " +
                    "${describeResult(result)} ms=$elapsed url=${shortUrl(finalUrl)}"
            )
            result
        }
    }
}
