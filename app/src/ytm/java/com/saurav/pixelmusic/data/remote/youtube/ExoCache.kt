package com.saurav.pixelmusic.data.remote.youtube

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.SimpleCache
import com.saurav.pixelmusic.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.TreeSet

@UnstableApi
class DynamicLruCacheEvictor(
    @Volatile private var maxBytes: Long
) : CacheEvictor {
    private val lock = Any()
    private var currentSize: Long = 0
    private val leastRecentlyUsed = TreeSet<CacheSpan> { span1, span2 ->
        val lastTouchTimestampDelta = span1.lastTouchTimestamp - span2.lastTouchTimestamp
        if (lastTouchTimestampDelta == 0L) {
            span1.compareTo(span2)
        } else {
            if (lastTouchTimestampDelta < 0) -1 else 1
        }
    }

    override fun requiresCacheSpanTouches() = true
    override fun onCacheInitialized() {}

    override fun onStartFile(cache: Cache, cacheKey: String, position: Long, length: Long) {
        if (length != -1L) {
            synchronized(lock) {
                evictCacheLocked(cache, length)
            }
        }
    }

    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        synchronized(lock) {
            if (leastRecentlyUsed.add(span)) {
                currentSize += span.length
            }
            evictCacheLocked(cache, 0)
        }
    }

    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        synchronized(lock) {
            if (leastRecentlyUsed.remove(span)) {
                currentSize = (currentSize - span.length).coerceAtLeast(0L)
            }
        }
    }

    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        synchronized(lock) {
            if (leastRecentlyUsed.remove(oldSpan)) {
                currentSize = (currentSize - oldSpan.length).coerceAtLeast(0L)
            }
            if (leastRecentlyUsed.add(newSpan)) {
                currentSize += newSpan.length
            }
            evictCacheLocked(cache, 0)
        }
    }

    fun updateMaxBytes(cache: Cache?, newMaxBytes: Long) {
        synchronized(lock) {
            maxBytes = newMaxBytes
            if (cache != null) {
                evictCacheLocked(cache, 0)
            }
        }
    }

    private fun evictCacheLocked(cache: Cache, requiredSpace: Long) {
        val skipped = mutableListOf<CacheSpan>()
        try {
            while (currentSize + requiredSpace > maxBytes && leastRecentlyUsed.isNotEmpty()) {
                val oldest = leastRecentlyUsed.first()
                val removed = try {
                    cache.removeSpan(oldest)
                    !leastRecentlyUsed.contains(oldest)
                } catch (_: Exception) {
                    false
                }
                if (!removed) {
                    // Span is locked or cannot be removed right now; skip it to avoid spinning
                    leastRecentlyUsed.remove(oldest)
                    skipped.add(oldest)
                }
            }
        } finally {
            if (skipped.isNotEmpty()) {
                leastRecentlyUsed.addAll(skipped)
            }
        }
    }
}

@UnstableApi
class ExoCache(
    private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    // Starts with a 2GB default; the flow instantly overrides this on boot
    private val evictor = DynamicLruCacheEvictor(2048L * 1024 * 1024)
    private val cacheDir = File(context.cacheDir, Constants.ExoPlayer.Cache.NAME)
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var cacheInitialized = false
    @Volatile private var released = false

    val cache: SimpleCache by lazy {
        val simpleCache = SimpleCache(
            cacheDir,
            evictor,
            databaseProvider
        )
        cacheInitialized = true

        // Listen to the slider! Updates the evictor dynamically when changed
        cacheScope.launch {
            userPreferencesRepository.storageLimitMbFlow.collect { limitMb ->
                if (!released) {
                    val newLimitBytes = if (limitMb <= 0) Long.MAX_VALUE else limitMb.toLong() * 1024 * 1024
                    evictor.updateMaxBytes(simpleCache, newLimitBytes)
                }
            }
        }

        simpleCache
    }

    fun clearAllCache() {
        cacheScope.launch {
            if (!cacheInitialized) {
                runCatching { SimpleCache.delete(cacheDir, databaseProvider) }
                return@launch
            }
            if (released) return@launch
            runCatching {
                val keysToClear = cache.keys.toList()
                keysToClear.forEach { key ->
                    cache.getCachedSpans(key).toList().forEach { span ->
                        runCatching { cache.removeSpan(span) }
                    }
                }
            }
        }
    }

    fun release() {
        released = true
        cacheScope.cancel()
        if (!cacheInitialized) return
        runCatching { cache.release() }
    }

    private val databaseProvider by lazy { StandaloneDatabaseProvider(context) }
}
