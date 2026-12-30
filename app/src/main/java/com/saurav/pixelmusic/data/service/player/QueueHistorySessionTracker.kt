package com.saurav.pixelmusic.data.service.player

import android.os.SystemClock
import com.saurav.pixelmusic.data.model.QueueHistoryEntry
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.model.computeQueueHistorySignature
import com.saurav.pixelmusic.data.model.toQueueHistoryTrack
import java.util.UUID

/**
 * Tracks the user's active playback queue and produces a [QueueHistoryEntry] as soon as
 * the user qualifies by listening to it, updating that same entry in place as playback
 * progresses or the queue is populated (e.g. Quick Picks / Radio) and finalizing on end.
 */
internal class QueueHistorySessionTracker {

    private data class ActiveSession(
        val entryId: String,
        var queueName: String,
        val userSongs: MutableList<Song>,
        val userSongIds: MutableSet<String>,
        var isRadioOrStandalone: Boolean,
        var isUserBuilt: Boolean,
        var activeTrackId: String?,
        var lastUserTrackId: String?,
        var playingSinceElapsedMs: Long?,
        var currentTrackPlayedMs: Long,
        var totalListenedMs: Long,
        val listenedTrackIds: MutableSet<String>,
        var hasPersistedLiveSnapshot: Boolean = false,
    )

    private val lock = Any()
    private var session: ActiveSession? = null

    fun onNewQueueStarted(
        songs: List<Song>,
        startSong: Song,
        queueName: String,
        skipAutoQueueRefill: Boolean,
        replayEntryId: String? = null,
    ): QueueHistoryEntry? = synchronized(lock) {
        val outgoing = flushLocked()

        val deduped = ArrayList<Song>(songs.size.coerceAtMost(MAX_TRACKED_SONGS_IN_SESSION))
        val idSet = HashSet<String>()
        for (song in songs) {
            if (deduped.size >= MAX_TRACKED_SONGS_IN_SESSION) break
            if (idSet.add(song.id)) {
                deduped.add(song)
            }
        }
        if (deduped.isEmpty()) {
            session = null
            return@synchronized outgoing
        }

        val isRadioOrStandalone = replayEntryId == null && (deduped.size <= 1 || skipAutoQueueRefill)
        val resolvedStartId = if (startSong.id in idSet) startSong.id else deduped.first().id

        session = ActiveSession(
            entryId = replayEntryId ?: UUID.randomUUID().toString(),
            queueName = queueName,
            userSongs = deduped,
            userSongIds = idSet,
            isRadioOrStandalone = isRadioOrStandalone,
            isUserBuilt = false,
            activeTrackId = resolvedStartId,
            lastUserTrackId = resolvedStartId,
            playingSinceElapsedMs = SystemClock.elapsedRealtime(),
            currentTrackPlayedMs = 0L,
            totalListenedMs = 0L,
            listenedTrackIds = LinkedHashSet(),
            hasPersistedLiveSnapshot = replayEntryId != null,
        )
        outgoing
    }

    /**
     * Populates the full queue into the active session when a radio/Quick Picks queue finishes
     * loading asynchronously after playback started with a single seed track.
     */
    fun onQueuePopulated(
        fullQueue: List<Song>,
        queueName: String? = null,
    ): QueueHistoryEntry? = synchronized(lock) {
        val active = session ?: return@synchronized null
        if (fullQueue.isEmpty()) return@synchronized null

        for (song in fullQueue) {
            if (active.userSongs.size >= MAX_TRACKED_SONGS_IN_SESSION) break
            if (active.userSongIds.add(song.id)) {
                active.userSongs.add(song)
            }
        }
        if (!queueName.isNullOrBlank()) {
            val trimmed = queueName.trim()
            if (!trimmed.equals("None", ignoreCase = true) &&
                !trimmed.equals("Current Context", ignoreCase = true)
            ) {
                active.queueName = trimmed
            }
        }
        snapshotIfQualifiedLocked(active)
    }

    fun onIsPlayingChanged(isPlaying: Boolean): QueueHistoryEntry? = synchronized(lock) {
        val active = session ?: return@synchronized null
        val now = SystemClock.elapsedRealtime()
        if (isPlaying) {
            if (active.playingSinceElapsedMs == null) {
                active.playingSinceElapsedMs = now
            }
            null
        } else {
            accumulateElapsedLocked(active, now)
            active.playingSinceElapsedMs = null
            snapshotIfQualifiedLocked(active)
        }
    }

    fun onTrackTransition(newTrackId: String?, isPlaying: Boolean): QueueHistoryEntry? = synchronized(lock) {
        val active = session ?: return@synchronized null
        val now = SystemClock.elapsedRealtime()
        accumulateElapsedLocked(active, now)
        active.currentTrackPlayedMs = 0L
        active.activeTrackId = newTrackId
        if (newTrackId != null && (newTrackId in active.userSongIds || active.isRadioOrStandalone)) {
            active.lastUserTrackId = newTrackId
        }
        active.playingSinceElapsedMs = if (isPlaying) now else null
        snapshotIfQualifiedLocked(active)
    }

