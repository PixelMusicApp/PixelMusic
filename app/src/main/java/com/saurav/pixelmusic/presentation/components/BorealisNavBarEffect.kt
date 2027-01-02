package com.saurav.pixelmusic.presentation.components

import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private val BorealisEnterEasing = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)
private val BorealisExitEasing = CubicBezierEasing(0.40f, 0.0f, 0.20f, 1.0f)

private data class BorealisRgb(val r: Float, val g: Float, val b: Float) {
    companion object {
        fun fromColor(c: Color): BorealisRgb = BorealisRgb(c.red, c.green, c.blue)
    }
}

private data class BorealisPreset(
    val noiseDensity: Float,
    val processingWave: Float,
    val listeningMix: Float,
    val heightScale: Float,
    val gelHeight: Float,
    val bgBlurScale: Float,
    val bgNoiseScale: Float,
    val sideSoftness: Float,
    val waveAmplitude: Float,
    val noiseFalloffStart: Float,
    val noiseFalloffSoftness: Float,
    val edgeHeight: Float,
    val edgeLift: Float,
    val edgeWidth: Float,
    val lightAdditive: Float,
    val lightAngle: Float,
    val rimWidth: Float,
    val rimSoftness: Float,
    val bevelDepth: Float,
    val shadowAmount: Float,
    val shadowColor: BorealisRgb,
    val base0: BorealisRgb,
    val base1: BorealisRgb,
    val base2: BorealisRgb,
    val edge0: BorealisRgb,
    val edge1: BorealisRgb,
    val edge2: BorealisRgb,
    val edge3: BorealisRgb,
    val edge4: BorealisRgb
)

private fun buildThemedBorealisPreset(
    scheme: ColorScheme,
    isDark: Boolean
): BorealisPreset {
    val base0Color = if (isDark) {
        lerp(scheme.primary, scheme.primaryContainer, 0.45f)
    } else {
        scheme.primary
    }
    val base1Color = if (isDark) {
        scheme.primary
    } else {
        lerp(scheme.primary, scheme.tertiary, 0.30f)
    }
    val base2Color = if (isDark) {
        lerp(scheme.primary, scheme.primaryContainer, 0.45f)
    } else {
        lerp(scheme.primary, scheme.primaryContainer, 0.25f)
    }

    val edge0Color = scheme.primary
    val edge1Color = scheme.tertiary
    val edge2Color = lerp(scheme.primaryContainer, scheme.primary, if (isDark) 0.35f else 0.55f)
    val edge3Color = scheme.secondary
    val edge4Color = lerp(scheme.tertiaryContainer, scheme.tertiary, if (isDark) 0.45f else 0.55f)

    val shadowTint = if (isDark) {
        lerp(scheme.primaryContainer, Color.White, 0.72f)
    } else {
        lerp(scheme.primary, scheme.onPrimaryContainer, 0.45f)
    }

    return BorealisPreset(
        noiseDensity = 0.5f,
        processingWave = 1.0f,
        listeningMix = 0.0f,
        heightScale = 0.6f,
        gelHeight = 15.0f,
        bgBlurScale = 2.0f,
        bgNoiseScale = 0.3f,
        sideSoftness = 0.1f,
        waveAmplitude = 60.0f,
        noiseFalloffStart = 1.2f,
        noiseFalloffSoftness = 0.5f,
        edgeHeight = 3.0f,
        edgeLift = 9.5f,
        edgeWidth = 1.275f,
        lightAdditive = if (isDark) 1.0f else 0.0f,
        lightAngle = if (isDark) 24.0f else -166.0f,
        rimWidth = if (isDark) 10.0f else 0.5f,
        rimSoftness = 0.7f,
        bevelDepth = 0.9f,
        shadowAmount = 0.5f,
        shadowColor = BorealisRgb.fromColor(shadowTint),
        base0 = BorealisRgb.fromColor(base0Color),
        base1 = BorealisRgb.fromColor(base1Color),
        base2 = BorealisRgb.fromColor(base2Color),
        edge0 = BorealisRgb.fromColor(edge0Color),
        edge1 = BorealisRgb.fromColor(edge1Color),
        edge2 = BorealisRgb.fromColor(edge2Color),
        edge3 = BorealisRgb.fromColor(edge3Color),
        edge4 = BorealisRgb.fromColor(edge4Color)
    )
}

