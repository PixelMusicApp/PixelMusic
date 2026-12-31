@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalTextApi::class)

package com.saurav.pixelmusic.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.wrapped.WrappedFontStyle
import com.saurav.pixelmusic.data.wrapped.WrappedTeaser
import com.saurav.pixelmusic.utils.AppAnimationManager
import java.text.NumberFormat
import java.util.Locale
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

@Composable
internal fun rememberPixelWrappedDisplayStyle(
    fontSize: TextUnit,
    weight: Int = 860,
    width: Float = 122f,
    round: Float = 100f,
    isItalic: Boolean = false,
    letterSpacingEm: Float = -0.02f
): TextStyle {
    return remember(fontSize, weight, width, round, isItalic, letterSpacingEm) {
        val safeWeight = weight.coerceIn(100, 1000)
        val safeWidth = width.coerceIn(50f, 150f)
        val safeRound = round.coerceIn(0f, 100f)
        val family = FontFamily(
            Font(
                resId = R.font.gflex_variable,
                weight = FontWeight(safeWeight),
                style = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(safeWeight),
                    FontVariation.Setting("wdth", safeWidth),
                    FontVariation.Setting("ROND", safeRound)
                )
            )
        )
        TextStyle(
            fontFamily = family,
            fontSize = fontSize,
            fontWeight = FontWeight(safeWeight),
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            letterSpacing = letterSpacingEm.em,
            lineHeight = (fontSize.value * 1.06f).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }
}

@Composable
internal fun rememberWrappedFontStyle(
    style: WrappedFontStyle,
    baseSizeSp: Float
): TextStyle = rememberPixelWrappedDisplayStyle(
    fontSize = (baseSizeSp * style.sizeScale).sp,
    weight = style.weightAxis,
    width = style.widthAxis,
    round = style.roundAxis,
    isItalic = style.isItalic,
    letterSpacingEm = style.trackingEm
)

@Composable
fun formatWrappedNumber(value: Number): String {
    return remember(value) {
        NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)
    }
}

@Composable
fun PixelWrappedBadge(
    containerColor: Color,
    contentColor: Color,
    size: Dp = 56.dp,
    glyphSize: TextUnit = 26.sp,
    animateRotation: Boolean = true,
    showReadyDot: Boolean = false,
    readyDotRingColor: Color = Color.Transparent,
    readyDotColor: Color = contentColor,
    modifier: Modifier = Modifier
) {
    val reducedMotion = AppAnimationManager.isAnimationsRemoved
    val infinite = rememberInfiniteTransition(label = "pw_badge_rot")
    val rotation by if (animateRotation && !reducedMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 36_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pw_badge_angle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val pulse by if (animateRotation && !reducedMotion) {
        infinite.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pw_badge_pulse"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val wStyle = rememberPixelWrappedDisplayStyle(
        fontSize = glyphSize,
        weight = 880,
        width = 112f,
        round = 100f
    )

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = pulse
                    scaleY = pulse
                }
                .clip(cookieShape)
                .background(containerColor)
        )
        Icon(
            painter = painterResource(R.drawable.pixelmusic_base_monochrome),
            contentDescription = "PixelMusic",
            tint = contentColor,
            modifier = Modifier
                .size(size * 0.56f)
                .align(Alignment.Center)
        )
        if (showReadyDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(readyDotRingColor)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(readyDotColor)
            )
        }
    }
}

