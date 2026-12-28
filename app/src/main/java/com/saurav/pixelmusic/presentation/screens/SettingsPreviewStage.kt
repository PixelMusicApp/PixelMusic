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

    Box(
        modifier = Modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            AiGenerationAnimationStyle.DEFAULT -> {
                AiLibraryIndicatorsAnimation(
                    isGenerating = true,
                    heroArtworkUris = heroArtworkUris,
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
    val albumPair by playerViewModel.currentAlbumArtColorSchemePair.collectAsStateWithLifecycle()
    val isAlbumTheme = themeKey == ThemePreference.ALBUM_ART

    val targetScheme = remember(isAlbumTheme, albumPair, isDark, systemScheme) {
        if (isAlbumTheme) {
            val extracted = albumPair?.let { if (isDark) it.dark else it.light }
            extracted ?: systemScheme.copy(
                primary = Color(0xFFFFB59D),
                onPrimary = Color(0xFF561F0E),
                primaryContainer = Color(0xFF47251B),
                onPrimaryContainer = Color(0xFFFFDBD0),
                secondaryContainer = Color(0xFF5E3A2F),
                onSecondaryContainer = Color(0xFFFFDBD0),
                surface = Color(0xFF231410),
                onSurface = Color(0xFFFFEDE6),
                background = Color(0xFF231410),
                onBackground = Color(0xFFFFEDE6)
            )
        } else {
            systemScheme
        }
    }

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
    val activePair by playerViewModel.activePlayerColorSchemePair.collectAsStateWithLifecycle()
    val targetScheme = remember(activePair, isDark, systemScheme) {
        activePair?.let { if (isDark) it.dark else it.light } ?: systemScheme
    }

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

    val previewSong = remember(stableState.currentSong) {
        stableState.currentSong ?: Song.emptySong().copy(
            id = "preview_song",
            title = "Midnight Horizon",
            artist = "PixelMusic",
            album = "Now Playing",
            duration = 228_000L
        )
    }
    val previewQueue = remember(stableState.currentSong, previewSong) {
        persistentListOf(previewSong)
    }
    val previewCarouselStyle by playerViewModel.carouselStyle.collectAsStateWithLifecycle()

    val needsSampleLyrics = effectiveStyle == PlayerDesignStyle.LYRIC_STAGE
    val previewLyrics = remember(needsSampleLyrics, stableState.lyrics) {
        if (needsSampleLyrics) {
            Lyrics(
                synced = PreviewSampleLyrics,
                plain = PreviewSampleLyrics.map { it.line },
                providerName = "PixelMusic"
            )
        } else {
            stableState.lyrics
        }
    }
    val lyricStagePositionFlow = remember { MutableStateFlow(3600L) }
    LaunchedEffect(needsSampleLyrics) {
        if (!needsSampleLyrics) return@LaunchedEffect
        var elapsed = 3400L
        while (true) {
            lyricStagePositionFlow.value = elapsed
            delay(33L)
            elapsed += 33L
            if (elapsed > 13_800L) elapsed = 0L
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
                            else (previewSong.duration * 0.42f).toLong().coerceAtLeast(35_000L)
                        },
                        isPlayingProvider = { if (needsSampleLyrics) true else stableState.isPlaying },
                        playWhenReadyProvider = { if (needsSampleLyrics) true else stableState.playWhenReady },
                        isFavoriteProvider = { true },
                        repeatModeProvider = { stableState.repeatMode },
                        isShuffleEnabledProvider = { stableState.isShuffleEnabled },
                        totalDurationProvider = { previewSong.duration.coerceAtLeast(180_000L) },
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
    val stableState by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
    val currentArtUri = stableState.currentSong?.albumArtUriString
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
        line = "Chasing golden light across the sky",
        words = listOf(
            SyncedWord(0, "Chasing", true, 550),
            SyncedWord(550, "golden", true, 1100),
            SyncedWord(1100, "light", true, 1650),
            SyncedWord(1650, "across", true, 2200),
            SyncedWord(2200, "the", true, 2500),
            SyncedWord(2500, "sky", true, 3200)
        )
    ),
    SyncedLine(
        time = 3400,
        line = "Every melody feels alive tonight",
        words = listOf(
            SyncedWord(3400, "Every", true, 3950),
            SyncedWord(3950, "melody", true, 4650),
            SyncedWord(4650, "feels", true, 5200),
            SyncedWord(5200, "alive", true, 5850),
            SyncedWord(5850, "tonight", true, 6600)
        )
    ),
    SyncedLine(
        time = 6800,
        line = "Dancing through the rhythm in the dark",
        words = listOf(
            SyncedWord(6800, "Dancing", true, 7400),
            SyncedWord(7400, "through", true, 7950),
            SyncedWord(7950, "the", true, 8250),
            SyncedWord(8250, "rhythm", true, 8900),
            SyncedWord(8900, "in", true, 9200),
            SyncedWord(9200, "the", true, 9500),
            SyncedWord(9500, "dark", true, 10200)
        )
    ),
    SyncedLine(
        time = 10400,
        line = "Hold this feeling till the morning comes",
        words = listOf(
            SyncedWord(10400, "Hold", true, 10950),
            SyncedWord(10950, "this", true, 11350),
            SyncedWord(11350, "feeling", true, 12000),
            SyncedWord(12000, "till", true, 12450),
            SyncedWord(12450, "the", true, 12750),
            SyncedWord(12750, "morning", true, 13400),
            SyncedWord(13400, "comes", true, 14000)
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
    val activePair by playerViewModel.activePlayerColorSchemePair.collectAsStateWithLifecycle()
    val lyricsScheme = remember(activePair, isDark, scheme) {
        activePair?.let { if (isDark) it.dark else it.light } ?: scheme
    }
    val solidSurfaceColor = lyricsScheme.primaryContainer
    val lyricsContentColor = lyricsScheme.onPrimaryContainer
    val lyricsAccentColor = lyricsScheme.primary

    val listState = rememberLazyListState()
    val positionFlow = remember { MutableStateFlow(3600L) }

    LaunchedEffect(style) {
        var elapsed = 3400L
        while (true) {
            positionFlow.value = elapsed
            delay(33L)
            elapsed += 33L
            if (elapsed > 13_800L) {
                elapsed = 0L
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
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
        // Solid tonal rounded rectangle with infinite-edge Gaussian blur:
        // Outer wide blur dissolves the edges into infinity; inner tighter blur keeps
        // the center 100% solid opaque so zero Settings text bleeds through.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(250.dp)
                    .blur(radius = 32.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    .background(
                        color = solidSurfaceColor,
                        shape = RoundedCornerShape(48.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(210.dp)
                    .blur(radius = 16.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    .background(
                        color = solidSurfaceColor,
                        shape = RoundedCornerShape(38.dp)
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(244.dp)
                    .background(
                        color = solidSurfaceColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(48.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(214.dp)
                        .background(
                            color = solidSurfaceColor,
                            shape = RoundedCornerShape(36.dp)
                        )
                )
            }
        }

        // Floating real lyrics centered cleanly over the solid blurred rounded rectangle
        Box(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .height(250.dp)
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

/**
 * Live copy of the real [PlayerInternalNavigationBar] highlighting the selected default tab.
 */
@Composable
fun DefaultTabPreview(
    tabKey: String,
    navController: NavController,
    compactMode: Boolean
) {
    val previewNavController = (navController as? NavHostController) ?: rememberNavController()
    val isOffline = BuildConfig.IS_OFFLINE_EDITION
    val navItems = remember(isOffline) {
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
                BottomNavItem("Library", R.drawable.rounded_library_music_24, R.drawable.round_library_music_24, Screen.Library)
            )
        }
    }

    val previewRoute = when (tabKey) {
        LaunchTab.EXPLORE -> Screen.Explore.route
        LaunchTab.LIBRARY -> Screen.Library.route
        LaunchTab.SEARCH -> Screen.Search.route
        else -> Screen.Home.route
    }

    Box(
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
            },
        contentAlignment = Alignment.Center
    ) {
        PlayerInternalNavigationBar(
            navController = previewNavController,
            navItems = navItems,
            currentRoute = previewRoute,
            navBarStyle = NavBarStyle.DEFAULT,
            compactMode = compactMode,
            bottomBarPadding = 0.dp
        )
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
    val immutableSongs = remember(songs) { songs.take(6).toImmutableList() }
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
