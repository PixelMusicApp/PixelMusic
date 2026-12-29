package com.saurav.pixelmusic.presentation.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.presentation.components.ExpressiveGroupedCardSpacing
import com.saurav.pixelmusic.presentation.components.ExpressiveHeroActionButtons
import com.saurav.pixelmusic.presentation.components.ExpressiveHeroCollageHeader
import com.saurav.pixelmusic.presentation.components.MiniPlayerHeight
import com.saurav.pixelmusic.presentation.components.PlaylistBottomSheet
import com.saurav.pixelmusic.presentation.components.SongInfoBottomSheet
import com.saurav.pixelmusic.presentation.components.expressiveGroupedCardShape
import com.saurav.pixelmusic.presentation.components.expressiveListItemScrollAnimation
import com.saurav.pixelmusic.presentation.components.formatQueueRelativeTime
import com.saurav.pixelmusic.presentation.components.rememberHeroTopScrimAlpha
import com.saurav.pixelmusic.presentation.components.resolveNavBarOccupiedHeight
import com.saurav.pixelmusic.presentation.components.subcomps.EnhancedSongListItem
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.presentation.viewmodel.PlaylistViewModel
import com.saurav.pixelmusic.ui.blur.ProgressiveStatusBarHeaderBackdrop
import com.saurav.pixelmusic.ui.blur.glassRoot
import com.saurav.pixelmusic.ui.blur.rememberGlassState
import com.saurav.pixelmusic.ui.modifiers.scrollMotionBlur
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import com.saurav.pixelmusic.utils.formatDuration
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QueueHistoryDetailScreen(
    entryId: String,
    playerViewModel: PlayerViewModel,
    navController: NavController,
    playlistViewModel: PlaylistViewModel = hiltViewModel(),
) {
    val savedQueues by playerViewModel.savedQueueHistory.collectAsStateWithLifecycle()
    val entry = remember(savedQueues, entryId) {
        savedQueues.firstOrNull { it.id == entryId }
    }
    val songs = remember(entry) {
        entry?.tracks?.map { it.toSong() }.orEmpty().toImmutableList()
    }
    val currentSongId by remember {
        playerViewModel.stablePlayerState.map { it.currentSong?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlaying by remember {
        playerViewModel.stablePlayerState.map { it.isPlaying }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val navBarCompactMode by playerViewModel.navBarCompactMode.collectAsStateWithLifecycle()
    val systemNavBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomBarHeightDp = resolveNavBarOccupiedHeight(systemNavBarInset, navBarCompactMode)
    val favoriteSongIds by playerViewModel.favoriteSongIds.collectAsStateWithLifecycle()
    val selectedSongForInfo by playerViewModel.selectedSongForInfo.collectAsStateWithLifecycle()
    val playlistUiState by playlistViewModel.uiState.collectAsStateWithLifecycle()
    var showSongInfoSheet by remember { mutableStateOf(false) }
    var showPlaylistBottomSheet by remember { mutableStateOf(false) }
    var playlistSheetSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    val haptic = LocalHapticFeedback.current
    val lazyListState = rememberLazyListState()
    val detailGlassState = rememberGlassState()

    val surfaceContainer = MaterialTheme.colorScheme.surface
    val headerColor = MaterialTheme.colorScheme.primary
    val backgroundBrush = remember(surfaceContainer, headerColor) {
        Brush.verticalGradient(
            colors = listOf(
                headerColor.copy(alpha = 0.25f),
                surfaceContainer.copy(alpha = 0.5f),
                surfaceContainer,
            ),
            endY = 1200f,
        )
    }

    if (showSongInfoSheet && selectedSongForInfo != null) {
        val song = selectedSongForInfo!!
        SongInfoBottomSheet(
            song = song,
            isFavorite = favoriteSongIds.contains(song.id),
            onToggleFavorite = { playerViewModel.toggleFavoriteSpecificSong(song) },
            onDismiss = { showSongInfoSheet = false },
            onPlaySong = {
                if (entry != null) {
                    playerViewModel.replayQueueHistoryEntry(entry, startSongId = song.id)
                }
                showSongInfoSheet = false
            },
            onAddToQueue = {
                playerViewModel.addSongToQueue(song)
                showSongInfoSheet = false
            },
            onAddNextToQueue = {
                playerViewModel.addSongNextToQueue(song)
                showSongInfoSheet = false
            },
            onAddToPlayList = {
                playlistSheetSongs = listOf(song)
                showSongInfoSheet = false
                showPlaylistBottomSheet = true
            },
            onDeleteFromDevice = playerViewModel::deleteFromDevice,
            onNavigateToAlbum = {
                navController.navigateSafely(Screen.AlbumDetail.createRoute(song.albumId))
                showSongInfoSheet = false
            },
            onNavigateToArtist = {
                navController.navigateSafely(Screen.ArtistDetail.createRoute(song.artistId))
                showSongInfoSheet = false
            },
            onNavigateToArtistById = { artistId ->
                navController.navigateSafely(Screen.ArtistDetail.createRoute(artistId))
                showSongInfoSheet = false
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
                    coverArtUpdate,
                )
            },
            generateAiMetadata = { fields ->
                playerViewModel.generateAiMetadata(song, fields)
            },
            removeFromListTrigger = {},
            isGeneratingMetadata = false,
            aiMetadataSuccess = false,
            aiError = null,
            onRetryMetadata = { playerViewModel.retryLastMetadataGeneration() },
        )
    }

    if (showPlaylistBottomSheet) {
        PlaylistBottomSheet(
            playlistUiState = playlistUiState,
            songs = playlistSheetSongs,
            onDismiss = { showPlaylistBottomSheet = false },
            bottomBarHeight = bottomBarHeightDp,
            playerViewModel = playerViewModel,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        if (entry == null || songs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Saved queue not found",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val totalDuration = remember(songs) { songs.sumOf { it.duration } }
            val relativeSaved = remember(entry.savedAtEpochMs) {
                formatQueueRelativeTime(entry.savedAtEpochMs)
            }
            val songWord = if (songs.size == 1) "track" else "tracks"
            val subtitle = "${songs.size} $songWord • ${formatDuration(totalDuration)} • $relativeSaved"

            val actionsRow: @Composable (Modifier) -> Unit = { actionsModifier ->
                ExpressiveHeroActionButtons(
                    primaryLabel = "Replay queue",
                    primaryIcon = {
                        Icon(
                            painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                            contentDescription = stringResource(R.string.cd_play),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onPrimaryClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerViewModel.replayQueueHistoryEntry(entry)
                    },
                    primaryEnabled = songs.isNotEmpty(),
                    secondaryLabel = stringResource(R.string.shortcut_shuffle_short),
                    secondaryIcon = {
                        Icon(
                            painter = painterResource(R.drawable.rounded_shuffle_24),
                            contentDescription = stringResource(R.string.shortcut_shuffle_short),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onSecondaryClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerViewModel.replayQueueHistoryEntry(entry, shuffled = true)
                    },
                    secondaryEnabled = songs.isNotEmpty(),
                    modifier = actionsModifier,
                )
            }

            val headerContent: @Composable (Dp, Float, Float) -> Unit = { headerH, pOffset, cAlpha ->
                ExpressiveHeroCollageHeader(
                    title = entry.title,
                    subtitle = subtitle,
                    songs = songs,
                    headerHeight = headerH,
                    parallaxOffset = pOffset,
                    collageAlpha = cAlpha,
                    actionsContent = { actionsRow(Modifier) },
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (isLandscape) {
                    ExpressiveHeroCollageHeader(
                        title = entry.title,
                        subtitle = subtitle,
                        songs = songs,
                        isLandscapeFullHeight = true,
                        bottomContentPadding = MiniPlayerHeight + navBottom + 20.dp,
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                    )
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .weight(if (isLandscape) 0.55f else 1f)
                        .fillMaxHeight()
                        .glassRoot(detailGlassState)
                        .scrollMotionBlur(lazyListState = lazyListState),
                    contentPadding = PaddingValues(
                        top = if (isLandscape) statusTop + 12.dp else 0.dp,
                        bottom = MiniPlayerHeight + navBottom + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing),
                ) {
                    if (isLandscape) {
                        item(key = "queue_history_actions_landscape") {
                            actionsRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                    } else {
                        item(key = "queue_history_header") {
                            val parallaxOffset by remember {
                                derivedStateOf {
                                    if (lazyListState.firstVisibleItemIndex == 0) {
                                        lazyListState.firstVisibleItemScrollOffset * 0.45f
                                    } else {
                                        0f
                                    }
                                }
                            }
                            val collageAlpha by remember {
                                derivedStateOf {
                                    (1f - (lazyListState.firstVisibleItemScrollOffset / 520f)).coerceIn(0f, 1f)
                                }
                            }
                            headerContent(420.dp, parallaxOffset, collageAlpha)
                        }
                    }

                    itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                        EnhancedSongListItem(
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp)
                                .expressiveListItemScrollAnimation(lazyListState),
                            song = song,
                            isCurrentSong = currentSongId == song.id,
                            isPlaying = currentSongId == song.id && isPlaying,
                            customShape = expressiveGroupedCardShape(index, songs.size),
                            onClick = {
                                playerViewModel.replayQueueHistoryEntry(entry, startSongId = song.id)
                            },
                            onMoreOptionsClick = {
                                playerViewModel.selectSongForInfo(song)
                                showSongInfoSheet = true
                            },
                        )
                    }
                }
            }
        }

        // Top action buttons: Back & Delete
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = { navController.popBackStack() },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.clip(CircleShape),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.auth_cd_back),
                )
            }

            if (entry != null) {
                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        playerViewModel.deleteQueueHistoryEntry(entry.id)
                        navController.popBackStack()
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.clip(CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete saved queue",
                    )
                }
            }
        }

        if (LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(80.dp)
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.surfaceContainerLowest.copy(0.5f),
                                MaterialTheme.colorScheme.surfaceContainerLowest,
                            ),
                        ),
                    ),
            )
        }

        ProgressiveStatusBarHeaderBackdrop(
            extraHeight = 60.dp,
            alpha = rememberHeroTopScrimAlpha(lazyListState, heroHeight = 420.dp),
            scrimColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            glassState = detailGlassState,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
