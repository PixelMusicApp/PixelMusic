package com.saurav.pixelmusic.presentation.components

import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import kotlin.math.sin

/**
 * Clean-room AGSL EnergyShader engine matching Google "Create My Widget" (`lap` + `laj` + `haj` + `kzt`/`kzr`):
 * - Dynamic HCT-harmonized accent pairs derived from Material 3 [ColorScheme] (`otr.Q` & `hob.X`).
 * - Exact directional blur & rounding light (NOT uniform blur everywhere!):
 *   - Pill (`haj.c`): soft top blur fading to crisp bottom edge (`3.dp`), oscillating left-to-right
 *     ripple wave (`oscDist = 50.dp`, `freq = 0.0175`), directional rim light (`width = 23.6.dp`),
 *     wavy border light (`smoothpeak` + 3-harmonic `rotatingDistortionMask`), and 45° halftone
 *     soft-square (`sdBox`) dots in CELL coordinates with negative `minRadius = -0.07` (so dots form
 *     sparse organic clusters), `moveStrength = 2.0`, `yGradientWeight = -1.0` (top-to-bottom fade),
 *     and `rippleMix` synchronization so dot clusters sweep cleanly with the ripple.
 *   - Morphing blob loader (`kzt` + `kzr` + `hgi.a`): cycles `sdCookie4` (exact parabola cubic),
 *     `sdCookie9` (subtle 9-lobe cookie), `sdRoundedBox`, and `sdPill` every `1.15s` via quadratic
 *     Bézier SDF blend through an intermediate rounded square (`cornerRadius = size.y / 3`).
 *     Its blur (`10.dp * pulse` -> `0.dp`), halo (`27.dp` -> `0.dp`), radial gradient, and border
 *     light (`topIntensity = 0.8` -> `bottomIntensity = 0.0`) all rotate smoothly around the shape
 *     at `inLoaderRotationEnergy` (`120°/s` + `18°/s` drift), keeping one side razor sharp while the
 *     glowing side rounds around it. Dots appear on the trailing edge modulated by `saturate(pulse * 2)`.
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

const float PI = 3.14159265359;
const float TWO_PI = 6.28318530718;

float2 rotatePt(float2 v, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float remap(float value, float inMin, float inMax, float outMin, float outMax) {
    return outMin + (value - inMin) * (outMax - outMin) / (inMax - inMin);
}

float sdCircle(float2 p, float r) {
    return length(p) - r;
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float sdBox(float2 p, float2 b) {
    float2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float dotShape(float2 p, float r, float blur) {
    float d = sdBox(p, float2(r));
    float safeBlur = max(blur, 0.0001);
    return 1.0 - smoothstep(-safeBlur, safeBlur, d);
}

float smoothpeak(float v0, float peak, float v1, float v) {
    const float EPS = 0.0001;
    float safe_v0 = min(v0, peak - EPS);
    float safe_v1 = max(v1, peak + EPS);
    float rising = smoothstep(safe_v0, peak, v);
    float falling = 1.0 - smoothstep(peak, safe_v1, v);
    return mix(rising, falling, step(peak, v));
}

float sinWaves(float x) {
    return sin(x * 2.0)
        + sin((x + 0.2) * 12.0) * 0.12
        + sin((x + 13.0) * 2.555) * 0.28;
}

float rotatingDistortionMask(float2 p, float2 center, float amp, float freq, float speed, float t) {
    float2 rotatedUv = rotatePt(p, -t * speed) + center;
    float sinX = sinWaves(rotatedUv.x * freq);
    float sinY = sinWaves(rotatedUv.y * freq);
    return amp * (length(float2(sinX, sinY)) / 1.41421356237);
}

float yFractOf(float pY, float sizeY) {
    return clamp(remap(pY, -sizeY * 0.5, sizeY * 0.5, 0.0, 1.0), 0.0, 1.0);
}

float trigValueHash(float2 uv) {
    return fract(sin(dot(uv, float2(12.9898, 78.233))) * 43758.5453);
}

float3 valueGradientNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float2 du = 6.0 * f * (1.0 - f);

    float a = trigValueHash(i + float2(0.0, 0.0));
    float b = trigValueHash(i + float2(1.0, 0.0));
    float c = trigValueHash(i + float2(0.0, 1.0));
    float d = trigValueHash(i + float2(1.0, 1.0));

    float k0 = a;
    float k1 = b - a;
    float k2 = c - a;
    float k3 = a - b - c + d;

    float value = k0 + k1 * u.x + k2 * u.y + k3 * u.x * u.y;
    float2 gradient = du * float2(k1 + k3 * u.y, k2 + k3 * u.x);
    return float3(value, gradient.x, gradient.y);
}

float sampleDotCell(
    float2 cellI,
    float2 cellF,
    float2 neighborDir,
    float gridPx,
    float spatialScale,
    float minR,
    float maxR,
    float blurAmt,
    float moveStrength,
    float t
) {
    float2 neighborID = cellI + neighborDir;
    float2 cellCenterUV = (neighborID + 0.5) * gridPx;

    float2 drift = t * float2(1.06, 0.62);
    float2 basePos = cellCenterUV * spatialScale;
    float2 transformedID = rotatePt(basePos, PI * sin(t * 0.1)) + drift;

    float3 n = valueGradientNoise(transformedID);
    float noiseVal = clamp(n.x, 0.0, 1.0);
    float2 noiseGrad = n.yz;

    float theta = TWO_PI * (noiseVal + t * 0.2) * 1.1;
    float2 displacement = rotatePt(noiseGrad * 2.0, theta);
    float manhattanDist = abs(displacement.x) + abs(displacement.y);
    displacement = displacement / (1.0 + manhattanDist / 0.35);

    // Cell-unit coordinates matching lap_init.java exactly
    float2 circleCenter = neighborDir + displacement * moveStrength;
    float2 relPos = cellF - (0.5 + circleCenter);
    float blur = blurAmt * noiseVal;
    float radius = mix(minR, maxR, noiseVal);
    return dotShape(relPos, radius, blur);
}

float computeHalftoneDots(float2 fragCoord, float2 center, float gridPx, float spatialScale, float minR, float maxR, float blurAmt, float moveStrength, float t) {
    float2 uv = fragCoord - center;
    uv = 0.70710678118 * float2(uv.x - uv.y, uv.x + uv.y);
    float2 p = uv / max(gridPx, 1.0);
    float2 iCell = floor(p);
    float2 fLocal = fract(p);

    // Unrolled 5-tile cross neighbor search matching Create My Widget
    float mask = sampleDotCell(iCell, fLocal, float2(0.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t);
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(1.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(-1.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(0.0, 1.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(0.0, -1.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    return mask;
}

half4 normalBlendPreMulti(half4 back, half4 front) {
    return front + back * (half(1.0) - front.a);
}

half4 main(float2 fragCoord) {
    float2 size = max(uSize, float2(1.0));
    float2 halfSize = size * 0.5;
    float2 center = halfSize;
    float px = max(uDensity, 1.0);
    float cornerR = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - center;

    float mainSdf = sdRoundRect(p, halfSize, cornerR);
    float effectiveSpread = max(uSpread * mix(0.15, 1.0, uEntry), 1.0);
    if (mainSdf > effectiveSpread + 2.0) {
        return half4(0.0);
    }

    float yFract = yFractOf(p.y, size.y);

    // Calm, silky left-to-right ripple oscillation (slowed for smooth ambient feel)
    float slowTime = uTime * 0.55;
    float rippleOscDist = 50.0 * px;
    float rippleFreq = 0.0175;
    float rippleSpeed = 0.62 + 0.40 * uBoost;
    float2 rippleCenter = center + float2(sin(slowTime) * rippleOscDist, 0.0);
    float rippleDist = length(fragCoord - rippleCenter);
    float ripple = clamp(remap(sin(rippleDist * rippleFreq - uTime * rippleSpeed), -1.0, 1.0, 0.0, 1.0), 0.0, 1.0);
    float rippleBlurRadius = ripple * (4.5 + 1.5 * uBoost) * px;

    // Pure continuous directional panel blur (no hard coreMask seam on rounded shoulders!)
    // Richer blur matching Create My Widget (32.dp top dissolving softly -> 6.dp plush bottom edge)
    float panelTopBlur = (32.0 + 5.0 * uBoost) * px;
    float panelBottomBlur = (6.0 + 1.5 * uBoost) * px;
    float panelBlurRadius = mix(panelTopBlur, panelBottomBlur, yFract);
    float blurRadius = panelBlurRadius + rippleBlurRadius;
    // Note: keep smoothstep edge0 < edge1 for Adreno/Mali correctness
    float blurredSdfMask = 1.0 - smoothstep(-blurRadius - 1.0, blurRadius + 1.0, mainSdf);

    // 1. Panel fill (single continuous blurred SDF mask so left/right caps never clip sharply)
    half4 finalColor = half4(uPanelColor.rgb * half(blurredSdfMask), half(blurredSdfMask));

    // 2. Ripple light sweeping gently left-to-right across pill
    float rippleLightAlpha = (0.34 + 0.22 * uBoost) * uEntry;
    half4 rippleLight = half4(uGlowOuter.rgb, half(1.0)) * half(ripple * blurredSdfMask * rippleLightAlpha);
    finalColor = normalBlendPreMulti(finalColor, rippleLight);

    // 3. Vertical radial gradient anchored at bottom center (direction = 1, ratio = 0.5, radius = 80.dp)
    float radRadius = max(80.0 * px, 1.0);
    float2 radCenter = center + float2(0.0, halfSize.y);
    float radCircle = sdCircle((fragCoord - radCenter) * float2(0.5, 1.0), radRadius);
    float radMask = clamp(1.0 - smoothstep(-radRadius, 1.0, radCircle), 0.0, 1.0);
    half3 radRgb = mix(uGlowOuter.rgb, uGlowInner.rgb, half(radMask));
    half4 gradientColor = half4(radRgb * half(radMask), half(radMask));

    // 4. Soft directional Rim Light (outer minus inner shifted shape with gentle wave distortion)
    float rimWidth = 22.0 * px;
    float rimDistort = rotatingDistortionMask(p, center, 1.8 * px, 0.022 / px, 0.26, uTime);
    float2 rimInnerSize = max(halfSize + float2(-rimWidth * 0.5, rimWidth * 0.5), float2(2.0));
    float2 rimInnerCenter = center + float2(0.0, -rimWidth * 0.65);
    float2 rimOuterCenter = center + float2(0.0, rimWidth * 0.12);
    float rimInnerSdf = sdRoundRect(fragCoord - rimInnerCenter, rimInnerSize, cornerR);
    float rimOuterSdf = sdRoundRect(fragCoord - rimOuterCenter, halfSize, cornerR);
    float rimBlur = mix(56.0, 28.0, yFract) * px;
    float blurredRimInner = 1.0 - smoothstep(-1.0 - rimBlur, 1.0 + rimBlur, rimInnerSdf + rimDistort);
    float blurredRimOuter = 1.0 - smoothstep(-1.0 - rimBlur, 1.0 + rimBlur, rimOuterSdf);
    float rimMask = clamp(blurredRimOuter - blurredRimInner, 0.0, 1.0);
    float rimAlpha = (0.42 + 0.20 * uBoost) * uEntry;
    finalColor = normalBlendPreMulti(finalColor, gradientColor * half(rimMask * blurredSdfMask * rimAlpha));

    // 5. Soft wavy border light (bottom-weighted, calm wave speed)
    float borderBlur = mix(58.0, 10.0, yFract) * px * 0.38;
    float borderStroke = (2.0 + 1.2 * uBoost) * px;
    float borderDistort = rotatingDistortionMask(p, center, 1.6 * px * (1.0 + 0.4 * uBoost), 0.069672 / px, 0.48, uTime);
    float borderIntensity = mix(0.42, 0.92, yFract);
    float internalDist = borderBlur + borderStroke * 0.5 + borderDistort;
    float externalDist = borderBlur + borderStroke * 0.5;
    float borderMask = smoothpeak(-internalDist, 0.0, externalDist, mainSdf) * borderIntensity;
    float borderAlpha = (0.38 + 0.22 * uBoost) * uEntry;
    finalColor = normalBlendPreMulti(finalColor, half4(uBorderColor.rgb, half(1.0)) * half(borderMask * blurredSdfMask * borderAlpha));

    // 6. Create My Widget 45° halftone soft-square dots in CELL units
    // Positioned visibly along the upper blurred aura and rounded ends, sweeping with the ripple
    float innerStroke = 18.0 * px;
    float outerStroke = 44.0 * px;
    float yDotWeight = clamp(1.0 - yFract * 0.92, 0.0, 1.0);
    float dotAreaMask = yDotWeight
        * smoothpeak(-innerStroke, 0.0, outerStroke, mainSdf)
        * (0.38 + 0.62 * blurredSdfMask)
        * uEntry;

    if (dotAreaMask > 0.002) {
        float gridPx = 3.5 * px;
        float spatialScale = 0.0020 * px;
        float dotMask = computeHalftoneDots(
            fragCoord,
            center,
            gridPx,
            spatialScale,
            -0.07,
            0.39 + 0.08 * uBoost,
            0.10,
            2.0,
            uTime * 0.55
        );
        float rippleDotMix = mix(0.28, 1.0, ripple);
        // Gently soften dots directly behind the center label so typography stays razor sharp
        float labelClear = 0.45 + 0.55 * smoothstep(4.0 * px, 18.0 * px, abs(p.y));
        float dotsAlpha = (0.90 + 0.16 * uBoost) * mix(0.95, 1.0, uIsDark);
        float finalDotMask = clamp(dotMask * dotAreaMask * rippleDotMix * labelClear * dotsAlpha, 0.0, 0.95);
        half4 coloredDots = half4(uDotsColor.rgb * half(finalDotMask), half(finalDotMask));
        finalColor = normalBlendPreMulti(finalColor, coloredDots);
    }

    // 7. Clean outer spread fade
    float spreadFade = 1.0 - smoothstep(0.0, 1.0 + effectiveSpread, mainSdf);
    finalColor *= half(spreadFade);

    float a = clamp(float(finalColor.a), 0.0, 1.0);
    half3 rgb = clamp(finalColor.rgb, half3(0.0), half3(a));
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

const float PI = 3.14159265359;
const float TWO_PI = 6.28318530718;

float2 rotatePt(float2 v, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float remap(float value, float inMin, float inMax, float outMin, float outMax) {
    return outMin + (value - inMin) * (outMax - outMin) / (inMax - inMin);
}

float yFractOf(float pY, float sizeY) {
    return clamp(remap(pY, -sizeY * 0.5, sizeY * 0.5, 0.0, 1.0), 0.0, 1.0);
}

float sdBox(float2 p, float2 b) {
    float2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float sdRoundedBox(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// Exact Create My Widget sdPill (Lkzd)
float sdPillExact(float2 p, float sizeY) {
    float2 d = abs(p) - float2(0.0, sizeY * 0.2);
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - sizeY;
}

// Exact Create My Widget sdCookie4 (Lkzd) with NaN guards for Adreno/Mali
float sdCookie4Exact(float2 pos, float sizeY) {
    const float k = 0.15;
    float s = max(sizeY * 0.6, 1.0);
    float2 p0 = abs(pos / s);
    float2 p1 = float2(abs(p0.x - p0.y), 1.0 - p0.x - p0.y) * 0.70710678;

    float pp = (k - p1.y - 0.25 / k) / (6.0 * k);
    float qq = p1.x / (k * k * 16.0);
    float h = qq * qq - pp * pp * pp;

    float x;
    if (h > 0.0) {
        float r = sqrt(h);
        float a = qq + r;
        float b = abs(qq - r);
        float sgn = (r - qq >= 0.0) ? 1.0 : -1.0;
        float ca = (a >= 0.0 ? 1.0 : -1.0) * pow(max(abs(a), 1e-7), 0.33333334);
        x = ca - pow(max(b, 1e-7), 0.33333334) * sgn;
    } else {
        float r = sqrt(max(pp, 1e-7));
        x = 2.0 * r * cos(acos(clamp(qq / max(pp * r, 1e-6), -1.0, 1.0)) / 3.0);
    }
    x = min(x, 0.70710678);

    float2 z = float2(x, k * (1.0 - 2.0 * x * x)) - p1;
    float sy = (z.y >= 0.0) ? 1.0 : -1.0;
    return (length(z) * sy - 0.9) * sizeY;
}

// Exact Create My Widget sdCookie9 (Lkzd)
float sdCookie9Exact(float2 p, float sizeY) {
    float angle = atan(p.y, p.x);
    float2 q = p / max(sizeY * 0.6, 1.0);
    float r = length(q);
    float cosWave = cos(angle * 9.0);
    float normalised = cosWave * 0.4 + 0.5;
    return (r - 2.0 + normalised * 0.25) * sizeY;
}

float evalShape(float idx, float2 p, float minDim) {
    if (idx < 0.5) {
        return sdCookie4Exact(p, minDim * 0.36);
    } else if (idx < 1.5) {
        return sdCookie9Exact(p, minDim * 0.30);
    } else if (idx < 2.5) {
        return sdRoundedBox(p, float2(minDim * 0.36), minDim * 0.16);
    } else {
        return sdPillExact(p, minDim * 0.32);
    }
}

float smoothpeak(float v0, float peak, float v1, float v) {
    const float EPS = 0.0001;
    float safe_v0 = min(v0, peak - EPS);
    float safe_v1 = max(v1, peak + EPS);
    float rising = smoothstep(safe_v0, peak, v);
    float falling = 1.0 - smoothstep(peak, safe_v1, v);
    return mix(rising, falling, step(peak, v));
}

float dotShape(float2 p, float r, float blur) {
    float d = sdBox(p, float2(r));
    float safeBlur = max(blur, 0.0001);
    return 1.0 - smoothstep(-safeBlur, safeBlur, d);
}

float trigValueHash(float2 uv) {
    return fract(sin(dot(uv, float2(12.9898, 78.233))) * 43758.5453);
}

float3 valueGradientNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float2 du = 6.0 * f * (1.0 - f);

    float a = trigValueHash(i + float2(0.0, 0.0));
    float b = trigValueHash(i + float2(1.0, 0.0));
    float c = trigValueHash(i + float2(0.0, 1.0));
    float d = trigValueHash(i + float2(1.0, 1.0));

    float k0 = a;
    float k1 = b - a;
    float k2 = c - a;
    float k3 = a - b - c + d;

    float value = k0 + k1 * u.x + k2 * u.y + k3 * u.x * u.y;
    float2 gradient = du * float2(k1 + k3 * u.y, k2 + k3 * u.x);
    return float3(value, gradient.x, gradient.y);
}

float sampleDotCell(
    float2 cellI,
    float2 cellF,
    float2 neighborDir,
    float gridPx,
    float spatialScale,
    float minR,
    float maxR,
    float blurAmt,
    float moveStrength,
    float t
) {
    float2 neighborID = cellI + neighborDir;
    float2 cellCenterUV = (neighborID + 0.5) * gridPx;

    float2 drift = t * float2(1.06, 0.62);
    float2 basePos = cellCenterUV * spatialScale;
    float2 transformedID = rotatePt(basePos, PI * sin(t * 0.1)) + drift;

    float3 n = valueGradientNoise(transformedID);
    float noiseVal = clamp(n.x, 0.0, 1.0);
    float2 noiseGrad = n.yz;

    float theta = TWO_PI * (noiseVal + t * 0.2) * 1.1;
    float2 displacement = rotatePt(noiseGrad * 2.0, theta);
    float manhattanDist = abs(displacement.x) + abs(displacement.y);
    displacement = displacement / (1.0 + manhattanDist / 0.35);

    float2 circleCenter = neighborDir + displacement * moveStrength;
    float2 relPos = cellF - (0.5 + circleCenter);
    float blur = blurAmt * noiseVal;
    float radius = mix(minR, maxR, noiseVal);
    return dotShape(relPos, radius, blur);
}

float computeHalftoneDots(float2 fragCoord, float2 center, float gridPx, float spatialScale, float minR, float maxR, float blurAmt, float moveStrength, float t) {
    float2 uv = fragCoord - center;
    uv = 0.70710678118 * float2(uv.x - uv.y, uv.x + uv.y);
    float2 p = uv / max(gridPx, 1.0);
    float2 iCell = floor(p);
    float2 fLocal = fract(p);

    float mask = sampleDotCell(iCell, fLocal, float2(0.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t);
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(1.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(-1.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(0.0, 1.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(0.0, -1.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    return mask;
}

half4 normalBlendPreMulti(half4 back, half4 front) {
    return front + back * (half(1.0) - front.a);
}

half4 main(float2 fragCoord) {
    float minDim = max(min(uSize.x, uSize.y), 1.0);
    float px = max(uDensity, 1.0);
    float2 center = uSize * 0.5 + float2(0.0, uFloatY);
    float2 p = fragCoord - center;
    float2 pRot = rotatePt(p, uRotRad);
    float2 pEnergy = rotatePt(p, uEnergyRotRad);

    // Quadratic Bézier SDF blend through intermediate rounded square (cornerRadius = size.y / 3)
    float dFrom = evalShape(uFromShape, pRot, minDim);
    float dTo = evalShape(uToShape, pRot, minDim);
    float dMid = sdRoundedBox(pRot, float2(minDim * 0.36), minDim * 0.24);
    float mt = clamp(uMorphT, 0.0, 1.0);
    float invMt = 1.0 - mt;
    float mainSdf = dFrom * (invMt * invMt) + dMid * (2.0 * invMt * mt) + dTo * (mt * mt);

    if (mainSdf > uSpread + 2.0) {
        return half4(0.0);
    }

    // Rotating energy axis: one side stays SHARP (0 blur!), opposite side gets soft pulse blur & halo
    float yFract = yFractOf(pRot.y, minDim);
    float yFractEnergy = yFractOf(pEnergy.y, minDim);

    // Directional panel blur tuned slightly higher for a softer organic edge while keeping orbiting contrast
    float panelBlurRadius = mix(18.0 * px * (0.40 + 0.60 * uPulse), 3.0 * px, yFractEnergy);
    float blurredSdfMask = 1.0 - smoothstep(-panelBlurRadius - 1.0, panelBlurRadius + 1.0, mainSdf);

    // 1. Directional background halo blur (exact lap_init calculateBackgroundBlur)
    float bgBlurAmt = mix(uHaloBlur, 4.0 * px, yFractEnergy);
    float bgBlurMask = (1.0 - smoothstep(0.0, 1.0 + bgBlurAmt, mainSdf)) * 0.55;
    half4 finalColor = half4(uPanelColor.rgb * half(bgBlurMask * uHaloAlpha * 0.80), half(bgBlurMask * uHaloAlpha * 0.80));

    // 2. Panel fill with rotating energy gradient (kzt: direction = 0, radius = 130.dp)
    float radRadius = max(130.0 * px, 1.0);
    float gradMask = clamp(1.0 - smoothstep(0.0, radRadius, yFractEnergy * minDim), 0.0, 1.0);
    half3 bodyRgb = mix(uPanelColor.rgb, uGlowInner.rgb, half(gradMask * 0.65));
    finalColor = normalBlendPreMulti(finalColor, half4(bodyRgb * half(blurredSdfMask), half(blurredSdfMask)));

    // 3. Directional rotating border highlight (exact kzo case 7: topIntensity=0.8, bottomIntensity=0.0, stroke=12.dp)
    float borderBlur = mix(4.0 * px, 18.0 * px, yFractEnergy);
    float borderIntensity = mix(0.8, 0.0, yFractEnergy);
    float borderDist = borderBlur + 6.0 * px;
    float borderMask = smoothpeak(-borderDist, 0.0, borderDist, mainSdf) * borderIntensity;
    half3 bRgb = mix(uGlowOuter.rgb, half3(1.0), half(0.18));
    finalColor = normalBlendPreMulti(finalColor, half4(bRgb, half(1.0)) * half(borderMask * blurredSdfMask * 0.65));

    // 4. Exact kzt halftone dots on trailing top half, pulsing cleanly via saturate(pulse * 2)
    float trailingMask = (1.0 - smoothstep(-100.0 * px, 100.0 * px, pRot.y)) * clamp(uPulse * 2.0, 0.0, 1.0);
    float dotBand = smoothpeak(-15.0 * px, 0.0, 15.0 * px, mainSdf);
    float dotAreaMask = dotBand * trailingMask;
    if (dotAreaMask > 0.002) {
        float gridPx = 3.5 * px;
        float spatialScale = 0.00277 * px;
        float dotMask = computeHalftoneDots(
            fragCoord,
            center,
            gridPx,
            spatialScale,
            -0.07,
            0.34,
            0.10,
            2.0,
            uTime
        );
        float finalDotMask = dotMask * dotAreaMask * mix(0.82, 0.96, uIsDark);
        half4 coloredDots = half4(uDotsColor.rgb * half(finalDotMask), half(finalDotMask));
        finalColor = normalBlendPreMulti(finalColor, coloredDots);
    }

    // 5. Outer spread fade
    float spreadFade = 1.0 - smoothstep(0.0, 1.0 + uSpread, mainSdf);
    finalColor *= half(spreadFade);

    float a = clamp(float(finalColor.a), 0.0, 1.0);
    half3 rgb = clamp(finalColor.rgb, half3(0.0), half3(a));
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
    val toneA = if (isDark) hct.tone.coerceIn(58.0, 82.0) else hct.tone.coerceIn(48.0, 72.0)
    val toneB = if (isDark) (toneA + 14.0).coerceAtMost(92.0) else (toneA + 18.0).coerceAtMost(88.0)
    val colorA = Color(Hct.from(sanitizeHue(hct.hue + delta), chroma, toneA).toInt())
    val colorB = Color(Hct.from(sanitizeHue(hct.hue - delta * 0.7), (chroma + 4.0).coerceAtMost(100.0), toneB).toInt())
    return colorA to colorB
}

private fun lerpPalette(
    start: EnergyShaderPalette,
    stop: EnergyShaderPalette,
    fraction: Float
): EnergyShaderPalette {
    val f = fraction.coerceIn(0f, 1f)
    return EnergyShaderPalette(
        panel = lerp(start.panel, stop.panel, f),
        glowInner = lerp(start.glowInner, stop.glowInner, f),
        glowOuter = lerp(start.glowOuter, stop.glowOuter, f),
        border = lerp(start.border, stop.border, f),
        dots = lerp(start.dots, stop.dots, f)
    )
}

private fun buildMonochromePillPalette(isDark: Boolean): EnergyShaderPalette =
    if (isDark) {
        EnergyShaderPalette(
            panel = Color(0xFFF2F2F2),
            glowInner = Color(0xFFDCDCDC),
            glowOuter = Color(0xFFC4C4C4),
            border = Color(0xFFFFFFFF),
            dots = Color(0xFFD8D8D8)
        )
    } else {
        EnergyShaderPalette(
            panel = Color(0xFF1A1A1A),
            glowInner = Color(0xFF363636),
            glowOuter = Color(0xFF525252),
            border = Color(0xFF6B6B6B),
            dots = Color(0xFF2B2B2B)
        )
    }

private fun buildMonochromeLoaderPalette(isDark: Boolean): EnergyShaderPalette =
    if (isDark) {
        EnergyShaderPalette(
            panel = Color(0xFF262626),
            glowInner = Color(0xFF4A4A4A),
            glowOuter = Color(0xFF6E6E6E),
            border = Color(0xFF7A7A7A),
            dots = Color(0xFFD8D8D8)
        )
    } else {
        EnergyShaderPalette(
            panel = Color(0xFFFFFFFF),
            glowInner = Color(0xFFE6E6E6),
            glowOuter = Color(0xFFD4D4D4),
            border = Color(0xFFC4C4C4),
            dots = Color(0xFF4A4A4A)
        )
    }

private fun buildPillPalette(scheme: ColorScheme, isDark: Boolean): EnergyShaderPalette {
    val (p1a, p1b) = harmonizePair(scheme.primary, isDark, shiftSign = 1.0)
    val (_, p2b) = harmonizePair(scheme.tertiary, isDark, shiftSign = -1.0)
    val pHct = Hct.fromInt(scheme.primary.toArgb())
    // Keep halftone dots clearly legible against both light cream and dark surfaces
    val dotColor = Color(
        Hct.from(
            sanitizeHue(pHct.hue + 22.0 * buttonHueFactor(pHct.hue)),
            (pHct.chroma + 14.0).coerceIn(28.0, 100.0),
            if (isDark) 82.0 else 50.0
        ).toInt()
    )
    return EnergyShaderPalette(
        panel = scheme.primary,
        glowInner = p1a,
        glowOuter = p2b,
        border = p1b,
        dots = dotColor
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
    val colorB = Color(
        Hct.from(
            shiftedHue,
            (chroma + 6.0).coerceAtMost(98.0),
            minTone.coerceAtLeast(if (isDark) 60.0 else 76.0)
        ).toInt()
    )
    val dotColor = Color(
        Hct.from(
            sanitizeHue(hct.hue + 14.0),
            (chroma + 12.0).coerceAtMost(100.0),
            if (isDark) 78.0 else 58.0
        ).toInt()
    )
    return EnergyShaderPalette(
        panel = colorA,
        glowInner = colorB,
        glowOuter = colorB,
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
 * Applies the exact Create My Widget EnergyShader effect behind a pill button (Generate Mix,
 * Update Daily Mix). Paired with `Surface(color = Color.Transparent, ...)` when enabled and
 * [canRenderEnergyPillShader] is true; falls back to drawing a solid rounded pill if
 * shader compilation fails on a vendor GPU driver.
 */
