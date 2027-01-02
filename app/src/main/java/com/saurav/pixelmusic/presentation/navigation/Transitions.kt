package com.saurav.pixelmusic.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.graphics.TransformOrigin
import com.saurav.pixelmusic.ui.motion.AppMotion
import com.saurav.pixelmusic.ui.motion.MotionGroup
import com.saurav.pixelmusic.ui.motion.tween

// Smooth, unhurried motion curves so the zoom-out and zoom-in stages are clearly visible
val SmoothZoomOutEasing = CubicBezierEasing(0.32f, 0.0f, 0.2f, 1.0f)
val SmoothZoomInEasing = CubicBezierEasing(0.22f, 0.68f, 0.18f, 1.0f)

// Total transition duration (crisp two-phase zoom choreography with minimal dual-screen overlap)
const val TRANSITION_DURATION = 320

// Forward Push: Incoming screen scales in (0.92f -> 1.0f) smoothly after a brief lead-in
fun enterTransition(): EnterTransition {
    if (!AppMotion.enabled) return EnterTransition.None
    return scaleIn(
        animationSpec = MotionGroup.PAGES.tween(durationMillis = 280, delayMillis = 40, easing = SmoothZoomInEasing),
        initialScale = 0.92f,
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    ) + fadeIn(
        animationSpec = MotionGroup.FADES.tween(durationMillis = 220, delayMillis = 40, easing = SmoothZoomInEasing)
    )
}

// Forward Push: Previous screen recedes (1.0f -> 0.92f) and fades out
fun exitTransition(): ExitTransition {
    if (!AppMotion.enabled) return ExitTransition.None
    return scaleOut(
        animationSpec = MotionGroup.PAGES.tween(durationMillis = 240, easing = SmoothZoomOutEasing),
        targetScale = 0.92f,
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    ) + fadeOut(
        animationSpec = MotionGroup.FADES.tween(durationMillis = 200, delayMillis = 20, easing = SmoothZoomOutEasing)
    )
}

// Backward Pop: Previous screen scales back in (0.92f -> 1.0f)
fun popEnterTransition(): EnterTransition {
    if (!AppMotion.enabled) return EnterTransition.None
    return scaleIn(
        animationSpec = MotionGroup.PAGES.tween(durationMillis = 260, delayMillis = 30, easing = SmoothZoomInEasing),
        initialScale = 0.92f,
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    ) + fadeIn(
        animationSpec = MotionGroup.FADES.tween(durationMillis = 210, delayMillis = 30, easing = SmoothZoomInEasing)
    )
}

// Backward Pop: Current top screen recedes (1.0f -> 0.92f) and fades away
fun popExitTransition(): ExitTransition {
    if (!AppMotion.enabled) return ExitTransition.None
    return scaleOut(
        animationSpec = MotionGroup.PAGES.tween(durationMillis = 220, easing = SmoothZoomOutEasing),
        targetScale = 0.92f,
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    ) + fadeOut(
        animationSpec = MotionGroup.FADES.tween(durationMillis = 180, easing = SmoothZoomOutEasing)
    )
}
