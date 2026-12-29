package com.saurav.pixelmusic.presentation.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import com.saurav.pixelmusic.ui.glancewidget.renderDiagonalArtBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderDiagonalCornerButtonBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderFullArtScrimBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderProgressPillBgBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderScallopButtonBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderStadiumArtBitmap
import com.saurav.pixelmusic.ui.glancewidget.renderWavyProgressBitmap
import com.saurav.pixelmusic.ui.glancewidget.studioArtStyles
import com.saurav.pixelmusic.ui.glancewidget.studioPath
import com.saurav.pixelmusic.ui.glancewidget.studioShapes
import com.saurav.pixelmusic.ui.glancewidget.studioStyleArt
import com.saurav.pixelmusic.ui.glancewidget.widgetLibraryCatalog
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface StudioTarget {
    data object All : StudioTarget
    data object NewDraft : StudioTarget
    data class Single(val widgetId: Int) : StudioTarget
}

private enum class StudioMode { HUB, EDITOR }

private enum class EditorTab(val label: String) {
    STYLE("Style"),
    SHAPE("Shape"),
    COLOR("Color")
}

private data class GridSizePreset(val label: String, val widthDp: Float, val heightDp: Float)

private val studioGridPresets = listOf(
    GridSizePreset("4×1", 316f, 82f),
    GridSizePreset("2×2", 168f, 168f),
    GridSizePreset("4×2", 316f, 148f),
    GridSizePreset("4×3", 316f, 236f),
    GridSizePreset("4×4", 316f, 316f)
)

private val studioStyleOptions = listOf(
    "FLOATING_DISC" to "Floating disc",
    "COOKIE_ART" to "Cookie art",
    "GRID_2X2" to "2×2 grid",
    "DIAGONAL_SPLIT" to "Diagonal split",
    "FULL_ART_SCRIM" to "Full art scrim",
    "WAVY_MINI" to "Wavy mini",
    "PILL_BAR" to "Pill art bar",
    "PROGRESS_PILL" to "Progress pill",
    "MEDIA_WAVY" to "Media wavy",
    "SPLIT_STADIUM" to "Split stadium",
    "HERO" to "Expressive",
    "LYRICS" to "Lyrics focus",
    "BIG_TYPE" to "Big type",
    "GIANT_PLAY" to "Giant play",
    "SPOTLIGHT" to "Spotlight",
    "VINYL" to "Vinyl",
    "CASSETTE" to "Cassette",
    "WAVEFORM" to "Waveform",
    "ARCH_WINDOW" to "Arch window",
    "STICKERS" to "Stickers",
    "DIAL" to "Round dial",
    "FLOATING" to "Floating",
    "BENTO" to "Bento",
    "FULL_ART" to "Full art",
    "POLAROID" to "Polaroid",
    "ORBIT" to "Orbit",
    "SUNBURST" to "Sunburst"
)

private fun styleLabelOf(key: String): String =
    studioStyleOptions.firstOrNull { it.first == key }?.second ?: "Expressive"

private val studioShapeLabels = listOf(
    "COOKIE" to "Cookie",
    "CIRCLE" to "Circle",
    "SQUIRCLE" to "Squircle",
    "CLOVER" to "Clover",
    "ARCH" to "Arch",
    "FLOWER" to "Flower",
    "SUNNY" to "Sunny",
    "BURST" to "Burst",
    "COOKIE4" to "4-Lobe",
    "PENTAGON" to "Pentagon",
    "HEXAGON" to "Hexagon",
    "DIAMOND" to "Diamond"
)

private data class PaletteChoice(
    val key: String,
    val label: String,
    val primaryColor: Color?,
    val accentColor: Color?
)

private val studioPaletteOptions = listOf(
    PaletteChoice("SYSTEM", "Material You", null, null),
    PaletteChoice("ALBUM_SOFT", "Tonal auto", null, null),
    PaletteChoice("ALBUM", "Album art", null, null),
    PaletteChoice("VIOLET", "Violet", Color(0xFF4F378B), Color(0xFFEADDFF)),
    PaletteChoice("GREEN", "Sage", Color(0xFF205023), Color(0xFFCDE8C4)),
    PaletteChoice("CORAL", "Coral", Color(0xFF8C2F1B), Color(0xFFFFDAD2)),
    PaletteChoice("OCEAN", "Ocean", Color(0xFF0E4A6F), Color(0xFFCDE5FF)),
    PaletteChoice("AMBER", "Amber", Color(0xFF6E4700), Color(0xFFFFDDB0)),
    PaletteChoice("BLACK", "AMOLED", Color(0xFF000000), Color(0xFFD0BCFF))
)

private val LocalArtTap = compositionLocalOf<(() -> Unit)?> { null }

@Composable
private fun morphShape(target: String, roundedCorner: Dp = 28.dp): Shape {
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val t = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target != to) {
            from = to
            to = target
            t.snapTo(0f)
            t.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 160f))
        }
    }
    val progress = t.value
    if (to == "ROUNDED" && progress == 1f) return RoundedCornerShape(roundedCorner)
    val a = from
    val b = to
    return remember(a, b, progress) {
        GenericShape { s, _ ->
            addPath(studioPath(a, b, progress, s.width, s.height).asComposePath())
        }
    }
}

private fun readWidgetDimensionsDp(
    appWidgetManager: AppWidgetManager,
    widgetId: Int
): Pair<Float, Float> {
    val opts = appWidgetManager.getAppWidgetOptions(widgetId)
    val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
    val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    return if (minW >= 80 && minH >= 64) {
        minW.toFloat().coerceIn(96f, 340f) to minH.toFloat().coerceIn(76f, 326f)
    } else {
        316f to 148f
    }
}

