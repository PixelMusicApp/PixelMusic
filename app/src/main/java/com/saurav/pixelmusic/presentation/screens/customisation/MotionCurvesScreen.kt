package com.saurav.pixelmusic.presentation.screens.customisation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saurav.pixelmusic.presentation.viewmodel.SettingsViewModel
import com.saurav.pixelmusic.ui.blur.LocalScreenGlassState
import com.saurav.pixelmusic.ui.blur.ProgressiveStatusBarHeaderBackdrop
import com.saurav.pixelmusic.ui.blur.glassRoot
import com.saurav.pixelmusic.ui.blur.rememberGlassState
import com.saurav.pixelmusic.ui.motion.AppMotion
import com.saurav.pixelmusic.ui.motion.MotionBounce
import com.saurav.pixelmusic.ui.motion.MotionCurve
import com.saurav.pixelmusic.ui.motion.MotionCurves
import com.saurav.pixelmusic.ui.motion.MotionGroup
import com.saurav.pixelmusic.ui.motion.MotionReach
import com.saurav.pixelmusic.ui.motion.MotionSeconds
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import java.util.Locale
import kotlin.math.roundToInt

private val PageMargin = 16.dp
private val TwoColumnsFrom = 700.dp
private val OneColumnMaxWidth = 680.dp
private val TwoColumnMaxWidth = 1080.dp
private val StageHeight = 236.dp
private val GraphHeight = 236.dp
private val CardGap = 12.dp
private val GraphInset = 20.dp
private val HandleRadius = 9.dp
private val HandleReach = 44.dp
private const val GraphSteps = 96
private const val SpringWindow = 0.9f
private const val RestSeconds = 0.6f
private const val LongestFrame = 0.034f

private class MotionPreset(val title: String, val curve: MotionCurve, val bouncy: Boolean = false)

private val SharedPresets = listOf(
    MotionPreset("Smooth", MotionCurve(isSpring = true, seconds = 0.5f)),
    MotionPreset("Snappy", MotionCurve(isSpring = true, seconds = 0.28f, bounce = 0.04f)),
    MotionPreset("Bouncy", MotionCurve(isSpring = true, seconds = 0.5f, bounce = 0.3f), bouncy = true),
    MotionPreset("Gentle", MotionCurve(isSpring = true, seconds = 0.75f)),
    MotionPreset("Ease", MotionCurve(isSpring = false, seconds = 0.4f, x1 = 0.25f, y1 = 0.1f, x2 = 0.25f, y2 = 1f)),
    MotionPreset("Sharp", MotionCurve(isSpring = false, seconds = 0.24f, x1 = 0.2f, y1 = 0f, x2 = 0f, y2 = 1f)),
    MotionPreset("Overshoot", MotionCurve(isSpring = false, seconds = 0.45f, x1 = 0.34f, y1 = 1.4f, x2 = 0.64f, y2 = 1f), bouncy = true),
)

private fun motionPresets(group: MotionGroup): List<MotionPreset> =
    listOf(MotionPreset("Default", group.default)) +
        SharedPresets.filter { group.bounces || !it.bouncy }.map { MotionPreset(it.title, group.safe(it.curve), it.bouncy) }

private fun MotionCurve.looksLike(other: MotionCurve): Boolean =
    isSpring == other.isSpring && seconds == other.seconds &&
        if (isSpring) bounce == other.bounce else x1 == other.x1 && y1 == other.y1 && x2 == other.x2 && y2 == other.y2

private class CurveEditor(
    val group: MotionGroup,
    val curve: MotionCurve,
    val change: (MotionCurve) -> Unit,
    val save: (MotionCurve) -> Unit,
    val done: () -> Unit,
)

@Stable
private class MotionCurvePlayer {
    var progress by mutableFloatStateOf(0f)
        private set
    var played by mutableFloatStateOf(0f)
        private set

    private var clock = 0f
    private var coming = true

    fun restart() {
        clock = 0f
        coming = true
    }

    fun advance(seconds: Float, curve: MotionCurve) {
        val scale = AppMotion.durationScale.scaleFactor
        val length = curve.settleSeconds * scale
        clock += seconds
        if (clock > length + RestSeconds) {
            clock = 0f
            coming = !coming
        }
        val landed = clock >= length || scale <= 0.0001f
        played = if (landed) curve.settleSeconds else clock / scale
        val value = if (landed) 1f else curve.valueAt(played)
        progress = if (coming) value else 1f - value
    }
}

@Composable
private fun rememberMotionCurvePlayer(curve: MotionCurve): MotionCurvePlayer {
    val player = remember { MotionCurvePlayer() }
    val current by rememberUpdatedState(curve)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    player.advance(((now - last) / 1e9f).coerceAtMost(LongestFrame), current)
                }
                last = now
            }
        }
    }
    return player
}

