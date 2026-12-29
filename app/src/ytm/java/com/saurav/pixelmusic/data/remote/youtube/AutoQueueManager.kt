package com.saurav.pixelmusic.data.remote.youtube

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.saurav.pixelmusic.data.database.AlbumEntity
import com.saurav.pixelmusic.data.database.ArtistEntity
import com.saurav.pixelmusic.data.database.MusicDao
import com.saurav.pixelmusic.data.database.RelatedSongMap
import com.saurav.pixelmusic.data.database.SongArtistCrossRef
import com.saurav.pixelmusic.data.database.SongEntity
import com.saurav.pixelmusic.data.database.SourceType
import com.saurav.pixelmusic.data.database.toSong
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.remote.youtube.UmihiHelper.printd
import com.saurav.pixelmusic.data.remote.youtube.UmihiHelper.printe
import com.saurav.pixelmusic.utils.MediaItemBuilder
import com.saurav.pixelmusic.utils.MusicCuratorFilter
import com.saurav.pixelmusic.utils.QueueUtils
import com.saurav.pixelmusic.utils.asAutoplayQueueItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import saurav.shru.pixelmusic.innertube.YouTube
import saurav.shru.pixelmusic.innertube.models.SongItem
import saurav.shru.pixelmusic.innertube.models.WatchEndpoint
import saurav.shru.pixelmusic.innertube.models.filterExplicit
import saurav.shru.pixelmusic.innertube.models.filterOutPodcasts
import saurav.shru.pixelmusic.innertube.models.filterVideo
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.absoluteValue

/**
 * PixelMusic AutoQueueManager — Runway & Tail-Seeding Radio Engine
 *
 * Strategy:
 * - Maintains a shuffle-aware runway of > 5 upcoming songs (`QUEUE_RUNWAY_SIZE = 5`).
 * - Uses a generation counter (`queueGeneration`) so stale async loads from a previous
 *   queue never pollute a newly started queue.
 * - Autoplay gating: refills when `autoQueueEnabled` is on OR when in explicit song-radio
 *   mode (`isSongRadioMode`). Never refills while repeat mode != REPEAT_MODE_OFF.
 *   Enabling Repeat-All or disabling autoplay immediately removes upcoming autoplay items.
 * - Online radio ladder: active continuation (up to 3 consecutive failures before abandoning)
 *   -> tail-seeding forward from the latest unseeded online song (`usedSeeds` / `failedSeeds`)
 *   -> RDAMVM station <-> bare videoId automix -> `relatedEndpoint` -> seed artist tracks.
 *   Never dumps unrelated random local library songs into an online radio queue.
 * - Local-only fallback: used only when the timeline has no online tracks or device is offline.
 * - Tags appended items as autoplay (`asAutoplayQueueItem()`), deduplicates against the full
 *   timeline (ID + normalized title/artist), retries with exponential backoff, and resumes
 *   playback automatically if the player had already reached STATE_ENDED.
 */
object AutoQueueManager {

    private const val QUEUE_RUNWAY_SIZE = 5
    private const val MAX_RUNWAY_ATTEMPTS = 3
    private const val MAX_RUNWAY_RETRIES = 5
    private const val RUNWAY_RETRY_BASE_MS = 5_000L
    private const val MAX_PAGE_RETRIES = 2
    private const val PAGE_RETRY_DELAY_MS = 750L
    private const val MAX_FAILED_PAGE_LOADS = 3
    private const val MAX_AUTO_QUEUE_DURATION_MS = 9 * 60 * 1000L
    private const val MAX_AUTO_QUEUE_DURATION_SEC = 9 * 60
    private const val LOCAL_BATCH_SIZE = 20

    private val queueGeneration = AtomicInteger(0)
    private val fetchJobLock = Any()
    private val refillMutex = Mutex()

    @Volatile
    private var fetchJob: Job? = null

    @Volatile
    private var retryJob: Job? = null

    @Volatile
    private var runwayRetries = 0

    @Volatile
    private var isSongRadioMode: Boolean = false

    @Volatile
    var isPaused: Boolean = false

    private var continuationToken: String? = null
    private var currentWatchEndpoint: WatchEndpoint? = null
    private var failedPageLoads = 0

    private val usedSeeds = HashSet<String>()
    private val failedSeeds = HashSet<String>()
    private val localToYoutubeIdMap = mutableMapOf<String, String>()
    private val notInterestedSongIds = mutableSetOf<String>()

    private var scope: CoroutineScope? = null
    private var contextRef: Context? = null
    private var datastoreRepository: DatastoreRepository? = null
    private var playerRef: Player? = null
    private var musicDaoRef: MusicDao? = null
    private var engagementDaoRef: com.saurav.pixelmusic.data.database.EngagementDao? = null
    private var userPreferencesRepo: com.saurav.pixelmusic.data.preferences.UserPreferencesRepository? = null
    private var minSongDurationMs: Int = 0
    private var onQueueItemsAddedCallback: (() -> Unit)? = null

