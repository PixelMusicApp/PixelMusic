package com.saurav.pixelmusic.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saurav.pixelmusic.data.database.MusicDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import saurav.shru.pixelmusic.innertube.YouTube as InnerTubeYouTube
import saurav.shru.pixelmusic.innertube.models.AlbumItem
import saurav.shru.pixelmusic.innertube.models.SongItem
import saurav.shru.pixelmusic.innertube.models.YTItem
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class FavoriteArtistReleasesViewModel @Inject constructor(
    private val musicDao: MusicDao,
) : ViewModel() {

    companion object {
        private const val CACHE_TTL_MS = 30 * 60_000L

        @Volatile
        private var cachedReleases: List<YTItem> = emptyList()

        @Volatile
        private var cachedPersonalized: Boolean = false

        @Volatile
        private var lastLoadedAtMs: Long = 0L
    }

    private val _releases = MutableStateFlow<List<YTItem>>(cachedReleases)
    val releases: StateFlow<List<YTItem>> = _releases.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isPersonalized = MutableStateFlow(cachedPersonalized)
    val isPersonalized: StateFlow<Boolean> = _isPersonalized.asStateFlow()

    init {
        val isStale = System.currentTimeMillis() - lastLoadedAtMs > CACHE_TTL_MS
        if (cachedReleases.isEmpty() || isStale) {
            loadReleases(forceRefresh = false)
        }
    }

    fun refresh() {
        loadReleases(forceRefresh = true)
    }

    fun loadReleases(forceRefresh: Boolean = false) {
        val isFresh = System.currentTimeMillis() - lastLoadedAtMs <= CACHE_TTL_MS
        if (!forceRefresh && cachedReleases.isNotEmpty() && isFresh) {
            _releases.value = cachedReleases
            _isPersonalized.value = cachedPersonalized
            return
        }
        if (_isLoading.value && !forceRefresh) return

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val artistBrowseIds = withContext(Dispatchers.IO) {
                    val favJson = runCatching { musicDao.getFavoriteSongsArtistsJson() }.getOrDefault(emptyList())
                    val mostPlayedJson = runCatching { musicDao.getMostPlayedYoutubeArtistsJson() }.getOrDefault(emptyList())
                    val combinedJson = favJson + mostPlayedJson

                    val ids = mutableListOf<String>()
                    combinedJson.forEach { json ->
                        if (json.isBlank()) return@forEach
                        runCatching {
                            val arr = JSONArray(json)
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                val id = obj.optString("id").trim()
                                if (id.startsWith("UC") && id.length >= 12) {
                                    ids.add(id)
                                }
                            }
                        }
                    }

                    ids.groupingBy { it }
                        .eachCount()
                        .entries
                        .sortedByDescending { it.value }
                        .map { it.key }
                        .take(4)
                }

                val (artistReleases, globalNewReleases) = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val artistJobs = artistBrowseIds.map { browseId ->
                            async {
                                fetchReleasesForArtist(browseId)
                            }
                        }
                        val globalJob = async {
                            InnerTubeYouTube.newReleaseAlbums()
                                .onFailure { Timber.w(it, "newReleaseAlbums() failed") }
                                .getOrDefault(emptyList())
                        }
                        val fromArtists = artistJobs.awaitAll().flatten()
                        val fromGlobal = globalJob.await()
                        fromArtists to fromGlobal
                    }
                }

                val personalized = artistReleases.isNotEmpty()
                val combined = buildList {
                    // Prioritize newest artist releases first, then live YTM new release albums
                    addAll(
                        artistReleases.sortedByDescending { item ->
                            (item as? AlbumItem)?.year ?: 0
                        }
                    )
                    addAll(globalNewReleases)
                }
                    .filter { item ->
                        (item is AlbumItem || item is SongItem) &&
                            item.title.isNotBlank() &&
                            !item.thumbnail.isNullOrBlank()
                    }
                    .distinctBy { item ->
                        val artistKey = when (item) {
                            is AlbumItem -> item.artists?.joinToString(",") { it.name }.orEmpty()
                            is SongItem -> item.artists.joinToString(",") { it.name }
                            else -> ""
                        }
                        "${item.id.lowercase()}|${item.title.trim().lowercase()}|${artistKey.lowercase()}"
                    }
                    .distinctBy { it.title.trim().lowercase() }
                    .take(18)

                if (combined.isNotEmpty()) {
                    cachedReleases = combined
                    cachedPersonalized = personalized
                    lastLoadedAtMs = System.currentTimeMillis()
                    _releases.value = combined
                    _isPersonalized.value = personalized
                }
            } catch (e: Exception) {
                Timber.e(e, "Error loading New Releases")
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun fetchReleasesForArtist(browseId: String): List<YTItem> {
        val result = InnerTubeYouTube.artist(browseId)
            .onFailure { Timber.w(it, "Failed to load releases for artist: $browseId") }
            .getOrNull() ?: return emptyList()

        val collected = mutableListOf<YTItem>()
        for (section in result.sections) {
            val title = section.title
            val isReleaseSection = title.contains("Latest", ignoreCase = true) ||
                title.contains("Single", ignoreCase = true) ||
                title.contains("Album", ignoreCase = true) ||
                title.contains("Release", ignoreCase = true)
            if (isReleaseSection) {
                val playable = section.items.filter { it is AlbumItem || it is SongItem }
                collected.addAll(playable.take(4))
            }
        }
        return collected
    }
}
