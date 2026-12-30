package com.saurav.pixelmusic.presentation.screens.customisation

import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.ui.blur.BlurEffectCache
import com.saurav.pixelmusic.ui.blur.BlurQuality
import com.saurav.pixelmusic.ui.blur.DefaultBlurQuality
import com.saurav.pixelmusic.ui.motion.AnimationSpeeds
import com.saurav.pixelmusic.ui.motion.DefaultUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.DefaultUiCornerRadiusPx
import com.saurav.pixelmusic.ui.motion.MaxUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.MaxUiCornerRadiusPx
import com.saurav.pixelmusic.ui.motion.MinUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.MotionCurves
import com.saurav.pixelmusic.ui.motion.MotionGroup
import com.saurav.pixelmusic.ui.motion.animationSpeedLabel
import com.saurav.pixelmusic.ui.motion.spring
import com.saurav.pixelmusic.ui.motion.tween
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class CustomiseColors(
    val card: Color,
    val row: Color,
    val screen: Color,
    val ink: Color,
    val inkInverse: Color,
    val frameFill: Color,
)

@Composable
internal fun rememberCustomiseColors(): CustomiseColors {
    val bg = MaterialTheme.colorScheme.background
    val isDark = bg.luminance() < 0.5f
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    return remember(isDark, surfaceHigh, surfaceHighest, onSurface, surface, bg) {
        if (isDark) {
            CustomiseColors(
                card = Color(0xFF171719),
                row = Color(0xFF252529),
                screen = Color.Black,
                ink = Color.White,
                inkInverse = Color.Black,
                frameFill = Color(0xFF212124),
            )
        } else {
            CustomiseColors(
                card = surfaceHigh,
                row = surfaceHighest,
                screen = bg,
                ink = onSurface,
                inkInverse = surface,
                // Keep the mini-phone stage mockup dark in Light Mode so preview bones, pills,
                // and animated sheet/player/page layers always stay crisp and high-contrast.
                frameFill = Color(0xFF1C1C1F),
            )
        }
    }
}

internal val CardShape: RoundedCornerShape
    get() = RoundedCornerShape((22f * com.saurav.pixelmusic.ui.motion.AppLookConfig.roundness).dp)
internal val SliderCardShape: RoundedCornerShape
    get() = RoundedCornerShape((20f * com.saurav.pixelmusic.ui.motion.AppLookConfig.roundness).dp)
internal val PillShape: RoundedCornerShape
    get() = RoundedCornerShape((14f * com.saurav.pixelmusic.ui.motion.AppLookConfig.roundness).dp)
internal val StyleCardHeight = 188.dp
internal val CardTextInset = 22.dp
internal val PreviewWidth = 122.dp
private val BlurPreviewWidth = 104.dp
private val RoundingCardHeight = 186.dp
private val SwatchWidth = 146.dp
private val SwatchHeight = 135.dp
private val SwatchColor = Color(0xFFD9D9D9)
private val ArcGap = 19.dp
private val ArcTail = 12.dp
private val PreviewDot = 26.dp

internal val PreviewArt = Brush.linearGradient(
    listOf(Color(0xFFF28BA8), Color(0xFF8C9EF2), Color(0xFFF2A46B))
)
internal val PreviewTile = Brush.linearGradient(
    listOf(Color(0xFF6BD9C4), Color(0xFFB98CF2))
)
internal val Bone = Color.White.copy(alpha = 0.22f)
internal val BoneDim = Color.White.copy(alpha = 0.12f)

internal val CardLabelStyle = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 18.sp,
    letterSpacing = (-0.02).em,
)
internal val CardValueStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 32.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.04).em,
)
internal val SliderTitleStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
    letterSpacing = (-0.02).em,
)
internal val PillTextStyle = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    letterSpacing = (-0.02).em,
)
internal val CaptionStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
    lineHeight = 13.sp,
    letterSpacing = (-0.01).em,
)
internal val SmallLabelStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 9.sp,
    letterSpacing = (-0.01).em,
)