    private fun isTooLongForAutoQueue(durationMs: Long): Boolean =
        durationMs > MAX_AUTO_QUEUE_DURATION_MS

    private fun isTooLongSecondsForAutoQueue(durationSec: Int?): Boolean =
        durationSec != null && durationSec > MAX_AUTO_QUEUE_DURATION_SEC

    private fun isEligibleForAutoQueue(song: Song): Boolean =
        !isTooLongForAutoQueue(song.duration) && MusicCuratorFilter.isEligibleCuratedSong(song)

    private fun isEligibleEntityForAutoQueue(entity: SongEntity): Boolean =
        !isTooLongForAutoQueue(entity.duration) && !MusicCuratorFilter.isUnwantedTrack(
            title = entity.title,
            artist = entity.artistName,
            album = entity.albumName,
            durationMs = entity.duration.takeIf { it > 0L }
        )

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            ensureQueueRunway()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_READY) {
                ensureQueueRunway()
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            if (repeatMode == Player.REPEAT_MODE_ALL) {
                cancelPendingJobs()
                val p = playerRef ?: return
                scope?.launch(Dispatchers.Main) {
                    QueueUtils.removeUpcomingAutoplayItems(p)
                }
            } else if (repeatMode == Player.REPEAT_MODE_OFF) {
                ensureQueueRunway()
            }
        }
    }

    fun attach(
        player: Player,
        context: Context,
        datastoreRepo: DatastoreRepository,
        coroutineScope: CoroutineScope,
        musicDao: MusicDao,
        engagementDao: com.saurav.pixelmusic.data.database.EngagementDao,
        userPreferencesRepository: com.saurav.pixelmusic.data.preferences.UserPreferencesRepository? = null,
        onQueueItemsAdded: (() -> Unit)? = null
    ) {
        scope = coroutineScope
        contextRef = context.applicationContext
        datastoreRepository = datastoreRepo
        playerRef = player
        musicDaoRef = musicDao
        engagementDaoRef = engagementDao
        onQueueItemsAddedCallback = onQueueItemsAdded
        userPreferencesRepo = userPreferencesRepository
        userPreferencesRepository?.let { repo ->
            coroutineScope.launch(Dispatchers.IO) {
                repo.minSongDurationFlow.collect { duration ->
                    minSongDurationMs = duration
                }
            }
            coroutineScope.launch(Dispatchers.IO) {
                repo.notInterestedSongIdsFlow.collect { notInterestedSet ->
                    synchronized(notInterestedSongIds) {
                        notInterestedSongIds.clear()
                        notInterestedSongIds.addAll(notInterestedSet)
                    }
                }
            }
        }
        player.addListener(playerListener)
        printd("PixelMusic AutoQueueManager attached")
    }

    fun updatePlayer(newPlayer: Player) {
        val oldPlayer = playerRef
        if (oldPlayer !== newPlayer) {
            oldPlayer?.removeListener(playerListener)
            playerRef = newPlayer
            newPlayer.addListener(playerListener)
            printd("PixelMusic AutoQueueManager player updated")
        }
    }

    fun detach(player: Player?) {
        player?.removeListener(playerListener)
        playerRef = null
        cancelPendingJobs()
        scope = null
        contextRef = null
        datastoreRepository = null
        musicDaoRef = null
        engagementDaoRef = null
    }

    private fun cancelPendingJobs() {
        synchronized(fetchJobLock) {
            fetchJob?.cancel()
            fetchJob = null
            retryJob?.cancel()
            retryJob = null
        }
    }

    fun setSongRadioMode(enabled: Boolean) {
        isSongRadioMode = enabled
    }

    fun reset() {
        queueGeneration.incrementAndGet()
        cancelPendingJobs()
        runwayRetries = 0
        continuationToken = null
        currentWatchEndpoint = null
        failedPageLoads = 0
        synchronized(usedSeeds) { usedSeeds.clear() }
        synchronized(failedSeeds) { failedSeeds.clear() }
    }

    fun seed(endpoint: WatchEndpoint, continuation: String?, videoId: String) {
        queueGeneration.incrementAndGet()
        cancelPendingJobs()
        runwayRetries = 0
        failedPageLoads = 0
        continuationToken = continuation
        currentWatchEndpoint = if (endpoint.playlistId.isNullOrBlank() && videoId.isNotBlank()) {
            WatchEndpoint(videoId = endpoint.videoId ?: videoId, playlistId = "RDAMVM$videoId")
        } else {
            endpoint
        }
        synchronized(usedSeeds) {
            usedSeeds.clear()
            if (videoId.isNotBlank()) usedSeeds.add(videoId)
        }
        synchronized(failedSeeds) { failedSeeds.clear() }
        ensureQueueRunway()
    }

    /**
     * Called when the user toggles Dynamic Queue / Autoplay ON or OFF.
     * Turning OFF immediately removes upcoming autoplay items.
     * Turning ON resets seeds and refills from the queue tail.
     */
    fun onAutoQueueEnabledChanged(enabled: Boolean) {
        val player = playerRef ?: return
        val currentScope = scope ?: return
        if (enabled) {
            resetSeedsOnly()
            ensureQueueRunway()
        } else {
            cancelPendingJobs()
            currentScope.launch(Dispatchers.Main) {
                QueueUtils.removeUpcomingAutoplayItems(player)
                onQueueItemsAddedCallback?.invoke()
            }
        }
    }

    fun resetAndReseedFromCurrentSong() {
        resetSeedsOnly()
        ensureQueueRunway()
    }

    private fun resetSeedsOnly() {
        queueGeneration.incrementAndGet()
        cancelPendingJobs()
        runwayRetries = 0
        failedPageLoads = 0
        continuationToken = null
        currentWatchEndpoint = null
        synchronized(usedSeeds) { usedSeeds.clear() }
        synchronized(failedSeeds) { failedSeeds.clear() }
    }

    fun registerSkip(songId: String) {
        val cleanId = extractYtId(songId) ?: songId
        val ctx = contextRef ?: return
        try {
            val sharedPrefs = ctx.getSharedPreferences("auto_queue_skips", Context.MODE_PRIVATE)
            val currentCount = sharedPrefs.getInt(cleanId + "_skip_count", 0)
            val now = System.currentTimeMillis()
            sharedPrefs.edit()
                .putLong(cleanId + "_last_skip_time", now)
                .putInt(cleanId + "_skip_count", currentCount + 1)
                .apply()
        } catch (e: Exception) {
            printe("AutoQueueManager: Error saving skip: ${e.message}")
        }
    }

    fun forceRefill(forceRefresh: Boolean) {
        if (isPaused) return
        if (forceRefresh) {
            resetSeedsOnly()
        }
        ensureQueueRunway()
    }

    private fun ensureQueueRunway() {
        if (isPaused) return
        val currentScope = scope ?: return
        val player = playerRef ?: return

        synchronized(fetchJobLock) {
            if (fetchJob?.isActive == true) return
            val generation = queueGeneration.get()
            fetchJob = currentScope.launch(Dispatchers.IO) {
                refillMutex.withLock {
                    runRunwayRefill(player, generation)
                }
            }
        }
    }

    private suspend fun runRunwayRefill(player: Player, generation: Int) {
        if (generation != queueGeneration.get()) return
        val settings = datastoreRepository?.settings?.first() ?: return
        val keepsFindingMore = settings.autoQueueEnabled || isSongRadioMode
        if (!keepsFindingMore) return

        val snapshot = withContext(Dispatchers.Main) {
            if (playerRef == null || player.mediaItemCount == 0) return@withContext null
            if (player.repeatMode != Player.REPEAT_MODE_OFF) return@withContext null
            val upcoming = QueueUtils.upcomingItemCount(player, QUEUE_RUNWAY_SIZE + 1)
            val items = List(player.mediaItemCount) { idx -> player.getMediaItemAt(idx) }
            val currentIdx = player.currentMediaItemIndex.coerceIn(0, items.lastIndex)
            TimelineSnapshot(
                upcomingCount = upcoming,
                items = items,
                currentIndex = currentIdx,
                endedWithNothingNext = player.playbackState == Player.STATE_ENDED
            )
        } ?: return

        if (snapshot.upcomingCount > QUEUE_RUNWAY_SIZE) return

        val context = contextRef ?: return
        val isOnline = runCatching {
            val entryPoint = dagger.hilt.android.EntryPointAccessors.fromApplication(
                context,
                YoutubeHelperEntryPoint::class.java
            )
            val csh = entryPoint.connectivityStateHolder()
            csh.initialize()
            csh.isOnline.value
        }.getOrDefault(true)

        val hasOnlineTrack = snapshot.items.any { extractVideoIdFromMediaItem(it) != null }

        repeat(MAX_RUNWAY_ATTEMPTS) {
            if (generation != queueGeneration.get()) return

            val freshSnapshot = withContext(Dispatchers.Main) {
                if (playerRef == null || player.mediaItemCount == 0) return@withContext null
                if (player.repeatMode != Player.REPEAT_MODE_OFF) return@withContext null
                val upcoming = QueueUtils.upcomingItemCount(player, QUEUE_RUNWAY_SIZE + 1)
                val items = List(player.mediaItemCount) { idx -> player.getMediaItemAt(idx) }
                val currentIdx = player.currentMediaItemIndex.coerceIn(0, items.lastIndex)
                TimelineSnapshot(
                    upcomingCount = upcoming,
                    items = items,
                    currentIndex = currentIdx,
                    endedWithNothingNext = player.playbackState == Player.STATE_ENDED
                )
            } ?: return

            if (freshSnapshot.upcomingCount > QUEUE_RUNWAY_SIZE) return

            val candidates = if (isOnline && hasOnlineTrack) {
                loadOnlineRadioBatch(freshSnapshot, generation)
            } else if (!hasOnlineTrack) {
                loadLocalRadioBatch(freshSnapshot)
            } else {
                emptyList()
            }

            if (generation != queueGeneration.get()) return

            if (candidates.isNotEmpty()) {
                val mediaItems = candidates.map { MediaItemBuilder.build(it).asAutoplayQueueItem() }
                val appended = withContext(Dispatchers.Main) {
                    if (generation != queueGeneration.get() || playerRef == null || player.mediaItemCount == 0) {
                        return@withContext false
                    }
                    if (player.repeatMode != Player.REPEAT_MODE_OFF) {
                        return@withContext false
                    }
                    // Final full-timeline dedupe on Main thread right before inserting
                    val existingIds = HashSet<String>(player.mediaItemCount * 2)
                    val existingKeys = HashSet<String>(player.mediaItemCount * 2)
                    for (i in 0 until player.mediaItemCount) {
                        val item = player.getMediaItemAt(i)
                        existingIds += normalizeSongId(item.mediaId)
                        extractVideoIdFromMediaItem(item)?.let { existingIds += it }
                        normalizedTitleArtistKey(
                            item.mediaMetadata.title?.toString(),
                            item.mediaMetadata.artist?.toString()
                        )?.let { existingKeys += it }
                    }
                    val deduped = mediaItems.filter { item ->
                        val normId = normalizeSongId(item.mediaId)
                        val ytId = extractVideoIdFromMediaItem(item)
                        val key = normalizedTitleArtistKey(
                            item.mediaMetadata.title?.toString(),
                            item.mediaMetadata.artist?.toString()
                        )
                        val idFresh = normId !in existingIds && (ytId == null || ytId !in existingIds)
                        val keyFresh = key == null || key !in existingKeys
                        if (idFresh && keyFresh) {
                            existingIds += normId
                            if (ytId != null) existingIds += ytId
                            if (key != null) existingKeys += key
                            true
                        } else {
                            false
                        }
                    }
                    if (deduped.isEmpty()) return@withContext false

                    val ended = player.playbackState == Player.STATE_ENDED
                    player.addMediaItems(player.mediaItemCount, deduped)
                    onQueueItemsAddedCallback?.invoke()

                    if (ended && player.playWhenReady) {
                        val nextIdx = player.nextMediaItemIndex
                        if (nextIdx != C.INDEX_UNSET) {
                            player.seekTo(nextIdx, 0L)
                            player.prepare()
                            player.play()
                        }
                    }
                    true
                }

                if (appended) {
                    runwayRetries = 0
                    printd("PixelMusic AutoQueueManager: Appended ${candidates.size} autoplay tracks")
                    return
                }
            }
        }

        // All attempts in this trigger came back empty — schedule exponential backoff retry
        if (generation == queueGeneration.get()) {
            scheduleRunwayRetry(generation)
        }
    }

    private fun scheduleRunwayRetry(generation: Int) {
        if (runwayRetries >= MAX_RUNWAY_RETRIES) return
        val currentScope = scope ?: return
        val delayMs = RUNWAY_RETRY_BASE_MS shl runwayRetries
        runwayRetries++
        synchronized(fetchJobLock) {
            retryJob?.cancel()
            retryJob = currentScope.launch(Dispatchers.IO) {
                delay(delayMs)
                if (generation != queueGeneration.get()) return@launch
                // Re-arm seeds that previously failed due to transient network errors
                synchronized(usedSeeds) {
                    synchronized(failedSeeds) {
                        usedSeeds.removeAll(failedSeeds)
                        failedSeeds.clear()
                    }
                }
                ensureQueueRunway()
            }
        }
    }

    /**
     * Online radio loader following the proven tail-seeding + fallback ladder:
     * 1. Active continuation page (up to MAX_FAILED_PAGE_LOADS before abandoning).
     * 2. Tail-seed forward from the latest unseeded online track on the timeline:
     *    RDAMVM station -> bare videoId automix -> relatedEndpoint -> seed artist tracks.
     * Never mixes in unrelated local DB songs.
     */
    private suspend fun loadOnlineRadioBatch(
        snapshot: TimelineSnapshot,
        generation: Int
    ): List<Song> {
        val queuedIds = HashSet<String>(snapshot.items.size * 2)
        val queuedKeys = HashSet<String>(snapshot.items.size * 2)
        for (item in snapshot.items) {
            queuedIds += normalizeSongId(item.mediaId)
            extractVideoIdFromMediaItem(item)?.let { queuedIds += it }
            normalizedTitleArtistKey(
                item.mediaMetadata.title?.toString(),
                item.mediaMetadata.artist?.toString()
            )?.let { queuedKeys += it }
        }

        val activeSkips = getActiveSkippedSongIds()
        val notInterestedLocal = synchronized(notInterestedSongIds) { notInterestedSongIds.toSet() }
        val hideExplicit = runCatching { userPreferencesRepo?.hideExplicitFlow?.first() ?: false }.getOrDefault(false)
        val hideVideos = runCatching {
            val pure = userPreferencesRepo?.pureYtMusicOnlyFlow?.first() ?: false
            val hideVid = userPreferencesRepo?.hideVideoFlow?.first() ?: false
            pure || hideVid
        }.getOrDefault(false)
        val minDurationSec = minSongDurationMs / 1000

        fun filterFreshItems(rawItems: List<SongItem>): List<Song> {
            if (rawItems.isEmpty()) return emptyList()
            val noPodcasts = rawItems.filterOutPodcasts()
            val noExplicit = noPodcasts.filterExplicit(hideExplicit)
            val noVideos = noExplicit.filterVideo(hideVideos).ifEmpty { noExplicit }

            val batchIds = HashSet<String>()
            val batchKeys = HashSet<String>()
            val result = ArrayList<Song>(noVideos.size)
            for (item in noVideos) {
                val vid = item.id
                if (vid in queuedIds || vid in batchIds) continue
                if (activeSkips.any { isSameSong(it, vid) }) continue
                if (notInterestedLocal.any { isSameSong(it, vid) }) continue
                if (isTooLongSecondsForAutoQueue(item.duration)) continue
                if (minDurationSec > 0 && item.duration != null && item.duration < minDurationSec) continue

                val key = normalizedTitleArtistKey(item.title, item.artists.firstOrNull()?.name)
                if (key != null && (key in queuedKeys || key in batchKeys)) continue

                val native = item.toNativeSong()
                if (!isEligibleForAutoQueue(native)) continue

                batchIds += vid
                if (key != null) batchKeys += key
                result += native
            }
            return result
        }

        // 1. Try active continuation first if available
        val activeEp = currentWatchEndpoint
        val activeCont = continuationToken
        if (activeEp != null && !activeCont.isNullOrBlank()) {
            var pageLoaded = false
            for (attempt in 0..MAX_PAGE_RETRIES) {
                if (generation != queueGeneration.get()) return emptyList()
                val res = YouTube.next(
                    endpoint = activeEp,
                    continuation = activeCont,
                    followAutomixPreview = false
                )
                val nextResult = res.getOrNull()
                if (nextResult != null) {
                    pageLoaded = true
                    failedPageLoads = 0
                    currentWatchEndpoint = nextResult.endpoint
                    continuationToken = nextResult.continuation
                    val fresh = filterFreshItems(nextResult.items)
                    if (fresh.isNotEmpty()) {
                        saveRelatedSongsToDb(activeEp.videoId ?: fresh.first().youtubeId.orEmpty(), fresh)
                        return fresh
                    }
                    break
                }
                if (attempt < MAX_PAGE_RETRIES) delay(PAGE_RETRY_DELAY_MS * (attempt + 1))
            }
            if (!pageLoaded) {
                if (++failedPageLoads >= MAX_FAILED_PAGE_LOADS) {
                    continuationToken = null
                    failedPageLoads = 0
                }
                return emptyList()
            }
        }

        // 2. Seed a fresh radio from the latest unseeded online song scanning from the timeline tail
        var seedItem: MediaItem? = null
        var seedVideoId: String? = null
        for (i in snapshot.items.lastIndex downTo 0) {
            val candidate = snapshot.items[i]
            val vid = extractVideoIdFromMediaItem(candidate) ?: continue
            val alreadyUsed = synchronized(usedSeeds) { vid in usedSeeds }
            if (!alreadyUsed) {
                seedItem = candidate
                seedVideoId = vid
                break
            }
        }
        val seed = seedVideoId ?: return emptyList()
        synchronized(usedSeeds) { usedSeeds.add(seed) }

        // 2a. RDAMVM song radio
        val radioEp = WatchEndpoint(videoId = seed, playlistId = "RDAMVM$seed")
        var radioRes = YouTube.next(radioEp, followAutomixPreview = false).getOrNull()
        if (radioRes != null) {
            currentWatchEndpoint = radioRes.endpoint
            continuationToken = radioRes.continuation
            failedPageLoads = 0
            val fresh = filterFreshItems(radioRes.items)
            if (fresh.isNotEmpty()) {
                saveRelatedSongsToDb(seed, fresh)
                return fresh
            }
        }

        // 2b. Bare videoId (automix preview) fallback
        val bareRes = YouTube.next(WatchEndpoint(videoId = seed), followAutomixPreview = true).getOrNull()
        if (bareRes != null) {
            currentWatchEndpoint = bareRes.endpoint
            continuationToken = bareRes.continuation
            failedPageLoads = 0
            val fresh = filterFreshItems(bareRes.items)
            if (fresh.isNotEmpty()) {
                saveRelatedSongsToDb(seed, fresh)
                return fresh
            }
        }

        // 2c. Related tab fallback
        val relatedEp = radioRes?.relatedEndpoint
            ?: bareRes?.relatedEndpoint
            ?: YouTube.next(WatchEndpoint(videoId = seed), followAutomixPreview = false).getOrNull()?.relatedEndpoint
        if (relatedEp != null) {
            val relatedSongs = YouTube.related(relatedEp).getOrNull()?.songs.orEmpty()
            val fresh = filterFreshItems(relatedSongs)
            if (fresh.isNotEmpty()) {
                saveRelatedSongsToDb(seed, fresh)
                return fresh
            }
        }

        // 2d. Seed artist's online tracks fallback (when signed-out session returns thin radio)
        val artistName = seedItem?.mediaMetadata?.artist?.toString()?.trim().orEmpty()
        if (artistName.isNotBlank()) {
            val artistSongs = YouTube.search(artistName, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                ?.items?.filterIsInstance<SongItem>().orEmpty()
            val fresh = filterFreshItems(artistSongs)
            if (fresh.isNotEmpty()) {
                saveRelatedSongsToDb(seed, fresh)
                return fresh
            }
        }

        // Nothing worked for this seed; remember it so backoff retry can re-arm it later
        synchronized(failedSeeds) { failedSeeds.add(seed) }
        return emptyList()
    }

    /**
     * Local library autoplay fallback — used ONLY for offline / local-only queues.
     * Prioritizes same-artist and same-genre tracks before broader library picks.
     */
    private suspend fun loadLocalRadioBatch(snapshot: TimelineSnapshot): List<Song> {
        val dao = musicDaoRef ?: return emptyList()
        val currentItem = snapshot.items.getOrNull(snapshot.currentIndex) ?: return emptyList()
        val currentId = currentItem.mediaId
        val longId = currentId.toLongOrNull()
        val currentSong = if (longId != null) dao.getSongByIdOnce(longId) else null

        val queuedIds = snapshot.items.map { normalizeSongId(it.mediaId) }.toHashSet()
        val queuedKeys = snapshot.items.mapNotNull {
            normalizedTitleArtistKey(
                it.mediaMetadata.title?.toString(),
                it.mediaMetadata.artist?.toString()
            )
        }.toHashSet()
        val activeSkips = getActiveSkippedSongIds()
        val notInterestedLocal = synchronized(notInterestedSongIds) { notInterestedSongIds.toSet() }

        val byArtist = if (currentSong != null) {
            dao.getSongsByArtistName(currentSong.artistName, 25)
        } else {
            emptyList()
        }
        val byGenre = if (currentSong != null &&
            !currentSong.genre.isNullOrBlank() &&
            !currentSong.genre.equals("YouTube", ignoreCase = true)
        ) {
            dao.getSongsByGenre(currentSong.genre, currentSong.id, 40)
        } else {
            emptyList()
        }
        val localRelated = if (currentSong != null) {
            dao.getLocalRelatedSongs(
                songId = currentSong.id,
                artistId = currentSong.artistId,
                albumId = currentSong.albumId,
                genre = currentSong.genre,
                limit = 40
            )
        } else {
            emptyList()
        }

        val combined = (localRelated.shuffled() + byArtist.shuffled() + byGenre.shuffled())
            .distinctBy { it.id }

        val picked = ArrayList<Song>(LOCAL_BATCH_SIZE)
        for (entity in combined) {
            if (picked.size >= LOCAL_BATCH_SIZE) break
            if (!isEligibleEntityForAutoQueue(entity)) continue
            if (minSongDurationMs > 0 && entity.duration > 0L && entity.duration < minSongDurationMs) continue
            val idStr = entity.id.toString()
            if (idStr in queuedIds) continue
            if (activeSkips.any { isSameSong(it, idStr) }) continue
            if (notInterestedLocal.any { isSameSong(it, idStr) }) continue
            val key = normalizedTitleArtistKey(entity.title, entity.artistName)
            if (key != null && key in queuedKeys) continue

            queuedIds += idStr
            if (key != null) queuedKeys += key
            picked += entity.toSong()
        }
        return picked
    }

    /**
     * Builds a clean mix queue anchored on [seedSong] from [onlineRelated].
     * Preserves YouTube Music's radio order and deduplicates by ID and normalized title+artist
     * without mixing in unrelated random local library tracks.
     */
    suspend fun buildMixQueue(seedSong: Song, onlineRelated: List<Song>): List<Song> {
        val minDuration = minSongDurationMs
        val notInterestedLocal = synchronized(notInterestedSongIds) { notInterestedSongIds.toSet() }
        val filteredOnline = onlineRelated.filter { song ->
            isEligibleForAutoQueue(song) &&
                (minDuration <= 0 || song.duration <= 0L || song.duration >= minDuration) &&
                notInterestedLocal.none { isSameSong(it, song.id) }
        }
        val candidates = filteredOnline.ifEmpty { onlineRelated }
        val seenIds = HashSet<String>().apply {
            add(normalizeSongId(seedSong.id))
            seedSong.youtubeId?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        val seenKeys = HashSet<String>().apply {
            normalizedTitleArtistKey(seedSong.title, seedSong.artist)?.let { add(it) }
        }

        val result = ArrayList<Song>(candidates.size + 1)
        result += seedSong
        for (song in candidates) {
            val normId = normalizeSongId(song.id)
            val ytId = song.youtubeId?.takeIf { it.isNotBlank() }
            if (normId in seenIds || (ytId != null && ytId in seenIds)) continue
            val key = normalizedTitleArtistKey(song.title, song.artist)
            if (key != null && key in seenKeys) continue
            seenIds += normId
            if (ytId != null) seenIds += ytId
            if (key != null) seenKeys += key
            result += song
        }
        return result
    }

    private suspend fun getActiveSkippedSongIds(): Set<String> {
        val ctx = contextRef ?: return emptySet()
        val activeIds = mutableSetOf<String>()
        try {
            val sharedPrefs = ctx.getSharedPreferences("auto_queue_skips", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val fourHoursMs = 4 * 60 * 60 * 1000L
            val editor = sharedPrefs.edit()
            var modified = false

            val skippedSongs = sharedPrefs.all.keys
                .filter { it.endsWith("_last_skip_time") }
                .map { it.removeSuffix("_last_skip_time") }

            for (songId in skippedSongs) {
                val lastSkipTime = sharedPrefs.getLong(songId + "_last_skip_time", 0L)
                if (now - lastSkipTime < fourHoursMs) {
                    val skipCount = sharedPrefs.getInt(songId + "_skip_count", 0)
                    val playCount = try {
                        val dbSongId = if (songId.toLongOrNull() == null && !songId.startsWith("youtube_")) {
                            getDatabaseIdForYoutubeId(songId).toString()
                        } else {
                            songId
                        }
                        val p1 = engagementDaoRef?.getPlayCount(songId) ?: 0
                        val p2 = engagementDaoRef?.getPlayCount(dbSongId) ?: 0
                        kotlin.math.max(p1, p2)
                    } catch (_: Exception) {
                        0
                    }
                    if (!(playCount > 3 && skipCount < 2)) {
                        activeIds.add(songId)
                    }
                } else {
                    editor.remove(songId + "_last_skip_time")
                    editor.remove(songId + "_skip_count")
                    modified = true
                }
            }
            if (modified) editor.apply()
        } catch (e: Exception) {
            printe("AutoQueueManager: Error reading skips: ${e.message}")
        }
        return activeIds
    }

    private fun extractVideoIdFromMediaItem(item: MediaItem): String? {
        val extraYtId = item.mediaMetadata.extras
            ?.getString(MediaItemBuilder.EXTERNAL_EXTRA_YOUTUBE_ID)
            ?.takeIf { it.isNotBlank() }
        if (extraYtId != null) return extraYtId

        val mediaId = item.mediaId
        if (mediaId.startsWith("youtube_")) {
            return mediaId.substringAfter("youtube_").takeIf { it.isNotBlank() }
        }
        val metaUri = item.mediaMetadata.extras
            ?.getString(MediaItemBuilder.EXTERNAL_EXTRA_CONTENT_URI)
        val uri = metaUri ?: item.localConfiguration?.uri?.toString()
        if (uri?.startsWith("youtube://") == true) {
            return uri.removePrefix("youtube://").takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun normalizedTitleArtistKey(title: String?, artist: String?): String? {
        val t = title?.lowercase()?.trim().orEmpty()
        val a = artist?.lowercase()?.trim().orEmpty()
        return if (t.isNotEmpty() && a.isNotEmpty()) "$t|$a" else null
    }

    private fun normalizeSongId(id: String): String = when {
        id.startsWith("youtube_") -> id.substringAfter("youtube_")
        id.startsWith("youtube://") -> id.substringAfter("youtube://")
        else -> id
    }

    private fun extractYtId(id: String): String? {
        if (id.startsWith("youtube_")) return id.substringAfter("youtube_")
        if (id.startsWith("youtube://")) return id.substringAfter("youtube://")
        if (id.toLongOrNull() != null) return null
        return id
    }

    private fun isSameSong(id1: String, id2: String): Boolean {
        if (id1 == id2) return true
        val clean1 = normalizeSongId(id1)
        val clean2 = normalizeSongId(id2)
        if (clean1 == clean2) return true

        val long1 = clean1.toLongOrNull()
        val long2 = clean2.toLongOrNull()
        if (long1 != null && long1 < 0) {
            if (clean2.length == 11 && getDatabaseIdForYoutubeId(clean2) == long1) return true
        }
        if (long2 != null && long2 < 0) {
            if (clean1.length == 11 && getDatabaseIdForYoutubeId(clean1) == long2) return true
        }
        val (yt1, yt2) = synchronized(localToYoutubeIdMap) {
            (localToYoutubeIdMap[id1] ?: localToYoutubeIdMap[clean1]) to
                (localToYoutubeIdMap[id2] ?: localToYoutubeIdMap[clean2])
        }
        if (yt1 != null && yt2 != null && yt1 == yt2) return true
        if (clean1.length == 11 && clean1 == yt2) return true
        if (clean2.length == 11 && clean2 == yt1) return true
        return false
    }

    private suspend fun saveRelatedSongsToDb(sourceVideoId: String, relatedSongs: List<Song>) {
        val dao = musicDaoRef ?: return
        if (sourceVideoId.isBlank() || relatedSongs.isEmpty()) return
        try {
            val sourceLongId = getDatabaseIdForYoutubeId(sourceVideoId)
            val songEntities = mutableListOf<SongEntity>()
            val albumEntities = mutableListOf<AlbumEntity>()
            val artistEntities = mutableListOf<ArtistEntity>()
            val crossRefs = mutableListOf<SongArtistCrossRef>()
            val relatedMaps = mutableListOf<RelatedSongMap>()

            withContext(Dispatchers.IO) {
                relatedSongs.forEach { song ->
                    val songVideoId = song.youtubeId ?: song.id.substringAfter("youtube_")
                    val songLongId = getDatabaseIdForYoutubeId(songVideoId)
                    val artistLongId = song.artistId
                    val albumLongId = song.albumId

                    artistEntities.add(
                        ArtistEntity(
                            id = artistLongId,
                            name = song.artist,
                            trackCount = 1,
                            imageUrl = null
                        )
                    )
                    albumEntities.add(
                        AlbumEntity(
                            id = albumLongId,
                            title = song.album,
                            artistName = song.artist,
                            artistId = artistLongId,
                            albumArtUriString = upgradeThumbnailUrlToHighQuality(song.albumArtUriString),
                            songCount = 1,
                            dateAdded = System.currentTimeMillis(),
                            year = 0,
                            albumArtist = song.artist
                        )
                    )
                    songEntities.add(
                        SongEntity(
                            id = songLongId,
                            title = song.title,
                            artistName = song.artist,
                            artistId = artistLongId,
                            albumArtist = song.artist,
                            albumName = song.album,
                            albumId = albumLongId,
                            contentUriString = song.contentUriString,
                            albumArtUriString = upgradeThumbnailUrlToHighQuality(song.albumArtUriString),
                            duration = song.duration,
                            genre = song.genre,
                            filePath = "",
                            parentDirectoryPath = "/Cloud/YouTube",
                            isFavorite = false,
                            lyrics = null,
                            trackNumber = 0,
                            discNumber = null,
                            year = 0,
                            dateAdded = System.currentTimeMillis(),
                            mimeType = "audio/opus",
                            bitrate = 128,
                            sampleRate = 44100,
                            sourceType = SourceType.YOUTUBE
                        )
                    )
                    crossRefs.add(
                        SongArtistCrossRef(
                            songId = songLongId,
                            artistId = artistLongId,
                            isPrimary = true
                        )
                    )
                    relatedMaps.add(
                        RelatedSongMap(
                            songId = sourceLongId,
                            relatedSongId = songLongId
                        )
                    )
                }

                dao.insertArtists(artistEntities.distinctBy { it.id })
                dao.insertAlbums(albumEntities.distinctBy { it.id })
                dao.insertSongs(songEntities.distinctBy { it.id })
                dao.insertSongArtistCrossRefs(crossRefs.distinct())
                runCatching {
                    dao.insertRelatedSongMaps(relatedMaps.distinct())
                }
            }
        } catch (e: Exception) {
            printe("AutoQueueManager: Error saving related songs to DB: ${e.message}")
        }
    }

    private fun getDatabaseIdForYoutubeId(youtubeId: String): Long {
        val youtubeSongIdOffset = 15_000_000_000_000L
        return -(youtubeSongIdOffset + youtubeId.hashCode().toLong().absoluteValue)
    }

    private data class TimelineSnapshot(
        val upcomingCount: Int,
        val items: List<MediaItem>,
        val currentIndex: Int,
        val endedWithNothingNext: Boolean
    )
}