@OptIn(UnstableApi::class)
@Composable
fun WidgetStudioScreen(
    playerViewModel: PlayerViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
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
        0.62f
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

    var ids by remember { mutableStateOf(WidgetStudioStore.widgetIds(context)) }
    var mode by remember { mutableStateOf(StudioMode.HUB) }
    var target by remember { mutableStateOf<StudioTarget>(StudioTarget.NewDraft) }
    var config by remember { mutableStateOf(WidgetStudioStore.load(context).copy(base = "ROUNDED")) }
    var selectedTab by remember { mutableStateOf(EditorTab.STYLE) }
    var selectedLibrarySlot by remember { mutableStateOf(WidgetSlotType.SQUARE) }
    var pendingPinSlot by remember { mutableStateOf(WidgetSlotType.CARD) }
    var applyJob by remember { mutableStateOf<Job?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    // Preview dimensions (for previewing layout tiers only; launcher controls actual Home screen size)
    var wide by remember { mutableFloatStateOf(316f) }
    var high by remember { mutableFloatStateOf(236f) }

    fun returnToHub() {
        mode = StudioMode.HUB
        ids = WidgetStudioStore.widgetIds(context)
        refreshNonce++
    }

    fun openEditor(
        newTarget: StudioTarget,
        initialConfig: WidgetStudioConfig? = null,
        slotHint: WidgetSlotType? = null
    ) {
        target = newTarget
        val loaded = initialConfig ?: when (newTarget) {
            StudioTarget.All -> ids.firstOrNull()?.let { WidgetStudioStore.load(context, it) }
                ?: WidgetStudioStore.load(context)
            StudioTarget.NewDraft -> WidgetStudioStore.load(context)
            is StudioTarget.Single -> WidgetStudioStore.load(context, newTarget.widgetId)
        }
        config = loaded.copy(base = "ROUNDED")
        val resolvedSlot = slotHint ?: when (newTarget) {
            is StudioTarget.Single -> WidgetStudioStore.slotType(context, newTarget.widgetId)
            else -> when (loaded.layout) {
                "FLOATING_DISC", "COOKIE_ART", "GRID_2X2", "DIAGONAL_SPLIT", "FULL_ART_SCRIM", "WAVY_MINI" -> WidgetSlotType.SQUARE
                "PILL_BAR", "PROGRESS_PILL" -> WidgetSlotType.BAR
                else -> WidgetSlotType.CARD
            }
        }
        pendingPinSlot = resolvedSlot
        when (newTarget) {
            is StudioTarget.Single -> {
                val (w, h) = readWidgetDimensionsDp(appWidgetManager, newTarget.widgetId)
                wide = w
                high = h
            }
            else -> {
                wide = resolvedSlot.previewWidthDp
                high = resolvedSlot.previewHeightDp
            }
        }
        selectedTab = EditorTab.STYLE
        mode = StudioMode.EDITOR
    }

    LifecycleResumeEffect(Unit) {
        val currentIds = WidgetStudioStore.widgetIds(context)
        ids = currentIds
        refreshNonce++
        val activeTarget = target
        if (activeTarget is StudioTarget.Single && activeTarget.widgetId !in currentIds) {
            target = if (currentIds.isNotEmpty()) StudioTarget.All else StudioTarget.NewDraft
            mode = StudioMode.HUB
        }
        onPauseOrDispose {}
    }

    BackHandler(enabled = mode == StudioMode.EDITOR) {
        returnToHub()
    }

    fun updateDraft(next: WidgetStudioConfig) {
        config = next.copy(base = "ROUNDED")
    }

    fun pinWidgetToHome(savedConfig: WidgetStudioConfig, slot: WidgetSlotType = pendingPinSlot) {
        WidgetStudioStore.markPendingPin(context, savedConfig)
        val receiverClass = when (slot) {
            WidgetSlotType.SQUARE -> ExpressiveSquareWidgetReceiver::class.java
            WidgetSlotType.BAR -> ExpressiveBarWidgetReceiver::class.java
            WidgetSlotType.CARD -> ExpressiveWidgetReceiver::class.java
        }
        val pickerLabel = when (slot) {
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

    fun saveChanges() {
        val toSave = config.copy(base = "ROUNDED")
        config = toSave
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        when (val t = target) {
            StudioTarget.All -> {
                WidgetStudioStore.saveAll(context, toSave)
                applyJob?.cancel()
                applyJob = scope.launch { WidgetStudioStore.apply(context) }
                Toast.makeText(context, "Saved to all widgets", Toast.LENGTH_SHORT).show()
                returnToHub()
            }
            is StudioTarget.Single -> {
                WidgetStudioStore.save(context, toSave, t.widgetId)
                applyJob?.cancel()
                applyJob = scope.launch { WidgetStudioStore.apply(context) }
                Toast.makeText(context, "Widget saved", Toast.LENGTH_SHORT).show()
                returnToHub()
            }
            StudioTarget.NewDraft -> {
                pinWidgetToHome(toSave)
            }
        }
    }

    val topBarTitle = remember(mode, target, ids) {
        if (mode == StudioMode.HUB) {
            "Widget Studio"
        } else {
            when (val t = target) {
                StudioTarget.All -> "All Widgets"
                StudioTarget.NewDraft -> "New Widget"
                is StudioTarget.Single -> {
                    val idx = ids.indexOf(t.widgetId).coerceAtLeast(0)
                    "Widget ${idx + 1}"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Rounded Material 3 Expressive Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        if (mode == StudioMode.EDITOR) returnToHub() else onBackClick()
                    },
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
                    text = topBarTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (mode == StudioMode.HUB && ids.size > 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { openEditor(StudioTarget.All) }
                    ) {
                        Text(
                            text = "Sync all",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                } else if (mode == StudioMode.EDITOR) {
                    Button(
                        onClick = { saveChanges() },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (target == StudioTarget.NewDraft) Icons.Rounded.Add else Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (target == StudioTarget.NewDraft) "Add" else "Save",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = "widgetStudioMode"
        ) { currentMode ->
            if (currentMode == StudioMode.HUB) {
                // =========================================================================
                // HUB VIEW: Big live cards of actual Home screen widgets + big Plus card
                // =========================================================================
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = MiniPlayerHeight + 108.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (ids.isEmpty()) {
                        item(key = "hub_empty_hint") {
                            Text(
                                text = "No widgets on your Home screen yet. Tap + below to design and add one.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = ids,
                            key = { _, widgetId -> "widget_card_$widgetId" }
                        ) { index, widgetId ->
                            val wConfig = remember(widgetId, refreshNonce) {
                                WidgetStudioStore.load(context, widgetId).copy(base = "ROUNDED")
                            }
                            val (wWidthDp, wHeightDp) = remember(widgetId, refreshNonce) {
                                readWidgetDimensionsDp(appWidgetManager, widgetId)
                            }
                            HubLiveWidgetCard(
                                name = "Widget ${index + 1}",
                                config = wConfig,
                                widthDp = wWidthDp,
                                heightDp = wHeightDp,
                                songTitle = previewTitle,
                                artistName = previewArtist,
                                isPlaying = playerState.isPlaying,
                                progress = previewProgress,
                                albumArt = cachedAlbumArt,
                                onEdit = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openEditor(StudioTarget.Single(widgetId), wConfig)
                                }
                            )
                        }
                    }

                    item(key = "hub_library_header") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Widget Library",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    WidgetSlotType.entries.forEach { slot ->
                                        val isSelected = selectedLibrarySlot == slot
                                        Surface(
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(CircleShape)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedLibrarySlot = slot
                                                }
                                        ) {
                                            Text(
                                                text = "${slot.label} ${slot.gridLabel}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                modifier = Modifier.padding(vertical = 9.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "hub_library_grid_${selectedLibrarySlot.name}") {
                        val entries = remember(selectedLibrarySlot) {
                            widgetLibraryCatalog.filter { it.slot == selectedLibrarySlot }
                        }
                        if (selectedLibrarySlot == WidgetSlotType.SQUARE) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                entries.chunked(2).forEach { rowItems ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        rowItems.forEach { entry ->
                                            WidgetLibraryCard(
                                                entry = entry,
                                                songTitle = previewTitle,
                                                artistName = previewArtist,
                                                isPlaying = playerState.isPlaying,
                                                progress = previewProgress,
                                                albumArt = cachedAlbumArt,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    openEditor(StudioTarget.NewDraft, entry.config, entry.slot)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                entries.forEach { entry ->
                                    WidgetLibraryCard(
                                        entry = entry,
                                        songTitle = previewTitle,
                                        artistName = previewArtist,
                                        isPlaying = playerState.isPlaying,
                                        progress = previewProgress,
                                        albumArt = cachedAlbumArt,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            openEditor(StudioTarget.NewDraft, entry.config, entry.slot)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    item(key = "hub_add_widget") {
                        HubAddWidgetCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                openEditor(StudioTarget.NewDraft)
                            }
                        )
                    }

                    item(key = "hub_notice_card") {
                        WidgetStudioNoticeCard()
                    }
                }
            } else {
                // =========================================================================
                // EDITOR VIEW: Pinned live preview on top + clean tabbed controls below
                // =========================================================================
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Pinned Live Preview Stage
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val targetSummary = when (val t = target) {
                                    StudioTarget.All -> "Editing all ${ids.size} widgets"
                                    StudioTarget.NewDraft -> "New widget preview"
                                    is StudioTarget.Single -> {
                                        val idx = ids.indexOf(t.widgetId).coerceAtLeast(0)
                                        "Editing Widget ${idx + 1}"
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = targetSummary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }

                                val cols = (wide / 78f).roundToInt().coerceIn(1, 4)
                                val rows = (high / 78f).roundToInt().coerceIn(1, 4)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "${cols}×${rows}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            val stageBgModifier = if (config.transparent) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF1A1625),
                                            Color(0xFF2B223C),
                                            Color(0xFF151924)
                                        )
                                    )
                                )
                            } else {
                                Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            }

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(228.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .then(stageBgModifier)
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val targetW = wide.coerceIn(96f, 340f).dp
                                val targetH = high.coerceIn(76f, 326f).dp
                                val animW by animateDpAsState(
                                    targetValue = targetW,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 320f),
                                    label = "previewWidth"
                                )
                                val animH by animateDpAsState(
                                    targetValue = targetH,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 320f),
                                    label = "previewHeight"
                                )
                                val fitScale = minOf(
                                    maxWidth.value / animW.value.coerceAtLeast(1f),
                                    maxHeight.value / animH.value.coerceAtLeast(1f),
                                    1f
                                ).coerceIn(0.35f, 1f)

                                Box(
                                    modifier = Modifier.size(
                                        width = animW * fitScale,
                                        height = animH * fitScale
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .requiredSize(animW, animH)
                                            .graphicsLayer {
                                                scaleX = fitScale
                                                scaleY = fitScale
                                            }
                                    ) {
                                        CompositionLocalProvider(
                                            LocalArtTap provides {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val nextShape = studioShapes[(studioShapes.indexOf(config.shape) + 1) % studioShapes.size]
                                                updateDraft(config.copy(shape = nextShape))
                                            }
                                        ) {
                                            WidgetPreview(
                                                config = config,
                                                width = animW,
                                                height = animH,
                                                songTitle = previewTitle,
                                                artistName = previewArtist,
                                                isPlaying = playerState.isPlaying,
                                                progress = previewProgress,
                                                albumArt = cachedAlbumArt
                                            )
                                        }
                                    }
                                }
                            }

                            // Preview-only grid size selector (actual widget size is controlled by launcher)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                studioGridPresets.forEach { preset ->
                                    val selected = kotlin.math.abs(wide - preset.widthDp) < 26f &&
                                        kotlin.math.abs(high - preset.heightDp) < 26f
                                    val chipBg by animateColorAsState(
                                        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        animationSpec = tween(200),
                                        label = "presetBg"
                                    )
                                    val chipText by animateColorAsState(
                                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        animationSpec = tween(200),
                                        label = "presetText"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(chipBg)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                wide = preset.widthDp
                                                high = preset.heightDp
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = chipText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Expressive Category Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EditorTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val tabBg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = tween(200),
                                label = "editorTabBg"
                            )
                            val tabText by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(200),
                                label = "editorTabText"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tabBg)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedTab = tab
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tabText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Scrollable Tab Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 2.dp,
                                bottom = MiniPlayerHeight + 108.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (selectedTab) {
                            EditorTab.STYLE -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        studioStyleOptions.chunked(3).forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowItems.forEach { (key, label) ->
                                                    ExpressiveStudioTile(
                                                        label = label,
                                                        selected = config.layout == key,
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            updateDraft(config.copy(layout = key))
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                repeat(3 - rowItems.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            EditorTab.SHAPE -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        studioShapeLabels.chunked(3).forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowItems.forEach { (key, label) ->
                                                    ShapeChoiceTile(
                                                        shapeKey = key,
                                                        label = label,
                                                        selected = config.shape == key,
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            updateDraft(config.copy(shape = key))
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                repeat(3 - rowItems.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            EditorTab.COLOR -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        studioPaletteOptions.chunked(2).forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowItems.forEach { choice ->
                                                    PaletteChoiceTile(
                                                        choice = choice,
                                                        selected = config.palette == choice.key,
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            updateDraft(config.copy(palette = choice.key))
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                repeat(2 - rowItems.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.clip(RoundedCornerShape(24.dp)),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    SwitchSettingItem(
                                        title = "Live lyrics",
                                        subtitle = "Show synced lyrics on the widget while music plays",
                                        checked = config.showLyrics,
                                        onCheckedChange = { updateDraft(config.copy(showLyrics = it)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.rounded_lyrics_24),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    )
                                    SwitchSettingItem(
                                        title = "No background",
                                        subtitle = "Transparent surface — best on dark wallpapers",
                                        checked = config.transparent,
                                        onCheckedChange = { updateDraft(config.copy(transparent = it)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(
                                                    if (config.transparent) R.drawable.rounded_visibility_off_24
                                                    else R.drawable.rounded_visibility_24
                                                ),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = { saveChanges() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Icon(
                                imageVector = if (target == StudioTarget.NewDraft) Icons.Rounded.Add else Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (target) {
                                    StudioTarget.NewDraft -> "Add Widget to Home Screen"
                                    StudioTarget.All -> "Save to All Widgets"
                                    is StudioTarget.Single -> "Save Widget"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        WidgetStudioNoticeCard()
                    }
                }
            }
        }
    }
}

@Composable
private fun HubLiveWidgetCard(
    name: String,
    config: WidgetStudioConfig,
    widthDp: Float,
    heightDp: Float,
    songTitle: String,
    artistName: String,
    isPlaying: Boolean,
    progress: Float,
    albumArt: Bitmap?,
    onEdit: () -> Unit
) {
    val cols = (widthDp / 78f).roundToInt().coerceIn(1, 4)
    val rows = (heightDp / 78f).roundToInt().coerceIn(1, 4)
    val stageBgModifier = if (config.transparent) {
        Modifier.background(
            Brush.linearGradient(
                listOf(
                    Color(0xFF1A1625),
                    Color(0xFF2B223C),
                    Color(0xFF151924)
                )
            )
        )
    } else {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(30.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .clickable(onClick = onEdit)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .then(stageBgModifier)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                val maxStageW = maxWidth.value.coerceAtLeast(120f)
                val maxStageH = 220f
                val fitScale = minOf(
                    maxStageW / widthDp.coerceAtLeast(1f),
                    maxStageH / heightDp.coerceAtLeast(1f),
                    1f
                ).coerceIn(0.4f, 1f)
                val scaledW = (widthDp * fitScale).dp
                val scaledH = (heightDp * fitScale).dp

                Box(
                    modifier = Modifier
                        .size(scaledW, scaledH),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(widthDp.dp, heightDp.dp)
                            .graphicsLayer {
                                scaleX = fitScale
                                scaleY = fitScale
                            }
                    ) {
                        CompositionLocalProvider(LocalArtTap provides null) {
                            WidgetPreview(
                                config = config,
                                width = widthDp.dp,
                                height = heightDp.dp,
                                songTitle = songTitle,
                                artistName = artistName,
                                isPlaying = isPlaying,
                                progress = progress,
                                albumArt = albumArt
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${styleLabelOf(config.layout)} • ${cols}×${rows}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HubAddWidgetCard(onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(30.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(30.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add new widget",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Add Widget",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = GoogleSansRounded,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun WidgetStudioNoticeCard() {
    val notes = listOf(
        "Experimental feature" to "Widget Studio is experimental—some layouts and live updates may vary depending on your launcher.",
        "Resize on your Home screen" to "Add the widget to your Home screen and long-press to resize it there. Final widget size is controlled by your launcher, not inside the app.",
        "Tap the album art" to "Tap the album art on the preview to quickly cycle through expressive shapes.",
        "Save to apply" to "Tap Save after editing to push your changes to the Home screen widget."
    )

    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.rounded_lightbulb_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Good to know",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notes.forEach { (lead, body) ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Column {
                            Text(
                                text = lead,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveStudioTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(200),
        label = "tileBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(200),
        label = "tileText"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 20.dp else 14.dp,
        animationSpec = tween(200),
        label = "tileCorner"
    )
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(cornerRadius),
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShapeChoiceTile(
    shapeKey: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(200),
        label = "shapeTileBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(200),
        label = "shapeTileText"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 20.dp else 14.dp,
        animationSpec = tween(200),
        label = "shapeTileCorner"
    )
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(cornerRadius),
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp)
        ) {
            Canvas(modifier = Modifier.size(15.dp)) {
                val path = studioPath(shapeKey, shapeKey, 1f, size.width, size.height).asComposePath()
                drawPath(path = path, color = contentColor)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaletteChoiceTile(
    choice: PaletteChoice,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(200),
        label = "paletteTileBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(200),
        label = "paletteTileText"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 20.dp else 14.dp,
        animationSpec = tween(200),
        label = "paletteTileCorner"
    )
    val primarySwatch = choice.primaryColor ?: MaterialTheme.colorScheme.primary
    val accentSwatch = choice.accentColor ?: MaterialTheme.colorScheme.tertiary

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(cornerRadius),
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(primarySwatch, accentSwatch)))
            )
            Text(
                text = choice.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WidgetPreview(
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
    val targetBg = when {
        config.transparent || isFloating -> Color.Transparent
        fixed != null -> Color(fixed.background)
        config.palette == "SYSTEM" -> theme.surfaceContainerHigh
        config.palette == "ALBUM_SOFT" -> theme.secondaryContainer
        else -> theme.primary
    }
    val targetOnBg = when {
        config.transparent -> Color.White
        fixed != null -> Color(fixed.onBackground)
        isSoft -> theme.onSurface
        else -> theme.onPrimary
    }
    val targetAccent = when {
        fixed != null -> Color(fixed.accent)
        isSoft -> theme.primary
        else -> theme.surface
    }
    val targetOnAccent = when {
        fixed != null -> Color(fixed.onAccent)
        isSoft -> theme.onPrimary
        else -> theme.onSurface
    }
    val targetContainer = when {
        fixed != null -> Color(fixed.container)
        isSoft -> theme.primaryContainer
        else -> theme.primaryContainer
    }
    val targetOnContainer = when {
        fixed != null -> Color(fixed.onContainer)
        else -> theme.onPrimaryContainer
    }

    val background by animateColorAsState(targetBg, tween(260), label = "widgetBg")
    val onBackground by animateColorAsState(targetOnBg, tween(260), label = "widgetOnBg")
    val accent by animateColorAsState(targetAccent, tween(260), label = "widgetAccent")
    val onAccent by animateColorAsState(targetOnAccent, tween(260), label = "widgetOnAccent")
    val container by animateColorAsState(targetContainer, tween(260), label = "widgetContainer")
    val onContainer by animateColorAsState(targetOnContainer, tween(260), label = "widgetOnContainer")

    val rounded = config.base == "ROUNDED" || config.transparent
    val insetX = if (rounded) 0.dp else width * 0.07f
    val insetY = if (rounded) 0.dp else height * 0.07f
    val w = (width - insetX * 2).coerceAtLeast(64.dp)
    val h = (height - insetY * 2).coerceAtLeast(56.dp)

    val lyricLine = if (config.showLyrics) "Dancing through the midnight glow" else ""
    val nextLyricLine = if (config.showLyrics) "Every melody feels right at home" else ""
    val subtitle = lyricLine.ifEmpty { artistName }
    val baseCorner = minOf(28.dp, height * 0.32f)

    // Smooth tier key — AnimatedContent crossfades cleanly without blank alpha=0 flashing
    val layoutTier = when {
        h < 100.dp && w >= 180.dp -> "BAR_${config.layout}"
        (w < 150.dp && h < 190.dp) || (w < 220.dp && h < 150.dp) -> "TINY_${config.layout}"
        w < 220.dp -> "TOWER_${config.layout}"
        h < 180.dp -> "COMPACT_${config.layout}"
        else -> "FULL_${config.layout}"
    }

    Box(
        modifier = Modifier
            .size(width, height)
            .clip(morphShape(config.base, roundedCorner = baseCorner))
            .background(background)
            .padding(horizontal = insetX, vertical = insetY),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = layoutTier,
            transitionSpec = {
                (fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(150, easing = FastOutSlowInEasing)))
                    .using(SizeTransform(clip = false))
            },
            label = "widgetLayoutCrossfade"
        ) { _ ->
            when {
                // New cross-launcher expressive library layouts
                config.layout == "FLOATING_DISC" -> {
                    val side = minOf(w, h).coerceAtLeast(80.dp)
                    val playSz = (side * 0.34f).coerceIn(32.dp, 56.dp)
                    val nextSz = (side * 0.27f).coerceIn(26.dp, 46.dp)
                    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                        PreviewArt("CIRCLE", side * 0.92f, albumArt)
                        Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.TopEnd) {
                            Box(Modifier.size(nextSz).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(nextSz * 0.5f))
                            }
                        }
                        Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.BottomStart) {
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(playSz))
                        }
                    }
                }

                config.layout == "COOKIE_ART" -> {
                    val side = minOf(w, h).coerceAtLeast(80.dp)
                    val playSz = (side * 0.34f).coerceIn(32.dp, 54.dp)
                    val pillH = (side * 0.24f).coerceIn(24.dp, 40.dp)
                    val pillW = (side * 0.46f).coerceIn(50.dp, 82.dp)
                    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                        PreviewArt("COOKIE", side * 0.92f, albumArt)
                        Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.TopEnd) {
                            Row(
                                modifier = Modifier.size(pillW, pillH).clip(CircleShape).background(container),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.size(pillH * 0.56f))
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(pillH * 0.56f))
                            }
                        }
                        Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.BottomStart) {
                            Box(Modifier.size(playSz).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(playSz * 0.5f))
                            }
                        }
                    }
                }

                config.layout == "GRID_2X2" -> {
                    val side = minOf(w, h).coerceAtLeast(80.dp)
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

                config.layout == "DIAGONAL_SPLIT" -> {
                    val side = minOf(w, h).coerceAtLeast(80.dp)
                    val corner = side * 0.46f
                    val containerArgb = container.toArgb()
                    val fallbackArgb = accent.toArgb()
                    val artHash = albumArt?.hashCode() ?: 0
                    val diagBmp = remember(artHash, fallbackArgb) { renderDiagonalArtBitmap(albumArt, 260, fallbackArgb).asImageBitmap() }
                    val tlBmp = remember(containerArgb) { renderDiagonalCornerButtonBitmap(140, true, containerArgb).asImageBitmap() }
                    val brBmp = remember(containerArgb) { renderDiagonalCornerButtonBitmap(140, false, containerArgb).asImageBitmap() }
                    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                        Image(bitmap = diagBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                            Box(Modifier.size(corner), contentAlignment = Alignment.TopStart) {
                                Image(bitmap = tlBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                                Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.padding(start = corner * 0.18f, top = corner * 0.18f).size(corner * 0.34f))
                            }
                        }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                            Box(Modifier.size(corner), contentAlignment = Alignment.BottomEnd) {
                                Image(bitmap = brBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.padding(end = corner * 0.18f, bottom = corner * 0.18f).size(corner * 0.34f))
                            }
                        }
                    }
                }

                config.layout == "FULL_ART_SCRIM" -> {
                    val scrimArgb = theme.primary.toArgb()
                    val artHash = albumArt?.hashCode() ?: 0
                    val bgBmp = remember(artHash, scrimArgb) { renderFullArtScrimBitmap(albumArt, 320, 320, 44f, scrimArgb).asImageBitmap() }
                    val waveBmp = remember((progress * 40).toInt()) { renderWavyProgressBitmap(260, 26, progress, android.graphics.Color.WHITE, android.graphics.Color.WHITE, android.graphics.Color.WHITE).asImageBitmap() }
                    val playSz = (minOf(w, h) * 0.28f).coerceIn(32.dp, 48.dp)
                    Box(Modifier.fillMaxSize()) {
                        Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Column(Modifier.fillMaxSize().padding(12.dp)) {
                            Icon(painterResource(R.drawable.ic_music_placeholder), null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.weight(1f))
                            PreviewText(songTitle, 14, Color.White, FontWeight.Bold, maxLines = 2)
                            PreviewText(artistName, 11, Color.White.copy(alpha = 0.82f))
                            Spacer(Modifier.height(5.dp))
                            Image(bitmap = waveBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(11.dp))
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                                Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = Color.White, modifier = Modifier.size(20.dp))
                                PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(playSz))
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                config.layout == "WAVY_MINI" -> {
                    val artHash = albumArt?.hashCode() ?: 0
                    val containerArgb = container.toArgb()
                    val accentArgb = accent.toArgb()
                    val onBgArgb = onBackground.toArgb()
                    val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 280, 110, containerArgb).asImageBitmap() }
                    val cookieBmp = remember(accentArgb) { renderScallopButtonBitmap(120, "COOKIE", accentArgb).asImageBitmap() }
                    val waveBmp = remember((progress * 40).toInt(), accentArgb, onBgArgb) { renderWavyProgressBitmap(260, 26, progress, accentArgb, onBgArgb, accentArgb).asImageBitmap() }
                    val btnH = (h * 0.24f).coerceIn(28.dp, 42.dp)
                    Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(h * 0.34f))
                        Spacer(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(btnH * 0.82f).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.size(16.dp))
                            }
                            Box(Modifier.size(btnH), contentAlignment = Alignment.Center) {
                                Image(bitmap = cookieBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                                Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(18.dp))
                            }
                            Box(Modifier.size(btnH * 0.82f).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Image(bitmap = waveBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(12.dp))
                        PreviewText("1:38 / 3:29", 10, onBackground.copy(alpha = 0.8f))
                    }
                }

                config.layout == "PILL_BAR" -> {
                    val artHash = albumArt?.hashCode() ?: 0
                    val containerArgb = container.toArgb()
                    val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 240, 100, containerArgb).asImageBitmap() }
                    val btnSz = (h * 0.68f).coerceIn(32.dp, 48.dp)
                    Row(
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.weight(1f).fillMaxHeight())
                        Box(Modifier.size(btnSz).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.size(18.dp))
                        }
                        Box(Modifier.size(btnSz).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                            Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(20.dp))
                        }
                        Box(Modifier.size(btnSz).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                config.layout == "PROGRESS_PILL" -> {
                    val fillArgb = container.toArgb()
                    val trackArgb = background.toArgb()
                    val pillBmp = remember((progress * 40).toInt(), fillArgb, trackArgb) {
                        renderProgressPillBgBitmap(420, 110, progress, fillArgb, trackArgb).asImageBitmap()
                    }
                    Box(Modifier.fillMaxSize()) {
                        Image(bitmap = pillBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                PreviewText(songTitle, 14, onBackground, FontWeight.Bold)
                                PreviewText(artistName, 11, onBackground.copy(alpha = 0.85f))
                            }
                        }
                    }
                }

                config.layout == "MEDIA_WAVY" -> {
                    val scrimArgb = theme.primary.toArgb()
                    val artHash = albumArt?.hashCode() ?: 0
                    val bgBmp = remember(artHash, scrimArgb) { renderFullArtScrimBitmap(albumArt, 460, 240, 40f, scrimArgb).asImageBitmap() }
                    val waveBmp = remember((progress * 40).toInt()) { renderWavyProgressBitmap(300, 26, progress, android.graphics.Color.WHITE, android.graphics.Color.WHITE, android.graphics.Color.WHITE).asImageBitmap() }
                    Box(Modifier.fillMaxSize()) {
                        Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Column(Modifier.fillMaxSize().padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Icon(painterResource(R.drawable.ic_music_placeholder), null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Icon(painterResource(R.drawable.round_favorite_24), null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    PreviewText(songTitle, 16, Color.White, FontWeight.Bold)
                                    PreviewText(artistName, 12, Color.White.copy(alpha = 0.84f))
                                }
                                Spacer(Modifier.width(10.dp))
                                PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(46.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = Color.White, modifier = Modifier.size(18.dp))
                                PreviewText(formatWidgetTime(98000L), 10, Color.White.copy(alpha = 0.84f))
                                Image(bitmap = waveBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.weight(1f).height(12.dp))
                                PreviewText(formatWidgetTime(209000L), 10, Color.White.copy(alpha = 0.84f))
                                Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                config.layout == "SPLIT_STADIUM" -> {
                    val artHash = albumArt?.hashCode() ?: 0
                    val containerArgb = container.toArgb()
                    val stadiumBmp = remember(artHash, containerArgb) { renderStadiumArtBitmap(albumArt, 180, 260, containerArgb).asImageBitmap() }
                    Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            Icon(painterResource(R.drawable.ic_music_placeholder), null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.weight(1f))
                            PreviewText(songTitle, 15, onBackground, FontWeight.Bold)
                            PreviewText(artistName, 12, onBackground.copy(alpha = 0.82f))
                            Spacer(Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                                    Icon(painterResource(R.drawable.rounded_skip_previous_filled_24), null, tint = onContainer, modifier = Modifier.size(18.dp))
                                }
                                Box(Modifier.size(38.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                    Icon(painterResource(if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24), null, tint = onAccent, modifier = Modifier.size(20.dp))
                                }
                                Box(Modifier.size(34.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
                                    Icon(painterResource(R.drawable.rounded_skip_next_filled_24), null, tint = onContainer, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Image(bitmap = stadiumBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.width(w * 0.34f).fillMaxHeight())
                    }
                }

                // 4x1 Bar
                h < 100.dp && w >= 180.dp -> {
                    val artSize = minOf(h - 12.dp, 68.dp).coerceAtLeast(36.dp)
                    val btnSize = minOf(h - 12.dp, 52.dp).coerceAtLeast(34.dp)
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PreviewWidgetArt(config, artSize, accent, progress, albumArt)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            when (config.layout) {
                                "LYRICS" -> {
                                    PreviewText(lyricLine.ifEmpty { songTitle }, 13, onBackground, FontWeight.Bold)
                                    if (h >= 56.dp) PreviewText(songTitle, 11, onBackground.copy(alpha = 0.85f))
                                }
                                "BIG_TYPE" -> {
                                    PreviewText(songTitle, 17, onBackground, FontWeight.Bold)
                                }
                                else -> {
                                    PreviewText(songTitle, 14, onBackground, FontWeight.Bold)
                                    if (h >= 56.dp) PreviewText(subtitle, 11, onBackground.copy(alpha = 0.85f))
                                }
                            }
                        }
                        val playMod = if (config.layout == "GIANT_PLAY") Modifier.width(76.dp).height(btnSize) else Modifier.size(btnSize)
                        PreviewPlayButton(accent, onAccent, isPlaying, playMod)
                        if (w >= 260.dp && config.layout != "GIANT_PLAY") {
                            Spacer(Modifier.width(4.dp))
                            PreviewSkipButton(container, onContainer, R.drawable.rounded_skip_next_filled_24, Modifier.width(40.dp).height(btnSize))
                        }
                    }
                }

                // Tiny / 2x2
                (w < 150.dp && h < 190.dp) || (w < 220.dp && h < 150.dp) -> {
                    if (config.layout == "GIANT_PLAY") {
                        Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.fillMaxSize())
                        }
                    } else {
                        val artSize = (minOf(w, h) - 16.dp).coerceAtLeast(48.dp)
                        Box(Modifier.size(artSize), contentAlignment = Alignment.BottomEnd) {
                            PreviewWidgetArt(config, artSize, accent, progress, albumArt)
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(if (artSize >= 100.dp) 46.dp else 36.dp))
                        }
                    }
                }

                // Tower (narrow & tall)
                w < 220.dp -> {
                    when (config.layout) {
                        "GIANT_PLAY" -> Column(Modifier.fillMaxSize().padding(12.dp)) {
                            PreviewText(songTitle, 16, onBackground, FontWeight.Bold)
                            PreviewText(subtitle, 11, onBackground.copy(alpha = 0.85f))
                            Spacer(Modifier.height(8.dp))
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.fillMaxWidth().weight(1f))
                        }
                        "LYRICS" -> Column(Modifier.fillMaxSize().padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PreviewArt(config.shape, 34.dp, albumArt)
                                Spacer(Modifier.width(8.dp))
                                PreviewText(songTitle, 13, onBackground, FontWeight.Bold)
                            }
                            Spacer(Modifier.weight(1f))
                            PreviewText(lyricLine.ifEmpty { subtitle }, 17, onBackground, FontWeight.Bold, maxLines = 3)
                            Spacer(Modifier.weight(1f))
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.fillMaxWidth().height(46.dp))
                        }
                        "BIG_TYPE" -> Column(Modifier.fillMaxSize().padding(12.dp)) {
                            PreviewArt(config.shape, 38.dp, albumArt)
                            Spacer(Modifier.weight(1f))
                            PreviewText(songTitle, 23, onBackground, FontWeight.Bold, maxLines = 2)
                            PreviewText(subtitle, 11, onBackground.copy(alpha = 0.85f))
                            Spacer(Modifier.weight(1f))
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.fillMaxWidth().height(46.dp))
                        }
                        else -> {
                            val artSize = minOf(w - 24.dp, h - 116.dp).coerceAtLeast(48.dp)
                            Column(
                                Modifier.fillMaxSize().padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PreviewWidgetArt(config, artSize, accent, progress, albumArt)
                                Spacer(Modifier.weight(1f))
                                PreviewText(songTitle, 14, onBackground, FontWeight.Bold)
                                PreviewText(subtitle, 11, onBackground.copy(alpha = 0.85f))
                                Spacer(Modifier.weight(1f))
                                PreviewPlayButton(accent, onAccent, isPlaying, Modifier.fillMaxWidth().height(46.dp))
                            }
                        }
                    }
                }

                // Compact (4x2)
                h < 180.dp -> {
                    when (config.layout) {
                        "GIANT_PLAY" -> Row(
                            Modifier.fillMaxSize().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                PreviewText(songTitle, 18, onBackground, FontWeight.Bold, maxLines = 2)
                                PreviewText(subtitle, 12, onBackground.copy(alpha = 0.85f))
                            }
                            Spacer(Modifier.width(12.dp))
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.width((w * 0.42f).coerceAtLeast(92.dp)).fillMaxHeight())
                        }
                        "LYRICS" -> Column(Modifier.fillMaxSize().padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PreviewArt(config.shape, 34.dp, albumArt)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    PreviewText(songTitle, 13, onBackground, FontWeight.Bold)
                                    PreviewText(artistName, 11, onBackground.copy(alpha = 0.85f))
                                }
                                PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(38.dp))
                                Spacer(Modifier.width(4.dp))
                                PreviewSkipButton(container, onContainer, R.drawable.rounded_skip_next_filled_24, Modifier.size(38.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            PreviewText(lyricLine.ifEmpty { "♪ $songTitle" }, 17, onBackground, FontWeight.Bold, maxLines = 2)
                        }
                        "BIG_TYPE" -> Row(
                            Modifier.fillMaxSize().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                PreviewText(songTitle, 24, onBackground, FontWeight.Bold, maxLines = 2)
                                PreviewText(subtitle, 12, onBackground.copy(alpha = 0.85f))
                            }
                            Spacer(Modifier.width(10.dp))
                            PreviewPlayButton(accent, onAccent, isPlaying, Modifier.size(52.dp))
                            Spacer(Modifier.width(6.dp))
                            PreviewSkipButton(container, onContainer, R.drawable.rounded_skip_next_filled_24, Modifier.width(42.dp).height(52.dp))
                        }
                        else -> {
                            val artSize = minOf(h - 24.dp, w * 0.4f).coerceAtLeast(48.dp)
                            Row(
                                Modifier.fillMaxSize().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PreviewWidgetArt(config, artSize, accent, progress, albumArt)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f).fillMaxHeight()) {
                                    PreviewText(songTitle, 16, onBackground, FontWeight.Bold)
                                    PreviewText(subtitle, 12, onBackground.copy(alpha = 0.85f), maxLines = if (h >= 150.dp) 2 else 1)
                                    Spacer(Modifier.weight(1f))
                                    Row(Modifier.fillMaxWidth().height(if (h >= 150.dp) 52.dp else 44.dp)) {
                                        PreviewPlayButton(accent, onAccent, isPlaying, Modifier.weight(1f).fillMaxHeight())
                                        Spacer(Modifier.width(6.dp))
                                        PreviewSkipButton(container, onContainer, R.drawable.rounded_skip_next_filled_24, Modifier.width(48.dp).fillMaxHeight())
                                    }
                                }
                            }
                        }
                    }
                }

                // Full / Tall styles
                config.layout == "LYRICS" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        PreviewArt(config.shape, 44.dp, albumArt)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            PreviewText(songTitle, 14, onBackground, FontWeight.Bold)
                            PreviewText(artistName, 12, onBackground.copy(alpha = 0.85f))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewText(lyricLine.ifEmpty { "♪" }, if (h >= 260.dp) 24 else 19, onBackground, FontWeight.Bold, maxLines = 2)
                    if (h >= 240.dp && nextLyricLine.isNotEmpty()) {
                        PreviewText(nextLyricLine, 14, onBackground.copy(alpha = 0.72f), FontWeight.Normal, maxLines = 1)
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewControlsRow(accent, onAccent, container, onContainer, isPlaying, if (h >= 260.dp) 56.dp else 46.dp)
                }

                config.layout == "BIG_TYPE" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    if (h >= 240.dp) {
                        PreviewArt(config.shape, 50.dp, albumArt)
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewText(songTitle, if (h >= 260.dp) 36 else 28, onBackground, FontWeight.Bold, maxLines = 2)
                    PreviewText(subtitle, 14, onBackground.copy(alpha = 0.85f))
                    Spacer(Modifier.weight(1f))
                    PreviewControlsRow(accent, onAccent, container, onContainer, isPlaying, if (h >= 260.dp) 56.dp else 46.dp)
                }

                config.layout == "GIANT_PLAY" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    PreviewText(songTitle, 19, onBackground, FontWeight.Bold)
                    PreviewText(subtitle, 13, onBackground.copy(alpha = 0.85f))
                    Spacer(Modifier.height(10.dp))
                    PreviewPlayButton(accent, onAccent, isPlaying, Modifier.fillMaxWidth().weight(1f))
                }

                config.layout == "SPOTLIGHT" || config.layout in studioArtStyles -> Column(
                    Modifier.fillMaxSize().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val side = minOf(w - 40.dp, h - 134.dp).coerceAtLeast(48.dp)
                    PreviewWidgetArt(config, side, accent, progress, albumArt)
                    Spacer(Modifier.weight(1f))
                    PreviewText(songTitle, 17, onBackground, FontWeight.Bold)
                    if (config.layout in studioArtStyles) {
                        PreviewText(subtitle, 12, onBackground.copy(alpha = 0.85f))
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewControlsRow(accent, onAccent, container, onContainer, isPlaying, 50.dp)
                }

                // Default HERO
                else -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        val artSide = minOf(h - 170.dp, w - 104.dp).coerceAtLeast(56.dp)
                        PreviewArt(config.shape, artSide, albumArt)
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(container),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.round_favorite_24),
                                contentDescription = null,
                                tint = onContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    PreviewText(songTitle, if (h >= 260.dp) 24 else 20, onBackground, FontWeight.Bold)
                    PreviewText(subtitle, 14, onBackground.copy(alpha = 0.85f))
                    Spacer(Modifier.weight(1f))
                    PreviewControlsRow(accent, onAccent, container, onContainer, isPlaying, if (h >= 260.dp) 60.dp else 50.dp)
                }
            }
        }
    }
}