@Composable
fun RoundedCornersSection(
    radiusPx: Float,
    onRadiusChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberCustomiseColors()
    val haptic = LocalHapticFeedback.current
    var lastTick by remember { mutableIntStateOf((radiusPx / 5f).roundToInt()) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(RoundingCardHeight)
                .clip(CardShape)
                .background(colors.card),
        ) {
            RoundingSwatch(
                radiusPx = radiusPx,
                arcColor = colors.ink,
                modifier = Modifier.matchParentSize(),
            )
            CardTitle(
                title = "Rounded\ncorners",
                canReset = abs(radiusPx - DefaultUiCornerRadiusPx) >= 0.5f,
                onReset = { onRadiusChange(DefaultUiCornerRadiusPx) },
                ink = colors.ink,
            )
            BasicText(
                text = "${radiusPx.roundToInt()}px",
                style = CardValueStyle.copy(color = colors.ink),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = CardTextInset, bottom = 24.dp),
            )
        }

        Spacer(Modifier.height(11.dp))

        CustomiseSliderCard(
            title = "customize it",
            startLabel = "square",
            endLabel = "more rounded",
            fraction = radiusPx / MaxUiCornerRadiusPx,
            onFractionChange = { f ->
                val next = f * MaxUiCornerRadiusPx
                val tick = (next / 5f).roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onRadiusChange(next)
            },
        )
    }
}

@Composable
fun BlurSection(
    blurEnabled: Boolean,
    progressiveBlur: Boolean,
    blurQuality: BlurQuality,
    blurStrengthPx: Float,
    onBlurEnabledChange: (Boolean) -> Unit,
    onProgressiveBlurChange: (Boolean) -> Unit,
    onBlurQualityChange: (BlurQuality) -> Unit,
    onBlurStrengthChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberCustomiseColors()
    val haptic = LocalHapticFeedback.current
    var lastTick by remember { mutableIntStateOf((blurStrengthPx / 5f).roundToInt()) }
    val changed = !blurEnabled || !progressiveBlur || blurQuality != DefaultBlurQuality ||
        abs(blurStrengthPx - DefaultUiBlurStrengthPx) >= 0.5f

    Column(modifier = modifier.fillMaxWidth()) {
        EffectCard(
            title = "Blur",
            checked = blurEnabled,
            onCheckedChange = onBlurEnabledChange,
            canReset = changed,
            onReset = {
                onReset()
                lastTick = (DefaultUiBlurStrengthPx / 5f).roundToInt()
            },
            previewWidth = BlurPreviewWidth,
            preview = {
                BlurPreview(
                    blurEnabled = blurEnabled,
                    progressiveBlur = progressiveBlur,
                    blurQuality = blurQuality,
                    blurStrengthPx = blurStrengthPx,
                )
            },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer { alpha = if (blurEnabled) 1f else 0.45f },
            ) {
                PillSwitchRow(
                    title = "Progressive blur",
                    checked = progressiveBlur,
                    onCheckedChange = onProgressiveBlurChange,
                    enabled = blurEnabled,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PillShape)
                        .background(colors.row)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text("Blur quality", style = PillTextStyle, color = colors.ink)
                    Spacer(Modifier.height(7.dp))
                    MiniSegmented(
                        options = listOf("Low", "Medium", "High"),
                        selectedIndex = blurQuality.ordinal,
                        onSelect = { onBlurQualityChange(BlurQuality.entries[it]) },
                        enabled = blurEnabled,
                    )
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        CustomiseSliderCard(
            title = "Blur strength",
            valueText = "${blurStrengthPx.roundToInt()}px",
            startLabel = "${MinUiBlurStrengthPx.roundToInt()}px",
            endLabel = "${MaxUiBlurStrengthPx.roundToInt()}px",
            fraction = (blurStrengthPx - MinUiBlurStrengthPx) / (MaxUiBlurStrengthPx - MinUiBlurStrengthPx),
            onFractionChange = { f ->
                val next = MinUiBlurStrengthPx + f * (MaxUiBlurStrengthPx - MinUiBlurStrengthPx)
                val tick = (next / 5f).roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onBlurStrengthChange(next)
            },
            enabled = blurEnabled,
        )
    }
}

@Composable
fun AnimationSection(
    animationEnabled: Boolean,
    animationSpeed: Float,
    onAnimationEnabledChange: (Boolean) -> Unit,
    onAnimationSpeedChange: (Float) -> Unit,
    onOpenCurves: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberCustomiseColors()
    val haptic = LocalHapticFeedback.current
    val stops = AnimationSpeeds
    val index = stops.indexOfFirst { it >= animationSpeed - 0.01f }.takeIf { it >= 0 } ?: stops.lastIndex

    Column(modifier = modifier.fillMaxWidth()) {
        EffectCard(
            title = "Animation",
            checked = animationEnabled,
            onCheckedChange = onAnimationEnabledChange,
            value = if (animationEnabled) animationSpeedLabel(animationSpeed) else "Off",
            preview = { AnimationPreview(enabled = animationEnabled) },
        ) {
            Text(
                text = if (animationSpeed == 1f) {
                    "Follows your phone's animation speed"
                } else {
                    "On top of your phone's animation speed"
                },
                style = CaptionStyle,
                color = colors.ink.copy(alpha = 0.55f),
            )
        }
        Spacer(Modifier.height(11.dp))
        CustomiseSliderCard(
            title = "Animation speed",
            valueText = animationSpeedLabel(animationSpeed),
            startLabel = "slower",
            endLabel = "faster",
            fraction = index / stops.lastIndex.toFloat(),
            onFractionChange = { f ->
                val next = stops[(f * stops.lastIndex).roundToInt()]
                if (next != animationSpeed) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAnimationSpeedChange(next)
                }
            },
            enabled = animationEnabled,
        )
        Spacer(Modifier.height(11.dp))
        MotionCurvesCard(onClick = onOpenCurves)
    }
}

