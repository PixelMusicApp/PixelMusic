package com.saurav.pixelmusic.presentation.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.WidgetStudioConfig
import com.saurav.pixelmusic.data.service.wallpaper.MusicLiveWallpaperStateHolder
import com.saurav.pixelmusic.presentation.components.MiniPlayerHeight
import com.saurav.pixelmusic.presentation.components.PixelToast as Toast
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.ui.glancewidget.ExpressiveBarWidgetReceiver
import com.saurav.pixelmusic.ui.glancewidget.ExpressiveSquareWidgetReceiver
import com.saurav.pixelmusic.ui.glancewidget.ExpressiveWidgetReceiver
import com.saurav.pixelmusic.ui.glancewidget.StudioPalette
import com.saurav.pixelmusic.ui.glancewidget.WidgetLibraryEntry
import com.saurav.pixelmusic.ui.glancewidget.WidgetSlotType
import com.saurav.pixelmusic.ui.glancewidget.WidgetStudioStore
import com.saurav.pixelmusic.ui.glancewidget.floatingWidgetLayouts
import com.saurav.pixelmusic.ui.glancewidget.formatWidgetTime
import com.saurav.pixelmusic.ui.glancewidget.renderBorderedShapedArtBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderCircularProgressArtBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderDiagonalArtBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderDiagonalCornerButtonBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderFullArtScrimBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderLinearProgressBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderLyricsBlobsBgBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderProgressPillBgBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderScallopButtonBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderStadiumArtBitmap
import com.saurav.pixelmusic.ui.glancewidget.studioPath
import com.saurav.pixelmusic.ui.glancewidget.widgetLibraryCatalog
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded

private enum class WidgetGalleryTab(val label: String) {
    FIXED("Fixed Size"),
    DYNAMIC("Dynamic")
}

