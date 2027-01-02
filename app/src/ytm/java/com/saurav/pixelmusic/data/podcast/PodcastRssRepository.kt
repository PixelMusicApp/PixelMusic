package com.saurav.pixelmusic.data.podcast

import android.content.Context
import android.util.Xml
import androidx.core.text.HtmlCompat
import com.saurav.pixelmusic.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

@Serializable
data class RssPodcastEpisode(
    val id: String,
    val title: String,
    val audioUrl: String,
    val description: String = "",
    val pubDate: String = "",
    val durationMs: Long = 0L,
    val imageUrl: String? = null
) {
    fun toNativeSong(show: RssPodcastFeed): Song {
        val stableId = "rss_${sha256Short("${show.feedUrl}|$id|$audioUrl")}"
        return Song.emptySong().copy(
            id = stableId,
            title = title.ifBlank { "Untitled Episode" },
            artist = show.author.ifBlank { show.title },
            album = show.title,
            contentUriString = audioUrl,
            albumArtUriString = imageUrl?.takeIf { it.isNotBlank() } ?: show.artworkUrl,
            duration = durationMs.coerceAtLeast(0L),
            genre = "Podcast",
            mimeType = guessAudioMimeType(audioUrl),
            youtubeId = null
        )
    }
}

@Serializable
data class RssPodcastFeed(
    val feedUrl: String,
    val title: String,
    val author: String = "",
    val description: String = "",
    val artworkUrl: String? = null,
    val episodes: List<RssPodcastEpisode> = emptyList(),
    val lastUpdatedMs: Long = 0L
)

data class ItunesPodcastResult(
    val feedUrl: String,
    val title: String,
    val author: String,
    val artworkUrl: String?,
    val episodeCount: Int,
    val genre: String
)

object PodcastRssRepository {
    private const val STORE_FILE_NAME = "rss_podcast_feeds.json"
    private const val MAX_EPISODES_PER_FEED = 150
    private const val MAX_RSS_BYTES = 25L * 1024L * 1024L
    private const val MAX_SEARCH_BYTES = 2L * 1024L * 1024L
    private const val MAX_OPML_IMPORT_FEEDS = 50
    private const val USER_AGENT = "PixelMusic/1.0 (Android Podcast Client)"

    private val storeMutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _feeds = MutableStateFlow<List<RssPodcastFeed>>(emptyList())
    val feeds: StateFlow<List<RssPodcastFeed>> = _feeds.asStateFlow()

    @Volatile
    private var loadedFromDisk = false

    suspend fun ensureLoaded(context: Context): List<RssPodcastFeed> {
        if (loadedFromDisk) return _feeds.value
        return storeMutex.withLock {
            if (loadedFromDisk) return@withLock _feeds.value
            val loaded = withContext(Dispatchers.IO) { readFromDisk(context) }
            _feeds.value = loaded
            loadedFromDisk = true
            loaded
        }
    }