@Composable
internal fun MotionCurvesCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = rememberCustomiseColors()
    Column(
        modifier
            .fillMaxWidth()
            .clip(SliderCardShape)
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(start = CardTextInset, end = 16.dp, top = 16.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Animation curves",
                style = CardLabelStyle,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.ink.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            MotionGroup.entries.forEach { group ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Spacer(Modifier.size(width = 30.dp, height = 24.dp).curveLine(MotionCurves[group], colors.ink))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = group.title,
                        style = SmallLabelStyle,
                        color = colors.ink.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EffectCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    previewWidth: Dp = PreviewWidth,
    canReset: Boolean = false,
    onReset: (() -> Unit)? = null,
    preview: @Composable BoxScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = rememberCustomiseColors()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(StyleCardHeight)
            .clip(CardShape)
            .background(colors.card),
    ) {
        PreviewFrame(
            modifier = Modifier.align(Alignment.BottomEnd),
            width = previewWidth,
            top = 58.dp,
            content = preview,
        )
        CardTitle(title = title, canReset = canReset, onReset = onReset, ink = colors.ink)
        CustomiseSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 16.dp),
        )
        Column(
            modifier = Modifier.padding(
                start = CardTextInset,
                top = 52.dp,
                end = previewWidth + 28.dp,
            ),
            content = content,
        )
        if (value != null) {
            BasicText(
                text = value,
                style = CardValueStyle.copy(color = colors.ink),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = CardTextInset, bottom = 24.dp),
            )
        }
    }
}

@Composable
internal fun PreviewFrame(
    modifier: Modifier = Modifier,
    width: Dp = PreviewWidth,
    top: Dp = 18.dp,
    floating: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = rememberCustomiseColors()
    val shape = if (floating) RoundedCornerShape(16.dp) else RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    Box(
        modifier = modifier
            .padding(
                top = top,
                end = 18.dp,
                bottom = if (floating) 18.dp else 0.dp,
            )
            .size(width = width, height = if (floating) 212.dp else 132.dp)
            .clip(shape)
            .background(colors.frameFill),
        content = content,
    )
}

@Composable
internal fun CardTitle(title: String, canReset: Boolean, onReset: (() -> Unit)?, ink: Color) {
    val haptic = LocalHapticFeedback.current
    Row(modifier = Modifier.padding(start = CardTextInset, top = CardTextInset)) {
        Text(text = title, style = CardLabelStyle, color = ink.copy(alpha = 0.92f))
        if (onReset != null) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reset",
                tint = ink.copy(alpha = if (canReset) 0.85f else 0.25f),
                modifier = Modifier
                    .offset(x = 2.dp, y = (-8).dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canReset) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onReset()
                    }
                    .padding(8.dp),
            )
        }
    }
}

