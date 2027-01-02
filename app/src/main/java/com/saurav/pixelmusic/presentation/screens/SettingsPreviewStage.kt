package com.saurav.pixelmusic.presentation.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.saurav.pixelmusic.BottomNavItem
import com.saurav.pixelmusic.BuildConfig
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.LibraryTabId
import com.saurav.pixelmusic.data.model.Lyrics
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.model.SyncedLine
import com.saurav.pixelmusic.data.model.SyncedWord
import com.saurav.pixelmusic.data.model.toLibraryTabIdOrNull
import com.saurav.pixelmusic.data.preferences.AiGenerationAnimationStyle
import com.saurav.pixelmusic.data.preferences.AppBackgroundStyle
import com.saurav.pixelmusic.data.preferences.CarouselStyle
import com.saurav.pixelmusic.data.preferences.CollageMotion
import com.saurav.pixelmusic.data.preferences.CollagePattern
import com.saurav.pixelmusic.data.preferences.CollageSpacing
import com.saurav.pixelmusic.data.preferences.FullPlayerLoadingTweaks
import com.saurav.pixelmusic.data.preferences.LaunchTab
import com.saurav.pixelmusic.data.preferences.LibraryNavigationMode
import com.saurav.pixelmusic.data.preferences.NavBarStyle
import com.saurav.pixelmusic.data.preferences.PlayerDesignStyle
import com.saurav.pixelmusic.data.preferences.ThemePreference
import com.saurav.pixelmusic.lyrics.PixelMusicLyricsStyle
import com.saurav.pixelmusic.presentation.components.AiLibraryIndicatorsAnimation
import com.saurav.pixelmusic.presentation.components.AlbumArtCollage
import com.saurav.pixelmusic.presentation.components.EnergyShaderStage
import com.saurav.pixelmusic.presentation.components.collage.ExpressiveCollageFrame
import com.saurav.pixelmusic.presentation.components.LocalDisableMarquee
import com.saurav.pixelmusic.presentation.components.LocalMaterialTheme
import com.saurav.pixelmusic.presentation.components.PlayerInternalNavigationBar
import com.saurav.pixelmusic.presentation.components.PlayerInternalNavigationRail
import com.saurav.pixelmusic.presentation.components.SyncedLyricsList
import com.saurav.pixelmusic.presentation.components.ThinkingOrb
import com.saurav.pixelmusic.presentation.components.TopHalfBackgroundLayer
import com.saurav.pixelmusic.presentation.components.lyrics.PixelMusicSyncedLyricsView
import com.saurav.pixelmusic.presentation.components.player.FullPlayerContent
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.viewmodel.PlayerSheetState
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import com.saurav.pixelmusic.ui.theme.LocalPixelMusicDarkTheme
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
private fun rememberDefaultPreviewArtUri(): String {
    val context = LocalContext.current
    return remember(context.packageName) {
        "android.resource://${context.packageName}/${R.drawable.preview_ocean_eyes}"
    }
}

@Composable
private fun rememberDefaultPreviewSong(): Song {
    val artUri = rememberDefaultPreviewArtUri()
    return remember(artUri) {
        Song.emptySong().copy(
            id = "preview_ocean_eyes",
            title = "ocean eyes",
            artist = "Billie Eilish",
            album = "dont smile at me",
            duration = 200_000L,
            albumArtUriString = artUri,
            mimeType = "audio/mp4",
            bitrate = 320_000
        )
    }
}

