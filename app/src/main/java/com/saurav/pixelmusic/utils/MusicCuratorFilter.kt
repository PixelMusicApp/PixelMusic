package com.saurav.pixelmusic.utils

import com.saurav.pixelmusic.data.model.Song

/**
 * Shared music curation filter & original-track scorer used across AutoQueueManager,
 * Quick Picks, and Home Your Mix / Shuffle Start to strip out podcasts, long multi-song
 * compilations/jukeboxes, remixes, mashups (including xmatchup), lofi, covers, duets,
 * AI-generated tracks, and fan edits while prioritizing official original album songs.
 */
object MusicCuratorFilter {

    const val MAX_CURATED_DURATION_MS: Long = 9 * 60 * 1000L // 9 minutes
    const val MAX_CURATED_DURATION_SEC: Int = 9 * 60
    const val MIN_CURATED_DURATION_MS: Long = 30 * 1000L // 30 seconds
    const val MIN_CURATED_DURATION_SEC: Int = 30

    private val PODCAST_AND_SPOKEN_REGEX = Regex(
        """\b(podcast|podcasts|full\s+episode|episode\s*#?\d+|ep\.?\s*#?\d+|audiobook|audio\s+book|interview|talk\s+show|storytime|commentary|reaction\s+video|unboxing|q\s*&\s*a|ted\s+talk|stand[\s-]?up\s+comedy|speech|lecture|sermon|khutbah|pravachan|katha|audiostory)\b""",
        RegexOption.IGNORE_CASE
    )

    private val LONG_COMPILATION_REGEX = Regex(
        """\b(jukebox|juke\s+box|non[\s-]?stop|megamix|mega\s+mix|medley|compilation|full\s+album|all\s+songs|back\s+to\s+back|songs?\s+collection|hits?\s+collection|evergreen\s+hits?|golden\s+hits?|superhit\s+songs?|best\s+songs?\s+of|best\s+of\s+(?:\d{4}|bollywood|hindi|punjabi|pop|rock|hip\s+hop|rap|90s|80s|2000s|2010s|2020s|all\s+time)|top\s+\d+\s+(?:songs?|hits?)|\d+\s*(?:hour|hours|hr|hrs)|\d+\s*(?:min|mins|minute|minutes)\s*(?:mix|songs?|playlist|music|hits?|non[\s-]?stop|jukebox|lofi)|study\s+music|sleep\s+music|relaxing\s+music|meditation\s+music|background\s+music|bgm\s+mix|audio\s+jukebox|video\s+jukebox|full\s+movie\s+songs?|continuous\s+mix|dj\s+set|full\s+set|live\s+set|party\s+mix|workout\s+mix|gym\s+mix|road\s+trip\s+mix|drive\s+mix|playlist\s+mix)\b""",
        RegexOption.IGNORE_CASE
    )

    private val REMIX_MASHUP_EDIT_REGEX = Regex(
        """\b(remix|remixed|re[\s-]?mix|remixes|bootleg|rework|vip\s+mix|club\s+mix|dj\s+mix|dj\s+version|dj\s+song|dj\s+remix|hardstyle|bass\s+boosted|bass\s+boost|8d\s+audio|8d\s+song|8d\s+music|8d|16d\s+audio|16d|3d\s+audio|dolby\s+8d|mashup|mash[\s-]?up|mashups|xmatchup|matchup|x[\s-]?mashup|megamashup|mega\s+mashup|slowed|reverb|slowed\s*[+&]\s*reverb|slow\s*[+&]\s*reverb|slowed\s+down|sped\s+up|speed\s+up|nightcore|daycore|anti[\s-]?nightcore|chopped\s*(?:and|&|n)\s*screwed|pitched\s+(?:up|down)|tiktok\s+(?:version|edit|remix|mix)|reels\s+(?:version|edit|remix)|insta\s+reels|viral\s+version|edit\s+audio|status\s+video|whatsapp\s+status|ringtone|short\s+version|#shorts)\b""",
        RegexOption.IGNORE_CASE
    )

    private val LOFI_REGEX = Regex(
        """\b(lofi|lo[\s-]?fi|chillhop)\b""",
        RegexOption.IGNORE_CASE
    )