@Composable
private fun CustomiseSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = rememberCustomiseColors()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.ink,
            checkedTrackColor = colors.ink.copy(alpha = 0.42f),
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = colors.ink.copy(alpha = 0.65f),
            uncheckedTrackColor = colors.ink.copy(alpha = 0.16f),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun PillSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
) {
    val colors = rememberCustomiseColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(colors.row)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Text(title, style = PillTextStyle, color = colors.ink, modifier = Modifier.weight(1f))
        Box(Modifier.size(width = 38.dp, height = 24.dp), contentAlignment = Alignment.Center) {
            CustomiseSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = Modifier
                    .requiredSize(52.dp, 32.dp)
                    .scale(0.72f),
            )
        }
    }
}

@Composable
internal fun MiniSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
    height: Dp = 24.dp,
    track: Color? = null,
) {
    val colors = rememberCustomiseColors()
    val trackColor = track ?: colors.card
    val count = options.size.coerceAtLeast(1)
    val slide = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = MotionGroup.TABS.spring(dampingRatio = 0.82f, stiffness = 520f),
        label = "miniSegment",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth(1f / count)
                .fillMaxHeight()
                .graphicsLayer { translationX = slide.value * size.width }
                .clip(RoundedCornerShape(50))
                .background(colors.ink),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { index, label ->
                val color by animateColorAsState(
                    targetValue = if (index == selectedIndex) colors.inkInverse else colors.ink,
                    animationSpec = MotionGroup.TABS.tween(160),
                    label = "miniSegmentText",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled,
                        ) { onSelect(index) },
                ) {
                    Text(label, style = PillTextStyle, color = color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun CustomiseSliderCard(
    title: String,
    startLabel: String,
    endLabel: String,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    enabled: Boolean = true,
    onDone: () -> Unit = {},
) {
    val colors = rememberCustomiseColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SliderCardShape)
            .background(colors.card)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(start = CardTextInset, end = CardTextInset, top = 16.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(text = title, style = SliderTitleStyle, color = colors.ink, modifier = Modifier.weight(1f))
            if (valueText != null) {
                Text(text = valueText, style = SliderTitleStyle, color = colors.ink.copy(alpha = 0.7f))
            }
        }
        Spacer(Modifier.height(4.dp))
        BareSlider(
            fraction = fraction,
            onFractionChange = onFractionChange,
            enabled = enabled,
            ink = colors.ink,
            onDone = onDone,
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(startLabel, style = SmallLabelStyle, color = colors.ink.copy(alpha = 0.5f))
            Text(endLabel, style = SmallLabelStyle, color = colors.ink.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun BareSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    enabled: Boolean,
    ink: Color,
    onDone: () -> Unit,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val shown = fraction.coerceIn(0f, 1f)
    val currentShown by rememberUpdatedState(shown)
    val currentOnChange by rememberUpdatedState(onFractionChange)
    val currentOnDone by rememberUpdatedState(onDone)

    fun updateFromX(x: Float) {
        currentOnChange((x / widthPx).coerceIn(0f, 1f))
    }

    var dragX by remember { mutableFloatStateOf(0f) }
    val dragState = rememberDraggableState { delta ->
        dragX += delta
        updateFromX(dragX)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    updateFromX(offset.x)
                    currentOnDone()
                }
            }
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = { dragX = currentShown * widthPx },
                onDragStopped = { currentOnDone() },
            ),
    ) {
        val y = size.height / 2f
        val stroke = 3.dp.toPx()
        val start = stroke / 2f
        val end = size.width - stroke / 2f
        drawLine(ink.copy(alpha = 0.2f), Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
        drawLine(ink, Offset(start, y), Offset(start + (end - start) * shown, y), stroke, StrokeCap.Round)
    }
}

@Composable
private fun RoundingSwatch(radiusPx: Float, arcColor: Color, modifier: Modifier) {
    val path = remember { Path() }
    val strokeWidthPx = with(LocalDensity.current) { 4.5.dp.toPx() }
    val stroke = remember(strokeWidthPx) { Stroke(width = strokeWidthPx, cap = StrokeCap.Round) }
    Canvas(modifier = modifier) {
        val r = radiusPx.coerceIn(0f, MaxUiCornerRadiusPx).dp.toPx()
        val left = size.width - SwatchWidth.toPx()
        val bottom = SwatchHeight.toPx()
        drawRoundRect(
            color = SwatchColor,
            topLeft = Offset(left, -r),
            size = Size(size.width - left + r, bottom + r),
            cornerRadius = CornerRadius(r, r),
        )

        val gap = ArcGap.toPx()
        val tail = ArcTail.toPx()
        val arcR = r + gap
        val x = left - gap
        val y = bottom + gap
        path.reset()
        path.moveTo(x, y - arcR - tail)
        path.lineTo(x, y - arcR)
        path.arcTo(
            rect = Rect(left = x, top = y - arcR * 2f, right = x + arcR * 2f, bottom = y),
            startAngleDegrees = 180f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )
        path.lineTo(x + arcR + tail, y)
        drawPath(path = path, color = arcColor, style = stroke)
    }
}

@Composable
private fun BlurPreview(
    blurEnabled: Boolean,
    progressiveBlur: Boolean,
    blurQuality: BlurQuality,
    blurStrengthPx: Float,
) {
    val qualityMultiplier = when (blurQuality) {
        BlurQuality.LOW -> 0.55f
        BlurQuality.MEDIUM -> 0.8f
        BlurQuality.HIGH -> 1f
    }
    val effectiveRadius = if (!blurEnabled) 0f else (blurStrengthPx * 0.65f * qualityMultiplier)
    Box(Modifier.fillMaxSize()) {
        // Base mini-page
        BlurPreviewPage(Modifier.fillMaxSize())

        // Blurred top header overlay
        if (blurEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveRadius > 0.5f) {
                            renderEffect = BlurEffectCache.get(effectiveRadius, Shader.TileMode.CLAMP)
                        }
                        clip = true
                    },
            ) {
                BlurPreviewPage(Modifier.fillMaxSize())
            }
        }
        // Progressive or flat tint scrim over top bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(
                    if (progressiveBlur && blurEnabled) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.42f),
                            0.65f to Color.Black.copy(alpha = 0.14f),
                            1f to Color.Transparent,
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (blurEnabled) 0.34f else 0.55f),
                            1f to Color.Black.copy(alpha = if (blurEnabled) 0.24f else 0.55f),
                        )
                    }
                ),
        )
        // Top header chrome dots
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 9.dp, end = 9.dp, top = 12.dp),
        ) {
            Box(Modifier.size(13.dp).background(Color.White.copy(alpha = 0.85f), CircleShape))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(width = 16.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.8f)),
            )
        }
    }
}

