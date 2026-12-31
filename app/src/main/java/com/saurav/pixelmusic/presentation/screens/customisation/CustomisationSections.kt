package com.saurav.pixelmusic.presentation.screens.customisation

import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.saurav.pixelmusic.ui.blur.BlurEffectCache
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
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

internal val CardShape = RoundedCornerShape(22.dp)
internal val SliderCardShape = RoundedCornerShape(20.dp)
internal val PillShape = RoundedCornerShape(14.dp)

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
    var lastTick by remember { mutableIntStateOf((blurStrengthPx / 5f).roundToInt()) }
    val canReset = !blurEnabled || !progressiveBlur || blurQuality != DefaultBlurQuality ||
        abs(blurStrengthPx - DefaultUiBlurStrengthPx) >= 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    onReset()
                    lastTick = (DefaultUiBlurStrengthPx / 5f).roundToInt()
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

        // PixelMusic theme-aware live phone mockup
        PmBlurLiveMockup(
            blurEnabled = blurEnabled,
            progressiveBlur = progressiveBlur,
            blurQuality = blurQuality,
            blurStrengthPx = blurStrengthPx,
        )

        // Master blur switch
        PmSheetSwitchCard(
            title = "Enable Header Blur",
            subtitle = "Apply frosted backdrop blur behind top bars",
            checked = blurEnabled,
            onCheckedChange = onBlurEnabledChange,
        )

        // Progressive blur switch
        PmSheetSwitchCard(
            title = "Progressive Blur",
            subtitle = "Smoothly fade blur from the top edge down into the page",
            checked = progressiveBlur,
            onCheckedChange = onProgressiveBlurChange,
            enabled = blurEnabled,
        )

        // Blur quality segmented selector
        Surface(
            shape = SliderCardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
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
                    height = 36.dp,
                )
            }
        }

        // Blur strength expressive slider
        PmExpressiveSliderCard(
            title = "Blur Strength",
            valueText = "${blurStrengthPx.roundToInt()}px",
            startLabel = "${MinUiBlurStrengthPx.roundToInt()}px",
            endLabel = "${MaxUiBlurStrengthPx.roundToInt()}px",
            value = blurStrengthPx,
            valueRange = MinUiBlurStrengthPx..MaxUiBlurStrengthPx,
            onValueChange = { next ->
                val tick = (next / 5f).roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onBlurStrengthChange(next)
            },
            enabled = blurEnabled,
        )

        Spacer(Modifier.height(12.dp))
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
    var lastQuarterTick by remember { mutableIntStateOf((animationSpeed * 4f).roundToInt()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    text = if (animationSpeed == 1f) {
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
                    onAnimationSpeedChange(DefaultUiAnimationSpeed)
                },
                enabled = animationsEnabled && abs(animationSpeed - DefaultUiAnimationSpeed) >= 0.01f,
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

        // PixelMusic theme-aware live motion mockup
        PmMotionLiveMockup(
            animationsEnabled = animationsEnabled,
            animationSpeed = animationSpeed,
        )

        // Master animation toggle synced 1:1 with Performance & Battery -> Remove animations
        PmSheetSwitchCard(
            title = "Animations",
            subtitle = "Master switch synced with Remove animations in Performance & Battery",
            checked = animationsEnabled,
            onCheckedChange = onAnimationsEnabledChange,
        )

        // Speed slider + quick-pick chips (0.25x .. 3x)
        Surface(
            shape = SliderCardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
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
                            text = if (animationsEnabled) animationSpeedLabel(animationSpeed) else "Off",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Slider(
                    value = animationSpeed.coerceIn(MinUiAnimationSpeed, MaxUiAnimationSpeed),
                    onValueChange = { raw ->
                        val snapped = ((raw * 20f).roundToInt() / 20f)
                            .coerceIn(MinUiAnimationSpeed, MaxUiAnimationSpeed)
                        if (abs(snapped - animationSpeed) >= 0.005f) {
                            val quarterTick = (snapped * 4f).roundToInt()
                            if (quarterTick != lastQuarterTick) {
                                lastQuarterTick = quarterTick
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onAnimationSpeedChange(snapped)
                        }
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
                        val selected = abs(stop - animationSpeed) < 0.01f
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

        // Animation Curves entry card
        MotionCurvesCard(onClick = onOpenCurves)

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun PmSheetSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = SliderCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .clip(SliderCardShape)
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
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Surface(
        shape = SliderCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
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
internal fun MotionCurvesCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = SliderCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(SliderCardShape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Animation Curves",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface,
                    modifier = Modifier.weight(1f),
                )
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

@Composable
private fun PmBlurLiveMockup(
    blurEnabled: Boolean,
    progressiveBlur: Boolean,
    blurQuality: BlurQuality,
    blurStrengthPx: Float,
) {
    val surfaceBg = MaterialTheme.colorScheme.surface
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val qualityMultiplier = when (blurQuality) {
        BlurQuality.LOW -> 0.55f
        BlurQuality.MEDIUM -> 0.8f
        BlurQuality.HIGH -> 1f
    }
    val effectiveRadius = if (!blurEnabled) 0f else (blurStrengthPx * 0.65f * qualityMultiplier)

    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            // PixelMusic mini screen frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(surfaceBg),
            ) {
                PmBlurMockupContent(
                    surfaceBg = surfaceBg,
                    cardColor = surfaceContainer,
                    primary = primary,
                    primaryContainer = primaryContainer,
                    onSurface = onSurface,
                    onSurfaceVariant = onSurfaceVariant,
                    modifier = Modifier.fillMaxSize(),
                )

                // Top blurred header layer
                if (blurEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .graphicsLayer {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveRadius > 0.5f) {
                                    renderEffect = BlurEffectCache.get(effectiveRadius, Shader.TileMode.CLAMP)
                                }
                                clip = true
                            },
                    ) {
                        PmBlurMockupContent(
                            surfaceBg = surfaceBg,
                            cardColor = surfaceContainer,
                            primary = primary,
                            primaryContainer = primaryContainer,
                            onSurface = onSurface,
                            onSurfaceVariant = onSurfaceVariant,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Progressive or flat header scrim matching PixelMusic's surface
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(
                            if (progressiveBlur && blurEnabled) {
                                Brush.verticalGradient(
                                    0f to surfaceBg.copy(alpha = 0.72f),
                                    0.58f to surfaceBg.copy(alpha = 0.28f),
                                    1f to Color.Transparent,
                                )
                            } else {
                                Brush.verticalGradient(
                                    0f to surfaceBg.copy(alpha = if (blurEnabled) 0.54f else 0.92f),
                                    1f to surfaceBg.copy(alpha = if (blurEnabled) 0.42f else 0.86f),
                                )
                            }
                        ),
                )

                // PM-style top bar chrome
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(onSurface.copy(alpha = 0.75f)),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "PixelMusic",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = if (!blurEnabled) "Off" else if (progressiveBlur) "Progressive" else "Uniform",
                            style = SmallLabelStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = onPrimaryContainer,
                        )
                    }
                }

                // PM floating mini-player pill at bottom
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(primaryContainer)
                        .padding(horizontal = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(PreviewArt),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(onPrimaryContainer.copy(alpha = 0.75f)),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun PmBlurMockupContent(
    surfaceBg: Color,
    cardColor: Color,
    primary: Color,
    primaryContainer: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawRect(surfaceBg)
        val pad = 12.dp.toPx()
        // Hero card sliding under the header
        drawRoundRect(
            brush = PreviewArt,
            topLeft = Offset(pad, 16.dp.toPx()),
            size = Size(size.width * 0.46f, 68.dp.toPx()),
            cornerRadius = CornerRadius(14.dp.toPx()),
        )
        drawRoundRect(
            brush = PreviewTile,
            topLeft = Offset(pad + size.width * 0.46f + 8.dp.toPx(), 16.dp.toPx()),
            size = Size(size.width - (pad * 2 + size.width * 0.46f + 8.dp.toPx()), 68.dp.toPx()),
            cornerRadius = CornerRadius(14.dp.toPx()),
        )
        // Track rows
        var y = 92.dp.toPx()
        repeat(2) { idx ->
            drawRoundRect(
                color = cardColor,
                topLeft = Offset(pad, y),
                size = Size(size.width - pad * 2, 24.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
            drawRoundRect(
                color = if (idx == 0) primary.copy(alpha = 0.45f) else primaryContainer,
                topLeft = Offset(pad + 6.dp.toPx(), y + 5.dp.toPx()),
                size = Size(14.dp.toPx(), 14.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(
                color = onSurface.copy(alpha = 0.55f),
                topLeft = Offset(pad + 26.dp.toPx(), y + 7.dp.toPx()),
                size = Size(84.dp.toPx(), 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
            drawRoundRect(
                color = onSurfaceVariant.copy(alpha = 0.35f),
                topLeft = Offset(pad + 26.dp.toPx(), y + 14.dp.toPx()),
                size = Size(48.dp.toPx(), 3.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )
            y += 28.dp.toPx()
        }
    }
}

@Composable
private fun PmMotionLiveMockup(
    animationsEnabled: Boolean,
    animationSpeed: Float,
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val surfaceBg = MaterialTheme.colorScheme.surface
    val surfaceContainerHighest = MaterialTheme.colorScheme.surfaceContainerHighest

    val travel = remember { Animatable(0f) }
    LaunchedEffect(animationsEnabled, animationSpeed) {
        var target = 1f
        while (true) {
            if (animationsEnabled) {
                travel.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = 0.65f,
                        stiffness = Spring.StiffnessLow,
                    ),
                )
            } else {
                travel.snapTo(target)
            }
            delay((650f / animationSpeed.coerceIn(MinUiAnimationSpeed, MaxUiAnimationSpeed)).roundToInt().toLong().coerceIn(220L, 1600L))
            target = 1f - target
        }
    }

    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .height(124.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(surfaceBg)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (animationsEnabled) "Live Motion Preview" else "Animations Disabled",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (animationsEnabled) animationSpeedLabel(animationSpeed) else "0x",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        color = primary,
                    )
                }

                // Spring track with PM mini-player pill sliding smoothly across
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(surfaceContainerHighest)
                        .padding(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.42f)
                            .graphicsLayer {
                                val maxTravel = (size.width / 0.42f) - size.width
                                translationX = travel.value * maxTravel
                            }
                            .clip(RoundedCornerShape(15.dp))
                            .background(primaryContainer),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(primary),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.5.dp))
                                    .background(onPrimaryContainer.copy(alpha = 0.7f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