    fun onResolvedTrackPlaying(song: Song): QueueHistoryEntry? = synchronized(lock) {
        val active = session ?: return@synchronized null
        if (active.isRadioOrStandalone) {
            if (active.userSongs.size < MAX_TRACKED_SONGS_IN_SESSION && active.userSongIds.add(song.id)) {
                active.userSongs.add(song)
            }
            if (active.activeTrackId == song.id) {
                active.lastUserTrackId = song.id
            }
        }
        if (active.hasPersistedLiveSnapshot) snapshotIfQualifiedLocked(active) else null
    }

    fun onUserAddedSongs(
        songs: List<Song>,
        insertNext: Boolean,
        currentSong: Song?,
    ): QueueHistoryEntry? = synchronized(lock) {
        if (songs.isEmpty()) return@synchronized null
        val active = session ?: run {
            val seed = currentSong ?: songs.first()
            ActiveSession(
                entryId = UUID.randomUUID().toString(),
                queueName = "Custom Queue",
                userSongs = mutableListOf(seed),
                userSongIds = mutableSetOf(seed.id),
                isRadioOrStandalone = false,
                isUserBuilt = true,
                activeTrackId = seed.id,
                lastUserTrackId = seed.id,
                playingSinceElapsedMs = SystemClock.elapsedRealtime(),
                currentTrackPlayedMs = 0L,
                totalListenedMs = 0L,
                listenedTrackIds = LinkedHashSet(),
            ).also { session = it }
        }

        val currentIdx = active.lastUserTrackId?.let { id ->
            active.userSongs.indexOfFirst { it.id == id }
        } ?: -1
        var insertAt = if (insertNext && currentIdx >= 0) {
            (currentIdx + 1).coerceAtMost(active.userSongs.size)
        } else {
            active.userSongs.size
        }

        for (song in songs) {
            if (active.userSongs.size >= MAX_TRACKED_SONGS_IN_SESSION) break
            if (active.userSongIds.add(song.id)) {
                active.userSongs.add(insertAt, song)
                insertAt++
            }
        }
        active.isUserBuilt = true
        val trimmed = active.queueName.trim()
        if (trimmed.isEmpty() ||
            trimmed.equals("None", ignoreCase = true) ||
            trimmed.equals("Current Context", ignoreCase = true)
        ) {
            active.queueName = "Custom Queue"
        }
        if (active.hasPersistedLiveSnapshot) snapshotIfQualifiedLocked(active) else null
    }

    fun onUserRemovedSong(songId: String): QueueHistoryEntry? = synchronized(lock) {
        val active = session ?: return@synchronized null
        if (active.userSongIds.remove(songId)) {
            active.userSongs.removeAll { it.id == songId }
            if (active.lastUserTrackId == songId) {
                active.lastUserTrackId = active.userSongs.firstOrNull()?.id
            }
        }
        if (active.hasPersistedLiveSnapshot) snapshotIfQualifiedLocked(active) else null
    }

    /**
     * Returns how many milliseconds of active playback remain before this session qualifies
     * for its first live snapshot, or null if there is no active session or it already persisted.
     */
    fun remainingMsToFirstSnapshot(): Long? = synchronized(lock) {
        val active = session ?: return@synchronized null
        if (active.hasPersistedLiveSnapshot) return@synchronized null
        val now = SystemClock.elapsedRealtime()
        if (active.playingSinceElapsedMs != null) {
            accumulateElapsedLocked(active, now)
        }
        (MIN_TOTAL_LISTEN_MS - active.totalListenedMs).coerceAtLeast(0L)
    }

    /**
     * Produces a live [QueueHistoryEntry] without ending the current session if it qualifies.
     */
    fun snapshotIfQualified(): QueueHistoryEntry? = synchronized(lock) {
        val active = session ?: return@synchronized null
        val now = SystemClock.elapsedRealtime()
        if (active.playingSinceElapsedMs != null) {
            accumulateElapsedLocked(active, now)
        }
        snapshotIfQualifiedLocked(active)
    }

    fun onQueueFinished(): QueueHistoryEntry? = synchronized(lock) {
        val entry = flushLocked()
        session = null
        entry
    }

    fun onQueueClearedExceptCurrent(): QueueHistoryEntry? = synchronized(lock) {
        val entry = flushLocked()
        session = null
        entry
    }

    fun flushIfQualified(): QueueHistoryEntry? = synchronized(lock) {
        val entry = flushLocked()
        session = null
        entry
    }

