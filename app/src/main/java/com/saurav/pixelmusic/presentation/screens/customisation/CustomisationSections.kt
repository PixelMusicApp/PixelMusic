package com.saurav.pixelmusic.presentation.screens.customisation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.presentation.components.LocalSmoothDismiss
import com.saurav.pixelmusic.presentation.components.SmoothModalBottomSheet
import com.saurav.pixelmusic.presentation.screens.SettingsItem
import com.saurav.pixelmusic.ui.blur.BlurQuality
import com.saurav.pixelmusic.ui.blur.DefaultBlurQuality
import com.saurav.pixelmusic.ui.liquidglass.LiquidGlassSwitch
import com.saurav.pixelmusic.ui.motion.AnimationSpeeds
import com.saurav.pixelmusic.ui.motion.DefaultUiAnimationSpeed
import com.saurav.pixelmusic.ui.motion.DefaultUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.MaxUiAnimationSpeed
import com.saurav.pixelmusic.ui.motion.MaxUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.MinUiAnimationSpeed
import com.saurav.pixelmusic.ui.motion.MinUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.MotionCurves
import com.saurav.pixelmusic.ui.motion.MotionGroup
import com.saurav.pixelmusic.ui.motion.animationSpeedLabel
import com.saurav.pixelmusic.ui.motion.spring
import com.saurav.pixelmusic.ui.motion.tween
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlin.math.abs
import kotlin.math.roundToInt

internal val CardShape = RoundedCornerShape(22.dp)
internal val SliderCardShape = RoundedCornerShape(20.dp)
internal val PillShape = RoundedCornerShape(14.dp)
private val GroupTopShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val GroupBottomShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)

internal val PreviewArt = Brush.linearGradient(
    listOf(Color(0xFFF28BA8), Color(0xFF8C9EF2), Color(0xFFF2A46B))
)
internal val PreviewTile = Brush.linearGradient(
    listOf(Color(0xFF6BD9C4), Color(0xFFB98CF2))
)

internal val CardLabelStyle = TextStyle(
    fontFamily = GoogleSansRounded,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 18.sp,
    letterSpacing = (-0.01).em,
)
internal val CardValueStyle = TextStyle(
    fontFamily = GoogleSansRounded,
    fontWeight = FontWeight.Bold,
    fontSize = 30.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.03).em,
)
internal val PillTextStyle = TextStyle(
    fontFamily = GoogleSansRounded,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
)
internal val CaptionStyle = TextStyle(
    fontFamily = GoogleSansRounded,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
)
internal val SmallLabelStyle = TextStyle(
    fontFamily = GoogleSansRounded,
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlurSettingsRow(
    blurEnabled: Boolean,
    progressiveBlur: Boolean,
    blurQuality: BlurQuality,
    blurStrengthPx: Float,
    onBlurEnabledChange: (Boolean) -> Unit,
    onProgressiveBlurChange: (Boolean) -> Unit,
    onBlurQualityChange: (BlurQuality) -> Unit,
    onBlurStrengthChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }

    val qualityLabel = when (blurQuality) {
        BlurQuality.LOW -> "Low"
        BlurQuality.MEDIUM -> "Medium"
        BlurQuality.HIGH -> "High"
    }
    val subtitle = if (!blurEnabled) {
        "Off"
    } else {
        val mode = if (progressiveBlur) "Progressive" else "Uniform"
        "$mode · $qualityLabel · ${blurStrengthPx.roundToInt()}px"
    }

    SettingsItem(
        title = "Blur & Progressive Blur",
        subtitle = subtitle,
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.rounded_blur_on_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
            )
        },
        trailingIcon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = { showSheet = true },
    )

    if (showSheet) {
        SmoothModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            BlurSettingsSheetContent(
                blurEnabled = blurEnabled,
                progressiveBlur = progressiveBlur,
                blurQuality = blurQuality,
                blurStrengthPx = blurStrengthPx,
                onBlurEnabledChange = onBlurEnabledChange,
                onProgressiveBlurChange = onProgressiveBlurChange,
                onBlurQualityChange = onBlurQualityChange,
                onBlurStrengthChange = onBlurStrengthChange,
                onReset = onReset,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotionSettingsRow(
    removeAnimationsEnabled: Boolean,
    animationSpeed: Float,
    onRemoveAnimationsChange: (Boolean) -> Unit,
    onAnimationSpeedChange: (Float) -> Unit,
    onOpenCurves: () -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }

    val animationsEnabled = !removeAnimationsEnabled
    val subtitle = if (!animationsEnabled) {
        "Animations off (Remove animations active)"
    } else {
        "Speed ${animationSpeedLabel(animationSpeed)} · Motion curves"
    }

    SettingsItem(
        title = "Animations & Motion",
        subtitle = subtitle,
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.rounded_speed_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
            )
        },
        trailingIcon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = { showSheet = true },
    )

    if (showSheet) {
        SmoothModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            val smoothDismiss = LocalSmoothDismiss.current
            MotionSettingsSheetContent(
                animationsEnabled = animationsEnabled,
                animationSpeed = animationSpeed,
                onAnimationsEnabledChange = { enabled -> onRemoveAnimationsChange(!enabled) },
                onAnimationSpeedChange = onAnimationSpeedChange,
                onOpenCurves = {
                    smoothDismiss {
                        showSheet = false
                        onOpenCurves()
                    }
                },
            )
        }
    }
}

