package com.saurav.pixelmusic.data.stats

import android.content.Context
import android.util.AtomicFile
import com.saurav.pixelmusic.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber

/**
 * Lightweight, disk-cached metadata enricher for Listening Stats and PixelWrapped.
 *
 * Uses explicit org.json.JSONObject serialization (100% R8/ProGuard-safe with zero reflection)
 * so release builds can never fail when reading or writing the cache.
 */
@Singleton
class StatsMetadataEnricher @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheFile = File(context.filesDir, "stats_metadata_cache.json")
    private val atomicCacheFile = AtomicFile(cacheFile)
    private val cacheLock = Any()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var memoryCache: DiskCachePayload? = null

    data class CachedTrackMetadata(
        val genre: String? = null,
        val album: String? = null,
        val artworkUrl: String? = null,
        val checkedAtMs: Long = 0L
    )

    private class DiskCachePayload(
        val bySongId: MutableMap<String, CachedTrackMetadata> = mutableMapOf(),
        val byTrackKey: MutableMap<String, CachedTrackMetadata> = mutableMapOf(),
        val artistGenres: MutableMap<String, String> = mutableMapOf(),
        val artistArtUrls: MutableMap<String, String> = mutableMapOf()
    )

    data class EnrichedMetadataSnapshot(
        val bySongId: Map<String, CachedTrackMetadata> = emptyMap(),
        val byTrackKey: Map<String, CachedTrackMetadata> = emptyMap(),
        val artistGenres: Map<String, String> = emptyMap(),
        val artistArtUrls: Map<String, String> = emptyMap()
    ) {
        fun findTrack(songId: String, title: String?, primaryArtist: String?): CachedTrackMetadata? {
            bySongId[songId]?.let { return it }
            val cleanId = songId.removePrefix("youtube_").removePrefix("youtube://")
            if (cleanId != songId) {
                bySongId[cleanId]?.let { return it }
            }
            val key = buildTrackKey(title, primaryArtist) ?: return null
            return byTrackKey[key]
        }
    }

    data class TrackLookupInput(
        val songId: String,
        val title: String,
        val primaryArtist: String,
        val needsGenre: Boolean,
        val needsAlbum: Boolean
    )

    fun getCachedSnapshot(): EnrichedMetadataSnapshot {
        return runCatching {
            val loaded = loadCacheLocked()
            synchronized(cacheLock) {
                EnrichedMetadataSnapshot(
                    bySongId = HashMap(loaded.bySongId),
                    byTrackKey = HashMap(loaded.byTrackKey),
                    artistGenres = HashMap(loaded.artistGenres),
                    artistArtUrls = HashMap(loaded.artistArtUrls)
                )
            }
        }.onFailure {
            Timber.w(it, "Failed reading stats metadata snapshot; using empty fallback")
        }.getOrElse { EnrichedMetadataSnapshot() }
    }

    /**
     * Warms the disk metadata cache from restored backup playback events so
     * Listening Stats and PixelWrapped immediately retain genres and albums after reinstall.
     */
    fun seedFromBackupEvents(events: List<PlaybackStatsRepository.PlaybackEvent>) {
        if (events.isEmpty()) return
        runCatching {
            val cache = loadCacheLocked()
            val now = System.currentTimeMillis()
            var changed = false
            synchronized(cacheLock) {
                events.forEach { event ->
                    val genre = event.genre?.trim()?.takeIf { it.isNotBlank() }
                    val album = event.album?.trim()?.takeIf { it.isNotBlank() }
                    val art = event.thumbnail?.trim()?.takeIf { it.isNotBlank() }
                    if (genre == null && album == null) return@forEach

                    val existingById = cache.bySongId[event.songId]
                    val merged = CachedTrackMetadata(
                        genre = existingById?.genre?.takeIf { it.isNotBlank() } ?: genre,
                        album = existingById?.album?.takeIf { it.isNotBlank() } ?: album,
                        artworkUrl = existingById?.artworkUrl?.takeIf { it.isNotBlank() } ?: art,
                        checkedAtMs = existingById?.checkedAtMs?.takeIf { it > 0L } ?: now
                    )
                    if (merged != existingById) {
                        cache.bySongId[event.songId] = merged
                        changed = true
                    }
                    val primaryArtist = event.artist
                        ?.split(",", "&", "feat.", "ft.", "·", ";")
                        ?.firstOrNull()
                        ?.trim()
                    val trackKey = buildTrackKey(event.title, primaryArtist)
                    if (trackKey != null && cache.byTrackKey[trackKey] != merged) {
                        cache.byTrackKey[trackKey] = merged
                        changed = true
                    }
                    if (!primaryArtist.isNullOrBlank() && !isIgnoredArtistKey(primaryArtist) && genre != null) {
                        val artistKey = primaryArtist.lowercase(Locale.ROOT)
                        if (cache.artistGenres[artistKey].isNullOrBlank()) {
                            cache.artistGenres[artistKey] = genre
                            changed = true
                        }
                    }
                }
            }
            if (changed) {
                persistCacheLocked(cache)
            }
        }.onFailure {
            Timber.w(it, "Failed seeding stats metadata cache from backup events")
        }
    }

    suspend fun enrichMissingMetadata(
        tracks: List<TrackLookupInput>,
        topArtistNames: List<String> = emptyList(),
        maxTrackLookups: Int = 24
    ): Boolean = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_EDITION) return@withContext false

        val now = System.currentTimeMillis()
        val cache = loadCacheLocked()

        val tracksToLookup = synchronized(cacheLock) {
            tracks.filter { input ->
                if (!input.needsGenre && !input.needsAlbum) return@filter false
                if (input.title.isBlank()) return@filter false
                val existing = cache.bySongId[input.songId]
                    ?: buildTrackKey(input.title, input.primaryArtist)?.let { cache.byTrackKey[it] }
                if (existing == null) return@filter true
                val stillMissingGenre = input.needsGenre && existing.genre.isNullOrBlank()
                val stillMissingAlbum = input.needsAlbum && existing.album.isNullOrBlank()
                if (!stillMissingGenre && !stillMissingAlbum) return@filter false
                (now - existing.checkedAtMs) >= NEGATIVE_CACHE_TTL_MS
            }.take(maxTrackLookups)
        }

        val artistsToLookup = synchronized(cacheLock) {
            topArtistNames
                .map { it.trim() }
                .filter { it.isNotBlank() && !isIgnoredArtistKey(it) }
                .distinctBy { it.lowercase(Locale.ROOT) }
                .filter { artist ->
                    val key = artist.lowercase(Locale.ROOT)
                    cache.artistArtUrls[key].isNullOrBlank()
                }
                .take(8)
        }

        if (tracksToLookup.isEmpty() && artistsToLookup.isEmpty()) {
            return@withContext false
        }

        var changed = false
        val semaphore = Semaphore(5)

        withTimeoutOrNull(ENRICH_TIMEOUT_MS) {
            coroutineScope {
                val trackJobs = tracksToLookup.map { input ->
                    async {
                        semaphore.withPermit {
                            val resolved = lookupItunesTrack(input.title, input.primaryArtist)
                            synchronized(cacheLock) {
                                val trackKey = buildTrackKey(input.title, input.primaryArtist)
                                val existing = cache.bySongId[input.songId]
                                    ?: trackKey?.let { cache.byTrackKey[it] }
                                val mergedGenre = resolved?.genre?.takeIf { it.isNotBlank() }
                                    ?: existing?.genre
                                val mergedAlbum = resolved?.album?.takeIf { it.isNotBlank() }
                                    ?: existing?.album
                                val mergedArt = resolved?.artworkUrl?.takeIf { it.isNotBlank() }
                                    ?: existing?.artworkUrl
                                val entry = CachedTrackMetadata(
                                    genre = mergedGenre,
                                    album = mergedAlbum,
                                    artworkUrl = mergedArt,
                                    checkedAtMs = now
                                )
                                cache.bySongId[input.songId] = entry
                                if (trackKey != null) {
                                    cache.byTrackKey[trackKey] = entry
                                }
                                if (!mergedGenre.isNullOrBlank() && input.primaryArtist.isNotBlank()) {
                                    val artistKey = input.primaryArtist.trim().lowercase(Locale.ROOT)
                                    if (!isIgnoredArtistKey(artistKey)) {
                                        cache.artistGenres.putIfAbsent(artistKey, mergedGenre)
                                    }
                                }
                                if (!mergedGenre.isNullOrBlank() || !mergedAlbum.isNullOrBlank()) {
                                    changed = true
                                }
                            }
                        }
                    }
                }

                val artistJobs = artistsToLookup.map { artistName ->
                    async {
                        semaphore.withPermit {
                            val photoUrl = lookupDeezerArtistArt(artistName)
                            if (!photoUrl.isNullOrBlank()) {
                                synchronized(cacheLock) {
                                    cache.artistArtUrls[artistName.lowercase(Locale.ROOT)] = photoUrl
                                    changed = true
                                }
                            }
                        }
                    }
                }

                trackJobs.awaitAll()
                artistJobs.awaitAll()
            }
        }

        persistCacheLocked(cache)
        changed
    }

    private fun lookupItunesTrack(rawTitle: String, rawArtist: String): CachedTrackMetadata? {
        val cleanTitle = cleanQueryText(rawTitle)
        val cleanArtist = cleanQueryText(rawArtist)
        if (cleanTitle.isBlank()) return null

        val query = if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val request = Request.Builder()
                .url("https://itunes.apple.com/search?term=$encoded&entity=song&limit=3")
                .header("User-Agent", "PixelMusic/1.0 (Android)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body.string()
                val results = JSONObject(body).optJSONArray("results") ?: return@use null
                if (results.length() == 0) return@use null

                var bestObj: JSONObject? = null
                var bestScore = -1
                val targetTitleNorm = normalizeMatchToken(cleanTitle)
                val targetArtistNorm = normalizeMatchToken(cleanArtist)

                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val itemTitle = normalizeMatchToken(item.optString("trackName"))
                    val itemArtist = normalizeMatchToken(item.optString("artistName"))
                    var score = 0
                    if (targetTitleNorm.isNotBlank() && itemTitle.isNotBlank()) {
                        if (itemTitle == targetTitleNorm) score += 4
                        else if (itemTitle.contains(targetTitleNorm) || targetTitleNorm.contains(itemTitle)) score += 2
                    }
                    if (targetArtistNorm.isNotBlank() && itemArtist.isNotBlank()) {
                        if (itemArtist == targetArtistNorm) score += 4
                        else if (itemArtist.contains(targetArtistNorm) || targetArtistNorm.contains(itemArtist)) score += 2
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestObj = item
                    }
                }

                val chosen = bestObj ?: results.optJSONObject(0) ?: return@use null
                val rawGenre = chosen.optString("primaryGenreName").trim()
                val validGenre = rawGenre.takeIf {
                    it.isNotBlank() && it.lowercase(Locale.US) !in PlaybackStatsRepository.UNKNOWN_GENRE_KEYS
                }
                val rawAlbum = chosen.optString("collectionName").trim()
                val validAlbum = rawAlbum.takeIf {
                    it.isNotBlank() && it.lowercase(Locale.US) !in PlaybackStatsRepository.UNKNOWN_ALBUM_KEYS
                }
                val art100 = chosen.optString("artworkUrl100").trim()
                val artworkUrl = art100.takeIf { it.isNotBlank() }?.replace("100x100bb", "600x600bb")

                CachedTrackMetadata(
                    genre = validGenre,
                    album = validAlbum,
                    artworkUrl = artworkUrl
                )
            }
        }.onFailure {
            Timber.d(it, "iTunes stats metadata lookup failed for %s", query)
        }.getOrNull()
    }

    private fun lookupDeezerArtistArt(artistName: String): String? {
        val cleanArtist = cleanQueryText(artistName)
        if (cleanArtist.isBlank()) return null
        return runCatching {
            val encoded = URLEncoder.encode(cleanArtist, "UTF-8")
            val request = Request.Builder()
                .url("https://api.deezer.com/search/artist?q=$encoded&limit=3")
                .header("User-Agent", "PixelMusic/1.0 (Android)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body.string()
                val data = JSONObject(body).optJSONArray("data") ?: return@use null
                if (data.length() == 0) return@use null

                val targetNorm = normalizeMatchToken(cleanArtist)
                var chosen: JSONObject? = null
                if (targetNorm.isNotBlank()) {
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue
                        val nameNorm = normalizeMatchToken(item.optString("name"))
                        if (nameNorm.isBlank()) continue
                        if (nameNorm == targetNorm) {
                            chosen = item
                            break
                        }
                        if (chosen == null && (nameNorm.contains(targetNorm) || targetNorm.contains(nameNorm))) {
                            chosen = item
                        }
                    }
                }
                val target = chosen ?: data.optJSONObject(0) ?: return@use null
                target.optString("picture_big").takeIf { it.isNotBlank() }
                    ?: target.optString("picture_medium").takeIf { it.isNotBlank() }
                    ?: target.optString("picture").takeIf { it.isNotBlank() }
            }
        }.onFailure {
            Timber.d(it, "Deezer artist art lookup failed for %s", cleanArtist)
        }.getOrNull()
    }

    private fun loadCacheLocked(): DiskCachePayload {
        memoryCache?.let { return it }
        return synchronized(cacheLock) {
            memoryCache?.let { return@synchronized it }
            val parsed = runCatching {
                val raw = atomicCacheFile.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (raw.isBlank()) DiskCachePayload()
                else deserializeCache(raw)
            }.onFailure {
                if (it !is FileNotFoundException) {
                    Timber.w(it, "Failed reading stats metadata cache; resetting")
                }
            }.getOrElse { DiskCachePayload() }
            memoryCache = parsed
            parsed
        }
    }

    private fun deserializeCache(raw: String): DiskCachePayload {
        val root = JSONObject(raw)
        if (root.optInt("v", 0) != CACHE_SCHEMA_VERSION) {
            return DiskCachePayload()
        }
        val payload = DiskCachePayload()
        parseTrackMap(root.optJSONObject("bySongId"), payload.bySongId)
        parseTrackMap(root.optJSONObject("byTrackKey"), payload.byTrackKey)
        parseStringMap(root.optJSONObject("artistGenres"), payload.artistGenres)
        parseStringMap(root.optJSONObject("artistArtUrls"), payload.artistArtUrls)
        return payload
    }

    private fun parseTrackMap(obj: JSONObject?, out: MutableMap<String, CachedTrackMetadata>) {
        if (obj == null) return
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val item = obj.optJSONObject(k) ?: continue
            out[k] = CachedTrackMetadata(
                genre = item.optString("g").takeIf { it.isNotBlank() },
                album = item.optString("a").takeIf { it.isNotBlank() },
                artworkUrl = item.optString("u").takeIf { it.isNotBlank() },
                checkedAtMs = item.optLong("t", 0L)
            )
        }
    }

    private fun parseStringMap(obj: JSONObject?, out: MutableMap<String, String>) {
        if (obj == null) return
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k)
            if (v.isNotBlank()) out[k] = v
        }
    }

    private fun serializeCache(cache: DiskCachePayload): ByteArray {
        val root = JSONObject()
        root.put("v", CACHE_SCHEMA_VERSION)

        val songObj = JSONObject()
        cache.bySongId.forEach { (k, v) ->
            songObj.put(k, JSONObject().apply {
                v.genre?.let { put("g", it) }
                v.album?.let { put("a", it) }
                v.artworkUrl?.let { put("u", it) }
                put("t", v.checkedAtMs)
            })
        }
        root.put("bySongId", songObj)

        val trackObj = JSONObject()
        cache.byTrackKey.forEach { (k, v) ->
            trackObj.put(k, JSONObject().apply {
                v.genre?.let { put("g", it) }
                v.album?.let { put("a", it) }
                v.artworkUrl?.let { put("u", it) }
                put("t", v.checkedAtMs)
            })
        }
        root.put("byTrackKey", trackObj)

        val genreObj = JSONObject()
        cache.artistGenres.forEach { (k, v) -> genreObj.put(k, v) }
        root.put("artistGenres", genreObj)

        val artObj = JSONObject()
        cache.artistArtUrls.forEach { (k, v) -> artObj.put(k, v) }
        root.put("artistArtUrls", artObj)

        return root.toString().toByteArray(Charsets.UTF_8)
    }

    private fun persistCacheLocked(cache: DiskCachePayload) {
        val bytes = synchronized(cacheLock) {
            if (cache.bySongId.size > MAX_CACHED_ENTRIES) {
                val oldestKeys = cache.bySongId.entries
                    .sortedBy { it.value.checkedAtMs }
                    .take(cache.bySongId.size - MAX_CACHED_ENTRIES)
                    .map { it.key }
                oldestKeys.forEach { cache.bySongId.remove(it) }
            }
            if (cache.byTrackKey.size > MAX_CACHED_ENTRIES) {
                val oldestKeys = cache.byTrackKey.entries
                    .sortedBy { it.value.checkedAtMs }
                    .take(cache.byTrackKey.size - MAX_CACHED_ENTRIES)
                    .map { it.key }
                oldestKeys.forEach { cache.byTrackKey.remove(it) }
            }
            serializeCache(cache)
        }
        synchronized(cacheLock) {
            var stream: FileOutputStream? = null
            runCatching {
                val parent = cacheFile.parentFile
                if (parent != null && !parent.exists()) parent.mkdirs()
                stream = atomicCacheFile.startWrite()
                stream?.write(bytes)
                stream?.fd?.sync()
                stream?.let { atomicCacheFile.finishWrite(it) }
                stream = null
            }.onFailure {
                stream?.let { atomicCacheFile.failWrite(it) }
                Timber.w(it, "Failed writing stats metadata cache")
            }
        }
    }

    private fun cleanQueryText(raw: String): String {
        return raw
            .replace(Regex("""\([^)]*(?:official|video|audio|lyric|lyrics|remix|mix|full\s+song|film\s+version|from\s+["']?[^)]*)[^)]*\)""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun normalizeMatchToken(raw: String): String =
        raw.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private fun isIgnoredArtistKey(value: String): Boolean {
        val key = value.trim().lowercase(Locale.ROOT)
        return key.isBlank() ||
            key == "unknown artist" ||
            key == "<unknown>" ||
            key == "unknown" ||
            key == "various artists" ||
            key == "various"
    }

    companion object {
        private const val CACHE_SCHEMA_VERSION = 2
        private const val ENRICH_TIMEOUT_MS = 4_500L
        private const val MAX_CACHED_ENTRIES = 1_500
        private val NEGATIVE_CACHE_TTL_MS = TimeUnit.DAYS.toMillis(30)

        fun buildTrackKey(title: String?, primaryArtist: String?): String? {
            val t = title?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return null
            val a = primaryArtist?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return "$t|$a"
        }
    }
}
