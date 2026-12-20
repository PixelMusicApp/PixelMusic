package com.saurav.pixelmusic.lyrics.providers.directlyrics.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class LrcRedSearchResponse(val hits: List<Hit> = emptyList()) {
    @Serializable
    data class Hit(
        val isrc: String,
        val title: String = "",
        val artist: String = "",
        val duration: Double = 0.0,
    )
}

@Serializable
internal data class LrcRedV1Response(val results: List<ResultItem> = emptyList()) {
    @Serializable
    data class ResultItem(
        val id: String = "",
        val isrc: String = "",
        @SerialName("track_name") val trackName: String = "",
        @SerialName("artist_name") val artistName: String = "",
        @SerialName("album_name") val albumName: String = "",
        val duration: Double = 0.0,
        val lyricsUrl: String = "",
        @SerialName("timing_type") val timingType: String = "",
    )
}
