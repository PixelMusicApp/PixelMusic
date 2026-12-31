package com.saurav.pixelmusic.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.preferences.PlaylistPreferencesRepository
import com.saurav.pixelmusic.data.preferences.UserPreferencesRepository
import com.saurav.pixelmusic.data.repository.MusicRepository
import com.saurav.pixelmusic.data.stats.PlaybackStatsRepository
import com.saurav.pixelmusic.data.stats.PlaybackStatsRepository.PlaybackStatsSummary
import com.saurav.pixelmusic.data.stats.StatsTimeRange
import com.saurav.pixelmusic.data.wrapped.WrappedCadence
import com.saurav.pixelmusic.data.wrapped.WrappedEditionBadge
import com.saurav.pixelmusic.data.wrapped.WrappedPeriod
import com.saurav.pixelmusic.data.wrapped.WrappedSettings
import com.saurav.pixelmusic.data.wrapped.WrappedTeaser
import com.saurav.pixelmusic.edition.EditionHooks
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.withContext
import timber.log.Timber

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val playbackStatsRepository: PlaybackStatsRepository,
    private val musicRepository: MusicRepository,
    private val playlistPreferencesRepository: PlaylistPreferencesRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val editionHooks: EditionHooks
) : ViewModel() {

    data class StatsUiState(
        val selectedRange: StatsTimeRange = StatsTimeRange.WEEK,
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val summary: PlaybackStatsSummary? = null,
        val availableRanges: List<StatsTimeRange> = StatsTimeRange.entries
    )

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    private val _weeklyOverview = MutableStateFlow<PlaybackStatsSummary?>(null)
    val weeklyOverview: StateFlow<PlaybackStatsSummary?> = _weeklyOverview.asStateFlow()

    private val _homeOverview = MutableStateFlow<PlaybackStatsSummary?>(null)
    val homeOverview: StateFlow<PlaybackStatsSummary?> = _homeOverview.asStateFlow()

    private val _wrappedTeaser = MutableStateFlow<WrappedTeaser?>(null)
    val wrappedTeaser: StateFlow<WrappedTeaser?> = _wrappedTeaser.asStateFlow()

    private val _wrappedSettings = MutableStateFlow(WrappedSettings())
    val wrappedSettings: StateFlow<WrappedSettings> = _wrappedSettings.asStateFlow()

    private val _wrappedEditionBadge = MutableStateFlow<WrappedEditionBadge?>(null)
    val wrappedEditionBadge: StateFlow<WrappedEditionBadge?> = _wrappedEditionBadge.asStateFlow()

    @Volatile
    private var cachedSongs: List<Song>? = null
    private val summaryCache = ConcurrentHashMap<StatsTimeRange, PlaybackStatsSummary>()
    private val metadataEnrichmentInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    init {
        observeStatsRefreshFlow()
        observeWrappedSettings()
        refreshRange(
            range = StatsTimeRange.WEEK,
            showLoading = true,
            updateWeeklyOverview = true
        )
        refreshHomeOverview()
        refreshWrappedTeaser()
    }

    private fun observeWrappedSettings() {
        viewModelScope.launch {
            userPreferencesRepository.wrappedSettingsFlow.collectLatest { settings ->
                val cadenceChanged = _wrappedSettings.value.cadence != settings.cadence
                _wrappedSettings.value = settings
                if (cadenceChanged) {
                    refreshWrappedTeaser()
                }
            }
        }
    }

    fun refreshWrappedTeaser() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val settings = userPreferencesRepository.wrappedSettingsFlow.first()
                    val profileName = runCatching { userPreferencesRepository.userProfileFlow.first().displayName }.getOrDefault("")
                    val badge = runCatching { editionHooks.getWrappedEditionBadge(profileName) }.getOrNull()
                    val songs = loadSongs()
                    val monthlyPeriods = playbackStatsRepository.listWrappedPeriods(WrappedCadence.MONTHLY)
                    val yearlyPeriods = playbackStatsRepository.listWrappedPeriods(WrappedCadence.YEARLY)
                    var readyMonthly: WrappedTeaser? = null
                    for (period in monthlyPeriods) {
                        if (period.isInProgress) continue
                        val candidate = playbackStatsRepository.loadWrappedTeaser(period, songs)
                        if (candidate.isReady) {
                            readyMonthly = candidate
                            break
                        }
                    }
                    var readyYearly: WrappedTeaser? = null
                    if (readyMonthly == null) {
                        for (period in yearlyPeriods) {
                            if (period.isInProgress) continue
                            val candidate = playbackStatsRepository.loadWrappedTeaser(period, songs)
                            if (candidate.isReady) {
                                readyYearly = candidate
                                break
                            }
                        }
                    }
                    val teaser = readyMonthly
                        ?: readyYearly
                        ?: playbackStatsRepository.loadWrappedTeaser(
                            monthlyPeriods.firstOrNull() ?: WrappedPeriod.monthly(java.time.YearMonth.now()),
                            songs
                        )
                    teaser to badge
                }
            }.onSuccess { (teaser, badge) ->
                _wrappedTeaser.value = teaser
                _wrappedEditionBadge.value = badge
            }.onFailure { throwable ->
                Timber.d(throwable, "Failed to load PixelWrapped teaser")
            }
        }
    }

    fun onRangeSelected(range: StatsTimeRange) {
        if (range == _uiState.value.selectedRange && !_uiState.value.isLoading) {
            return
        }
        val cached = summaryCache[range]
        if (cached != null) {
            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    isRefreshing = false,
                    summary = cached,
                    selectedRange = range
                )
            }
            if (range == StatsTimeRange.WEEK) {
                _weeklyOverview.value = cached
            }
            return
        }
        refreshRange(
            range = range,
            showLoading = _uiState.value.summary == null,
            updateWeeklyOverview = range == StatsTimeRange.WEEK
        )
    }

    fun refreshWeeklyOverview() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val songs = loadSongs()
                    playbackStatsRepository.loadSummary(StatsTimeRange.WEEK, songs)
                }
            }.onSuccess { summary ->
                _weeklyOverview.value = summary
            }.onFailure { throwable ->
                Timber.e(throwable, "Failed to load weekly stats overview")
                _weeklyOverview.value = null
            }
        }
    }

    fun refreshHomeOverview() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val songs = loadSongs()
                    for (range in HomeOverviewRanges) {
                        val summary = playbackStatsRepository.loadSummary(range, songs)
                        if (summary.hasListeningActivity()) {
                            return@withContext summary
                        }
                    }
                    null
                }
            }.onSuccess { summary ->
                _homeOverview.value = summary
            }.onFailure { throwable ->
                Timber.e(throwable, "Failed to load home stats overview")
                _homeOverview.value = null
            }
        }
    }

    private fun refreshRange(
        range: StatsTimeRange,
        showLoading: Boolean = true,
        updateWeeklyOverview: Boolean = false
    ) {
        viewModelScope.launch {
            if (showLoading) {
                _uiState.update { it.copy(isLoading = true, isRefreshing = false, selectedRange = range) }
            } else {
                _uiState.update { it.copy(isRefreshing = true, selectedRange = range) }
            }
            val summary = runCatching {
                withContext(Dispatchers.IO) {
                    val songs = loadSongs()
                    playbackStatsRepository.loadSummary(range, songs)
                }
            }
            summary.getOrNull()?.let { loaded ->
                summaryCache[range] = loaded
                if (updateWeeklyOverview) {
                    _weeklyOverview.value = loaded
                }
                if (loaded.totalPlayCount > 0 &&
                    (loaded.topGenres.isEmpty() || loaded.topAlbums.isEmpty() || loaded.topArtists.any { it.artistArtUri.isNullOrBlank() })
                ) {
                    triggerMetadataEnrichmentIfNeeded()
                }
            }
            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    isRefreshing = false,
                    summary = summary.getOrNull(),
                    selectedRange = range
                )
            }
            summary.exceptionOrNull()?.let { Timber.e(it, "Failed to load stats for range %s", range) }
        }
    }

    private fun triggerMetadataEnrichmentIfNeeded() {
        if (!metadataEnrichmentInFlight.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val songs = loadSongs()
                val enriched = playbackStatsRepository.enrichMissingStatsMetadata(songs = songs)
                if (enriched) {
                    summaryCache.clear()
                    val activeRange = _uiState.value.selectedRange
                    val refreshed = playbackStatsRepository.loadSummary(activeRange, songs)
                    summaryCache[activeRange] = refreshed
                    if (activeRange == StatsTimeRange.WEEK) {
                        _weeklyOverview.value = refreshed
                    }
                    _uiState.update { current ->
                        if (current.selectedRange == activeRange) {
                            current.copy(summary = refreshed, isLoading = false, isRefreshing = false)
                        } else {
                            current
                        }
                    }
                }
            } catch (t: Throwable) {
                Timber.d(t, "Background stats metadata enrichment failed")
            } finally {
                metadataEnrichmentInFlight.set(false)
            }
        }
    }

    private fun observeStatsRefreshFlow() {
        viewModelScope.launch {
            playbackStatsRepository.refreshFlow
                .drop(1)
                .collectLatest {
                    summaryCache.clear()
                    val selectedRange = _uiState.value.selectedRange
                    refreshRange(
                        range = selectedRange,
                        showLoading = false,
                        updateWeeklyOverview = selectedRange == StatsTimeRange.WEEK
                    )
                    if (selectedRange != StatsTimeRange.WEEK) {
                        refreshWeeklyOverview()
                    }
                    refreshHomeOverview()
                }
        }
    }

    fun requestStatsRefresh() {
        cachedSongs = null
        summaryCache.clear()
        playbackStatsRepository.requestRefresh()
    }

    fun forceRegenerateStats() {
        cachedSongs = null
        summaryCache.clear()
        playbackStatsRepository.requestRefresh()
    }

    fun saveTopSongsPlaylist(
        name: String,
        songIds: List<String>,
        onResult: (playlistId: String?) -> Unit
    ) {
        if (songIds.isEmpty()) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val createdId = runCatching {
                withContext(Dispatchers.IO) {
                    playlistPreferencesRepository.createPlaylist(
                        name = name,
                        songIds = songIds.distinct()
                    ).id
                }
            }.onFailure { throwable ->
                Timber.e(throwable, "Failed to create top songs playlist")
            }.getOrNull()
            onResult(createdId)
        }
    }

    private suspend fun loadSongs(): List<Song> {
        cachedSongs?.let { existing ->
            if (existing.isNotEmpty()) return existing
        }
        val songs = musicRepository.getAllSongsOnce()
        cachedSongs = songs
        return songs
    }

    private fun PlaybackStatsSummary.hasListeningActivity(): Boolean {
        return totalDurationMs > 0L ||
            totalPlayCount > 0 ||
            uniqueSongs > 0 ||
            activeDays > 0 ||
            totalSessions > 0
    }

    private companion object {
        val HomeOverviewRanges = listOf(
            StatsTimeRange.WEEK,
            StatsTimeRange.MONTH,
            StatsTimeRange.YEAR,
            StatsTimeRange.ALL
        )
    }
}