    suspend fun subscribe(context: Context, rawUrl: String): Result<RssPodcastFeed> =
        withContext(Dispatchers.IO) {
            try {
                val normalizedUrl = normalizeFeedUrl(rawUrl)
                require(isHttpOrHttps(normalizedUrl)) {
                    "Enter a valid http:// or https:// RSS feed URL"
                }
                val parsed = fetchAndParseFeed(normalizedUrl)
                require(parsed.episodes.isNotEmpty()) {
                    "No playable audio episodes found in this RSS feed"
                }
                storeMutex.withLock {
                    val current = if (loadedFromDisk) _feeds.value else readFromDisk(context)
                    val updated = listOf(parsed) + current.filterNot {
                        it.feedUrl.equals(parsed.feedUrl, ignoreCase = true)
                    }
                    writeToDisk(context, updated)
                    _feeds.value = updated
                    loadedFromDisk = true
                }
                Result.success(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun unsubscribe(context: Context, feedUrl: String) = withContext(Dispatchers.IO) {
        storeMutex.withLock {
            val current = if (loadedFromDisk) _feeds.value else readFromDisk(context)
            val updated = current.filterNot { it.feedUrl.equals(feedUrl, ignoreCase = true) }
            writeToDisk(context, updated)
            _feeds.value = updated
            loadedFromDisk = true
        }
    }

    suspend fun refreshFeed(context: Context, feedUrl: String): Result<RssPodcastFeed> =
        subscribe(context, feedUrl)

    suspend fun refreshAll(context: Context) = withContext(Dispatchers.IO) {
        val snapshot = storeMutex.withLock {
            val loaded = if (loadedFromDisk) _feeds.value else readFromDisk(context)
            _feeds.value = loaded
            loadedFromDisk = true
            loaded
        }
        if (snapshot.isEmpty()) return@withContext
        val refreshedByUrl = linkedMapOf<String, RssPodcastFeed>()
        for (existing in snapshot) {
            val updatedFeed = try {
                fetchAndParseFeed(existing.feedUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                existing
            }
            refreshedByUrl[existing.feedUrl.lowercase()] = updatedFeed
        }
        storeMutex.withLock {
            val latest = if (loadedFromDisk) _feeds.value else readFromDisk(context)
            val merged = latest.map { feed ->
                refreshedByUrl[feed.feedUrl.lowercase()] ?: feed
            }
            writeToDisk(context, merged)
            _feeds.value = merged
            loadedFromDisk = true
        }
    }

    suspend fun importOpml(context: Context, inputStream: InputStream): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            val urls = parseOpmlFeedUrls(inputStream)
            var added = 0
            var failed = (urls.size - MAX_OPML_IMPORT_FEEDS).coerceAtLeast(0)
            for (url in urls.take(MAX_OPML_IMPORT_FEEDS)) {
                val res = subscribe(context, url)
                if (res.isSuccess) added++ else failed++
            }
            added to failed
        }

    suspend fun searchPodcasts(query: String): List<ItunesPodcastResult> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isBlank()) return@withContext emptyList()
            try {
                val encoded = URLEncoder.encode(q, "UTF-8")
                val url = "https://itunes.apple.com/search?media=podcast&limit=15&term=$encoded"
                val body = openConnectionFollowingRedirects(url).use { conn ->
                    readBoundedText(conn.inputStream, MAX_SEARCH_BYTES)
                }
                val root = JSONObject(body)
                val arr = root.optJSONArray("results") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val feedUrl = obj.optString("feedUrl").trim()
                        val title = obj.optString("collectionName").trim()
                        if (feedUrl.isBlank() || title.isBlank() || !isHttpOrHttps(feedUrl)) continue
                        val artwork = obj.optString("artworkUrl600").trim()
                            .ifBlank { obj.optString("artworkUrl100").trim() }
                            .takeIf { it.isNotBlank() && isHttpOrHttps(it) }
                        add(
                            ItunesPodcastResult(
                                feedUrl = feedUrl,
                                title = title,
                                author = obj.optString("artistName").trim(),
                                artworkUrl = artwork,
                                episodeCount = obj.optInt("trackCount", 0),
                                genre = obj.optString("primaryGenreName").trim()
                            )
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }

    private fun fetchAndParseFeed(feedUrl: String): RssPodcastFeed {
        return openConnectionFollowingRedirects(feedUrl).use { conn ->
            val finalUrl = conn.url?.toString()?.takeIf { it.isNotBlank() } ?: feedUrl
            BoundedInputStream(conn.inputStream, MAX_RSS_BYTES).use { stream ->
                parseRssStream(stream, finalUrl)
            }
        }
    }

    private fun isHttpOrHttps(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    private fun validatePublicHttpUrl(rawUrl: String, requireHttps: Boolean = false): URL {
        val parsed = URL(rawUrl)
        val protocol = parsed.protocol.lowercase()
        require(protocol == "http" || protocol == "https") {
            "Unsupported URL scheme: $protocol"
        }
        if (requireHttps) {
            require(protocol == "https") {
                "HTTPS downgrade redirect blocked"
            }
        }
        val host = parsed.host.orEmpty().trim()
        require(host.isNotBlank() && !host.equals("localhost", ignoreCase = true)) {
            "Invalid or local host"
        }
        val addresses = InetAddress.getAllByName(host)
        require(addresses.isNotEmpty()) { "Could not resolve host" }
        for (addr in addresses) {
            require(!isPrivateOrLocalAddress(addr)) {
                "Blocked private or local network address"
            }
        }
        return parsed
    }

    private fun isPrivateOrLocalAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return true
        }
        val bytes = addr.address
        if (addr is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // 100.64.0.0/10 (CGNAT) and 0.0.0.0/8
            if (b0 == 0 || (b0 == 100 && b1 in 64..127)) return true
        } else if (addr is Inet6Address && bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            // fc00::/7 (Unique Local Address)
            if ((b0 and 0xFE) == 0xFC) return true
        }
        return false
    }

    private fun readBoundedText(input: InputStream, maxBytes: Long): String {
        BoundedInputStream(input, maxBytes).use { bounded ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val read = bounded.read(buf)
                if (read < 0) break
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private class BoundedInputStream(
        input: InputStream,
        private val maxBytes: Long
    ) : FilterInputStream(input) {
        private var totalRead = 0L

        override fun read(): Int {
            val b = super.read()
            if (b >= 0 && ++totalRead > maxBytes) {
                throw IOException("Response exceeded size limit of $maxBytes bytes")
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) {
                totalRead += n
                if (totalRead > maxBytes) {
                    throw IOException("Response exceeded size limit of $maxBytes bytes")
                }
            }
            return n
        }
    }

    private fun openConnectionFollowingRedirects(rawUrl: String): CloseableHttpConnection {
        var currentUrl = rawUrl
        var requireHttps = false
        var redirects = 0
        while (redirects < 5) {
            val validated = validatePublicHttpUrl(currentUrl, requireHttps = requireHttps)
            if (validated.protocol.equals("https", ignoreCase = true)) {
                requireHttps = true
            }
            val conn = (validated.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml, */*")
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IllegalStateException("Empty redirect location")
                currentUrl = URL(validated, location).toString()
                redirects++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Server returned HTTP $code")
            }
            return CloseableHttpConnection(conn)
        }
        throw IllegalStateException("Too many redirects")
    }

    private class CloseableHttpConnection(val conn: HttpURLConnection) : AutoCloseable {
        val url: URL? get() = conn.url
        val inputStream: InputStream get() = conn.inputStream
        override fun close() = conn.disconnect()
    }

    private fun parseRssStream(stream: InputStream, feedUrl: String): RssPodcastFeed {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(stream, null)
        }

        var channelTitle = ""
        var channelAuthor = ""
        var channelDesc = ""
        var channelArt: String? = null
        var inItem = false
        var inChannelImage = false

        var itemTitle = ""
        var itemGuid = ""
        var itemAudioUrl = ""
        var itemDesc = ""
        var itemPubDate = ""
        var itemDurationMs = 0L
        var itemImageUrl: String? = null

        val episodes = mutableListOf<RssPodcastEpisode>()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase()
                    when (tag) {
                        "item", "entry" -> {
                            inItem = true
                            itemTitle = ""
                            itemGuid = ""
                            itemAudioUrl = ""
                            itemDesc = ""
                            itemPubDate = ""
                            itemDurationMs = 0L
                            itemImageUrl = null
                        }
                        "image" -> if (!inItem) inChannelImage = true
                        "enclosure" -> if (inItem) {
                            val url = parser.getAttributeValue(null, "url").orEmpty().trim()
                            val type = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                            if (isHttpOrHttps(url) && (type.isBlank() || type.startsWith("audio/") || looksLikeAudioUrl(url))) {
                                itemAudioUrl = url
                            }
                        }
                        "media:content" -> if (inItem && itemAudioUrl.isBlank()) {
                            val url = parser.getAttributeValue(null, "url").orEmpty().trim()
                            val type = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                            if (isHttpOrHttps(url) && (type.startsWith("audio/") || looksLikeAudioUrl(url))) {
                                itemAudioUrl = url
                            }
                        }
                        "link" -> if (inItem && itemAudioUrl.isBlank()) {
                            val rel = parser.getAttributeValue(null, "rel").orEmpty().lowercase()
                            val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                            if (rel == "enclosure" && isHttpOrHttps(href)) {
                                itemAudioUrl = href
                            }
                        }
                        "itunes:image" -> {
                            val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                            if (isHttpOrHttps(href)) {
                                if (inItem) itemImageUrl = href else if (channelArt.isNullOrBlank()) channelArt = href
                            }
                        }
                        "media:thumbnail" -> {
                            val url = parser.getAttributeValue(null, "url").orEmpty().trim()
                            if (isHttpOrHttps(url)) {
                                if (inItem && itemImageUrl.isNullOrBlank()) itemImageUrl = url
                                else if (!inItem && channelArt.isNullOrBlank()) channelArt = url
                            }
                        }
                        "title" -> {
                            val text = readTagText(parser)
                            if (inItem) {
                                if (itemTitle.isBlank()) itemTitle = text
                            } else if (!inChannelImage && channelTitle.isBlank()) {
                                channelTitle = text
                            }
                        }
                        "url" -> if (inChannelImage && channelArt.isNullOrBlank()) {
                            val text = readTagText(parser)
                            if (isHttpOrHttps(text)) channelArt = text
                        }
                        "guid", "id" -> if (inItem && itemGuid.isBlank()) {
                            itemGuid = readTagText(parser)
                        }
                        "description", "itunes:summary", "summary" -> {
                            val text = stripHtml(readTagText(parser))
                            if (inItem) {
                                if (itemDesc.isBlank()) itemDesc = text
                            } else if (channelDesc.isBlank()) {
                                channelDesc = text
                            }
                        }
                        "pubdate", "published", "updated" -> if (inItem && itemPubDate.isBlank()) {
                            itemPubDate = formatPubDateShort(readTagText(parser))
                        }
                        "itunes:duration" -> if (inItem && itemDurationMs <= 0L) {
                            itemDurationMs = parseDurationMs(readTagText(parser))
                        }
                        "itunes:author", "author", "dc:creator" -> if (!inItem && channelAuthor.isBlank()) {
                            channelAuthor = readTagText(parser)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase()
                    when (tag) {
                        "image" -> inChannelImage = false
                        "item", "entry" -> {
                            if (inItem && itemAudioUrl.isNotBlank() && episodes.size < MAX_EPISODES_PER_FEED) {
                                episodes.add(
                                    RssPodcastEpisode(
                                        id = itemGuid.ifBlank { itemAudioUrl },
                                        title = itemTitle.ifBlank { "Episode ${episodes.size + 1}" },
                                        audioUrl = itemAudioUrl,
                                        description = itemDesc.take(400),
                                        pubDate = itemPubDate,
                                        durationMs = itemDurationMs,
                                        imageUrl = itemImageUrl
                                    )
                                )
                            }
                            inItem = false
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return RssPodcastFeed(
            feedUrl = feedUrl,
            title = channelTitle.ifBlank { URL(feedUrl).host.orEmpty().ifBlank { "Podcast Feed" } },
            author = channelAuthor,
            description = channelDesc.take(500),
            artworkUrl = channelArt,
            episodes = episodes,
            lastUpdatedMs = System.currentTimeMillis()
        )
    }

    private fun parseOpmlFeedUrls(inputStream: InputStream): List<String> {
        val urls = linkedSetOf<String>()
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(inputStream, null)
            }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("outline", ignoreCase = true)) {
                    val xmlUrl = parser.getAttributeValue(null, "xmlUrl")
                        ?: parser.getAttributeValue(null, "xmlurl")
                    if (!xmlUrl.isNullOrBlank()) {
                        urls.add(normalizeFeedUrl(xmlUrl))
                    }
                }
                event = parser.next()
            }
        }
        return urls.toList()
    }

    private fun readTagText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> sb.append(parser.text.orEmpty())
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString().trim()
    }

    private fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY)
                .toString()
                .replace(Regex("\\s+"), " ")
                .trim()
        }.getOrElse {
            raw.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
        }
    }

    private fun parseDurationMs(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return 0L
        clean.toDoubleOrNull()?.let { seconds ->
            return (seconds * 1000.0).toLong().coerceAtLeast(0L)
        }
        val rawParts = clean.split(':')
        val parts = rawParts.map { it.trim().toDoubleOrNull() ?: return 0L }
        val totalSeconds = when (parts.size) {
            3 -> parts[0] * 3600.0 + parts[1] * 60.0 + parts[2]
            2 -> parts[0] * 60.0 + parts[1]
            1 -> parts[0]
            else -> 0.0
        }
        return (totalSeconds * 1000.0).toLong().coerceAtLeast(0L)
    }

    private fun formatPubDateShort(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        // Typical RFC-822: "Thu, 01 Jan 2027 08:00:00 +0000" -> "01 Jan 2027"
        val rfc = Regex("""\b(\d{1,2}\s+[A-Za-z]{3}\s+\d{4})\b""").find(clean)?.groupValues?.getOrNull(1)
        if (!rfc.isNullOrBlank()) return rfc
        // Typical ISO-8601: "2027-01-01T08:00:00Z" -> "2027-01-01"
        val iso = Regex("""^(\d{4}-\d{2}-\d{2})""").find(clean)?.groupValues?.getOrNull(1)
        if (!iso.isNullOrBlank()) return iso
        return clean.take(16)
    }

    private fun normalizeFeedUrl(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains('.') -> "https://$trimmed"
            else -> trimmed
        }
    }

    private fun looksLikeAudioUrl(url: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return path.endsWith(".mp3") || path.endsWith(".m4a") ||
            path.endsWith(".aac") || path.endsWith(".ogg") ||
            path.endsWith(".opus") || path.endsWith(".wav")
    }

    private fun readFromDisk(context: Context): List<RssPodcastFeed> {
        val file = File(context.filesDir, STORE_FILE_NAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<RssPodcastFeed>>(file.readText())
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(context: Context, feeds: List<RssPodcastFeed>) {
        val target = File(context.filesDir, STORE_FILE_NAME)
        val tmp = File(context.filesDir, "$STORE_FILE_NAME.${UUID.randomUUID()}.tmp")
        try {
            tmp.writeText(json.encodeToString(feeds))
            if (!tmp.renameTo(target)) {
                target.writeText(tmp.readText())
            }
        } finally {
            if (tmp.exists()) {
                tmp.delete()
            }
        }
    }
}

private fun sha256Short(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return digest.take(10).joinToString("") { "%02x".format(it) }
}

private fun guessAudioMimeType(url: String): String {
    val path = url.substringBefore('?').lowercase()
    return when {
        path.endsWith(".m4a") || path.endsWith(".mp4") -> "audio/mp4"
        path.endsWith(".aac") -> "audio/aac"
        path.endsWith(".ogg") || path.endsWith(".opus") -> "audio/ogg"
        path.endsWith(".wav") -> "audio/wav"
        else -> "audio/mpeg"
    }
}
