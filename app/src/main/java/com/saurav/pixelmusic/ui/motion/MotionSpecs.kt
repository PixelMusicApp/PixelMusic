package com.saurav.pixelmusic.ui.motion

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty
import androidx.compose.animation.core.spring as composeSpring
import androidx.compose.animation.core.tween as composeTween

private const val SoftBounce = 0.5f
private const val SoftLength = 1.25f

fun <T> motionSpring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    visibilityThreshold: T? = null,
): FiniteAnimationSpec<T> =
    MotionGroup.TAPS.spring(1f - (1f - dampingRatio) * SoftBounce, stiffness, visibilityThreshold)

fun <T> motionTween(
    durationMillis: Int = 300,
    delayMillis: Int = 0,
    easing: Easing = FastOutSlowInEasing,
): TweenSpec<T> = MotionGroup.FADES.tween(durationMillis, delayMillis, easing)

fun <T> MotionGroup.spring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    visibilityThreshold: T? = null,
): FiniteAnimationSpec<T> {
    val curve = MotionCurves[this]
    val length = curve.seconds / default.seconds
    if (!curve.isSpring) {
        val seconds = (2.0 * PI / sqrt(stiffness)).toFloat() * length
        val easing = if (dampingRatio >= 1f) curve.steadyEasing else curve.easing
        return composeTween((seconds * 1000f).roundToInt(), easing = easing)
    }
    return composeSpring(1f - bounceLike(1f - dampingRatio, curve.bounce), stiffness / (length * length), visibilityThreshold)
}

private fun MotionGroup.bounceLike(own: Float, chosen: Float): Float = when {
    own <= 0f || chosen == default.bounce -> own
    chosen < default.bounce -> own * (chosen / default.bounce)
    else -> (own + chosen - default.bounce).coerceAtMost(maxOf(own, MotionBounce.endInclusive))
}

fun <T> MotionGroup.tween(
    durationMillis: Int = 300,
    delayMillis: Int = 0,
    easing: Easing = FastOutSlowInEasing,
): TweenSpec<T> {
    if (easing === LinearEasing) return composeTween(durationMillis, delayMillis, easing)
    val curve = MotionCurves[this]
    val standard = easing === FastOutSlowInEasing || easing === LinearOutSlowInEasing
    if (!standard && curve == default) return composeTween(durationMillis, delayMillis, easing)
    val length = curve.settleSeconds / default.settleSeconds * if (standard) SoftLength else 1f
    return composeTween((durationMillis * length).roundToInt(), delayMillis, curve.steadyEasing)
}

fun <T> curved(group: MotionGroup, build: () -> T): ReadOnlyProperty<Any?, T> = CurvedSpec(group, build)

private class CurvedSpec<T>(private val group: MotionGroup, private val build: () -> T) : ReadOnlyProperty<Any?, T> {
    private class Made<T>(val curve: MotionCurve, val spec: T)

    @Volatile
    private var made: Made<T>? = null

    override fun getValue(thisRef: Any?, property: KProperty<*>): T {
        val curve = MotionCurves[group]
        made?.takeIf { it.curve == curve }?.let { return it.spec }
        return build().also { made = Made(curve, it) }
    }
}
