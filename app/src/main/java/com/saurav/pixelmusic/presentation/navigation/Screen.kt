package com.saurav.pixelmusic.presentation.navigation

import android.net.Uri
import androidx.compose.runtime.Immutable


@Immutable
sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Search : Screen("search")
    object Library : Screen("library")
    object Explore : Screen("explore")
    object Settings : Screen("settings")
    object SettingsSearch : Screen("settings_search")
    object Accounts : Screen("settings_accounts")
    object PixelJamSettings : Screen("pixeljam_settings")
    object Profile : Screen("user_profile")
    object Equalizer : Screen("equalizer") {
        const val ROUTE_PATTERN = "equalizer?highlight={highlight}"
        fun createRouteWithHighlight(highlightTitle: String) =
            "equalizer?highlight=${Uri.encode(highlightTitle)}"
    }
    object AudioLabEq : Screen("audiolab_eq") {
        const val ROUTE_PATTERN = "audiolab_eq?highlight={highlight}"
        fun createRouteWithHighlight(highlightTitle: String) =
            "audiolab_eq?highlight=${Uri.encode(highlightTitle)}"
    }
    object AudioLabFx : Screen("audiolab_fx") {
        const val ROUTE_PATTERN = "audiolab_fx?highlight={highlight}"
        fun createRouteWithHighlight(highlightTitle: String) =
            "audiolab_fx?highlight=${Uri.encode(highlightTitle)}"
    }
    object AudioLabStage : Screen("audiolab_stage") {
        const val ROUTE_PATTERN = "audiolab_stage?highlight={highlight}"
        fun createRouteWithHighlight(highlightTitle: String) =
            "audiolab_stage?highlight=${Uri.encode(highlightTitle)}"
    }
    object AudioLabPass : Screen("audiolab_pass") {
        const val ROUTE_PATTERN = "audiolab_pass?highlight={highlight}"
        fun createRouteWithHighlight(highlightTitle: String) =
            "audiolab_pass?highlight=${Uri.encode(highlightTitle)}"
    }

    object SettingsCategory : Screen("settings_category/{categoryId}?highlight={highlight}") {
        fun createRoute(categoryId: String) = "settings_category/${Uri.encode(categoryId)}"
        fun createRouteWithHighlight(categoryId: String, highlightTitle: String) =
            "settings_category/${Uri.encode(categoryId)}?highlight=${Uri.encode(highlightTitle)}"
    }

    object PaletteStyle : Screen("palette_style_settings")
    object MotionCurves : Screen("motion_curves")
    object Experimental : Screen("experimental_settings")
    object MusicLiveWallpaper : Screen("music_live_wallpaper")
    object WidgetStudio : Screen("widget_studio")
    object PlaylistDetail : Screen("playlist_detail/{playlistId}") {
        fun createRoute(playlistId: String) = "playlist_detail/${Uri.encode(playlistId)}"
    }

    object SmartMix : Screen("smart_mix")
    object YtmMix : Screen("ytm_mix")

    object DailyMixScreen : Screen("daily_mix")
    object RecentlyPlayed : Screen("recently_played")
    object QuickPicksAll : Screen("quick_picks_all")
    object CustomizeHome : Screen("customize_home")
    object QueueHistoryDetail : Screen("queue_history_detail/{entryId}") {
        fun createRoute(entryId: String) = "queue_history_detail/${Uri.encode(entryId)}"
    }
    object Stats : Screen("stats")
    object WrappedHub : Screen("wrapped_hub")
    object Wrapped : Screen("wrapped?year={year}&periodId={periodId}") {
        fun createRoute(year: Int? = null, periodId: String? = null): String {
            val params = buildList {
                if (year != null) add("year=$year")
                if (!periodId.isNullOrBlank()) add("periodId=${Uri.encode(periodId)}")
            }
            return if (params.isEmpty()) "wrapped" else "wrapped?${params.joinToString("&")}"
        }
    }
    object DJSpace : Screen("dj_space")

    object AlbumDetail : Screen("album_detail/{albumId}") {
        fun createRoute(albumId: Long) = "album_detail/$albumId"
        fun createRoute(albumId: String) = "album_detail/${Uri.encode(albumId)}"
    }

    object ArtistDetail : Screen("artist_detail/{artistId}") {
        fun createRoute(artistId: Long) = "artist_detail/$artistId"
        fun createRoute(artistId: String) = "artist_detail/${Uri.encode(artistId)}"
    }

    object ArtistAlbumsAll : Screen("artist_albums_all/{artistId}/{type}") {
        fun createRoute(artistId: String, type: String) =
            "artist_albums_all/${Uri.encode(artistId)}/${Uri.encode(type)}"
    }

    object ArtistSongsAll : Screen("artist_songs_all/{artistId}") {
        fun createRoute(artistId: String) = "artist_songs_all/${Uri.encode(artistId)}"
    }

    object EditTransition : Screen("edit_transition?playlistId={playlistId}") {
        fun createRoute(playlistId: String?) =
            if (playlistId != null) "edit_transition?playlistId=${Uri.encode(playlistId)}" else "edit_transition"
    }

    object Activity : Screen("activity")
    object About : Screen("about")
    object EasterEgg : Screen("easter_egg")

    object NewReleases : Screen("new_releases")
    object Charts : Screen("charts")
    object MoodsAndGenres : Screen("moods_and_genres")
    object MoodDetail : Screen("mood_detail/{title}?browseId={browseId}&params={params}") {
        fun createRoute(title: String, browseId: String = "FEmusic_moods_and_genre_category", params: String? = null): String {
            val encTitle = Uri.encode(title)
            val encBrowseId = Uri.encode(browseId)
            val encParams = if (!params.isNullOrEmpty()) Uri.encode(params) else ""
            return "mood_detail/$encTitle?browseId=$encBrowseId&params=$encParams"
        }
    }
    object Podcasts : Screen("podcasts")

    object ArtistSettings : Screen("artist_settings")
    object DelimiterConfig : Screen("delimiter_config")
    object WordDelimiterConfig : Screen("word_delimiter_config")
    object DeviceCapabilities : Screen("device_capabilities")
    object FeatureCompatibility : Screen("feature_compatibility")
    object YoutubeAuth : Screen("youtube_auth?addAccount={addAccount}") {
        fun createRoute(addAccount: Boolean = false) = "youtube_auth?addAccount=$addAccount"
    }
}
