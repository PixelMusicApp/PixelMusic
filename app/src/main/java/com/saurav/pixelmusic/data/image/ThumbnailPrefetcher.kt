package com.saurav.pixelmusic.data.image

import android.content.Context
import android.os.SystemClock
import android.util.Log
import coil3.ImageLoader
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Size
import com.saurav.pixelmusic.data.preferences.AlbumArtQuality
import com.saurav.pixelmusic.utils.LocalArtworkUri
import com.saurav.pixelmusic.utils.ThumbnailUrlUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight, throttled Coil thumbnail prefetcher that warms DiskCache and MemoryCache
 * using WebP + canonical aspect-ratio buckets on the isolated software prefetch lane,
 * so thumbnails appear instantaneously without stalling active UI hardware decodes.
 */
@Singleton
class ThumbnailPrefetcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imageLoader: ImageLoader
) {
    fun prefetchUrls(
        urls: Iterable<String?>,
        maxCount: Int = DEFAULT_MAX_PREFETCH_COUNT,
        sizePx: Int = DEFAULT_THUMBNAIL_PREFETCH_PX,
        quality: AlbumArtQuality = AlbumArtQuality.LOW,
        bucket: ThumbnailUrlUtils.ArtworkBucket? = null
    ) {
        enqueuePrefetch(context, imageLoader, urls, maxCount, sizePx, quality, bucket)
    }

    companion object {
        const val DEFAULT_THUMBNAIL_PREFETCH_PX = 360
        const val DEFAULT_MAX_PREFETCH_COUNT = 12
        private const val PREFETCH_DEDUP_WINDOW_MS = 10 * 60 * 1000L
        private const val MAX_TRACKED_KEYS = 512
        private const val COLD_START_GRACE_MS = 8_000L
        private const val ENQUEUE_PACE_DELAY_MS = 140L

        private val processInitElapsedMs = SystemClock.elapsedRealtime()
        private val prefetchSemaphore = Semaphore(permits = 1)
        private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val recentPrefetchTimestamps = ConcurrentHashMap<String, Long>()

        fun prefetch(
            context: Context,
            urls: Iterable<String?>,
            maxCount: Int = DEFAULT_MAX_PREFETCH_COUNT,
            sizePx: Int = DEFAULT_THUMBNAIL_PREFETCH_PX,
            quality: AlbumArtQuality = AlbumArtQuality.LOW,
            bucket: ThumbnailUrlUtils.ArtworkBucket? = null
        ) {
            val appContext = context.applicationContext
            enqueuePrefetch(appContext, appContext.imageLoader, urls, maxCount, sizePx, quality, bucket)
        }

        private fun enqueuePrefetch(
            appContext: Context,
            loader: ImageLoader,
            urls: Iterable<String?>,
            maxCount: Int,
            sizePx: Int,
            quality: AlbumArtQuality,
            explicitBucket: ThumbnailUrlUtils.ArtworkBucket?
        ) {
            val candidates = urls.asSequence()
                .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
                .distinct()
                .take(maxCount)
                .toList()
            if (candidates.isEmpty()) return

            prefetchScope.launch {
                val sinceInit = SystemClock.elapsedRealtime() - processInitElapsedMs
                if (sinceInit < COLD_START_GRACE_MS) {
                    delay(COLD_START_GRACE_MS - sinceInit)
                }

                prefetchSemaphore.withPermit {
                    val now = System.currentTimeMillis()
                    if (recentPrefetchTimestamps.size > MAX_TRACKED_KEYS) {
                        val cutoff = now - PREFETCH_DEDUP_WINDOW_MS
                        recentPrefetchTimestamps.entries.removeIf { it.value < cutoff }
                    }

                    val effectiveQuality = quality
                    val resolvedBucket = explicitBucket ?: ThumbnailUrlUtils.resolveBucket(
                        measuredSize = Size(sizePx, sizePx),
                        quality = effectiveQuality
                    )
                    val targetSize = Size(resolvedBucket.widthPx, resolvedBucket.heightPx)
                    val memoryCache = loader.memoryCache
                    var enqueuedCount = 0

                    for (rawUrl in candidates) {
                        val isLocal = LocalArtworkUri.isLocalArtworkUri(rawUrl)
                        val optimizedUrl = if (isLocal) {
                            rawUrl
                        } else {
                            ThumbnailUrlUtils.optimizeArtworkUrl(rawUrl, resolvedBucket, preferWebp = true) ?: rawUrl
                        }
                        val canonicalDiskKey = ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(optimizedUrl, resolvedBucket)
                            ?: optimizedUrl

                        // Already warm in RAM — no work needed.
                        if (memoryCache?.get(MemoryCache.Key(canonicalDiskKey)) != null) {
                            continue
                        }

                        val lastQueued = recentPrefetchTimestamps[canonicalDiskKey]
                        if (lastQueued != null && (now - lastQueued) < PREFETCH_DEDUP_WINDOW_MS) {
                            continue
                        }
                        recentPrefetchTimestamps[canonicalDiskKey] = now

                        val allowHwPrefetch = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
                        val request = ImageRequest.Builder(appContext)
                            .data(optimizedUrl)
                            .diskCacheKey(if (isLocal) null else canonicalDiskKey)
                            .memoryCacheKey(canonicalDiskKey)
                            .diskCachePolicy(if (isLocal) CachePolicy.DISABLED else CachePolicy.ENABLED)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .size(targetSize)
                            .precision(Precision.INEXACT)
                            .allowHardware(allowHwPrefetch)
                            .apply {
                                extras[ArtworkSingleFlightInterceptor.EXTRA_QUALITY] = effectiveQuality.name
                                extras[ArtworkSingleFlightInterceptor.EXTRA_EXPLICIT_BUCKET] = resolvedBucket.name
                                extras[ArtworkSingleFlightInterceptor.EXTRA_DECODER_REASON] =
                                    if (allowHwPrefetch) "prefetch_hw" else "prefetch_sw"
                            }
                            .build()

                        // Execute sequentially inside the single-permit prefetch lane so background
                        // warming never floods OkHttp/decoders or starves visible on-screen artwork.
                        runCatching { loader.execute(request) }
                        enqueuedCount++
                        delay(ENQUEUE_PACE_DELAY_MS)
                    }

                    if (enqueuedCount > 0) {
                        val laneTag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            "HW(prefetch_hw)"
                        } else {
                            "SW(prefetch_sw)"
                        }
                        Log.i(
                            ArtworkSingleFlightInterceptor.LOG_TAG,
                            "PREFETCH | count=$enqueuedCount bucket=${resolvedBucket.name}(${resolvedBucket.tag}) " +
                                "lane=$laneTag fmt=WEBP"
                        )
                    }
                }
            }
        }
    }
}