    private val COVER_DUET_KARAOKE_REGEX = Regex(
        """(\b(duet|duets|covered\s+by|cover\s+by|cover\s+version|cover\s+song|cover\s+of|full\s+cover|my\s+cover|(?:piano|guitar|violin|drum|flute|cello|ukulele|saxophone|sax|acoustic|female|male|vocal|band|unplugged|rock|metal|pop|hindi|english|korean|japanese|slow|sad|live|studio|instrumental|orchestral|fingerstyle|ai)\s+cover|fingerstyle|karaoke|tribute\s+to|parody|fan[\s-]?made|fanmade|sing[\s-]?along|how\s+to\s+play|guitar\s+tutorial|piano\s+tutorial|synthesia|smule|starmaker)\b|[\(\[\|\-]\s*covers?\s*[\)\]\|\-]?|\bcovers?\s*$)""",
        RegexOption.IGNORE_CASE
    )

    private val AI_GENERATED_REGEX = Regex(
        """(\b(ai\s+cover|ai\s+version|ai\s+song|ai\s+music|ai[\s-]?generated|ai\s+voice|ai\s+remix|ai\s+mashup|ai\s+duet|ai\s+parody|ai\s+sings|ai\s+singer|ai\s+band|made\s+with\s+ai|created\s+with\s+ai|suno\s+ai|udio\s+ai|rvc\s+cover|voice\s+clone|deepfake\s+song)\b|[\(\[\|\-]\s*ai\s*[\)\]\|\-]?|\s+ai\s*$)""",
        RegexOption.IGNORE_CASE
    )

    private val NON_ORIGINAL_CLUTTER_REGEX = Regex(
        """\b(teaser|promo|trailer|behind\s+the\s+scenes|making\s+of|lyric\s+prank|earrape|chipmunk\s+version|8[\s-]?bit\s+version|music\s+box\s+version|lullaby\s+version|instrumental\s+version|minus\s+one|backing\s+track|acapella\s+only|vocals\s+only|isolated\s+vocals)\b""",
        RegexOption.IGNORE_CASE
    )

    private val UNWANTED_ARTIST_OR_CHANNEL_REGEX = Regex(
        """\b(covers?|karaoke|tribute|parody|lofi|lo[\s-]?fi|nightcore|slowed|reverb|mashup|xmatchup|dj\s+remix|8d\s+audio|jukebox|podcast|podcasts|podcast\s+network|talk\s+show|radio\s+show|ai\s+cover|ai\s+music|suno\s+ai|udio\s+ai)\b""",
        RegexOption.IGNORE_CASE
    )

    // Secondary versions that are still real music but should rank below original studio album tracks
    private val SECONDARY_VERSION_PENALTY_REGEX = Regex(
        """\b(live|concert|unplugged|acoustic|demo|session|radio\s+edit|extended\s+mix|instrumental|orchestral|symphonic|deluxe\s+commentary)\b""",
        RegexOption.IGNORE_CASE
    )

    private val VIDEO_TITLE_CLUTTER_REGEX = Regex(
        """\b(official\s+music\s+video|official\s+video|lyric\s+video|lyrics|visualizer|full\s+video)\b""",
        RegexOption.IGNORE_CASE
    )

    fun isTooLongMs(durationMs: Long): Boolean = durationMs > MAX_CURATED_DURATION_MS

    fun isTooLongSec(durationSec: Int?): Boolean =
        durationSec != null && durationSec > MAX_CURATED_DURATION_SEC

    fun isTooShortSec(durationSec: Int?): Boolean =
        durationSec != null && durationSec in 1 until MIN_CURATED_DURATION_SEC

    fun isTooShortMs(durationMs: Long): Boolean =
        durationMs in 1L until MIN_CURATED_DURATION_MS

