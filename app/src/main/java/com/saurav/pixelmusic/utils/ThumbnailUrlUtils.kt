package com.saurav.pixelmusic.utils

import coil3.size.Dimension
import coil3.size.Size
import com.saurav.pixelmusic.data.preferences.AlbumArtQuality

object ThumbnailUrlUtils {

    const val DEFAULT_ORIGINAL_SIZE = 720

    /**
     * Canonical CDN size & aspect-ratio buckets inspired by YouTube Music's image pipeline.
     * Snapping measured Compose layout bounds into a small set of buckets keeps disk & memory
     * cache hit rates high while requesting exact aspect ratios and minimal WebP payloads.
     */
    enum class ArtworkBucket(
        val widthPx: Int,
        val heightPx: Int,
        val useSmartCrop: Boolean,
        val tag: String
    ) {
        /** Compact list rows (~40-56dp, 1:1 square) */
        LIST_COMPACT(160, 160, false, "160x160"),
        /** Standard list items & mini-player (~56-80dp, 1:1 square) */
        LIST_STANDARD(226, 226, false, "226x226"),
        /** Grid / carousel / showcase square cards (~120-180dp, 1:1 square) */
        CARD_SQUARE(360, 360, false, "360x360"),
        /** Large square cards / album & playlist headers (~180-280dp, 1:1 square) */
        CARD_LARGE(544, 544, false, "544x544"),
        /** Full-resolution square (Now Playing, AOD, Share, Lockscreen) */
        FULL_SQUARE(720, 720, false, "720x720"),
        /** 16:9 landscape cards (videos, podcasts, wide showcase tiles) */
        LANDSCAPE_CARD(480, 270, true, "480x270"),
        /** 16:9 high-res banners / artist headers / hero showcases */
        LANDSCAPE_BANNER(960, 540, true, "960x540"),
        /** Portrait cards (3:4 / 2:3 editorial or mood tiles) */
        PORTRAIT_CARD(360, 480, true, "360x480")
    }

    private val GOOGLE_EQUALS_SIZE_REGEX = Regex("=[ws]\\d+.*")
    private val GOOGLE_SLASH_SIZE_REGEX = Regex("/(?:w\\d+-h\\d+|s\\d+)(?:-[a-zA-Z0-9]+)*$")
    private val YT_VIDEO_ID_REGEX = Regex("(?:/vi(?:_webp)?/)([a-zA-Z0-9_-]{6,20})")

    private fun hasGoogleSlashSizeSegment(urlWithoutEquals: String): Boolean {
        val afterScheme = urlWithoutEquals.substringAfter("://", "")
        return afterScheme.count { it == '/' } >= 2 &&
            GOOGLE_SLASH_SIZE_REGEX.containsMatchIn(urlWithoutEquals)
    }

    private fun isYouTubeThumbnailHost(url: String): Boolean {
        return url.contains("ytimg.com", ignoreCase = true) ||
            url.contains("img.youtube.com", ignoreCase = true)
    }

    private fun isGoogleContentHost(url: String): Boolean {
        return url.contains("googleusercontent.com", ignoreCase = true) ||
            url.contains("ggpht.com", ignoreCase = true)
    }

    fun extractYouTubeVideoIdFromArtworkUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val clean = url.substringBefore("?")
        YT_VIDEO_ID_REGEX.find(clean)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let {
            return it
        }
        if (clean.contains("/vi/") || clean.contains("/vi_webp/")) {
            val id = clean.substringAfter("/vi/").substringAfter("/vi_webp/").substringBefore("/")
            if (id.isNotBlank() && !id.contains("http")) return id
        }
        return null
    }

    /**
     * Resolves the effective quality based on network status and user preferences.
     */
    fun getEffectiveQuality(
        isMetered: Boolean,
        qualityWifi: AlbumArtQuality,
        qualityMobile: AlbumArtQuality,
        performanceMode: Boolean
    ): AlbumArtQuality {
        return if (isMetered) qualityMobile else qualityWifi
    }

    /**
     * Inspects Coil's measured layout [measuredSize] (width, height, and aspect ratio) and
     * snaps it to the nearest canonical [ArtworkBucket] while respecting [quality].
     */
    fun resolveBucket(
        measuredSize: Size?,
        quality: AlbumArtQuality,
        isHighResSurface: Boolean = false
    ): ArtworkBucket {
        if (isHighResSurface && quality == AlbumArtQuality.HIGH) {
            val w = (measuredSize?.width as? Dimension.Pixels)?.px
            val h = (measuredSize?.height as? Dimension.Pixels)?.px
            if (w != null && h != null && w > 0 && h > 0) {
                val ratio = w.toFloat() / h.toFloat()
                if (ratio >= 1.35f) return ArtworkBucket.LANDSCAPE_BANNER
            }
            return ArtworkBucket.FULL_SQUARE
        }

        val w = (measuredSize?.width as? Dimension.Pixels)?.px
        val h = (measuredSize?.height as? Dimension.Pixels)?.px
        if (w == null || h == null || w <= 0 || h <= 0) {
            return if (quality == AlbumArtQuality.LOW) ArtworkBucket.CARD_SQUARE else ArtworkBucket.FULL_SQUARE
        }

        val ratio = w.toFloat() / h.toFloat()
        return when {
            ratio >= 1.35f -> {
                if (w <= 560 || (quality == AlbumArtQuality.LOW && w <= 720)) {
                    ArtworkBucket.LANDSCAPE_CARD
                } else {
                    ArtworkBucket.LANDSCAPE_BANNER
                }
            }
            ratio <= 0.78f -> ArtworkBucket.PORTRAIT_CARD
            else -> {
                val maxDim = maxOf(w, h)
                val cappedDim = if (quality == AlbumArtQuality.LOW) {
                    minOf(maxDim, AlbumArtQuality.LOW.maxSize)
                } else {
                    maxDim
                }
                when {
                    cappedDim <= 160 -> ArtworkBucket.LIST_COMPACT
                    cappedDim <= 240 -> ArtworkBucket.LIST_STANDARD
                    cappedDim <= 400 -> ArtworkBucket.CARD_SQUARE
                    cappedDim <= 600 -> ArtworkBucket.CARD_LARGE
                    else -> ArtworkBucket.FULL_SQUARE
                }
            }
        }
    }

    private fun resolveQualityTag(url: String, explicitQuality: AlbumArtQuality?): Int {
        if (explicitQuality != null) return explicitQuality.maxSize
        return when {
            url.contains("=w360") || url.contains("=s360") || url.contains("/w360") ||
                url.contains("hqdefault") || url.contains("mqdefault") -> AlbumArtQuality.LOW.maxSize
            url.contains("=w720") || url.contains("=s720") || url.contains("/w720") ||
                url.contains("maxresdefault") || url.contains("sddefault") || url.contains("hq720") -> AlbumArtQuality.HIGH.maxSize
            else -> com.saurav.pixelmusic.presentation.components.SmartImageCache.getEffectiveQuality().maxSize
        }
    }

    private fun canonicalBaseKey(url: String): String {
        if (isGoogleContentHost(url)) {
            val clean = url.substringBefore("?")
            val withoutEquals = if (GOOGLE_EQUALS_SIZE_REGEX.containsMatchIn(clean)) {
                clean.replace(GOOGLE_EQUALS_SIZE_REGEX, "")
            } else if (clean.substringAfterLast("/").contains("=")) {
                clean.substringBeforeLast("=")
            } else {
                clean
            }
            return if (hasGoogleSlashSizeSegment(withoutEquals)) {
                withoutEquals.replace(GOOGLE_SLASH_SIZE_REGEX, "")
            } else {
                withoutEquals
            }
        }

        if (isYouTubeThumbnailHost(url)) {
            val videoId = extractYouTubeVideoIdFromArtworkUrl(url)
            if (!videoId.isNullOrBlank()) {
                return "yt_thumb_$videoId"
            }
            return url.substringBefore("?")
        }

        return url.substringBefore("?")
    }

    private fun bucketKeySuffix(bucket: ArtworkBucket): String {
        return when (bucket) {
            ArtworkBucket.CARD_SQUARE -> "q${AlbumArtQuality.LOW.maxSize}"
            ArtworkBucket.FULL_SQUARE -> "q${AlbumArtQuality.HIGH.maxSize}"
            else -> "b${bucket.tag}"
        }
    }

    /**
     * Bucket-aware canonical cache key so each size/aspect-ratio bucket shares one disk & memory entry.
     * Preserves `_q360` (CARD_SQUARE) and `_q720` (FULL_SQUARE) for seamless reuse with Now Playing,
     * Notification, Lockscreen, AOD, and Palette extraction.
     */
    fun getCanonicalArtworkDiskCacheKey(
        url: String?,
        bucket: ArtworkBucket
    ): String? {
        if (url.isNullOrBlank()) return null
        if (LocalArtworkUri.isLocalArtworkUri(url) ||
            url.startsWith("content://") ||
            url.startsWith("file://") ||
            url.startsWith("android.resource://")
        ) {
            return url
        }
        return "${canonicalBaseKey(url)}_${bucketKeySuffix(bucket)}"
    }

    /**
     * Extracts a stable, quality-aware canonical cache key for an artwork URL.
     * Ensures that Mini Player, Now Playing (Default, Immersive, Extended, Complex),
     * Lockscreen, Notification, AOD, Palette color extraction, and widgets all share
     * the exact same disk & memory cache entry for a given track at the selected quality,
     * downloading artwork only once per song while respecting 360p vs 720p settings.
     */
    fun getCanonicalArtworkDiskCacheKey(
        url: String?,
        quality: AlbumArtQuality? = null
    ): String? {
        if (url.isNullOrBlank()) return null
        if (LocalArtworkUri.isLocalArtworkUri(url) ||
            url.startsWith("content://") ||
            url.startsWith("file://") ||
            url.startsWith("android.resource://")
        ) {
            return url
        }

        val qTag = resolveQualityTag(url, quality)
        return "${canonicalBaseKey(url)}_q$qTag"
    }

    /**
     * Returns a shared canonical MemoryCache key string.
     * When [targetSize] matches the active quality's full target size (or Size.ORIGINAL),
     * returns [canonicalDiskKey] directly so MiniPlayer, Now Playing, Lock Screen,
     * Notification, and Palette Color Extraction share the exact same decoded Bitmap in RAM.
     */
    fun getCanonicalMemoryCacheKey(
        canonicalDiskKey: String,
        targetSize: Size,
        quality: AlbumArtQuality = com.saurav.pixelmusic.presentation.components.SmartImageCache.getEffectiveQuality()
    ): String {
        if (targetSize == Size.ORIGINAL) return canonicalDiskKey
        val width = (targetSize.width as? Dimension.Pixels)?.px
        val height = (targetSize.height as? Dimension.Pixels)?.px
        if (width != null && height != null) {
            if (width >= quality.maxSize && height >= quality.maxSize) {
                return canonicalDiskKey
            }
            return "${canonicalDiskKey}_${width}x${height}"
        }
        return canonicalDiskKey
    }

    /**
     * Transforms an image/artwork URL to match the specified [bucket] and format (WebP by default).
     * - Google/YTM CDN (`googleusercontent.com` / `ggpht.com`): uses `-rw` (WebP) and `-p` smart-crop
     *   for non-square aspect ratios (16:9 landscape, 3:4 portrait).
     * - YouTube video thumbnails (`ytimg.com`): uses `/vi_webp/<id>/<res>.webp` with resolution matched
     *   to the bucket.
     */
    fun optimizeArtworkUrl(
        url: String?,
        bucket: ArtworkBucket,
        preferWebp: Boolean = true
    ): String? {
        if (url.isNullOrBlank()) return url
        if (LocalArtworkUri.isLocalArtworkUri(url) ||
            url.startsWith("content://") ||
            url.startsWith("file://") ||
            url.startsWith("android.resource://")
        ) {
            return url
        }

        val transformed = if (url.startsWith("//")) "https:$url" else url

        // 1. Google User Content / ggpht (Album covers, playlists, artist images, banners)
        if (isGoogleContentHost(transformed)) {
            val clean = transformed.substringBefore("?")
            val cropFlag = if (bucket.useSmartCrop) "-p" else ""
            val formatFlag = if (preferWebp) "-rw" else "-rj"
            val params = "w${bucket.widthPx}-h${bucket.heightPx}${cropFlag}-l90${formatFlag}"
            return when {
                GOOGLE_EQUALS_SIZE_REGEX.containsMatchIn(clean) ->
                    clean.replace(GOOGLE_EQUALS_SIZE_REGEX, "=$params")
                hasGoogleSlashSizeSegment(clean) ->
                    clean.replace(GOOGLE_SLASH_SIZE_REGEX, "/$params")
                clean.substringAfterLast("/").contains("=") ->
                    clean.substringBeforeLast("=") + "=$params"
                else -> "$clean=$params"
            }
        }

        // 2. YouTube Video Thumbnails (ytimg.com / img.youtube.com)
        if (isYouTubeThumbnailHost(transformed)) {
            val videoId = extractYouTubeVideoIdFromArtworkUrl(transformed) ?: return transformed
            val ytRes = when (bucket) {
                ArtworkBucket.LIST_COMPACT, ArtworkBucket.LIST_STANDARD -> "mqdefault"
                ArtworkBucket.CARD_SQUARE, ArtworkBucket.LANDSCAPE_CARD, ArtworkBucket.PORTRAIT_CARD -> "hqdefault"
                ArtworkBucket.CARD_LARGE, ArtworkBucket.FULL_SQUARE, ArtworkBucket.LANDSCAPE_BANNER -> "maxresdefault"
            }
            return if (preferWebp) {
                "https://i.ytimg.com/vi_webp/$videoId/$ytRes.webp"
            } else {
                "https://i.ytimg.com/vi/$videoId/$ytRes.jpg"
            }
        }

        return transformed
    }

    /**
     * Transforms an image/artwork URL to match the specified [quality] setting using WebP.
     */
    fun optimizeArtworkUrl(url: String?, quality: AlbumArtQuality): String? {
        val bucket = when (quality) {
            AlbumArtQuality.LOW -> ArtworkBucket.CARD_SQUARE
            AlbumArtQuality.HIGH -> ArtworkBucket.FULL_SQUARE
        }
        return optimizeArtworkUrl(url, bucket, preferWebp = true)
    }

    /**
     * Ordered list of fallback URLs in case a WebP or high-res thumbnail returns HTTP 404.
     * Transparently steps down resolution and falls back from WebP to JPEG when needed.
     */
    fun getFallbackArtworkUrls(url: String?): List<String> {
        if (url.isNullOrBlank()) return emptyList()

        // Defensive WebP -> JPEG fallback for Google CDN URLs
        if (isGoogleContentHost(url) && url.contains("-rw")) {
            return listOf(url.replace("-rw", "-rj"))
        }

        // YouTube vi_webp -> lower-res WebP -> JPEG fallback chain
        if (url.contains("/vi_webp/") && url.endsWith(".webp", ignoreCase = true)) {
            val jpgBase = url.replace("/vi_webp/", "/vi/").replace(".webp", ".jpg", ignoreCase = true)
            return when {
                url.contains("maxresdefault") -> listOf(
                    url.replace("maxresdefault", "sddefault"),
                    url.replace("maxresdefault", "hqdefault"),
                    jpgBase.replace("maxresdefault", "hqdefault")
                )
                url.contains("sddefault") -> listOf(
                    url.replace("sddefault", "hqdefault"),
                    jpgBase.replace("sddefault", "hqdefault")
                )
                url.contains("mqdefault") -> listOf(
                    jpgBase,
                    jpgBase.replace("mqdefault", "hqdefault")
                )
                else -> listOf(jpgBase)
            }
        }

        // Legacy JPEG fallback chain
        return when {
            url.contains("maxresdefault") -> listOf(
                url.replace("maxresdefault", "sddefault"),
                url.replace("maxresdefault", "hqdefault")
            )
            url.contains("sddefault") -> listOf(
                url.replace("sddefault", "hqdefault")
            )
            else -> emptyList()
        }
    }

    /**
     * Fallback URL in case maxresdefault or WebP returns HTTP 404.
     */
    fun getFallbackArtworkUrl(url: String?): String? {
        return getFallbackArtworkUrls(url).firstOrNull()
    }
}
