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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saurav.pixelmusic.presentation.viewmodel.SettingsViewModel
import com.saurav.pixelmusic.ui.motion.AppLookConfig
import com.saurav.pixelmusic.ui.motion.AppMotion
import com.saurav.pixelmusic.ui.motion.MotionBounce
import com.saurav.pixelmusic.ui.motion.MotionCurve
import com.saurav.pixelmusic.ui.motion.MotionCurves
import com.saurav.pixelmusic.ui.motion.MotionGroup
import com.saurav.pixelmusic.ui.motion.MotionReach
import com.saurav.pixelmusic.ui.motion.MotionSeconds
import java.util.Locale
import kotlin.math.roundToInt

private val PageMargin = 20.dp
private val TwoColumnsFrom = 700.dp
private val OneColumnMaxWidth = 680.dp
private val TwoColumnMaxWidth = 1080.dp
private val StageHeight = 248.dp
private val GraphHeight = 236.dp
private val CardGap = 11.dp
private val GraphInset = 20.dp
private val HandleRadius = 9.dp
private val HandleReach = 44.dp
private const val GraphSteps = 96
private const val SpringWindow = 0.9f
private const val RestSeconds = 0.6f
private const val LongestFrame = 0.034f

private val PageTitleStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 32.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.035).em,
)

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
    val colors = rememberCustomiseColors()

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

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screen),
    ) {
        val twoColumns = maxWidth >= TwoColumnsFrom
        Column(
            Modifier
                .widthIn(max = if (twoColumns) TwoColumnMaxWidth else OneColumnMaxWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PageMargin,
                    end = PageMargin,
                    top = statusTop + if (twoColumns) 12.dp else 18.dp,
                    bottom = navBottom + 112.dp,
                ),
        ) {
            CurvesHeader(
                sideBySide = twoColumns,
                canReset = changed.isNotEmpty(),
                onBack = onBackClick,
                onReset = {
                    settingsViewModel.setUiMotionCurves("")
                    player.restart()
                },
            )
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
    }
}

@Composable
private fun CurvesHeader(
    sideBySide: Boolean,
    canReset: Boolean,
    onBack: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = rememberCustomiseColors()
    if (sideBySide) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            BackCircleButton(onBack)
            Text(
                text = "Animation curves",
                style = PageTitleStyle.copy(fontSize = 26.sp, lineHeight = 30.sp),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ResetAllButton(canReset, onReset)
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            BackCircleButton(onBack)
            Spacer(Modifier.weight(1f))
            ResetAllButton(canReset, onReset)
        }
        Spacer(Modifier.height(14.dp))
        Text(text = "Animation curves", style = PageTitleStyle, color = colors.ink)
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun BackCircleButton(onBack: () -> Unit) {
    val colors = rememberCustomiseColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(colors.ink.copy(alpha = 0.22f))
            .clickable(onClick = onBack),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = "Back",
            tint = colors.ink,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun ResetAllButton(enabled: Boolean, onReset: () -> Unit) {
    val colors = rememberCustomiseColors()
    val haptic = LocalHapticFeedback.current
    Icon(
        imageVector = Icons.Rounded.Refresh,
        contentDescription = "Reset all curves",
        tint = colors.ink.copy(alpha = if (enabled) 0.9f else 0.25f),
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onReset()
            }
            .padding(9.dp),
    )
}

@Composable
private fun GroupChips(
    selected: MotionGroup,
    changed: Set<MotionGroup>,
    onSelect: (MotionGroup) -> Unit,
) {
    val colors = rememberCustomiseColors()
    val haptic = LocalHapticFeedback.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        MotionGroup.entries.forEach { group ->
            val picked = group == selected
            val ink = if (picked) colors.inkInverse else colors.ink
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (picked) colors.ink else colors.card)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(group)
                    }
                    .padding(horizontal = 16.dp),
            ) {
                Text(group.title, style = CardLabelStyle, color = ink, maxLines = 1)
                if (group in changed) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(ink))
                }
            }
        }
    }
}

