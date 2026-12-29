package com.saurav.pixelmusic.data.model

import androidx.compose.runtime.Immutable

@Immutable
enum class HomeSection(
    val id: String,
    val title: String,
    val offlineTitle: String = title,
    val ytmOnly: Boolean = false,
) {
    QUICK_PICKS(
        id = "quick_picks",
        title = "Quick Picks",
        offlineTitle = "Picked for You",
    ),
    YOUR_MIX(
        id = "your_mix",
        title = "Your Mix",
    ),
    DAILY_MIX(
        id = "daily_mix",
        title = "Daily Mix",
    ),
    RECENTLY_PLAYED(
        id = "recently_played",
        title = "Recently Played",
    ),
    QUEUE_HISTORY(
        id = "queue_history",
        title = "Queue history",
    ),
    FAVORITE_ARTIST_RELEASES(
        id = "favorite_artist_releases",
        title = "New Releases",
        ytmOnly = true,
    ),
    PIXEL_WRAPPED(
        id = "pixel_wrapped",
        title = "PixelWrapped",
    ),
    LISTENING_STATS(
        id = "listening_stats",
        title = "Listening stats",
    );

    fun displayTitle(isOffline: Boolean): String = if (isOffline) offlineTitle else title

    companion object {
        fun available(isOffline: Boolean): List<HomeSection> =
            entries.filter { !isOffline || !it.ytmOnly }

        fun fromId(id: String): HomeSection? =
            entries.firstOrNull { it.id == id }

        fun normalizeOrder(savedIds: List<String>, isOffline: Boolean): List<HomeSection> {
            val allowed = available(isOffline)
            val allowedSet = allowed.toSet()
            val result = ArrayList<HomeSection>(allowed.size)
            for (raw in savedIds) {
                val section = fromId(raw)
                if (section != null && section in allowedSet && section !in result) {
                    result.add(section)
                }
            }
            for (section in allowed) {
                if (section !in result) {
                    result.add(section)
                }
            }
            return result
        }
    }
}