private const val BOREALIS_GLOW_AGSL = """
uniform float4 uGlowParams[3];
uniform float4 uBaseColors[3];
const float kSpread = -10.0;
const float kBlur = 89.0;
const float kIntensity = 0.46;
const float kOpacity = 0.4;

float3 borealisGradient(float3 c1, float3 c2, float3 c3, float x) {
  float3 g = mix(c1, c2, smoothstep(0.0, 0.44, x));
  return mix(g, c3, smoothstep(0.44, 1.0, x));
}

float3 borealisCoreColor(float3 base1, float3 base2, float3 base3, float listeningMix, float x) {
  float3 l1 = float3(143.0, 170.0, 235.0) / 255.0;
  float3 l2 = float3(152.0, 190.0, 237.0) / 255.0;
  return borealisGradient(
    mix(base1, l1, listeningMix),
    mix(base2, l2, listeningMix),
    mix(base3, l2, listeningMix),
    x
  );
}

float borealisRoundBoxSD(float2 p, float2 halfSize, float radius) {
  float r = min(radius, min(halfSize.x, halfSize.y));
  float2 q = abs(p) - halfSize + r;
  return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float borealisDither(float2 pixel) {
  return fract(sin(dot(pixel, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

half4 main(float2 fragCoord) {
  float2 plateCenter = uGlowParams[0].zw;
  float2 plateHalfSize = uGlowParams[1].xy;
  float plateRadius = uGlowParams[1].z;
  float pointsToPixels = max(uGlowParams[1].w, 0.0001);
  float uniformAlpha = uGlowParams[2].x;
  float listeningMix = uGlowParams[2].y;

  float2 p = fragCoord / pointsToPixels - plateCenter;
  float x = clamp(p.x / max(2.0 * plateHalfSize.x, 1.0) + 0.5, 0.0, 1.0);
  float plateSd = borealisRoundBoxSD(p, plateHalfSize, plateRadius);

  float glowDistance = max(
    borealisRoundBoxSD(
      p, max(plateHalfSize + kSpread, float2(0.5)), max(plateRadius + kSpread, 0.0)),
    0.0);
  float fade = max(1.0 - smoothstep(0.0, kBlur, glowDistance), 0.0);
  float fade2 = fade * fade;
  float profile = fade2 * fade2 * fade;

  float3 color = borealisCoreColor(
    uBaseColors[0].xyz, uBaseColors[1].xyz, uBaseColors[2].xyz, listeningMix, x);

  float alpha = clamp(profile * kIntensity, 0.0, 1.0) * kOpacity;
  float antialiasWidth = max(1.0, 1.0 / pointsToPixels);
  alpha *= smoothstep(-antialiasWidth, 0.0, plateSd) * clamp(uniformAlpha, 0.0, 1.0);

  float dither = borealisDither(fragCoord);
  color = clamp(color + dither / 255.0, 0.0, 1.0);
  alpha = clamp(alpha + dither * 1.5 / 255.0 * smoothstep(0.0, 2.0 / 255.0, alpha), 0.0, 1.0);
  return half4(float4(color * alpha, alpha));
}
"""