@Composable
private fun PreviewWidgetArt(
    config: WidgetStudioConfig,
    size: Dp,
    accent: Color,
    progress: Float,
    albumArt: Bitmap?
) {
    if (config.layout in studioArtStyles) {
        val onTap = LocalArtTap.current
        val tint = accent.toArgb()
        val artHash = albumArt?.hashCode() ?: 0
        val progressStep = (progress * 50f).toInt()
        val bitmap = remember(config.layout, tint, artHash, progressStep) {
            studioStyleArt(config.layout, albumArt, tint, 420, progressStep / 50f).asImageBitmap()
        }
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
        )
    } else {
        PreviewArt(config.shape, size, albumArt)
    }
}

@Composable
private fun PreviewControlsRow(
    accent: Color,
    onAccent: Color,
    container: Color,
    onContainer: Color,
    isPlaying: Boolean,
    height: Dp
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PreviewSkipButton(container, onContainer, R.drawable.rounded_skip_previous_filled_24, Modifier.width(52.dp).fillMaxHeight())
        PreviewPlayButton(accent, onAccent, isPlaying, Modifier.weight(1f).fillMaxHeight())
        PreviewSkipButton(container, onContainer, R.drawable.rounded_skip_next_filled_24, Modifier.width(52.dp).fillMaxHeight())
    }
}

