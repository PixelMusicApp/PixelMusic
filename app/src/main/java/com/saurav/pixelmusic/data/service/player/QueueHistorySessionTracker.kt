package com.saurav.pixelmusic.data.service.player

import android.os.SystemClock
import com.saurav.pixelmusic.data.model.QueueHistoryEntry
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.model.computeQueueHistorySignature
import com.saurav.pixelmusic.data.model.toQueueHistoryTrack
import java.util.UUID

/**
 * Tracks the user's active playback queue and produces a [QueueHistoryEntry] when it
 * finishes or gets replaced after the user actually listened to it for a while.
 *
 * - For multi-track queues (albums, playlists, Daily Mix, Your Mix, library, custom queues):
 *   only user-owned tracks are saved — autoplay/refill tracks appended at the tail are excluded.
 * - For standalone / radio sessions (Search, Explore, Quick Picks, Home Shuffle/Radio):
 *   tracks actually played during the session are recorded, using the same listening threshold.
 */
internal class QueueHistorySessionTracker {

    private data class ActiveSession(
        val existingEntryId: String?,
        var queueName: String,
        val userSongs: MutableList<Song>,
        val userSongIds: MutableSet<String>,
        val isRadioOrStandalone: Boolean,
        var isUserBuilt: Boolean,
        var activeTrackId: String?,
        var lastUserTrackId: String?,
        var playingSinceElapsedMs: Long?,
        var currentTrackPlayedMs: Long,
        var totalListenedMs: Long,
        val listenedTrackIds: MutableSet<String>,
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
            existingEntryId = replayEntryId,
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
        )
        outgoing
    }

    fun onIsPlayingChanged(isPlaying: Boolean) = synchronized(lock) {
        val active = session ?: return@synchronized
        val now = SystemClock.elapsedRealtime()
        if (isPlaying) {
            if (active.playingSinceElapsedMs == null) {
                active.playingSinceElapsedMs = now
            }
        } else {
            accumulateElapsedLocked(active, now)
            active.playingSinceElapsedMs = null
        }
    }

    fun onTrackTransition(newTrackId: String?, isPlaying: Boolean) = synchronized(lock) {
        val active = session ?: return@synchronized
        val now = SystemClock.elapsedRealtime()
        accumulateElapsedLocked(active, now)
        active.currentTrackPlayedMs = 0L
        active.activeTrackId = newTrackId
        if (newTrackId != null && (newTrackId in active.userSongIds || active.isRadioOrStandalone)) {
            active.lastUserTrackId = newTrackId
        }
        active.playingSinceElapsedMs = if (isPlaying) now else null
    }

    fun onResolvedTrackPlaying(song: Song) = synchronized(lock) {
        val active = session ?: return@synchronized
        if (!active.isRadioOrStandalone) return@synchronized
        if (active.userSongs.size < MAX_TRACKED_SONGS_IN_SESSION && active.userSongIds.add(song.id)) {
            active.userSongs.add(song)
        }
        if (active.activeTrackId == song.id) {
            active.lastUserTrackId = song.id
        }
    }

    fun onUserAddedSongs(
        songs: List<Song>,
        insertNext: Boolean,
        currentSong: Song?,
    ) = synchronized(lock) {
        if (songs.isEmpty()) return@synchronized
        val active = session ?: run {
            val seed = currentSong ?: songs.first()
            ActiveSession(
                existingEntryId = null,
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
    }

    fun onUserRemovedSong(songId: String) = synchronized(lock) {
        val active = session ?: return@synchronized
        if (active.userSongIds.remove(songId)) {
            active.userSongs.removeAll { it.id == songId }
            if (active.lastUserTrackId == songId) {
                active.lastUserTrackId = active.userSongs.firstOrNull()?.id
            }
        }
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

        if (active.userSongs.isEmpty()) return null
        if (!active.isRadioOrStandalone && active.userSongs.size < MIN_QUEUE_SIZE) return null

        val qualifiedByTime = active.totalListenedMs >= MIN_TOTAL_LISTEN_MS
        val qualifiedByTracks = active.listenedTrackIds.size >= MIN_DISTINCT_TRACKS ||
            (active.userSongs.size == 2 && active.listenedTrackIds.size >= 2)
        if (!qualifiedByTime && !qualifiedByTracks) return null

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
            id = active.existingEntryId ?: UUID.randomUUID().toString(),
            title = resolvedTitle,
            signature = signature,
            tracks = savedSongs.map { it.toQueueHistoryTrack() },
            startTrackId = startId,
            savedAtEpochMs = System.currentTimeMillis(),
        )
    }

    /**
     * Keeps a focused window of at most [MAX_TRACKS_PER_SAVED_QUEUE] tracks centered around
     * the songs the user actually listened to and the active track, instead of saving an entire
     * 100+ track artist discography or library list.
     */
    private fun sliceFocusedQueue(active: ActiveSession, anchorTrackId: String): List<Song> {
        val all = active.userSongs
        if (all.size <= MAX_TRACKS_PER_SAVED_QUEUE) return all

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
        return all.subList(startIdx, endIdx)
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
        const val MAX_TRACKS_PER_SAVED_QUEUE = 30
        const val MIN_QUEUE_SIZE = 2
        const val MIN_TRACK_LISTEN_MS = 10_000L
        const val MIN_TOTAL_LISTEN_MS = 120_000L
        const val MIN_DISTINCT_TRACKS = 3
        const val MAX_SINGLE_TICK_MS = 30 * 60_000L
    }
}
