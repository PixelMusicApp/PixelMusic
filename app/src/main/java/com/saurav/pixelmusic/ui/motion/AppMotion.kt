package com.saurav.pixelmusic.ui.motion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import com.saurav.pixelmusic.ui.blur.BlurQuality
import com.saurav.pixelmusic.ui.blur.DefaultBlurQuality
import com.saurav.pixelmusic.utils.AppAnimationManager
import java.util.Locale

const val MinUiAnimationSpeed = 0.25f
const val DefaultUiAnimationSpeed = 0.75f
const val MaxUiAnimationSpeed = 2.0f
val AnimationSpeeds = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

const val DefaultUiBlurStrengthPx = 25f
const val MinUiBlurStrengthPx = 10f
const val MaxUiBlurStrengthPx = 50f

object AppMotion {
    val enabled: Boolean
        get() = !AppAnimationManager.isAnimationsRemoved

    var speed by mutableFloatStateOf(DefaultUiAnimationSpeed)

    val durationScale: MotionDurationScale
        get() = AppAnimationManager
}

object AppLookConfig {
    var blurEnabled by mutableStateOf(com.saurav.pixelmusic.utils.AndroidVersionCompat.supportsHardwareBlur)
    var progressiveBlurEnabled by mutableStateOf(com.saurav.pixelmusic.utils.AndroidVersionCompat.supportsHardwareBlur)
    var blurQuality by mutableStateOf(DefaultBlurQuality)
    var blurStrengthPx by mutableFloatStateOf(DefaultUiBlurStrengthPx)
}

fun animationSpeedLabel(speed: Float): String {
    val formatted = String.format(Locale.US, "%.2f", speed)
        .trimEnd('0')
        .trimEnd('.')
    return "${formatted}x"
}
