package com.saurav.pixelmusic.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

const val MAX_QUEUE_HISTORY_ENTRIES = 12

@Immutable
@Serializable
data class QueueHistoryTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val albumArtUriString: String? = null,
    val duration: Long = 0L,
    val contentUriString: String = "",
    val path: String = "",
    val youtubeId: String? = null,
    val albumId: Long = -1L,
    val artistId: Long = -1L,
    val mimeType: String? = null,
    val bitrate: Int? = null,
    val sampleRate: Int? = null,
    val albumBrowseId: String? = null,
) {
    fun toSong(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        path = path,
        contentUriString = contentUriString,
        albumArtUriString = albumArtUriString,
        duration = duration,
        mimeType = mimeType,
        bitrate = bitrate,
        sampleRate = sampleRate,
        youtubeId = youtubeId,
        albumBrowseId = albumBrowseId,
    )
}

fun Song.toQueueHistoryTrack(): QueueHistoryTrack = QueueHistoryTrack(
    id = id,
    title = title,
    artist = displayArtist.ifBlank { artist },
    album = album,
    albumArtUriString = albumArtUriString,
    duration = duration,
    contentUriString = contentUriString,
    path = path,
    youtubeId = youtubeId,
    albumId = albumId,
    artistId = artistId,
    mimeType = mimeType,
    bitrate = bitrate,
    sampleRate = sampleRate,
    albumBrowseId = albumBrowseId,
)

@Immutable
@Serializable
data class QueueHistoryEntry(
    val id: String,
    val title: String,
    val signature: String,
    val tracks: List<QueueHistoryTrack>,
    val startTrackId: String,
    val savedAtEpochMs: Long,
) {
    val startTrack: QueueHistoryTrack?
        get() = tracks.firstOrNull { it.id == startTrackId } ?: tracks.firstOrNull()

    fun previewArtworks(maxCount: Int = 3): List<String?> {
        val ordered = buildList {
            startTrack?.let { add(it) }
            tracks.forEach { track ->
                if (track.id != startTrack?.id) add(track)
            }
        }
        return ordered.take(maxCount).map { it.albumArtUriString }
    }
}

fun computeQueueHistorySignature(title: String, trackIds: List<String>): String {
    val normalizedTitle = title.trim().lowercase()
    val canonicalIds = trackIds.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .sorted()
        .take(40)
        .joinToString("|")
    val idHash = canonicalIds.hashCode().toUInt().toString(16)
    return if (normalizedTitle.isNotEmpty() &&
        normalizedTitle != "none" &&
        normalizedTitle != "current context" &&
        normalizedTitle != "custom queue"
    ) {
        "$normalizedTitle#$idHash"
    } else {
        "tracks#$idHash"
    }
}
