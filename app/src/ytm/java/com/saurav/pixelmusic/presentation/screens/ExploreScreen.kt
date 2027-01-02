@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)
package com.saurav.pixelmusic.presentation.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import com.saurav.pixelmusic.presentation.components.ExpressiveWaveEasing
import com.saurav.pixelmusic.presentation.components.expressiveSelectionColorWave
import com.saurav.pixelmusic.presentation.components.expressiveTapColorWave

import com.saurav.pixelmusic.presentation.components.TopHalfBackgroundLayer
import com.saurav.pixelmusic.ui.blur.ProgressiveHeaderBackdrop
import com.saurav.pixelmusic.ui.blur.glassRoot
import com.saurav.pixelmusic.ui.blur.rememberGlassState

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.saurav.pixelmusic.ui.liquidglass.LiquidSegmentedControl
import com.saurav.pixelmusic.ui.liquidglass.LocalGlassEffectConfig
import com.saurav.pixelmusic.ui.liquidglass.isGlassAllowed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.togetherWith
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.Playlist
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.preferences.AppBackgroundStyle
import com.saurav.pixelmusic.data.remote.youtube.toNativeSong
import com.saurav.pixelmusic.data.remote.youtube.upgradeThumbnailUrlToHighQuality
import com.saurav.pixelmusic.presentation.components.ExploreHeroCarousel
import com.saurav.pixelmusic.presentation.components.ExpressiveGroupedCardSpacing
import com.saurav.pixelmusic.presentation.components.PlaylistCover
import com.saurav.pixelmusic.presentation.components.QuickPicksSection
import com.saurav.pixelmusic.presentation.components.expressiveGroupedCardShape
import com.saurav.pixelmusic.presentation.components.SmartImage
import com.saurav.pixelmusic.presentation.components.PlaylistBottomSheet
import com.saurav.pixelmusic.presentation.components.SongInfoBottomSheet
import com.saurav.pixelmusic.presentation.model.collectRecentlyPlayedSongIds
import com.saurav.pixelmusic.presentation.model.mapRecentlyPlayedSongs
import com.saurav.pixelmusic.presentation.viewmodel.PlaylistViewModel
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.saurav.pixelmusic.utils.AndroidVersionCompat
import com.saurav.pixelmusic.presentation.components.subcomps.PlayingEqIcon
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.viewmodel.ExploreViewModel
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.presentation.viewmodel.TrendingPlatform
import com.saurav.pixelmusic.presentation.viewmodel.TrendingTrackItem
import com.saurav.pixelmusic.presentation.viewmodel.QuickPicksViewModel
import com.saurav.pixelmusic.ui.modifiers.scrollMotionBlur
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import saurav.shru.pixelmusic.innertube.YouTube
import saurav.shru.pixelmusic.innertube.models.AlbumItem
import saurav.shru.pixelmusic.innertube.models.ArtistItem
import saurav.shru.pixelmusic.innertube.models.PlaylistItem
import saurav.shru.pixelmusic.innertube.pages.HomePage
import saurav.shru.pixelmusic.innertube.models.SongItem
import saurav.shru.pixelmusic.innertube.models.YTItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val MOOD_CHIPS = listOf(
    "Podcasts", "Feel good", "Relax", "Romance", "Energy",
    "Commute", "Workout", "Party", "Sad", "Focus", "Sleep"
)

private val EXPLORE_CHART_REGIONS = listOf(
    "India" to "IN",
    "Global" to null,
    "US" to "US",
    "UK" to "GB",
    "Korea" to "KR",
    "Japan" to "JP"
)

data class DynamicAnimState(
    val modifier: Modifier,
    val cornerRadius: Dp,
    val factor: Float
)

@Composable
fun rememberDynamicEffect(
    baseCornerRadius: Dp = 20.dp,
    squishCornerRadius: Dp = 54.dp,
    minScale: Float = 0.92f,
    minAlpha: Float = 0.65f
): DynamicAnimState {
    return remember(baseCornerRadius) {
        DynamicAnimState(
            modifier = Modifier,
            cornerRadius = baseCornerRadius,
            factor = 1f
        )
    }
}

private class ExpressiveHarmonicShape(
    private val lobes1: Int = 8,
    private val amp1: Float = 0.065f,
    private val lobes2: Int = 4,
    private val amp2: Float = 0.02f,
    private val rotationDeg: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val baseR = min(size.width, size.height) * 0.5f / (1f + amp1 + amp2)
        val rotRad = rotationDeg * (PI.toFloat() / 180f)
        val steps = 120
        val twoPi = (2.0 * PI).toFloat()
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps.toFloat()) * twoPi
            val factor = 1f + amp1 * cos(lobes1 * theta) + amp2 * cos(lobes2 * theta)
            val r = baseR * factor
            val ang = theta + rotRad
            val x = cx + r * cos(ang)
            val y = cy + r * sin(ang)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
private fun expressiveArtistShape(index: Int): Shape {
    val slot = index % 8
    val polygon = remember(slot) {
        when (slot) {
            0 -> MaterialShapes.Cookie9Sided
            1 -> MaterialShapes.Clover4Leaf
            2 -> MaterialShapes.SoftBurst
            3 -> MaterialShapes.Sunny
            4 -> MaterialShapes.Clover8Leaf
            5 -> MaterialShapes.Gem
            6 -> MaterialShapes.VerySunny
            else -> MaterialShapes.Arch
        }
    }
    return polygon.toShape()
}

private fun exploreExpressiveTintPair(seed: String, colorScheme: ColorScheme): Pair<Color, Color> {
    val isDark = colorScheme.surface.luminance() < 0.5f
    val darkAccents = listOf(
        Color(0xFF7D2E3A), // Warm rose-crimson
        Color(0xFF8C4612), // Burnt amber-copper
        Color(0xFF6B5D14), // Olive gold
        Color(0xFF155D82), // Deep ocean blue
        Color(0xFF5D2F7A), // Rich plum
        Color(0xFF1E6648)  // Deep emerald
    )
    val lightAccents = listOf(
        Color(0xFFF3C6CD),
        Color(0xFFF5D4B8),
        Color(0xFFEBE4B6),
        Color(0xFFC2E1F4),
        Color(0xFFE2CCF0),
        Color(0xFFC4E8D7)
    )
    val idx = (abs(seed.hashCode())) % darkAccents.size
    return if (isDark) {
        val base = lerp(colorScheme.surfaceContainerHigh, darkAccents[idx], 0.58f)
        base to Color.White.copy(alpha = 0.96f)
    } else {
        val base = lerp(colorScheme.surfaceContainerLow, lightAccents[idx], 0.52f)
        base to colorScheme.onSurface
    }
}

private fun expressiveMoodGridShape(
    rowIndex: Int,
    totalRows: Int,
    colIndex: Int,
    rowCount: Int
): Shape {
    val outer = 24.dp
    val inner = 4.dp
    val isTop = rowIndex == 0
    val isBottom = rowIndex == totalRows - 1
    val isStart = colIndex == 0
    val isEnd = colIndex == rowCount - 1
    return RoundedCornerShape(
        topStart = if (isTop && isStart) outer else inner,
        topEnd = if (isTop && isEnd) outer else inner,
        bottomStart = if (isBottom && isStart) outer else inner,
        bottomEnd = if (isBottom && isEnd) outer else inner
    )
}

