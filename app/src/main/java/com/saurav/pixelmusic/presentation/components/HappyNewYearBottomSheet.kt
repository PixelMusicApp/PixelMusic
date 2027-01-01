@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.saurav.pixelmusic.presentation.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import java.util.Calendar

/**
 * Lightweight persistence for the Happy New Year greeting bottom sheet.
 * Once the user taps the turn-off button, the sheet stays disabled across app restarts.
 */
object HappyNewYearSheetPrefs {
    private const val PREFS_NAME = "pixelmusic_seasonal_prefs"
    private const val KEY_DISABLED = "happy_new_year_sheet_disabled"

    fun isDisabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DISABLED, false)

    fun setDisabled(context: Context, disabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DISABLED, disabled)
            .apply()
    }

    fun shouldShow(context: Context): Boolean = !isDisabled(context)
}

private val NewYearSlowEaseOut = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

@Composable
fun HappyNewYearBottomSheet(
    onDismiss: () -> Unit,
    onTurnOff: () -> Unit
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val animationsRemoved = AppAnimationManager.isAnimationsRemoved
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val borealisController = rememberBorealisTapController()

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    var showPill by remember { mutableStateOf(animationsRemoved) }
    var showEmblem by remember { mutableStateOf(animationsRemoved) }
    var showTitle by remember { mutableStateOf(animationsRemoved) }
    var showMessage by remember { mutableStateOf(animationsRemoved) }
    var showActions by remember { mutableStateOf(animationsRemoved) }

    LaunchedEffect(animationsRemoved) {
        if (animationsRemoved) {
            showPill = true
            showEmblem = true
            showTitle = true
            showMessage = true
            showActions = true
            return@LaunchedEffect
        }
        delay(120L)
        showPill = true
        delay(140L)
        showEmblem = true
        delay(140L)
        borealisController.trigger(Offset(0.5f, 0.24f))
        showTitle = true
        delay(160L)
        showMessage = true
        delay(160L)
        showActions = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "new_year_ambient")
    val emblemFloatY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "new_year_float_y"
    )
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 34000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "new_year_halo_rot"
    )
    val accentRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "new_year_accent_rot"
    )

    val cookie12Shape = MaterialShapes.Cookie12Sided.toShape()
    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val cookie4Shape = MaterialShapes.Cookie4Sided.toShape()
    val messageCardShape = remember { AbsoluteSmoothCornerShape(24.dp, 60) }

    val energyAuraActive = isEnergyAuraActive()
    val useEnergyPill = energyAuraActive && canRenderEnergyPillShader()

    SmoothModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        slowAndSmooth = true,
        showEnergyAura = true
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .borealisTapContainer(
                    controller = borealisController,
                    durationMillis = 2250,
                    intensity = 1.05f,
                    surfaceWaveTint = colorScheme.primary
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. M3E Brand Pill
                AnimatedVisibility(
                    visible = showPill,
                    enter = fadeIn(tween(650, easing = NewYearSlowEaseOut)) +
                        slideInVertically(
                            initialOffsetY = { -it / 2 },
                            animationSpec = tween(700, easing = NewYearSlowEaseOut)
                        )
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.secondaryContainer.copy(alpha = 0.88f),
                        contentColor = colorScheme.onSecondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.pixelmusic_base_monochrome),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PixelMusic • New Year",
                                fontFamily = GoogleSansRounded,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Centerpiece M3E Cookie12Sided + EnergyShaderStage Hero
                AnimatedVisibility(
                    visible = showEmblem,
                    enter = fadeIn(tween(750, easing = NewYearSlowEaseOut)) +
                        scaleIn(
                            initialScale = 0.82f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessVeryLow
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(190.dp)
                            .graphicsLayer {
                                translationY = if (animationsRemoved) 0f else emblemFloatY
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Morphing AGSL EnergyShader aura behind the year cookie
                        EnergyShaderStage(
                            isGenerating = false,
                            modifier = Modifier.size(188.dp)
                        )

                        // Floating M3E Cookie4Sided accent (top-left)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 12.dp, y = 14.dp)
                                .size(30.dp)
                                .graphicsLayer {
                                    rotationZ = if (animationsRemoved) 0f else accentRotation
                                }
                                .clip(cookie4Shape)
                                .background(colorScheme.tertiaryContainer.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_auto_awesome_24),
                                contentDescription = null,
                                tint = colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        // Floating M3E Cookie9Sided accent (bottom-right)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-10).dp, y = (-14).dp)
                                .size(34.dp)
                                .graphicsLayer {
                                    rotationZ = if (animationsRemoved) 0f else -accentRotation * 0.7f
                                }
                                .clip(cookie9Shape)
                                .background(colorScheme.secondaryContainer.copy(alpha = 0.94f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_music_note_24),
                                contentDescription = null,
                                tint = colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Soft rotating outer M3E Cookie12Sided halo
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .graphicsLayer {
                                    rotationZ = if (animationsRemoved) 0f else haloRotation
                                }
                                .clip(cookie12Shape)
                                .background(colorScheme.primaryContainer.copy(alpha = 0.42f))
                        )

                        // Tappable centerpiece M3E Cookie12Sided badge
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .clip(cookie12Shape)
                                .borealisTapOnInteract(
                                    durationMillis = 1950,
                                    waveTint = colorScheme.onPrimaryContainer
                                )
                                .background(colorScheme.primaryContainer)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    borealisController.trigger(Offset(0.5f, 0.28f))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "$currentYear",
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 36.sp,
                                        lineHeight = 40.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. Expressive Headline
                AnimatedVisibility(
                    visible = showTitle,
                    enter = fadeIn(tween(720, easing = NewYearSlowEaseOut)) +
                        slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = tween(780, easing = NewYearSlowEaseOut)
                        )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Happy New Year, $currentYear",
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 27.sp,
                                lineHeight = 33.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "A fresh chapter, a brand new soundtrack",
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 4. Heartfelt Message Card
                AnimatedVisibility(
                    visible = showMessage,
                    enter = fadeIn(tween(760, easing = NewYearSlowEaseOut)) +
                        slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = tween(820, easing = NewYearSlowEaseOut)
                        )
                ) {
                    Surface(
                        shape = messageCardShape,
                        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                        contentColor = colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Here's to a year of late-night discoveries, timeless favorites, and the songs that turn ordinary moments into memories. Thank you for making PixelMusic part of your everyday rhythm — may $currentYear bring you calm mornings, joyful nights, and music that moves you.",
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 22.sp
                            ),
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // 5. Primary Energy+Borealis CTA & Turn Off Button
                AnimatedVisibility(
                    visible = showActions,
                    enter = fadeIn(tween(760, easing = NewYearSlowEaseOut)) +
                        slideInVertically(
                            initialOffsetY = { it / 2 },
                            animationSpec = tween(840, easing = NewYearSlowEaseOut)
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val ctaInteraction = remember { MutableInteractionSource() }
                        val ctaPressed by ctaInteraction.collectIsPressedAsState()
                        val ctaScale by animateFloatAsState(
                            targetValue = if (ctaPressed) 0.96f else 1f,
                            animationSpec = spring(
                                dampingRatio = 0.65f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "new_year_cta_scale"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .graphicsLayer {
                                    scaleX = ctaScale
                                    scaleY = ctaScale
                                }
                                .then(
                                    if (useEnergyPill) {
                                        Modifier.createMyWidgetEnergyPill(
                                            enabled = true,
                                            cornerRadius = 28.dp,
                                            isDark = isDark
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    borealisController.trigger(Offset(0.5f, 0.85f))
                                    scope.launch {
                                        delay(220L)
                                        onDismiss()
                                    }
                                },
                                interactionSource = ctaInteraction,
                                shape = CircleShape,
                                color = if (useEnergyPill) Color.Transparent else colorScheme.primary,
                                contentColor = colorScheme.onPrimary,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .borealisTapOnInteract(
                                        durationMillis = 1950,
                                        waveTint = colorScheme.onPrimary
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_auto_awesome_24),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Celebrate & Listen",
                                        fontFamily = GoogleSansRounded,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTurnOff()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                                contentColor = colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .borealisTapOnInteract(
                                    durationMillis = 1850,
                                    waveTint = colorScheme.onSurfaceVariant
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Turn off New Year greeting",
                                fontFamily = GoogleSansRounded,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