@OptIn(UnstableApi::class)
@Composable
fun WidgetStudioScreen(
    playerViewModel: PlayerViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }

    val playerState by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
    val playbackPosMs by playerViewModel.currentPlaybackPosition.collectAsStateWithLifecycle()
    val currentSong = playerState.currentSong
    val previewTitle = currentSong?.title?.takeIf { it.isNotBlank() } ?: "Midnight Horizon"
    val previewArtist = currentSong?.displayArtist?.takeIf { it.isNotBlank() }
        ?: currentSong?.artist?.takeIf { it.isNotBlank() }
        ?: "PixelMusic"
    val previewProgress = if (playerState.totalDuration > 0L) {
        (playbackPosMs.toFloat() / playerState.totalDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0.52f
    }

    var cachedAlbumArt by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(currentSong?.albumArtUriString) {
        val uri = currentSong?.albumArtUriString
        cachedAlbumArt = if (!uri.isNullOrBlank()) {
            MusicLiveWallpaperStateHolder.loadCachedAlbumArtBitmap(context, uri)
        } else {
            null
        }
    }

    var selectedTab by remember { mutableStateOf(WidgetGalleryTab.FIXED) }

    fun pinReadyWidget(entry: WidgetLibraryEntry) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        WidgetStudioStore.markPendingPin(context, entry.config)
        val receiverClass = when (entry.slot) {
            WidgetSlotType.SQUARE -> ExpressiveSquareWidgetReceiver::class.java
            WidgetSlotType.BAR -> ExpressiveBarWidgetReceiver::class.java
            WidgetSlotType.CARD -> ExpressiveWidgetReceiver::class.java
        }
        val pickerLabel = when (entry.slot) {
            WidgetSlotType.SQUARE -> "PixelMusic Square (2×2)"
            WidgetSlotType.BAR -> "PixelMusic Bar (4×1)"
            WidgetSlotType.CARD -> "PixelMusic Card (4×2)"
        }
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            appWidgetManager.requestPinAppWidget(
                ComponentName(context, receiverClass),
                null,
                null
            )
        } else {
            Toast.makeText(
                context,
                "Add $pickerLabel from your launcher's widget picker",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val fixedSquares = remember {
        widgetLibraryCatalog.filter { !it.isDynamic && it.slot == WidgetSlotType.SQUARE }
    }
    val fixedBars = remember {
        widgetLibraryCatalog.filter { !it.isDynamic && it.slot == WidgetSlotType.BAR }
    }
    val dynamicCards = remember {
        widgetLibraryCatalog.filter { it.isDynamic }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Material 3 Expressive Header + 2-Section Segmented Tabs
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledIconButton(
                        onClick = onBackClick,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = "Widgets",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Two-section selector: Fixed Size | Dynamic
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WidgetGalleryTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedTab = tab
                                    }
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = MiniPlayerHeight + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (selectedTab == WidgetGalleryTab.FIXED) {
                item(key = "sec_square_title") {
                    SectionHeader("Square", "2×2 fixed widgets • tap any to add")
                }

                item(key = "sec_square_grid") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        fixedSquares.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEach { entry ->
                                    ReadyWidgetCard(
                                        entry = entry,
                                        songTitle = previewTitle,
                                        artistName = previewArtist,
                                        isPlaying = playerState.isPlaying,
                                        progress = previewProgress,
                                        albumArt = cachedAlbumArt,
                                        onAdd = { pinReadyWidget(entry) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                item(key = "sec_bar_title") {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader("Compact Bars", "4×1 fixed pills • tap any to add")
                }

                items(fixedBars.size, key = { fixedBars[it].id }) { idx ->
                    val entry = fixedBars[idx]
                    ReadyWidgetCard(
                        entry = entry,
                        songTitle = previewTitle,
                        artistName = previewArtist,
                        isPlaying = playerState.isPlaying,
                        progress = previewProgress,
                        albumArt = cachedAlbumArt,
                        onAdd = { pinReadyWidget(entry) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                item(key = "sec_dynamic_title") {
                    SectionHeader("Dynamic Cards", "Resizable widgets that adapt to any launcher grid")
                }

                items(dynamicCards.size, key = { dynamicCards[it].id }) { idx ->
                    val entry = dynamicCards[idx]
                    ReadyWidgetCard(
                        entry = entry,
                        songTitle = previewTitle,
                        artistName = previewArtist,
                        isPlaying = playerState.isPlaying,
                        progress = previewProgress,
                        albumArt = cachedAlbumArt,
                        onAdd = { pinReadyWidget(entry) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = GoogleSansRounded,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReadyWidgetCard(
    entry: WidgetLibraryEntry,
    songTitle: String,
    artistName: String,
    isPlaying: Boolean,
    progress: Float,
    albumArt: Bitmap?,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onAdd)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                val targetW = entry.slot.previewWidthDp.dp
                val targetH = entry.slot.previewHeightDp.dp
                val scale = minOf(
                    (maxWidth.value / targetW.value).coerceAtMost(1f),
                    if (entry.slot == WidgetSlotType.SQUARE) 134f / targetH.value else 1f
                ).coerceIn(0.45f, 1f)
                Box(
                    modifier = Modifier.size(targetW * scale, targetH * scale),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(targetW, targetH)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        ReadyWidgetPreview(
                            config = entry.config,
                            width = targetW,
                            height = targetH,
                            songTitle = songTitle,
                            artistName = artistName,
                            isPlaying = isPlaying,
                            progress = progress,
                            albumArt = albumArt
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

private fun shapeFor(name: String): Shape = GenericShape { s, _ ->
    addPath(studioPath(name, name, 1f, s.width, s.height).asComposePath())
}

@Composable
private fun ReadyWidgetPreview(
    config: WidgetStudioConfig,
    width: Dp,
    height: Dp,
    songTitle: String,
    artistName: String,
    isPlaying: Boolean,
    progress: Float,
    albumArt: Bitmap?
) {
    val fixed = StudioPalette.of(config.palette)
    val theme = MaterialTheme.colorScheme
    val isFloating = config.layout in floatingWidgetLayouts
    val isSoft = config.palette == "SYSTEM" || config.palette == "ALBUM_SOFT"

    val background = when {
        isFloating -> Color.Transparent
        fixed != null -> Color(fixed.background)
        config.palette == "SYSTEM" -> theme.surfaceContainerHigh
        config.palette == "ALBUM_SOFT" -> theme.secondaryContainer
        else -> theme.primary
    }
    val onBackground = when {
        fixed != null -> Color(fixed.onBackground)
        isSoft -> theme.onSurface
        else -> theme.onPrimary
    }
    val accent = when {
        fixed != null -> Color(fixed.accent)
        isSoft -> theme.primary
        else -> theme.surface
    }
    val onAccent = when {
        fixed != null -> Color(fixed.onAccent)
        isSoft -> theme.onPrimary
        else -> theme.onSurface
    }
    val container = fixed?.let { Color(it.container) } ?: theme.primaryContainer
    val onContainer = fixed?.let { Color(it.onContainer) } ?: theme.onPrimaryContainer
    val corner = minOf(28.dp, height * 0.32f)

    Box(
        modifier = Modifier
            .size(width, height)
            .clip(RoundedCornerShape(corner))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        when (config.layout) {
            "FLOATING_DISC" -> {
                val side = minOf(width, height)
                val playSz = (side * 0.34f).coerceIn(34.dp, 56.dp)
                val nextSz = (side * 0.28f).coerceIn(30.dp, 46.dp)
                val accentArgb = accent.toArgb()
                val bgArgb = theme.surfaceContainerHigh.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val borderedDisc = remember(artHash, accentArgb, bgArgb) {
                    renderBorderedShapedArtBitmap(albumArt, "CIRCLE", 280, accentArgb, bgArgb).asImageBitmap()
                }
                Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                    Image(bitmap = borderedDisc, contentDescription = null, modifier = Modifier.size(side * 0.94f))
                    Box(Modifier.size(side).padding(3.dp), contentAlignment = Alignment.TopEnd) {
                        Box(Modifier.size(nextSz).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(nextSz * 0.5f))
                        }
                    }
                    Box(Modifier.size(side).padding(3.dp), contentAlignment = Alignment.BottomStart) {
                        PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(playSz))
                    }
                }
            }

            "COOKIE_ART" -> {
                val side = minOf(width, height)
                val playSz = (side * 0.34f).coerceIn(34.dp, 54.dp)
                val pillH = (side * 0.24f).coerceIn(24.dp, 40.dp)
                val pillW = (side * 0.46f).coerceIn(50.dp, 82.dp)
                val accentArgb = accent.toArgb()
                val bgArgb = theme.surfaceContainerHigh.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val borderedCookie = remember(artHash, accentArgb, bgArgb) {
                    renderBorderedShapedArtBitmap(albumArt, "COOKIE_9", 280, accentArgb, bgArgb).asImageBitmap()
                }
                Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                    Image(bitmap = borderedCookie, contentDescription = null, modifier = Modifier.size(side * 0.94f))
                    Box(Modifier.size(side).padding(3.dp), contentAlignment = Alignment.TopEnd) {
                        Row(
                            modifier = Modifier.size(pillW, pillH).clip(CircleShape).background(container),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.size(pillH * 0.56f))
                            Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(pillH * 0.56f))
                        }
                    }
                    Box(Modifier.size(side).padding(3.dp), contentAlignment = Alignment.BottomStart) {
                        Box(Modifier.size(playSz).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                            Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(playSz * 0.5f))
                        }
                    }
                }
            }

            "GRID_2X2" -> {
                val side = minOf(width, height)
                val gap = (side * 0.06f).coerceIn(4.dp, 8.dp)
                val cell = ((side - gap * 3) / 2f).coerceAtLeast(32.dp)
                val containerArgb = container.toArgb()
                val cookieBmp = remember(containerArgb) { renderScallopButtonBitmap(160, "COOKIE", containerArgb).asImageBitmap() }
                Column(Modifier.size(side).padding(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        PreviewArt("CIRCLE", cell, albumArt)
                        Box(Modifier.size(cell).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                            Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(cell * 0.44f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                            Image(bitmap = cookieBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                            Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.size(cell * 0.44f))
                        }
                        Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                            Image(bitmap = cookieBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                            Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(cell * 0.44f))
                        }
                    }
                }
            }

            "DIAGONAL_SPLIT" -> {
                val side = minOf(width, height)
                val cornerSz = side * 0.46f
                val containerArgb = container.toArgb()
                val fallbackArgb = accent.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val diagBmp = remember(artHash, fallbackArgb) { renderDiagonalArtBitmap(albumArt, 260, fallbackArgb).asImageBitmap() }
                val tlBmp = remember(containerArgb) { renderDiagonalCornerButtonBitmap(140, true, containerArgb).asImageBitmap() }
                val brBmp = remember(containerArgb) { renderDiagonalCornerButtonBitmap(140, false, containerArgb).asImageBitmap() }
                Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                    Image(bitmap = diagBmp, contentDescription = null, modifier = Modifier.size(side))
                    Box(Modifier.size(side), contentAlignment = Alignment.TopStart) {
                        Box(Modifier.size(cornerSz), contentAlignment = Alignment.TopStart) {
                            Image(bitmap = tlBmp, contentDescription = null, modifier = Modifier.size(cornerSz))
                            Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.padding(start = cornerSz * 0.18f, top = cornerSz * 0.18f).size(cornerSz * 0.34f))
                        }
                    }
                    Box(Modifier.size(side), contentAlignment = Alignment.BottomEnd) {
                        Box(Modifier.size(cornerSz), contentAlignment = Alignment.BottomEnd) {
                            Image(bitmap = brBmp, contentDescription = null, modifier = Modifier.size(cornerSz))
                            Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.padding(end = cornerSz * 0.18f, bottom = cornerSz * 0.18f).size(cornerSz * 0.34f))
                        }
                    }
                }
            }

            "FULL_ART_SCRIM" -> {
                val scrimArgb = theme.primary.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val bgBmp = remember(artHash, scrimArgb) { renderFullArtScrimBitmap(albumArt, 336, 336, 56f, scrimArgb).asImageBitmap() }
                val barBmp = remember((progress * 40).toInt()) { renderLinearProgressBitmap(280, 42, progress, android.graphics.Color.WHITE, android.graphics.Color.WHITE).asImageBitmap() }
                val playSz = (minOf(width, height) * 0.27f).coerceIn(34.dp, 46.dp)
                val skipSz = (playSz * 0.78f).coerceIn(28.dp, 38.dp)
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(12.dp)) {
                        PreviewAppIconBadge(container, onContainer, 28.dp)
                        Spacer(Modifier.weight(1f))
                        PreviewText(songTitle, 14, Color.White, FontWeight.Bold, maxLines = 2)
                        PreviewText(artistName, 11, Color.White.copy(alpha = 0.84f))
                        Spacer(Modifier.height(4.dp))
                        Image(bitmap = barBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(19.dp))
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            PreviewShapeButton("SQUIRCLE", skipSz, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 16.dp)
                            PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", playSz, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 20.dp)
                            PreviewShapeButton("SQUIRCLE", skipSz, container, onContainer, R.drawable.rounded_skip_next_filled_24, 16.dp)
                        }
                    }
                }
            }

            "WAVY_MINI" -> {
                val artHash = albumArt?.hashCode() ?: 0
                val bgArgb = background.toArgb()
                val containerArgb = container.toArgb()
                val accentArgb = accent.toArgb()
                val onBgArgb = onBackground.toArgb()
                val blobsBg = remember(bgArgb, accentArgb, containerArgb) {
                    renderLyricsBlobsBgBitmap(336, 336, bgArgb, accentArgb, containerArgb, 56f).asImageBitmap()
                }
                val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 280, 110, containerArgb).asImageBitmap() }
                val barBmp = remember((progress * 40).toInt(), accentArgb, onBgArgb) { renderLinearProgressBitmap(280, 42, progress, accentArgb, onBgArgb).asImageBitmap() }
                val btnH = (height * 0.25f).coerceIn(30.dp, 42.dp)
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = blobsBg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(height * 0.34f).clip(CircleShape))
                        Spacer(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PreviewShapeButton("SQUIRCLE", btnH * 0.84f, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 16.dp)
                            PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", btnH, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 18.dp)
                            PreviewShapeButton("SQUIRCLE", btnH * 0.84f, container, onContainer, R.drawable.rounded_skip_next_filled_24, 16.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        Image(bitmap = barBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(19.dp))
                        PreviewText("1:38 / 3:29", 10, onBackground.copy(alpha = 0.8f))
                    }
                }
            }

            "PILL_COOKIES" -> {
                val side = minOf(width, height)
                val gap = 7.dp
                val pillH = (side - gap * 3) * 0.44f
                val btnSide = ((side - gap * 3) / 2f).coerceAtMost((side - gap * 3) * 0.52f)
                val containerArgb = container.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 280, 120, containerArgb).asImageBitmap() }
                Column(Modifier.size(side).padding(gap), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(pillH).clip(CircleShape), contentAlignment = Alignment.Center) {
                        Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "CIRCLE", 38.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 20.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        PreviewShapeButton("COOKIE_9", btnSide, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 24.dp)
                        PreviewShapeButton("COOKIE_9", btnSide, container, onContainer, R.drawable.rounded_skip_next_filled_24, 24.dp)
                    }
                }
            }

            "COMPACT_DISC" -> {
                val side = minOf(width, height)
                val bgArgb = background.toArgb()
                val accentArgb = accent.toArgb()
                val containerArgb = container.toArgb()
                val blobsBg = remember(bgArgb, accentArgb, containerArgb) {
                    renderLyricsBlobsBgBitmap(336, 336, bgArgb, accentArgb, containerArgb, 56f).asImageBitmap()
                }
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = blobsBg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            PreviewArt("CIRCLE", side * 0.34f, albumArt)
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                                PreviewAppIconBadge(container, onContainer, 28.dp)
                            }
                        }
                    Spacer(Modifier.weight(1f))
                    PreviewText(songTitle, 13, onBackground, FontWeight.Bold)
                    PreviewText(artistName, 11, onBackground.copy(alpha = 0.82f))
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreviewShapeButton("SQUIRCLE", 32.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 16.dp)
                        PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 38.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 18.dp)
                        PreviewShapeButton("SQUIRCLE", 32.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 16.dp)
                    }
                }
                }
            }

            "VINYL_WHEEL" -> {
                val side = minOf(width, height)
                val ringBgArgb = theme.surfaceContainerHigh.toArgb()
                val accentArgb = accent.toArgb()
                val containerArgb = container.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val wheelBmp = remember(artHash, (progress * 40).toInt(), ringBgArgb, accentArgb, containerArgb) {
                    renderCircularProgressArtBitmap(albumArt, 280, progress, ringBgArgb, accentArgb, containerArgb).asImageBitmap()
                }
                val btnSz = 32.dp
                Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                    Image(bitmap = wheelBmp, contentDescription = null, modifier = Modifier.size(side))
                    Box(Modifier.size(side).padding(top = 6.dp), contentAlignment = Alignment.TopCenter) {
                        PreviewShapeButton("COOKIE_9", 36.dp, container, onContainer, R.drawable.round_favorite_24, 17.dp)
                    }
                    Box(Modifier.size(side).padding(bottom = 6.dp), contentAlignment = Alignment.BottomCenter) {
                        PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", btnSz, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 17.dp)
                    }
                    Box(Modifier.size(side).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
                        PreviewShapeButton("SQUIRCLE", btnSz, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 16.dp)
                    }
                    Box(Modifier.size(side).padding(end = 6.dp), contentAlignment = Alignment.CenterEnd) {
                        PreviewShapeButton("SQUIRCLE", btnSz, container, onContainer, R.drawable.rounded_skip_next_filled_24, 16.dp)
                    }
                }
            }

            "PILL_BAR" -> {
                val artHash = albumArt?.hashCode() ?: 0
                val containerArgb = container.toArgb()
                val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 240, 100, containerArgb).asImageBitmap() }
                val btnSz = (height * 0.68f).coerceIn(32.dp, 48.dp)
                Row(
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight().clip(CircleShape))
                    PreviewShapeButton("SQUIRCLE", btnSz, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 18.dp)
                    PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", btnSz, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 20.dp)
                    PreviewShapeButton("SQUIRCLE", btnSz, container, onContainer, R.drawable.rounded_skip_next_filled_24, 18.dp)
                }
            }

            "PROGRESS_PILL" -> {
                val fillArgb = container.toArgb()
                val trackArgb = background.toArgb()
                val pillBmp = remember((progress * 40).toInt(), fillArgb, trackArgb) {
                    renderProgressPillBgBitmap(420, 110, progress, fillArgb, trackArgb).asImageBitmap()
                }
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = pillBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 42.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 20.dp)
                        Column(Modifier.weight(1f)) {
                            PreviewText(songTitle, 14, onBackground, FontWeight.Bold)
                            PreviewText(artistName, 11, onBackground.copy(alpha = 0.85f))
                        }
                        PreviewAppIconBadge(background, accent, 34.dp)
                    }
                }
            }

            "COOKIE_BAR" -> {
                Row(
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewArt("CIRCLE", 48.dp, albumArt)
                    Column(Modifier.weight(1f)) {
                        PreviewText(songTitle, 13, onBackground, FontWeight.Bold)
                        PreviewText(artistName, 11, onBackground.copy(alpha = 0.82f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PreviewShapeButton("SQUIRCLE", 34.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 16.dp)
                        PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 44.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 20.dp)
                        PreviewShapeButton("SQUIRCLE", 34.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 16.dp)
                    }
                }
            }

            "EXPRESSIVE_OVAL" -> {
                Row(
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(background).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PreviewAppIconBadge(container, onContainer, 36.dp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PreviewShapeButton("SQUIRCLE", 42.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 20.dp)
                        PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 54.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 24.dp)
                        PreviewShapeButton("SQUIRCLE", 42.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 20.dp)
                    }
                    PreviewShapeButton("COOKIE_9", 40.dp, container, onContainer, R.drawable.round_favorite_24, 19.dp)
                }
            }

            "MEDIA_WAVY" -> {
                val scrimArgb = theme.primary.toArgb()
                val artHash = albumArt?.hashCode() ?: 0
                val bgBmp = remember(artHash, scrimArgb) { renderFullArtScrimBitmap(albumArt, 632, 312, 56f, scrimArgb).asImageBitmap() }
                val barBmp = remember((progress * 40).toInt()) { renderLinearProgressBitmap(320, 42, progress, android.graphics.Color.WHITE, android.graphics.Color.WHITE).asImageBitmap() }
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            PreviewAppIconBadge(container, onContainer, 32.dp)
                            PreviewShapeButton("COOKIE_9", 38.dp, container, onContainer, R.drawable.round_favorite_24, 19.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                PreviewText(songTitle, 16, Color.White, FontWeight.Bold)
                                PreviewText(artistName, 12, Color.White.copy(alpha = 0.84f))
                            }
                            Spacer(Modifier.width(10.dp))
                            PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 46.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 22.dp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewShapeButton("SQUIRCLE", 32.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 17.dp)
                            PreviewText(formatWidgetTime(98000L), 10, Color.White.copy(alpha = 0.86f))
                            Image(bitmap = barBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.weight(1f).height(19.dp))
                            PreviewText(formatWidgetTime(209000L), 10, Color.White.copy(alpha = 0.86f))
                            PreviewShapeButton("SQUIRCLE", 32.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 17.dp)
                        }
                    }
                }
            }

            "SPLIT_STADIUM" -> {
                val artHash = albumArt?.hashCode() ?: 0
                val bgArgb = background.toArgb()
                val accentArgb = accent.toArgb()
                val containerArgb = container.toArgb()
                val blobsBg = remember(bgArgb, accentArgb, containerArgb) {
                    renderLyricsBlobsBgBitmap(632, 312, bgArgb, accentArgb, containerArgb, 56f).asImageBitmap()
                }
                val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 180, 260, containerArgb).asImageBitmap() }
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = blobsBg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            PreviewAppIconBadge(container, onContainer, 32.dp)
                            Spacer(Modifier.weight(1f))
                            PreviewText(songTitle, 15, onBackground, FontWeight.Bold)
                            PreviewText(artistName, 12, onBackground.copy(alpha = 0.82f))
                            Spacer(Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                PreviewShapeButton("SQUIRCLE", 34.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 18.dp)
                                PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 40.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 20.dp)
                                PreviewShapeButton("SQUIRCLE", 34.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 18.dp)
                            }
                        }
                        Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.width(width * 0.34f).fillMaxHeight().clip(CircleShape))
                    }
                }
            }

            "M3_PLAYER_CARD" -> {
                val bgArgb = background.toArgb()
                val accentArgb = accent.toArgb()
                val containerArgb = container.toArgb()
                val onBgArgb = onBackground.toArgb()
                val blobsBg = remember(bgArgb, accentArgb, containerArgb) {
                    renderLyricsBlobsBgBitmap(632, 312, bgArgb, accentArgb, containerArgb, 56f).asImageBitmap()
                }
                val barBmp = remember((progress * 40).toInt(), accentArgb, onBgArgb) {
                    renderLinearProgressBitmap(360, 42, progress, accentArgb, onBgArgb).asImageBitmap()
                }
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = blobsBg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PreviewAppIconBadge(container, onContainer, 32.dp)
                            Column(Modifier.weight(1f)) {
                                PreviewText(songTitle, 14, onBackground, FontWeight.Bold)
                                PreviewText(artistName, 11, onBackground.copy(alpha = 0.82f))
                            }
                            PreviewShapeButton("COOKIE_9", 38.dp, container, onContainer, R.drawable.round_favorite_24, 19.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PreviewShapeButton("COOKIE_9", 44.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 20.dp)
                            Box(Modifier.width(96.dp).height(44.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(22.dp))
                            }
                            PreviewShapeButton("COOKIE_9", 44.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 20.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        Image(bitmap = barBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(20.dp))
                    }
                }
            }

            "LYRICS_BLOBS" -> {
                val bgArgb = background.toArgb()
                val accentArgb = accent.toArgb()
                val containerArgb = container.toArgb()
                val bgBmp = remember(bgArgb, accentArgb, containerArgb) {
                    renderLyricsBlobsBgBitmap(632, 312, bgArgb, accentArgb, containerArgb, 56f).asImageBitmap()
                }
                Box(Modifier.fillMaxSize()) {
                    Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewAppIconBadge(container, onContainer, 30.dp)
                            PreviewText(songTitle, 12, onBackground.copy(alpha = 0.85f), FontWeight.Medium)
                            Spacer(Modifier.weight(1f))
                            PreviewShapeButton("SQUIRCLE", 30.dp, container, onContainer, R.drawable.rounded_skip_previous_filled_24, 16.dp)
                            PreviewShapeButton(if (isPlaying) "SQUIRCLE" else "COOKIE_9", 32.dp, accent, onAccent, if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24, 17.dp)
                            PreviewShapeButton("SQUIRCLE", 30.dp, container, onContainer, R.drawable.rounded_skip_next_filled_24, 16.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        PreviewText("Dancing through the midnight glow", 16, onBackground, FontWeight.Bold, maxLines = 2)
                        Spacer(Modifier.height(2.dp))
                        PreviewText("Lost inside the stereo", 12, onBackground.copy(alpha = 0.72f))
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            "LYRICS" -> {
                Column(Modifier.fillMaxSize().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreviewArt("SQUIRCLE", 34.dp, albumArt)
                        Column(Modifier.weight(1f)) {
                            PreviewText(songTitle, 13, onBackground, FontWeight.Bold)
                            PreviewText(artistName, 11, onBackground.copy(alpha = 0.82f))
                        }
                        PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(38.dp))
                        Box(Modifier.size(38.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewText("Dancing through the midnight glow", 17, onBackground, FontWeight.Bold, maxLines = 2)
                }
            }

            else -> {
                // Expressive Hero
                Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreviewArt(config.shape, minOf(height - 28.dp, 96.dp), albumArt)
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        PreviewText(songTitle, 16, onBackground, FontWeight.Bold)
                        PreviewText(artistName, 12, onBackground.copy(alpha = 0.84f))
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.weight(1f).fillMaxHeight())
                            Box(Modifier.width(48.dp).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(container), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewText(
    text: String,
    sizeSp: Int,
    color: Color,
    weight: FontWeight = FontWeight.Medium,
    maxLines: Int = 1
) {
    Text(
        text = text,
        fontSize = sizeSp.sp,
        fontWeight = weight,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        lineHeight = (sizeSp + 4).sp
    )
}

@Composable
private fun PreviewArt(shape: String, size: Dp, albumArt: Bitmap?) {
    val clipShape = remember(shape) { shapeFor(shape) }
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Box(
        modifier = Modifier
            .size(size)
            .clip(clipShape),
        contentAlignment = Alignment.Center
    ) {
        if (albumArt != null) {
            Image(
                bitmap = albumArt.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(listOf(primary, tertiary)))
            }
        }
    }
}

@Composable
private fun PreviewAppIconBadge(bgColor: Color, tintColor: Color, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_monochrome),
            contentDescription = "PixelMusic",
            tint = tintColor,
            modifier = Modifier.size(size * 0.96f)
        )
    }
}

@Composable
private fun PreviewShapeButton(
    shapeName: String,
    size: Dp,
    bgColor: Color,
    tintColor: Color,
    iconRes: Int,
    iconSize: Dp
) {
    val argb = bgColor.toArgb()
    val bmp = remember(shapeName, argb) {
        renderScallopButtonBitmap(144, shapeName, argb).asImageBitmap()
    }
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.fillMaxSize())
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tintColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PreviewPlayButton(color: Color, tint: Color, isPlaying: Boolean, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (isPlaying) 14.dp else 24.dp))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun WidgetStudioEntryCard(onClick: () -> Unit) {
    SettingsItem(
        title = "Widgets",
        subtitle = "Ready-made fixed & dynamic home screen widgets",
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.rounded_grid_view_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        onClick = onClick
    )
}
