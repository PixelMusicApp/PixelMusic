package com.saurav.pixelmusic.lyrics.providers.directlyrics

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.Serializable

@Serializable
private data class PortatoResponse(val lyrics: String? = null)

/**
 * BetterLyrics Portato: fetches QQ Music QRC word-by-word karaoke lyrics via
 * the keyless BetterLyrics `/qq/getLyrics` endpoint and converts them to
 * PixelMusic's word-span LRC format.
 */
object BetterLyricsPortato {

    private const val Endpoint = "https://lyrics-api.boidu.dev/qq/getLyrics"

    private val LyricContentAttrRegex = Regex("""LyricContent="([^"]*)"""")
    private val QrcLineRegex = Regex("""^\[(\d+),(\d+)](.*)$""")
    private val QrcWordRegex = Regex("""([^\(\)\r\n]*?)\((\d+),(\d+)\)""")

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Int = -1,
        album: String? = null,
    ): Result<String> = runCatching {
        val raw = lyricsHttp.get(Endpoint) {
            parameter("s", title)
            parameter("a", artist)
            if (duration > 0) parameter("d", duration)
            if (!album.isNullOrBlank()) parameter("al", album)
        }.body<PortatoResponse>().lyrics?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("No BetterLyrics Portato lyrics")

        val content = extractQrcContent(raw)
        val qrcLines = parseQrc(content)
        val cleanedQrc = qrcLines.withoutCredits()
        if (cleanedQrc.hasLyrics()) {
            return@runCatching cleanedQrc.toLrc()
        }

        // Fallback if endpoint returned standard [mm:ss.xx] LRC instead of QRC
        val lrcLines = parseLrc(content).withoutCredits()
        if (lrcLines.hasLyrics()) {
            return@runCatching lrcLines.toLrc()
        }

        throw IllegalStateException("BetterLyrics Portato returned empty lyrics")
    }

    private fun extractQrcContent(raw: String): String {
        val attrMatch = LyricContentAttrRegex.find(raw)
        val extracted = attrMatch?.groupValues?.get(1) ?: raw
        return unescapeXml(extracted)
    }

    private fun parseQrc(content: String): List<TimedLine> {
        val result = mutableListOf<TimedLine>()
        for (rawLine in content.replace("\r\n", "\n").lineSequence()) {
            val trimmed = rawLine.trim()
            val lineMatch = QrcLineRegex.matchEntire(trimmed) ?: continue
            val lineStartMs = lineMatch.groupValues[1].toLongOrNull() ?: continue
            val body = lineMatch.groupValues[3]
            val matches = QrcWordRegex.findAll(body).toList()
            if (matches.isEmpty()) {
                val plain = body.trim()
                if (plain.isNotEmpty()) {
                    result.add(TimedLine(startMs = lineStartMs, text = plain))
                }
                continue
            }

            val lineTextBuilder = StringBuilder()
            val words = mutableListOf<TimedWord>()
            for (m in matches) {
                val piece = m.groupValues[1]
                val startMs = m.groupValues[2].toLongOrNull() ?: continue
                val durMs = m.groupValues[3].toLongOrNull() ?: 0L
                lineTextBuilder.append(piece)
                val wordText = piece.trim()
                if (wordText.isNotEmpty()) {
                    words.add(
                        TimedWord(
                            text = wordText,
                            startMs = startMs,
                            endMs = startMs + durMs.coerceAtLeast(1L),
                        ),
                    )
                }
            }
            val lineText = lineTextBuilder.toString().replace(Regex("\\s+"), " ").trim()
            if (lineText.isNotEmpty()) {
                result.add(TimedLine(startMs = lineStartMs, text = lineText, words = words))
            }
        }
        return result
    }

    private fun unescapeXml(input: String): String = input
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#10;", "\n")
        .replace("&#13;", "\r")
        .replace("&amp;", "&")
}
