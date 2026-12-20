package com.saurav.pixelmusic.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Fetches timed captions directly from YouTube's `youtubei/v1/player` captionTracks
 * for the playing video and converts them to synced LRC.
 */
object YouTubeCaptionsProvider {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val JsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val XmlTextTagRegex = Regex("""<text\s+[^>]*start="([\d.]+)"[^>]*>(.*?)</text>""", RegexOption.DOT_MATCHES_ALL)
    private val NonLyricCueRegex = Regex("""^[\[\(]?\s*(music|applause|laughter|cheering|instrumental|♪+|♫+)\s*[\]\)]?$""", RegexOption.IGNORE_CASE)

    suspend fun getLyrics(videoId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(videoId.length == 11) { "Invalid YouTube video ID" }

            val payload = JSONObject().apply {
                put("videoId", videoId)
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "ANDROID")
                                put("clientVersion", "20.10.38")
                                put("hl", "en")
                                put("gl", "US")
                            },
                        )
                    },
                )
            }

            val playerReq = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player")
                .header("Content-Type", "application/json")
                .header("User-Agent", "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip")
                .post(payload.toString().toRequestBody(JsonMediaType))
                .build()

            val playerJson = client.newCall(playerReq).execute().use { resp ->
                if (!resp.isSuccessful) error("YouTube player HTTP ${resp.code}")
                JSONObject(resp.body.string())
            }

            val captionTracks = playerJson
                .optJSONObject("captions")
                ?.optJSONObject("playerCaptionsTracklistRenderer")
                ?.optJSONArray("captionTracks")
                ?: error("No caption tracks available")

            if (captionTracks.length() == 0) error("Empty caption tracks")

            var bestManualEn: String? = null
            var bestManualAny: String? = null
            var bestAsrEn: String? = null
            var bestAsrAny: String? = null

            for (i in 0 until captionTracks.length()) {
                val track = captionTracks.optJSONObject(i) ?: continue
                val baseUrl = track.optString("baseUrl").trim()
                if (baseUrl.isBlank()) continue
                val lang = track.optString("languageCode").lowercase(Locale.ROOT)
                val isAsr = track.optString("kind").equals("asr", ignoreCase = true)
                val isEn = lang == "en" || lang.startsWith("en-")

                if (!isAsr) {
                    if (isEn && bestManualEn == null) bestManualEn = baseUrl
                    if (bestManualAny == null) bestManualAny = baseUrl
                } else {
                    if (isEn && bestAsrEn == null) bestAsrEn = baseUrl
                    if (bestAsrAny == null) bestAsrAny = baseUrl
                }
            }

            // Prefer manual captions over auto-generated ASR captions
            val chosenUrl = bestManualEn ?: bestManualAny ?: bestAsrEn ?: bestAsrAny
                ?: error("No usable caption track URL")

            val json3Url = if (chosenUrl.contains("fmt=")) chosenUrl else "$chosenUrl&fmt=json3"
            val json3Lrc = runCatching { fetchAndParseJson3(json3Url) }.getOrNull()
            if (!json3Lrc.isNullOrBlank()) return@runCatching json3Lrc

            val xmlLrc = fetchAndParseXml(chosenUrl)
            if (xmlLrc.isNotBlank()) return@runCatching xmlLrc

            error("YouTube captions contained no lyric lines")
        }
    }

    private fun fetchAndParseJson3(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
            .get()
            .build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Captions json3 HTTP ${resp.code}")
            resp.body.string()
        }
        val events = JSONObject(body).optJSONArray("events") ?: return ""
        val lines = mutableListOf<String>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val startMs = ev.optLong("tStartMs", -1L)
            if (startMs < 0L) continue
            val segs = ev.optJSONArray("segs") ?: continue
            val textBuilder = StringBuilder()
            for (j in 0 until segs.length()) {
                val utf8 = segs.optJSONObject(j)?.optString("utf8").orEmpty()
                textBuilder.append(utf8)
            }
            val cleaned = cleanCaptionLine(textBuilder.toString()) ?: continue
            lines.add("${formatTimestamp(startMs)}$cleaned")
        }
        return lines.joinToString("\n")
    }

    private fun fetchAndParseXml(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
            .get()
            .build()
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Captions xml HTTP ${resp.code}")
            resp.body.string()
        }
        val lines = mutableListOf<String>()
        for (m in XmlTextTagRegex.findAll(body)) {
            val startSec = m.groupValues[1].toDoubleOrNull() ?: continue
            val startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L)
            val cleaned = cleanCaptionLine(m.groupValues[2]) ?: continue
            lines.add("${formatTimestamp(startMs)}$cleaned")
        }
        return lines.joinToString("\n")
    }

    private fun cleanCaptionLine(raw: String): String? {
        val unescaped = raw
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (unescaped.isEmpty()) return null
        if (NonLyricCueRegex.matches(unescaped)) return null
        return unescaped
    }

    private fun formatTimestamp(ms: Long): String =
        String.format(Locale.US, "[%02d:%02d.%03d]", ms / 60_000, (ms / 1000) % 60, ms % 1000)
}