@Composable
private fun rememberOceanEyesColorScheme(
    isDark: Boolean,
    base: androidx.compose.material3.ColorScheme
): androidx.compose.material3.ColorScheme = remember(isDark, base) {
    if (isDark) {
        base.copy(
            primary = Color(0xFFFFB59A),
            onPrimary = Color(0xFF551D05),
            primaryContainer = Color(0xFF3E1C12),
            onPrimaryContainer = Color(0xFFFFDCCF),
            secondary = Color(0xFFE7BDB0),
            onSecondary = Color(0xFF442A20),
            secondaryContainer = Color(0xFF5D3F35),
            onSecondaryContainer = Color(0xFFFFDCCF),
            tertiary = Color(0xFFD6C68D),
            onTertiary = Color(0xFF393005),
            tertiaryContainer = Color(0xFF51461A),
            onTertiaryContainer = Color(0xFFF3E2A7),
            background = Color(0xFF1A110E),
            onBackground = Color(0xFFF0DED7),
            surface = Color(0xFF261510),
            onSurface = Color(0xFFF0DED7),
            surfaceVariant = Color(0xFF53433E),
            onSurfaceVariant = Color(0xFFD8C2BA),
            surfaceContainerLowest = Color(0xFF140C09),
            surfaceContainerLow = Color(0xFF231916),
            surfaceContainer = Color(0xFF271D1A),
            surfaceContainerHigh = Color(0xFF322724),
            surfaceContainerHighest = Color(0xFF3D322E)
        )
    } else {
        base.copy(
            primary = Color(0xFF8B4324),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFDCCF),
            onPrimaryContainer = Color(0xFF3A1202),
            secondary = Color(0xFF77574B),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFEDE6),
            onSecondaryContainer = Color(0xFF2C160D),
            tertiary = Color(0xFF6A5E2F),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFF3E2A7),
            onTertiaryContainer = Color(0xFF221B00),
            background = Color(0xFFFFF8F6),
            onBackground = Color(0xFF231916),
            surface = Color(0xFFFFDCCF),
            onSurface = Color(0xFF231916),
            surfaceVariant = Color(0xFFF5DDD5),
            onSurfaceVariant = Color(0xFF53433E),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFFF1EC),
            surfaceContainer = Color(0xFFFCEAE3),
            surfaceContainerHigh = Color(0xFFF6E4DD),
            surfaceContainerHighest = Color(0xFFF0DED7)
        )
    }
}

/**
 * Measures [content] at full phone/component dimensions ([virtualWidth] x [virtualHeight])
 * and scales it smoothly onto the GPU layer inside a borderless, cleanly rounded frame.
 */
