package com.saurav.pixelmusic.lyrics.providers.directlyrics

import com.saurav.pixelmusic.lyrics.providers.directlyrics.models.LrcRedSearchResponse
import com.saurav.pixelmusic.lyrics.providers.directlyrics.models.LrcRedV1Response
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlin.math.roundToInt

/**
 * Fetches Apple Music TTML lyrics from lrc.red (which also backs BiniLyrics / lyrics-api.binimum.org).
 * Queries `/api/v1` first (preferring `timing_type == "word"` recording matches) and falls back to `/search.json`.
 */
object LrcRed {

    suspend fun getTtml(title: String, artist: String, duration: Int): Result<String> = runCatching {
        val v1Url = findTrackV1(title, artist, duration)
        if (!v1Url.isNullOrBlank()) {
            return@runCatching lyricsHttp.get(v1Url).bodyAsText()
        }
        val isrc = findTrackLegacy(title, artist, duration)
            ?: throw IllegalStateException("No matching lrc.red track")
        lyricsHttp.get("$BaseUrl/s/$isrc.ttml").bodyAsText()
    }

    private suspend fun findTrackV1(title: String, artist: String, duration: Int): String? {
        val items = runCatching {
            lyricsHttp.get("$BaseUrl/api/v1") {
                parameter("track", title)
                if (artist.isNotBlank()) parameter("artist", artist)
            }.body<LrcRedV1Response>().results
        }.getOrDefault(emptyList())
        if (items.isEmpty()) return null

        val wordCandidates = items
            .filter { it.timingType.equals("word", ignoreCase = true) }
            .map { it.toCandidate() }
        val otherCandidates = items
            .filterNot { it.timingType.equals("word", ignoreCase = true) }
            .map { it.toCandidate() }

        return wordCandidates.bestMatch(title, artist, duration)
            ?: otherCandidates.bestMatch(title, artist, duration)
    }

    private fun LrcRedV1Response.ResultItem.toCandidate(): TrackCandidate<String> {
        val url = lyricsUrl.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: isrc.takeIf { it.isNotBlank() }?.let { "$BaseUrl/s/$it.ttml" }
            ?: ""
        return TrackCandidate(
            titles = listOf(trackName),
            artists = listOf(artistName),
            durationSec = duration.roundToInt(),
            ref = url,
        )
    }

    private suspend fun findTrackLegacy(title: String, artist: String, duration: Int): String? =
        search("$title $artist").bestMatch(title, artist, duration)
            ?: search(title).bestMatch(title, artist, duration)

    private suspend fun search(query: String): List<TrackCandidate<String>> =
        lyricsHttp.get("$BaseUrl/search.json") {
            parameter("q", query)
        }.body<LrcRedSearchResponse>().hits.map { hit ->
            TrackCandidate(
                titles = listOf(hit.title),
                artists = listOf(hit.artist),
                durationSec = hit.duration.roundToInt(),
                ref = hit.isrc,
            )
        }

    const val BaseUrl = "https://lrc.red"
}
