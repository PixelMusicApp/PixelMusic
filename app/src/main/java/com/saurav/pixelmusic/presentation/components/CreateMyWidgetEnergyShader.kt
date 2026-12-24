package com.saurav.pixelmusic.presentation.components

import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.android.material.color.utilities.Hct
import com.saurav.pixelmusic.utils.AndroidVersionCompat
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min

/**
 * Clean-room AGSL EnergyShader engine inspired by the "Create My Widget" visual system:
 * - Dynamic HCT-harmonized accent pairs derived from Material 3 [ColorScheme].
 * - Unified SDF composition: soft vertical-biased blurred panel, radial gradient core,
 *   ripple glow, rim light, 3-harmonic wavy border light, and 45°-rotated 5-tap cross
 *   halftone soft-square (`sdBox`) dot field displaced by analytical value-gradient noise.
 * - Morphing blob loader cycling through 4 SDF shapes (Cookie4, Cookie9, RoundedBox, Pill)
 *   via quadratic Bézier SDF blend through an intermediate rounded square with spring rotation,
 *   continuous drift, triangle-wave pulse, vertical float, halo blur, and trailing dots.
 *
 * Strictly isolated behind `@RequiresApi(VANILLA_ICE_CREAM)` helper functions returning `Any?`
 * so ART on Android 10–14 never verifies or resolves `android.graphics.RuntimeShader`.
 */

