package com.saurav.pixelmusic.data.remote.jiosaavn

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fallback stream resolver: maps a YouTube song (title/artist/duration) to a
 * JioSaavn direct stream URL. Best-effort only — returns null when no confident
 * match is found, so callers fall through to existing behavior.
 */
object JioSaavnHelper {

    data class SaavnResolvedMatch(
        val streamUrl: String,
        val coverArtUrl: String?,
        val bitrateKbps: Int
    )

    /** Cache of youtubeId -> decrypted JioSaavn stream url + 320kbps availability + cover art (avoids repeat searches). */
    private data class CachedSaavnUrl(
        val decryptedUrl: String,
        val has320kbps: Boolean,
        val coverArtUrl: String?,
        val cachedAt: Long
    )
    private val urlCache = LruCache<String, CachedSaavnUrl>(200)
    private const val SAAVN_URL_EXPIRY_MS = 2 * 60 * 60 * 1000L // 2 hours

    private val VERSION_MODIFIERS = listOf(
        "remix", "lofi", "lo fi", "slowed", "reverb", "cover",
        "karaoke", "instrumental", "unplugged", "live", "mashup", "8d", "sped up"
    )

    /** Set to false to disable the fallback (e.g. from settings). */
    @Volatile
    var enabled: Boolean = true

    /**
     * Returns a playable JioSaavn URL for the given song metadata, or null.
     * @param preferKbps desired bitrate: 96, 160 or 320.
     */
    suspend fun getFallbackStreamUrl(
        youtubeId: String,
        title: String,
        artist: String,
        durationMs: Long,
        preferKbps: Int = 160
    ): String? = searchExactTrack(
        youtubeId = youtubeId,
        title = title,
        artist = artist,
        durationMs = durationMs,
        preferKbps = preferKbps,
        bypassCache = false
    )?.streamUrl

    /**
     * Searches JioSaavn for an exact track match, returning stream URL, 500x500 cover art, and bitrate.
     */
    suspend fun searchExactTrack(
        youtubeId: String,
        title: String,
        artist: String,
        durationMs: Long,
        preferKbps: Int = 320,
        bypassCache: Boolean = false
    ): SaavnResolvedMatch? = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext null
        val cleanTitle = cleanSearchTitle(title)
        val cleanArtist = cleanSearchArtist(artist)
        if (cleanTitle.isBlank()) return@withContext null

        val cacheKey = youtubeId.ifBlank { "${cleanTitle}_${cleanArtist}" }
        if (bypassCache) {
            urlCache.remove(cacheKey)
        } else {
            urlCache.get(cacheKey)?.let { cached ->
                if (System.currentTimeMillis() - cached.cachedAt < SAAVN_URL_EXPIRY_MS) {
                    val targetKbps = if (preferKbps >= 320 && !cached.has320kbps) 160 else preferKbps
                    return@withContext SaavnResolvedMatch(
                        streamUrl = JioSaavnCrypto.withBitrate(cached.decryptedUrl, targetKbps),
                        coverArtUrl = cached.coverArtUrl,
                        bitrateKbps = targetKbps
                    )
                } else {
                    urlCache.remove(cacheKey)
                }
            }
        }

        val query = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
        val candidates = JioSaavnApi.searchSongs(query, 10)
        if (candidates.isEmpty()) return@withContext null

        val best = pickBestMatch(candidates, cleanTitle, cleanArtist, durationMs) ?: return@withContext null
        val decrypted = JioSaavnCrypto.decryptMediaUrl(best.encryptedMediaUrl) ?: return@withContext null
        if (!decrypted.startsWith("https://")) return@withContext null