@Composable
private fun PreviewSkipButton(color: Color, tint: Color, icon: Int, modifier: Modifier) {
    Box(
        modifier = modifier.clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PreviewText(
    text: String,
    size: Int,
    color: Color,
    weight: FontWeight = FontWeight.Medium,
    maxLines: Int = 1
) {
    Text(
        text = text,
        fontSize = size.sp,
        lineHeight = (size + 4).sp,
        color = color,
        fontWeight = weight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PreviewArt(shape: String, size: Dp, albumArt: Bitmap?) {
    val clip = morphShape(shape)
    val onTap = LocalArtTap.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(clip)
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
            .background(Brush.linearGradient(listOf(Color(0xFFEFB8C8), Color(0xFF7D5FC2), Color(0xFF21005D)))),
        contentAlignment = Alignment.Center
    ) {
        if (albumArt != null && !albumArt.isRecycled) {
            Image(
                bitmap = albumArt.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun PreviewPlayButton(color: Color, tint: Color, isPlaying: Boolean, modifier: Modifier) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                if (isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24
            ),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(26.dp)
        )
    }
}

/** Settings row that opens Widget Studio. */
@Composable
private fun WidgetLibraryCard(
    entry: WidgetLibraryEntry,
    songTitle: String,
    artistName: String,
    isPlaying: Boolean,
    progress: Float,
    albumArt: Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                    if (entry.slot == WidgetSlotType.SQUARE) 136f / targetH.value else 1f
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
                        WidgetPreview(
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WidgetStudioEntryCard(onClick: () -> Unit) {
    SettingsItem(
        title = "Widget Studio",
        subtitle = "Styles, shapes, colors and live lyrics",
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