@Composable
private fun ScaledLiveViewport(
    virtualWidth: Dp,
    virtualHeight: Dp,
    maxPreviewHeight: Dp = 520.dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 32.dp,
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val availWidth = maxWidth.coerceAtLeast(140.dp)
        val availHeight = minOf(maxHeight, maxPreviewHeight).coerceAtLeast(140.dp)
        val scale = min(
            availWidth.value / virtualWidth.value,
            availHeight.value / virtualHeight.value
        ).coerceIn(0.18f, 1.0f)

        val targetWidth = virtualWidth * scale
        val targetHeight = virtualHeight * scale
        val shape = RoundedCornerShape(cornerRadius)

        Surface(
            color = containerColor,
            shape = shape,
            shadowElevation = 0.dp,
            modifier = Modifier
                .width(targetWidth)
                .height(targetHeight)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            Layout(
                content = {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            ) { measurables, _ ->
                val vWidthPx = virtualWidth.roundToPx().coerceAtLeast(1)
                val vHeightPx = virtualHeight.roundToPx().coerceAtLeast(1)
                val tWidthPx = (vWidthPx * scale).roundToInt().coerceAtLeast(1)
                val tHeightPx = (vHeightPx * scale).roundToInt().coerceAtLeast(1)

                val placeables = measurables.map {
                    it.measure(Constraints.fixed(vWidthPx, vHeightPx))
                }
                layout(tWidthPx, tHeightPx) {
                    placeables.forEach { placeable ->
                        placeable.placeRelativeWithLayer(0, 0) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Unframed live animation preview for the Blob Animation Style bottom sheet.
 * Uses the exact real animation composables rendered in AI generation and music recognition.
 */
@Composable
fun BlobAnimationStylePreview(
    styleKey: String,
    heroArtworkUris: List<String>
) {
    val style = runCatching { AiGenerationAnimationStyle.valueOf(styleKey) }
        .getOrDefault(AiGenerationAnimationStyle.DEFAULT)
    val defaultArtUri = rememberDefaultPreviewArtUri()
    val previewArtUris = remember(defaultArtUri) { listOf(defaultArtUri) }

    Box(
        modifier = Modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            AiGenerationAnimationStyle.DEFAULT -> {
                AiLibraryIndicatorsAnimation(
                    isGenerating = true,
                    heroArtworkUris = previewArtUris,
                    modifier = Modifier.size(196.dp)
                )
            }
            AiGenerationAnimationStyle.THINKING_ORBS -> {
                ThinkingOrb(
                    size = 196.dp,
                    modifier = Modifier.size(196.dp)
                )
            }
            AiGenerationAnimationStyle.ENERGY_SHADER -> {
                EnergyShaderStage(
                    isGenerating = true,
                    modifier = Modifier.size(196.dp)
                )
            }
        }
    }
}

/**
 * Live scaled copy of the real [FullPlayerContent] showing Album Art vs. System Dynamic colors,
 * sized generously to take advantage of the open space above the 2-option Player Theme sheet.
 */
@Composable
fun PlayerThemePreview(
    themeKey: String,
    playerViewModel: PlayerViewModel
) {
    val isDark = LocalPixelMusicDarkTheme.current
    val systemScheme = MaterialTheme.colorScheme
    val oceanEyesScheme = rememberOceanEyesColorScheme(isDark = isDark, base = systemScheme)
    val isAlbumTheme = themeKey == ThemePreference.ALBUM_ART
    val targetScheme = if (isAlbumTheme) oceanEyesScheme else systemScheme

    RealFullPlayerPreviewStage(
        playerViewModel = playerViewModel,
        targetColorScheme = targetScheme,
        designStyleOverride = null,
        maxPreviewHeight = 520.dp
    )
}

/**
 * Live scaled copy of the real [FullPlayerContent] for all 7 [PlayerDesignStyle] layouts.
 * Designed to sit generously beside the compact option list in side-by-side mode.
 */
@Composable
fun PlayerDesignStylePreview(
    styleKey: String,
    playerViewModel: PlayerViewModel
) {
    val style = runCatching { PlayerDesignStyle.valueOf(styleKey) }
        .getOrDefault(PlayerDesignStyle.DEFAULT)
    val isDark = LocalPixelMusicDarkTheme.current
    val systemScheme = MaterialTheme.colorScheme
    val targetScheme = rememberOceanEyesColorScheme(isDark = isDark, base = systemScheme)

    RealFullPlayerPreviewStage(
        playerViewModel = playerViewModel,
        targetColorScheme = targetScheme,
        designStyleOverride = style,
        maxPreviewHeight = 520.dp
    )
}

@Composable
private fun RealFullPlayerPreviewStage(
    playerViewModel: PlayerViewModel,
    targetColorScheme: androidx.compose.material3.ColorScheme,
    designStyleOverride: PlayerDesignStyle?,
    maxPreviewHeight: Dp
) {
    val stableState by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
    val storedDesignStyle by playerViewModel.playerDesignStyle.collectAsStateWithLifecycle()
    val effectiveStyle = designStyleOverride ?: storedDesignStyle

    val previewSong = rememberDefaultPreviewSong()
    val previewQueue = remember(previewSong) {
        persistentListOf(previewSong)
    }
    val previewCarouselStyle by playerViewModel.carouselStyle.collectAsStateWithLifecycle()

    val needsSampleLyrics = effectiveStyle == PlayerDesignStyle.LYRIC_STAGE
    val previewLyrics = remember {
        Lyrics(
            synced = PreviewSampleLyrics,
            plain = PreviewSampleLyrics.map { it.line },
            providerName = "PixelMusic"
        )
    }
    val lyricStagePositionFlow = remember { MutableStateFlow(6_570L) }
    LaunchedEffect(needsSampleLyrics) {
        if (!needsSampleLyrics) return@LaunchedEffect
        var elapsed = 6_570L
        while (true) {
            lyricStagePositionFlow.value = elapsed
            delay(33L)
            elapsed += 33L
            if (elapsed > 59_000L) elapsed = 0L
        }
    }

    val stageBgColor = when (effectiveStyle) {
        PlayerDesignStyle.IMMERSIVE_EXTENDED -> targetColorScheme.surface
        else -> targetColorScheme.primaryContainer
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    ScaledLiveViewport(
        virtualWidth = if (isLandscape) 820.dp else 390.dp,
        virtualHeight = if (isLandscape) 420.dp else 820.dp,
        maxPreviewHeight = maxPreviewHeight,
        cornerRadius = if (isLandscape) 24.dp else 32.dp,
        containerColor = stageBgColor
    ) {
        CompositionLocalProvider(
            LocalMaterialTheme provides targetColorScheme,
            LocalDisableMarquee provides true
        ) {
            MaterialTheme(
                colorScheme = targetColorScheme,
                typography = MaterialTheme.typography,
                shapes = MaterialTheme.shapes
            ) {
                Surface(
                    color = stageBgColor,
                    modifier = Modifier.fillMaxSize()
                ) {
                    FullPlayerContent(
                        currentSong = previewSong,
                        currentPlaybackQueue = previewQueue,
                        currentQueueSourceName = "Now Playing",
                        currentMediaItemIndex = 0,
                        isShuffleEnabled = stableState.isShuffleEnabled,
                        shuffleTransitionInProgress = false,
                        repeatMode = stableState.repeatMode,
                        allowRealtimeUpdates = false,
                        expansionFractionProvider = { 1f },
                        currentSheetState = PlayerSheetState.EXPANDED,
                        carouselStyle = previewCarouselStyle.ifBlank { CarouselStyle.NO_PEEK },
                        loadingTweaks = FullPlayerLoadingTweaks(),
                        isSheetDragGestureActive = false,
                        playerViewModel = playerViewModel,
                        currentPositionProvider = {
                            if (needsSampleLyrics) lyricStagePositionFlow.value
                            else 66_000L
                        },
                        isPlayingProvider = { needsSampleLyrics },
                        playWhenReadyProvider = { needsSampleLyrics },
                        isFavoriteProvider = { false },
                        repeatModeProvider = { stableState.repeatMode },
                        isShuffleEnabledProvider = { stableState.isShuffleEnabled },
                        totalDurationProvider = { previewSong.duration },
                        lyricsProvider = { previewLyrics },
                        isCastConnecting = false,
                        onPlayPause = {},
                        onSeek = {},
                        onNext = {},
                        onPrevious = {},
                        onCollapse = {},
                        onShowQueueClicked = {},
                        onQueueDragStart = {},
                        onQueueDrag = {},
                        onQueueRelease = { _, _ -> },
                        onShowCastClicked = {},
                        onShuffleToggle = {},
                        onRepeatToggle = {},
                        onFavoriteToggle = {},
                        designStyleOverride = designStyleOverride,
                        isPreview = true,
                        playbackPositionFlowOverride = if (needsSampleLyrics) lyricStagePositionFlow else null
                    )
                }
            }
        }
    }
}

/**
 * Live scaled copy of the real [TopHalfBackgroundLayer] over the app's real background color.
 */
@Composable
fun BackgroundWallpaperPreview(
    styleKey: String,
    playerViewModel: PlayerViewModel
) {
    val style = runCatching { AppBackgroundStyle.valueOf(styleKey) }
        .getOrDefault(AppBackgroundStyle.DEFAULT)
    val currentArtUri = rememberDefaultPreviewArtUri()
    val scheme = MaterialTheme.colorScheme

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    ScaledLiveViewport(
        virtualWidth = if (isLandscape) 640.dp else 390.dp,
        virtualHeight = if (isLandscape) 400.dp else 640.dp,
        maxPreviewHeight = 360.dp,
        cornerRadius = if (isLandscape) 24.dp else 32.dp,
        containerColor = scheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
        ) {
            TopHalfBackgroundLayer(
                userPreferencesRepository = playerViewModel.userPreferencesRepository,
                currentArtUri = currentArtUri,
                styleOverride = style,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = scheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_music_note_24),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "PixelMusic",
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = scheme.onSurface
                            )
                        }
                    }
                    Surface(
                        color = scheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_settings_24),
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Quick Picks",
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    color = scheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(2) {
                        Surface(
                            color = scheme.surfaceContainerHigh.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(160.dp)
                        ) {}
                    }
                }
            }
        }
    }
}