        val coverUrl = best.imageUrl.takeIf { it.startsWith("https://") }
        urlCache.put(cacheKey, CachedSaavnUrl(decrypted, best.has320kbps, coverUrl, System.currentTimeMillis()))
        val targetKbps = if (preferKbps >= 320 && !best.has320kbps) 160 else preferKbps
        SaavnResolvedMatch(
            streamUrl = JioSaavnCrypto.withBitrate(decrypted, targetKbps),
            coverArtUrl = coverUrl,
            bitrateKbps = targetKbps
        )
    }

    fun evictCache(youtubeId: String) {
        if (youtubeId.isNotBlank()) {
            urlCache.remove(youtubeId)
        }
    }

    fun clearCache() = urlCache.evictAll()

    fun cleanSearchTitle(raw: String): String = raw
        .replace(Regex("""\([^)]*(?:official|video|audio|lyric|lyrics|full\s+song|hd|4k|mv|music\s+video|film\s+version|from\s+[^)]*)[^)]*\)""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\[[^\]]*]"""), " ")
        .replace(Regex("""\|.*$"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .ifBlank { raw.trim() }

    fun cleanSearchArtist(raw: String): String {
        val cleaned = raw
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b\d+(?:\.\d+)?[KMB]?\s+views\b""", RegexOption.IGNORE_CASE), "")
            .split(",", "•", "·", "|")
            .firstOrNull()
            ?.trim()
            .orEmpty()
        return if (cleaned.equals("Unknown Artist", ignoreCase = true) || cleaned.equals("<unknown>", ignoreCase = true)) {
            ""
        } else {
            cleaned
        }
    }

    /** Parses "m:ss", "h:mm:ss" or millis strings to milliseconds. */
    fun parseDurationToMs(durationStr: String): Long {
        if (durationStr.isBlank()) return 0L
        val parts = durationStr.split(":")
        return try {
            when (parts.size) {
                1 -> {
                    val raw = parts[0].toLong()
                    if (raw >= 1000L) raw else raw * 1000L
                }
                2 -> (parts[0].toLong() * 60L + parts[1].toLong()) * 1000L
                3 -> (parts[0].toLong() * 3600L + parts[1].toLong() * 60L + parts[2].toLong()) * 1000L
                else -> 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun pickBestMatch(
        candidates: List<JioSaavnApi.SaavnTrack>,
        title: String,
        artist: String,
        durationMs: Long
    ): JioSaavnApi.SaavnTrack? {
        var best: JioSaavnApi.SaavnTrack? = null
        var bestScore = 0.68 // stricter confidence threshold to avoid wrong-song mismatches
        for (c in candidates) {
            val score = scoreCandidate(c, title, artist, durationMs)
            if (score > bestScore) {
                bestScore = score
                best = c
            }
        }
        return best
    }

    private fun scoreCandidate(
        c: JioSaavnApi.SaavnTrack,
        title: String,
        artist: String,
        durationMs: Long
    ): Double {
        val titleScore = textSimilarity(c.title, title)
        if (titleScore < 0.45) return 0.0
        val artistScore = if (artist.isBlank()) 0.5 else artistOverlap(c.artists, artist)
        val durationScore = if (durationMs <= 0 || c.durationSec <= 0) {
            0.5 // unknown duration: neutral
        } else {
            val diffSec = kotlin.math.abs(c.durationSec - durationMs / 1000.0)
            when {
                diffSec <= 3 -> 1.0
                diffSec <= 8 -> 0.8
                diffSec <= 15 -> 0.45
                else -> 0.0
            }
        }
        val normQuery = normalize(title)
        val normCandidate = normalize(c.title)
        val versionPenalty = if (VERSION_MODIFIERS.any { mod ->
                normCandidate.contains(mod) && !normQuery.contains(mod)
            }
        ) 0.30 else 0.0
        return (titleScore * 0.55 + artistScore * 0.25 + durationScore * 0.20 - versionPenalty).coerceAtLeast(0.0)
    }

    private fun normalize(s: String): String =
        s.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun textSimilarity(a: String, b: String): Double {
        val na = normalize(a)
        val nb = normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb) return 1.0
        if (na.contains(nb) || nb.contains(na)) return 0.85
        val wa = na.split(" ").toSet()
        val wb = nb.split(" ").toSet()
        val inter = wa.intersect(wb).size.toDouble()
        val union = wa.union(wb).size.toDouble()
        return if (union == 0.0) 0.0 else inter / union
    }

    private fun artistOverlap(candidateArtists: String, queryArtist: String): Double {
        val ca = normalize(candidateArtists)
        val qa = normalize(queryArtist)
        if (ca.isEmpty() || qa.isEmpty()) return 0.5
        val qWords = qa.split(" ").filter { it.length > 2 }.toSet()
        if (qWords.isEmpty()) return 0.5
        val hits = qWords.count { ca.contains(it) }
        return hits.toDouble() / qWords.size
    }
}
