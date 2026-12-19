package com.saurav.pixelmusic.presentation.components

import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.launch

private const val GEMINI_ENERGY_OUTER_AGSL = """
uniform float2 uButtonSize;
uniform float uCornerRadius;
uniform float uSpread;
uniform float uTime;
uniform float uIntensity;
uniform float uBoost;
uniform float uIsDark;
layout(color) uniform half4 uPrimary;

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 geminiSpectrum(float t, half3 primaryTint) {
    float x = fract(t);
    half3 cBlue   = half3(0.259, 0.522, 0.957);
    half3 cCyan   = half3(0.220, 0.741, 0.973);
    half3 cViolet = half3(0.608, 0.447, 0.796);
    half3 cRose   = half3(0.851, 0.396, 0.439);

    half3 col;
    if (x < 0.25) {
        col = mix(cBlue, cCyan, half(x * 4.0));
    } else if (x < 0.50) {
        col = mix(cCyan, cViolet, half((x - 0.25) * 4.0));
    } else if (x < 0.75) {
        col = mix(cViolet, cRose, half((x - 0.50) * 4.0));
    } else {
        col = mix(cRose, cBlue, half((x - 0.75) * 4.0));
    }
    return mix(col, primaryTint, half(0.14));
}

half4 main(float2 fragCoord) {
    if (uIntensity <= 0.001 || uSpread <= 0.5) {
        return half4(0.0);
    }

    float2 halfSize = max(uButtonSize * 0.5, float2(1.0));
    float radius = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundRect(p, halfSize, radius);
    if (d <= -2.0 || d >= uSpread) {
        return half4(0.0);
    }

    float angle = atan(p.y, p.x) / 6.2831853 + 0.5;
    float plasma = 0.5
        + 0.30 * sin(angle * 6.2831853 * 2.0 - uTime * 2.1)
        + 0.20 * cos(angle * 6.2831853 * 3.0 + uTime * 1.45);

    float falloff = max(uSpread * (0.34 + 0.12 * plasma + 0.14 * uBoost), 1.0);
    float outerDist = max(d, 0.0);
    float glow = exp(-outerDist / falloff);
    float edgeFade = smoothstep(uSpread, uSpread * 0.22, outerDist);

    float phase = angle - uTime * 0.24 + 0.08 * sin(uTime * 1.3 + angle * 6.2831853);
    half3 col = geminiSpectrum(phase, uPrimary.rgb);

    // Subtle luminous core boost right along the outer contour
    float coreHot = exp(-outerDist / max(uSpread * 0.16, 1.0)) * (0.28 + 0.22 * uBoost);
    col = clamp(col + half3(coreHot * 0.45), half3(0.0), half3(1.0));

    float themeScale = mix(0.42, 0.62, uIsDark);
    float alpha = clamp(glow * edgeFade * themeScale * (0.82 + 0.26 * plasma + 0.38 * uBoost) * uIntensity, 0.0, 0.88);
    return half4(col * half(alpha), half(alpha));
}
"""

private const val GEMINI_ENERGY_INNER_AGSL = """
uniform float2 uButtonSize;
uniform float uCornerRadius;
uniform float uBorderWidth;
uniform float uTime;
uniform float uIntensity;
uniform float uBoost;
uniform float uIsDark;
layout(color) uniform half4 uPrimary;

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 geminiSpectrum(float t, half3 primaryTint) {
    float x = fract(t);
    half3 cBlue   = half3(0.259, 0.522, 0.957);
    half3 cCyan   = half3(0.220, 0.741, 0.973);
    half3 cViolet = half3(0.608, 0.447, 0.796);
    half3 cRose   = half3(0.851, 0.396, 0.439);

    half3 col;
    if (x < 0.25) {
        col = mix(cBlue, cCyan, half(x * 4.0));
    } else if (x < 0.50) {
        col = mix(cCyan, cViolet, half((x - 0.25) * 4.0));
    } else if (x < 0.75) {
        col = mix(cViolet, cRose, half((x - 0.50) * 4.0));
    } else {
        col = mix(cRose, cBlue, half((x - 0.75) * 4.0));
    }
    return mix(col, primaryTint, half(0.12));
}

half4 main(float2 fragCoord) {
    if (uIntensity <= 0.001) {
        return half4(0.0);
    }

    float2 halfSize = max(uButtonSize * 0.5, float2(1.0));
    float radius = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundRect(p, halfSize, radius);
    if (d > 0.0) {
        return half4(0.0);
    }

    float innerDist = -d;
    float angle = atan(p.y, p.x) / 6.2831853 + 0.5;
    float rimPulse = 0.65 + 0.35 * sin(angle * 6.2831853 * 2.0 - uTime * 2.6);

    // Silky luminous inner rim hugging the button contour
    float rim = exp(-innerDist / max(uBorderWidth, 1.0)) * rimPulse;

    // Gentle diagonal iridescent energy sweep across the button face
    float2 uv = fragCoord / max(uButtonSize, float2(1.0));
    float sweepPos = fract(uTime * 0.26);
    float diag = uv.x * 0.78 + uv.y * 0.22;
    float sweepDist = abs(diag - (sweepPos * 1.6 - 0.3));
    float sweep = smoothstep(0.28, 0.0, sweepDist) * (0.14 + 0.16 * uBoost);

    float phase = angle - uTime * 0.28 + diag * 0.22;
    half3 col = geminiSpectrum(phase, uPrimary.rgb);
    col = mix(col, half3(1.0), half(0.32 + 0.18 * uBoost));

    float themeScale = mix(0.46, 0.58, uIsDark);
    float alpha = clamp((rim * themeScale + sweep) * (0.85 + 0.35 * uBoost) * uIntensity, 0.0, 0.72);
    return half4(col * half(alpha), half(alpha));
}
"""