private const val ENERGY_PILL_AGSL = """
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uSpread;
uniform float uDensity;
uniform float uTime;
uniform float uEntry;
uniform float uBoost;
uniform float uIsDark;
layout(color) uniform half4 uPanelColor;
layout(color) uniform half4 uGlowInner;
layout(color) uniform half4 uGlowOuter;
layout(color) uniform half4 uBorderColor;
layout(color) uniform half4 uDotsColor;

float2 rot2(float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(0.0); // placeholder unused
}

float2 rotatePt(float2 v, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float sdBox(float2 p, float2 b) {
    float2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float bandPeakMask(float v0, float peak, float v1, float v) {
    float rising = smoothstep(min(v0, peak - 0.001), peak, v);
    float falling = 1.0 - smoothstep(peak, max(v1, peak + 0.001), v);
    return mix(rising, falling, step(peak, v));
}

float threeHarmonicWave(float x) {
    return sin(2.0 * x)
        + 0.12 * sin(12.0 * (x + 0.2))
        + 0.28 * sin(2.555 * (x + 13.0));
}

float rotatingWaveDistort(float2 p, float amp, float freq, float speed, float t) {
    float2 rp = rotatePt(p, -t * speed);
    float wx = threeHarmonicWave(rp.x * freq);
    float wy = threeHarmonicWave(rp.y * freq);
    return amp * length(float2(wx, wy)) * 0.70710678;
}

float hash21(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

float3 valueNoiseGrad(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float2 du = 6.0 * f * (1.0 - f);

    float a = hash21(i + float2(0.0, 0.0));
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));

    float k1 = b - a;
    float k2 = c - a;
    float k3 = a - b - c + d;

    float val = a + k1 * u.x + k2 * u.y + k3 * u.x * u.y;
    float2 grad = du * float2(k1 + k3 * u.y, k2 + k3 * u.x);
    return float3(val, grad.x, grad.y);
}

float sampleDotCell(
    float2 baseCell,
    float2 localF,
    float2 offset,
    float gridPx,
    float minR,
    float maxR,
    float dotBlurPx,
    float moveStrength,
    float t
) {
    float2 cid = baseCell + offset;
    float2 cellUv = (cid + 0.5) * gridPx;
    float driftAngle = 3.14159265 * sin(t * 0.1);
    float2 nCoord = rotatePt(cellUv * 0.00277, driftAngle) + t * float2(1.06, 0.62) * 0.28;
    float3 ng = valueNoiseGrad(nCoord);
    float nVal = clamp(ng.x, 0.0, 1.0);

    float theta = 6.2831853 * (nVal + t * 0.2) * 1.1;
    float2 disp = rotatePt(ng.yz * 2.0, theta);
    disp /= (1.0 + (abs(disp.x) + abs(disp.y)) / 0.35);

    float2 rel = (localF - (0.5 + offset + disp * moveStrength)) * gridPx;
    float rPx = mix(minR, maxR, nVal);
    float bPx = max(dotBlurPx * nVal, 0.65);
    float d = sdBox(rel, float2(rPx));
    float dotMask = 1.0 - smoothstep(-bPx, bPx, d);
    float cluster = smoothstep(0.16, 0.72, nVal);
    return dotMask * (0.35 + 0.65 * cluster);
}

float halftoneDots(float2 p, float gridPx, float minR, float maxR, float dotBlurPx, float moveStrength, float t) {
    float2 uvRot = float2(p.x - p.y, p.x + p.y) * 0.70710678;
    float2 g = uvRot / max(gridPx, 1.0);
    float2 iCell = floor(g);
    float2 fLocal = fract(g);

    // Unrolled 5-tile cross neighbor search for older Skia/AGSL compatibility
    float m = sampleDotCell(iCell, fLocal, float2(0.0, 0.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t);
    m = max(m, sampleDotCell(iCell, fLocal, float2(1.0, 0.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    m = max(m, sampleDotCell(iCell, fLocal, float2(-1.0, 0.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    m = max(m, sampleDotCell(iCell, fLocal, float2(0.0, 1.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    m = max(m, sampleDotCell(iCell, fLocal, float2(0.0, -1.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    return m;
}

half4 compositeOver(half4 front, half4 back) {
    return front + back * (half(1.0) - front.a);
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0));
    float cornerR = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float px = max(uDensity, 1.0);
    float2 p = fragCoord - halfSize;

    float mainSdf = sdRoundRect(p, halfSize, cornerR);
    float effectiveSpread = max(uSpread * mix(0.25, 1.0, uEntry), 1.0);
    if (mainSdf > effectiveSpread + 2.0) {
        return half4(0.0);
    }

    float yFract = clamp((p.y + halfSize.y) / max(uSize.y, 1.0), 0.0, 1.0);

    // 1. Soft top-biased blurred panel + crisp body fill for strong label contrast
    float topBlur = (14.0 + 6.0 * uBoost) * px;
    float bottomBlur = (2.8 + 1.5 * uBoost) * px;
    float panelBlur = mix(topBlur, bottomBlur, yFract);
    float outerHaloMask = 1.0 - smoothstep(-panelBlur - 1.0, panelBlur + 1.0, mainSdf);
    float coreBodyMask = 1.0 - smoothstep(-1.2, 1.2, mainSdf);

    float haloAlpha = clamp(outerHaloMask * mix(0.28, 0.42, uIsDark) * uEntry, 0.0, 0.55);
    float bodyAlpha = coreBodyMask;
    half4 outCol = half4(uPanelColor.rgb * half(bodyAlpha), half(bodyAlpha));
    half4 softBg = half4(mix(uPanelColor.rgb, uGlowOuter.rgb, half(0.42)) * half(haloAlpha), half(haloAlpha));
    outCol = compositeOver(outCol, softBg);

    // 2. Dual-direction radial gradient inside pill core
    float radR = max(mix(110.0, 86.0, uEntry) * px, 1.0);
    float2 gradShift = float2(
        sin(uTime * 0.65) * halfSize.x * 0.28,
        cos(uTime * 0.48) * halfSize.y * 0.22 - halfSize.y * 0.20
    );
    float gradT = clamp(length(p - gradShift) / radR, 0.0, 1.0);
    half3 gradRgb = mix(uGlowInner.rgb, uGlowOuter.rgb, half(gradT));
    float gradAlpha = coreBodyMask * (0.28 + 0.14 * uBoost) * mix(0.75, 1.0, uEntry);
    outCol = compositeOver(half4(gradRgb * half(gradAlpha), half(gradAlpha)), outCol);

    // 3. Animated ripple light sweeping gently across the pill
    float ripplePhase = (p.x + sin(uTime * 0.9) * 50.0 * px) * (0.0175 / px) - uTime * 1.15;
    float rippleWave = 0.5 + 0.5 * sin(ripplePhase);
    float rippleBlur = 4.0 * px;
    float rippleEdge = 1.0 - smoothstep(-rippleBlur - 1.0, rippleBlur + 1.0, mainSdf);
    float rippleAlpha = rippleWave * rippleWave * rippleEdge * coreBodyMask * (0.14 + 0.12 * uBoost) * uEntry;
    outCol = compositeOver(half4(uGlowOuter.rgb * half(rippleAlpha), half(rippleAlpha)), outCol);

    // 4. Rim light with subtle rotating 3-harmonic wave distortion
    float rimDistort = rotatingWaveDistort(p, 2.6 * px, 0.022 / px, 0.35, uTime);
    float rimOuter = 1.0 - smoothstep(0.0, (24.0 + 8.0 * uBoost) * px, mainSdf - rimDistort);
    float rimInner = 1.0 - smoothstep(-10.0 * px, 0.5 * px, mainSdf + rimDistort * 0.5);
    float rimMask = clamp(rimOuter - rimInner * 0.55, 0.0, 1.0) * (1.0 - yFract * 0.45);
    float rimAlpha = rimMask * (0.24 + 0.14 * uBoost) * uEntry;
    half3 rimRgb = mix(uGlowOuter.rgb, half3(1.0), half(0.18));
    outCol = compositeOver(half4(rimRgb * half(rimAlpha), half(rimAlpha)), outCol);

    // 5. Wavy border light (smoothpeak band along SDF contour)
    float bDistort = rotatingWaveDistort(p, (2.2 + 1.4 * uBoost) * px, 0.032 / px, 0.42, uTime + 1.7);
    float bBlur = mix(18.0, 5.5, yFract) * px;
    float bStroke = (2.0 + 1.2 * uBoost) * px;
    float bBand = bandPeakMask(-bBlur - bStroke, 0.0, bBlur + bStroke * 0.4, mainSdf - bDistort);
    float bIntensity = mix(0.45, 0.90, yFract);
    float bAlpha = clamp(bBand * bIntensity * (0.34 + 0.20 * uBoost) * uEntry, 0.0, 0.68);
    half3 bRgb = mix(uBorderColor.rgb, uGlowInner.rgb, half(0.35));
    outCol = compositeOver(half4(bRgb * half(bAlpha), half(bAlpha)), outCol);

    // 6. 45°-rotated animated halftone soft-square dot field concentrated along pill edges
    float dotWaveX = 3.0 * px * threeHarmonicWave((p.x + uTime * 10.0 * px) * (0.018 / px));
    float innerW = (14.5 + 3.0 * uBoost) * px;
    float outerW = (24.0 + 8.0 * uBoost) * px;
    float dotBand = bandPeakMask(-innerW - dotWaveX, 0.5 * px, outerW + dotWaveX * 0.4, mainSdf);
    // Slightly stronger near upper edge and soft lower corners (matching pill screenshot)
    float yDotWeight = clamp(1.0 - 0.55 * yFract + 0.28 * smoothstep(0.65, 1.0, yFract), 0.0, 1.0);
    float dotAreaMask = dotBand * yDotWeight * uEntry;
    if (dotAreaMask > 0.002) {
        float gridPx = 3.5 * px;
        float minR = 0.24 * px;
        float maxR = (0.86 + 0.16 * uBoost) * px;
        float dBlur = 0.34 * px;
        float dots = halftoneDots(p, gridPx, minR, maxR, dBlur, 0.22, uTime);
        float dotAlpha = clamp(dots * dotAreaMask * (0.58 + 0.24 * uBoost) * mix(0.88, 1.0, uIsDark), 0.0, 0.92);
        // Keep dots crisp outside pill edge and softly blended inside so label stays super legible
        float insideAtten = mix(1.0, 0.42, coreBodyMask);
        dotAlpha *= insideAtten;
        half3 dotRgb = mix(uDotsColor.rgb, half3(1.0), half(0.28 + 0.16 * uBoost));
        outCol = compositeOver(half4(dotRgb * half(dotAlpha), half(dotAlpha)), outCol);
    }

    // 7. Outer spread fade (never clip abruptly)
    float spreadFade = 1.0 - smoothstep(0.0, effectiveSpread + 1.0, mainSdf);
    outCol *= half(spreadFade);

    float a = clamp(float(outCol.a), 0.0, 1.0);
    half3 rgb = clamp(outCol.rgb, half3(0.0), half3(a));
    return half4(rgb, half(a));
}
"""