    /**
     * Returns true if the track matches any unwanted category: podcast, long multi-song
     * compilation/jukebox, remix, mashup/xmatchup, lofi, cover, duet, AI track, or fan edit.
     */
    fun isUnwantedTrack(
        title: String,
        artist: String? = null,
        album: String? = null,
        durationMs: Long? = null
    ): Boolean {
        if (durationMs != null && durationMs > 0L) {
            if (isTooLongMs(durationMs) || isTooShortMs(durationMs)) return true
        }
        val safeTitle = title.trim()
        if (safeTitle.isEmpty()) return false

        if (PODCAST_AND_SPOKEN_REGEX.containsMatchIn(safeTitle) ||
            LONG_COMPILATION_REGEX.containsMatchIn(safeTitle) ||
            REMIX_MASHUP_EDIT_REGEX.containsMatchIn(safeTitle) ||
            LOFI_REGEX.containsMatchIn(safeTitle) ||
            COVER_DUET_KARAOKE_REGEX.containsMatchIn(safeTitle) ||
            AI_GENERATED_REGEX.containsMatchIn(safeTitle) ||
            NON_ORIGINAL_CLUTTER_REGEX.containsMatchIn(safeTitle)
        ) {
            return true
        }

        val safeArtist = artist?.trim().orEmpty()
        if (safeArtist.isNotEmpty() && UNWANTED_ARTIST_OR_CHANNEL_REGEX.containsMatchIn(safeArtist)) {
            return true
        }

        val safeAlbum = album?.trim().orEmpty()
        if (safeAlbum.isNotEmpty() &&
            !safeAlbum.equals("YouTube Music", ignoreCase = true) &&
            !safeAlbum.equals("Unknown", ignoreCase = true)
        ) {
            if (PODCAST_AND_SPOKEN_REGEX.containsMatchIn(safeAlbum) ||
                LONG_COMPILATION_REGEX.containsMatchIn(safeAlbum) ||
                LOFI_REGEX.containsMatchIn(safeAlbum) ||
                REMIX_MASHUP_EDIT_REGEX.containsMatchIn(safeAlbum) ||
                AI_GENERATED_REGEX.containsMatchIn(safeAlbum)
            ) {
                return true
            }
        }

        return false
    }

    fun isEligibleCuratedSong(song: Song): Boolean {
        return !isUnwantedTrack(
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.duration.takeIf { it > 0L }
        )
    }

    fun isUnwantedSectionTitle(sectionTitle: String): Boolean {
        val t = sectionTitle.trim()
        if (t.isEmpty()) return false
        return PODCAST_AND_SPOKEN_REGEX.containsMatchIn(t) ||
            LOFI_REGEX.containsMatchIn(t) ||
            REMIX_MASHUP_EDIT_REGEX.containsMatchIn(t) ||
            t.contains("podcast", ignoreCase = true) ||
            t.contains("episode", ignoreCase = true) ||
            t.contains("shows", ignoreCase = true) ||
            t.contains("cover", ignoreCase = true) ||
            t.contains("karaoke", ignoreCase = true) ||
            t.contains("live performance", ignoreCase = true)
    }

    /**
     * Scores a [Song] for original studio album quality.
     * Higher scores indicate official album attribution, clean studio title, and normal song length.
     */
    fun curatedQualityScore(song: Song): Int {
        var score = 0
        val hasOfficialAlbumBrowseId = !song.albumBrowseId.isNullOrBlank() &&
            song.albumBrowseId.startsWith("MPREb_", ignoreCase = true)
        val hasNamedAlbum = song.album.isNotBlank() &&
            !song.album.equals("YouTube Music", ignoreCase = true) &&
            !song.album.equals("Unknown", ignoreCase = true) &&
            !song.album.equals("<unknown>", ignoreCase = true)

        if (hasOfficialAlbumBrowseId) {
            score += 35
        } else if (hasNamedAlbum) {
            score += 18
        }

        val hasVerifiedArtistChannel = song.artists.any { !it.channelId.isNullOrBlank() }
        if (hasVerifiedArtistChannel) score += 15

        val durationSec = (song.duration / 1000L).toInt()
        if (durationSec in 90..420) {
            score += 10
        } else if (durationSec > 420) {
            score -= 8
        }

        if (SECONDARY_VERSION_PENALTY_REGEX.containsMatchIn(song.title)) score -= 25
        if (VIDEO_TITLE_CLUTTER_REGEX.containsMatchIn(song.title)) score -= 12

        return score
    }

    fun secondaryTitlePenalty(title: String): Int {
        var penalty = 0
        if (SECONDARY_VERSION_PENALTY_REGEX.containsMatchIn(title)) penalty += 25
        if (VIDEO_TITLE_CLUTTER_REGEX.containsMatchIn(title)) penalty += 12
        return penalty
    }

    fun filterCurated(songs: List<Song>): List<Song> = songs.filter { isEligibleCuratedSong(it) }

    /**
     * Filters to curated original songs; if the input pool has fewer than [minCount] clean tracks
     * (e.g. a very small local library), falls back safely to the original list so playback never breaks.
     */
    fun filterCuratedOrFallback(songs: List<Song>, minCount: Int = 1): List<Song> {
        val curated = filterCurated(songs)
        return if (curated.size >= minCount) curated else songs
    }
}