@OptIn(ExperimentalFoundationApi::class)
@UnstableApi
@Composable
fun ExploreScreen(
    navController: NavController,
    playerViewModel: PlayerViewModel,
    paddingValuesParent: PaddingValues,
    exploreViewModel: ExploreViewModel = hiltViewModel(),
    quickPicksViewModel: QuickPicksViewModel = hiltViewModel(),
    playlistViewModel: PlaylistViewModel = hiltViewModel()
) {
    val userProfile by playerViewModel.userProfile.collectAsStateWithLifecycle()
    val userLocalAvatar by playerViewModel.currentUserLocalAvatar.collectAsStateWithLifecycle()
    val ytUsername by playerViewModel.currentYtUsername.collectAsStateWithLifecycle()
    val uiState by exploreViewModel.uiState.collectAsStateWithLifecycle()
    val quickPicks by quickPicksViewModel.quickPicks.collectAsStateWithLifecycle()
    val playlistUiState by playlistViewModel.uiState.collectAsStateWithLifecycle()
    val selectedSongForInfo by playerViewModel.selectedSongForInfo.collectAsStateWithLifecycle()
    val favoriteSongIds by playerViewModel.favoriteSongIds.collectAsStateWithLifecycle()
    val interestedSongIds by playerViewModel.interestedSongIds.collectAsStateWithLifecycle()
    val notInterestedSongIds by playerViewModel.notInterestedSongIds.collectAsStateWithLifecycle()
    var showSongInfoBottomSheet by remember { mutableStateOf(false) }
    var showPlaylistBottomSheet by remember { mutableStateOf(false) }
    var playlistSheetSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    val isPlaying by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val playbackHistory by playerViewModel.playbackHistory.collectAsStateWithLifecycle()
    val recentSongIds = remember(playbackHistory) {
        collectRecentlyPlayedSongIds(
            playbackHistory = playbackHistory,
            maxItems = 24
        )
    }
    val recentlyPlayedSourceSongs by remember(recentSongIds, playerViewModel) {
        playerViewModel.observeSongs(recentSongIds)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val localRecentlyPlayedSongs = remember(playbackHistory, recentlyPlayedSourceSongs) {
        mapRecentlyPlayedSongs(
            playbackHistory = playbackHistory,
            songs = recentlyPlayedSourceSongs,
            maxItems = 24
        )
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var ytHistorySongs by remember {
        mutableStateOf(com.saurav.pixelmusic.data.cache.YtmHistoryCache.peekSongs())
    }
    LaunchedEffect(Unit) {
        val hydrated = com.saurav.pixelmusic.data.cache.YtmHistoryCache.hydrate(context)
        if (hydrated.isNotEmpty()) {
            ytHistorySongs = hydrated
        } else if (!com.saurav.pixelmusic.data.cache.YtmHistoryCache.hasLoaded() &&
            playerViewModel.editionHooks.hasYoutubeLoginCookie()
        ) {
            val fetched = withContext(Dispatchers.IO) {
                runCatching { playerViewModel.editionHooks.fetchYoutubeHistory() }.getOrDefault(emptyList())
            }
            com.saurav.pixelmusic.data.cache.YtmHistoryCache.save(context, fetched)
            if (fetched.isNotEmpty()) {
                ytHistorySongs = fetched
            }
        }
    }
    val heroHistorySongs = remember(localRecentlyPlayedSongs, ytHistorySongs) {
        val combined = localRecentlyPlayedSongs.map { it.song } + ytHistorySongs
        val seen = LinkedHashSet<String>()
        combined.filter { song ->
            val ytId = song.youtubeId
                ?: if (song.id.startsWith("youtube_")) song.id.substringAfter("youtube_") else null
            val key = if (!ytId.isNullOrBlank()) "youtube_$ytId" else song.id
            seen.add(key)
        }
    }
    val isMotionBlurEnabled by playerViewModel.userPreferencesRepository.uiMotionBlurEnabledFlow
        .collectAsStateWithLifecycle(initialValue = false)
    val quickPicksDisplayMode by playerViewModel.quickPicksDisplayMode.collectAsStateWithLifecycle()
    val currentArtUri by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.albumArtUriString }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val backgroundStyle by playerViewModel.userPreferencesRepository.appBackgroundStyleFlow
        .collectAsStateWithLifecycle(initialValue = AppBackgroundStyle.DEFAULT)
    val isCustomBackground = backgroundStyle != AppBackgroundStyle.DEFAULT
    val pullRefreshState = rememberPullToRefreshState()
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val scope = rememberCoroutineScope()
    val exploreCacheWindow = remember { LazyLayoutCacheWindow(ahead = 400.dp, behind = 300.dp) }
    val listState = rememberLazyListState(cacheWindow = exploreCacheWindow)

    LaunchedEffect(listState) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisibleItem >= totalItems - 6
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd && uiState.selectedFilter != "Charts") {
                exploreViewModel.loadMore()
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val surfaceColor = colorScheme.surface
    val primaryColor = colorScheme.primary
    val isLightTheme = colorScheme.background.luminance() > 0.5f
    val backgroundBrush = remember(surfaceColor, primaryColor, isLightTheme) {
        if (isLightTheme) {
            Brush.verticalGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.15f),
                    surfaceColor.copy(alpha = 0.6f),
                    surfaceColor
                ),
                endY = 1000f
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(surfaceColor, surfaceColor),
                endY = 1000f
            )
        }
    }

    val homeSectionsFiltered = remember(uiState.homePageSections, notInterestedSongIds, interestedSongIds) {
        uiState.homePageSections.filter {
            !it.title.contains("quick picks", ignoreCase = true) &&
                    !it.title.equals("quick", ignoreCase = true) &&
                    it.items.isNotEmpty()
        }.map { section ->
            val filtered = section.items.filter { item ->
                when (item) {
                    is SongItem -> item.id !in notInterestedSongIds
                    is PlaylistItem -> !item.title.contains("new release mix", ignoreCase = true)
                    else -> true
                }
            }.sortedByDescending { item ->
                when (item) {
                    is SongItem -> item.id in interestedSongIds
                    else -> false
                }
            }
            section.copy(items = filtered)
        }.filter { it.items.isNotEmpty() }
    }

    val filteredQuickPicks = remember(quickPicks, notInterestedSongIds, interestedSongIds) {
        quickPicks.filter { it.id !in notInterestedSongIds }
            .sortedByDescending { it.id in interestedSongIds }
    }

    val inlineChartSongs = remember(uiState.chartsPage) {
        uiState.chartsPage?.sections
            ?.firstOrNull { it.items.any { item -> item is SongItem } }
            ?.items?.filterIsInstance<SongItem>()
            .orEmpty()
    }

    val suggestedArtistsToShow = remember(uiState.suggestedArtists, uiState.homePageSections, uiState.chartsPage) {
        buildList {
            addAll(uiState.suggestedArtists)
            uiState.homePageSections.forEach { sec ->
                addAll(sec.items.filterIsInstance<ArtistItem>())
            }
            uiState.chartsPage?.sections?.forEach { sec ->
                addAll(sec.items.filterIsInstance<ArtistItem>())
            }
        }.distinctBy { it.id }
            .sortedByDescending { !it.thumbnail.isNullOrBlank() }
            .take(18)
    }

    val shelvesToDisplay = remember(homeSectionsFiltered, uiState.selectedFilter) {
        if (uiState.selectedFilter == "New Releases") {
            homeSectionsFiltered.filter {
                val t = it.title.lowercase()
                t.contains("new") || t.contains("release") || t.contains("album") || t.contains("fresh") || it.items.any { item -> item is AlbumItem }
            }
        } else {
            homeSectionsFiltered
        }
    }

    val exploreGlassState = rememberGlassState()
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .glassRoot(exploreGlassState),
            containerColor = colorScheme.background
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (isCustomBackground) {
                    TopHalfBackgroundLayer(
                        userPreferencesRepository = playerViewModel.userPreferencesRepository,
                        currentArtUri = currentArtUri,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = {
                    exploreViewModel.loadData(forceRefresh = true)
                    quickPicksViewModel.refresh()
                    if (playerViewModel.editionHooks.hasYoutubeLoginCookie()) {
                        scope.launch {
                            val fetched = withContext(Dispatchers.IO) {
                                runCatching { playerViewModel.editionHooks.fetchYoutubeHistory() }.getOrDefault(emptyList())
                            }
                            com.saurav.pixelmusic.data.cache.YtmHistoryCache.save(context, fetched)
                            if (fetched.isNotEmpty()) {
                                ytHistorySongs = fetched
                            }
                        }
                    }
                },
                state = pullRefreshState,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullRefreshState,
                        isRefreshing = uiState.isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = statusBarHeight + 56.dp)
                    )
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isCustomBackground) Modifier else Modifier.background(backgroundBrush))
                ) {
                    if (uiState.isLoading && uiState.homePageSections.isEmpty() && uiState.newReleaseAlbums.isEmpty() && uiState.chartsPage == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ContainedLoadingIndicator(modifier = Modifier.size(52.dp))
                        }
                    } else if (uiState.error != null && uiState.homePageSections.isEmpty() && uiState.newReleaseAlbums.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = uiState.error!!,
                                fontFamily = GoogleSansRounded,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                            Button(
                                onClick = { exploreViewModel.loadData(forceRefresh = true) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Retry", fontFamily = GoogleSansRounded, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        val hasTopHero = uiState.selectedFilter != "Charts" && heroHistorySongs.isNotEmpty()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .scrollMotionBlur(listState, enabled = isMotionBlurEnabled),
                            contentPadding = PaddingValues(
                                top = if (hasTopHero) 0.dp else statusBarHeight + 76.dp,
                                bottom = paddingValuesParent.calculateBottomPadding() + 160.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {

                            // ── 2. CHARTS VIEW ─────────────────────────────────────────────
                            if (uiState.selectedFilter == "Charts") {
                                item(key = "charts_region_selector") {
                                    ChartRegionSelectorRow(
                                        selectedCountryName = uiState.selectedChartCountryName,
                                        onSelectRegion = { name, code ->
                                            exploreViewModel.setChartCountry(name, code)
                                        },
                                        onOpenFullCharts = {
                                            navController.navigateSafely(Screen.Charts.route)
                                        }
                                    )
                                }

                                val chartsPage = uiState.chartsPage
                                if (uiState.isChartsLoading) {
                                    item(key = "charts_loading") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ContainedLoadingIndicator(modifier = Modifier.size(44.dp))
                                        }
                                    }
                                } else if (chartsPage != null && chartsPage.sections.isNotEmpty()) {
                                    chartsPage.sections.forEachIndexed { cIndex, chartSection ->
                                        val chartKey = "chart_sec_${uiState.selectedChartCountryName}_${cIndex}_${chartSection.title.hashCode()}"
                                        item(key = "${chartKey}_header") {
                                            SectionHeader(title = chartSection.title)
                                        }

                                        val songItems = chartSection.items.filterIsInstance<SongItem>()
                                        if (songItems.isNotEmpty()) {
                                            item(key = "${chartKey}_podium_and_deck") {
                                                ChartsPodiumAndRankedDeck(
                                                    songs = songItems,
                                                    sectionTitle = chartSection.title,
                                                    currentSongId = currentSongId,
                                                    isPlaying = isPlaying,
                                                    playerViewModel = playerViewModel,
                                                    onMoreOptionsClick = { song ->
                                                        playerViewModel.selectSongForInfo(song)
                                                        showSongInfoBottomSheet = true
                                                    }
                                                )
                                            }
                                        } else {
                                            item(key = "${chartKey}_carousel") {
                                                YTItemCarousel(
                                                    items = chartSection.items,
                                                    navController = navController,
                                                    playerViewModel = playerViewModel,
                                                    sectionTitle = chartSection.title
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    item(key = "charts_empty") {
                                        ExploreEmptyState(
                                            message = "Charts unavailable",
                                            subMessage = "Tap Retry to fetch the latest charts."
                                        )
                                    }
                                    item(key = "charts_retry") {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            FilledTonalButton(
                                                onClick = { exploreViewModel.retryCharts() },
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Retry", fontFamily = GoogleSansRounded, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 4. DEFAULT VIEW ("All", "For You", "New Releases") ─────────
                            else {
                                // A. Recently Played Editorial Hero Carousel
                                if (heroHistorySongs.isNotEmpty()) {
                                    item(key = "explore_hero_spotlight_pager") {
                                        ExploreHeroCarousel(
                                            songs = heroHistorySongs.take(6),
                                            currentSongId = currentSongId,
                                            isPlaying = isPlaying,
                                            onSongClick = { song ->
                                                val isSameSong = currentSongId != null && (
                                                    currentSongId == song.id ||
                                                        (song.youtubeId != null && currentSongId == "youtube_${song.youtubeId}")
                                                    )
                                                if (isSameSong) {
                                                    playerViewModel.playPause()
                                                } else {
                                                    playerViewModel.showAndPlaySong(
                                                        song,
                                                        heroHistorySongs,
                                                        "Recently Played"
                                                    )
                                                }
                                            },
                                            onSeeAllHistory = {
                                                navController.navigateSafely(Screen.RecentlyPlayed.route)
                                            },
                                            heroScrollProgressProvider = {
                                                when {
                                                    listState.firstVisibleItemIndex > 0 -> 1f
                                                    else -> (listState.firstVisibleItemScrollOffset / 900f).coerceIn(0f, 1f)
                                                }
                                            }
                                        )
                                    }
                                }

                                // B. Quick Picks
                                if ((uiState.selectedFilter == "All" || uiState.selectedFilter == "For You") &&
                                    filteredQuickPicks.isNotEmpty()
                                ) {
                                    item(key = "quick_picks_section") {
                                        QuickPicksSection(
                                            songs = filteredQuickPicks,
                                            onSongClick = { song ->
                                                playerViewModel.showAndPlaySong(song, listOf(song), "Quick Picks")
                                            },
                                            onSeeAllClick = { navController.navigateSafely(Screen.QuickPicksAll.route) },
                                            onMoreOptionsClick = { song ->
                                                playerViewModel.selectSongForInfo(song)
                                                showSongInfoBottomSheet = true
                                            },
                                            currentSongId = currentSongId,
                                            displayMode = quickPicksDisplayMode,
                                            useExploreLeafCards = true
                                        )
                                    }
                                }

                                // B2. Suggested Artists Row (Arch image + Top 3 Songs grouped rows)
                                if ((uiState.selectedFilter == "All" || uiState.selectedFilter == "For You") &&
                                    suggestedArtistsToShow.isNotEmpty()
                                ) {
                                    item(key = "suggested_artists_header") {
                                        SectionHeader(title = "Artists for You")
                                    }
                                    item(key = "suggested_artists_carousel") {
                                        SimilarArtistsCarousel(
                                            artists = suggestedArtistsToShow,
                                            navController = navController,
                                            artistTopSongs = uiState.suggestedArtistTopSongs,
                                            playerViewModel = playerViewModel,
                                            currentSongId = currentSongId,
                                            isPlaying = isPlaying,
                                            onRequestArtistTopSongs = { artist ->
                                                exploreViewModel.requestArtistTopSongs(artist)
                                            },
                                            onSongMoreOptions = { song ->
                                                playerViewModel.selectSongForInfo(song)
                                                showSongInfoBottomSheet = true
                                            }
                                        )
                                    }
                                }

                                // C. New Releases Vinyl Sleeve Carousel
                                if ((uiState.selectedFilter == "All" || uiState.selectedFilter == "New Releases") &&
                                    uiState.newReleaseAlbums.isNotEmpty()
                                ) {
                                    item(key = "new_releases_header") {
                                        SectionHeader(
                                            title = "New Releases",
                                            actionLabel = "See All",
                                            onActionClick = { navController.navigateSafely(Screen.NewReleases.route) }
                                        )
                                    }
                                    item(key = "new_releases_carousel") {
                                        VinylAlbumShowcaseCarousel(
                                            albums = uiState.newReleaseAlbums,
                                            onAlbumClick = { album ->
                                                navController.navigateSafely(Screen.AlbumDetail.createRoute(album.browseId))
                                            }
                                        )
                                    }
                                }

                                // D. Inline Top Charts Podium & Ranked Deck
                                if (uiState.selectedFilter == "All" && inlineChartSongs.isNotEmpty()) {
                                    item(key = "inline_charts_header") {
                                        SectionHeader(
                                            title = "Top Charts • ${uiState.selectedChartCountryName}",
                                            actionLabel = "See All",
                                            onActionClick = { navController.navigateSafely(Screen.Charts.route) }
                                        )
                                    }
                                    item(key = "inline_charts_region_bar") {
                                        ChartRegionSelectorRow(
                                            selectedCountryName = uiState.selectedChartCountryName,
                                            onSelectRegion = { name, code ->
                                                exploreViewModel.setChartCountry(name, code)
                                            },
                                            onOpenFullCharts = {
                                                navController.navigateSafely(Screen.Charts.route)
                                            }
                                        )
                                    }
                                    item(key = "inline_charts_podium_and_deck") {
                                        AnimatedContent(
                                            targetState = uiState.selectedChartCountryName to inlineChartSongs.take(12),
                                            transitionSpec = {
                                                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                                                    fadeOut(tween(180)) using SizeTransform(clip = false)
                                            },
                                            label = "chartsRegionSwap"
                                        ) { (countryName, chartSlice) ->
                                            ChartsPodiumAndRankedDeck(
                                                songs = chartSlice,
                                                sectionTitle = "Top Charts ($countryName)",
                                                currentSongId = currentSongId,
                                                isPlaying = isPlaying,
                                                playerViewModel = playerViewModel,
                                                onMoreOptionsClick = { song ->
                                                    playerViewModel.selectSongForInfo(song)
                                                    showSongInfoBottomSheet = true
                                                }
                                            )
                                        }
                                    }
                                }

                                // D2. Moods & Vibes Interactive Section (moved from top second-line pills)
                                if (uiState.selectedFilter == "All" || uiState.selectedFilter == "For You") {
                                    item(key = "inline_moods_vibes_section") {
                                        InlineMoodsAndVibesSection(
                                            selectedMood = uiState.selectedMood ?: "Feel good",
                                            isLoading = uiState.isMoodLoading,
                                            moodSections = uiState.moodSections,
                                            onMoodClick = { exploreViewModel.setSelectedMood(it) },
                                            onSeeAllClick = { navController.navigateSafely(Screen.MoodsAndGenres.route) },
                                            navController = navController,
                                            playerViewModel = playerViewModel,
                                            onSongMoreOptions = { song ->
                                                playerViewModel.selectSongForInfo(song)
                                                showSongInfoBottomSheet = true
                                            }
                                        )
                                    }
                                }

                                // D3. Location-Aware Social Trending (Apple Music / Spotify / Instagram)
                                if (uiState.selectedFilter == "All" || uiState.selectedFilter == "For You") {
                                    item(key = "social_trending_section") {
                                        SocialTrendingSection(
                                            selectedPlatform = uiState.selectedTrendingPlatform,
                                            regionLabel = uiState.trendingRegionLabel,
                                            tracks = uiState.trendingTracks,
                                            isLoading = uiState.isTrendingLoading,
                                            onPlatformClick = { exploreViewModel.setTrendingPlatform(it) },
                                            onTrackClick = { track ->
                                                exploreViewModel.playTrendingTrack(track) { song, queue ->
                                                    playerViewModel.showAndPlaySong(
                                                        song,
                                                        queue,
                                                        "Trending on ${track.platform.label}"
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }

                                // E. Music Videos Carousel
                                if ((uiState.selectedFilter == "All" || uiState.selectedFilter == "For You") &&
                                    uiState.videoSpotlightItems.isNotEmpty()
                                ) {
                                    item(key = "video_spotlight_header") {
                                        SectionHeader(title = "Music Videos & Live")
                                    }
                                    item(key = "video_spotlight_carousel") {
                                        VideoShowcaseCarousel(
                                            videos = uiState.videoSpotlightItems,
                                            playerViewModel = playerViewModel,
                                            sectionTitle = "Music Videos & Live"
                                        )
                                    }
                                }

                                // F. Recent Mixes (Last.fm)
                                if ((uiState.selectedFilter == "All" || uiState.selectedFilter == "For You") &&
                                    uiState.recentMixes.isNotEmpty()
                                ) {
                                    item(key = "recent_mixes_header") {
                                        SectionHeader(title = "Recent Mixes (last.fm)")
                                    }
                                    item(key = "recent_mixes_carousel") {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(
                                                items = uiState.recentMixes,
                                                key = { "recent_mix_${it.id}" }
                                            ) { playlist ->
                                                RecentMixCardItem(
                                                    playlist = playlist,
                                                    playerViewModel = playerViewModel,
                                                    onClick = { navController.navigateSafely(Screen.PlaylistDetail.createRoute(playlist.id)) }
                                                )
                                            }
                                        }
                                    }
                                }

                                // G. Dynamic Home & Discovery Shelves
                                if (uiState.selectedFilter == "All" || uiState.selectedFilter == "For You" || uiState.selectedFilter == "New Releases") {
                                    shelvesToDisplay.forEachIndexed { index, section ->
                                        val sectionKey = "home_section_${index}_${section.title.hashCode()}"
                                        item(key = "${sectionKey}_header") {
                                            SectionHeader(title = section.title)
                                        }
                                        item(key = sectionKey) {
                                            RenderExpressiveExploreShelf(
                                                section = section,
                                                shelfIndex = index,
                                                navController = navController,
                                                playerViewModel = playerViewModel,
                                                onSongMoreOptions = { song ->
                                                    playerViewModel.selectSongForInfo(song)
                                                    showSongInfoBottomSheet = true
                                                }
                                            )
                                        }
                                    }
                                }

                                // H. Podcasts Shelf
                                if (uiState.selectedFilter == "All" && uiState.podcastPlaylists.isNotEmpty()) {
                                    item(key = "podcast_playlists_header") {
                                        SectionHeader(
                                            title = "Podcasts & Shows",
                                            actionLabel = "See All",
                                            onActionClick = { navController.navigateSafely(Screen.Podcasts.route) }
                                        )
                                    }
                                    item(key = "podcast_playlists_carousel") {
                                        MixedStationCarousel(
                                            items = uiState.podcastPlaylists,
                                            navController = navController,
                                            playerViewModel = playerViewModel
                                        )
                                    }
                                }

                                // I. Moods & Genres Preview at Bottom of "All"
                                if (uiState.selectedFilter == "All") {
                                    item(key = "inline_moods_genres_preview") {
                                        ExploreMoodsAndGenresSection(
                                            remoteSections = uiState.moodsAndGenresSections.take(1),
                                            navController = navController,
                                            onSelectQuickMood = { exploreViewModel.setSelectedMood(it) },
                                            isCompactPreview = true
                                        )
                                    }
                                }

                                // J. Pagination Loading
                                if (uiState.isContinuationLoading) {
                                    item(key = "pagination_loading") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LoadingIndicator(modifier = Modifier.size(32.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        val scrimTopColor = if (isLightTheme) {
            colorScheme.primary.copy(alpha = 0.15f).compositeOver(colorScheme.background)
        } else {
            colorScheme.background
        }

        // Isolated composable scope so starting a scroll from the top only recomposes the
        // top header overlay instead of the entire 4,400-line ExploreScreen.
        val hasHeroAtTop = uiState.selectedFilter != "Charts" && heroHistorySongs.isNotEmpty()
        ExploreTopBarOverlay(
            listState = listState,
            hasHeroAtTop = hasHeroAtTop,
            scrimColor = if (isCustomBackground) colorScheme.background.copy(alpha = 0.35f) else scrimTopColor,
            glassState = exploreGlassState,
            statusBarHeight = statusBarHeight,
            userAvatar = userLocalAvatar,
            displayName = userProfile.effectiveDisplayName(ytUsername, "Guest"),
            avatarCacheKey = userProfile.updatedAt,
            onScrollToTop = { scope.launch { listState.animateScrollToItem(0) } },
            onOpenSettings = { navController.navigateSafely(Screen.Settings.route) },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (showSongInfoBottomSheet && selectedSongForInfo != null) {
            val song = selectedSongForInfo!!
            SongInfoBottomSheet(
                song = song,
                isFavorite = favoriteSongIds.contains(song.id),
                onToggleFavorite = {
                    playerViewModel.toggleFavoriteSpecificSong(song)
                },
                onDismiss = {
                    showSongInfoBottomSheet = false
                },
                onPlaySong = {
                    playerViewModel.showAndPlaySong(song)
                    showSongInfoBottomSheet = false
                },
                onAddToQueue = {
                    playerViewModel.addSongToQueue(song)
                    showSongInfoBottomSheet = false
                },
                onAddNextToQueue = {
                    playerViewModel.addSongNextToQueue(song)
                    showSongInfoBottomSheet = false
                },
                onAddToPlayList = {
                    playlistSheetSongs = listOf(song)
                    showSongInfoBottomSheet = false
                    showPlaylistBottomSheet = true
                },
                onDeleteFromDevice = playerViewModel::deleteFromDevice,
                onNavigateToAlbum = {
                    navController.navigateSafely(Screen.AlbumDetail.createRoute(song.albumId))
                    showSongInfoBottomSheet = false
                },
                onNavigateToArtist = {
                    navController.navigateSafely(Screen.ArtistDetail.createRoute(song.artistId))
                    showSongInfoBottomSheet = false
                },
                onNavigateToArtistById = { artistId ->
                    navController.navigateSafely(Screen.ArtistDetail.createRoute(artistId))
                    showSongInfoBottomSheet = false
                },
                onNavigateToGenre = {},
                onEditSong = { newTitle, newArtist, newAlbum, newAlbumArtist, newComposer, newGenre, newLyrics, newTrackNumber, newDiscNumber, replayGainTrackGainDb, replayGainAlbumGainDb, coverArtUpdate ->
                    playerViewModel.editSongMetadata(
                        song,
                        newTitle,
                        newArtist,
                        newAlbum,
                        newAlbumArtist,
                        newComposer,
                        newGenre,
                        newLyrics,
                        newTrackNumber,
                        newDiscNumber,
                        replayGainTrackGainDb,
                        replayGainAlbumGainDb,
                        coverArtUpdate
                    )
                },
                generateAiMetadata = { fields ->
                    playerViewModel.generateAiMetadata(song, fields)
                },
                removeFromListTrigger = {}
            )
        }

        if (showPlaylistBottomSheet && selectedSongForInfo != null) {
            val systemNavBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            PlaylistBottomSheet(
                playlistUiState = playlistUiState,
                songs = playlistSheetSongs,
                onDismiss = { showPlaylistBottomSheet = false },
                bottomBarHeight = systemNavBarInset,
                playerViewModel = playerViewModel
            )
        }
    }
}

@Composable
private fun ExploreTopBarOverlay(
    listState: androidx.compose.foundation.lazy.LazyListState,
    hasHeroAtTop: Boolean,
    scrimColor: Color,
    glassState: com.saurav.pixelmusic.ui.blur.GlassState,
    statusBarHeight: Dp,
    userAvatar: String,
    displayName: String,
    avatarCacheKey: Long,
    onScrollToTop: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val exploreTitleAlphaState = animateFloatAsState(
        targetValue = if (isScrolled) 0f else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "exploreTitleAlpha"
    )
    val isDarkHeaderTheme = com.saurav.pixelmusic.ui.theme.LocalPixelMusicDarkTheme.current
    val headerPillColor = if (isDarkHeaderTheme) {
        androidx.compose.ui.graphics.lerp(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.primaryContainer,
            0.22f
        ).copy(alpha = 0.90f)
    } else {
        androidx.compose.ui.graphics.lerp(
            MaterialTheme.colorScheme.surfaceContainerLowest,
            MaterialTheme.colorScheme.primaryContainer,
            0.22f
        ).copy(alpha = 0.90f)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        ProgressiveHeaderBackdrop(
            scrimColor = scrimColor,
            glassState = glassState,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .height(statusBarHeight + 76.dp)
                .graphicsLayer {
                    alpha = if (hasHeroAtTop) (1f - exploreTitleAlphaState.value).coerceIn(0f, 1f) else 1f
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = statusBarHeight + 14.dp)
                .graphicsLayer { alpha = exploreTitleAlphaState.value },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = {
                    if (exploreTitleAlphaState.value > 0.05f) {
                        onScrollToTop()
                    }
                },
                shape = CircleShape,
                color = headerPillColor,
                modifier = Modifier.height(48.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Explore",
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 28.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Surface(
                onClick = {
                    if (exploreTitleAlphaState.value > 0.05f) {
                        onOpenSettings()
                    }
                },
                shape = CircleShape,
                color = headerPillColor,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    com.saurav.pixelmusic.presentation.components.ProfileAvatar(
                        avatarSpec = userAvatar,
                        displayName = displayName,
                        size = 40.dp,
                        cacheKey = avatarCacheKey,
                        fallbackInitial = "G"
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 1. FILTER & MOOD CHIPS (DYNAMIC SPRING SPACING)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun Modifier.expressivePressScale(pressedScale: Float = 0.95f): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "expressivePressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
private fun ExploreFilterChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_scale_$text"
    )
    val horizontalPad by animateDpAsState(
        targetValue = if (isSelected) 20.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "chip_pad_$text"
    )

    val chipShape = CircleShape

    val contentColor by animateColorAsState(
        targetValue = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface,
        animationSpec = tween(420, easing = ExpressiveWaveEasing),
        label = "chip_content_$text"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .expressiveSelectionColorWave(
                isSelected = isSelected,
                unselectedColor = colorScheme.surfaceContainerHigh,
                selectedColor = colorScheme.primary,
                shape = chipShape,
                durationMillis = 480
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = horizontalPad)
    ) {
        Text(
            text = text,
            fontFamily = GoogleSansRounded,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun InlineMoodsAndVibesSection(
    selectedMood: String,
    isLoading: Boolean,
    moodSections: List<HomePage.Section>,
    onMoodClick: (String) -> Unit,
    onSeeAllClick: () -> Unit,
    navController: NavController,
    playerViewModel: PlayerViewModel,
    onSongMoreOptions: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.78f, stiffness = 320f)),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Moods & Vibes • $selectedMood",
            actionLabel = "See All",
            onActionClick = onSeeAllClick
        )

        val useLiquidSegmented = LocalGlassEffectConfig.current.globalEnabled && isGlassAllowed()
        if (useLiquidSegmented) {
            LiquidSegmentedControl(
                options = MOOD_CHIPS,
                selectedIndex = MOOD_CHIPS.indexOf(selectedMood).coerceAtLeast(0),
                onOptionSelected = { index ->
                    MOOD_CHIPS.getOrNull(index)?.let(onMoodClick)
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MOOD_CHIPS.forEach { mood ->
                    ExploreFilterChip(
                        text = mood,
                        isSelected = selectedMood == mood,
                        onClick = { onMoodClick(mood) }
                    )
                }
            }
        }

        AnimatedContent(
            targetState = Triple(selectedMood, isLoading, moodSections.firstOrNull()),
            transitionSpec = {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 14 }) togetherWith
                    fadeOut(tween(180)) using SizeTransform(clip = false)
            },
            label = "inlineMoodContent"
        ) { (_, loading, primarySection) ->
            when {
                primarySection != null && primarySection.items.isNotEmpty() -> {
                    RenderExpressiveExploreShelf(
                        section = primarySection,
                        shelfIndex = 0,
                        navController = navController,
                        playerViewModel = playerViewModel,
                        onSongMoreOptions = onSongMoreOptions
                    )
                }
                loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.size(38.dp))
                    }
                }
                else -> {
                    ExploreEmptyState(
                        message = "No tracks for \"$selectedMood\"",
                        subMessage = "Tap a vibe above to refresh."
                    )
                }
            }
        }
    }
}

@Composable
private fun SocialTrendingSection(
    selectedPlatform: TrendingPlatform,
    regionLabel: String,
    tracks: List<TrendingTrackItem>,
    isLoading: Boolean,
    onPlatformClick: (TrendingPlatform) -> Unit,
    onTrackClick: (TrendingTrackItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.78f, stiffness = 320f)),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Trending • $regionLabel"
        )

        val useLiquidSegmented = LocalGlassEffectConfig.current.globalEnabled && isGlassAllowed()
        if (useLiquidSegmented) {
            val platforms = TrendingPlatform.entries
            val labels = remember(platforms) { platforms.map { it.label } }
            LiquidSegmentedControl(
                options = labels,
                selectedIndex = platforms.indexOf(selectedPlatform).coerceAtLeast(0),
                onOptionSelected = { index ->
                    platforms.getOrNull(index)?.let(onPlatformClick)
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrendingPlatform.entries.forEach { platform ->
                    ExploreFilterChip(
                        text = platform.label,
                        isSelected = selectedPlatform == platform,
                        onClick = { onPlatformClick(platform) }
                    )
                }
            }
        }

        AnimatedContent(
            targetState = Triple(selectedPlatform, isLoading, tracks),
            transitionSpec = {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 10 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 12 }) using
                    SizeTransform(clip = false)
            },
            label = "socialTrendingSwap"
        ) { (platform, loading, itemsList) ->
            when {
                loading && itemsList.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.size(38.dp))
                    }
                }
                itemsList.isEmpty() -> {
                    ExploreEmptyState(
                        message = "Trending unavailable",
                        subMessage = "Try switching platform or refreshing."
                    )
                }
                else -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = itemsList,
                            key = { t -> "trend_${t.platform.name}_${t.rank}_${t.title}" }
                        ) { track ->
                            val interactionSource = remember { MutableInteractionSource() }
                            val isPressed by interactionSource.collectIsPressedAsState()
                            val scale by animateFloatAsState(
                                targetValue = if (isPressed) 0.95f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "trendCardScale"
                            )
                            val (cardBg, cardFg) = remember(track.title, track.artist, colorScheme) {
                                exploreExpressiveTintPair("${track.title}_${track.artist}", colorScheme)
                            }
                            val badgeShape = MaterialShapes.Sunny.toShape()
                            Card(
                                onClick = { onTrackClick(track) },
                                interactionSource = interactionSource,
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = cardBg
                                ),
                                modifier = Modifier
                                    .width(174.dp)
                                    .animateItem(
                                        fadeInSpec = tween(240),
                                        fadeOutSpec = tween(160),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(162.dp)
                                    ) {
                                        SmartImage(
                                            crossfadeDurationMillis = 0,
                                            model = track.artworkUrl.ifBlank { null },
                                            contentDescription = track.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Surface(
                                            shape = badgeShape,
                                            color = colorScheme.primary,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(36.dp)
                                                .align(Alignment.TopStart)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "#${track.rank}",
                                                    fontFamily = GoogleSansRounded,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colorScheme.onPrimary
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .align(Alignment.BottomEnd)
                                        ) {
                                            Text(
                                                text = platform.label,
                                                fontFamily = GoogleSansRounded,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = track.title,
                                            fontFamily = GoogleSansRounded,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = cardFg
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = track.artist,
                                            fontFamily = GoogleSansRounded,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = cardFg.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. CHARTS PODIUM & RANKED TRACK DECK + REGION SELECTOR
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ChartRegionSelectorRow(
    selectedCountryName: String,
    onSelectRegion: (String, String?) -> Unit,
    onOpenFullCharts: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    val useLiquidSegmented = LocalGlassEffectConfig.current.globalEnabled && isGlassAllowed()
    if (useLiquidSegmented) {
        val regionLabels = remember { EXPLORE_CHART_REGIONS.map { it.first } }
        LiquidSegmentedControl(
            options = regionLabels,
            selectedIndex = EXPLORE_CHART_REGIONS.indexOfFirst { it.first == selectedCountryName }.coerceAtLeast(0),
            onOptionSelected = { index ->
                EXPLORE_CHART_REGIONS.getOrNull(index)?.let { (name, code) ->
                    onSelectRegion(name, code)
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EXPLORE_CHART_REGIONS.forEach { (name, code) ->
                ExploreFilterChip(
                    text = name,
                    isSelected = selectedCountryName == name,
                    onClick = { onSelectRegion(name, code) }
                )
            }
        }
    }
}

@Composable
private fun ChartsPodiumAndRankedDeck(
    songs: List<SongItem>,
    sectionTitle: String,
    currentSongId: String?,
    isPlaying: Boolean,
    playerViewModel: PlayerViewModel,
    onMoreOptionsClick: (Song) -> Unit = {}
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return

    val podiumSongs = remember(nativeSongs) { nativeSongs.take(3) }
    val deckColumns = remember(nativeSongs) {
        nativeSongs.drop(3).chunked(3)
    }
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top 3 Podium Row (Bigger expressive tinted editorial cards)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = podiumSongs,
                key = { idx, s -> "podium_${idx}_${s.id}" },
                contentType = { _, _ -> "chart_podium" }
            ) { index, song ->
                val rank = index + 1
                val isCurrent = currentSongId == song.id
                val (tintedBg, tintedFg) = remember(song.id, colorScheme) {
                    exploreExpressiveTintPair(song.id, colorScheme)
                }
                val cardBg = if (isCurrent) colorScheme.primaryContainer else tintedBg
                val cardFg = if (isCurrent) colorScheme.onPrimaryContainer else tintedFg
                val rankPolygon = remember(rank) {
                    when (rank) {
                        1 -> MaterialShapes.VerySunny
                        2 -> MaterialShapes.SoftBurst
                        else -> MaterialShapes.Cookie9Sided
                    }
                }
                val rankBadgeShape = rankPolygon.toShape()

                Card(
                    modifier = Modifier
                        .width(184.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .combinedClickable(
                            onClick = {
                                playerViewModel.showAndPlaySong(song, nativeSongs, sectionTitle)
                            },
                            onLongClick = { onMoreOptionsClick(song) }
                        ),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        ) {
                            SmartImage(
                                crossfadeDurationMillis = 0,
                                model = song.albumArtUriString,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = rankBadgeShape,
                                color = colorScheme.primary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(40.dp)
                                    .align(Alignment.TopStart)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "#$rank",
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onPrimary
                                    )
                                }
                            }

                            if (isCurrent && isPlaying) {
                                Surface(
                                    shape = CircleShape,
                                    color = colorScheme.surface.copy(alpha = 0.9f),
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(34.dp)
                                        .align(Alignment.BottomEnd)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        PlayingEqIcon(
                                            modifier = Modifier.size(16.dp),
                                            color = colorScheme.primary,
                                            isPlaying = true
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = song.title,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = cardFg
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = song.artist,
                                fontFamily = GoogleSansRounded,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = cardFg.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }
        }

        // Ranked 3-Per-Column Horizontal Track Deck (#4+) — Material You Expressive grouped cards
        if (deckColumns.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = deckColumns,
                    key = { colIdx, _ -> "chart_col_$colIdx" },
                    contentType = { _, _ -> "chart_deck_col" }
                ) { colIdx, columnSongs ->
                    Column(
                        modifier = Modifier.width(316.dp),
                        verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
                    ) {
                        columnSongs.forEachIndexed { rowIdx, song ->
                            val rankNum = 4 + colIdx * 3 + rowIdx
                            val isCurrent = currentSongId == song.id
                            val rowShape = expressiveGroupedCardShape(rowIdx, columnSongs.size)
                            Surface(
                                onClick = {
                                    playerViewModel.showAndPlaySong(song, nativeSongs, sectionTitle)
                                },
                                shape = rowShape,
                                color = if (isCurrent) colorScheme.primaryContainer
                                else colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = rankNum.toString(),
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCurrent) colorScheme.onPrimaryContainer
                                        else colorScheme.primary,
                                        modifier = Modifier.width(24.dp),
                                        textAlign = TextAlign.Center
                                    )

                                    SmartImage(
                                        crossfadeDurationMillis = 0,
                                        model = song.albumArtUriString,
                                        contentDescription = song.title,
                                        contentScale = ContentScale.Crop,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.size(56.dp)
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            fontFamily = GoogleSansRounded,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (isCurrent) colorScheme.onPrimaryContainer
                                            else colorScheme.onSurface
                                        )
                                        Text(
                                            text = song.artist,
                                            fontFamily = GoogleSansRounded,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (isCurrent) colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            else colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (isCurrent && isPlaying) {
                                        PlayingEqIcon(
                                            modifier = Modifier.size(18.dp),
                                            color = colorScheme.onPrimaryContainer,
                                            isPlaying = true
                                        )
                                    } else {
                                        IconButton(
                                            onClick = { onMoreOptionsClick(song) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "More options",
                                                tint = colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. VINYL SLEEVE ALBUM SHOWCASE CAROUSEL
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun VinylAlbumShowcaseCarousel(
    albums: List<AlbumItem>,
    onAlbumClick: (AlbumItem) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = albums,
            key = { idx, album -> "vinyl_album_${idx}_${album.browseId}" },
            contentType = { _, _ -> "vinyl_album" }
        ) { _, album ->
            val hqThumb = album.thumbnail
            val (cardBg, cardFg) = remember(album.browseId, colorScheme) {
                exploreExpressiveTintPair(album.browseId, colorScheme)
            }

            Card(
                onClick = { onAlbumClick(album) },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                modifier = Modifier.width(214.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val labelCol = cardBg
                        Canvas(
                            modifier = Modifier
                                .size(116.dp)
                                .align(Alignment.CenterEnd)
                        ) {
                            val r = size.minDimension * 0.5f
                            drawCircle(color = Color(0xFF19191E), radius = r)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.12f),
                                radius = r * 0.84f,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = r * 0.66f,
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f),
                                radius = r * 0.48f,
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawCircle(color = labelCol, radius = r * 0.30f)
                            drawCircle(color = Color(0xFF19191E), radius = r * 0.09f)
                        }

                        SmartImage(
                            crossfadeDurationMillis = 0,
                            model = hqThumb,
                            contentDescription = album.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(128.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = album.title,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = cardFg
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = album.artists?.joinToString { it.name }.orEmpty().ifBlank { "Album" },
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = cardFg.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 5. WIDESCREEN 16:9 VIDEO CAROUSEL
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun VideoShowcaseCarousel(
    videos: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String
) {
    val nativeVideos = remember(videos) { videos.map { it.toNativeSong() } }
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = videos,
            key = { idx, v -> "video_${idx}_${v.id}" }
        ) { idx, videoItem ->
            val nativeSong = nativeVideos[idx]
            val hqThumb = remember(videoItem.thumbnail) { upgradeThumbnailUrlToHighQuality(videoItem.thumbnail) }

            Card(
                onClick = {
                    playerViewModel.showAndPlaySong(nativeSong, nativeVideos, sectionTitle)
                },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .width(284.dp)
                    .height(166.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SmartImage(
                        crossfadeDurationMillis = 0,
                        model = hqThumb,
                        contentDescription = videoItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = videoItem.title,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color.White
                            )
                            Text(
                                text = videoItem.artists.joinToString { it.name },
                                fontFamily = GoogleSansRounded,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                                    contentDescription = "Play Video",
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 6. CLEAN MOODS & GENRES SECTION (NO COLORED BORDERS OR PASTEL FILLS)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ExploreMoodsAndGenresSection(
    remoteSections: List<YouTube.MoodsAndGenresSection>,
    navController: NavController,
    onSelectQuickMood: (String) -> Unit,
    isCompactPreview: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    val stripeColors = remember(colorScheme) {
        listOf(
            colorScheme.primary,
            colorScheme.secondary,
            colorScheme.tertiary
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionHeader(
            title = "Moods & Genres",
            actionLabel = if (isCompactPreview) "See All" else null,
            onActionClick = if (isCompactPreview) {
                { navController.navigateSafely(Screen.MoodsAndGenres.route) }
            } else null
        )

        if (remoteSections.isNotEmpty()) {
            remoteSections.forEachIndexed { sIdx, section ->
                if (!isCompactPreview) {
                    Text(
                        text = section.title,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                val displayItems = if (isCompactPreview) section.items.take(8) else section.items
                val pairs = remember(displayItems) { displayItems.chunked(2) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
                ) {
                    pairs.forEachIndexed { pIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
                        ) {
                            rowItems.forEachIndexed { cIdx, item ->
                                val stripe = stripeColors[(sIdx + pIdx + cIdx) % stripeColors.size]
                                val cellShape = expressiveMoodGridShape(pIdx, pairs.size, cIdx, rowItems.size)
                                val accentShape = expressiveArtistShape(sIdx + pIdx * 2 + cIdx)

                                Surface(
                                    onClick = {
                                        navController.navigateSafely(
                                            Screen.MoodDetail.createRoute(
                                                title = item.title,
                                                browseId = item.browseId,
                                                params = item.params
                                            )
                                        )
                                    },
                                    shape = cellShape,
                                    color = colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                        .expressiveTapColorWave(
                                            waveColor = stripe.copy(alpha = 0.28f),
                                            shape = cellShape
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(accentShape)
                                                .background(stripe.copy(alpha = 0.85f))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = item.title,
                                            fontFamily = GoogleSansRounded,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else {
            val pairs = remember { MOOD_CHIPS.chunked(2) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
            ) {
                pairs.forEachIndexed { pIdx, rowMoods ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
                    ) {
                        rowMoods.forEachIndexed { cIdx, mood ->
                            val stripe = stripeColors[(pIdx + cIdx) % stripeColors.size]
                            val cellShape = expressiveMoodGridShape(pIdx, pairs.size, cIdx, rowMoods.size)
                            val accentShape = expressiveArtistShape(pIdx * 2 + cIdx)
                            Surface(
                                onClick = { onSelectQuickMood(mood) },
                                shape = cellShape,
                                color = colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(62.dp)
                                    .expressiveTapColorWave(
                                        waveColor = stripe.copy(alpha = 0.28f),
                                        shape = cellShape
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(accentShape)
                                            .background(stripe.copy(alpha = 0.85f))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = mood,
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (rowMoods.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 7. DYNAMIC SHELF ROUTER
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RenderExpressiveExploreShelf(
    section: saurav.shru.pixelmusic.innertube.pages.HomePage.Section,
    shelfIndex: Int,
    navController: NavController,
    playerViewModel: PlayerViewModel,
    onSongMoreOptions: (Song) -> Unit = {}
) {
    val titleLower = section.title.lowercase()
    val songItems = remember(section.items) { section.items.filterIsInstance<SongItem>() }
    val albumItems = remember(section.items) { section.items.filterIsInstance<AlbumItem>() }
    val artistItems = remember(section.items) { section.items.filterIsInstance<ArtistItem>() }
    val playlistItems = remember(section.items) { section.items.filterIsInstance<PlaylistItem>() }

    val isAllSongs = songItems.size == section.items.size && songItems.isNotEmpty()
    val isAllAlbums = albumItems.size == section.items.size && albumItems.isNotEmpty()
    val isAllArtists = artistItems.size == section.items.size && artistItems.isNotEmpty()
    val isAllPlaylists = playlistItems.size == section.items.size && playlistItems.isNotEmpty()

    when {
        artistItems.isNotEmpty() && (isAllArtists || titleLower.startsWith("similar to") || titleLower.contains("fans also like") || titleLower.contains("favorite artists")) -> {
            SimilarArtistsCarousel(
                artists = artistItems,
                navController = navController,
                playerViewModel = playerViewModel,
                onSongMoreOptions = onSongMoreOptions
            )
        }

        isAllAlbums || titleLower.contains("liked albums") -> {
            VinylAlbumShowcaseCarousel(
                albums = albumItems,
                onAlbumClick = { album ->
                    navController.navigateSafely(Screen.AlbumDetail.createRoute(album.browseId))
                }
            )
        }

        isAllSongs && (titleLower.contains("video") || titleLower.contains("live") || titleLower.contains("performance")) -> {
            VideoShowcaseCarousel(
                videos = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title
            )
        }

        isAllSongs && (titleLower.contains("trending") || titleLower.contains("hits") || titleLower.contains("top songs")) -> {
            ExploreTrendingCarousel(
                songs = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title,
                onMoreOptionsClick = onSongMoreOptions
            )
        }

        isAllSongs && (titleLower.contains("discover") || titleLower.contains("daily")) -> {
            ExploreDiscoverCardsCarousel(
                songs = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title,
                onMoreOptionsClick = onSongMoreOptions
            )
        }

        isAllSongs && titleLower.contains("shorts") -> {
            ExploreShortsVerticalCardsCarousel(
                songs = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title,
                onMoreOptionsClick = onSongMoreOptions
            )
        }

        isAllSongs && (titleLower.contains("forgotten") || titleLower.contains("favourite") || titleLower.contains("favorite") || titleLower.contains("listen again")) -> {
            ExploreNostalgiaVinylCarousel(
                songs = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title,
                onMoreOptionsClick = onSongMoreOptions
            )
        }

        isAllSongs && (titleLower.contains("cover") || titleLower.contains("remix")) -> {
            ExploreCoversAndRemixesCarousel(
                songs = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title,
                onMoreOptionsClick = onSongMoreOptions
            )
        }

        isAllSongs -> {
            ExploreGeneralSongsCarousel(
                songs = songItems,
                playerViewModel = playerViewModel,
                sectionTitle = section.title,
                onMoreOptionsClick = onSongMoreOptions
            )
        }

        isAllPlaylists || titleLower.contains("mixed for you") || titleLower.contains("daily discover") || titleLower.contains("community") || titleLower.contains("your playlists") -> {
            MixedStationCarousel(
                items = section.items,
                navController = navController,
                playerViewModel = playerViewModel
            )
        }

        else -> {
            YTItemCarousel(
                items = section.items,
                navController = navController,
                playerViewModel = playerViewModel,
                sectionTitle = section.title
            )
        }
    }
}

@Composable
private fun ExploreEmptyState(
    message: String,
    subMessage: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = GoogleSansRounded,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = subMessage,
            fontFamily = GoogleSansRounded,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExploreTrendingCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String,
    onMoreOptionsClick: (Song) -> Unit
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return
    val carouselState = rememberCarouselState { nativeSongs.size }
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val colorScheme = MaterialTheme.colorScheme

    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = 284.dp,
        itemSpacing = 8.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(206.dp)
    ) { index ->
        val song = nativeSongs[index]
        val isCurrent = currentSongId == song.id
        val isCurrentPlaying = isCurrent && isPlayingNow

        Box(
            modifier = Modifier
                .fillMaxSize()
                .maskClip(MaterialTheme.shapes.extraLarge)
                .background(colorScheme.surfaceContainerLow)
                .combinedClickable(
                    onClick = {
                        playerViewModel.showAndPlaySong(
                            song = song,
                            contextSongs = nativeSongs,
                            queueName = sectionTitle
                        )
                    },
                    onLongClick = { onMoreOptionsClick(song) }
                )
        ) {
            SmartImage(
                crossfadeDurationMillis = 0,
                model = song.albumArtUriString,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                shape = CircleShape,
                color = if (index < 3) colorScheme.primary else Color.Black.copy(alpha = 0.65f),
                contentColor = if (index < 3) colorScheme.onPrimary else Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "#${index + 1}",
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            FilledTonalIconButton(
                onClick = { onMoreOptionsClick(song) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(34.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Options",
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isCurrentPlaying) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                PlayingEqIcon(
                                    modifier = Modifier.size(15.dp),
                                    color = colorScheme.onPrimary,
                                    isPlaying = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExploreDiscoverCardsCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String,
    onMoreOptionsClick: (Song) -> Unit
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = nativeSongs,
            key = { idx, s -> "discover_${idx}_${s.id}" }
        ) { _, song ->
            val isCurrent = currentSongId == song.id
            val isCurrentPlaying = isCurrent && isPlayingNow
            val (tintedBg, tintedFg) = remember(song.id, colorScheme) {
                exploreExpressiveTintPair(song.id, colorScheme)
            }
            val cardBg = if (isCurrent) colorScheme.primaryContainer else tintedBg
            val cardFg = if (isCurrent) colorScheme.onPrimaryContainer else tintedFg

            Card(
                modifier = Modifier
                    .width(184.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .combinedClickable(
                        onClick = {
                            playerViewModel.showAndPlaySong(
                                song = song,
                                contextSongs = nativeSongs,
                                queueName = sectionTitle
                            )
                        },
                        onLongClick = { onMoreOptionsClick(song) }
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(174.dp)
                    ) {
                        SmartImage(
                            crossfadeDurationMillis = 0,
                            model = song.albumArtUriString,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        FilledTonalIconButton(
                            onClick = { onMoreOptionsClick(song) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(30.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.5f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Options",
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (isCurrent) colorScheme.primary else Color.Black.copy(alpha = 0.65f),
                            contentColor = if (isCurrent) colorScheme.onPrimary else Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isCurrentPlaying) {
                                    PlayingEqIcon(
                                        modifier = Modifier.size(16.dp),
                                        color = if (isCurrent) colorScheme.onPrimary else Color.White,
                                        isPlaying = true
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                                        contentDescription = "Play",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = song.title,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = cardFg
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = cardFg.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExploreShortsVerticalCardsCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String,
    onMoreOptionsClick: (Song) -> Unit
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = nativeSongs,
            key = { idx, s -> "shorts_${idx}_${s.id}" }
        ) { _, song ->
            val isCurrent = currentSongId == song.id
            val isCurrentPlaying = isCurrent && isPlayingNow

            Card(
                modifier = Modifier
                    .width(164.dp)
                    .height(246.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .combinedClickable(
                        onClick = {
                            playerViewModel.showAndPlaySong(
                                song = song,
                                contextSongs = nativeSongs,
                                queueName = sectionTitle
                            )
                        },
                        onLongClick = { onMoreOptionsClick(song) }
                    ),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SmartImage(
                        crossfadeDurationMillis = 0,
                        model = song.albumArtUriString,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    FilledTonalIconButton(
                        onClick = { onMoreOptionsClick(song) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(30.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.5f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.55f),
                                        Color.Black.copy(alpha = 0.92f)
                                    )
                                )
                            )
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrentPlaying) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFF0033),
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        PlayingEqIcon(
                                            modifier = Modifier.size(12.dp),
                                            color = Color.White,
                                            isPlaying = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExploreNostalgiaVinylCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String,
    onMoreOptionsClick: (Song) -> Unit
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = nativeSongs,
            key = { idx, s -> "vinyl_${idx}_${s.id}" }
        ) { _, song ->
            val isCurrent = currentSongId == song.id
            val isCurrentPlaying = isCurrent && isPlayingNow
            val (tintedBg, _) = remember(song.id, colorScheme) {
                exploreExpressiveTintPair(song.id, colorScheme)
            }

            Card(
                modifier = Modifier
                    .width(214.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .combinedClickable(
                        onClick = {
                            playerViewModel.showAndPlaySong(
                                song = song,
                                contextSongs = nativeSongs,
                                queueName = sectionTitle
                            )
                        },
                        onLongClick = { onMoreOptionsClick(song) }
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) colorScheme.primaryContainer else tintedBg
                )
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1E1E1E),
                            border = BorderStroke(1.dp, Color(0xFF333333)),
                            modifier = Modifier
                                .size(136.dp)
                                .align(Alignment.CenterEnd)
                                .offset(x = 12.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF111111),
                                    border = BorderStroke(1.dp, Color(0xFF2A2A2A)),
                                    modifier = Modifier.size(92.dp)
                                ) {}
                                Surface(
                                    shape = CircleShape,
                                    color = colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black,
                                            modifier = Modifier.size(10.dp)
                                        ) {}
                                    }
                                }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .size(132.dp)
                                .align(Alignment.CenterStart),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                SmartImage(
                                    crossfadeDurationMillis = 0,
                                    model = song.albumArtUriString,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                Surface(
                                    shape = CircleShape,
                                    color = if (isCurrent) colorScheme.primary else Color.Black.copy(alpha = 0.65f),
                                    contentColor = if (isCurrent) colorScheme.onPrimary else Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isCurrentPlaying) {
                                            PlayingEqIcon(
                                                modifier = Modifier.size(14.dp),
                                                color = if (isCurrent) colorScheme.onPrimary else Color.White,
                                                isPlaying = true
                                            )
                                        } else {
                                            Icon(
                                                painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                                                contentDescription = "Play",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        FilledTonalIconButton(
                            onClick = { onMoreOptionsClick(song) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(28.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.8f),
                                contentColor = colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Options",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = song.title,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface
                    )
                    Text(
                        text = song.artist,
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isCurrent) colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExploreCoversAndRemixesCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String,
    onMoreOptionsClick: (Song) -> Unit
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val pairs = remember(nativeSongs) { nativeSongs.chunked(2) }
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = pairs,
            key = { idx, pair -> "covers_col_${idx}_${pair.firstOrNull()?.id}" }
        ) { _, pair ->
            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)) {
                pair.forEachIndexed { rowIdx, song ->
                    val isCurrent = currentSongId == song.id
                    val isCurrentPlaying = isCurrent && isPlayingNow
                    val rowShape = expressiveGroupedCardShape(rowIdx, pair.size)

                    Card(
                        modifier = Modifier
                            .width(296.dp)
                            .height(76.dp)
                            .clip(rowShape)
                            .combinedClickable(
                                onClick = {
                                    playerViewModel.showAndPlaySong(
                                        song = song,
                                        contextSongs = nativeSongs,
                                        queueName = sectionTitle
                                    )
                                },
                                onLongClick = { onMoreOptionsClick(song) }
                            ),
                        shape = rowShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                SmartImage(
                                    crossfadeDurationMillis = 0,
                                    model = song.albumArtUriString,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (isCurrentPlaying) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            PlayingEqIcon(
                                                modifier = Modifier.size(16.dp),
                                                color = Color.White,
                                                isPlaying = true
                                            )
                                        }
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = colorScheme.tertiaryContainer,
                                        contentColor = colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = "REMIX",
                                            fontFamily = GoogleSansRounded,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = song.title,
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = song.artist,
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    else colorScheme.onSurfaceVariant
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { onMoreOptionsClick(song) },
                                modifier = Modifier.size(32.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                                    contentColor = colorScheme.onSurface
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Options",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExploreGeneralSongsCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String,
    onMoreOptionsClick: (Song) -> Unit
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    if (nativeSongs.isEmpty()) return
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val colorScheme = MaterialTheme.colorScheme

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = nativeSongs,
            key = { idx, s -> "gen_song_${idx}_${s.id}" }
        ) { _, song ->
            val isCurrent = currentSongId == song.id
            val isCurrentPlaying = isCurrent && isPlayingNow
            val (tintedBg, tintedFg) = remember(song.id, colorScheme) {
                exploreExpressiveTintPair(song.id, colorScheme)
            }
            val cardBg = if (isCurrent) colorScheme.primaryContainer else tintedBg
            val cardFg = if (isCurrent) colorScheme.onPrimaryContainer else tintedFg

            Card(
                modifier = Modifier
                    .width(184.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .combinedClickable(
                        onClick = {
                            playerViewModel.showAndPlaySong(
                                song = song,
                                contextSongs = nativeSongs,
                                queueName = sectionTitle
                            )
                        },
                        onLongClick = { onMoreOptionsClick(song) }
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(174.dp)
                    ) {
                        SmartImage(
                            crossfadeDurationMillis = 0,
                            model = song.albumArtUriString,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        FilledTonalIconButton(
                            onClick = { onMoreOptionsClick(song) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(32.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.55f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Options",
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        if (isCurrentPlaying) {
                            Surface(
                                shape = CircleShape,
                                color = colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    PlayingEqIcon(
                                        modifier = Modifier.size(14.dp),
                                        color = colorScheme.onPrimary,
                                        isPlaying = true
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = song.title,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge,
                            color = cardFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.bodySmall,
                            color = cardFg.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 8. CAROUSELS & PUBLIC COMPONENTS (CLEAN, BORDERLESS SURFACES)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SongPillsCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    val rows = remember(nativeSongs) {
        val row1 = mutableListOf<Song>()
        val row2 = mutableListOf<Song>()
        nativeSongs.forEachIndexed { i, s ->
            if (i % 2 == 0) row1.add(s) else row2.add(s)
        }
        listOf(row1, row2).filter { it.isNotEmpty() }
    }
    val scrollState = rememberScrollState()
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
    ) {
        rows.forEachIndexed { rowIndex, rowSongs ->
            val pillShape = expressiveGroupedCardShape(rowIndex, rows.size)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowSongs.forEach { song ->
                    val isCurrent = currentSongId == song.id
                    Surface(
                        onClick = {
                            playerViewModel.showAndPlaySong(
                                song = song,
                                contextSongs = nativeSongs,
                                queueName = sectionTitle
                            )
                        },
                        shape = pillShape,
                        color = if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .width(256.dp)
                            .height(64.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SmartImage(
                                crossfadeDurationMillis = 0,
                                model = song.albumArtUriString,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(48.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface
                                )
                                Text(
                                    text = song.artist,
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    else colorScheme.onSurfaceVariant
                                )
                            }
                            if (isCurrent && isPlayingNow) {
                                PlayingEqIcon(
                                    modifier = Modifier.size(16.dp),
                                    color = colorScheme.onPrimaryContainer,
                                    isPlaying = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongBigBoxCarousel(
    songs: List<SongItem>,
    playerViewModel: PlayerViewModel,
    sectionTitle: String
) {
    val nativeSongs = remember(songs) { songs.map { it.toNativeSong() } }
    val currentSongId by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = nativeSongs,
            key = { idx, song -> "bigbox_${idx}_${song.id}" }
        ) { _, song ->
            val isThisSong = song.id == currentSongId
            val isThisSongPlaying = isThisSong && isPlayingNow

            SongBigBoxItem(
                song = song,
                isThisSongPlaying = isThisSongPlaying,
                onClick = {
                    playerViewModel.showAndPlaySong(
                        song = song,
                        contextSongs = nativeSongs,
                        queueName = sectionTitle
                    )
                },
                onPlayPauseClick = {
                    if (isThisSong) {
                        playerViewModel.playPause()
                    } else {
                        playerViewModel.showAndPlaySong(
                            song = song,
                            contextSongs = nativeSongs,
                            queueName = sectionTitle
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun SongBigBoxItem(
    song: Song,
    isThisSongPlaying: Boolean,
    onClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
        modifier = modifier
            .width(280.dp)
            .wrapContentHeight()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmartImage(
                crossfadeDurationMillis = 0,
                model = song.albumArtUriString,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(64.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colorScheme.onSurfaceVariant
                )
            }
            FilledIconButton(
                onClick = onPlayPauseClick,
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                )
            ) {
                if (isThisSongPlaying) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_pause_filled_24),
                        contentDescription = "Pause",
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                        contentDescription = "Play",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MixedStationCarousel(
    items: List<YTItem>,
    navController: NavController,
    playerViewModel: PlayerViewModel
) {
    val colorScheme = MaterialTheme.colorScheme
    val stablePlayerState by playerViewModel.stablePlayerState.collectAsStateWithLifecycle(initialValue = null)
    val isPlayingNow = stablePlayerState?.isPlaying == true
    val currentSongId = stablePlayerState?.currentSong?.id

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = items,
            key = { idx, item -> "mix_station_${idx}_${item.id}" }
        ) { _, item ->
            val rawThumb = when (item) {
                is PlaylistItem -> item.thumbnail
                is AlbumItem -> item.thumbnail
                is SongItem -> item.thumbnail
                else -> null
            }
            val hqThumb = remember(rawThumb) { 
                // Mix stations have complex thumbnails that get broken by quality upgrades, so use raw
                if (item is PlaylistItem && item.title.contains("Mix", ignoreCase = true) || item is PlaylistItem && item.title.contains("for you", ignoreCase = true)) {
                    rawThumb
                } else {
                    upgradeThumbnailUrlToHighQuality(rawThumb) 
                }
            }
            val title = when (item) {
                is PlaylistItem -> item.title
                is AlbumItem -> item.title
                is SongItem -> item.title
                else -> ""
            }
            val subtitle = when (item) {
                is PlaylistItem -> item.author?.name ?: "Mix Station"
                is AlbumItem -> item.artists?.firstOrNull()?.name ?: "Album"
                is SongItem -> item.artists.firstOrNull()?.name ?: "Song"
                else -> ""
            }
            val (cardBg, cardFg) = remember(item.id, title, colorScheme) {
                exploreExpressiveTintPair("${item.id}_$title", colorScheme)
            }

            Card(
                onClick = {
                    when (item) {
                        is PlaylistItem -> navController.navigateSafely(Screen.PlaylistDetail.createRoute(item.id))
                        is AlbumItem -> navController.navigateSafely(Screen.AlbumDetail.createRoute(item.browseId))
                        is SongItem -> playerViewModel.showAndPlaySong(item.toNativeSong())
                        else -> {}
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                modifier = Modifier
                    .width(190.dp)
                    .wrapContentHeight()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(182.dp)
                    ) {
                        SmartImage(
                            crossfadeDurationMillis = 0,
                            model = hqThumb,
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        val isPlayingThis = when (item) {
                            is SongItem -> item.id == currentSongId && isPlayingNow
                            else -> false
                        }
                        Surface(
                            onClick = {
                                if (isPlayingThis) {
                                    playerViewModel.playPause()
                                } else {
                                    when (item) {
                                        is PlaylistItem -> navController.navigateSafely(Screen.PlaylistDetail.createRoute(item.id))
                                        is AlbumItem -> navController.navigateSafely(Screen.AlbumDetail.createRoute(item.browseId))
                                        is SongItem -> playerViewModel.showAndPlaySong(item.toNativeSong())
                                        else -> {}
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = colorScheme.primary,
                            tonalElevation = 0.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isPlayingThis) {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_pause_filled_24),
                                        contentDescription = "Pause",
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                                        contentDescription = "Play",
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = title,
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = cardFg
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = cardFg.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun YTItemCarousel(
    items: List<YTItem>,
    navController: NavController,
    playerViewModel: PlayerViewModel,
    sectionTitle: String
) {
    val contextSongs = remember(items) {
        items.filterIsInstance<SongItem>().map { it.toNativeSong() }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = items,
            key = { idx, item -> "yt_item_${idx}_${item.id}" }
        ) { _, item ->
            when (item) {
                is SongItem -> {
                    SongCardItem(
                        song = item.toNativeSong(),
                        onClick = {
                            playerViewModel.showAndPlaySong(
                                song = item.toNativeSong(),
                                contextSongs = contextSongs,
                                queueName = sectionTitle
                            )
                        }
                    )
                }
                is AlbumItem -> {
                    AlbumCarouselItem(
                        album = item,
                        onClick = { navController.navigateSafely(Screen.AlbumDetail.createRoute(item.browseId)) }
                    )
                }
                is PlaylistItem -> {
                    PlaylistCardItem(
                        playlist = item,
                        onClick = { navController.navigateSafely(Screen.PlaylistDetail.createRoute(item.id)) }
                    )
                }
                is ArtistItem -> {
                    ArtistCardItem(
                        artist = item,
                        onClick = { navController.navigateSafely(Screen.ArtistDetail.createRoute(item.id)) }
                    )
                }
            }
        }
    }
}

@Composable
fun SongCardItem(
    song: Song,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val (cardBg, cardFg) = remember(song.id, colorScheme) {
        exploreExpressiveTintPair(song.id, colorScheme)
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.width(174.dp)
    ) {
        Column {
            SmartImage(
                crossfadeDurationMillis = 0,
                model = song.albumArtUriString,
                contentDescription = song.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = song.title,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
fun AnimatedSparklesIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val gradientBrush = remember(colors) {
        Brush.linearGradient(
            colors = listOf(colors.primary, colors.tertiary)
        )
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(gradientBrush)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.rounded_auto_awesome_24),
            contentDescription = "Smart Mix",
            modifier = Modifier.size(20.dp),
            tint = colors.onPrimary
        )
    }
}

@Composable
fun RecentMixCardItem(
    playlist: Playlist,
    playerViewModel: PlayerViewModel,
    onClick: () -> Unit
) {
    val previewSongIds = remember(playlist.songIds) { playlist.songIds.take(4) }
    var playlistSongs by remember(previewSongIds) {
        mutableStateOf<List<Song>?>(if (previewSongIds.isEmpty()) emptyList() else null)
    }
    LaunchedEffect(previewSongIds) {
        if (previewSongIds.isNotEmpty()) {
            playlistSongs = playerViewModel.getSongs(previewSongIds)
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val (cardBg, cardFg) = remember(playlist.id, colorScheme) {
        exploreExpressiveTintPair(playlist.id, colorScheme)
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.width(174.dp)
    ) {
        Column {
            PlaylistCover(
                playlist = playlist,
                playlistSongs = playlistSongs ?: emptyList(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp),
                size = 174.dp
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = playlist.name,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Smart Mix",
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
fun ExploreTopBar(
    onSettingsClick: () -> Unit,
    onCreateClick: () -> Unit,
    isScrolled: Boolean = false
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0.4f,
        animationSpec = tween(durationMillis = 300),
        label = "topbar_alpha_transition"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
    ) {
        ProgressiveHeaderBackdrop(
            alpha = animatedAlpha,
            scrimColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.matchParentSize()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, top = 12.dp, end = 20.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
        Text(
            text = "Explore",
            fontFamily = GoogleSansRounded,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 40.sp,
            letterSpacing = 1.sp
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedSparklesIconButton(onClick = onCreateClick)

            FilledIconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Icon(
                    painter = painterResource(R.drawable.rounded_settings_24),
                    contentDescription = stringResource(R.string.settings_top_bar_title),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionLabel: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = GoogleSansRounded
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (onActionClick != null && actionLabel != null) {
            Text(
                text = actionLabel,
                fontFamily = GoogleSansRounded,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun AlbumCarouselItem(
    album: AlbumItem,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val hqThumb = remember(album.thumbnail) { upgradeThumbnailUrlToHighQuality(album.thumbnail) }
    val (cardBg, cardFg) = remember(album.browseId, colorScheme) {
        exploreExpressiveTintPair(album.browseId, colorScheme)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.width(174.dp)
    ) {
        Column {
            SmartImage(
                crossfadeDurationMillis = 0,
                model = hqThumb,
                contentDescription = album.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = album.title,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = album.artists?.joinToString { it.name }.orEmpty().ifBlank { "Album" },
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
fun ArtistCardItem(
    artist: ArtistItem,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val hqThumb = remember(artist.thumbnail) { upgradeThumbnailUrlToHighQuality(artist.thumbnail) }
    val archShape = MaterialShapes.Arch.toShape()
    val (cardBg, cardFg) = remember(artist.id, colorScheme) {
        exploreExpressiveTintPair(artist.id, colorScheme)
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.width(164.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SmartImage(
                crossfadeDurationMillis = 0,
                model = hqThumb,
                contentDescription = artist.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(archShape),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = artist.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansRounded
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = cardFg,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Artist",
                fontFamily = GoogleSansRounded,
                style = MaterialTheme.typography.labelSmall,
                color = cardFg.copy(alpha = 0.78f),
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PlaylistCardItem(
    playlist: PlaylistItem,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val hqThumb = remember(playlist.thumbnail) {
        if (playlist.title.contains("Mix", ignoreCase = true) || playlist.title.contains("for you", ignoreCase = true) || playlist.id.startsWith("RD")) {
            playlist.thumbnail
        } else {
            upgradeThumbnailUrlToHighQuality(playlist.thumbnail)
        }
    }
    val (cardBg, cardFg) = remember(playlist.id, colorScheme) {
        exploreExpressiveTintPair(playlist.id, colorScheme)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.width(174.dp)
    ) {
        Column {
            SmartImage(
                crossfadeDurationMillis = 0,
                model = hqThumb,
                contentDescription = playlist.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = playlist.title,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = playlist.author?.name.orEmpty().ifBlank { "Playlist" },
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = cardFg.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
fun SimilarArtistsCarousel(
    artists: List<ArtistItem>,
    navController: NavController,
    artistTopSongs: Map<String, List<SongItem>> = emptyMap(),
    playerViewModel: PlayerViewModel? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    onRequestArtistTopSongs: (ArtistItem) -> Unit = {},
    onSongMoreOptions: (Song) -> Unit = {}
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            items = artists,
            key = { idx, artist -> "sim_artist_${idx}_${artist.id}" }
        ) { _, artist ->
            val topSongs = artistTopSongs[artist.id].orEmpty()
            LaunchedEffect(artist.id, topSongs.size) {
                if (topSongs.size < 3) {
                    onRequestArtistTopSongs(artist)
                }
            }
            SimilarArtistCardItem(
                artist = artist,
                topSongs = topSongs,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                onArtistClick = { navController.navigateSafely(Screen.ArtistDetail.createRoute(artist.id)) },
                onSongClick = { song, queue ->
                    playerViewModel?.showAndPlaySong(song, queue, artist.title)
                },
                onSongMoreOptions = onSongMoreOptions
            )
        }
    }
}

@Composable
fun SimilarArtistCardItem(
    artist: ArtistItem,
    topSongs: List<SongItem> = emptyList(),
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    onArtistClick: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit = { _, _ -> },
    onSongMoreOptions: (Song) -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val hqThumb = remember(artist.thumbnail) { upgradeThumbnailUrlToHighQuality(artist.thumbnail) }
    val portraitShape = remember { RoundedCornerShape(16.dp) }
    val nativeSongs = remember(topSongs) { topSongs.take(3).map { it.toNativeSong() } }
    val (artistCardBg, artistCardFg) = remember(artist.id, colorScheme) {
        exploreExpressiveTintPair(artist.id, colorScheme)
    }
    val artistContainerShape = remember {
        RoundedCornerShape(
            topStart = 24.dp,
            topEnd = 4.dp,
            bottomStart = 24.dp,
            bottomEnd = 4.dp
        )
    }

    Row(
        modifier = Modifier
            .width(348.dp)
            .height(204.dp),
        horizontalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Rounded-rectangular tinted card containing a rectangular artist portrait + name
        Card(
            onClick = onArtistClick,
            shape = artistContainerShape,
            colors = CardDefaults.cardColors(containerColor = artistCardBg),
            modifier = Modifier
                .width(152.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SmartImage(
                    crossfadeDurationMillis = 0,
                    model = hqThumb,
                    contentDescription = artist.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(portraitShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = artist.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = GoogleSansRounded
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = artistCardFg,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                )
            }
        }

        // Right: Top 3 songs — inner corners (4.dp) facing artist card, outer corners (24.dp) on opposite side
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)
        ) {
            for (rowIdx in 0 until 3) {
                val song = nativeSongs.getOrNull(rowIdx)
                val rowShape = when (rowIdx) {
                    0 -> RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = 24.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 4.dp
                    )
                    2 -> RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = 4.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 24.dp
                    )
                    else -> RoundedCornerShape(4.dp)
                }
                val isCurrent = song != null && currentSongId == song.id
                Surface(
                    onClick = {
                        if (song != null) {
                            onSongClick(song, nativeSongs)
                        } else {
                            onArtistClick()
                        }
                    },
                    shape = rowShape,
                    color = if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (song != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmartImage(
                                crossfadeDurationMillis = 0,
                                model = song.albumArtUriString,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(44.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface
                                )
                                Text(
                                    text = song.artist.ifBlank { artist.title },
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant
                                )
                            }
                            if (isCurrent && isPlaying) {
                                PlayingEqIcon(
                                    modifier = Modifier.size(16.dp),
                                    color = colorScheme.onPrimaryContainer,
                                    isPlaying = true
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.45f)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.5f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