private const val ENERGY_LOADER_AGSL = """
uniform float2 uSize;
uniform float uSpread;
uniform float uDensity;
uniform float uTime;
uniform float uRotRad;
uniform float uEnergyRotRad;
uniform float uFromShape;
uniform float uToShape;
uniform float uMorphT;
uniform float uPulse;
uniform float uFloatY;
uniform float uHaloBlur;
uniform float uHaloAlpha;
uniform float uIsDark;
layout(color) uniform half4 uPanelColor;
layout(color) uniform half4 uGlowInner;
layout(color) uniform half4 uGlowOuter;
layout(color) uniform half4 uDotsColor;

float2 rotatePt(float2 v, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float sdBox(float2 p, float2 b) {
    float2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float sdRoundedBox(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float sdPill(float2 p, float minDim) {
    float halfSeg = 0.14 * minDim;
    float radius = 0.34 * minDim;
    float2 q = float2(p.x, p.y - clamp(p.y, -halfSeg, halfSeg));
    return length(q) - radius;
}

float sdCookie4(float2 p, float minDim) {
    float baseR = 0.43 * minDim;
    float r = length(p);
    float a = atan(p.y, p.x);
    float lobe = baseR * (0.86 + 0.135 * cos(4.0 * a));
    return (r - lobe) * 0.78;
}

float sdCookie9(float2 p, float minDim) {
    float baseR = 0.44 * minDim;
    float r = length(p);
    float a = atan(p.y, p.x);
    float lobe = baseR * (0.90 + 0.095 * cos(9.0 * a));
    return (r - lobe) * 0.80;
}

float evalShape(float idx, float2 p, float minDim) {
    if (idx < 0.5) {
        return sdCookie4(p, minDim);
    } else if (idx < 1.5) {
        return sdCookie9(p, minDim);
    } else if (idx < 2.5) {
        return sdRoundedBox(p, float2(minDim * 0.39), minDim * 0.18);
    } else {
        return sdPill(p, minDim);
    }
}

float bandPeakMask(float v0, float peak, float v1, float v) {
    float rising = smoothstep(min(v0, peak - 0.001), peak, v);
    float falling = 1.0 - smoothstep(peak, max(v1, peak + 0.001), v);
    return mix(rising, falling, step(peak, v));
}

float hash21(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

float3 valueNoiseGrad(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float2 du = 6.0 * f * (1.0 - f);

    float a = hash21(i + float2(0.0, 0.0));
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));

    float k1 = b - a;
    float k2 = c - a;
    float k3 = a - b - c + d;

    float val = a + k1 * u.x + k2 * u.y + k3 * u.x * u.y;
    float2 grad = du * float2(k1 + k3 * u.y, k2 + k3 * u.x);
    return float3(val, grad.x, grad.y);
}

float sampleDotCell(
    float2 baseCell,
    float2 localF,
    float2 offset,
    float gridPx,
    float minR,
    float maxR,
    float dotBlurPx,
    float moveStrength,
    float t
) {
    float2 cid = baseCell + offset;
    float2 cellUv = (cid + 0.5) * gridPx;
    float driftAngle = 3.14159265 * sin(t * 0.1);
    float2 nCoord = rotatePt(cellUv * 0.00277, driftAngle) + t * float2(1.06, 0.62) * 0.28;
    float3 ng = valueNoiseGrad(nCoord);
    float nVal = clamp(ng.x, 0.0, 1.0);

    float theta = 6.2831853 * (nVal + t * 0.2) * 1.1;
    float2 disp = rotatePt(ng.yz * 2.0, theta);
    disp /= (1.0 + (abs(disp.x) + abs(disp.y)) / 0.35);

    float2 rel = (localF - (0.5 + offset + disp * moveStrength)) * gridPx;
    float rPx = mix(minR, maxR, nVal);
    float bPx = max(dotBlurPx * nVal, 0.65);
    float d = sdBox(rel, float2(rPx));
    float dotMask = 1.0 - smoothstep(-bPx, bPx, d);
    float cluster = smoothstep(0.18, 0.72, nVal);
    return dotMask * (0.30 + 0.70 * cluster);
}

float halftoneDots(float2 p, float gridPx, float minR, float maxR, float dotBlurPx, float moveStrength, float t) {
    float2 uvRot = float2(p.x - p.y, p.x + p.y) * 0.70710678;
    float2 g = uvRot / max(gridPx, 1.0);
    float2 iCell = floor(g);
    float2 fLocal = fract(g);

    float m = sampleDotCell(iCell, fLocal, float2(0.0, 0.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t);
    m = max(m, sampleDotCell(iCell, fLocal, float2(1.0, 0.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    m = max(m, sampleDotCell(iCell, fLocal, float2(-1.0, 0.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    m = max(m, sampleDotCell(iCell, fLocal, float2(0.0, 1.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    m = max(m, sampleDotCell(iCell, fLocal, float2(0.0, -1.0), gridPx, minR, maxR, dotBlurPx, moveStrength, t));
    return m;
}

half4 compositeOver(half4 front, half4 back) {
    return front + back * (half(1.0) - front.a);
}

half4 main(float2 fragCoord) {
    float minDim = max(min(uSize.x, uSize.y), 1.0);
    float px = max(uDensity, 1.0);
    float2 center = uSize * 0.5 + float2(0.0, uFloatY);
    float2 p = fragCoord - center;
    float2 pRot = rotatePt(p, uRotRad);

    // Quadratic Bézier SDF morph through intermediate rounded square (cornerRadius = size.y / 3)
    float dFrom = evalShape(uFromShape, pRot, minDim);
    float dTo = evalShape(uToShape, pRot, minDim);
    float dMid = sdRoundedBox(pRot, float2(minDim * 0.40), minDim * 0.30);
    float mt = clamp(uMorphT, 0.0, 1.0);
    float invMt = 1.0 - mt;
    float mainSdf = dFrom * (invMt * invMt) + dMid * (2.0 * invMt * mt) + dTo * (mt * mt);

    if (mainSdf > uSpread + 2.0) {
        return half4(0.0);
    }

    float yFract = clamp((p.y + minDim * 0.5) / minDim, 0.0, 1.0);

    // 1. Background soft halo blur
    float haloExtent = mix(uHaloBlur, 0.0, yFract * 0.72) + 1.0;
    float haloMask = (1.0 - smoothstep(0.0, haloExtent, mainSdf)) * uHaloAlpha * 0.75;
    half4 outCol = half4(uGlowOuter.rgb * half(haloMask), half(haloMask));

    // 2. Soft top-blurred panel body with rotating radial energy gradient
    float panelBlur = mix(10.0 * px, 1.5 * px, yFract);
    float panelMask = 1.0 - smoothstep(-panelBlur - 1.0, panelBlur + 1.0, mainSdf);
    float2 gradOrigin = rotatePt(float2(0.0, -minDim * 0.24), uEnergyRotRad);
    float gradT = clamp(length(p - gradOrigin) / max(minDim * 0.85, 1.0), 0.0, 1.0);
    half3 bodyRgb = mix(uGlowInner.rgb, uPanelColor.rgb, half(gradT * 0.78));
    bodyRgb = mix(bodyRgb, uGlowOuter.rgb, half(0.28 * (1.0 - yFract)));
    outCol = compositeOver(half4(bodyRgb * half(panelMask), half(panelMask)), outCol);

    // 3. Luminous contour border light
    float bBlur = mix(22.0, 12.0, yFract) * px;
    float bMask = bandPeakMask(-12.0 * px, 0.0, bBlur, mainSdf);
    float bAlpha = clamp(bMask * (0.28 + 0.18 * uPulse) * mix(0.75, 1.0, uIsDark), 0.0, 0.55);
    half3 bRgb = mix(uGlowOuter.rgb, half3(1.0), half(0.22));
    outCol = compositeOver(half4(bRgb * half(bAlpha), half(bAlpha)), outCol);

    // 4. Trailing pulse-modulated 45° halftone soft-square dots
    float topMask = smoothstep(-minDim * 0.55, minDim * 0.55, -p.y);
    float pulseVis = clamp(uPulse * 2.0, 0.0, 1.0);
    float dotBand = bandPeakMask(-15.0 * px, 0.0, 18.0 * px, mainSdf);
    float dotAreaMask = dotBand * (0.26 + 0.74 * topMask * pulseVis);
    if (dotAreaMask > 0.002) {
        float gridPx = 3.5 * px;
        float minR = 0.28 * px;
        float maxR = (0.94 + 0.20 * uPulse) * px;
        float dBlur = 0.36 * px;
        float dots = halftoneDots(p, gridPx, minR, maxR, dBlur, 0.26, uTime);
        float dotAlpha = clamp(dots * dotAreaMask * (0.56 + 0.26 * uPulse), 0.0, 0.88);
        half3 dotRgb = mix(uDotsColor.rgb, half3(1.0), half(0.26 + 0.16 * uPulse));
        outCol = compositeOver(half4(dotRgb * half(dotAlpha), half(dotAlpha)), outCol);
    }

    // 5. Outer spread fade
    float spreadFade = 1.0 - smoothstep(0.0, uSpread + 1.0, mainSdf);
    outCol *= half(spreadFade);

    float a = clamp(float(outCol.a), 0.0, 1.0);
    half3 rgb = clamp(outCol.rgb, half3(0.0), half3(a));
    return half4(rgb, half(a));
}
"""

