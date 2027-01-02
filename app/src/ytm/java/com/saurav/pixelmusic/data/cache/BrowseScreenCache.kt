package com.saurav.pixelmusic.data.cache

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import com.saurav.pixelmusic.presentation.screens.MoodSectionData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import saurav.shru.pixelmusic.innertube.YouTube
import saurav.shru.pixelmusic.innertube.models.AlbumItem
import saurav.shru.pixelmusic.innertube.models.ArtistItem
import saurav.shru.pixelmusic.innertube.models.PlaylistItem
import saurav.shru.pixelmusic.innertube.models.SongItem
import saurav.shru.pixelmusic.innertube.models.YTItem
import saurav.shru.pixelmusic.innertube.pages.ChartsPage
import timber.log.Timber
import com.saurav.pixelmusic.data.image.ThumbnailPrefetcher
import java.io.File
import java.lang.reflect.Type
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent memory + disk cache for YTM browse screens (Podcasts, Charts, New Releases,
 * Moods & Genres, and Mood Detail) so content loads once and stays cached across navigations
 * and app restarts until the user explicitly triggers pull-to-refresh.
 */
object BrowseScreenCache {

    // v2: v1 files were written before YouTube$* keep rules, with obfuscated field names;
    // reading them crashes, so start a fresh directory.
    private const val CACHE_DIR_NAME = "browse_screen_cache_v3"

    private val gson: Gson by lazy {
        GsonBuilder()
            .registerTypeAdapterFactory(YTItemTypeAdapterFactory())
            .create()
    }

    private val podcastsMemory = ConcurrentHashMap<String, YouTube.PodcastsPage>()
    private val chartsMemory = ConcurrentHashMap<String, ChartsPage>()
    private val newReleasesMemory = ConcurrentHashMap<String, List<AlbumItem>>()
    private val homeNewReleasesMemory = ConcurrentHashMap<String, HomeNewReleasesSnapshot>()
    private val moodsAndGenresMemory = ConcurrentHashMap<String, List<YouTube.MoodsAndGenresSection>>()

    data class HomeNewReleasesSnapshot(
        val releases: List<YTItem>,
        val isPersonalized: Boolean,
        val savedAtMs: Long = 0L,
    )
    private val moodDetailMemory = ConcurrentHashMap<String, List<MoodSectionData>>()

    private const val HOME_NEW_RELEASES_STABLE_KEY = "home_new_releases_snapshot"

    private fun regionAuthKey(): String {
        val gl = YouTube.locale.gl?.uppercase(Locale.US)?.takeIf { it.isNotBlank() } ?: "AUTO"
        val auth = if (YouTube.hasLoginCookie()) "auth" else "anon"
        return "v3_${gl}_${auth}"
    }

    fun clearRegionMemory() {
        podcastsMemory.clear()
        newReleasesMemory.clear()
        moodsAndGenresMemory.clear()
        moodDetailMemory.clear()
    }