private val PreviewSampleLyrics: List<SyncedLine> = listOf(
    SyncedLine(
        time = 0,
        line = "i've been watching you for some time",
        words = listOf(
            SyncedWord(0, "i've", true, 530),
            SyncedWord(530, "been", true, 1160),
            SyncedWord(1160, "watching", true, 2450),
            SyncedWord(2450, "you", true, 3300),
            SyncedWord(3300, "for", true, 3900),
            SyncedWord(3900, "some", true, 4530),
            SyncedWord(4530, "time", true, 5600)
        )
    ),
    SyncedLine(
        time = 6570,
        line = "can't stop staring at those ocean eyes",
        words = listOf(
            SyncedWord(6570, "can't", true, 7120),
            SyncedWord(7120, "stop", true, 7770),
            SyncedWord(7770, "staring", true, 9040),
            SyncedWord(9040, "at", true, 9480),
            SyncedWord(9480, "those", true, 9860),
            SyncedWord(9860, "ocean", true, 11240),
            SyncedWord(11240, "eyes", true, 12600)
        )
    ),
    SyncedLine(
        time = 13220,
        line = "burning cities and napalm skies",
        words = listOf(
            SyncedWord(13220, "burning", true, 14390),
            SyncedWord(14390, "cities", true, 15660),
            SyncedWord(15660, "and", true, 16440),
            SyncedWord(16440, "napalm", true, 17720),
            SyncedWord(17720, "skies", true, 19200)
        )
    ),
    SyncedLine(
        time = 19850,
        line = "fifteen flares inside those ocean eyes",
        words = listOf(
            SyncedWord(19850, "fifteen", true, 21000),
            SyncedWord(21000, "flares", true, 21850),
            SyncedWord(21850, "inside", true, 22730),
            SyncedWord(22730, "those", true, 23100),
            SyncedWord(23100, "ocean", true, 24350),
            SyncedWord(24350, "eyes", true, 25600)
        )
    ),
    SyncedLine(
        time = 26050,
        line = "your ocean eyes",
        words = listOf(
            SyncedWord(26050, "your", true, 26500),
            SyncedWord(26500, "ocean", true, 27760),
            SyncedWord(27760, "eyes", true, 28750)
        )
    ),
    SyncedLine(
        time = 29010,
        line = "no fair",
        words = listOf(
            SyncedWord(29010, "no", true, 29300),
            SyncedWord(29300, "fair", true, 31200)
        )
    ),
    SyncedLine(
        time = 35810,
        line = "you really know how to make me cry",
        words = listOf(
            SyncedWord(35810, "you", true, 36040),
            SyncedWord(36040, "really", true, 36400),
            SyncedWord(36400, "know", true, 36600),
            SyncedWord(36600, "how", true, 36820),
            SyncedWord(36820, "to", true, 37020),
            SyncedWord(37020, "make", true, 37420),
            SyncedWord(37420, "me", true, 37590),
            SyncedWord(37590, "cry", true, 38350)
        )
    ),
    SyncedLine(
        time = 38500,
        line = "when you gimme those ocean eyes",
        words = listOf(
            SyncedWord(38500, "when", true, 38800),
            SyncedWord(38800, "you", true, 38970),
            SyncedWord(38970, "gimme", true, 39370),
            SyncedWord(39370, "those", true, 39720),
            SyncedWord(39720, "ocean", true, 40930),
            SyncedWord(40930, "eyes", true, 42000)
        )
    ),
    SyncedLine(
        time = 42200,
        line = "i'm scared",
        words = listOf(
            SyncedWord(42200, "i'm", true, 42530),
            SyncedWord(42530, "scared", true, 44500)
        )
    ),
    SyncedLine(
        time = 49080,
        line = "i've never fallen from quite this high",
        words = listOf(
            SyncedWord(49080, "i've", true, 49270),
            SyncedWord(49270, "never", true, 49670),
            SyncedWord(49670, "fallen", true, 50090),
            SyncedWord(50090, "from", true, 50270),
            SyncedWord(50270, "quite", true, 50670),
            SyncedWord(50670, "this", true, 50850),
            SyncedWord(50850, "high", true, 51550)
        )
    ),
    SyncedLine(
        time = 51680,
        line = "falling into your ocean eyes",
        words = listOf(
            SyncedWord(51680, "falling", true, 52110),
            SyncedWord(52110, "into", true, 52500),
            SyncedWord(52500, "your", true, 52900),
            SyncedWord(52900, "ocean", true, 54130),
            SyncedWord(54130, "eyes", true, 55500)
        )
    ),
    SyncedLine(
        time = 55840,
        line = "those ocean eyes",
        words = listOf(
            SyncedWord(55840, "those", true, 56150),
            SyncedWord(56150, "ocean", true, 57500),
            SyncedWord(57500, "eyes", true, 58900)
        )
    )
)