@Composable
fun MotionCurvesScreen(
    onBackClick: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val saved = uiState.uiMotionCurves
    val changed = remember(saved) { MotionCurves.decode(saved) }
    var group by rememberSaveable { mutableStateOf(MotionGroup.SHEETS) }
    var draft by remember(group, changed) { mutableStateOf(changed[group] ?: group.default) }

    val player = rememberMotionCurvePlayer(draft)
    val save = { curve: MotionCurve ->
        val safe = group.safe(curve)
        draft = safe
        settingsViewModel.setUiMotionCurves(MotionCurves.encode(changed + (group to safe)))
        player.restart()
    }
    val editor = CurveEditor(
        group = group,
        curve = draft,
        change = { draft = group.safe(it) },
        save = save,
        done = { save(draft) },
    )

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val glassState = rememberGlassState()
    val scrollState = rememberScrollState()

    CompositionLocalProvider(LocalScreenGlassState provides glassState) {
        BoxWithConstraints(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val twoColumns = maxWidth >= TwoColumnsFrom

            Column(
                Modifier
                    .glassRoot(glassState)
                    .widthIn(max = if (twoColumns) TwoColumnMaxWidth else OneColumnMaxWidth)
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = statusTop + 72.dp,
                        bottom = navBottom + 112.dp,
                    ),
            ) {
                GroupChips(
                    selected = group,
                    changed = changed.keys,
                    onSelect = {
                        group = it
                        player.restart()
                    },
                )
                Spacer(Modifier.height(14.dp))
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CardGap)) {
                            StageCard(editor, player)
                            CurvePresets(editor)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CardGap)) {
                            GraphCard(editor, player)
                            CurveSliders(editor)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(CardGap)) {
                        StageCard(editor, player)
                        GraphCard(editor, player)
                        CurveSliders(editor)
                        CurvePresets(editor)
                    }
                }
            }

            // Progressive blur header bar overlay
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                ProgressiveStatusBarHeaderBackdrop(
                    extraHeight = 64.dp,
                    scrimColor = MaterialTheme.colorScheme.background,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = PageMargin,
                            end = PageMargin,
                            top = statusTop + 10.dp,
                            bottom = 10.dp,
                        ),
                ) {
                    FilledTonalIconButton(
                        onClick = onBackClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Text(
                        text = "Animation Curves",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val haptic = LocalHapticFeedback.current
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            settingsViewModel.setUiMotionCurves("")
                            player.restart()
                        },
                        enabled = changed.isNotEmpty(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset all curves",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupChips(
    selected: MotionGroup,
    changed: Set<MotionGroup>,
    onSelect: (MotionGroup) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        MotionGroup.entries.forEach { group ->
            val picked = group == selected
            val bg = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
            val fg = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(group)
                    }
                    .padding(horizontal = 16.dp),
            ) {
                Text(group.title, style = CardLabelStyle, color = fg, maxLines = 1)
                if (group in changed) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(fg))
                }
            }
        }
    }
}

@Composable
private fun StageCard(editor: CurveEditor, player: MotionCurvePlayer) {
    val haptic = LocalHapticFeedback.current
    val canReset = editor.curve != editor.group.default
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .height(StageHeight),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Theme-aware PixelMusic mini phone stage
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp, top = 14.dp, bottom = 14.dp)
                    .size(width = 122.dp, height = 208.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                MotionCurveStage(editor.group) { player.progress }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 18.dp, top = 16.dp),
            ) {
                Text(
                    text = editor.group.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canReset) 0.85f else 0.25f),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canReset) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            editor.save(editor.group.default)
                        }
                        .padding(8.dp),
                )
            }

            BasicText(
                text = secondsLabel(editor.curve.seconds),
                style = CardValueStyle.copy(color = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 22.dp),
            )
        }
    }
}

@Composable
private fun GraphCard(editor: CurveEditor, player: MotionCurvePlayer) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            MiniSegmented(
                options = listOf("Spring", "Curve"),
                selectedIndex = if (editor.curve.isSpring) 0 else 1,
                onSelect = { editor.save(editor.curve.copy(isSpring = it == 0)) },
                enabled = true,
                height = 36.dp,
            )
            MotionCurveGraph(
                curve = editor.curve,
                bounces = editor.group.bounces,
                played = { player.played },
                onChange = editor.change,
                onDone = editor.done,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GraphHeight),
            )
        }
    }
}

