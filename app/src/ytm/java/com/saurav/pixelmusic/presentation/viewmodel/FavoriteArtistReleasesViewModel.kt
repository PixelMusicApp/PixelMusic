package com.saurav.pixelmusic.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saurav.pixelmusic.data.cache.BrowseScreenCache
import com.saurav.pixelmusic.data.database.MusicDao
import com.saurav.pixelmusic.edition.EditionHooks
import com.saurav.pixelmusic.edition.YtmEditionHooks
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import saurav.shru.pixelmusic.innertube.YouTube as InnerTubeYouTube
import saurav.shru.pixelmusic.innertube.models.AlbumItem
import saurav.shru.pixelmusic.innertube.models.AlbumReleaseType
import saurav.shru.pixelmusic.innertube.models.Artist
import saurav.shru.pixelmusic.innertube.models.ArtistItem
import saurav.shru.pixelmusic.innertube.models.SongItem
import saurav.shru.pixelmusic.innertube.models.YTItem
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class FavoriteArtistReleasesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicDao: MusicDao,
    private val editionHooks: EditionHooks,
) : ViewModel() {

    companion object {
        private val fetchInFlight = AtomicBoolean(false)

        @Volatile
        private var lastAutoCheckedDayKey: Int = -1

        private fun currentLocalDayKey(): Int {
            val cal = Calendar.getInstance()
            return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        }
    }

    private val initialSnapshot = BrowseScreenCache.peekHomeNewReleases()

    private val _releases = MutableStateFlow<List<YTItem>>(initialSnapshot?.releases.orEmpty())
    val releases: StateFlow<List<YTItem>> = _releases.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isPersonalized = MutableStateFlow(initialSnapshot?.isPersonalized ?: false)
    val isPersonalized: StateFlow<Boolean> = _isPersonalized.asStateFlow()

    init {
        if (initialSnapshot != null && initialSnapshot.releases.isNotEmpty()) {
            maybeAutoRefreshIfNewDay(initialSnapshot)
        } else {
            hydrateFromDiskOrLoadInitial()
        }

        (editionHooks as? YtmEditionHooks)?.let { ytmHooks ->
            viewModelScope.launch {
                ytmHooks.homeNewReleasesRefreshRequests.collect {
                    refresh()
                }
            }
        }
    }

    /**
     * Hydrates persisted releases from durable disk storage immediately.
     * - If already refreshed today: zero network calls, zero spinner, zero blank cards.
     * - If cached from a previous day: shows cached releases immediately and refreshes once silently in background.
     * - If cache is completely empty (first launch): fetches once.
     */
    private fun hydrateFromDiskOrLoadInitial() {
        viewModelScope.launch {
            val cached = BrowseScreenCache.getHomeNewReleases(context)
            if (cached != null && cached.releases.isNotEmpty()) {
                _releases.value = cached.releases
                _isPersonalized.value = cached.isPersonalized
                maybeAutoRefreshIfNewDay(cached)
            } else {
                val todayKey = currentLocalDayKey()
                if (lastAutoCheckedDayKey != todayKey) {
                    lastAutoCheckedDayKey = todayKey
                    loadReleases(forceRefresh = true, showSpinner = true)
                }
            }
        }
    }

    private fun maybeAutoRefreshIfNewDay(snapshot: BrowseScreenCache.HomeNewReleasesSnapshot) {
        val todayKey = currentLocalDayKey()
        if (lastAutoCheckedDayKey == todayKey) return
        if (!BrowseScreenCache.isHomeNewReleasesStale(snapshot)) {
            lastAutoCheckedDayKey = todayKey
            return
        }
        lastAutoCheckedDayKey = todayKey
        // Keep existing cached cards visible while refreshing once for the new day
        loadReleases(forceRefresh = true, showSpinner = false)
    }

    fun refresh() {
        loadReleases(forceRefresh = true, showSpinner = true)
    }

    fun loadReleases(forceRefresh: Boolean = false, showSpinner: Boolean = true) {
        if (!forceRefresh && _releases.value.isNotEmpty()) return
        if (!fetchInFlight.compareAndSet(false, true)) return

        viewModelScope.launch {
            if (showSpinner) {
                _isLoading.value = true
            }
            try {
                val (localBrowseIds, fallbackArtistNames) = withContext(Dispatchers.IO) {
                    val favJson = runCatching { musicDao.getFavoriteSongsArtistsJson() }.getOrDefault(emptyList())
                    val mostPlayedJson = runCatching { musicDao.getMostPlayedYoutubeArtistsJson() }.getOrDefault(emptyList())
                    val combinedJson = favJson + mostPlayedJson

                    val idCounts = LinkedHashMap<String, Int>()
                    val nameCounts = LinkedHashMap<String, Int>()

                    combinedJson.forEach { json ->
                        if (json.isBlank()) return@forEach
                        runCatching {
                            val arr = JSONArray(json)
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                // SongEntity.serializeArtistRefs stores the YouTube browseId in "channelId"
                                // (whereas "id" is the local numeric DB primary key).
                                val channelId = obj.optString("channelId").trim()
                                    .ifBlank { obj.optString("id").trim() }
                                if (channelId.startsWith("UC") && channelId.length >= 12) {
                                    idCounts[channelId] = (idCounts[channelId] ?: 0) + 1
                                } else {
                                    val name = obj.optString("name").trim()
                                    if (name.length >= 2 && !name.equals("Unknown Artist", ignoreCase = true)) {
                                        nameCounts[name] = (nameCounts[name] ?: 0) + 1
                                    }
                                }
                            }
                        }
                    }

                    val topIds = idCounts.entries
                        .sortedByDescending { it.value }
                        .map { it.key }
                        .take(6)

                    val topNames = nameCounts.entries
                        .sortedByDescending { it.value }
                        .map { it.key }
                        .take(4)

                    topIds to topNames
                }

                val (artistReleases, globalNewReleases) = withContext(Dispatchers.IO) {
                    coroutineScope {
                        // Also pull subscribed YTM artists when logged in
                        val subscribedIdsDeferred = async {
                            if (!InnerTubeYouTube.hasLoginCookie()) {
                                emptyList()
                            } else {
                                withTimeoutOrNull(4_500L) {
                                    runCatching {
                                        InnerTubeYouTube.library("FEmusic_library_corpus_artists")
                                            .getOrNull()
                                            ?.items
                                            ?.filterIsInstance<ArtistItem>()
                                            ?.map { it.id }
                                            ?.filter { it.startsWith("UC") && it.length >= 12 }
                                            .orEmpty()
                                    }.getOrDefault(emptyList())
                                }.orEmpty()
                            }
                        }

                        val globalJob = async {
                            InnerTubeYouTube.newReleaseAlbums()
                                .onFailure { Timber.w(it, "newReleaseAlbums() failed") }
                                .getOrDefault(emptyList())
                        }

                        val combinedIds = LinkedHashSet<String>().apply {
                            addAll(localBrowseIds)
                            addAll(subscribedIdsDeferred.await())
                        }

                        // If older local songs lacked channelId, resolve top artist names via YTM artist search
                        if (combinedIds.size < 4 && fallbackArtistNames.isNotEmpty()) {
                            val needed = (4 - combinedIds.size).coerceAtMost(fallbackArtistNames.size)
                            val resolved = fallbackArtistNames.take(needed).map { artistName ->
                                async {
                                    withTimeoutOrNull(3_500L) {
                                        InnerTubeYouTube.search(
                                            artistName,
                                            InnerTubeYouTube.SearchFilter.FILTER_ARTIST,
                                        ).getOrNull()
                                            ?.items
                                            ?.filterIsInstance<ArtistItem>()
                                            ?.firstOrNull()
                                            ?.id
                                            ?.takeIf { it.startsWith("UC") && it.length >= 12 }
                                    }
                                }
                            }.awaitAll().filterNotNull()
                            combinedIds.addAll(resolved)
                        }

                        val targetArtistIds = combinedIds.take(6)
                        val artistJobs = targetArtistIds.map { browseId ->
                            async {
                                withTimeoutOrNull(5_000L) {
                                    fetchReleasesForArtist(browseId)
                                }.orEmpty()
                            }
                        }

                        val fromArtists = artistJobs.awaitAll().flatten()
                        val fromGlobal = globalJob.await()
                        fromArtists to fromGlobal
                    }
                }

                val personalized = artistReleases.isNotEmpty()
                val combined = buildList {
                    // Prioritize newest releases from user's artists first, then global YTM new releases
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
                    .take(16)

                if (combined.isNotEmpty()) {
                    BrowseScreenCache.putHomeNewReleases(
                        context = context,
                        releases = combined,
                        isPersonalized = personalized,
                    )
                    _releases.value = combined
                    _isPersonalized.value = personalized
                }
            } catch (e: Exception) {
                Timber.e(e, "Error loading New Releases")
            } finally {
                fetchInFlight.set(false)
                _isLoading.value = false
            }
        }
    }

    private suspend fun fetchReleasesForArtist(browseId: String): List<YTItem> {
        val result = InnerTubeYouTube.artist(browseId)
            .onFailure { Timber.w(it, "Failed to load releases for artist: $browseId") }
            .getOrNull() ?: return emptyList()

        val artistRef = Artist(name = result.artist.title, id = result.artist.id)
        val collected = mutableListOf<YTItem>()

        for (section in result.sections) {
            val title = section.title
            val isReleaseSection = title.contains("Latest", ignoreCase = true) ||
                title.contains("Single", ignoreCase = true) ||
                title.contains("Album", ignoreCase = true) ||
                title.contains("EP", ignoreCase = true) ||
                title.contains("Release", ignoreCase = true)
            if (!isReleaseSection) continue

            val sectionIsSingles = title.contains("Single", ignoreCase = true)
            val sectionIsEp = title.contains("EP", ignoreCase = true) && !sectionIsSingles

            val normalized = section.items
                .filter { it is AlbumItem || it is SongItem }
                .take(3)
                .map { item ->
                    when (item) {
                        is AlbumItem -> {
                            val resolvedArtists = item.artists
                                ?.takeIf { it.isNotEmpty() }
                                ?: listOf(artistRef)
                            val resolvedType = when {
                                item.releaseType != AlbumReleaseType.ALBUM -> item.releaseType
                                sectionIsSingles -> AlbumReleaseType.SINGLE
                                sectionIsEp -> AlbumReleaseType.EP
                                else -> item.releaseType
                            }
                            item.copy(
                                artists = resolvedArtists,
                                releaseType = resolvedType,
                            )
                        }
                        is SongItem -> {
                            if (item.artists.isEmpty()) item.copy(artists = listOf(artistRef)) else item
                        }
                        else -> item
                    }
                }
            collected.addAll(normalized)
        }
        return collected
    }
}
