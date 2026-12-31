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
    val raisedFill: Color,
    val ink: Color,
    val bone: Color,
    val boneDim: Color,
    val accent: Color,
    val onAccent: Color,
)

@Composable
private fun MotionCurveStage(group: MotionGroup, progress: () -> Float) {
    val cs = MaterialTheme.colorScheme
    val palette = remember(cs) {
        StagePalette(
            bg = cs.surface,
            sheetFill = cs.surfaceContainerLow,
            raisedFill = cs.surfaceContainerHighest,
            ink = cs.onSurface.copy(alpha = 0.88f),
            bone = cs.onSurface.copy(alpha = 0.18f),
            boneDim = cs.onSurface.copy(alpha = 0.10f),
            accent = cs.primary,
            onAccent = cs.onPrimary,
        )
    }
    Canvas(Modifier.fillMaxSize()) {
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

private fun DrawScope.sheetScene(p: Float, pal: StagePalette) {
    scale(1f - 0.08f * p.coerceIn(0f, 1f)) { bonesPage(pal) }
    drawRect(Color.Black, alpha = 0.35f * p.coerceIn(0f, 1f))
    val top = size.height - size.height * 0.58f * p
    val side = 14.dp.toPx()
    stageBox(Rect(0f, top, size.width, size.height + side), pal.sheetFill, 16.dp.toPx())
    stagePill(size.width / 2f - 11.dp.toPx(), top + 7.dp.toPx(), 22.dp, 3.dp, pal.bone)
    stagePill(side, top + 22.dp.toPx(), 58.dp, 7.dp, pal.ink)
    repeat(3) { row ->
        val y = top + 42.dp.toPx() + row * 27.dp.toPx()
        stageBox(Rect(side, y, size.width - side, y + 21.dp.toPx()), pal.raisedFill, 8.dp.toPx())
    }
}

private fun DrawScope.playerScene(p: Float, pal: StagePalette) {
    bonesPage(pal)
    val gap = 9.dp.toPx()
    val pillHeight = 28.dp.toPx()
    val small = Rect(gap, size.height - gap - pillHeight, size.width - gap, size.height - gap)
    val sheet = lerp(small, Rect(Offset.Zero, size), p)
    val inside = 5.dp.toPx()
    val miniCover = Rect(small.left + inside, small.top + inside, small.left + pillHeight - inside, small.bottom - inside)
    val bigCover = Rect(0f, 0f, size.width, size.width * 1.02f)
    val cover = lerp(miniCover, bigCover, p)
    clipPath(roundedPath(sheet, lerp(pillHeight / 2f, 15.dp.toPx(), p))) {
        drawRect(pal.raisedFill, sheet.topLeft, sheet.size)
        clipPath(roundedPath(cover, lerp(5.dp.toPx(), 0f, p))) { drawRect(PreviewArt, cover.topLeft, cover.size) }
        val away = (1f - p * 4f).coerceIn(0f, 1f)
        if (away > 0f) stagePill(small.left + pillHeight + 3.dp.toPx(), small.center.y - 2.dp.toPx(), 48.dp, 4.dp, pal.ink, away)
        val shown = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
        if (shown > 0f) nowPlaying(cover.bottom + 14.dp.toPx(), shown, pal)
    }
}

private fun DrawScope.pageScene(p: Float, pal: StagePalette) {
    val gap = 10.dp.toPx()
    val side = (size.width - gap * 3f) / 2f
    val corner = 8.dp.toPx()
    scale(1f - 0.08f * p.coerceIn(0f, 1f)) {
        for (i in 1 until 6) {
            val at = Offset(gap + (i % 2) * (side + gap), gap + (i / 2) * (side + gap))
            stageBox(Rect(at, Size(side, side)), pal.bone, corner)
        }
    }
    drawRect(Color.Black, alpha = 0.35f * p.coerceIn(0f, 1f))
    val page = lerp(Rect(Offset(gap, gap), Size(side, side)), Rect(Offset.Zero, size), p)
    clipPath(roundedPath(page, lerp(corner, 15.dp.toPx(), p))) {
        drawRect(pal.sheetFill, page.topLeft, page.size)
        drawRect(PreviewArt, page.topLeft, Size(page.width, page.width * 0.98f))
        val shown = ((p - 0.4f) / 0.6f).coerceIn(0f, 1f)
        if (shown > 0f) {
            val y = page.top + page.width
            stagePill(page.left + 13.dp.toPx(), y + 12.dp.toPx(), 62.dp, 7.dp, pal.ink, shown)
            repeat(3) {
                stagePill(page.left + 13.dp.toPx(), y + 32.dp.toPx() + it * 15.dp.toPx(), if (it == 1) 72.dp else 92.dp, 5.dp, pal.bone, shown)
            }
        }
    }
}

private fun DrawScope.barScene(p: Float, pal: StagePalette) {
    val side = 12.dp.toPx()
    val round = 20.dp.toPx()
    val shift = -46.dp.toPx() * p
    repeat(7) { row ->
        val y = 108.dp.toPx() + shift + row * 24.dp.toPx()
        stageBox(Rect(side, y, side + 17.dp.toPx(), y + 17.dp.toPx()), pal.bone, 5.dp.toPx())
        stagePill(side + 25.dp.toPx(), y + 3.dp.toPx(), if (row % 2 == 0) 64.dp else 50.dp, 4.dp, pal.ink)
        stagePill(side + 25.dp.toPx(), y + 10.dp.toPx(), 34.dp, 3.dp, pal.boneDim)
    }
    drawRect(pal.bg, Offset.Zero, Size(size.width, 100.dp.toPx() + shift))
    drawCircle(pal.bone, round / 2f, Offset(side + round / 2f, 14.dp.toPx() + round / 2f))
    val title = lerp(Offset(side, 44.dp.toPx()), Offset(side + 28.dp.toPx(), 20.dp.toPx()), p)
    val titleSize = lerp(Size(74.dp.toPx(), 12.dp.toPx()), Size(44.dp.toPx(), 7.dp.toPx()), p)
    stageBox(Rect(title, titleSize), pal.ink, titleSize.height / 2f)
    val field = lerp(
        Rect(side, 68.dp.toPx(), size.width - side, 68.dp.toPx() + 22.dp.toPx()),
        Rect(size.width - side - round, 14.dp.toPx(), size.width - side, 14.dp.toPx() + round),
        p,
    )
    val folded = p.coerceIn(0f, 1f)
    stageBox(field, pal.raisedFill, field.height / 2f)
    drawCircle(pal.ink, 3.dp.toPx(), Offset(lerp(field.left + 11.dp.toPx(), field.center.x, folded), field.center.y))
}

private fun DrawScope.tabScene(p: Float, pal: StagePalette) {
    val slide = size.width / 8f
    translate(left = -slide * p) { bonesPage(pal, alpha = 1f - p.coerceIn(0f, 1f)) }
    translate(left = slide * (1f - p)) { rowsPage(pal, alpha = p.coerceIn(0f, 1f)) }
    val gap = 9.dp.toPx()
    val height = 30.dp.toPx()
    val bar = Rect(gap, size.height - gap - height, size.width - gap, size.height - gap)
    stageBox(bar, pal.raisedFill, height / 2f)
    val inset = 3.dp.toPx()
    val slot = (bar.width - inset * 2f) / 4f
    val lit = Rect(Offset(bar.left + inset + slot * 2f * p, bar.top + inset), Size(slot, height - inset * 2f))
    stageBox(lit, pal.accent.copy(alpha = 0.28f), lit.height / 2f)
    repeat(4) { tab ->
        val near = when (tab) {
            0 -> 1f - p.coerceIn(0f, 1f)
            2 -> p.coerceIn(0f, 1f)
            else -> 0f
        }
        drawCircle(
            pal.accent,
            4.dp.toPx(),
            Offset(bar.left + inset + slot * (tab + 0.5f), bar.center.y),
            alpha = lerp(0.35f, 1f, near),
        )
    }
}

private fun DrawScope.tapScene(p: Float, pal: StagePalette) {
    val cover = Rect(Offset(size.width * 0.19f, 20.dp.toPx()), Size(size.width * 0.62f, size.width * 0.62f))
    clipPath(roundedPath(cover, 10.dp.toPx())) { drawRect(PreviewArt, cover.topLeft, cover.size) }
    val y = cover.bottom + 17.dp.toPx()
    stagePill(cover.left, y, 54.dp, 6.dp, pal.ink)
    stagePill(cover.left, y + 11.dp.toPx(), 36.dp, 4.dp, pal.bone)
    val button = Offset(size.width / 2f, y + 62.dp.toPx())
    listOf(-1f, 1f).forEach { drawCircle(pal.bone, 7.dp.toPx(), button + Offset(it * 42.dp.toPx(), 0f)) }
    scale(lerp(0.74f, 1f, p), button) {
        drawCircle(pal.accent, 21.dp.toPx(), button)
        val mark = 7.dp.toPx()
        val play = Path().apply {
            moveTo(button.x - mark * 0.7f, button.y - mark)
            lineTo(button.x + mark, button.y)
            lineTo(button.x - mark * 0.7f, button.y + mark)
            close()
        }
        drawPath(play, pal.onAccent)
    }
    val touch = (1f - p).coerceIn(0f, 1f)
    if (touch > 0f) drawCircle(pal.ink.copy(alpha = 0.45f), 9.dp.toPx(), button + Offset(9.dp.toPx(), 11.dp.toPx()), alpha = touch)
}

private fun DrawScope.fadeScene(p: Float, pal: StagePalette) {
    val shown = p.coerceIn(0f, 1f)
    val cover = Size(size.width, size.width * 0.92f)
    drawRect(PreviewArt, size = cover)
    drawRect(PreviewTile, size = cover, alpha = shown)
    val x = 13.dp.toPx()
    val y = cover.height + 15.dp.toPx()
    stagePill(x, y, 70.dp, 7.dp, pal.ink, 1f - shown)
    stagePill(x, y, 48.dp, 7.dp, pal.ink, shown)
    repeat(3) { line ->
        val lit = if (line == 1) shown else if (line == 0) 1f - shown else 0f
        stagePill(
            x,
            y + 26.dp.toPx() + line * 17.dp.toPx(),
            if (line == 1) 98.dp else 82.dp,
            7.dp,
            pal.ink,
            lerp(0.16f, 0.92f, lit),
        )
    }
}

private fun DrawScope.nowPlaying(top: Float, shown: Float, pal: StagePalette) {
    val x = 13.dp.toPx()
    stagePill(x, top, 62.dp, 7.dp, pal.ink, shown)
    stagePill(x, top + 12.dp.toPx(), 40.dp, 4.dp, pal.bone, shown)
    drawRect(pal.bone, Offset(x, top + 28.dp.toPx()), Size(size.width - x * 2f, 2.dp.toPx()), alpha = shown)
    val y = top + 50.dp.toPx()
    drawCircle(pal.accent, 10.dp.toPx(), Offset(size.width / 2f, y), alpha = shown)
    listOf(-1f, 1f).forEach {
        drawCircle(pal.ink, 5.dp.toPx(), Offset(size.width / 2f + it * 32.dp.toPx(), y), alpha = 0.4f * shown)
    }
}

private fun DrawScope.bonesPage(pal: StagePalette, alpha: Float = 1f) {
    val side = 12.dp.toPx()
    val tile = 46.dp.toPx()
    stagePill(side, 16.dp.toPx(), 56.dp, 8.dp, pal.ink, alpha)
    repeat(2) { shelf ->
        val y = 38.dp.toPx() + shelf * 80.dp.toPx()
        repeat(3) { i ->
            val x = side + i * (tile + 7.dp.toPx())
            stageBox(Rect(Offset(x, y), Size(tile, tile)), pal.bone, 7.dp.toPx(), alpha)
        }
        stagePill(side, y + tile + 7.dp.toPx(), 36.dp, 4.dp, pal.bone, alpha)
    }
}

private fun DrawScope.rowsPage(pal: StagePalette, alpha: Float) {
    val side = 12.dp.toPx()
    stagePill(side, 16.dp.toPx(), 44.dp, 8.dp, pal.ink, alpha)
    repeat(6) { row ->
        val y = 38.dp.toPx() + row * 25.dp.toPx()
        stageBox(Rect(Offset(side, y), Size(18.dp.toPx(), 18.dp.toPx())), pal.bone, 5.dp.toPx(), alpha)
        stagePill(side + 26.dp.toPx(), y + 3.dp.toPx(), if (row % 2 == 0) 62.dp else 48.dp, 4.dp, pal.bone, alpha)
        stagePill(side + 26.dp.toPx(), y + 11.dp.toPx(), 32.dp, 3.dp, pal.boneDim, alpha)
    }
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