@Composable
fun PixelWrappedEntryCard(
    teaser: WrappedTeaser?,
    subtitle: String,
    showReadyDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    readyDotColor: Color = MaterialTheme.colorScheme.primary
) {
    val reducedMotion = AppAnimationManager.isAnimationsRemoved
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "statsEntryPress"
    )
    // Exact 40dp smooth corner shape from base.apk q1c.o
    val shape = remember {
        AbsoluteSmoothCornerShape(
            cornerRadiusTL = 40.dp,
            smoothnessAsPercentTR = 60,
            cornerRadiusTR = 40.dp,
            smoothnessAsPercentTL = 60,
            cornerRadiusBR = 40.dp,
            smoothnessAsPercentBL = 60,
            cornerRadiusBL = 40.dp,
            smoothnessAsPercentBR = 60
        )
    }

    val infinite = rememberInfiniteTransition(label = "pw_corner_blob")
    val blobAngle by if (!reducedMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pw_corner_angle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val blobShape = MaterialShapes.Cookie7Sided.toShape()
    val brandStyle = rememberWrappedFontStyle(
        style = WrappedFontStyle.BUBBLE,
        baseSizeSp = 22f
    )
    val subtitleStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 14.sp,
        weight = if (showReadyDot) 720 else 560,
        width = 106f,
        round = 100f,
        letterSpacingEm = 0f
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        interactionSource = interactionSource,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Exact 132dp morphing scalloped blob at (+44dp, -40dp) from base.apk ifd
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 44.dp, y = (-40).dp)
                    .size(132.dp)
                    .graphicsLayer { rotationZ = blobAngle }
                    .clip(blobShape)
                    .background(contentColor.copy(alpha = 0.12f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelWrappedBadge(
                        containerColor = contentColor,
                        contentColor = containerColor,
                        size = 56.dp,
                        glyphSize = 26.sp,
                        animateRotation = true,
                        showReadyDot = showReadyDot,
                        readyDotRingColor = containerColor,
                        readyDotColor = readyDotColor
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "PixelWrapped",
                            style = brandStyle,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val resolvedSubtitle = if (teaser != null && teaser.period.isBaking && !teaser.isReady) {
                            "Baking ${teaser.period.label} · ${teaser.period.unlockDateLabel()}"
                        } else {
                            subtitle
                        }
                        Text(
                            text = resolvedSubtitle,
                            style = subtitleStyle,
                            color = if (showReadyDot) contentColor else contentColor.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(contentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open PixelWrapped",
                            tint = containerColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (teaser != null) {
                    if (teaser.period.isBaking && !teaser.isReady) {
                        val progress = remember(teaser.period.id) { teaser.period.bakingProgress() }
                        val daysLeft = remember(teaser.period.id) { teaser.period.daysUntilUnlock() }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(contentColor.copy(alpha = 0.10f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Baking your ${teaser.period.shortLabel} recap",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = contentColor
                                )
                                Text(
                                    text = "${daysLeft}d left",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor.copy(alpha = 0.82f)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(contentColor.copy(alpha = 0.18f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(contentColor)
                                )
                            }
                        }
                    } else {
                        PixelWrappedStatsStrip(
                            minutes = teaser.minutes,
                            activeDays = teaser.activeDays,
                            uniqueSongs = teaser.uniqueSongs,
                            contentColor = contentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PixelWrappedStatsStrip(
    minutes: Long,
    activeDays: Int,
    uniqueSongs: Int,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val valueStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 18.sp,
        weight = 780,
        width = 106f,
        round = 100f,
        letterSpacingEm = 0f
    )
    val labelStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 12.sp,
        weight = 600,
        width = 104f,
        round = 100f,
        letterSpacingEm = 0f
    )

    // Exact RoundedCornerShape(24.dp), onContainer alpha 0.10f, pad 8dp/10dp from base.apk q1c.h
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(contentColor.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WrappedStripStatItem(
            value = formatWrappedNumber(minutes),
            label = "minutes",
            valueStyle = valueStyle,
            labelStyle = labelStyle,
            contentColor = contentColor,
            modifier = Modifier.weight(1f)
        )
        WrappedStripStatItem(
            value = formatWrappedNumber(activeDays),
            label = if (activeDays == 1) "active day" else "active days",
            valueStyle = valueStyle,
            labelStyle = labelStyle,
            contentColor = contentColor,
            modifier = Modifier.weight(1f)
        )
        WrappedStripStatItem(
            value = formatWrappedNumber(uniqueSongs),
            label = if (uniqueSongs == 1) "song" else "songs",
            valueStyle = valueStyle,
            labelStyle = labelStyle,
            contentColor = contentColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun WrappedStripStatItem(
    value: String,
    label: String,
    valueStyle: TextStyle,
    labelStyle: TextStyle,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = valueStyle,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = labelStyle,
            color = contentColor.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