private data class EnergyShaderPalette(
    val panel: Color,
    val glowInner: Color,
    val glowOuter: Color,
    val border: Color,
    val dots: Color
)

private fun sanitizeHue(deg: Double): Double {
    val m = deg % 360.0
    return if (m < 0.0) m + 360.0 else m
}

private fun buttonHueFactor(hue: Double): Double = when {
    hue <= 40.0 -> 0.5
    hue <= 95.0 -> 0.85
    hue <= 165.0 -> 0.65
    hue <= 220.0 -> 1.15
    hue <= 290.0 -> 1.0
    else -> 1.2
}

private fun loaderHueFactor(hue: Double): Double = when {
    hue <= 37.0 -> 1.5
    hue <= 97.0 -> 1.25
    hue <= 160.0 -> 0.48
    hue <= 203.0 -> 1.86
    hue <= 277.0 -> 1.14
    hue <= 332.0 -> 1.0
    else -> 1.5
}

/**
 * Harmonized HCT pair matching the Create My Widget button derivation (`otr.Q`):
 * shifts hue by ±24° (scaled by hue bucket & theme brightness) and lifts chroma by +8.
 */
private fun harmonizePair(seed: Color, isDark: Boolean, shiftSign: Double = 1.0): Pair<Color, Color> {
    val hct = Hct.fromInt(seed.toArgb())
    val modeScale = if (isDark) 1.0 else 1.1
    val delta = 24.0 * buttonHueFactor(hct.hue) * modeScale * shiftSign
    val chroma = (hct.chroma + 8.0).coerceIn(18.0, 96.0)
    val toneA = if (isDark) hct.tone.coerceIn(58.0, 82.0) else hct.tone.coerceIn(48.0, 74.0)
    val toneB = if (isDark) (toneA + 12.0).coerceAtMost(92.0) else (toneA + 16.0).coerceAtMost(88.0)
    val colorA = Color(Hct.from(sanitizeHue(hct.hue + delta), chroma, toneA).toInt())
    val colorB = Color(Hct.from(sanitizeHue(hct.hue - delta * 0.7), (chroma + 4.0).coerceAtMost(100.0), toneB).toInt())
    return colorA to colorB
}