@Composable
private fun BlurSettingsSheetContent(
    blurEnabled: Boolean,
    progressiveBlur: Boolean,
    blurQuality: BlurQuality,
    blurStrengthPx: Float,
    onBlurEnabledChange: (Boolean) -> Unit,
    onProgressiveBlurChange: (Boolean) -> Unit,
    onBlurQualityChange: (BlurQuality) -> Unit,
    onBlurStrengthChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var sliderBlurPx by remember { mutableFloatStateOf(blurStrengthPx) }
    var isDraggingBlur by remember { mutableStateOf(false) }
    LaunchedEffect(blurStrengthPx) {
        if (!isDraggingBlur) sliderBlurPx = blurStrengthPx
    }
    var lastTick by remember { mutableIntStateOf((blurStrengthPx / 5f).roundToInt()) }
    val canReset = !blurEnabled || !progressiveBlur || blurQuality != DefaultBlurQuality ||
        abs(sliderBlurPx - DefaultUiBlurStrengthPx) >= 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Blur & Progressive Blur",
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Softly blurs headers behind scrolling content across PixelMusic",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isDraggingBlur = false
                    sliderBlurPx = DefaultUiBlurStrengthPx
                    lastTick = (DefaultUiBlurStrengthPx / 5f).roundToInt()
                    onReset()
                },
                enabled = canReset,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset blur settings",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Grouped M3 Expressive toggle cards
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            PmSheetSwitchCard(
                title = "Enable Header Blur",
                subtitle = "Apply frosted backdrop blur behind top bars",
                checked = blurEnabled,
                onCheckedChange = onBlurEnabledChange,
                shape = GroupTopShape,
            )
            PmSheetSwitchCard(
                title = "Progressive Blur",
                subtitle = "Smoothly fade blur from the top edge down into the page",
                checked = progressiveBlur,
                onCheckedChange = onProgressiveBlurChange,
                enabled = blurEnabled,
                shape = GroupBottomShape,
            )
        }

        // Grouped M3 Expressive quality & strength controls
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Surface(
                shape = GroupTopShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (blurEnabled) 1f else 0.48f },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Blur Quality",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MiniSegmented(
                        options = listOf("Low", "Medium", "High"),
                        selectedIndex = blurQuality.ordinal,
                        onSelect = { onBlurQualityChange(BlurQuality.entries[it]) },
                        enabled = blurEnabled,
                        height = 38.dp,
                    )
                }
            }

            PmExpressiveSliderCard(
                title = "Blur Strength",
                valueText = "${sliderBlurPx.roundToInt()}px",
                startLabel = "${MinUiBlurStrengthPx.roundToInt()}px",
                endLabel = "${MaxUiBlurStrengthPx.roundToInt()}px",
                value = sliderBlurPx,
                valueRange = MinUiBlurStrengthPx..MaxUiBlurStrengthPx,
                onValueChange = { next ->
                    isDraggingBlur = true
                    sliderBlurPx = next
                    val tick = (next / 5f).roundToInt()
                    if (tick != lastTick) {
                        lastTick = tick
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onValueChangeFinished = {
                    isDraggingBlur = false
                    val committed = sliderBlurPx.roundToInt().toFloat()
                        .coerceIn(MinUiBlurStrengthPx, MaxUiBlurStrengthPx)
                    sliderBlurPx = committed
                    onBlurStrengthChange(committed)
                },
                enabled = blurEnabled,
                shape = GroupBottomShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun MotionSettingsSheetContent(
    animationsEnabled: Boolean,
    animationSpeed: Float,
    onAnimationsEnabledChange: (Boolean) -> Unit,
    onAnimationSpeedChange: (Float) -> Unit,
    onOpenCurves: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val presets = AnimationSpeeds
    var sliderSpeed by remember { mutableFloatStateOf(animationSpeed) }
    var isDraggingSpeed by remember { mutableStateOf(false) }
    LaunchedEffect(animationSpeed) {
        if (!isDraggingSpeed) sliderSpeed = animationSpeed
    }
    var lastQuarterTick by remember { mutableIntStateOf((animationSpeed * 4f).roundToInt()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Animations & Motion",
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (abs(sliderSpeed - 1f) < 0.01f) {
                        "Follows your device's animation speed"
                    } else {
                        "Scales on top of your device's animation speed"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isDraggingSpeed = false
                    sliderSpeed = DefaultUiAnimationSpeed
                    lastQuarterTick = (DefaultUiAnimationSpeed * 4f).roundToInt()
                    onAnimationSpeedChange(DefaultUiAnimationSpeed)
                },
                enabled = animationsEnabled && abs(sliderSpeed - DefaultUiAnimationSpeed) >= 0.01f,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset animation speed",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Grouped M3 Expressive master toggle + smooth speed control
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            PmSheetSwitchCard(
                title = "Animations",
                subtitle = "Master switch synced with Remove animations in Performance & Battery",
                checked = animationsEnabled,
                onCheckedChange = onAnimationsEnabledChange,
                shape = GroupTopShape,
            )

            Surface(
                shape = GroupBottomShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (animationsEnabled) 1f else 0.48f },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Animation Speed",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = if (animationsEnabled) animationSpeedLabel(sliderSpeed) else "Off",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Slider(
                        value = sliderSpeed.coerceIn(MinUiAnimationSpeed, MaxUiAnimationSpeed),
                        onValueChange = { raw ->
                            isDraggingSpeed = true
                            sliderSpeed = raw.coerceIn(MinUiAnimationSpeed, MaxUiAnimationSpeed)
                            val quarterTick = (sliderSpeed * 4f).roundToInt()
                            if (quarterTick != lastQuarterTick) {
                                lastQuarterTick = quarterTick
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onValueChangeFinished = {
                            isDraggingSpeed = false
                            val committed = ((sliderSpeed * 20f).roundToInt() / 20f)
                                .coerceIn(MinUiAnimationSpeed, MaxUiAnimationSpeed)
                            sliderSpeed = committed
                            onAnimationSpeedChange(committed)
                        },
                        valueRange = MinUiAnimationSpeed..MaxUiAnimationSpeed,
                        enabled = animationsEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "0.25x (slower)",
                            style = SmallLabelStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "2x (faster)",
                            style = SmallLabelStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presets.forEach { stop ->
                            val selected = abs(stop - sliderSpeed) < 0.025f
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                animationSpec = tween(150),
                                label = "speedChipBg",
                            )
                            val fgColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = tween(150),
                                label = "speedChipFg",
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(bgColor)
                                    .clickable(enabled = animationsEnabled) {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isDraggingSpeed = false
                                            sliderSpeed = stop
                                            lastQuarterTick = (stop * 4f).roundToInt()
                                            onAnimationSpeedChange(stop)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = animationSpeedLabel(stop),
                                    style = PillTextStyle,
                                    color = fgColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Animation Curves entry card
        MotionCurvesCard(
            onClick = onOpenCurves,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
internal fun PmSheetSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    shape: Shape = SliderCardShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = shape,
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .clip(shape)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PmNativeSwitch(
                checked = checked,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(it)
                },
                enabled = enabled,
            )
        }
    }
}

@Composable
internal fun PmNativeSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    LiquidGlassSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        thumbContent = {
            AnimatedContent(
                targetState = checked,
                transitionSpec = { fadeIn(tween(100)) togetherWith fadeOut(tween(100)) },
                label = "pm_look_switch_thumb",
            ) { isChecked ->
                Icon(
                    imageVector = if (isChecked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedIconColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurface,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            uncheckedIconColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    )
}

@Composable
internal fun PmExpressiveSliderCard(
    title: String,
    startLabel: String,
    endLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    enabled: Boolean = true,
    shape: Shape = SliderCardShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Surface(
        shape = shape,
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (valueText != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                enabled = enabled,
                onValueChangeFinished = onValueChangeFinished,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = startLabel,
                    style = SmallLabelStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = endLabel,
                    style = SmallLabelStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun MiniSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
    height: Dp = 34.dp,
    track: Color? = null,
) {
    val trackColor = track ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val activeBg = MaterialTheme.colorScheme.primary
    val activeFg = MaterialTheme.colorScheme.onPrimary
    val inactiveFg = MaterialTheme.colorScheme.onSurfaceVariant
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
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth(1f / count)
                .fillMaxHeight()
                .graphicsLayer { translationX = slide.value * size.width }
                .clip(RoundedCornerShape(50))
                .background(activeBg),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { index, label ->
                val color by animateColorAsState(
                    targetValue = if (index == selectedIndex) activeFg else inactiveFg,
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
internal fun MotionCurvesCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val ink = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = CardShape,
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Animation Curves",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurface,
                    )
                    Text(
                        text = "Fine-tune springs and easing per UI element",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MotionGroup.entries.forEach { group ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Spacer(
                            Modifier
                                .size(width = 30.dp, height = 22.dp)
                                .curveLine(MotionCurves[group], ink)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = group.title,
                            style = SmallLabelStyle,
                            color = onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
