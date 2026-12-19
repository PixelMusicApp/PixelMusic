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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.launch

private const val GEMINI_ENERGY_OUTER_AGSL = """
uniform float2 uButtonSize;
uniform float uCornerRadius;
uniform float uSpread;
uniform float uDensity;
uniform float uTime;
uniform float uIntensity;
uniform float uBoost;
uniform float uIsDark;
layout(color) uniform half4 uPrimary;
layout(color) uniform half4 uSecondary;
layout(color) uniform half4 uTertiary;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 appPaletteSpectrum(float t, half3 cPrimary, half3 cSecondary, half3 cTertiary) {
    float x = fract(t);
    half3 cLifted = clamp(mix(cPrimary, cTertiary, half(0.45)) + half3(0.14), half3(0.0), half3(1.0));

    if (x < 0.25) {
        return mix(cPrimary, cLifted, half(x * 4.0));
    } else if (x < 0.50) {
        return mix(cLifted, cTertiary, half((x - 0.25) * 4.0));
    } else if (x < 0.75) {
        return mix(cTertiary, cSecondary, half((x - 0.50) * 4.0));
    } else {
        return mix(cSecondary, cPrimary, half((x - 0.75) * 4.0));
    }
}

half4 main(float2 fragCoord) {
    if (uIntensity <= 0.001 || uSpread <= 0.5) {
        return half4(0.0);
    }

    float2 halfSize = max(uButtonSize * 0.5, float2(1.0));
    float radius = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundRect(p, halfSize, radius);
    if (d <= -1.5 || d >= uSpread) {
        return half4(0.0);
    }

    float outerDist = max(d, 0.0);
    // Aspect-normalized perimeter coordinate so the arc rounds at steady speed along wide pills
    float2 pNorm = p / halfSize;
    float perimPos = atan(pNorm.y, pNorm.x) / 6.2831853 + 0.5;
    float head = fract(uTime * 0.16);
    float arcOffset = fract(perimPos - head + 0.5) - 0.5;
    float leadSpan = 0.11 + 0.04 * uBoost;
    float tailSpan = 0.24 + 0.08 * uBoost;
    float arcMask = arcOffset >= 0.0
        ? smoothstep(leadSpan, 0.0, arcOffset)
        : smoothstep(tailSpan, 0.0, -arcOffset);
    arcMask = arcMask * arcMask * (3.0 - 2.0 * arcMask);
    if (arcMask <= 0.001) {
        return half4(0.0);
    }

    float angle = atan(p.y, p.x);
    // Localized undulating wave crest carried by the orbiting arc
    float wave = 0.72
        + 0.18 * sin(angle * 4.0 - uTime * 1.15)
        + 0.10 * cos(angle * 7.0 + uTime * 0.85);
    float reach = uSpread * clamp((wave + 0.16 * uBoost) * (0.35 + 0.65 * arcMask), 0.10, 1.0);

    float normDist = clamp(outerDist / max(reach, 1.0), 0.0, 1.0);
    float field = (1.0 - normDist) * arcMask;
    float edgeFade = smoothstep(uSpread, uSpread * 0.16, outerDist);

    // Rotated 45-degree halftone diamond-particle lattice gently floating along the orbiting arc
    float pxScale = max(uDensity, 1.0);
    float spacing = 3.8 * pxScale;
    float2 rotP = float2(p.x + p.y, p.y - p.x) * 0.70710678;
    float2 drift = float2(uTime * 4.2 * pxScale, -uTime * 2.8 * pxScale);
    float2 gridPos = (rotP + drift) / spacing;
    float2 cellId = floor(gridPos);
    float2 local = fract(gridPos) - 0.5;

    float cellHash = hash21(cellId);
    float twinkle = 0.74 + 0.26 * sin(uTime * (2.2 + 1.8 * cellHash) + cellHash * 6.2831853);

    // 4-point diamond/star particle whose size shrinks smoothly from edge to wave crest
    float starDist = pow(abs(local.x), 0.86) + pow(abs(local.y), 0.86);
    float targetSize = field * field * (0.48 + 0.10 * uBoost) * twinkle;
    float particleMask = smoothstep(targetSize + 0.07, max(targetSize - 0.05, 0.0), starDist)
        * smoothstep(0.04, 0.20, field);

    float phase = perimPos - uTime * 0.14 + cellHash * 0.08;
    half3 baseCol = appPaletteSpectrum(phase, uPrimary.rgb, uSecondary.rgb, uTertiary.rgb);
    half3 dotCol = mix(baseCol, half3(1.0), half(0.30 + 0.22 * field + 0.14 * uBoost));

    // Soft underlying ambient energy haze strictly inside the orbiting arc
    float softHaze = exp(-outerDist / max(reach * 0.44, 1.0)) * edgeFade * arcMask * mix(0.28, 0.42, uIsDark);
    float dotAlpha = particleMask * edgeFade * arcMask * mix(0.72, 0.94, uIsDark) * (0.88 + 0.30 * uBoost);

    float totalAlpha = clamp((softHaze + dotAlpha) * uIntensity, 0.0, 0.94);
    half3 finalRgb = clamp(
        baseCol * half(softHaze * uIntensity) + dotCol * half(dotAlpha * uIntensity),
        half3(0.0),
        half3(totalAlpha)
    );
    return half4(finalRgb, half(totalAlpha));
}
"""