    private fun accumulateElapsedLocked(active: ActiveSession, nowMs: Long) {
        val started = active.playingSinceElapsedMs ?: return
        val delta = (nowMs - started).coerceIn(0L, MAX_SINGLE_TICK_MS)
        if (delta <= 0L) return
        val trackId = active.activeTrackId
        if (trackId != null && (trackId in active.userSongIds || active.isRadioOrStandalone)) {
            active.currentTrackPlayedMs += delta
            active.totalListenedMs += delta
            if (active.currentTrackPlayedMs >= MIN_TRACK_LISTEN_MS) {
                active.listenedTrackIds.add(trackId)
            }
        }
        active.playingSinceElapsedMs = nowMs
    }

    private fun flushLocked(): QueueHistoryEntry? {
        val active = session ?: return null
        val now = SystemClock.elapsedRealtime()
        if (active.playingSinceElapsedMs != null) {
            accumulateElapsedLocked(active, now)
            active.playingSinceElapsedMs = null
        }
        return snapshotIfQualifiedLocked(active)
    }

    private fun snapshotIfQualifiedLocked(active: ActiveSession): QueueHistoryEntry? {
        if (active.userSongs.isEmpty()) return null
        if (!active.isRadioOrStandalone && active.userSongs.size < MIN_QUEUE_SIZE) return null

        val qualifiedByTime = active.totalListenedMs >= MIN_TOTAL_LISTEN_MS
        val qualifiedByTracks = active.listenedTrackIds.size >= MIN_DISTINCT_TRACKS ||
            (active.userSongs.size == 2 && active.listenedTrackIds.size >= 2)
        if (!active.hasPersistedLiveSnapshot && !qualifiedByTime && !qualifiedByTracks) return null

        active.hasPersistedLiveSnapshot = true
        val resolvedTitle = resolveDisplayTitle(active)
        val rawStartId = active.lastUserTrackId?.takeIf { it in active.userSongIds }
            ?: active.userSongs.first().id
        val savedSongs = sliceFocusedQueue(active, rawStartId)
        val startId = rawStartId.takeIf { id -> savedSongs.any { it.id == id } }
            ?: savedSongs.first().id
        val signature = computeQueueHistorySignature(
            title = resolvedTitle,
            trackIds = savedSongs.map { it.id },
        )

        return QueueHistoryEntry(
            id = active.entryId,
            title = resolvedTitle,
            signature = signature,
            tracks = savedSongs.map { it.toQueueHistoryTrack() },
            startTrackId = startId,
            savedAtEpochMs = System.currentTimeMillis(),
        )
    }

    /**
     * Preserves the full queue up to [MAX_TRACKS_PER_SAVED_QUEUE] tracks; only slices a
     * focused window for very large queues (e.g. 100+ track library dumps).
     */
    private fun sliceFocusedQueue(active: ActiveSession, anchorTrackId: String): List<Song> {
        val all = active.userSongs
        if (all.size <= MAX_TRACKS_PER_SAVED_QUEUE) return all.toList()

        val anchorIdx = all.indexOfFirst { it.id == anchorTrackId }.coerceAtLeast(0)
        val firstListenedIdx = all.indexOfFirst { it.id in active.listenedTrackIds }
        val preferredStart = if (firstListenedIdx in 0..anchorIdx && (anchorIdx - firstListenedIdx) < MAX_TRACKS_PER_SAVED_QUEUE) {
            firstListenedIdx
        } else {
            (anchorIdx - 4).coerceAtLeast(0)
        }
        val maxStart = (all.size - MAX_TRACKS_PER_SAVED_QUEUE).coerceAtLeast(0)
        val startIdx = preferredStart.coerceIn(0, maxStart)
        val endIdx = (startIdx + MAX_TRACKS_PER_SAVED_QUEUE).coerceAtMost(all.size)
        return all.subList(startIdx, endIdx).toList()
    }

    private fun resolveDisplayTitle(active: ActiveSession): String {
        val trimmed = active.queueName.trim()
        if (trimmed.isNotEmpty() &&
            !trimmed.equals("None", ignoreCase = true) &&
            !trimmed.equals("Current Context", ignoreCase = true)
        ) {
            return trimmed
        }
        if (active.isUserBuilt) return "Custom Queue"
        val firstSong = active.userSongs.firstOrNull()
        val firstAlbum = firstSong?.album?.trim().orEmpty()
        if (firstAlbum.isNotEmpty()) return firstAlbum
        return firstSong?.title?.takeIf { it.isNotBlank() } ?: "Saved Queue"
    }

    private companion object {
        const val MAX_TRACKED_SONGS_IN_SESSION = 1000
        const val MAX_TRACKS_PER_SAVED_QUEUE = 100
        const val MIN_QUEUE_SIZE = 2
        const val MIN_TRACK_LISTEN_MS = 10_000L
        const val MIN_TOTAL_LISTEN_MS = 30_000L
        const val MIN_DISTINCT_TRACKS = 2
        const val MAX_SINGLE_TICK_MS = 30 * 60_000L
    }
}