/*
 * Keep RuntimeShader isolated behind Any / @RequiresApi(35) so ART on Android 10-14
 * never resolves API 33+ shader classes when verifying this modifier.
 */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun createGeminiOuterShader(): Any? =
    runCatching { RuntimeShader(GEMINI_ENERGY_OUTER_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun createGeminiInnerShader(): Any? =
    runCatching { RuntimeShader(GEMINI_ENERGY_INNER_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun updateGeminiOuterPaint(
    shader: Any,
    paint: AndroidPaint,
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    spreadPx: Float,
    timeSec: Float,
    intensity: Float,
    boost: Float,
    isDark: Boolean,
    primaryArgb: Int
) {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uButtonSize", width, height)
    runtimeShader.setFloatUniform("uCornerRadius", cornerRadiusPx)
    runtimeShader.setFloatUniform("uSpread", spreadPx)
    runtimeShader.setFloatUniform("uTime", timeSec)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    runtimeShader.setFloatUniform("uBoost", boost)
    runtimeShader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    runtimeShader.setColorUniform("uPrimary", primaryArgb)
    paint.shader = runtimeShader
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun updateGeminiInnerPaint(
    shader: Any,
    paint: AndroidPaint,
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    borderWidthPx: Float,
    timeSec: Float,
    intensity: Float,
    boost: Float,
    isDark: Boolean,
    primaryArgb: Int
) {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uButtonSize", width, height)
    runtimeShader.setFloatUniform("uCornerRadius", cornerRadiusPx)
    runtimeShader.setFloatUniform("uBorderWidth", borderWidthPx)
    runtimeShader.setFloatUniform("uTime", timeSec)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    runtimeShader.setFloatUniform("uBoost", boost)
    runtimeShader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    runtimeShader.setColorUniform("uPrimary", primaryArgb)
    paint.shader = runtimeShader
}

/**
 * Renders an animated Gemini-style iridescent AGSL energy glow around and along the inner rim
 * of AI generate buttons, with a tactile energy surge on press.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed.
 */
fun Modifier.geminiEnergyGlow(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    spread: Dp = 14.dp,
    isDark: Boolean = true,
    primaryTint: Color = Color.Unspecified
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val resolvedPrimary = if (primaryTint != Color.Unspecified) {
            primaryTint
        } else {
            MaterialTheme.colorScheme.primary
        }
        val primaryArgb = resolvedPrimary.toArgb()

        val outerShader = remember { createGeminiOuterShader() } ?: return@composed this
        val innerShader = remember { createGeminiInnerShader() } ?: return@composed this
        val outerPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
        val innerPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

        val intensity by animateFloatAsState(
            targetValue = if (enabled) 1f else 0f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            label = "gemini_energy_intensity"
        )

        var timeSec by remember { mutableFloatStateOf(0f) }
        val pressBoost = remember { Animatable(0f) }
        val coroutineScope = rememberCoroutineScope()

        LaunchedEffect(enabled) {
            if (!enabled) return@LaunchedEffect
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        timeSec = (timeSec + dt) % 3600f
                    }
                    lastNanos = frameNanos
                }
            }
        }

        this
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    coroutineScope.launch {
                        pressBoost.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                        )
                    }
                    waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    coroutineScope.launch {
                        pressBoost.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }
            .drawBehind {
                val activeIntensity = intensity
                if (activeIntensity <= 0.001f || size.width <= 1f || size.height <= 1f) {
                    return@drawBehind
                }
                val spreadPx = spread.toPx().coerceAtLeast(1f)
                val cornerPx = cornerRadius.toPx().coerceAtLeast(0f)
                updateGeminiOuterPaint(
                    shader = outerShader,
                    paint = outerPaint,
                    width = size.width,
                    height = size.height,
                    cornerRadiusPx = cornerPx,
                    spreadPx = spreadPx,
                    timeSec = timeSec,
                    intensity = activeIntensity,
                    boost = pressBoost.value,
                    isDark = isDark,
                    primaryArgb = primaryArgb
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(
                        -spreadPx,
                        -spreadPx,
                        size.width + spreadPx,
                        size.height + spreadPx,
                        outerPaint
                    )
                }
            }
            .drawWithContent {
                drawContent()
                val activeIntensity = intensity
                if (activeIntensity <= 0.001f || size.width <= 1f || size.height <= 1f) {
                    return@drawWithContent
                }
                val cornerPx = cornerRadius.toPx().coerceAtLeast(0f)
                val borderPx = 2.2.dp.toPx().coerceAtLeast(1.5f)
                updateGeminiInnerPaint(
                    shader = innerShader,
                    paint = innerPaint,
                    width = size.width,
                    height = size.height,
                    cornerRadiusPx = cornerPx,
                    borderWidthPx = borderPx,
                    timeSec = timeSec,
                    intensity = activeIntensity,
                    boost = pressBoost.value,
                    isDark = isDark,
                    primaryArgb = primaryArgb
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(
                        0f,
                        0f,
                        size.width,
                        size.height,
                        innerPaint
                    )
                }
            }
    }
}