@Composable
private fun StageCard(editor: CurveEditor, player: MotionCurvePlayer) {
    val colors = rememberCustomiseColors()
    Box(
        Modifier
            .fillMaxWidth()
            .height(StageHeight)
            .clip(CardShape)
            .background(colors.card),
    ) {
        PreviewFrame(modifier = Modifier.align(Alignment.TopEnd), top = 18.dp, floating = true) {
            MotionCurveStage(editor.group) { player.progress }
        }
        CardTitle(
            title = editor.group.title,
            canReset = editor.curve != editor.group.default,
            onReset = { editor.save(editor.group.default) },
            ink = colors.ink,
        )
        BasicText(
            text = secondsLabel(editor.curve.seconds),
            style = CardValueStyle.copy(color = colors.ink),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = CardTextInset, bottom = 24.dp),
        )
    }
}

@Composable
private fun GraphCard(editor: CurveEditor, player: MotionCurvePlayer) {
    val colors = rememberCustomiseColors()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.card)
            .padding(14.dp),
    ) {
        MiniSegmented(
            options = listOf("Spring", "Curve"),
            selectedIndex = if (editor.curve.isSpring) 0 else 1,
            onSelect = { editor.save(editor.curve.copy(isSpring = it == 0)) },
            enabled = true,
            height = 34.dp,
            track = colors.row,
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

@Composable
private fun CurveSliders(editor: CurveEditor) {
    val haptic = LocalHapticFeedback.current
    val curve = editor.curve
    CustomiseSliderCard(
        title = "Length",
        valueText = secondsLabel(curve.seconds),
        startLabel = "faster",
        endLabel = "slower",
        fraction = MotionSeconds.fractionOf(curve.seconds),
        onFractionChange = { fraction ->
            val next = MotionSeconds.hundredthAt(fraction)
            if (next == curve.seconds) return@CustomiseSliderCard
            if (tickOf(next) != tickOf(curve.seconds)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            editor.change(curve.copy(seconds = next))
        },
        onDone = editor.done,
    )
    if (!curve.isSpring || !editor.group.bounces) return
    CustomiseSliderCard(
        title = "Bounce",
        valueText = "${(curve.bounce * 100f).roundToInt()}%",
        startLabel = "calm",
        endLabel = "bouncy",
        fraction = MotionBounce.fractionOf(curve.bounce),
        onFractionChange = { fraction ->
            val next = MotionBounce.hundredthAt(fraction)
            if (next == curve.bounce) return@CustomiseSliderCard
            if (tickOf(next) != tickOf(curve.bounce)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            editor.change(curve.copy(bounce = next))
        },
        onDone = editor.done,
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
    val colors = rememberCustomiseColors()
    val ink = if (picked) colors.inkInverse else colors.ink
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(SliderCardShape)
            .background(if (picked) colors.ink else colors.card)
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
    val colors = rememberCustomiseColors()
    val haptic = LocalHapticFeedback.current
    val currentCurve by rememberUpdatedState(curve)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnDone by rememberUpdatedState(onDone)
    val low = if (bounces) MotionReach.start else 0f
    val high = if (bounces) MotionReach.endInclusive else 1f
    val gridColor = colors.ink.copy(alpha = 0.09f)
    val armColor = colors.ink.copy(alpha = 0.35f)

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
                        drawPath(line, colors.ink, style = stroke)
                        if (!curve.isSpring) {
                            listOf(space.at(curve.x1, curve.y1), space.at(curve.x2, curve.y2)).forEach { handle ->
                                drawCircle(colors.ink, HandleRadius.toPx(), handle)
                                drawCircle(colors.card, HandleRadius.toPx() - 3.dp.toPx(), handle)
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
                    drawCircle(colors.ink.copy(alpha = 0.22f), 10.dp.toPx(), spot)
                    drawCircle(colors.ink, 5.dp.toPx(), spot)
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

private val StageSheetFill = Color(0xFF1C1C1E)
private val StageRaisedFill = Color(0xFF3A3A3D)
private val StageFingertip = Color.White.copy(alpha = 0.55f)
private val StageInk = Color.White.copy(alpha = 0.9f)

@Composable
private fun MotionCurveStage(group: MotionGroup, progress: () -> Float) {
    Canvas(Modifier.fillMaxSize()) {
        val p = progress()
        when (group) {
            MotionGroup.SHEETS -> sheetScene(p)
            MotionGroup.PLAYER -> playerScene(p)
            MotionGroup.PAGES -> pageScene(p)
            MotionGroup.BARS -> barScene(p)
            MotionGroup.TABS -> tabScene(p)
            MotionGroup.TAPS -> tapScene(p)
            MotionGroup.FADES -> fadeScene(p)
        }
    }
}

private fun DrawScope.sheetScene(p: Float) {
    scale(1f - 0.08f * p.coerceIn(0f, 1f)) { bonesPage() }
    drawRect(Color.Black, alpha = 0.5f * p.coerceIn(0f, 1f))
    val top = size.height - size.height * 0.58f * p
    val side = 14.dp.toPx()
    stageBox(Rect(0f, top, size.width, size.height + side), StageSheetFill, 16.dp.toPx() * AppLookConfig.roundness)
    stagePill(size.width / 2f - 11.dp.toPx(), top + 7.dp.toPx(), 22.dp, 3.dp, Bone)
    stagePill(side, top + 22.dp.toPx(), 58.dp, 7.dp)
    repeat(3) { row ->
        val y = top + 42.dp.toPx() + row * 27.dp.toPx()
        stageBox(Rect(side, y, size.width - side, y + 21.dp.toPx()), StageRaisedFill, 8.dp.toPx() * AppLookConfig.roundness)
    }
}

private fun DrawScope.playerScene(p: Float) {
    bonesPage()
    val gap = 9.dp.toPx()
    val pillHeight = 28.dp.toPx()
    val small = Rect(gap, size.height - gap - pillHeight, size.width - gap, size.height - gap)
    val sheet = lerp(small, Rect(Offset.Zero, size), p)
    val inside = 5.dp.toPx()
    val miniCover = Rect(small.left + inside, small.top + inside, small.left + pillHeight - inside, small.bottom - inside)
    val bigCover = Rect(0f, 0f, size.width, size.width * 1.02f)
    val cover = lerp(miniCover, bigCover, p)
    clipPath(roundedPath(sheet, lerp(AppLookConfig.pillRadius(pillHeight), 15.dp.toPx(), p))) {
        drawRect(StageRaisedFill, sheet.topLeft, sheet.size)
        clipPath(roundedPath(cover, lerp(5.dp.toPx(), 0f, p))) { drawRect(PreviewArt, cover.topLeft, cover.size) }
        val away = (1f - p * 4f).coerceIn(0f, 1f)
        if (away > 0f) stagePill(small.left + pillHeight + 3.dp.toPx(), small.center.y - 2.dp.toPx(), 48.dp, 4.dp, StageInk, away)
        val shown = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
        if (shown > 0f) nowPlaying(cover.bottom + 14.dp.toPx(), shown)
    }
}

private fun DrawScope.pageScene(p: Float) {
    val gap = 10.dp.toPx()
    val side = (size.width - gap * 3f) / 2f
    val corner = 8.dp.toPx() * AppLookConfig.roundness
    scale(1f - 0.08f * p.coerceIn(0f, 1f)) {
        for (i in 1 until 6) {
            val at = Offset(gap + (i % 2) * (side + gap), gap + (i / 2) * (side + gap))
            stageBox(Rect(at, Size(side, side)), Bone, corner)
        }
    }
    drawRect(Color.Black, alpha = 0.45f * p.coerceIn(0f, 1f))
    val page = lerp(Rect(Offset(gap, gap), Size(side, side)), Rect(Offset.Zero, size), p)
    clipPath(roundedPath(page, lerp(corner, 15.dp.toPx(), p))) {
        drawRect(StageSheetFill, page.topLeft, page.size)
        drawRect(PreviewArt, page.topLeft, Size(page.width, page.width * 0.98f))
        val shown = ((p - 0.4f) / 0.6f).coerceIn(0f, 1f)
        if (shown > 0f) {
            val y = page.top + page.width
            stagePill(page.left + 13.dp.toPx(), y + 12.dp.toPx(), 62.dp, 7.dp, StageInk, shown)
            repeat(3) {
                stagePill(page.left + 13.dp.toPx(), y + 32.dp.toPx() + it * 15.dp.toPx(), if (it == 1) 72.dp else 92.dp, 5.dp, Bone, shown)
            }
        }
    }
}

private fun DrawScope.barScene(p: Float) {
    val side = 12.dp.toPx()
    val round = 20.dp.toPx()
    val shift = -46.dp.toPx() * p
    repeat(7) { row ->
        val y = 108.dp.toPx() + shift + row * 24.dp.toPx()
        stageBox(Rect(side, y, side + 17.dp.toPx(), y + 17.dp.toPx()), Bone, 5.dp.toPx() * AppLookConfig.roundness)
        stagePill(side + 25.dp.toPx(), y + 3.dp.toPx(), if (row % 2 == 0) 64.dp else 50.dp, 4.dp)
        stagePill(side + 25.dp.toPx(), y + 10.dp.toPx(), 34.dp, 3.dp, BoneDim)
    }
    drawRect(Color(0xFF212124), Offset.Zero, Size(size.width, 100.dp.toPx() + shift))
    drawCircle(Bone, round / 2f, Offset(side + round / 2f, 14.dp.toPx() + round / 2f))
    val title = lerp(Offset(side, 44.dp.toPx()), Offset(side + 28.dp.toPx(), 20.dp.toPx()), p)
    val titleSize = lerp(Size(74.dp.toPx(), 12.dp.toPx()), Size(44.dp.toPx(), 7.dp.toPx()), p)
    stageBox(Rect(title, titleSize), StageInk, titleSize.height / 2f)
    val field = lerp(
        Rect(side, 68.dp.toPx(), size.width - side, 68.dp.toPx() + 22.dp.toPx()),
        Rect(size.width - side - round, 14.dp.toPx(), size.width - side, 14.dp.toPx() + round),
        p,
    )
    val folded = p.coerceIn(0f, 1f)
    stageBox(field, StageRaisedFill, lerp(AppLookConfig.pillRadius(field.height), field.height / 2f, folded))
    drawCircle(StageInk, 3.dp.toPx(), Offset(lerp(field.left + 11.dp.toPx(), field.center.x, folded), field.center.y))
}

private fun DrawScope.tabScene(p: Float) {
    val slide = size.width / 8f
    translate(left = -slide * p) { bonesPage(alpha = 1f - p.coerceIn(0f, 1f)) }
    translate(left = slide * (1f - p)) { rowsPage(alpha = p.coerceIn(0f, 1f)) }
    val gap = 9.dp.toPx()
    val height = 30.dp.toPx()
    val bar = Rect(gap, size.height - gap - height, size.width - gap, size.height - gap)
    stageBox(bar, StageRaisedFill, AppLookConfig.pillRadius(height))
    val inset = 3.dp.toPx()
    val slot = (bar.width - inset * 2f) / 4f
    val lit = Rect(Offset(bar.left + inset + slot * 2f * p, bar.top + inset), Size(slot, height - inset * 2f))
    stageBox(lit, Color.White.copy(alpha = 0.18f), AppLookConfig.pillRadius(lit.height))
    repeat(4) { tab ->
        val near = when (tab) {
            0 -> 1f - p.coerceIn(0f, 1f)
            2 -> p.coerceIn(0f, 1f)
            else -> 0f
        }
        drawCircle(
            Color.White,
            4.dp.toPx(),
            Offset(bar.left + inset + slot * (tab + 0.5f), bar.center.y),
            alpha = lerp(0.4f, 1f, near),
        )
    }
}

private fun DrawScope.tapScene(p: Float) {
    val cover = Rect(Offset(size.width * 0.19f, 20.dp.toPx()), Size(size.width * 0.62f, size.width * 0.62f))
    clipPath(roundedPath(cover, 10.dp.toPx() * AppLookConfig.roundness)) { drawRect(PreviewArt, cover.topLeft, cover.size) }
    val y = cover.bottom + 17.dp.toPx()
    stagePill(cover.left, y, 54.dp, 6.dp)
    stagePill(cover.left, y + 11.dp.toPx(), 36.dp, 4.dp, Bone)
    val button = Offset(size.width / 2f, y + 62.dp.toPx())
    listOf(-1f, 1f).forEach { drawCircle(Bone, 7.dp.toPx(), button + Offset(it * 42.dp.toPx(), 0f)) }
    scale(lerp(0.74f, 1f, p), button) {
        drawCircle(Color.White, 21.dp.toPx(), button)
        val mark = 7.dp.toPx()
        val play = Path().apply {
            moveTo(button.x - mark * 0.7f, button.y - mark)
            lineTo(button.x + mark, button.y)
            lineTo(button.x - mark * 0.7f, button.y + mark)
            close()
        }
        drawPath(play, Color.Black)
    }
    val touch = (1f - p).coerceIn(0f, 1f)
    if (touch > 0f) drawCircle(StageFingertip, 9.dp.toPx(), button + Offset(9.dp.toPx(), 11.dp.toPx()), alpha = touch)
}

private fun DrawScope.fadeScene(p: Float) {
    val shown = p.coerceIn(0f, 1f)
    val cover = Size(size.width, size.width * 0.92f)
    drawRect(PreviewArt, size = cover)
    drawRect(PreviewTile, size = cover, alpha = shown)
    val x = 13.dp.toPx()
    val y = cover.height + 15.dp.toPx()
    stagePill(x, y, 70.dp, 7.dp, StageInk, 1f - shown)
    stagePill(x, y, 48.dp, 7.dp, StageInk, shown)
    repeat(3) { line ->
        val lit = if (line == 1) shown else if (line == 0) 1f - shown else 0f
        stagePill(
            x,
            y + 26.dp.toPx() + line * 17.dp.toPx(),
            if (line == 1) 98.dp else 82.dp,
            7.dp,
            Color.White,
            lerp(0.16f, 0.92f, lit),
        )
    }
}

private fun DrawScope.nowPlaying(top: Float, shown: Float) {
    val x = 13.dp.toPx()
    stagePill(x, top, 62.dp, 7.dp, StageInk, shown)
    stagePill(x, top + 12.dp.toPx(), 40.dp, 4.dp, Bone, shown)
    drawRect(Bone, Offset(x, top + 28.dp.toPx()), Size(size.width - x * 2f, 2.dp.toPx()), alpha = shown)
    val y = top + 50.dp.toPx()
    drawCircle(Color.White, 10.dp.toPx(), Offset(size.width / 2f, y), alpha = shown)
    listOf(-1f, 1f).forEach {
        drawCircle(Color.White, 5.dp.toPx(), Offset(size.width / 2f + it * 32.dp.toPx(), y), alpha = 0.4f * shown)
    }
}

private fun DrawScope.bonesPage(alpha: Float = 1f) {
    val side = 12.dp.toPx()
    val tile = 46.dp.toPx()
    stagePill(side, 16.dp.toPx(), 56.dp, 8.dp, StageInk, alpha)
    repeat(2) { shelf ->
        val y = 38.dp.toPx() + shelf * 80.dp.toPx()
        repeat(3) { i ->
            val x = side + i * (tile + 7.dp.toPx())
            stageBox(Rect(Offset(x, y), Size(tile, tile)), Bone, 7.dp.toPx() * AppLookConfig.roundness, alpha)
        }
        stagePill(side, y + tile + 7.dp.toPx(), 36.dp, 4.dp, Bone, alpha)
    }
}

private fun DrawScope.rowsPage(alpha: Float) {
    val side = 12.dp.toPx()
    stagePill(side, 16.dp.toPx(), 44.dp, 8.dp, StageInk, alpha)
    repeat(6) { row ->
        val y = 38.dp.toPx() + row * 25.dp.toPx()
        stageBox(Rect(Offset(side, y), Size(18.dp.toPx(), 18.dp.toPx())), Bone, 5.dp.toPx() * AppLookConfig.roundness, alpha)
        stagePill(side + 26.dp.toPx(), y + 3.dp.toPx(), if (row % 2 == 0) 62.dp else 48.dp, 4.dp, Bone, alpha)
        stagePill(side + 26.dp.toPx(), y + 11.dp.toPx(), 32.dp, 3.dp, BoneDim, alpha)
    }
}

private fun DrawScope.stagePill(x: Float, y: Float, width: Dp, height: Dp, color: Color = StageInk, alpha: Float = 1f) {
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

private fun ClosedFloatingPointRange<Float>.fractionOf(value: Float): Float = (value - start) / (endInclusive - start)

private fun ClosedFloatingPointRange<Float>.hundredthAt(fraction: Float): Float =
    ((start + fraction * (endInclusive - start)) * 100f).roundToInt() / 100f

private fun tickOf(value: Float): Int = (value * 20f).roundToInt()