private fun buildPillPalette(scheme: ColorScheme, isDark: Boolean): EnergyShaderPalette {
    val (p1a, p1b) = harmonizePair(scheme.primary, isDark, shiftSign = 1.0)
    val (_, p2b) = harmonizePair(scheme.tertiary, isDark, shiftSign = -1.0)
    val panel = scheme.primary
    return EnergyShaderPalette(
        panel = panel,
        glowInner = p1a,
        glowOuter = p2b,
        border = p1b,
        dots = p2b
    )
}

/**
 * Harmonized HCT palette matching the Create My Widget loader derivation (`hob.X`):
 * 21° hue shift × hue-bucket factor with chroma-linked minimum tone clamping.
 */
private fun buildLoaderPalette(scheme: ColorScheme, isDark: Boolean): EnergyShaderPalette {
    val seed = scheme.primary
    val hct = Hct.fromInt(seed.toArgb())
    val shiftedHue = sanitizeHue(hct.hue + 21.0 * loaderHueFactor(hct.hue))
    val chroma = (hct.chroma + 10.0).coerceIn(24.0, 92.0)
    val maxTone = if (isDark) 68.0 else 80.0
    val minTone = maxOf(28.0, 2.0 * chroma).coerceAtMost(maxTone)
    val colorA = Color(Hct.from(hct.hue, chroma, if (isDark) 62.0 else 72.0).toInt())
    val colorB = Color(Hct.from(shiftedHue, (chroma + 6.0).coerceAtMost(98.0), minTone.coerceAtLeast(if (isDark) 60.0 else 76.0)).toInt())
    val dotColor = Color(Hct.from(sanitizeHue(hct.hue + 14.0), (chroma + 12.0).coerceAtMost(100.0), if (isDark) 78.0 else 66.0).toInt())
    return EnergyShaderPalette(
        panel = colorA,
        glowInner = colorB,
        glowOuter = colorA,
        border = colorB,
        dots = dotColor
    )
}