private const val BOREALIS_GEL_OVERLAY_AGSL = """
uniform float4 uParams[7];
uniform float4 uBaseColors[3];
uniform float4 uEdgeColors[5];
uniform float4 uShadowColor;
uniform float4 uSurfaceColor;

float3 borealisGradient(float3 c1, float3 c2, float3 c3, float x) {
  float3 g = mix(c1, c2, smoothstep(0.0, 0.44, x));
  return mix(g, c3, smoothstep(0.44, 1.0, x));
}

float3 borealisCoreColor(float3 base1, float3 base2, float3 base3, float listeningMix, float x) {
  float3 l1 = float3(143.0, 170.0, 235.0) / 255.0;
  float3 l2 = float3(152.0, 190.0, 237.0) / 255.0;
  return borealisGradient(
    mix(base1, l1, listeningMix),
    mix(base2, l2, listeningMix),
    mix(base3, l2, listeningMix),
    x
  );
}

float borealisRoundBoxSD(float2 p, float2 halfSize, float radius) {
  float r = min(radius, min(halfSize.x, halfSize.y));
  float2 q = abs(p) - halfSize + r;
  return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float borealisDither(float2 pixel) {
  return fract(sin(dot(pixel, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

const float kBlur = 10.0;
const float kCornerRadius = 55.0;
const float kHugRadius = 60.0;
const float kHugInset = 40.0;
const float kMinHugStart = 0.77;
const float kForegroundWidth = 0.6;
const float kEdgeRectWidth = 0.7;
const float kBackgroundHeightScale = 1.5;
const float kEdgeBlurScale = 10.0;
const float kEdgeBlurMin = 0.55;
const float kEdgeWaveAmount = 2.0;
const float kNoiseFrequency = 4.0;
const float kBaselineAmp0 = 0.18;
const float kBaselineAmp1 = 0.09;
const float kBaselineAmp2 = 0.07;
const float kBelowMix = 0.4;
const float kProcessingAmplitude = 0.16;
const float kProcessingFrequency = 8.0;
const float kNoiseDriftSpeed = 0.1;
const float kEdgeScrollSpeed = 0.4;
const float kProcessingSpeed = 5.5;
const float kHighlightIntensity = 2.0;
const float kHighlightOffset = 0.29;
const float kHighlightSoftness = 0.59;
const float kEdgeSpread = 0.19;
const float kShadowWidth = 20.0;
const float kLightIntensity = 0.45;
const float kFresnel = 0.27;

float random2(float2 uv) {
  return fract(sin(dot(uv, float2(11.31723, 232.2384))) * 73268.6452);
}

float3 hash3(float3 p) {
  float r_xy = random2(float2(p.x, p.y));
  return float3(r_xy, random2(float2(p.y, p.x)), r_xy);
}

float simplex3d(float3 p) {
  const float SKEW = 0.3333333;
  const float UNSKEW = 0.1666667;
  float3 s = floor(p + (p.x + p.y + p.z) * SKEW);
  float3 u = s - (s.x + s.y + s.z) * UNSKEW;
  float3 c0 = p - u;
  float3 en = step(float3(0.0), c0 - c0.yzx);
  float3 offset1 = en * (1.0 - en.zxy);
  float3 offset2 = 1.0 - en.zxy * (1.0 - en);
  float3 offset3 = float3(1.0);
  float3 c1 = c0 - offset1 + UNSKEW;
  float3 c2 = c0 - offset2 + UNSKEW * 2.0;
  float3 c3 = c0 - offset3 + UNSKEW * 3.0;
  float4 w = max(0.6 - float4(dot(c0, c0), dot(c1, c1), dot(c2, c2), dot(c3, c3)), 0.0);
  float4 nc = float4(
    dot(hash3(s), c0),
    dot(hash3(s + offset1), c1),
    dot(hash3(s + offset2), c2),
    dot(hash3(s + offset3), c3)
  );
  nc *= w * w * w * w;
  return dot(float4(32.0), nc);
}

float smootherstep(float edge0, float edge1, float x) {
  float t = clamp((x - edge0) / max(edge1 - edge0, 0.0001), 0.0, 1.0);
  return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

float3 edgeGradient(float3 c1, float3 c2, float3 c3, float3 c4, float3 c5, float u) {
  float x = 1.0 - u;
  float s = kEdgeSpread;
  float3 g = mix(c1, c2, smootherstep(0.125 - s, 0.125 + s, x));
  g = mix(g, c3, smootherstep(0.375 - s, 0.375 + s, x));
  g = mix(g, c4, smootherstep(0.625 - s, 0.625 + s, x));
  g = mix(g, c5, smootherstep(0.750 - s, 0.750 + s, x));
  return mix(g, c1, smootherstep(0.875 - s, 0.875 + s, x));
}

float edgeGradientX(float x, float edgeWidth) {
  return (x - 0.5) * (0.7 / max(edgeWidth, 0.05)) + 0.5;
}

float noiseZoneMask(float x, float falloffStart, float falloffSoftness) {
  float ax = abs(x - 0.5) * 2.0;
  float start = clamp(falloffStart, 0.0, 1.2);
  float width = mix(0.01, 0.85, clamp(falloffSoftness, 0.0, 1.0));
  return 1.0 - smootherstep(start, start + width, ax);
}

float gelHugRise(float x, float start, float radius) {
  if (radius < 1e-5) {
    return 0.0;
  }
  float u = max(0.0, abs(x - 0.5) - clamp(start, 0.0, 1.0) * 0.5);
  float uc = min(u, radius);
  return radius - sqrt(max(radius * radius - uc * uc, 0.0)) +
    max(u - radius, 0.0) * 4.0 * min(radius / 0.02, 1.0);
}

float roundedRectSDF(float2 uv, float2 size, float2 pos, float radius, float heightScale,
                     float sideSoftness) {
  float2 d = abs(uv - pos) - size;
  d.y *= heightScale;
  d.x /= max(sideSoftness, 0.0001);
  d += radius;
  return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - radius;
}

float4 screenOver(float4 destination, float4 source) {
  float3 k = source.rgb * source.a;
  return float4(destination.rgb * (1.0 - k) + k * destination.a, destination.a);
}

float4 addOver(float4 destination, float4 source) {
  return float4(min(destination.rgb + source.rgb * source.a, 1.0), destination.a);
}

half4 main(float2 fragCoord) {
  float2 viewportSize = uParams[0].xy;
  float2 topDownUv = fragCoord / max(viewportSize, float2(1.0));
  float pointsToPixels = max(uParams[0].z, 0.0001);
  float plateCornerRadius = uParams[0].w;
  float gelTime = uParams[1].x;
  float progress = uParams[1].y;
  if (progress <= 0.001) {
    return half4(0.0);
  }
  float audioLevel = uParams[1].z;
  float noiseDensityRaw = uParams[1].w;
  float processingWave = uParams[2].x;
  float gelHeightRaw = uParams[2].y;
  float gelVoiceRaw = uParams[2].z;
  float haloHeightRaw = uParams[2].w;
  float listeningMix = uParams[3].x;
  float heightScale = uParams[3].y;
  float gelPosRaw = uParams[3].z;
  float bgBlurScale = uParams[3].w;
  float bgNoiseScale = uParams[4].x;
  float sideSoftness = uParams[4].y;
  float waveAmplitudeRaw = uParams[4].z;
  float noiseFalloffStart = uParams[4].w;
  float noiseFalloffSoftness = uParams[5].x;
  float edgeHeightRaw = uParams[5].y;
  float edgeLiftRaw = uParams[5].z;
  float edgeWidthUniform = uParams[5].w;
  float referenceWidth = uParams[6].x;

  float lightAdditive = uBaseColors[0].w;
  float lightAngle = uBaseColors[1].w;
  float rimWidthUniform = uBaseColors[2].w;
  float rimSoftnessUniform = uEdgeColors[0].w;
  float bevelDepth = uEdgeColors[1].w;
  float shadowAmount = uShadowColor.w;
  float lightAlpha = uSurfaceColor.w;

  float plateWidth = max(1.0, viewportSize.x);
  float resolutionX = max(plateWidth, referenceWidth);
  float widthRatio = plateWidth / resolutionX;
  float pointsToUV = pointsToPixels / resolutionX;
  float platePointsToUV = pointsToPixels / plateWidth;
  float aspectY = viewportSize.y / resolutionX;
  float hS = max(heightScale, 0.0001);
  float blur = kBlur * pointsToUV;

  float plateX = 1.0 - topDownUv.x;
  float2 uv = float2(plateX + (plateX - 0.5) * (widthRatio - 1.0), topDownUv.y * aspectY);
  float hugStart = max(
    1.0 - 2.0 * kHugInset * platePointsToUV,
    min(kMinHugStart, 1.0 - 2.0 * kHugInset * pointsToUV));
  uv.y += gelHugRise(plateX, hugStart, kHugRadius * platePointsToUV) * widthRatio;
  float screenY = uv.y;
  uv.y = aspectY - (aspectY - uv.y) / hS;
  float2 nUv = float2(uv.x, aspectY - uv.y);

  float3 backgroundColor = borealisGradient(
    uBaseColors[0].xyz, uBaseColors[1].xyz, uBaseColors[2].xyz, 1.0 - uv.x);
  float3 foregroundColor = borealisCoreColor(
    uBaseColors[0].xyz, uBaseColors[1].xyz, uBaseColors[2].xyz, listeningMix, 1.0 - uv.x);
  float4 outputColor = float4(backgroundColor, 0.0);

  float noiseDensity = noiseDensityRaw * 0.5;
  float zoneMask = noiseZoneMask(uv.x, noiseFalloffStart, noiseFalloffSoftness);

  float cornerRadius = kCornerRadius * pointsToUV;
  float gelPosition = gelPosRaw * pointsToUV;
  float gelVoice = gelVoiceRaw * pointsToUV;
  float gelHeight = gelHeightRaw * pointsToUV - gelVoice * (1.0 - zoneMask);
  float gelWaveAmp = waveAmplitudeRaw * pointsToUV;
  float edgeHeight = edgeHeightRaw * pointsToUV;

  float3 colorEdgeColor = edgeGradient(
    uEdgeColors[0].xyz, uEdgeColors[1].xyz, uEdgeColors[2].xyz,
    uEdgeColors[3].xyz, uEdgeColors[4].xyz,
    fract(edgeGradientX(1.0 - uv.x, edgeWidthUniform) - gelTime * kEdgeScrollSpeed));

  float baseUvx = uv.x - noiseDensity * 0.5;
  float baseLineWaveNoise =
    sin(baseUvx * noiseDensity * 30.0) * (gelWaveAmp * kBaselineAmp0) * sin(gelTime) +
    sin(baseUvx * noiseDensity * 15.0) * (gelWaveAmp * kBaselineAmp1) * sin(gelTime + 1.0) +
    sin(baseUvx * noiseDensity * 20.0) * (gelWaveAmp * kBaselineAmp2) * sin(gelTime + 2.0);

  float wNoise = simplex3d(float3(
    baseUvx * (noiseDensity * kNoiseFrequency) - gelTime * kNoiseDriftSpeed,
    nUv.y * 0.1 * (noiseDensity * kNoiseFrequency),
    gelTime)) * gelWaveAmp * audioLevel;

  wNoise = mix(
    wNoise,
    wNoise + sin(uv.x * kProcessingFrequency + gelTime * kProcessingSpeed) * gelWaveAmp * kProcessingAmplitude,
    processingWave);
  wNoise = mix(-wNoise * kBelowMix, wNoise, step(gelPosition, nUv.y));
  wNoise = (baseLineWaveNoise + wNoise) * zoneMask;

  float bgBlur = blur * bgBlurScale;
  float haloLine = (haloHeightRaw - 6.0 * audioLevel * (1.0 - zoneMask)) * pointsToUV;
  float edgeBlur = blur * kEdgeBlurScale;
  float blurG = blur / hS;
  float bgBlurG = bgBlur / hS;
  float edgeBlurG = edgeBlur / hS;
  float edgeDensity = noiseDensity * 1.5;
  float edgeLift = edgeLiftRaw * pointsToUV;
  float colorEdgeHeight = edgeHeight + edgeLift +
    (kEdgeWaveAmount * zoneMask) * (
      (sin(uv.x * edgeDensity * 1.0 + gelTime * 2.0) - 0.5) * edgeHeight +
      (cos(uv.x * edgeDensity * 12.0 + (-gelTime + 1.0) * 1.5) - 0.5) * edgeHeight +
      (sin(uv.x * edgeDensity * 8.0 + (-gelTime + 10.0) * 3.0) - 0.5) * edgeHeight);

  float ext = hS < 1.0 ? max(1.0, (2.0 * aspectY + blur + bgBlur + edgeBlur) / hS) : 1.0;

  float bgHeight = haloLine * (3.0 - kBackgroundHeightScale);
  float bgSd = roundedRectSDF(
    nUv,
    float2(kForegroundWidth + bgBlur * 0.5, ext - bgBlurG * 0.5 + wNoise * bgNoiseScale),
    float2(0.5, ext + bgHeight + gelPosition), cornerRadius, hS, sideSoftness);
  float backgroundMask = smoothstep(0.0, max(bgBlur, 1e-5), bgSd);

  float fgSd = roundedRectSDF(
    nUv,
    float2(kForegroundWidth + blur * 0.5, ext - blurG * 0.5 + wNoise),
    float2(0.5, ext + gelHeight + gelPosition), cornerRadius, hS, sideSoftness);
  float foregroundMask = smoothstep(0.0, max(blur, 1e-5), fgSd);

  float edgeW = mix(edgeBlur, edgeBlur * 0.75, colorEdgeHeight) * (kEdgeBlurMin / 0.75);
  float edgeSd = roundedRectSDF(
    nUv,
    float2(kEdgeRectWidth + edgeBlur * 0.5, ext - edgeBlurG * 0.5 + wNoise),
    float2(0.5, ext + gelHeight + colorEdgeHeight + gelPosition), cornerRadius, hS, sideSoftness);
  float colorEdgeMask = smoothstep(0.0, max(edgeW, 1e-5), edgeSd);

  outputColor = mix(outputColor, float4(backgroundColor, 1.0), backgroundMask);
  outputColor = mix(outputColor, float4(colorEdgeColor, 1.0), colorEdgeMask);
  outputColor = mix(outputColor, float4(foregroundColor, 1.0), foregroundMask);

  float highlightY = aspectY - screenY;
  float hNoise = simplex3d(float3(
    (uv.x + wNoise * 0.5) * (0.8 + noiseDensity),
    highlightY * (3.0 + noiseDensity) - gelTime * 0.2,
    gelTime * 0.5 + uv.x * (0.1 + processingWave))) + kHighlightOffset;
  hNoise *= hNoise;
  hNoise = mix(0.0, hNoise, max(colorEdgeMask, foregroundMask));
  float highlight = hNoise * kHighlightIntensity;
  hNoise = mix(smoothstep(0.0, 1.0, highlight), clamp(sqrt(max(highlight, 0.0)) * 0.85, 0.0, 1.0), kHighlightSoftness) * zoneMask;

  float3 blendRgb = clamp(float3(hNoise) * foregroundColor, 0.0, 1.0);
  outputColor.rgb = 1.0 - ((1.0 - outputColor.rgb) * (1.0 - blendRgb));

  float4 gel = float4(outputColor.rgb, clamp(outputColor.a * progress, 0.0, 1.0));

  float2 plateHalfSize = viewportSize / pointsToPixels * 0.5;
  float2 p = topDownUv * viewportSize / pointsToPixels - plateHalfSize;
  float plateSd = borealisRoundBoxSD(p, plateHalfSize, plateCornerRadius);

  float d = max(-plateSd, 0.0);
  float2 nRaw = float2(p.x / max(plateHalfSize.x, 1.0), (p.y / max(plateHalfSize.y, 1.0)) * 0.55);
  float nLen = length(nRaw);
  float2 n = nRaw / max(nLen, 1e-4);
  float angleRad = lightAngle * 0.017453292519943295;
  float2 light = float2(sin(angleRad), -cos(angleRad));
  float facing = dot(nRaw, light) / max(nLen, 0.35);

  float rimWidth = max(rimWidthUniform, 0.01);
  float softness = clamp(rimSoftnessUniform, 0.0, 10.0);
  float rim = 1.0 - smoothstep(rimWidth * (1.0 - softness) * 0.999, rimWidth * (1.0 + softness), d);
  float rimLight = rim * mix(0.15, 1.0, smoothstep(-0.35, 1.0, facing));

  float t = clamp(d / max(min(plateHalfSize.x, plateHalfSize.y), 0.01), 0.0, 1.0);
  float oneMinusT = 1.0 - t;
  float oneMinusT2 = oneMinusT * oneMinusT;
  float tilt = oneMinusT2 * clamp(bevelDepth, 0.0, 1.0);
  float relief = facing * tilt;
  float bevelLight = smoothstep(-0.15, 0.85, relief) * tilt * 1.4;
  float bevelShade = smoothstep(-0.15, 0.85, -relief) * tilt * 1.4;
  float shadow = (1.0 - smoothstep(0.0, kShadowWidth, d)) * smoothstep(-0.35, 0.75, -facing);
  float fresnel = oneMinusT2 * oneMinusT * abs(n.x);

  float lx = clamp(p.x / max(2.0 * plateHalfSize.x, 1.0) + 0.5, 0.0, 1.0);
  float lightA = clamp(kLightIntensity * (rimLight + bevelLight + fresnel * kFresnel), 0.0, 1.0);
  float shadeA = clamp(shadowAmount * shadow + bevelShade * 0.5, 0.0, 1.0);
  float3 lightColor = borealisCoreColor(
    uBaseColors[0].xyz, uBaseColors[1].xyz, uBaseColors[2].xyz, listeningMix, lx);
  float lightWeight = clamp(lightA / max(lightA + shadeA, 0.05), 0.0, 1.0);
  float3 wrapRgb = mix(uShadowColor.xyz, lightColor, lightWeight);
  float amount = 1.0 - (1.0 - lightA) * (1.0 - shadeA);
  float inside = clamp(0.5 - plateSd * pointsToPixels, 0.0, 1.0);
  float wrapAlpha = clamp(amount * inside * lightAlpha, 0.0, 1.0);
  float4 wrap = float4(wrapRgb * smoothstep(0.015, 0.52, wrapAlpha), wrapAlpha);

  // Premultiplied transparent overlay: keeps GEL + lighting wrap authentic without painting
  // an opaque surface over the navigation bar or app content.
  float4 gelPremul = float4(gel.rgb * gel.a, gel.a);
  float4 lightGel = screenOver(gelPremul, wrap);
  float4 darkGel = addOver(gelPremul, wrap);
  float4 blended = mix(lightGel, darkGel, lightAdditive);
  float outAlpha = clamp(blended.a, 0.0, 1.0);
  float3 outRgb = clamp(blended.rgb + (borealisDither(fragCoord) / 255.0) * outAlpha, 0.0, outAlpha);
  return half4(outRgb, outAlpha);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createBorealisShader(source: String): RuntimeShader? = runCatching {
    RuntimeShader(source)
}.getOrNull()

private fun packRgbW(dst: FloatArray, offset: Int, rgb: BorealisRgb, w: Float) {
    dst[offset] = rgb.r
    dst[offset + 1] = rgb.g
    dst[offset + 2] = rgb.b
    dst[offset + 3] = w
}

/**
 * Authentic 2-pass Google Borealis AGSL effect (Outer Glow + 3D Simplex-Noise Aurora GEL &
 * Lighting Wrap) anchored cleanly around PixelMusic's bottom navigation bar (portrait) or
 * left navigation rail (landscape).
 *
 * Uses Android 13+ (API 33+) [RuntimeShader] with a smooth multi-stop aurora Canvas fallback
 * on Android 10–12.
 */
@Composable
fun BorealisNavBarOverlay(
    enabled: Boolean,
    height: Dp,
    plateCornerRadius: Dp = 32.dp,
    isLandscapeRail: Boolean = false,
    holdDurationMs: Long = 1050L,
    dissolveDurationMs: Long = 1900L,
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val preset = remember(scheme, isDark) { buildThemedBorealisPreset(scheme, isDark) }
    val surfaceRgb = remember(scheme.surface) { BorealisRgb.fromColor(scheme.surface) }
    val density = LocalDensity.current.density

    val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    val glowShader = remember(supportsAgsl) {
        if (supportsAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            createBorealisShader(BOREALIS_GLOW_AGSL)
        } else {
            null
        }
    }
    val gelShader = remember(supportsAgsl) {
        if (supportsAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            createBorealisShader(BOREALIS_GEL_OVERLAY_AGSL)
        } else {
            null
        }
    }

    val glowPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
    val gelPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
    val glowParams = remember { FloatArray(12) }
    val glowBaseColors = remember { FloatArray(12) }
    val gelParams = remember { FloatArray(28) }
    val gelBaseColors = remember { FloatArray(12) }
    val gelEdgeColors = remember { FloatArray(20) }
    val gelShadowColor = remember { FloatArray(4) }
    val gelSurfaceColor = remember { FloatArray(4) }

    val progress = remember { Animatable(0f) }
    var gelTimeSec by remember { mutableFloatStateOf(0f) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isRunning = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = BorealisEnterEasing)
        )
        delay(holdDurationMs)
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = dissolveDurationMs.toInt(), easing = BorealisExitEasing)
        )
        isRunning = false
        onFinished()
    }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (isRunning) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    gelTimeSec = (gelTimeSec + dt) % 3600f
                }
                lastNanos = frameNanos
            }
        }
    }

    val canvasModifier = if (isLandscapeRail) {
        modifier
            .fillMaxHeight()
            .width(height)
    } else {
        modifier
            .fillMaxWidth()
            .height(height)
    }

    Canvas(modifier = canvasModifier) {
        val currentProgress = progress.value
        if (currentProgress <= 0.002f || size.width <= 1f || size.height <= 1f) return@Canvas

        // In landscape rail mode we rotate the shader space 90° clockwise so the bottom GEL
        // hugs the left rail edge seamlessly.
        val virtualWidth = if (isLandscapeRail) size.height else size.width
        val virtualHeight = if (isLandscapeRail) size.width else size.height
        val safeDensity = density.coerceAtLeast(1f)
        val audioWave = 0.42f + 0.24f * sin(gelTimeSec * 2.4f)

        if (supportsAgsl &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            glowShader != null &&
            gelShader != null
        ) {
            val halfWdp = (virtualWidth / safeDensity) * 0.5f
            val halfHdp = (virtualHeight / safeDensity) * 0.5f
            val insetDp = 16f
            val plateHalfWdp = (halfWdp - insetDp).coerceAtLeast(16f)
            val plateHalfHdp = (halfHdp * 0.42f).coerceAtLeast(14f)
            val plateCenterYdp = (virtualHeight / safeDensity) - plateHalfHdp - 12f
            val radiusDp = plateCornerRadius.value.coerceAtMost(minOf(plateHalfWdp, plateHalfHdp))

            // Pass 1: Borealis Outer Aurora Glow
            glowParams[0] = virtualWidth
            glowParams[1] = virtualHeight
            glowParams[2] = halfWdp
            glowParams[3] = plateCenterYdp
            glowParams[4] = plateHalfWdp
            glowParams[5] = plateHalfHdp
            glowParams[6] = radiusDp
            glowParams[7] = safeDensity
            glowParams[8] = currentProgress
            glowParams[9] = preset.listeningMix
            glowParams[10] = 0f
            glowParams[11] = 0f
            packRgbW(glowBaseColors, 0, preset.base0, 1f)
            packRgbW(glowBaseColors, 4, preset.base1, 1f)
            packRgbW(glowBaseColors, 8, preset.base2, 1f)
            glowShader.setFloatUniform("uGlowParams", glowParams)
            glowShader.setFloatUniform("uBaseColors", glowBaseColors)
            glowPaint.shader = glowShader

            // Pass 2: Borealis Undulating GEL + 5-Color Aurora Edge + Lighting Wrap
            gelParams[0] = virtualWidth
            gelParams[1] = virtualHeight
            gelParams[2] = safeDensity
            gelParams[3] = radiusDp
            gelParams[4] = gelTimeSec
            gelParams[5] = currentProgress
            gelParams[6] = audioWave
            gelParams[7] = preset.noiseDensity
            gelParams[8] = preset.processingWave
            gelParams[9] = preset.gelHeight
            gelParams[10] = 0f
            gelParams[11] = audioWave * 6f + 15f
            gelParams[12] = preset.listeningMix
            gelParams[13] = preset.heightScale
            gelParams[14] = 0f
            gelParams[15] = preset.bgBlurScale
            gelParams[16] = preset.bgNoiseScale
            gelParams[17] = preset.sideSoftness
            gelParams[18] = preset.waveAmplitude
            gelParams[19] = preset.noiseFalloffStart
            gelParams[20] = preset.noiseFalloffSoftness
            gelParams[21] = preset.edgeHeight
            gelParams[22] = preset.edgeLift
            gelParams[23] = preset.edgeWidth
            gelParams[24] = virtualWidth
            gelParams[25] = 0f
            gelParams[26] = 0f
            gelParams[27] = 0f

            packRgbW(gelBaseColors, 0, preset.base0, preset.lightAdditive)
            packRgbW(gelBaseColors, 4, preset.base1, preset.lightAngle)
            packRgbW(gelBaseColors, 8, preset.base2, preset.rimWidth)

            packRgbW(gelEdgeColors, 0, preset.edge0, preset.rimSoftness)
            packRgbW(gelEdgeColors, 4, preset.edge1, preset.bevelDepth)
            packRgbW(gelEdgeColors, 8, preset.edge2, 1f)
            packRgbW(gelEdgeColors, 12, preset.edge3, 1f)
            packRgbW(gelEdgeColors, 16, preset.edge4, 1f)

            packRgbW(gelShadowColor, 0, preset.shadowColor, preset.shadowAmount)
            packRgbW(gelSurfaceColor, 0, surfaceRgb, currentProgress)

            gelShader.setFloatUniform("uParams", gelParams)
            gelShader.setFloatUniform("uBaseColors", gelBaseColors)
            gelShader.setFloatUniform("uEdgeColors", gelEdgeColors)
            gelShader.setFloatUniform("uShadowColor", gelShadowColor)
            gelShader.setFloatUniform("uSurfaceColor", gelSurfaceColor)
            gelPaint.shader = gelShader

            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                if (isLandscapeRail) {
                    native.translate(size.width, 0f)
                    native.rotate(90f)
                }
                native.drawRect(0f, 0f, virtualWidth, virtualHeight, glowPaint)
                native.drawRect(0f, 0f, virtualWidth, virtualHeight, gelPaint)
                native.restore()
            }
        } else {
            // Smooth multi-color aurora fallback for Android 10–12
            val phase = (sin(gelTimeSec * 1.4f) * 0.5f + 0.5f)
            val alpha = currentProgress * (if (isDark) 0.52f else 0.42f)
            val c1 = Color(preset.edge0.r, preset.edge0.g, preset.edge0.b, alpha)
            val c2 = Color(preset.base1.r, preset.base1.g, preset.base1.b, alpha * 0.95f)
            val c3 = Color(preset.edge4.r, preset.edge4.g, preset.edge4.b, alpha)
            val brush = if (isLandscapeRail) {
                Brush.horizontalGradient(
                    colors = listOf(c2, c1.copy(alpha = alpha * 0.55f), Color.Transparent),
                    startX = 0f,
                    endX = size.width
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, c3.copy(alpha = alpha * 0.45f), c2),
                    startY = size.height * (0.15f + 0.08f * phase),
                    endY = size.height
                )
            }
            drawRect(brush = brush, topLeft = Offset.Zero, size = Size(size.width, size.height))
        }
    }
}
