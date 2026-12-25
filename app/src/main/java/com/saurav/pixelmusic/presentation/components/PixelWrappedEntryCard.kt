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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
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
    round: Float = 100f
): TextStyle {
    return remember(fontSize, weight, width, round) {
        val family = FontFamily(
            Font(
                resId = R.font.gflex_variable,
                weight = FontWeight(weight.coerceIn(100, 1000)),
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight.coerceIn(100, 1000)),
                    FontVariation.Setting("wdth", width.coerceIn(50f, 150f)),
                    FontVariation.Setting("ROND", round.coerceIn(0f, 100f))
                )
            )
        )
        TextStyle(
            fontFamily = family,
            fontSize = fontSize,
            fontWeight = FontWeight(weight.coerceIn(100, 1000)),
            letterSpacing = (-0.02).em,
            lineHeight = (fontSize.value * 1.08f).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }
}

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
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pw_badge_angle"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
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
                .graphicsLayer { rotationZ = rotation }
                .clip(cookieShape)
                .background(containerColor)
        )
        Text(
            text = "W",
            style = wStyle,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.align(Alignment.Center)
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
        label = "pw_entry_press"
    )
    val shape = remember {
        AbsoluteSmoothCornerShape(
            cornerRadiusTL = 36.dp,
            smoothnessAsPercentTR = 60,
            cornerRadiusTR = 36.dp,
            smoothnessAsPercentTL = 60,
            cornerRadiusBR = 36.dp,
            smoothnessAsPercentBL = 60,
            cornerRadiusBL = 36.dp,
            smoothnessAsPercentBR = 60
        )
    }

    val infinite = rememberInfiniteTransition(label = "pw_corner_blob")
    val blobAngle by if (!reducedMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pw_corner_angle"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }
    val blobShape = MaterialShapes.Cookie7Sided.toShape()
    val brandStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 23.sp,
        weight = 860,
        width = 124f,
        round = 100f
    )
    val subtitleStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 14.sp,
        weight = if (showReadyDot) 720 else 560,
        width = 106f,
        round = 100f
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
            // Subtle rotating scalloped blob in top-right corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 38.dp, y = (-34).dp)
                    .size(132.dp)
                    .graphicsLayer { rotationZ = blobAngle }
                    .clip(blobShape)
                    .background(contentColor.copy(alpha = 0.11f))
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
                        Text(
                            text = subtitle,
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
        round = 100f
    )
    val labelStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 12.sp,
        weight = 600,
        width = 104f,
        round = 100f
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(contentColor.copy(alpha = 0.11f))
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