/**
 * Unframed, floating live lyrics preview over a soft ambient colored glow (no fixed rectangle box).
 * Renders the exact [PixelMusicSyncedLyricsView] or [SyncedLyricsList] with feathered vertical fade edges.
 */
@Composable
fun LyricsStylePreview(
    styleKey: String,
    playerViewModel: PlayerViewModel
) {
    val style = PixelMusicLyricsStyle.fromName(styleKey)
    val isDark = LocalPixelMusicDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val lyricsScheme = rememberOceanEyesColorScheme(isDark = isDark, base = scheme)
    val solidSurfaceColor = lyricsScheme.primaryContainer
    val lyricsContentColor = lyricsScheme.onPrimaryContainer
    val lyricsAccentColor = lyricsScheme.primary

    val listState = rememberLazyListState()
    val positionFlow = remember { MutableStateFlow(6_570L) }

    LaunchedEffect(style) {
        var elapsed = 6_570L
        while (true) {
            positionFlow.value = elapsed
            delay(33L)
            elapsed += 33L
            if (elapsed > 59_000L) {
                elapsed = 0L
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Solid tonal rounded rectangle with infinite-edge Gaussian blur.
        // Generous horizontal/vertical inset inside the 310dp stage guarantees the blur tail
        // decays to 0% alpha completely inside the layer bounds (preventing edge clipping
        // while the bottom sheet opens/closes with graphicsLayer alpha < 1f).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(190.dp)
                    .blur(radius = 22.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    .background(
                        color = solidSurfaceColor,
                        shape = RoundedCornerShape(42.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.70f)
                    .height(166.dp)
                    .blur(radius = 10.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    .background(
                        color = solidSurfaceColor,
                        shape = RoundedCornerShape(34.dp)
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(216.dp)
                    .background(
                        color = solidSurfaceColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(44.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .height(186.dp)
                        .background(
                            color = solidSurfaceColor,
                            shape = RoundedCornerShape(34.dp)
                        )
                )
            }
        }

        // Floating real lyrics centered cleanly over the solid blurred rounded rectangle
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .height(230.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.16f to Color.Black,
                                0.84f to Color.Black,
                                1.0f to Color.Transparent
                            )
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            if (style == PixelMusicLyricsStyle.PIXELMUSIC) {
                SyncedLyricsList(
                    lines = PreviewSampleLyrics,
                    listState = listState,
                    playbackPositionFlow = positionFlow,
                    lyricsSyncOffset = 0,
                    positionOverrideMs = null,
                    accentColor = lyricsAccentColor,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = lyricsContentColor
                    ),
                    onLineClick = {},
                    highlightZoneFraction = 0.42f,
                    highlightOffsetDp = 0.dp,
                    autoscrollAnimationSpec = tween(420),
                    useAnimatedLyrics = true,
                    animatedLyricsBlurEnabled = true,
                    animatedLyricsBlurStrength = 2.5f,
                    immersiveMode = false,
                    lyricsAlignment = "left",
                    showTranslation = false,
                    showRomanization = false,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp)
                )
            } else {
                PixelMusicSyncedLyricsView(
                    lines = PreviewSampleLyrics,
                    listState = listState,
                    playbackPositionFlow = positionFlow,
                    lyricsSyncOffset = 0,
                    positionOverrideMs = null,
                    accentColor = lyricsAccentColor,
                    contentColor = lyricsContentColor,
                    providerName = null,
                    lyricsAlignment = "left",
                    showTranslationPref = false,
                    showRomanizationPref = false,
                    performanceModeEnabled = false,
                    immersiveMode = false,
                    onLineClick = {},
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp),
                    isPlaying = true,
                    blurStrength = 2.5f,
                    fontSizeScale = 0.80f,
                    showFooter = false,
                    styleOverride = style
                )
            }
        }
    }
}

@Composable
private fun rememberPreviewNavItems(): kotlinx.collections.immutable.ImmutableList<BottomNavItem> {
    val isOffline = BuildConfig.IS_OFFLINE_EDITION
    return remember(isOffline) {
        if (isOffline) {
            persistentListOf(
                BottomNavItem("Home", R.drawable.rounded_home_24, R.drawable.home_24_rounded_filled, Screen.Home),
                BottomNavItem("Search", R.drawable.rounded_search_24, R.drawable.rounded_search_24, Screen.Search),
                BottomNavItem("Library", R.drawable.rounded_library_music_24, R.drawable.round_library_music_24, Screen.Library)
            )
        } else {
            persistentListOf(
                BottomNavItem("Home", R.drawable.rounded_home_24, R.drawable.home_24_rounded_filled, Screen.Home),
                BottomNavItem("Explore", R.drawable.rounded_album_24, R.drawable.rounded_album_24, Screen.Explore),
                BottomNavItem("Library", R.drawable.rounded_library_music_24, R.drawable.round_library_music_24, Screen.Library),
                BottomNavItem("Search", R.drawable.rounded_search_24, R.drawable.rounded_search_24, Screen.Search)
            )
        }
    }
}

/**
 * Live preview for the Navigation Bar Style bottom sheet.
 * Portrait renders the real bottom navigation bar (Floating Pill vs. Docked Bar);
 * landscape renders the real left navigation rail (Floating Capsule vs. Docked Rail) in context.
 */
@Composable
fun NavBarStylePreview(
    styleKey: String,
    navController: NavController,
    compactMode: Boolean
) {
    val previewNavController = (navController as? NavHostController) ?: rememberNavController()
    val navItems = rememberPreviewNavItems()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scheme = MaterialTheme.colorScheme
    val barHeight = if (compactMode) 72.dp else 84.dp

    if (isLandscape) {
        ScaledLiveViewport(
            virtualWidth = 640.dp,
            virtualHeight = 380.dp,
            maxPreviewHeight = 300.dp,
            cornerRadius = 24.dp,
            containerColor = scheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surfaceContainerLow)
            ) {
                PlayerInternalNavigationRail(
                    navController = previewNavController,
                    navItems = navItems,
                    currentRoute = Screen.Home.route,
                    navBarStyle = styleKey
                )
                Surface(
                    color = scheme.background,
                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Quick Picks",
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            color = scheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            repeat(3) {
                                Surface(
                                    color = scheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(140.dp)
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    } else {
        Surface(
            color = scheme.background,
            shape = RoundedCornerShape(32.dp),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(2) {
                        Surface(
                            color = scheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                        ) {}
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    PlayerInternalNavigationBar(
                        navController = previewNavController,
                        navItems = navItems,
                        currentRoute = Screen.Home.route,
                        navBarStyle = styleKey,
                        compactMode = compactMode,
                        bottomBarPadding = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

/**
 * Live copy of the real [PlayerInternalNavigationBar] (or [PlayerInternalNavigationRail] in landscape)
 * highlighting the selected default tab using the user's active navigation bar style.
 */
@Composable
fun DefaultTabPreview(
    tabKey: String,
    navController: NavController,
    compactMode: Boolean,
    navBarStyle: String = NavBarStyle.DEFAULT
) {
    val previewNavController = (navController as? NavHostController) ?: rememberNavController()
    val navItems = rememberPreviewNavItems()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scheme = MaterialTheme.colorScheme
    val barHeight = if (compactMode) 72.dp else 84.dp

    val previewRoute = when (tabKey) {
        LaunchTab.EXPLORE -> Screen.Explore.route
        LaunchTab.LIBRARY -> Screen.Library.route
        LaunchTab.SEARCH -> Screen.Search.route
        else -> Screen.Home.route
    }

    if (isLandscape) {
        ScaledLiveViewport(
            virtualWidth = 640.dp,
            virtualHeight = 380.dp,
            maxPreviewHeight = 300.dp,
            cornerRadius = 24.dp,
            containerColor = scheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surfaceContainerLow)
            ) {
                PlayerInternalNavigationRail(
                    navController = previewNavController,
                    navItems = navItems,
                    currentRoute = previewRoute,
                    navBarStyle = navBarStyle
                )
                Surface(
                    color = scheme.background,
                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {}
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(RoundedCornerShape(28.dp))
                .height(barHeight)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            PlayerInternalNavigationBar(
                navController = previewNavController,
                navItems = navItems,
                currentRoute = previewRoute,
                navBarStyle = navBarStyle,
                compactMode = compactMode,
                bottomBarPadding = 0.dp,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Live copy of the real Library header: [LibraryNavigationPill] for Compact Pill mode
 * vs. [PrimaryScrollableTabRow] + [TabAnimation] for Tab Row mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryNavigationPreview(
    modeKey: String,
    playerViewModel: PlayerViewModel
) {
    val isCompact = modeKey == LibraryNavigationMode.COMPACT_PILL
    val scheme = MaterialTheme.colorScheme
    val rawTabs by playerViewModel.libraryTabsFlow.collectAsStateWithLifecycle()
    val previewTabs = remember(rawTabs) {
        val parsed = rawTabs.mapNotNull { it.toLibraryTabIdOrNull() }
        if (parsed.isNotEmpty()) parsed.toImmutableList()
        else persistentListOf(LibraryTabId.SONGS, LibraryTabId.ALBUMS, LibraryTabId.ARTISTS, LibraryTabId.PLAYLISTS)
    }

    Surface(
        color = scheme.surfaceContainerHigh,
        shape = RoundedCornerShape(32.dp),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isCompact) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LibraryNavigationPill(
                        title = previewTabs.first().title,
                        isExpanded = false,
                        iconRes = R.drawable.rounded_music_note_24,
                        showIcon = true,
                        pageIndex = 0,
                        onClick = {},
                        onArrowClick = {}
                    )
                    Surface(
                        color = scheme.surfaceContainerHighest,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_search_24),
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.presentation_batch_d_library_title),
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.primary,
                    fontSize = 28.sp,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                PrimaryScrollableTabRow(
                    selectedTabIndex = 0,
                    containerColor = Color.Transparent,
                    edgePadding = 12.dp,
                    indicator = {},
                    divider = {}
                ) {
                    previewTabs.take(5).forEachIndexed { index, tabId ->
                        TabAnimation(
                            index = index,
                            title = tabId.storageKey,
                            selectedIndex = 0,
                            onClick = {}
                        ) {
                            Text(
                                text = tabId.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

/**
 * Live Home collage preview shown above the bottom sheet for Collage Pattern, Motion, and Spacing.
 * Renders the exact AlbumArtCollage with the user's real library songs (falling back to tonal
 * ExpressiveCollageFrame tiles only when the library is empty).
 */
@Composable
fun CollageStylePreview(
    pattern: CollagePattern,
    motion: CollageMotion,
    spacing: CollageSpacing,
    songs: List<Song>
) {
    val cs = MaterialTheme.colorScheme
    val defaultPreviewSong = rememberDefaultPreviewSong()
    val immutableSongs = remember(defaultPreviewSong) {
        List(6) { idx -> defaultPreviewSong.copy(id = "preview_ocean_eyes_$idx") }.toImmutableList()
    }
    val tonalPairs = remember(cs) {
        listOf(
            cs.primaryContainer to cs.onPrimaryContainer,
            cs.tertiaryContainer to cs.onTertiaryContainer,
            cs.secondaryContainer to cs.onSecondaryContainer,
            cs.primary to cs.onPrimary,
            cs.tertiary to cs.onTertiary,
            cs.secondary to cs.onSecondary
        )
    }

    ScaledLiveViewport(
        virtualWidth = 380.dp,
        virtualHeight = 380.dp,
        maxPreviewHeight = 290.dp,
        cornerRadius = 32.dp,
        containerColor = cs.surfaceContainerLow
    ) {
        if (immutableSongs.isNotEmpty()) {
            AlbumArtCollage(
                songs = immutableSongs,
                height = 380.dp,
                padding = 12.dp,
                pattern = pattern,
                motion = motion,
                spacing = spacing,
                onSongClick = {}
            )
        } else {
            ExpressiveCollageFrame(
                pattern = pattern,
                motion = motion,
                spacing = spacing,
                height = 380.dp,
                padding = 12.dp
            ) { index ->
                val (bg, fg) = tonalPairs[index % tonalPairs.size]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_music_note_24),
                        contentDescription = null,
                        tint = fg.copy(alpha = 0.78f),
                        modifier = Modifier.fillMaxSize(0.42f)
                    )
                }
            }
        }
    }
}