private const val GEMINI_ENERGY_INNER_AGSL = """
uniform float2 uButtonSize;
uniform float uCornerRadius;
uniform float uDensity;
uniform float uTime;
uniform float uIntensity;
uniform float uBoost;
uniform float uIsDark;
layout(color) uniform half4 uPrimary;
layout(color) uniform half4 uSecondary;
layout(color) uniform half4 uTertiary;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 appPaletteSpectrum(float t, half3 cPrimary, half3 cSecondary, half3 cTertiary) {
    float x = fract(t);
    half3 cLifted = clamp(mix(cPrimary, cTertiary, half(0.45)) + half3(0.14), half3(0.0), half3(1.0));

    if (x < 0.25) {
        return mix(cPrimary, cLifted, half(x * 4.0));
    } else if (x < 0.50) {
        return mix(cLifted, cTertiary, half((x - 0.25) * 4.0));
    } else if (x < 0.75) {
        return mix(cTertiary, cSecondary, half((x - 0.50) * 4.0));
    } else {
        return mix(cSecondary, cPrimary, half((x - 0.75) * 4.0));
    }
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
    float pxScale = max(uDensity, 1.0);

    // Synchronized travelling arc rounding slowly along the inner edge
    float2 pNorm = p / halfSize;
    float perimPos = atan(pNorm.y, pNorm.x) / 6.2831853 + 0.5;
    float head = fract(uTime * 0.16);
    float arcOffset = fract(perimPos - head + 0.5) - 0.5;
    float leadSpan = 0.11 + 0.04 * uBoost;
    float tailSpan = 0.24 + 0.08 * uBoost;
    float arcMask = arcOffset >= 0.0
        ? smoothstep(leadSpan, 0.0, arcOffset)
        : smoothstep(tailSpan, 0.0, -arcOffset);
    arcMask = arcMask * arcMask * (3.0 - 2.0 * arcMask);
    if (arcMask <= 0.001) {
        return half4(0.0);
    }

    float angle = atan(p.y, p.x);
    float wave = 0.72
        + 0.18 * sin(angle * 4.0 + uTime * 1.05)
        + 0.10 * cos(angle * 7.0 - uTime * 0.90);
    float maxInnerBand = min(min(halfSize.x, halfSize.y) * 0.85, 16.0 * pxScale);
    float innerReach = maxInnerBand * clamp((wave + 0.16 * uBoost) * (0.35 + 0.65 * arcMask), 0.10, 1.0);

    float normInner = clamp(innerDist / max(innerReach, 1.0), 0.0, 1.0);
    float field = (1.0 - normInner) * arcMask;

    // Matching rotated 45-degree diamond-particle lattice floating along the orbiting inner arc
    float spacing = 3.6 * pxScale;
    float2 rotP = float2(p.x + p.y, p.y - p.x) * 0.70710678;
    float2 drift = float2(-uTime * 3.6 * pxScale, uTime * 2.4 * pxScale);
    float2 gridPos = (rotP + drift) / spacing;
    float2 cellId = floor(gridPos);
    float2 local = fract(gridPos) - 0.5;

    float cellHash = hash21(cellId);
    float twinkle = 0.72 + 0.28 * sin(uTime * (2.4 + 1.8 * cellHash) + cellHash * 6.2831853);

    float starDist = pow(abs(local.x), 0.86) + pow(abs(local.y), 0.86);
    float targetSize = field * field * (0.44 + 0.09 * uBoost) * twinkle;
    float particleMask = smoothstep(targetSize + 0.07, max(targetSize - 0.05, 0.0), starDist)
        * smoothstep(0.05, 0.22, field);

    // Soft silky inner rim glow localized strictly to the orbiting arc
    float rimGlow = exp(-innerDist / max(2.2 * pxScale, 1.5)) * arcMask * (0.38 + 0.18 * uBoost);

    float phase = perimPos - uTime * 0.16 + cellHash * 0.06;
    half3 baseCol = appPaletteSpectrum(phase, uPrimary.rgb, uSecondary.rgb, uTertiary.rgb);
    half3 dotCol = mix(baseCol, half3(1.0), half(0.46 + 0.16 * uBoost));

    float dotAlpha = particleMask * arcMask * mix(0.48, 0.64, uIsDark) * (0.88 + 0.28 * uBoost);
    float totalAlpha = clamp((rimGlow + dotAlpha) * uIntensity, 0.0, 0.76);
    half3 finalRgb = clamp(
        dotCol * half(totalAlpha),
        half3(0.0),
        half3(totalAlpha)
    );
    return half4(finalRgb, half(totalAlpha));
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
    density: Float,
    timeSec: Float,
    intensity: Float,
    boost: Float,
    isDark: Boolean,
    primaryArgb: Int,
    secondaryArgb: Int,
    tertiaryArgb: Int
) {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uButtonSize", width, height)
    runtimeShader.setFloatUniform("uCornerRadius", cornerRadiusPx)
    runtimeShader.setFloatUniform("uSpread", spreadPx)
    runtimeShader.setFloatUniform("uDensity", density)
    runtimeShader.setFloatUniform("uTime", timeSec)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    runtimeShader.setFloatUniform("uBoost", boost)
    runtimeShader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    runtimeShader.setColorUniform("uPrimary", primaryArgb)
    runtimeShader.setColorUniform("uSecondary", secondaryArgb)
    runtimeShader.setColorUniform("uTertiary", tertiaryArgb)
    paint.shader = runtimeShader
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun updateGeminiInnerPaint(
    shader: Any,
    paint: AndroidPaint,
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    density: Float,
    timeSec: Float,
    intensity: Float,
    boost: Float,
    isDark: Boolean,
    primaryArgb: Int,
    secondaryArgb: Int,
    tertiaryArgb: Int
) {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uButtonSize", width, height)
    runtimeShader.setFloatUniform("uCornerRadius", cornerRadiusPx)
    runtimeShader.setFloatUniform("uDensity", density)
    runtimeShader.setFloatUniform("uTime", timeSec)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    runtimeShader.setFloatUniform("uBoost", boost)
    runtimeShader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    runtimeShader.setColorUniform("uPrimary", primaryArgb)
    runtimeShader.setColorUniform("uSecondary", secondaryArgb)
    runtimeShader.setColorUniform("uTertiary", tertiaryArgb)
    paint.shader = runtimeShader
}

/**
 * Renders the modern Gemini-style AGSL halftone diamond-sparkle energy wave floating along both
 * the inner and outer edges of AI generate buttons, colored from the active app Material You
 * color palette (`primary`, `secondary`, `tertiary`) with a tactile surge on press.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed.
 */
fun Modifier.geminiEnergyGlow(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    spread: Dp = 18.dp,
    isDark: Boolean = true,
    primaryTint: Color = Color.Unspecified,
    secondaryTint: Color = Color.Unspecified,
    tertiaryTint: Color = Color.Unspecified
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val scheme = MaterialTheme.colorScheme
        val primaryArgb = (if (primaryTint != Color.Unspecified) primaryTint else scheme.primary).toArgb()
        val secondaryArgb = (if (secondaryTint != Color.Unspecified) secondaryTint else scheme.secondary).toArgb()
        val tertiaryArgb = (if (tertiaryTint != Color.Unspecified) tertiaryTint else scheme.tertiary).toArgb()
        val densityValue = LocalDensity.current.density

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
                    density = densityValue,
                    timeSec = timeSec,
                    intensity = activeIntensity,
                    boost = pressBoost.value,
                    isDark = isDark,
                    primaryArgb = primaryArgb,
                    secondaryArgb = secondaryArgb,
                    tertiaryArgb = tertiaryArgb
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
                updateGeminiInnerPaint(
                    shader = innerShader,
                    paint = innerPaint,
                    width = size.width,
                    height = size.height,
                    cornerRadiusPx = cornerPx,
                    density = densityValue,
                    timeSec = timeSec,
                    intensity = activeIntensity,
                    boost = pressBoost.value,
                    isDark = isDark,
                    primaryArgb = primaryArgb,
                    secondaryArgb = secondaryArgb,
                    tertiaryArgb = tertiaryArgb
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