/*
 * Keep RuntimeShader strictly isolated behind Any / @RequiresApi(35) so ART on Android 10–14
 * never resolves API 33+ shader classes during bytecode verification.
 */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun createEnergyPillShader(): Any? =
    runCatching { RuntimeShader(ENERGY_PILL_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun createEnergyLoaderShader(): Any? =
    runCatching { RuntimeShader(ENERGY_LOADER_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun updateEnergyPillPaint(
    shader: Any,
    paint: AndroidPaint,
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    spreadPx: Float,
    density: Float,
    timeSec: Float,
    entryProgress: Float,
    boost: Float,
    isDark: Boolean,
    palette: EnergyShaderPalette
) {
    val rs = shader as RuntimeShader
    rs.setFloatUniform("uSize", width, height)
    rs.setFloatUniform("uCornerRadius", cornerRadiusPx)
    rs.setFloatUniform("uSpread", spreadPx)
    rs.setFloatUniform("uDensity", density)
    rs.setFloatUniform("uTime", timeSec)
    rs.setFloatUniform("uEntry", entryProgress)
    rs.setFloatUniform("uBoost", boost)
    rs.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    rs.setColorUniform("uPanelColor", palette.panel.toArgb())
    rs.setColorUniform("uGlowInner", palette.glowInner.toArgb())
    rs.setColorUniform("uGlowOuter", palette.glowOuter.toArgb())
    rs.setColorUniform("uBorderColor", palette.border.toArgb())
    rs.setColorUniform("uDotsColor", palette.dots.toArgb())
    paint.shader = rs
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun updateEnergyLoaderPaint(
    shader: Any,
    paint: AndroidPaint,
    width: Float,
    height: Float,
    spreadPx: Float,
    density: Float,
    timeSec: Float,
    rotRad: Float,
    energyRotRad: Float,
    fromShape: Int,
    toShape: Int,
    morphT: Float,
    pulse: Float,
    floatYPx: Float,
    haloBlurPx: Float,
    haloAlpha: Float,
    isDark: Boolean,
    palette: EnergyShaderPalette
) {
    val rs = shader as RuntimeShader
    rs.setFloatUniform("uSize", width, height)
    rs.setFloatUniform("uSpread", spreadPx)
    rs.setFloatUniform("uDensity", density)
    rs.setFloatUniform("uTime", timeSec)
    rs.setFloatUniform("uRotRad", rotRad)
    rs.setFloatUniform("uEnergyRotRad", energyRotRad)
    rs.setFloatUniform("uFromShape", fromShape.toFloat())
    rs.setFloatUniform("uToShape", toShape.toFloat())
    rs.setFloatUniform("uMorphT", morphT)
    rs.setFloatUniform("uPulse", pulse)
    rs.setFloatUniform("uFloatY", floatYPx)
    rs.setFloatUniform("uHaloBlur", haloBlurPx)
    rs.setFloatUniform("uHaloAlpha", haloAlpha)
    rs.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    rs.setColorUniform("uPanelColor", palette.panel.toArgb())
    rs.setColorUniform("uGlowInner", palette.glowInner.toArgb())
    rs.setColorUniform("uGlowOuter", palette.glowOuter.toArgb())
    rs.setColorUniform("uDotsColor", palette.dots.toArgb())
    paint.shader = rs
}

/**
 * True when the device can safely render the AGSL EnergyShader pill button directly.
 * Callers should pass `color = Color.Transparent` to their `Surface` only when this is true
 * (and the button is enabled) so the shader never leaves a button blank.
 */
fun canRenderEnergyPillShader(): Boolean =
    AndroidVersionCompat.supportsInteractiveAgslButtonEffects &&
        !AppAnimationManager.isAnimationsRemoved

/**
 * Applies the Create My Widget EnergyShader effect behind a pill button (Generate Mix,
 * Update Daily Mix), rendering the soft top-biased blurred panel, radial gradient core,
 * ripple light, rim light, wavy border light, and 45° halftone soft-square dot field.
 *
 * Designed to be paired with `Surface(color = Color.Transparent, ...)` when enabled and
 * [canRenderEnergyPillShader] is true; falls back to drawing a solid rounded pill if
 * shader compilation fails on a vendor GPU driver.
 */
fun Modifier.createMyWidgetEnergyPill(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    spread: Dp = 32.dp,
    isDark: Boolean = true
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val scheme = MaterialTheme.colorScheme
        val palette = remember(scheme.primary, scheme.tertiary, isDark) {
            buildPillPalette(scheme, isDark)
        }
        val densityValue = LocalDensity.current.density
        val pillShader = remember { createEnergyPillShader() }
        val pillPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

        val entryAnim = remember { Animatable(0f) }
        val pressBoost = remember { Animatable(0f) }
        var timeSec by remember { mutableFloatStateOf(0f) }
        val coroutineScope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            entryAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
        }

        LaunchedEffect(pillShader != null) {
            if (pillShader == null) return@LaunchedEffect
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
            .pointerInput(Unit) {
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
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val cornerPx = cornerRadius.toPx().coerceAtLeast(0f)
                if (pillShader == null) {
                    // Safety fallback so a shader compilation error never renders an invisible button
                    drawRoundRect(
                        color = palette.panel,
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                    return@drawBehind
                }
                val spreadPx = spread.toPx().coerceAtLeast(1f)
                updateEnergyPillPaint(
                    shader = pillShader,
                    paint = pillPaint,
                    width = size.width,
                    height = size.height,
                    cornerRadiusPx = cornerPx,
                    spreadPx = spreadPx,
                    density = densityValue,
                    timeSec = timeSec,
                    entryProgress = entryAnim.value,
                    boost = pressBoost.value,
                    isDark = isDark,
                    palette = palette
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(
                        -spreadPx,
                        -spreadPx,
                        size.width + spreadPx,
                        size.height + spreadPx,
                        pillPaint
                    )
                }
            }
    }
}

private const val LOADER_MORPH_PERIOD_SEC = 1.15f
private const val LOADER_SHAPE_COUNT = 4
private const val LOADER_DRIFT_RAD_PER_SEC = (2.0 * PI / 20.0).toFloat()
private const val LOADER_ENERGY_RAD_PER_SEC = (2.0 * PI / 3.0).toFloat()
private const val LOADER_FLOAT_HALF_PERIOD_SEC = 2.5f
private const val DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Drop-in replacement stage for [AiLibraryIndicatorsAnimation] when the user selects
 * "Energy Shader" in Settings → Appearance. Renders the Create My Widget morphing
 * 4-shape SDF blob (Cookie4 → Cookie9 → RoundedBox → Pill) with spring rotation,
 * continuous drift, pulse triangle wave, Y-float, soft halo blur, and trailing
 * 45° halftone soft-square dots.
 */
@Composable
internal fun EnergyShaderStage(
    isGenerating: Boolean,
    isSuccess: Boolean = false,
    @Suppress("UNUSED_PARAMETER") status: String? = null,
    externalSuccessProgress: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val palette = remember(scheme.primary, isDark) {
        buildLoaderPalette(scheme, isDark)
    }
    val density = LocalDensity.current
    val densityValue = density.density
    val haptic = LocalHapticFeedback.current
    val animationsRemoved = AppAnimationManager.isAnimationsRemoved
    val supportsAgsl = AndroidVersionCompat.supportsInteractiveAgslButtonEffects

    val loaderShader = remember(supportsAgsl) {
        if (supportsAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            createEnergyLoaderShader()
        } else {
            null
        }
    }
    val loaderPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    val enterOffsetY = remember { Animatable(if (isGenerating) 0f else with(density) { 42.dp.toPx() }) }
    val enterScale = remember { Animatable(if (isGenerating) 0.72f else 0.65f) }
    val enterAlpha = remember { Animatable(0f) }

    var sheetSettled by remember(isGenerating) { mutableStateOf(isGenerating) }
    LaunchedEffect(isGenerating) {
        if (!isGenerating) {
            sheetSettled = false
            enterOffsetY.snapTo(with(density) { 42.dp.toPx() })
            enterScale.snapTo(0.65f)
            enterAlpha.snapTo(0f)
            delay(280L)
            sheetSettled = true
        } else {
            sheetSettled = true
            enterOffsetY.snapTo(with(density) { 32.dp.toPx() })
            enterScale.snapTo(0.72f)
            enterAlpha.snapTo(0f)
        }
        launch {
            enterOffsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 180f))
        }
        launch {
            enterScale.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 180f))
        }
        launch {
            enterAlpha.animateTo(1f, tween(durationMillis = 360))
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    var targetStep by remember { mutableIntStateOf(0) }
    var fromShape by remember { mutableIntStateOf(0) }
    var toShape by remember { mutableIntStateOf(0) }
    val springAngleDeg = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val triggerMorphStep = remember(animationsRemoved) {
        {
            if (!animationsRemoved) {
                val nextStep = targetStep + 1
                fromShape = toShape
                toShape = nextStep % LOADER_SHAPE_COUNT
                targetStep = nextStep
                scope.launch {
                    springAngleDeg.animateTo(
                        targetValue = nextStep * 90f,
                        animationSpec = spring(
                            dampingRatio = 0.5f,
                            stiffness = 200f,
                            visibilityThreshold = 0.01f
                        )
                    )
                }
            }
        }
    }

    LaunchedEffect(animationsRemoved, isSuccess) {
        if (animationsRemoved || isSuccess) return@LaunchedEffect
        while (true) {
            delay((LOADER_MORPH_PERIOD_SEC * 1000f).toLong())
            triggerMorphStep()
        }
    }

    LaunchedEffect(animationsRemoved, loaderShader != null) {
        if (animationsRemoved || loaderShader == null) return@LaunchedEffect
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

    val internalSuccessProgress = remember { Animatable(0f) }
    LaunchedEffect(isSuccess, externalSuccessProgress == null) {
        if (externalSuccessProgress == null) {
            if (isSuccess) {
                internalSuccessProgress.animateTo(1f, tween(1380, easing = LinearEasing))
            } else {
                internalSuccessProgress.snapTo(0f)
            }
        }
    }

    val containerHeight by animateDpAsState(
        targetValue = if (isGenerating) 340.dp else 252.dp,
        animationSpec = tween(durationMillis = 480),
        label = "energy_stage_height"
    )
    val blobSize by animateDpAsState(
        targetValue = if (isGenerating) 216.dp else 184.dp,
        animationSpec = tween(durationMillis = 480),
        label = "energy_blob_size"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight)
            .let { base ->
                if (!isGenerating && !isSuccess && sheetSettled) {
                    base.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        triggerMorphStep()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                } else {
                    base
                }
            }
            .graphicsLayer {
                val p = externalSuccessProgress?.invoke() ?: internalSuccessProgress.value
                if (isSuccess && p > 0f) {
                    val expandT = ((p - 0.32f) / 0.38f).coerceIn(0f, 1f)
                    val expandEase = FastOutSlowInEasing.transform(expandT)
                    val revealT = ((p - 0.70f) / 0.30f).coerceIn(0f, 1f)
                    val portalAlpha = (1f - FastOutSlowInEasing.transform(revealT)).coerceIn(0f, 1f)
                    val zoom = 1f + 4.8f * expandEase
                    scaleX = zoom
                    scaleY = zoom
                    alpha = portalAlpha
                } else {
                    translationY = enterOffsetY.value
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (sheetSettled || isGenerating) {
            if (loaderShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                Box(
                    modifier = Modifier
                        .size(blobSize)
                        .drawBehind {
                            if (size.width <= 1f || size.height <= 1f) return@drawBehind
                            val spreadPx = 48.dp.toPx()
                            val haloBlurPx = 27.dp.toPx()
                            val t = timeSec
                            val morphT = if (targetStep == 0) {
                                0f
                            } else {
                                ((springAngleDeg.value - (targetStep - 1) * 90f) / 90f).coerceIn(0f, 1f)
                            }
                            val rotRad = if (animationsRemoved) {
                                0f
                            } else {
                                springAngleDeg.value * DEG_TO_RAD + t * LOADER_DRIFT_RAD_PER_SEC
                            }
                            val energySpeed = if (isGenerating) 1.55f else 1f
                            val energyRotRad = if (animationsRemoved) 0f else t * LOADER_ENERGY_RAD_PER_SEC * energySpeed
                            val localPhase = t % LOADER_MORPH_PERIOD_SEC
                            val peakTime = min(0.3f, 0.4f * LOADER_MORPH_PERIOD_SEC)
                            val pulse = if (animationsRemoved) {
                                0.35f
                            } else if (localPhase < peakTime) {
                                localPhase / peakTime
                            } else {
                                (1f - (localPhase - peakTime) / (LOADER_MORPH_PERIOD_SEC - peakTime)).coerceIn(0f, 1f)
                            }
                            val floatTri = 1f - abs(((t / LOADER_FLOAT_HALF_PERIOD_SEC) % 2f) - 1f)
                            val floatYPx = if (animationsRemoved) {
                                0f
                            } else {
                                (FastOutSlowInEasing.transform(floatTri) - 0.5f) * 22.dp.toPx()
                            }

                            updateEnergyLoaderPaint(
                                shader = loaderShader,
                                paint = loaderPaint,
                                width = size.width,
                                height = size.height,
                                spreadPx = spreadPx,
                                density = densityValue,
                                timeSec = t,
                                rotRad = rotRad,
                                energyRotRad = energyRotRad,
                                fromShape = fromShape,
                                toShape = toShape,
                                morphT = morphT,
                                pulse = pulse,
                                floatYPx = floatYPx,
                                haloBlurPx = haloBlurPx,
                                haloAlpha = if (isDark) 0.56f else 0.48f,
                                isDark = isDark,
                                palette = palette
                            )
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawRect(
                                    -spreadPx,
                                    -spreadPx,
                                    size.width + spreadPx,
                                    size.height + spreadPx,
                                    loaderPaint
                                )
                            }
                        }
                )
            } else {
                // Graceful Compose Canvas fallback on API < 35 or shader failure
                Canvas(modifier = Modifier.size(blobSize)) {
                    val s = min(size.width, size.height) * 0.78f
                    val topLeft = Offset((size.width - s) * 0.5f, (size.height - s) * 0.5f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.glowInner.copy(alpha = 0.45f), Color.Transparent),
                            radius = size.minDimension * 0.62f
                        )
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(palette.glowInner, palette.panel)),
                        topLeft = topLeft,
                        size = Size(s, s),
                        cornerRadius = CornerRadius(s * 0.28f, s * 0.28f)
                    )
                }
            }
        }
    }
}
