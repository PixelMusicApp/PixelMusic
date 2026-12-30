package com.saurav.pixelmusic.ui.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import com.saurav.pixelmusic.ui.blur.BlurQuality
import com.saurav.pixelmusic.ui.blur.DefaultBlurQuality

val AnimationSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

const val DefaultUiCornerRadiusPx = 25f
const val MaxUiCornerRadiusPx = 45f
const val DefaultUiBlurStrengthPx = 25f
const val MinUiBlurStrengthPx = 10f
const val MaxUiBlurStrengthPx = 50f

object AppMotion {
    var enabled by mutableStateOf(true)
    var speed by mutableFloatStateOf(1f)
    private var systemScale by mutableFloatStateOf(1f)

    val durationScale: MotionDurationScale = object : MotionDurationScale {
        override val scaleFactor: Float
            get() = if (!enabled) 0f else systemScale / speed.coerceAtLeast(0.1f)
    }

    fun followSystemScale(context: Context): ContentObserver {
        val resolver = context.contentResolver
        fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        systemScale = read()
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemScale = read()
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        return observer
    }
}

object AppLookConfig {
    var cornerRadiusPx by mutableFloatStateOf(DefaultUiCornerRadiusPx)
    var blurEnabled by mutableStateOf(true)
    var progressiveBlurEnabled by mutableStateOf(true)
    var blurQuality by mutableStateOf(DefaultBlurQuality)
    var blurStrengthPx by mutableFloatStateOf(DefaultUiBlurStrengthPx)

    val roundness: Float
        get() = (cornerRadiusPx / DefaultUiCornerRadiusPx).coerceIn(0f, 1.8f)

    fun pillRadius(heightPx: Float): Float = (heightPx / 2f) * roundness.coerceAtMost(1f)
}

fun animationSpeedLabel(speed: Float): String {
    val text = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString().trimEnd('0')
    return "${text}x"
}