    private fun cacheFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
        return File(dir, "$safeName.json")
    }

    private fun persistentCacheFile(context: Context, key: String): File {
        val dir = File(context.filesDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
        return File(dir, "$safeName.json")
    }

    fun isHomeNewReleasesStale(
        snapshot: HomeNewReleasesSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val savedAt = snapshot.savedAtMs
        if (savedAt <= 0L) return true
        if (nowMs < savedAt) return false
        val savedCal = Calendar.getInstance().apply { timeInMillis = savedAt }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return savedCal.get(Calendar.YEAR) != nowCal.get(Calendar.YEAR) ||
            savedCal.get(Calendar.DAY_OF_YEAR) != nowCal.get(Calendar.DAY_OF_YEAR)
    }

    // ---- Podcasts ----

    private fun podcastsKey(): String = "podcasts_${regionAuthKey()}"

    fun peekPodcasts(): YouTube.PodcastsPage? = podcastsMemory[podcastsKey()]

    suspend fun getPodcasts(context: Context): YouTube.PodcastsPage? {
        val key = podcastsKey()
        podcastsMemory[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val file = cacheFile(context, key)
                if (!file.exists()) return@withContext null
                gson.fromJson(file.readText(), YouTube.PodcastsPage::class.java)?.also {
                    podcastsMemory[key] = it
                }
            } catch (e: Exception) {
                Timber.w(e, "Failed to read podcasts cache")
                null
            }
        }
    }

    suspend fun putPodcasts(context: Context, page: YouTube.PodcastsPage) {
        val key = podcastsKey()
        podcastsMemory[key] = page
        withContext(Dispatchers.IO) {
            try {
                cacheFile(context, key).writeText(gson.toJson(page))
            } catch (e: Exception) {
                Timber.w(e, "Failed to write podcasts cache")
            }
        }
    }

    // ---- Charts ----

    private fun chartsKey(countryCode: String?): String = "charts_${countryCode ?: "GLOBAL"}"

    fun peekCharts(countryCode: String?): ChartsPage? = chartsMemory[chartsKey(countryCode)]

    suspend fun getCharts(context: Context, countryCode: String?): ChartsPage? {
        val key = chartsKey(countryCode)
        chartsMemory[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val file = cacheFile(context, key)
                if (!file.exists()) return@withContext null
                gson.fromJson(file.readText(), ChartsPage::class.java)?.also {
                    chartsMemory[key] = it
                }
            } catch (e: Exception) {
                Timber.w(e, "Failed to read charts cache for $key")
                null
            }
        }
    }

    suspend fun putCharts(context: Context, countryCode: String?, page: ChartsPage) {
        val key = chartsKey(countryCode)
        chartsMemory[key] = page
        withContext(Dispatchers.IO) {
            try {
                cacheFile(context, key).writeText(gson.toJson(page))
            } catch (e: Exception) {
                Timber.w(e, "Failed to write charts cache for $key")
            }
        }
    }

    // ---- New Releases ----

    private fun newReleasesKey(): String = "new_releases_${regionAuthKey()}"

    fun peekNewReleases(): List<AlbumItem>? = newReleasesMemory[newReleasesKey()]

    suspend fun getNewReleases(context: Context): List<AlbumItem>? {
        val key = newReleasesKey()
        newReleasesMemory[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val file = cacheFile(context, key)
                if (!file.exists()) return@withContext null
                val type = object : TypeToken<List<AlbumItem>>() {}.type
                val list: List<AlbumItem>? = gson.fromJson(file.readText(), type)
                list?.takeIf { it.isNotEmpty() }?.also { newReleasesMemory[key] = it }
            } catch (e: Exception) {
                Timber.w(e, "Failed to read new releases cache")
                null
            }
        }
    }

    suspend fun putNewReleases(context: Context, albums: List<AlbumItem>) {
        val key = newReleasesKey()
        newReleasesMemory[key] = albums
        withContext(Dispatchers.IO) {
            try {
                cacheFile(context, key).writeText(gson.toJson(albums))
            } catch (e: Exception) {
                Timber.w(e, "Failed to write new releases cache")
            }
        }
    }

    // ---- Home New Releases (Daily + manual-refresh durable cache) ----

    fun peekHomeNewReleases(): HomeNewReleasesSnapshot? =
        homeNewReleasesMemory[HOME_NEW_RELEASES_STABLE_KEY]

    suspend fun getHomeNewReleases(context: Context): HomeNewReleasesSnapshot? {
        homeNewReleasesMemory[HOME_NEW_RELEASES_STABLE_KEY]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val durableFile = persistentCacheFile(context, HOME_NEW_RELEASES_STABLE_KEY)
                val sourceFile = when {
                    durableFile.exists() -> durableFile
                    else -> {
                        val legacyDir = File(context.cacheDir, CACHE_DIR_NAME)
                        legacyDir.listFiles { f ->
                            f.isFile && f.name.startsWith("home_new_releases_") && f.name.endsWith(".json")
                        }?.maxByOrNull { it.lastModified() }
                    }
                } ?: return@withContext null

                val root = JsonParser.parseString(sourceFile.readText()).asJsonObject
                val listType = object : TypeToken<List<YTItem>>() {}.type
                val items: List<YTItem> = gson.fromJson(root.get("releases"), listType) ?: emptyList()
                val personalized = root.get("isPersonalized")?.asBoolean ?: false
                val savedAtMs = root.get("savedAtMs")?.takeIf { it.isJsonPrimitive }?.asLong
                    ?: sourceFile.lastModified().takeIf { it > 0L }
                    ?: 0L
                if (items.isEmpty()) return@withContext null
                val snapshot = HomeNewReleasesSnapshot(
                    releases = items,
                    isPersonalized = personalized,
                    savedAtMs = savedAtMs,
                )
                homeNewReleasesMemory[HOME_NEW_RELEASES_STABLE_KEY] = snapshot
                if (sourceFile != durableFile) {
                    runCatching {
                        val migrated = JsonObject().apply {
                            add("releases", gson.toJsonTree(items, listType))
                            addProperty("isPersonalized", personalized)
                            addProperty("savedAtMs", savedAtMs)
                        }
                        durableFile.writeText(gson.toJson(migrated))
                    }
                }
                snapshot
            } catch (e: Exception) {
                Timber.w(e, "Failed to read home new releases cache")
                null
            }
        }
    }

    suspend fun putHomeNewReleases(
        context: Context,
        releases: List<YTItem>,
        isPersonalized: Boolean,
        savedAtMs: Long = System.currentTimeMillis(),
    ) {
        val snapshot = HomeNewReleasesSnapshot(
            releases = releases,
            isPersonalized = isPersonalized,
            savedAtMs = savedAtMs,
        )
        homeNewReleasesMemory[HOME_NEW_RELEASES_STABLE_KEY] = snapshot
        withContext(Dispatchers.IO) {
            try {
                val listType = object : TypeToken<List<YTItem>>() {}.type
                val root = JsonObject().apply {
                    add("releases", gson.toJsonTree(releases, listType))
                    addProperty("isPersonalized", isPersonalized)
                    addProperty("savedAtMs", savedAtMs)
                }
                persistentCacheFile(context, HOME_NEW_RELEASES_STABLE_KEY).writeText(gson.toJson(root))
            } catch (e: Exception) {
                Timber.w(e, "Failed to write home new releases cache")
            }
        }
    }

    // ---- Moods & Genres ----

    private fun moodsAndGenresKey(): String = "moods_and_genres_${regionAuthKey()}"

    fun peekMoodsAndGenres(): List<YouTube.MoodsAndGenresSection>? = moodsAndGenresMemory[moodsAndGenresKey()]

    suspend fun getMoodsAndGenres(context: Context): List<YouTube.MoodsAndGenresSection>? {
        val key = moodsAndGenresKey()
        moodsAndGenresMemory[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val file = cacheFile(context, key)
                if (!file.exists()) return@withContext null
                val type = object : TypeToken<List<YouTube.MoodsAndGenresSection>>() {}.type
                val list: List<YouTube.MoodsAndGenresSection>? = gson.fromJson(file.readText(), type)
                list?.takeIf { it.isNotEmpty() }?.also { moodsAndGenresMemory[key] = it }
            } catch (e: Exception) {
                Timber.w(e, "Failed to read moods & genres cache")
                null
            }
        }
    }

    suspend fun putMoodsAndGenres(context: Context, sections: List<YouTube.MoodsAndGenresSection>) {
        val key = moodsAndGenresKey()
        moodsAndGenresMemory[key] = sections
        withContext(Dispatchers.IO) {
            try {
                cacheFile(context, key).writeText(gson.toJson(sections))
            } catch (e: Exception) {
                Timber.w(e, "Failed to write moods & genres cache")
            }
        }
    }

    // ---- Mood Detail ----

    private fun moodDetailKey(cacheKey: String): String = "mood_detail_${regionAuthKey()}_${cacheKey.hashCode()}"

    fun peekMoodDetail(cacheKey: String): List<MoodSectionData>? = moodDetailMemory[moodDetailKey(cacheKey)]

    suspend fun getMoodDetail(context: Context, cacheKey: String): List<MoodSectionData>? {
        val key = moodDetailKey(cacheKey)
        moodDetailMemory[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val file = cacheFile(context, key)
                if (!file.exists()) return@withContext null
                val type = object : TypeToken<List<MoodSectionData>>() {}.type
                val list: List<MoodSectionData>? = gson.fromJson(file.readText(), type)
                list?.takeIf { it.isNotEmpty() }?.also { moodDetailMemory[key] = it }
            } catch (e: Exception) {
                Timber.w(e, "Failed to read mood detail cache")
                null
            }
        }
    }

    suspend fun putMoodDetail(context: Context, cacheKey: String, sections: List<MoodSectionData>) {
        val key = moodDetailKey(cacheKey)
        moodDetailMemory[key] = sections
        withContext(Dispatchers.IO) {
            try {
                cacheFile(context, key).writeText(gson.toJson(sections))
            } catch (e: Exception) {
                Timber.w(e, "Failed to write mood detail cache")
            }
        }
    }

    /**
     * Hydrates cached browse screens into RAM at app startup and prefetches their artwork
     * into Coil so Charts, New Releases, Moods & Genres, and Podcasts open instantaneously.
     */
    suspend fun prewarm(
        context: Context,
        thumbnailPrefetcher: ThumbnailPrefetcher,
        prefetchImages: Boolean = true
    ) {
        val appCtx = context.applicationContext
        val deviceCountry = Locale.getDefault().country.uppercase(Locale.US).takeIf { it.isNotBlank() }
        val urls = mutableListOf<String?>()

        runCatching {
            getNewReleases(appCtx)?.take(12)?.forEach { urls.add(it.thumbnail) }
        }
        runCatching {
            getHomeNewReleases(appCtx)?.releases?.take(10)?.forEach { urls.add(it.thumbnail) }
        }
        runCatching {
            val charts = getCharts(appCtx, "IN")
                ?: deviceCountry?.let { getCharts(appCtx, it) }
                ?: getCharts(appCtx, null)
            charts?.sections?.take(2)?.forEach { sec ->
                sec.items.take(8).forEach { urls.add(it.thumbnail) }
            }
        }
        runCatching {
            val podcasts = getPodcasts(appCtx)
            podcasts?.savedShows?.take(8)?.forEach { urls.add(it.thumbnail) }
            podcasts?.browseSections?.take(2)?.forEach { sec ->
                sec.items.take(6).forEach { urls.add(it.thumbnail) }
            }
        }
        runCatching {
            getMoodsAndGenres(appCtx)
        }
        if (prefetchImages && urls.isNotEmpty()) {
            thumbnailPrefetcher.prefetchUrls(urls, maxCount = 24)
        }
    }

    private class YTItemTypeAdapterFactory : TypeAdapterFactory {
        @Suppress("UNCHECKED_CAST")
        override fun <T> create(gson: Gson, type: TypeToken<T>): TypeAdapter<T>? {
            if (type.rawType != YTItem::class.java) return null
            val elementAdapter = gson.getAdapter(JsonElement::class.java)
            val songDelegate = gson.getDelegateAdapter(this, TypeToken.get(SongItem::class.java))
            val albumDelegate = gson.getDelegateAdapter(this, TypeToken.get(AlbumItem::class.java))
            val artistDelegate = gson.getDelegateAdapter(this, TypeToken.get(ArtistItem::class.java))
            val playlistDelegate = gson.getDelegateAdapter(this, TypeToken.get(PlaylistItem::class.java))

            return object : TypeAdapter<YTItem>() {
                override fun write(out: JsonWriter, value: YTItem?) {
                    if (value == null) {
                        out.nullValue()
                        return
                    }
                    val obj = when (value) {
                        is SongItem -> songDelegate.toJsonTree(value).asJsonObject.apply { addProperty("_yt_type", "song") }
                        is AlbumItem -> albumDelegate.toJsonTree(value).asJsonObject.apply { addProperty("_yt_type", "album") }
                        is ArtistItem -> artistDelegate.toJsonTree(value).asJsonObject.apply { addProperty("_yt_type", "artist") }
                        is PlaylistItem -> playlistDelegate.toJsonTree(value).asJsonObject.apply { addProperty("_yt_type", "playlist") }
                    }
                    elementAdapter.write(out, obj)
                }

                override fun read(reader: JsonReader): YTItem? {
                    val elem = elementAdapter.read(reader)
                    if (!elem.isJsonObject) return null
                    val obj = elem.asJsonObject
                    val typeTag = obj.get("_yt_type")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
                    return when (typeTag) {
                        "song" -> songDelegate.fromJsonTree(obj)
                        "album" -> albumDelegate.fromJsonTree(obj)
                        "artist" -> artistDelegate.fromJsonTree(obj)
                        "playlist" -> playlistDelegate.fromJsonTree(obj)
                        else -> null
                    }
                }
            } as TypeAdapter<T>
        }
    }
}