@Composable
private fun BlurPreviewPage(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Color(0xFF1D1D20))
        val side = 9.dp.toPx()
        drawRoundRect(
            brush = PreviewArt,
            topLeft = Offset(side, 6.dp.toPx()),
            size = Size(size.width - side * 2, 64.dp.toPx()),
            cornerRadius = CornerRadius(10.dp.toPx()),
        )
        var y = 78.dp.toPx()
        repeat(4) { row ->
            if (row == 3) {
                drawRoundRect(
                    brush = PreviewTile,
                    topLeft = Offset(side, y),
                    size = Size(14.dp.toPx(), 14.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            } else {
                drawRoundRect(
                    color = Bone,
                    topLeft = Offset(side, y),
                    size = Size(14.dp.toPx(), 14.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }
            drawRoundRect(
                color = Color.White.copy(alpha = 0.6f),
                topLeft = Offset(side + 19.dp.toPx(), y + 2.dp.toPx()),
                size = Size(38.dp.toPx(), 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
            drawRoundRect(
                color = BoneDim,
                topLeft = Offset(side + 19.dp.toPx(), y + 8.dp.toPx()),
                size = Size(24.dp.toPx(), 3.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )
            y += 20.dp.toPx()
        }
    }
}

@Composable
private fun AnimationPreview(enabled: Boolean) {
    val travel = remember { Animatable(0f) }
    LaunchedEffect(enabled) {
        var target = 1f
        while (true) {
            if (enabled) {
                travel.animateTo(target, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
            } else {
                travel.snapTo(target)
            }
            delay(650)
            target = 1f - target
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.Center)
                .offset(y = (-14).dp)
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(2.dp)
                .background(BoneDim, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val span = (PreviewWidth - 20.dp - PreviewDot).toPx()
                    IntOffset((10.dp.toPx() + travel.value * span).roundToInt(), (-14).dp.roundToPx())
                }
                .size(PreviewDot)
                .background(Color.White, CircleShape),
        )
    }
}
