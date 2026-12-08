package com.saurav.pixelmusic.data.lastfm

import com.saurav.pixelmusic.data.lastfm.models.Authentication
import com.saurav.pixelmusic.data.lastfm.models.LastFmError
import com.saurav.pixelmusic.data.lastfm.models.TokenResponse
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import com.saurav.pixelmusic.presentation.viewmodel.LastFmTrack
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest

/**
 * Last.fm Scrobble, Now Playing & Official JSON Read API client (`ws.audioscrobbler.com/2.0/`).
 */
object LastFM {
    var sessionKey: String? = null

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    private val client by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(json)
            }
            defaultRequest { url("https://ws.audioscrobbler.com/2.0/") }
            expectSuccess = false
        }
    }

    private fun Map<String, String>.apiSig(secret: String): String {
        val sorted = toSortedMap()
        val toHash = sorted.entries.joinToString("") { it.key + it.value } + secret
        val digest = MessageDigest.getInstance("MD5").digest(toHash.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun HttpRequestBuilder.lastfmParams(
        method: String,
        apiKey: String,
        secret: String,
        sessionKey: String? = null,
        extra: Map<String, String> = emptyMap(),
        format: String = "json"
    ) {
        userAgent("PixelMusic (https://github.com/Saurav-02/PixelMusic)")
        val paramsForSig = mutableMapOf(
            "method" to method,
            "api_key" to apiKey
        ).apply {
            sessionKey?.let { put("sk", it) }
            putAll(extra)
        }
        val apiSig = paramsForSig.apiSig(secret)

        setBody(FormDataContent(Parameters.build {
            paramsForSig.forEach { (k, v) -> append(k, v) }
            append("api_sig", apiSig)
            append("format", format)
        }))
    }

    private fun HttpRequestBuilder.lastfmQueryParams(
        method: String,
        apiKey: String,
        secret: String,
        extra: Map<String, String> = emptyMap(),
        format: String = "json"
    ) {
        userAgent("PixelMusic (https://github.com/Saurav-02/PixelMusic)")
        val paramsForSig = mutableMapOf(
            "method" to method,
            "api_key" to apiKey
        ).apply {
            putAll(extra)
        }
        val apiSig = paramsForSig.apiSig(secret)
        url {
            paramsForSig.forEach { (k, v) -> parameters.append(k, v) }
            parameters.append("api_sig", apiSig)
            parameters.append("format", format)
        }
    }

    suspend fun getToken() = runCatching {
        if (!isInitialized()) throw IllegalStateException("Last.fm scrobbling key not configured.")
        val response = client.get {
            lastfmQueryParams(
                method = "auth.getToken",
                apiKey = API_KEY,
                secret = SECRET
            )
        }
        val responseText = response.bodyAsText()
        if (responseText.contains("\"error\"")) {
            val error = json.decodeFromString<LastFmError>(responseText)
            throw LastFmException(error.error, error.message)
        }
        json.decodeFromString<TokenResponse>(responseText)
    }

    suspend fun getSession(token: String) = runCatching {
        if (!isInitialized()) throw IllegalStateException("Last.fm scrobbling key not configured.")
        val response = client.get {
            lastfmQueryParams(
                method = "auth.getSession",
                apiKey = API_KEY,
                secret = SECRET,
                extra = mapOf("token" to token)
            )
        }
        val responseText = response.bodyAsText()
        if (responseText.contains("\"error\"")) {
            val error = json.decodeFromString<LastFmError>(responseText)
            throw LastFmException(error.error, error.message)
        }
        json.decodeFromString<Authentication>(responseText)
    }

    fun getAuthUrl(token: String): String {
        return "https://www.last.fm/api/auth/?api_key=$API_KEY&token=$token"
    }

    class LastFmException(val code: Int, val rawMessage: String) : Exception("[Error $code] $rawMessage") {
        override fun toString(): String = "LastFmException(code=$code, message=$rawMessage)"
    }

    suspend fun updateNowPlaying(
        artist: String, track: String,
        album: String? = null, trackNumber: Int? = null, duration: Int? = null
    ) = runCatching {
        if (!isInitialized()) return@runCatching
        val sk = sessionKey?.takeIf { it.isNotBlank() } ?: return@runCatching
        val response = client.post {
            lastfmParams(
                method = "track.updateNowPlaying",
                apiKey = API_KEY,
                secret = SECRET,
                sessionKey = sk,
                extra = buildMap {
                    put("artist", artist)
                    put("track", track)
                    album?.takeIf { it.isNotBlank() }?.let { put("album", it) }
                    trackNumber?.takeIf { it > 0 }?.let { put("trackNumber", it.toString()) }
                    duration?.takeIf { it > 0 }?.let { put("duration", it.toString()) }
                }
            )
        }
        val responseText = response.bodyAsText()
        if (responseText.contains("\"error\"")) {
            val error = json.decodeFromString<LastFmError>(responseText)
            throw LastFmException(error.error, error.message)
        }
    }

    suspend fun scrobble(
        artist: String, track: String, timestamp: Long,
        album: String? = null, trackNumber: Int? = null, duration: Int? = null
    ) = runCatching {
        if (!isInitialized()) return@runCatching
        val sk = sessionKey?.takeIf { it.isNotBlank() } ?: return@runCatching
        val response = client.post {
            lastfmParams(
                method = "track.scrobble",
                apiKey = API_KEY,
                secret = SECRET,
                sessionKey = sk,
                extra = buildMap {
                    put("artist[0]", artist)
                    put("track[0]", track)
                    put("timestamp[0]", timestamp.toString())
                    album?.takeIf { it.isNotBlank() }?.let { put("album[0]", it) }
                    trackNumber?.takeIf { it > 0 }?.let { put("trackNumber[0]", it.toString()) }
                    duration?.takeIf { it > 0 }?.let { put("duration[0]", it.toString()) }
                }
            )
        }
        val responseText = response.bodyAsText()
        if (responseText.contains("\"error\"")) {
            val error = json.decodeFromString<LastFmError>(responseText)
            throw LastFmException(error.error, error.message)
        }
    }

    private var API_KEY: String = ""
    private var SECRET: String = ""

    fun initialize(apiKey: String, secret: String) {
        API_KEY = apiKey.trim()
        SECRET = secret.trim()
    }

    fun isInitialized(): Boolean = API_KEY.isNotEmpty() && SECRET.isNotEmpty()

    private suspend fun getApiJson(method: String, params: Map<String, String>): JsonObject {
        if (!isInitialized()) throw IllegalStateException("Last.fm API key not configured.")
        val response = client.get {
            userAgent("PixelMusic (https://github.com/Saurav-02/PixelMusic)")
            url {
                parameters.append("method", method)
                parameters.append("api_key", API_KEY)
                parameters.append("format", "json")
                params.forEach { (k, v) -> parameters.append(k, v) }
            }
        }
        val responseText = response.bodyAsText()
        if (responseText.contains("\"error\"")) {
            val error = runCatching { json.decodeFromString<LastFmError>(responseText) }.getOrNull()
            if (error != null) {
                throw LastFmException(error.error, error.message)
            }
        }
        return json.parseToJsonElement(responseText).jsonObject
    }

    private fun JsonElement?.asArray(): List<JsonObject> = when (this) {
        is JsonArray -> mapNotNull { it as? JsonObject }
        is JsonObject -> listOf(this)
        else -> emptyList()
    }

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.nestedName(key: String): String = when (val el = this[key]) {
        is JsonObject -> el.str("name").ifBlank { el.str("#text") }
        else -> el?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    }

    private fun JsonObject.bestImageUrl(): String {
        val images = this["image"] as? JsonArray ?: return ""
        val raw = images.asReversed()
            .firstNotNullOfOrNull { (it as? JsonObject)?.str("#text")?.takeIf(String::isNotBlank) }
            .orEmpty()
        if (raw.contains("2a96cbd8b46e442fc41c2b86b821562f")) return ""
        return raw
    }

    private fun parseTracksArray(arrayEl: JsonElement?, fallbackArtist: String? = null): List<LastFmTrack> {
        return arrayEl.asArray().mapNotNull { obj ->
            val name = obj.str("name")
            if (name.isBlank()) return@mapNotNull null
            val artist = obj.nestedName("artist").ifBlank { fallbackArtist.orEmpty() }
            if (artist.isBlank()) return@mapNotNull null
            LastFmTrack(
                name = name,
                artist = artist,
                imageUrl = obj.bestImageUrl()
            )
        }
    }

    suspend fun getRecentTracks(username: String, limit: Int = 50, page: Int = 1): Result<List<LastFmTrack>> =
        runCatching {
            val root = getApiJson(
                "user.getrecenttracks",
                mapOf("user" to username.trim(), "limit" to limit.toString(), "page" to page.toString())
            )
            parseTracksArray(root["recenttracks"]?.jsonObject?.get("track")).take(limit)
        }

    suspend fun getTopTracks(
        username: String,
        period: String = "overall",
        limit: Int = 50,
        page: Int = 1
    ): Result<List<LastFmTrack>> = runCatching {
        val root = getApiJson(
            "user.gettoptracks",
            mapOf(
                "user" to username.trim(),
                "period" to period,
                "limit" to limit.toString(),
                "page" to page.toString()
            )
        )
        parseTracksArray(root["toptracks"]?.jsonObject?.get("track")).take(limit)
    }

    suspend fun getTopArtists(
        username: String,
        period: String = "overall",
        limit: Int = 30,
        page: Int = 1
    ): Result<List<String>> = runCatching {
        val root = getApiJson(
            "user.gettopartists",
            mapOf(
                "user" to username.trim(),
                "period" to period,
                "limit" to limit.toString(),
                "page" to page.toString()
            )
        )
        root["topartists"]?.jsonObject?.get("artist").asArray()
            .mapNotNull { it.str("name").takeIf(String::isNotBlank) }
            .distinct()
            .take(limit)
    }

    suspend fun getTopTags(username: String, limit: Int = 15): Result<List<String>> = runCatching {
        val root = getApiJson(
            "user.gettoptags",
            mapOf("user" to username.trim(), "limit" to limit.toString())
        )
        root["toptags"]?.jsonObject?.get("tag").asArray()
            .mapNotNull { it.str("name").takeIf(String::isNotBlank) }
            .distinct()
            .take(limit)
    }

    suspend fun getLovedTracks(username: String, limit: Int = 50, page: Int = 1): Result<List<LastFmTrack>> =
        runCatching {
            val root = getApiJson(
                "user.getlovedtracks",
                mapOf("user" to username.trim(), "limit" to limit.toString(), "page" to page.toString())
            )
            parseTracksArray(root["lovedtracks"]?.jsonObject?.get("track")).take(limit)
        }

    suspend fun getSimilarArtists(artist: String, limit: Int = 20): Result<List<String>> = runCatching {
        val root = getApiJson(
            "artist.getsimilar",
            mapOf("artist" to artist.trim(), "limit" to limit.toString(), "autocorrect" to "1")
        )
        root["similarartists"]?.jsonObject?.get("artist").asArray()
            .mapNotNull { it.str("name").takeIf(String::isNotBlank) }
            .distinct()
            .take(limit)
    }

    suspend fun getSimilarTracks(artist: String, track: String, limit: Int = 30): Result<List<LastFmTrack>> =
        runCatching {
            val root = getApiJson(
                "track.getsimilar",
                mapOf(
                    "artist" to artist.trim(),
                    "track" to track.trim(),
                    "limit" to limit.toString(),
                    "autocorrect" to "1"
                )
            )
            parseTracksArray(root["similartracks"]?.jsonObject?.get("track")).take(limit)
        }

    suspend fun searchTracks(track: String, artist: String = "", limit: Int = 15): Result<List<LastFmTrack>> =
        runCatching {
            val root = getApiJson(
                "track.search",
                buildMap {
                    put("track", track.trim())
                    if (artist.isNotBlank()) put("artist", artist.trim())
                    put("limit", limit.toString())
                }
            )
            val matches = root["results"]?.jsonObject
                ?.get("trackmatches")?.jsonObject
                ?.get("track")
            parseTracksArray(matches).take(limit)
        }

    suspend fun searchArtists(artist: String, limit: Int = 15): Result<List<String>> = runCatching {
        val root = getApiJson(
            "artist.search",
            mapOf("artist" to artist.trim(), "limit" to limit.toString())
        )
        val matches = root["results"]?.jsonObject
            ?.get("artistmatches")?.jsonObject
            ?.get("artist")
        matches.asArray()
            .mapNotNull { it.str("name").takeIf(String::isNotBlank) }
            .distinct()
            .take(limit)
    }

    suspend fun getTagTopTracks(tag: String, limit: Int = 50, page: Int = 1): Result<List<LastFmTrack>> =
        runCatching {
            val root = getApiJson(
                "tag.gettoptracks",
                mapOf("tag" to tag.trim(), "limit" to limit.toString(), "page" to page.toString())
            )
            parseTracksArray(root["tracks"]?.jsonObject?.get("track")).take(limit)
        }

    suspend fun getArtistTopTracks(artist: String, limit: Int = 20, page: Int = 1): Result<List<LastFmTrack>> =
        runCatching {
            val root = getApiJson(
                "artist.gettoptracks",
                mapOf(
                    "artist" to artist.trim(),
                    "limit" to limit.toString(),
                    "page" to page.toString(),
                    "autocorrect" to "1"
                )
            )
            parseTracksArray(root["toptracks"]?.jsonObject?.get("track"), fallbackArtist = artist.trim()).take(limit)
        }

    const val DEFAULT_SCROBBLE_DELAY_PERCENT = 0.5f
    const val DEFAULT_SCROBBLE_MIN_SONG_DURATION = 30
    const val DEFAULT_SCROBBLE_DELAY_SECONDS = 180
}