fun Modifier.createMyWidgetEnergyPill(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    spread: Dp = 40.dp,
    isDark: Boolean = true,
    useColor: Boolean = true
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val scheme = MaterialTheme.colorScheme
        val colorPalette = remember(scheme.primary, scheme.tertiary, isDark) {
            buildPillPalette(scheme, isDark)
        }
        val monoPalette = remember(isDark) {
            buildMonochromePillPalette(isDark)
        }
        val colorMix by animateFloatAsState(
            targetValue = if (useColor) 1f else 0f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            label = "energy_pill_color_mix"
        )
        val palette = lerpPalette(monoPalette, colorPalette, colorMix)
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
                            targetValue = 0.5f,
                            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
                        )
                    }
                    waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    coroutineScope.launch {
                        pressBoost.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val cornerPx = cornerRadius.toPx().coerceAtLeast(0f)
                if (pillShader == null) {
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

private const val LOADER_MORPH_PERIOD_SEC = 1.85f
private const val LOADER_SHAPE_COUNT = 4
private const val LOADER_DRIFT_RAD_PER_SEC = (2.0 * PI / 32.0).toFloat()
private const val LOADER_ENERGY_RAD_PER_SEC = (2.0 * PI / 8.5).toFloat()
private const val LOADER_FLOAT_HALF_PERIOD_SEC = 3.2f
private const val DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Drop-in replacement stage for [AiLibraryIndicatorsAnimation] when the user selects
 * "Energy Shader" in Settings → Appearance. Matches the exact Create My Widget morphing
 * 4-shape SDF blob (`sdCookie4` → `sdCookie9` → `sdRoundedBox` → `sdPill`) with rotating
 * directional blur/halo, spring rotation, continuous drift, pulse triangle wave, Y-float,
 * and trailing pulse-modulated 45° halftone soft-square dots.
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
                            dampingRatio = 0.64f,
                            stiffness = 135f,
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
        targetValue = if (isGenerating) 372.dp else 284.dp,
        animationSpec = tween(durationMillis = 480),
        label = "energy_stage_height"
    )
    val blobSize by animateDpAsState(
        targetValue = if (isGenerating) 256.dp else 224.dp,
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
                            val spreadPx = 62.dp.toPx()
                            val haloBlurPx = 42.dp.toPx()
                            val t = timeSec
                            val morphT = if (targetStep == 0) {
                                0f
                            } else {
                                ((springAngleDeg.value - (targetStep - 1) * 90f) / 90f).coerceIn(0f, 1f)
                            }
                            val driftRad = if (animationsRemoved) 0f else t * LOADER_DRIFT_RAD_PER_SEC
                            val rotRad = if (animationsRemoved) {
                                0f
                            } else {
                                springAngleDeg.value * DEG_TO_RAD + driftRad
                            }
                            val energySpeed = if (isGenerating) 1.2f else 1f
                            val energyRotRad = if (animationsRemoved) {
                                0f
                            } else {
                                t * LOADER_ENERGY_RAD_PER_SEC * energySpeed + driftRad
                            }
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
                                haloAlpha = 0.5f,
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

private const val NODE_DRIFT_RAD_PER_SEC = (2.0 * PI / 48.0).toFloat()
private const val NODE_ENERGY_RAD_PER_SEC = (2.0 * PI / 16.0).toFloat()

/**
 * Compact AGSL EnergyShader icon container used by the Audio Pipeline timeline.
 * Steps smoothly to the next SDF shape (`sdCookie4` → `sdCookie9` → `sdRoundedBox` → `sdPill`)
 * each time [touchCount] increments as the traveling signal dot passes this node.
 * Uses monochrome black/white tones for lossy streams and smoothly transitions to theme accent
 * colors when [useColor] is true (lossless upgraded).
 */
@Composable
internal fun EnergyShaderNodeBadge(
    nodeIndex: Int,
    touchCount: Int,
    pulse: () -> Float,
    useColor: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val colorPalette = remember(scheme.primary, isDark) {
        buildLoaderPalette(scheme, isDark)
    }
    val monoPalette = remember(isDark) {
        buildMonochromeLoaderPalette(isDark)
    }
    val colorMix by animateFloatAsState(
        targetValue = if (useColor) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "node_color_mix"
    )
    val palette = lerpPalette(monoPalette, colorPalette, colorMix)

    val densityValue = LocalDensity.current.density
    val animationsRemoved = AppAnimationManager.isAnimationsRemoved
    val supportsAgsl = AndroidVersionCompat.supportsInteractiveAgslButtonEffects

    val nodeShader = remember(supportsAgsl) {
        if (supportsAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            createEnergyLoaderShader()
        } else {
            null
        }
    }
    val nodePaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    var timeSec by remember { mutableFloatStateOf(nodeIndex * 0.65f) }
    LaunchedEffect(animationsRemoved, nodeShader != null) {
        if (animationsRemoved || nodeShader == null) return@LaunchedEffect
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

    var fromShape by remember { mutableIntStateOf(nodeIndex % LOADER_SHAPE_COUNT) }
    var toShape by remember { mutableIntStateOf(nodeIndex % LOADER_SHAPE_COUNT) }
    val morphAnim = remember { Animatable(1f) }
    val stepAngleDeg = remember { Animatable(0f) }

    LaunchedEffect(touchCount, animationsRemoved) {
        if (touchCount == 0 || animationsRemoved) return@LaunchedEffect
        fromShape = toShape
        toShape = (toShape + 1) % LOADER_SHAPE_COUNT
        morphAnim.snapTo(0f)
        launch {
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }
        launch {
            stepAngleDeg.animateTo(
                targetValue = touchCount * 45f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val p = pulse().coerceIn(0f, 1f)
                if (nodeShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    val spreadPx = (12f + p * 8f) * densityValue
                    val haloBlurPx = (5f + p * 8f) * densityValue
                    val t = timeSec
                    val driftRad = if (animationsRemoved) 0f else t * NODE_DRIFT_RAD_PER_SEC
                    val rotRad = if (animationsRemoved) {
                        0f
                    } else {
                        driftRad + nodeIndex * 0.45f + stepAngleDeg.value * DEG_TO_RAD
                    }
                    // Constant slow angular speed so rotation never accelerates with elapsed time
                    val energyRotRad = if (animationsRemoved) {
                        0f
                    } else {
                        t * NODE_ENERGY_RAD_PER_SEC + nodeIndex * 1.1f
                    }

                    updateEnergyLoaderPaint(
                        shader = nodeShader,
                        paint = nodePaint,
                        width = size.width,
                        height = size.height,
                        spreadPx = spreadPx,
                        density = densityValue,
                        timeSec = t,
                        rotRad = rotRad,
                        energyRotRad = energyRotRad,
                        fromShape = fromShape,
                        toShape = toShape,
                        morphT = morphAnim.value,
                        pulse = (0.14f + p * 0.72f).coerceIn(0f, 1f),
                        floatYPx = 0f,
                        haloBlurPx = haloBlurPx,
                        haloAlpha = (0.24f + p * 0.46f).coerceIn(0f, 1f),
                        isDark = isDark,
                        palette = palette
                    )
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawRect(
                            -spreadPx,
                            -spreadPx,
                            size.width + spreadPx,
                            size.height + spreadPx,
                            nodePaint
                        )
                    }
                } else {
                    val r = size.minDimension * 0.5f
                    val cornerFrac = when (toShape) {
                        0 -> 0.42f
                        1 -> 0.48f
                        2 -> 0.28f
                        else -> 0.50f
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.glowInner.copy(alpha = 0.22f + p * 0.30f),
                                Color.Transparent
                            ),
                            radius = r * (1.20f + p * 0.25f)
                        )
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(palette.glowInner, palette.panel)),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = CornerRadius(size.minDimension * cornerFrac, size.minDimension * cornerFrac)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Master toggle CompositionLocal for the transient Reactive Energy Aura effect.
 * Provided at the root in [com.saurav.pixelmusic.MainActivity].
 */
val LocalEnergyAuraEnabled = staticCompositionLocalOf { false }

/**
 * True only when the Reactive Energy Aura master toggle is enabled, Liquid Glass is disabled,
 * and system/app animations are not removed.
 */
@Composable
fun isEnergyAuraActive(): Boolean {
    val toggleEnabled = LocalEnergyAuraEnabled.current
    val glassActive = com.saurav.pixelmusic.ui.liquidglass.LocalGlassEffectConfig.current.globalEnabled &&
        com.saurav.pixelmusic.ui.liquidglass.isGlassAllowed()
    return toggleEnabled && !glassActive && !AppAnimationManager.isAnimationsRemoved
}

private const val ENERGY_AURA_PILL_AGSL = """
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uSpread;
uniform float uDensity;
uniform float uTime;
uniform float uIntensity;
uniform float uTopOnly;
uniform float uIsDark;
layout(color) uniform half4 uGlowInner;
layout(color) uniform half4 uGlowOuter;
layout(color) uniform half4 uBorderColor;
layout(color) uniform half4 uDotsColor;

const float PI = 3.14159265359;
const float TWO_PI = 6.28318530718;

float2 rotatePt(float2 v, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float remap(float value, float inMin, float inMax, float outMin, float outMax) {
    return outMin + (value - inMin) * (outMax - outMin) / (inMax - inMin);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float sdBox(float2 p, float2 b) {
    float2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

float dotShape(float2 p, float r, float blur) {
    float d = sdBox(p, float2(r));
    float safeBlur = max(blur, 0.0001);
    return 1.0 - smoothstep(-safeBlur, safeBlur, d);
}

float smoothpeak(float v0, float peak, float v1, float v) {
    const float EPS = 0.0001;
    float safe_v0 = min(v0, peak - EPS);
    float safe_v1 = max(v1, peak + EPS);
    float rising = smoothstep(safe_v0, peak, v);
    float falling = 1.0 - smoothstep(peak, safe_v1, v);
    return mix(rising, falling, step(peak, v));
}

float sinWaves(float x) {
    return sin(x * 2.0)
        + sin((x + 0.2) * 12.0) * 0.12
        + sin((x + 13.0) * 2.555) * 0.28;
}

float rotatingDistortionMask(float2 p, float2 center, float amp, float freq, float speed, float t) {
    float2 rotatedUv = rotatePt(p, -t * speed) + center;
    float sinX = sinWaves(rotatedUv.x * freq);
    float sinY = sinWaves(rotatedUv.y * freq);
    return amp * (length(float2(sinX, sinY)) / 1.41421356237);
}

float trigValueHash(float2 uv) {
    return fract(sin(dot(uv, float2(12.9898, 78.233))) * 43758.5453);
}

float3 valueGradientNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float2 du = 6.0 * f * (1.0 - f);

    float a = trigValueHash(i + float2(0.0, 0.0));
    float b = trigValueHash(i + float2(1.0, 0.0));
    float c = trigValueHash(i + float2(0.0, 1.0));
    float d = trigValueHash(i + float2(1.0, 1.0));

    float k0 = a;
    float k1 = b - a;
    float k2 = c - a;
    float k3 = a - b - c + d;

    float value = k0 + k1 * u.x + k2 * u.y + k3 * u.x * u.y;
    float2 gradient = du * float2(k1 + k3 * u.y, k2 + k3 * u.x);
    return float3(value, gradient.x, gradient.y);
}

float sampleDotCell(
    float2 cellI,
    float2 cellF,
    float2 neighborDir,
    float gridPx,
    float spatialScale,
    float minR,
    float maxR,
    float blurAmt,
    float moveStrength,
    float t
) {
    float2 neighborID = cellI + neighborDir;
    float2 cellCenterUV = (neighborID + 0.5) * gridPx;
    float2 drift = t * float2(1.06, 0.62);
    float2 basePos = cellCenterUV * spatialScale;
    float2 transformedID = rotatePt(basePos, PI * sin(t * 0.1)) + drift;

    float3 n = valueGradientNoise(transformedID);
    float noiseVal = clamp(n.x, 0.0, 1.0);
    float2 noiseGrad = n.yz;

    float theta = TWO_PI * (noiseVal + t * 0.2) * 1.1;
    float2 displacement = rotatePt(noiseGrad * 2.0, theta);
    float manhattanDist = abs(displacement.x) + abs(displacement.y);
    displacement = displacement / (1.0 + manhattanDist / 0.35);

    float2 circleCenter = neighborDir + displacement * moveStrength;
    float2 relPos = cellF - (0.5 + circleCenter);
    float blur = blurAmt * noiseVal;
    float radius = mix(minR, maxR, noiseVal);
    return dotShape(relPos, radius, blur);
}

float computeHalftoneDots(float2 fragCoord, float2 center, float gridPx, float spatialScale, float minR, float maxR, float blurAmt, float moveStrength, float t) {
    float2 uv = fragCoord - center;
    uv = 0.70710678118 * float2(uv.x - uv.y, uv.x + uv.y);
    float2 p = uv / max(gridPx, 1.0);
    float2 iCell = floor(p);
    float2 fLocal = fract(p);

    float mask = sampleDotCell(iCell, fLocal, float2(0.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t);
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(1.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(-1.0, 0.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(0.0, 1.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    mask = max(mask, sampleDotCell(iCell, fLocal, float2(0.0, -1.0), gridPx, spatialScale, minR, maxR, blurAmt, moveStrength, t));
    return mask;
}

half4 normalBlendPreMulti(half4 back, half4 front) {
    return front + back * (half(1.0) - front.a);
}

float if_halo(float sdf, float width, float topOnly) {
    if (topOnly > 0.5) {
        return 1.0 - smoothstep(-width, 2.0, sdf);
    }
    return smoothpeak(-width * 0.35, 0.0, width, sdf);
}

half4 main(float2 fragCoord) {
    if (uIntensity <= 0.001) {
        return half4(0.0);
    }

    float2 size = max(uSize, float2(1.0));
    float2 halfSize = size * 0.5;
    float2 center = halfSize;
    float px = max(uDensity, 1.0);
    float cornerR = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - center;

    float mainSdf = sdRoundRect(p, halfSize, cornerR);
    float effectiveSpread = max(uSpread * mix(0.22, 1.0, uIntensity), 1.0);
    if (mainSdf > effectiveSpread + 2.0) {
        return half4(0.0);
    }

    float yFract = clamp(remap(p.y, -halfSize.y, halfSize.y, 0.0, 1.0), 0.0, 1.0);
    // Gentle sweeping horizontal wave (like Gemini bar entrance glow)
    float sweepPhase = uTime * 1.15;
    float2 rippleCenter = center + float2(sin(uTime * 0.72) * (54.0 * px), 0.0);
    float rippleDist = length(fragCoord - rippleCenter);
    float ripple = clamp(remap(sin(rippleDist * 0.016 - sweepPhase), -1.0, 1.0, 0.0, 1.0), 0.0, 1.0);

    // Optional top-edge mask for SmoothModalBottomSheet top area
    float topBandWeight = 1.0;
    if (uTopOnly > 0.5) {
        float topFade = 1.0 - smoothstep(0.0, 74.0 * px, max(fragCoord.y, 0.0));
        // Only draw inside the sheet's rounded top contour
        float insideSheet = 1.0 - smoothstep(-1.5, 1.5, mainSdf);
        topBandWeight = topFade * insideSheet;
        if (topBandWeight <= 0.001) {
            return half4(0.0);
        }
    }

    half4 finalColor = half4(0.0);

    // 1. Soft directional outer/edge halo
    float haloWidth = effectiveSpread * 0.85;
    float haloMask = if_halo(mainSdf, haloWidth, uTopOnly);
    float yGlowWeight = mix(1.0 - yFract * 0.45, 1.0, uTopOnly);
    half3 haloRgb = mix(uGlowOuter.rgb, uGlowInner.rgb, half(ripple * 0.65 + 0.25));
    float haloAlpha = (uTopOnly > 0.5 ? 0.34 : 0.42) * uIntensity * yGlowWeight * topBandWeight;
    finalColor = normalBlendPreMulti(finalColor, half4(haloRgb, half(1.0)) * half(haloMask * haloAlpha));

    // 2. Soft wavy border rim light
    float borderDistort = rotatingDistortionMask(p, center, 1.5 * px, 0.055 / px, 0.55, uTime);
    float borderBlur = (uTopOnly > 0.5 ? 10.0 : 12.0) * px;
    float borderMask = smoothpeak(-borderBlur + borderDistort, 0.0, borderBlur, mainSdf);
    float borderAlpha = (uTopOnly > 0.5 ? 0.48 : 0.52) * uIntensity * mix(0.65, 1.0, ripple) * topBandWeight;
    finalColor = normalBlendPreMulti(finalColor, half4(uBorderColor.rgb, half(1.0)) * half(borderMask * borderAlpha));

    // 3. 45-degree halftone soft-square dot clusters radiating softly and sweeping with the wave
    float innerStroke = (uTopOnly > 0.5 ? 52.0 : 14.0) * px;
    float outerStroke = (uTopOnly > 0.5 ? 4.0 : effectiveSpread) * px;
    float dotBand = (uTopOnly > 0.5)
        ? topBandWeight
        : (clamp(1.0 - yFract * 0.72, 0.18, 1.0) * smoothpeak(-innerStroke, 2.0 * px, outerStroke, mainSdf));
    float dotAreaMask = dotBand * uIntensity;

    if (dotAreaMask > 0.002) {
        float gridPx = 3.6 * px;
        float spatialScale = 0.0021 * px;
        float dotMask = computeHalftoneDots(
            fragCoord,
            center,
            gridPx,
            spatialScale,
            -0.06,
            0.38,
            0.10,
            2.0,
            uTime * 0.65
        );
        float rippleDotMix = mix(0.32, 1.0, ripple);
        float dotsAlpha = (uTopOnly > 0.5 ? 0.65 : 0.86) * mix(0.92, 1.0, uIsDark);
        float finalDotMask = clamp(dotMask * dotAreaMask * rippleDotMix * dotsAlpha, 0.0, 0.90);
        half4 coloredDots = half4(uDotsColor.rgb * half(finalDotMask), half(finalDotMask));
        finalColor = normalBlendPreMulti(finalColor, coloredDots);
    }

    if (uTopOnly <= 0.5) {
        float spreadFade = 1.0 - smoothstep(0.0, 1.0 + effectiveSpread, mainSdf);
        finalColor *= half(spreadFade);
    }

    float a = clamp(float(finalColor.a), 0.0, 1.0);
    half3 rgb = clamp(finalColor.rgb, half3(0.0), half3(a));
    return half4(rgb, half(a));
}
"""

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun createEnergyAuraPillShader(): Any? = runCatching {
    RuntimeShader(ENERGY_AURA_PILL_AGSL)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun updateEnergyAuraPillPaint(
    shader: Any,
    paint: AndroidPaint,
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    spreadPx: Float,
    density: Float,
    timeSec: Float,
    intensity: Float,
    topOnly: Boolean,
    isDark: Boolean,
    palette: EnergyShaderPalette
) {
    val rs = shader as RuntimeShader
    rs.setFloatUniform("uSize", width, height)
    rs.setFloatUniform("uCornerRadius", cornerRadiusPx)
    rs.setFloatUniform("uSpread", spreadPx)
    rs.setFloatUniform("uDensity", density)
    rs.setFloatUniform("uTime", timeSec)
    rs.setFloatUniform("uIntensity", intensity)
    rs.setFloatUniform("uTopOnly", if (topOnly) 1f else 0f)
    rs.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    rs.setColorUniform("uGlowInner", palette.glowInner.toArgb())
    rs.setColorUniform("uGlowOuter", palette.glowOuter.toArgb())
    rs.setColorUniform("uBorderColor", palette.border.toArgb())
    rs.setColorUniform("uDotsColor", palette.dots.toArgb())
    paint.shader = rs
}

/**
 * Transient, living Reactive Energy Aura around a pill or capsule when it enters the screen
 * (or when [triggerKey] changes). Swells gently with flowing halftone dots + rim glow for a
 * moment, then fades smoothly back into a crisp normal pill with zero idle GPU cost.
 *
 * Strictly active only when [LocalEnergyAuraEnabled] is true and Liquid Glass is disabled.
 */
fun Modifier.energyAuraReaction(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    spread: Dp = 30.dp,
    triggerKey: Any? = Unit,
    subtle: Boolean = false
): Modifier = composed {
    val auraActive = enabled && isEnergyAuraActive()
    if (!auraActive) return@composed this

    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val palette = remember(scheme.primary, scheme.tertiary, isDark) {
        buildPillPalette(scheme, isDark)
    }
    val densityValue = LocalDensity.current.density
    val supportsAgsl = AndroidVersionCompat.supportsInteractiveAgslButtonEffects &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
    val auraShader = remember(supportsAgsl) {
        if (supportsAgsl) createEnergyAuraPillShader() else null
    }
    val auraPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    val intensity = remember { Animatable(0f) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey, auraActive) {
        isRunning = true
        intensity.snapTo(0f)
        // Smooth gentle swell in
        intensity.animateTo(
            targetValue = if (subtle) 0.72f else 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
        // Brief living moment while halftone dots & ripple drift smoothly
        delay(900L)
        // Gently settle back to normal pill
        intensity.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
        )
        isRunning = false
    }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (isRunning) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec = (timeSec + dt) % 3600f
                }
                lastNanos = frameNanos
            }
        }
    }

    this.drawBehind {
        val currentIntensity = intensity.value
        if (currentIntensity <= 0.002f || size.width <= 1f || size.height <= 1f) return@drawBehind
        val cornerPx = cornerRadius.toPx().coerceIn(0f, size.minDimension * 0.5f)
        val spreadPx = spread.toPx().coerceAtLeast(1f)

        if (supportsAgsl && auraShader != null) {
            updateEnergyAuraPillPaint(
                shader = auraShader,
                paint = auraPaint,
                width = size.width,
                height = size.height,
                cornerRadiusPx = cornerPx,
                spreadPx = spreadPx,
                density = densityValue,
                timeSec = timeSec,
                intensity = currentIntensity,
                topOnly = false,
                isDark = isDark,
                palette = palette
            )
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(
                    -spreadPx,
                    -spreadPx,
                    size.width + spreadPx,
                    size.height + spreadPx,
                    auraPaint
                )
            }
        } else {
            // Smooth Canvas fallback for Android 10–14
            val sweepShift = sin(timeSec * 1.2f) * size.width * 0.22f
            val glowCenter = Offset(size.width * 0.5f + sweepShift, size.height * 0.35f)
            val glowRadius = (size.maxDimension * 0.65f + spreadPx).coerceAtLeast(1f)
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.glowInner.copy(alpha = 0.34f * currentIntensity),
                        palette.glowOuter.copy(alpha = 0.16f * currentIntensity),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                ),
                topLeft = Offset(-spreadPx * 0.5f, -spreadPx * 0.5f),
                size = Size(size.width + spreadPx, size.height + spreadPx),
                cornerRadius = CornerRadius(cornerPx + spreadPx * 0.5f, cornerPx + spreadPx * 0.5f)
            )
            drawRoundRect(
                color = palette.border.copy(alpha = 0.38f * currentIntensity),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

/**
 * Transient Reactive Energy Aura for the top rounded edge & top header area of
 * [SmoothModalBottomSheet] when it opens. Swells softly with halftone dots and rim glow
 * along the top edge, then fades cleanly back into the normal sheet surface.
 *
 * Strictly active only when [LocalEnergyAuraEnabled] is true and Liquid Glass is disabled.
 */
fun Modifier.energyAuraTopEdgeReaction(
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    bandHeight: Dp = 76.dp,
    triggerKey: Any? = Unit
): Modifier = composed {
    val auraActive = enabled && isEnergyAuraActive()
    if (!auraActive) return@composed this

    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val palette = remember(scheme.primary, scheme.tertiary, isDark) {
        buildPillPalette(scheme, isDark)
    }
    val densityValue = LocalDensity.current.density
    val supportsAgsl = AndroidVersionCompat.supportsInteractiveAgslButtonEffects &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
    val auraShader = remember(supportsAgsl) {
        if (supportsAgsl) createEnergyAuraPillShader() else null
    }
    val auraPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    val intensity = remember { Animatable(0f) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey, auraActive) {
        isRunning = true
        intensity.snapTo(0f)
        delay(90L)
        intensity.animateTo(
            targetValue = 0.92f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
        delay(850L)
        intensity.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
        )
        isRunning = false
    }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (isRunning) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec = (timeSec + dt) % 3600f
                }
                lastNanos = frameNanos
            }
        }
    }

    this.drawWithContent {
        drawContent()
        val currentIntensity = intensity.value
        if (currentIntensity <= 0.002f || size.width <= 1f || size.height <= 1f) return@drawWithContent
        val cornerPx = cornerRadius.toPx().coerceIn(0f, size.minDimension * 0.5f)
        val bandPx = bandHeight.toPx().coerceAtMost(size.height)

        if (supportsAgsl && auraShader != null) {
            updateEnergyAuraPillPaint(
                shader = auraShader,
                paint = auraPaint,
                width = size.width,
                height = size.height,
                cornerRadiusPx = cornerPx,
                spreadPx = bandPx,
                density = densityValue,
                timeSec = timeSec,
                intensity = currentIntensity,
                topOnly = true,
                isDark = isDark,
                palette = palette
            )
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, size.width, bandPx, auraPaint)
            }
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.glowInner.copy(alpha = 0.28f * currentIntensity),
                        palette.glowOuter.copy(alpha = 0.12f * currentIntensity),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = bandPx
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, bandPx)
            )
        }
    }
}
