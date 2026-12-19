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

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 appPaletteSpectrum(float t, half3 cPrimary, half3 cSecondary, half3 cTertiary) {
    float x = fract(t);
    half3 cLifted = clamp(mix(cPrimary, cTertiary, half(0.48)) + half3(0.14), half3(0.0), half3(1.0));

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

// Projects an angle onto the rounded-rectangle perimeter for orbiting outer particles
float2 perimeterPoint(float angle, float2 halfSize, float r) {
    float2 dir = float2(cos(angle), sin(angle));
    float2 innerHalf = max(halfSize - float2(r), float2(0.001));
    float tx = abs(dir.x) > 0.0001 ? innerHalf.x / abs(dir.x) : 1e5;
    float ty = abs(dir.y) > 0.0001 ? innerHalf.y / abs(dir.y) : 1e5;
    float t = min(tx, ty);
    return dir * t + normalize(dir) * r;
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
        + 0.30 * sin(angle * 6.2831853 * 2.0 - uTime * 1.65)
        + 0.20 * cos(angle * 6.2831853 * 3.0 + uTime * 1.15);

    float falloff = max(uSpread * (0.34 + 0.12 * plasma + 0.14 * uBoost), 1.0);
    float outerDist = max(d, 0.0);
    float glow = exp(-outerDist / falloff);
    float edgeFade = smoothstep(uSpread, uSpread * 0.20, outerDist);

    float phase = angle - uTime * 0.19 + 0.07 * sin(uTime * 1.05 + angle * 6.2831853);
    half3 col = appPaletteSpectrum(phase, uPrimary.rgb, uSecondary.rgb, uTertiary.rgb);

    float coreHot = exp(-outerDist / max(uSpread * 0.15, 1.0)) * (0.24 + 0.20 * uBoost);
    col = clamp(col + half3(coreHot * 0.38), half3(0.0), half3(1.0));

    float themeScale = mix(0.42, 0.62, uIsDark);
    float alpha = glow * edgeFade * themeScale * (0.82 + 0.24 * plasma + 0.36 * uBoost) * uIntensity;

    // Tiny luminous energy particles drifting softly around the button aura
    float pxScale = max(uDensity, 1.0);
    half3 particleRgb = half3(0.0);
    float particleAlpha = 0.0;
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float s1 = hash11(fi * 3.17 + 1.3);
        float s2 = hash11(fi * 7.91 + 4.7);
        float s3 = hash11(fi * 11.43 + 9.2);

        float life = fract(s2 + uTime * (0.16 + 0.14 * s3));
        float orbitAngle = (s1 + uTime * (0.045 + 0.035 * s3) * (s1 > 0.5 ? 1.0 : -1.0)) * 6.2831853;
        float2 basePt = perimeterPoint(orbitAngle, halfSize, radius);
        float2 outward = normalize(basePt + float2(0.0001));
        float driftDist = (0.08 + life * 0.72) * uSpread;
        float2 wobble = float2(-outward.y, outward.x) * sin(uTime * 1.8 + fi * 2.1) * (2.2 * pxScale);
        float2 pt = basePt + outward * driftDist + wobble;

        float distPt = length(p - pt);
        float coreR = (0.75 + 0.55 * s3) * pxScale;
        float haloR = coreR * 2.6;
        float twinkle = sin(life * 3.14159265) * (0.55 + 0.45 * sin(uTime * (2.8 + 2.2 * s1) + fi * 4.1));
        float spark = (exp(-(distPt * distPt) / max(coreR * coreR, 0.5)) * 0.95
            + exp(-(distPt * distPt) / max(haloR * haloR, 1.0)) * 0.32)
            * twinkle * edgeFade * (0.75 + 0.45 * uBoost) * uIntensity;

        half3 pCol = mix(
            appPaletteSpectrum(s1 + uTime * 0.12, uPrimary.rgb, uSecondary.rgb, uTertiary.rgb),
            half3(1.0),
            half(0.45)
        );
        particleRgb += pCol * half(spark);
        particleAlpha += spark * 0.85;
    }

    half3 finalRgb = clamp(col * half(alpha) + particleRgb, half3(0.0), half3(1.0));
    float finalAlpha = clamp(alpha + particleAlpha, 0.0, 0.92);
    finalRgb = min(finalRgb, half3(finalAlpha));
    return half4(finalRgb, half(finalAlpha));
}
"""

private const val GEMINI_ENERGY_INNER_AGSL = """
uniform float2 uButtonSize;
uniform float uCornerRadius;
uniform float uBorderWidth;
uniform float uDensity;
uniform float uTime;
uniform float uIntensity;
uniform float uBoost;
uniform float uIsDark;
layout(color) uniform half4 uPrimary;
layout(color) uniform half4 uSecondary;
layout(color) uniform half4 uTertiary;

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 appPaletteSpectrum(float t, half3 cPrimary, half3 cSecondary, half3 cTertiary) {
    float x = fract(t);
    half3 cLifted = clamp(mix(cPrimary, cTertiary, half(0.48)) + half3(0.14), half3(0.0), half3(1.0));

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
    float angle = atan(p.y, p.x) / 6.2831853 + 0.5;
    float rimPulse = 0.65 + 0.35 * sin(angle * 6.2831853 * 2.0 - uTime * 2.0);

    // Silky luminous inner rim in app palette colors
    float rim = exp(-innerDist / max(uBorderWidth, 1.0)) * rimPulse;

    // Gentle diagonal energy sweep across the button face
    float2 uv = fragCoord / max(uButtonSize, float2(1.0));
    float sweepPos = fract(uTime * 0.20);
    float diag = uv.x * 0.78 + uv.y * 0.22;
    float sweepDist = abs(diag - (sweepPos * 1.6 - 0.3));
    float sweep = smoothstep(0.28, 0.0, sweepDist) * (0.12 + 0.14 * uBoost);

    float phase = angle - uTime * 0.22 + diag * 0.22;
    half3 col = appPaletteSpectrum(phase, uPrimary.rgb, uSecondary.rgb, uTertiary.rgb);
    col = mix(col, half3(1.0), half(0.36 + 0.18 * uBoost));

    float themeScale = mix(0.42, 0.54, uIsDark);
    float baseAlpha = (rim * themeScale + sweep) * (0.85 + 0.32 * uBoost) * uIntensity;

    // Tiny floating stardust particles gliding softly inside the button container
    float pxScale = max(uDensity, 1.0);
    half3 dustRgb = half3(0.0);
    float dustAlpha = 0.0;
    for (int i = 0; i < 12; i++) {
        float fi = float(i);
        float s1 = hash11(fi * 5.31 + 2.1);
        float s2 = hash11(fi * 9.17 + 6.4);
        float s3 = hash11(fi * 13.73 + 3.9);

        float px = fract(s1 + uTime * (0.045 + 0.04 * s3)) * uButtonSize.x;
        float py = (0.16 + 0.68 * s2 + 0.09 * sin(uTime * (1.1 + s3) + fi * 2.7)) * uButtonSize.y;
        float distPt = length(fragCoord - float2(px, py));

        float rCore = (0.65 + 0.45 * s3) * pxScale;
        float twinkle = 0.35 + 0.65 * pow(0.5 + 0.5 * sin(uTime * (2.2 + 1.8 * s1) + fi * 3.5), 2.0);
        float edgeKeep = smoothstep(0.0, 2.5 * pxScale, innerDist);
        float spark = exp(-(distPt * distPt) / max(rCore * rCore, 0.45))
            * twinkle * edgeKeep * (0.58 + 0.35 * uBoost) * uIntensity;

        half3 pCol = mix(
            appPaletteSpectrum(s2 + uTime * 0.15, uPrimary.rgb, uSecondary.rgb, uTertiary.rgb),
            half3(1.0),
            half(0.62)
        );
        dustRgb += pCol * half(spark);
        dustAlpha += spark * 0.72;
    }

    half3 finalRgb = clamp(col * half(baseAlpha) + dustRgb, half3(0.0), half3(1.0));
    float finalAlpha = clamp(baseAlpha + dustAlpha, 0.0, 0.78);
    finalRgb = min(finalRgb, half3(finalAlpha));
    return half4(finalRgb, half(finalAlpha));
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
    borderWidthPx: Float,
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
    runtimeShader.setFloatUniform("uBorderWidth", borderWidthPx)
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
 * Renders an animated Gemini-style AGSL energy glow with drifting tiny luminous particles
 * driven by the active app Material You color palette (`primary`, `secondary`, `tertiary`),
 * with a tactile energy surge on press.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed.
 */
fun Modifier.geminiEnergyGlow(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    spread: Dp = 14.dp,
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
                val borderPx = 2.0.dp.toPx().coerceAtLeast(1.5f)
                updateGeminiInnerPaint(
                    shader = innerShader,
                    paint = innerPaint,
                    width = size.width,
                    height = size.height,
                    cornerRadiusPx = cornerPx,
                    borderWidthPx = borderPx,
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