@Composable
private fun CurveSliders(editor: CurveEditor) {
    val haptic = LocalHapticFeedback.current
    val curve = editor.curve
    PmExpressiveSliderCard(
        title = "Length",
        valueText = secondsLabel(curve.seconds),
        startLabel = "faster",
        endLabel = "slower",
        value = curve.seconds,
        valueRange = MotionSeconds,
        onValueChange = { raw ->
            val next = (raw * 100f).roundToInt() / 100f
            if (next == curve.seconds) return@PmExpressiveSliderCard
            if (tickOf(next) != tickOf(curve.seconds)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            editor.change(curve.copy(seconds = next))
        },
        onValueChangeFinished = editor.done,
    )
    if (!curve.isSpring || !editor.group.bounces) return
    PmExpressiveSliderCard(
        title = "Bounce",
        valueText = "${(curve.bounce * 100f).roundToInt()}%",
        startLabel = "calm",
        endLabel = "bouncy",
        value = curve.bounce,
        valueRange = MotionBounce,
        onValueChange = { raw ->
            val next = (raw * 100f).roundToInt() / 100f
            if (next == curve.bounce) return@PmExpressiveSliderCard
            if (tickOf(next) != tickOf(curve.bounce)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            editor.change(curve.copy(bounce = next))
        },
        onValueChangeFinished = editor.done,
    )
}

@Composable
private fun CurvePresets(editor: CurveEditor) {
    val haptic = LocalHapticFeedback.current
    val presets = remember(editor.group) { motionPresets(editor.group) }
    Column(verticalArrangement = Arrangement.spacedBy(CardGap)) {
        presets.chunked(if (presets.size % 4 == 0) 4 else 3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                row.forEach { preset ->
                    PresetTile(
                        preset = preset,
                        picked = preset.curve.looksLike(editor.curve),
                        modifier = Modifier.weight(1f),
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        editor.save(preset.curve)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetTile(
    preset: MotionPreset,
    picked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val ink = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(SliderCardShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
        Spacer(Modifier.size(width = 44.dp, height = 34.dp).curveLine(preset.curve, ink))
        Spacer(Modifier.height(9.dp))
        Text(preset.title, style = CaptionStyle, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private class GraphSpace(size: Size, density: Density, private val low: Float, private val high: Float) {
    private val inset = with(density) { GraphInset.toPx() }
    private val width = (size.width - inset * 2f).coerceAtLeast(1f)
    private val height = (size.height - inset * 2f).coerceAtLeast(1f)

    fun at(x: Float, y: Float) = Offset(inset + x * width, inset + (high - y) / (high - low) * height)
    fun xOf(px: Float) = (px - inset) / width
    fun yOf(px: Float) = high - (px - inset) / height * (high - low)
}

private fun MotionCurve.window(): Float = if (isSpring) maxOf(SpringWindow, settleSeconds * 1.05f) else seconds

@Composable
private fun MotionCurveGraph(
    curve: MotionCurve,
    bounces: Boolean,
    played: () -> Float,
    onChange: (MotionCurve) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surfaceContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val haptic = LocalHapticFeedback.current
    val currentCurve by rememberUpdatedState(curve)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnDone by rememberUpdatedState(onDone)
    val low = if (bounces) MotionReach.start else 0f
    val high = if (bounces) MotionReach.endInclusive else 1f
    val gridColor = onSurface.copy(alpha = 0.09f)
    val armColor = onSurface.copy(alpha = 0.32f)

    Box(
        modifier
            .pointerInput(curve.isSpring, low, high) {
                if (currentCurve.isSpring) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val space = GraphSpace(Size(size.width.toFloat(), size.height.toFloat()), this, low, high)
                    val toFirst = (space.at(currentCurve.x1, currentCurve.y1) - down.position).getDistance()
                    val toSecond = (space.at(currentCurve.x2, currentCurve.y2) - down.position).getDistance()
                    if (minOf(toFirst, toSecond) > HandleReach.toPx()) return@awaitEachGesture
                    val first = toFirst <= toSecond
                    down.consume()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val from = if (first) space.at(currentCurve.x1, currentCurve.y1) else space.at(currentCurve.x2, currentCurve.y2)
                    val grip = from - down.position
                    drag(down.id) { change ->
                        change.consume()
                        val spot = change.position + grip
                        val x = space.xOf(spot.x).coerceIn(0f, 1f)
                        val y = space.yOf(spot.y).coerceIn(low, high)
                        currentOnChange(
                            if (first) currentCurve.copy(x1 = x, y1 = y) else currentCurve.copy(x2 = x, y2 = y)
                        )
                    }
                    currentOnDone()
                }
            },
    ) {
        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val space = GraphSpace(size, this, low, high)
                    val line = curvePath(curve, space)
                    val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))
                    val hair = 1.dp.toPx()
                    onDrawBehind {
                        for (step in 0..4) {
                            drawLine(gridColor, space.at(step / 4f, low), space.at(step / 4f, high), hair)
                        }
                        listOf(0f, 1f).forEach {
                            drawLine(armColor, space.at(0f, it), space.at(1f, it), hair, pathEffect = dashes)
                        }
                        if (!curve.isSpring) {
                            listOf(
                                space.at(0f, 0f) to space.at(curve.x1, curve.y1),
                                space.at(1f, 1f) to space.at(curve.x2, curve.y2),
                            ).forEach { (end, handle) ->
                                drawLine(armColor, end, handle, 2.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        drawPath(line, primary, style = stroke)
                        if (!curve.isSpring) {
                            listOf(space.at(curve.x1, curve.y1), space.at(curve.x2, curve.y2)).forEach { handle ->
                                drawCircle(primary, HandleRadius.toPx(), handle)
                                drawCircle(cardBg, HandleRadius.toPx() - 3.dp.toPx(), handle)
                            }
                        }
                    }
                },
        )
        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val time = played()
                    val now = currentCurve
                    val spot = GraphSpace(size, this, low, high).at(time / now.window(), now.valueAt(time))
                    drawCircle(primary.copy(alpha = 0.24f), 10.dp.toPx(), spot)
                    drawCircle(primary, 5.dp.toPx(), spot)
                },
        )
    }
}

private fun curvePath(curve: MotionCurve, space: GraphSpace): Path = Path().apply {
    val window = curve.window()
    val start = space.at(0f, 0f)
    moveTo(start.x, start.y)
    for (step in 1..GraphSteps) {
        val x = step / GraphSteps.toFloat()
        val spot = space.at(x, curve.valueAt(x * window))
        lineTo(spot.x, spot.y)
    }
}

internal fun Modifier.curveLine(curve: MotionCurve, color: Color): Modifier = drawWithCache {
    val width = 2.5.dp.toPx()
    val line = Path().apply {
        val window = if (curve.isSpring) curve.settleSeconds else curve.seconds
        val top = size.height * 0.24f
        val foot = size.height - width
        moveTo(width, foot)
        for (step in 1..GraphSteps / 2) {
            val x = step / (GraphSteps / 2f)
            lineTo(width + x * (size.width - width * 2f), foot + (top - foot) * curve.valueAt(x * window))
        }
    }
    val stroke = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    onDrawBehind { drawPath(line, color, style = stroke) }
}

private data class StagePalette(
    val bg: Color,
    val sheetFill: Color,
    val card: Color,
    val cardHigh: Color,
    val cardHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val ink: Color,
    val inkMuted: Color,
    val bone: Color,
    val boneDim: Color,
)

@Composable
private fun MotionCurveStage(group: MotionGroup, progress: () -> Float) {
    val cs = MaterialTheme.colorScheme
    val palette = remember(cs) {
        StagePalette(
            bg = cs.background,
            sheetFill = cs.surfaceContainerLow,
            card = cs.surfaceContainer,
            cardHigh = cs.surfaceContainerHigh,
            cardHighest = cs.surfaceContainerHighest,
            primary = cs.primary,
            onPrimary = cs.onPrimary,
            primaryContainer = cs.primaryContainer,
            onPrimaryContainer = cs.onPrimaryContainer,
            ink = cs.onSurface.copy(alpha = 0.88f),
            inkMuted = cs.onSurfaceVariant.copy(alpha = 0.7f),
            bone = cs.onSurface.copy(alpha = 0.16f),
            boneDim = cs.onSurface.copy(alpha = 0.09f),
        )
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(palette.bg)
        val p = progress()
        when (group) {
            MotionGroup.SHEETS -> sheetScene(p, palette)
            MotionGroup.PLAYER -> playerScene(p, palette)
            MotionGroup.PAGES -> pageScene(p, palette)
            MotionGroup.BARS -> barScene(p, palette)
            MotionGroup.TABS -> tabScene(p, palette)
            MotionGroup.TAPS -> tapScene(p, palette)
            MotionGroup.FADES -> fadeScene(p, palette)
        }
    }
}

/**
 * PixelMusic SmoothModalBottomSheet: 3-dome wavy top edge rising over the Explore screen
 * with grouped M3 Expressive toggle & slider cards inside.
 */
private fun DrawScope.sheetScene(p: Float, pal: StagePalette) {
    val clamped = p.coerceIn(0f, 1f)
    scale(1f - 0.055f * clamped) {
        pmExploreBackdrop(pal)
        pmFloatingNavBar(pal, activeTab = 1f)
    }
    drawRect(Color.Black, alpha = 0.36f * clamped)

    val top = size.height - size.height * 0.62f * p
    val waveAmp = 4.dp.toPx()
    val wavyPath = pmWavySheetPath(top = top, width = size.width, height = size.height + 24.dp.toPx(), amp = waveAmp)
    drawPath(wavyPath, pal.sheetFill)

    // Centered drag handle pill
    stagePill(size.width / 2f - 10.dp.toPx(), top + 8.dp.toPx(), 20.dp, 2.8.dp, pal.inkMuted.copy(alpha = 0.45f))

    // Sheet header + reset circle
    val side = 10.dp.toPx()
    stagePill(side, top + 19.dp.toPx(), 54.dp, 6.dp, pal.ink)
    drawCircle(pal.cardHighest, 7.dp.toPx(), Offset(size.width - side - 7.dp.toPx(), top + 22.dp.toPx()))

    // Connected M3 Expressive grouped cards (switch card + slider card)
    val c1Top = top + 34.dp.toPx()
    val c1H = 26.dp.toPx()
    stageBox(Rect(side, c1Top, size.width - side, c1Top + c1H), pal.cardHigh, 9.dp.toPx())
    stagePill(side + 7.dp.toPx(), c1Top + 7.dp.toPx(), 40.dp, 4.dp, pal.ink)
    stagePill(side + 7.dp.toPx(), c1Top + 15.dp.toPx(), 26.dp, 3.dp, pal.bone)
    // LiquidGlassSwitch pill
    val swRect = Rect(size.width - side - 24.dp.toPx(), c1Top + 7.dp.toPx(), size.width - side - 6.dp.toPx(), c1Top + 18.dp.toPx())
    stageBox(swRect, pal.primary, swRect.height / 2f)
    drawCircle(pal.onPrimary, 4.dp.toPx(), Offset(swRect.right - 5.5.dp.toPx(), swRect.center.y))

    val c2Top = c1Top + c1H + 3.dp.toPx()
    val c2H = 34.dp.toPx()
    stageBox(Rect(side, c2Top, size.width - side, c2Top + c2H), pal.cardHigh, 9.dp.toPx())
    stagePill(side + 7.dp.toPx(), c2Top + 7.dp.toPx(), 34.dp, 4.dp, pal.ink)
    // Expressive slider track + thumb
    val trackY = c2Top + 22.dp.toPx()
    val trackL = side + 7.dp.toPx()
    val trackR = size.width - side - 7.dp.toPx()
    val splitX = lerp(trackL, trackR, 0.56f)
    drawLine(pal.cardHighest, Offset(trackL, trackY), Offset(trackR, trackY), 4.dp.toPx(), StrokeCap.Round)
    drawLine(pal.primary, Offset(trackL, trackY), Offset(splitX, trackY), 4.dp.toPx(), StrokeCap.Round)
    drawLine(pal.primary, Offset(splitX, trackY - 5.dp.toPx()), Offset(splitX, trackY + 5.dp.toPx()), 2.2.dp.toPx(), StrokeCap.Round)
}

/**
 * PixelMusic floating pill Mini-Player (circular art + prev/pause/next) morphing into
 * PixelMusic's Full Player sheet.
 */
private fun DrawScope.playerScene(p: Float, pal: StagePalette) {
    val clamped = p.coerceIn(0f, 1f)
    pmExploreBackdrop(pal, alpha = 1f - clamped * 0.35f)
    val navAlpha = (1f - clamped * 2.5f).coerceIn(0f, 1f)
    if (navAlpha > 0f) {
        pmFloatingNavBar(pal, activeTab = 1f, alpha = navAlpha)
    }

    val gap = 7.dp.toPx()
    val navReserve = 28.dp.toPx()
    val miniH = 26.dp.toPx()
    val miniRect = Rect(gap, size.height - navReserve - miniH, size.width - gap, size.height - navReserve)
    val sheet = lerp(miniRect, Rect(Offset.Zero, size), p)

    val miniArtPad = 4.dp.toPx()
    val miniArtSize = miniH - miniArtPad * 2f
    val miniCover = Rect(miniRect.left + miniArtPad, miniRect.top + miniArtPad, miniRect.left + miniArtPad + miniArtSize, miniRect.bottom - miniArtPad)
    val bigArtPad = 14.dp.toPx()
    val bigArtSize = size.width - bigArtPad * 2f
    val bigCover = Rect(bigArtPad, 22.dp.toPx(), bigArtPad + bigArtSize, 22.dp.toPx() + bigArtSize)
    val cover = lerp(miniCover, bigCover, p)

    val sheetCorner = lerp(miniH / 2f, 18.dp.toPx(), clamped)
    val sheetColor = androidx.compose.ui.graphics.lerp(pal.primaryContainer, pal.sheetFill, clamped)

    clipPath(roundedPath(sheet, sheetCorner)) {
        drawRect(sheetColor, sheet.topLeft, sheet.size)

        // Album art morphs from circle (mini-player) to rounded square (full player)
        val artCorner = lerp(miniArtSize / 2f, 14.dp.toPx(), clamped)
        clipPath(roundedPath(cover, artCorner)) {
            drawRect(PreviewArt, cover.topLeft, cover.size)
        }

        // Mini-player text + prev/play/next buttons fade out quickly as sheet opens
        val miniUi = (1f - clamped * 3.5f).coerceIn(0f, 1f)
        if (miniUi > 0f) {
            val tx = miniCover.right + 5.dp.toPx()
            stagePill(tx, miniRect.center.y - 5.dp.toPx(), 34.dp, 3.8.dp, pal.onPrimaryContainer, miniUi)
            stagePill(tx, miniRect.center.y + 1.5.dp.toPx(), 24.dp, 2.8.dp, pal.onPrimaryContainer.copy(alpha = 0.65f), miniUi)
            val playCenter = Offset(miniRect.right - 16.dp.toPx(), miniRect.center.y)
            stageBox(
                Rect(playCenter.x - 6.dp.toPx(), playCenter.y - 6.dp.toPx(), playCenter.x + 6.dp.toPx(), playCenter.y + 6.dp.toPx()),
                pal.primary,
                4.dp.toPx(),
                miniUi,
            )
            drawCircle(pal.bg, 4.5.dp.toPx(), Offset(playCenter.x - 13.dp.toPx(), playCenter.y), alpha = miniUi)
            drawCircle(pal.bg, 4.5.dp.toPx(), Offset(playCenter.x + 11.dp.toPx(), playCenter.y), alpha = miniUi)
        }

        // Full player controls fade in
        val fullUi = ((p - 0.42f) / 0.58f).coerceIn(0f, 1f)
        if (fullUi > 0f) {
            stagePill(size.width / 2f - 10.dp.toPx(), 9.dp.toPx(), 20.dp, 2.5.dp, pal.bone, fullUi)
            pmNowPlayingControls(top = cover.bottom + 12.dp.toPx(), shown = fullUi, pal = pal)
        }
    }
}

/**
 * PixelMusic Quick Picks 2x2 card grid expanding into an Album / Playlist detail screen.
 */
private fun DrawScope.pageScene(p: Float, pal: StagePalette) {
    val clamped = p.coerceIn(0f, 1f)
    val gap = 7.dp.toPx()
    val headerY = 14.dp.toPx()
    val cardW = (size.width - gap * 3f) / 2f
    val cardH = cardW + 20.dp.toPx()
    val gridTop = 32.dp.toPx()

    scale(1f - 0.06f * clamped) {
        stagePill(gap, headerY, 44.dp, 6.dp, pal.ink)
        for (i in 1 until 4) {
            val cx = gap + (i % 2) * (cardW + gap)
            val cy = gridTop + (i / 2) * (cardH + gap)
            pmQuickPickCard(Rect(cx, cy, cx + cardW, cy + cardH), pal, useAltArt = i == 2)
        }
    }
    drawRect(Color.Black, alpha = 0.30f * clamped)

    val originCard = Rect(gap, gridTop, gap + cardW, gridTop + cardH)
    val page = lerp(originCard, Rect(Offset.Zero, size), p)
    val corner = lerp(11.dp.toPx(), 18.dp.toPx(), clamped)

    clipPath(roundedPath(page, corner)) {
        drawRect(pal.bg, page.topLeft, page.size)
        val artInset = lerp(4.dp.toPx(), 18.dp.toPx(), clamped)
        val artTop = lerp(page.top + 4.dp.toPx(), page.top + 22.dp.toPx(), clamped)
        val artSide = (page.width - artInset * 2f).coerceAtLeast(8.dp.toPx())
        val artRect = Rect(page.left + artInset, artTop, page.left + artInset + artSide, artTop + artSide)
        clipPath(roundedPath(artRect, lerp(8.dp.toPx(), 14.dp.toPx(), clamped))) {
            drawRect(PreviewArt, artRect.topLeft, artRect.size)
        }

        // Card caption fades out; detail header & tracks fade in
        val cardCaption = (1f - clamped * 3f).coerceIn(0f, 1f)
        if (cardCaption > 0f) {
            stagePill(page.left + 5.dp.toPx(), artRect.bottom + 4.dp.toPx(), 30.dp, 3.5.dp, pal.ink, cardCaption)
            stagePill(page.left + 5.dp.toPx(), artRect.bottom + 10.dp.toPx(), 20.dp, 2.5.dp, pal.bone, cardCaption)
        }

        val shown = ((p - 0.38f) / 0.62f).coerceIn(0f, 1f)
        if (shown > 0f) {
            // Circular tonal back button
            drawCircle(pal.cardHigh, 7.dp.toPx(), Offset(page.left + 14.dp.toPx(), page.top + 13.dp.toPx()), alpha = shown)
            val y = artRect.bottom + 10.dp.toPx()
            stagePill(page.left + 12.dp.toPx(), y, 56.dp, 6.dp, pal.ink, shown)
            stagePill(page.left + 12.dp.toPx(), y + 10.dp.toPx(), 36.dp, 3.5.dp, pal.inkMuted, shown)
            // Primary Play pill + tonal Shuffle pill
            stageBox(Rect(page.left + 12.dp.toPx(), y + 19.dp.toPx(), page.left + 54.dp.toPx(), y + 33.dp.toPx()), pal.primary, 7.dp.toPx(), shown)
            stageBox(Rect(page.left + 58.dp.toPx(), y + 19.dp.toPx(), page.right - 12.dp.toPx(), y + 33.dp.toPx()), pal.primaryContainer, 7.dp.toPx(), shown)
            // Connected M3 Expressive track rows
            repeat(2) { row ->
                val ry = y + 40.dp.toPx() + row * 19.dp.toPx()
                stageBox(Rect(page.left + 10.dp.toPx(), ry, page.right - 10.dp.toPx(), ry + 16.dp.toPx()), pal.card, 6.dp.toPx(), shown)
                stagePill(page.left + 16.dp.toPx(), ry + 6.dp.toPx(), if (row == 0) 48.dp else 38.dp, 3.8.dp, pal.ink, shown)
            }
        }
    }
}

/**
 * PixelMusic Explore floating pill header ("Explore" pill + circular profile avatar)
 * with progressive blur veil activating over scrolling Hero & Quick Picks content.
 */
private fun DrawScope.barScene(p: Float, pal: StagePalette) {
    val clamped = p.coerceIn(0f, 1f)
    val shift = -54.dp.toPx() * p
    translate(top = shift) {
        pmExploreBackdrop(pal)
        // Additional Quick Picks row below
        val gap = 7.dp.toPx()
        val cardW = (size.width - gap * 3f) / 2f
        val y = 178.dp.toPx()
        pmQuickPickCard(Rect(gap, y, gap + cardW, y + 58.dp.toPx()), pal, useAltArt = true)
        pmQuickPickCard(Rect(gap * 2f + cardW, y, size.width - gap, y + 58.dp.toPx()), pal, useAltArt = false)
    }

    // Progressive top header blur/scrim veil fades in smoothly as user scrolls
    val headerH = lerp(42.dp.toPx(), 48.dp.toPx(), clamped)
    val veilAlpha = lerp(0.18f, 0.92f, clamped)
    drawRect(
        brush = Brush.verticalGradient(
            0f to pal.bg.copy(alpha = veilAlpha),
            0.55f to pal.bg.copy(alpha = veilAlpha * 0.65f),
            1f to Color.Transparent,
            startY = 0f,
            endY = headerH,
        ),
        size = Size(size.width, headerH),
    )

    // Floating "Explore" frosted pill on left + circular profile avatar on right
    val side = 8.dp.toPx()
    val barTop = 10.dp.toPx()
    val pillW = lerp(52.dp.toPx(), 44.dp.toPx(), clamped)
    val pillH = lerp(20.dp.toPx(), 17.dp.toPx(), clamped)
    val pillRect = Rect(side, barTop, side + pillW, barTop + pillH)
    stageBox(pillRect, pal.bg.copy(alpha = lerp(0.84f, 0.96f, clamped)), pillH / 2f)
    stagePill(
        pillRect.left + 8.dp.toPx(),
        pillRect.center.y - 2.5.dp.toPx(),
        (pillW - 16.dp.toPx()).toDp(),
        5.dp,
        pal.primary,
    )

    // Circular profile avatar on top-right
    val avatarR = lerp(9.dp.toPx(), 8.dp.toPx(), clamped)
    val avatarCenter = Offset(size.width - side - avatarR, barTop + pillH / 2f)
    drawCircle(pal.bg.copy(alpha = 0.9f), avatarR + 1.5.dp.toPx(), avatarCenter)
    drawCircle(pal.primary, avatarR, avatarCenter)
    drawCircle(pal.onPrimary, avatarR * 0.34f, avatarCenter)
}

/**
 * PixelMusic floating 3-tab capsule bottom nav bar (Home, Explore, Library) + detached
 * circular Search FAB on the right, sliding cleanly between Explore and Library.
 */
private fun DrawScope.tabScene(p: Float, pal: StagePalette) {
    val clamped = p.coerceIn(0f, 1f)
    val slide = size.width * 0.14f
    translate(left = -slide * p) {
        pmExploreBackdrop(pal, alpha = 1f - clamped)
    }
    translate(left = slide * (1f - p)) {
        pmLibraryBackdrop(pal, alpha = clamped)
    }
    // Active tab glides from Explore (1) to Library (2)
    pmFloatingNavBar(pal, activeTab = 1f + p)
}

/**
 * PixelMusic expressive Play button press feedback with corner-radius spring & touch ripple.
 */
private fun DrawScope.tapScene(p: Float, pal: StagePalette) {
    val artPad = 20.dp.toPx()
    val artSide = size.width - artPad * 2f
    val cover = Rect(artPad, 16.dp.toPx(), artPad + artSide, 16.dp.toPx() + artSide)
    clipPath(roundedPath(cover, 14.dp.toPx())) {
        drawRect(PreviewArt, cover.topLeft, cover.size)
    }
    val y = cover.bottom + 14.dp.toPx()
    stagePill(artPad, y, 52.dp, 5.5.dp, pal.ink)
    stagePill(artPad, y + 10.dp.toPx(), 34.dp, 3.5.dp, pal.inkMuted)
    // Seek bar
    val seekY = y + 23.dp.toPx()
    drawLine(pal.cardHighest, Offset(artPad, seekY), Offset(size.width - artPad, seekY), 3.dp.toPx(), StrokeCap.Round)
    drawLine(pal.primary, Offset(artPad, seekY), Offset(lerp(artPad, size.width - artPad, 0.42f), seekY), 3.dp.toPx(), StrokeCap.Round)

    val center = Offset(size.width / 2f, seekY + 28.dp.toPx())
    listOf(-1f, 1f).forEach { dir ->
        drawCircle(pal.cardHigh, 10.dp.toPx(), center + Offset(dir * 34.dp.toPx(), 0f))
        drawCircle(pal.inkMuted, 3.dp.toPx(), center + Offset(dir * 34.dp.toPx(), 0f))
    }

    val pressed = (1f - p).coerceIn(0f, 1f)
    scale(lerp(0.80f, 1f, p), center) {
        val btnR = 19.dp.toPx()
        val btnCorner = lerp(11.dp.toPx(), btnR, p.coerceIn(0f, 1f))
        stageBox(
            Rect(center.x - btnR, center.y - btnR, center.x + btnR, center.y + btnR),
            pal.primary,
            btnCorner,
        )
        val mark = 6.5.dp.toPx()
        val play = Path().apply {
            moveTo(center.x - mark * 0.65f, center.y - mark)
            lineTo(center.x + mark, center.y)
            lineTo(center.x - mark * 0.65f, center.y + mark)
            close()
        }
        drawPath(play, pal.onPrimary)
    }
    if (pressed > 0f) {
        drawCircle(
            pal.primary.copy(alpha = 0.25f * pressed),
            lerp(22.dp.toPx(), 28.dp.toPx(), 1f - pressed),
            center,
            style = Stroke(2.dp.toPx()),
        )
    }
}

/**
 * PixelMusic Now Playing track & synced lyrics crossfade.
 */
private fun DrawScope.fadeScene(p: Float, pal: StagePalette) {
    val shown = p.coerceIn(0f, 1f)
    val artPad = 14.dp.toPx()
    val artSide = size.width - artPad * 2f
    val cover = Rect(artPad, 14.dp.toPx(), artPad + artSide, 14.dp.toPx() + artSide)
    clipPath(roundedPath(cover, 14.dp.toPx())) {
        drawRect(PreviewArt, cover.topLeft, cover.size)
        drawRect(PreviewTile, cover.topLeft, cover.size, alpha = shown)
    }
    val x = artPad
    val y = cover.bottom + 12.dp.toPx()
    stagePill(x, y, 64.dp, 6.dp, pal.ink, 1f - shown)
    stagePill(x, y, 48.dp, 6.dp, pal.ink, shown)
    stagePill(x, y + 10.dp.toPx(), 38.dp, 3.5.dp, pal.inkMuted, 1f - shown)
    stagePill(x, y + 10.dp.toPx(), 46.dp, 3.5.dp, pal.inkMuted, shown)

    // Synced lyrics lines illuminating smoothly in primary / ink
    val lyricTop = y + 24.dp.toPx()
    repeat(3) { line ->
        val lit = when (line) {
            0 -> 1f - shown
            1 -> shown
            else -> 0f
        }
        val color = androidx.compose.ui.graphics.lerp(pal.bone, pal.primary, lit)
        stagePill(
            x,
            lyricTop + line * 15.dp.toPx(),
            if (line == 1) 82.dp else if (line == 0) 68.dp else 54.dp,
            5.5.dp,
            color,
            lerp(0.55f, 1f, lit),
        )
    }
}

private fun DrawScope.pmNowPlayingControls(top: Float, shown: Float, pal: StagePalette) {
    val x = 14.dp.toPx()
    stagePill(x, top, 56.dp, 6.dp, pal.ink, shown)
    stagePill(x, top + 10.dp.toPx(), 36.dp, 3.5.dp, pal.inkMuted, shown)
    val seekY = top + 24.dp.toPx()
    drawLine(pal.cardHighest, Offset(x, seekY), Offset(size.width - x, seekY), 3.dp.toPx(), StrokeCap.Round, alpha = shown)
    drawLine(pal.primary, Offset(x, seekY), Offset(lerp(x, size.width - x, 0.45f), seekY), 3.dp.toPx(), StrokeCap.Round, alpha = shown)
    val y = seekY + 24.dp.toPx()
    val cx = size.width / 2f
    listOf(-1f, 1f).forEach { dir ->
        drawCircle(pal.cardHigh, 8.dp.toPx(), Offset(cx + dir * 28.dp.toPx(), y), alpha = shown)
    }
    stageBox(Rect(cx - 12.dp.toPx(), y - 12.dp.toPx(), cx + 12.dp.toPx(), y + 12.dp.toPx()), pal.primary, 8.dp.toPx(), shown)
}

private fun DrawScope.pmExploreBackdrop(pal: StagePalette, alpha: Float = 1f) {
    // Full-bleed Explore hero artwork fading seamlessly into background
    val heroH = 84.dp.toPx()
    drawRect(PreviewArt, Offset.Zero, Size(size.width, heroH), alpha = alpha)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.55f to pal.bg.copy(alpha = 0.65f),
            0.92f to pal.bg,
            1f to pal.bg,
            startY = 0f,
            endY = heroH,
        ),
        topLeft = Offset.Zero,
        size = Size(size.width, heroH),
        alpha = alpha,
    )
    // Hero title + Play Now pill
    val side = 8.dp.toPx()
    stagePill(side, 50.dp.toPx(), 60.dp, 6.dp, pal.ink, alpha)
    stagePill(side, 60.dp.toPx(), 34.dp, 3.5.dp, pal.inkMuted, alpha)
    stageBox(Rect(side, 68.dp.toPx(), side + 36.dp.toPx(), 80.dp.toPx()), pal.primary, 6.dp.toPx(), alpha)

    // Quick Picks header + 2-column cards
    stagePill(side, 92.dp.toPx(), 38.dp, 5.dp, pal.ink, alpha)
    val gap = 7.dp.toPx()
    val cardW = (size.width - gap * 3f) / 2f
    val cardTop = 104.dp.toPx()
    pmQuickPickCard(Rect(gap, cardTop, gap + cardW, cardTop + 62.dp.toPx()), pal, useAltArt = false, alpha = alpha)
    pmQuickPickCard(Rect(gap * 2f + cardW, cardTop, size.width - gap, cardTop + 62.dp.toPx()), pal, useAltArt = true, alpha = alpha)
}

private fun DrawScope.pmQuickPickCard(rect: Rect, pal: StagePalette, useAltArt: Boolean, alpha: Float = 1f) {
    stageBox(rect, pal.card, 10.dp.toPx(), alpha)
    val inset = 4.dp.toPx()
    val artSide = (rect.width - inset * 2f).coerceAtLeast(4.dp.toPx())
    val artRect = Rect(rect.left + inset, rect.top + inset, rect.left + inset + artSide, rect.top + inset + artSide)
    clipPath(roundedPath(artRect, 7.dp.toPx())) {
        drawRect(if (useAltArt) PreviewTile else PreviewArt, artRect.topLeft, artRect.size, alpha = alpha)
    }
    stagePill(rect.left + inset, artRect.bottom + 4.dp.toPx(), (artSide * 0.72f).toDp(), 3.2.dp, pal.ink, alpha)
    stagePill(rect.left + inset, artRect.bottom + 9.5.dp.toPx(), (artSide * 0.48f).toDp(), 2.4.dp, pal.bone, alpha)
}

private fun DrawScope.pmLibraryBackdrop(pal: StagePalette, alpha: Float) {
    val side = 8.dp.toPx()
    stagePill(side, 14.dp.toPx(), 42.dp, 7.dp, pal.ink, alpha)
    // Filter chips
    stageBox(Rect(side, 28.dp.toPx(), side + 30.dp.toPx(), 40.dp.toPx()), pal.primaryContainer, 6.dp.toPx(), alpha)
    stageBox(Rect(side + 34.dp.toPx(), 28.dp.toPx(), side + 68.dp.toPx(), 40.dp.toPx()), pal.cardHigh, 6.dp.toPx(), alpha)
    stageBox(Rect(side + 72.dp.toPx(), 28.dp.toPx(), side + 102.dp.toPx(), 40.dp.toPx()), pal.cardHigh, 6.dp.toPx(), alpha)
    // Connected M3 Expressive playlist/song rows
    repeat(5) { row ->
        val y = 48.dp.toPx() + row * 24.dp.toPx()
        stageBox(Rect(side, y, size.width - side, y + 21.dp.toPx()), pal.card, 7.dp.toPx(), alpha)
        val artRect = Rect(side + 4.dp.toPx(), y + 3.5.dp.toPx(), side + 18.dp.toPx(), y + 17.5.dp.toPx())
        clipPath(roundedPath(artRect, 4.dp.toPx())) {
            drawRect(if (row % 2 == 0) PreviewArt else PreviewTile, artRect.topLeft, artRect.size, alpha = alpha)
        }
        stagePill(side + 23.dp.toPx(), y + 6.dp.toPx(), if (row % 2 == 0) 50.dp else 38.dp, 3.6.dp, pal.ink, alpha)
        stagePill(side + 23.dp.toPx(), y + 12.dp.toPx(), 28.dp, 2.6.dp, pal.bone, alpha)
    }
}

/**
 * PixelMusic floating 3-tab primary capsule nav bar + detached circular Search FAB on the right.
 */
private fun DrawScope.pmFloatingNavBar(pal: StagePalette, activeTab: Float, alpha: Float = 1f) {
    val gap = 7.dp.toPx()
    val barH = 22.dp.toPx()
    val fabSize = barH
    val barTop = size.height - gap - barH
    val barRight = size.width - gap - fabSize - 5.dp.toPx()
    val barRect = Rect(gap, barTop, barRight, barTop + barH)

    // Primary 3-tab capsule
    stageBox(barRect, pal.primary, barH / 2f, alpha)

    val inset = 2.5.dp.toPx()
    val slotW = (barRect.width - inset * 2f) / 3f
    val pillW = slotW + 5.dp.toPx()
    val clampedTab = activeTab.coerceIn(0f, 2f)
    val pillLeft = (barRect.left + inset + clampedTab * ((barRect.width - inset * 2f - pillW) / 2f))
    val activePill = Rect(pillLeft, barRect.top + inset, pillLeft + pillW, barRect.bottom - inset)
    stageBox(activePill, pal.bg, activePill.height / 2f, alpha)

    repeat(3) { tab ->
        val dist = kotlin.math.abs(tab - clampedTab).coerceIn(0f, 1f)
        val dotColor = androidx.compose.ui.graphics.lerp(pal.primary, pal.onPrimary.copy(alpha = 0.72f), dist)
        val cx = barRect.left + inset + slotW * (tab + 0.5f)
        drawCircle(dotColor, 3.dp.toPx(), Offset(cx, barRect.center.y), alpha = alpha)
    }

    // Detached circular Search FAB on the right
    val fabCenter = Offset(size.width - gap - fabSize / 2f, barRect.center.y)
    drawCircle(pal.primaryContainer, fabSize / 2f, fabCenter, alpha = alpha)
    drawCircle(pal.onPrimaryContainer, 3.2.dp.toPx(), fabCenter, alpha = alpha, style = Stroke(1.4.dp.toPx()))
}

private fun pmWavySheetPath(top: Float, width: Float, height: Float, amp: Float): Path = Path().apply {
    val seg = width / 3f
    moveTo(0f, top + amp)
    cubicTo(seg * 0.25f, top - amp * 0.4f, seg * 0.75f, top - amp * 0.4f, seg, top + amp * 0.45f)
    cubicTo(seg * 1.28f, top - amp * 0.55f, seg * 1.72f, top - amp * 0.55f, seg * 2f, top + amp * 0.45f)
    cubicTo(seg * 2.25f, top - amp * 0.4f, seg * 2.75f, top - amp * 0.4f, width, top + amp)
    lineTo(width, height)
    lineTo(0f, height)
    close()
}

private fun DrawScope.stagePill(x: Float, y: Float, width: Dp, height: Dp, color: Color, alpha: Float = 1f) {
    drawRoundRect(color, Offset(x, y), Size(width.toPx(), height.toPx()), CornerRadius(height.toPx() / 2f), alpha = alpha)
}

private fun DrawScope.stageBox(rect: Rect, color: Color, corner: Float, alpha: Float = 1f) {
    drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(corner.coerceAtLeast(0f)), alpha = alpha)
}

private fun roundedPath(rect: Rect, corner: Float): Path = Path().apply {
    addRoundRect(RoundRect(rect, CornerRadius(corner.coerceAtLeast(0f))))
}

private fun secondsLabel(seconds: Float): String =
    "${String.format(Locale.getDefault(), "%.2f", seconds)}s"

private fun tickOf(value: Float): Int = (value * 20f).roundToInt()
