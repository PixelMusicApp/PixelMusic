package com.saurav.pixelmusic.data.backup.module

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.saurav.pixelmusic.data.backup.model.BackupSection
import com.saurav.pixelmusic.data.backup.model.PlaybackHistoryBackupEntry
import com.saurav.pixelmusic.data.stats.PlaybackStatsRepository
import com.saurav.pixelmusic.data.stats.StatsMetadataEnricher
import com.saurav.pixelmusic.di.BackupGson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackHistoryModuleHandler @Inject constructor(
    private val playbackStatsRepository: PlaybackStatsRepository,
    private val statsMetadataEnricher: StatsMetadataEnricher,
    @BackupGson private val gson: Gson
) : BackupModuleHandler {

    override val section = BackupSection.PLAYBACK_HISTORY

    override suspend fun export(): String = withContext(Dispatchers.IO) {
        val metadataSnapshot = statsMetadataEnricher.getCachedSnapshot()
        val entries = playbackStatsRepository.exportEventsForBackup().map { event ->
            val primaryArtist = event.artist
                ?.split(",", "&", "feat.", "ft.", "·", ";")
                ?.firstOrNull()
                ?.trim()
            val cachedMeta = metadataSnapshot.findTrack(event.songId, event.title, primaryArtist)
            PlaybackHistoryBackupEntry(
                songId = event.songId,
                timestamp = event.timestamp,
                durationMs = event.durationMs,
                startTimestamp = event.startTimestamp,
                endTimestamp = event.endTimestamp,
                title = event.title,
                artist = event.artist,
                thumbnail = event.thumbnail,
                genre = event.genre?.takeIf { it.isNotBlank() } ?: cachedMeta?.genre,
                album = event.album?.takeIf { it.isNotBlank() } ?: cachedMeta?.album
            )
        }
        gson.toJson(entries)
    }

    override suspend fun countEntries(): Int = withContext(Dispatchers.IO) {
        playbackStatsRepository.exportEventsForBackup().size
    }

    override suspend fun snapshot(): String = export()

    override suspend fun restore(payload: String) = restoreInternal(payload, clearExisting = false)

    override suspend fun rollback(snapshot: String) = restoreInternal(snapshot, clearExisting = true)

    private suspend fun restoreInternal(payload: String, clearExisting: Boolean) = withContext(Dispatchers.IO) {
        val type = TypeToken.getParameterized(List::class.java, PlaybackHistoryBackupEntry::class.java).type
        val entries: List<PlaybackHistoryBackupEntry> = gson.fromJson(payload, type)
        val restoredEvents = entries.map { entry ->
            PlaybackStatsRepository.PlaybackEvent(
                songId = entry.songId,
                timestamp = entry.timestamp,
                durationMs = entry.durationMs,
                startTimestamp = entry.startTimestamp,
                endTimestamp = entry.endTimestamp,
                title = entry.title,
                artist = entry.artist,
                thumbnail = entry.thumbnail,
                genre = entry.genre,
                album = entry.album
            )
        }
        playbackStatsRepository.importEventsFromBackup(
            events = restoredEvents,
            clearExisting = clearExisting
        )
        statsMetadataEnricher.seedFromBackupEvents(restoredEvents)
    }
}
