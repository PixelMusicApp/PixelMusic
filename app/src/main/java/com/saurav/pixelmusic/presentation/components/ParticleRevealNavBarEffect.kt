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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val ParticleRevealEnterEasing = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)
private val ParticleRevealExitEasing = CubicBezierEasing(0.40f, 0.0f, 0.20f, 1.0f)

private data class ParticleRevealConfig(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val particle: Color,
    val paperBase: Color,
    val effectOpacity: Float,
    val veilDepth: Float,
    val veilSoftness: Float,
    val veilSpeed: Float,
    val dotSpacing: Float,
    val dotSize: Float,
    val edgeRadius: Float,
    val dispForce: Float,
    val lumaWarp: Float,
    val visibleWaveAffect: Float,
    val noise3DContrast: Float,
    val particleBoost: Float,
    val rgbShift: Float,
    val rgbOpacity: Float,
    val isDark: Boolean
)

private fun buildThemedParticleRevealConfig(
    scheme: ColorScheme,
    isDark: Boolean
): ParticleRevealConfig {
    val cPrimary = scheme.primary
    val cSecondary = if (isDark) {
        scheme.secondary
    } else {
        lerp(scheme.primaryContainer, scheme.primary, 0.28f)
    }
    val cTertiary = scheme.tertiary
    val cParticle = if (isDark) {
        lerp(scheme.primary, Color.White, 0.58f)
    } else {
        lerp(scheme.surfaceContainerLowest, Color.White, 0.55f)
    }
    val cPaperBase = scheme.surface

    return ParticleRevealConfig(
        primary = cPrimary,
        secondary = cSecondary,
        tertiary = cTertiary,
        particle = cParticle,
        paperBase = cPaperBase,
        effectOpacity = if (isDark) 0.94f else 0.90f,
        veilDepth = if (isDark) 0.58f else 0.48f,
        veilSoftness = 0.85f,
        veilSpeed = 0.55f,
        dotSpacing = 0.42f,
        dotSize = 64.0f,
        edgeRadius = 0.36f,
        dispForce = 0.24f,
        lumaWarp = 0.34f,
        visibleWaveAffect = 0.62f,
        noise3DContrast = 1.35f,
        particleBoost = if (isDark) 1.25f else 1.15f,
        rgbShift = 0.36f,
        rgbOpacity = 0.55f,
        isDark = isDark
    )
}

private const val PARTICLE_REVEAL_AGSL = """
uniform float2 iResolution;
uniform float2 iCanvasRes;
uniform float iCornerRadius;
uniform float iTime;
uniform float iMode;
uniform float iCreating;
uniform float iReveal;
uniform float3 cPrimary;
uniform float3 cSecondary;
uniform float3 cTertiary;
uniform float3 cParticle;
uniform float3 cPaperBase;
uniform float iEffectOpacity;
uniform float iVeilDepth;
uniform float iVeilSoftness;
uniform float iVeilSpeed;
uniform float iDotSpacing;
uniform float iDotSize;
uniform float iEdgeRadius;
uniform float iDispForce;
uniform float iLumaWarp;
uniform float iVisibleWaveAffect;
uniform float iNoise3DContrast;
uniform float iParticleBoost;
uniform float iRgbShift;
uniform float iRgbOpacity;
uniform float isDark;

const float REF_DUR = 3.4095;
const float MODE_PHASE_PER_Q = 1.2987;

float lvSmoothstep(float e0, float e1, float x) {
  if (e0 == e1) { return x < e0 ? 0.0 : 1.0; }
  float t = clamp((x - e0) / (e1 - e0), 0.0, 1.0);
  return t * t * (3.0 - 2.0 * t);
}

float posMod(float x, float m) {
  return x - m * floor(x / m);
}

float2 hash22(float2 p) {
  float3 p3 = fract(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
  p3 += dot(p3, p3.yzx + 33.33);
  float2 h = fract((p3.xx + p3.yz) * p3.zy);
  float angle = h.x * 6.28318530718;
  return float2(cos(angle), sin(angle));
}

float gradNoise(float2 p) {
  float2 i = floor(p);
  float2 f = fract(p);
  float2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
  float a = dot(hash22(i + float2(0.0, 0.0)), f - float2(0.0, 0.0));
  float b = dot(hash22(i + float2(1.0, 0.0)), f - float2(1.0, 0.0));
  float c = dot(hash22(i + float2(0.0, 1.0)), f - float2(0.0, 1.0));
  float d = dot(hash22(i + float2(1.0, 1.0)), f - float2(1.0, 1.0));
  return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float veilFbm(float2 p) {
  float n = 0.0;
  float a = 0.58;
  for (int o = 0; o < 2; o++) {
    n += a * (gradNoise(p) * 0.5 + 0.5);
    p = p * 2.07 + float2(17.1, 31.7);
    a *= 0.42;
  }
  return n;
}

float sdRoundedBox(float2 p, float2 b, float r) {
  float2 q = abs(p) - b + r;
  return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// Exact 3-wave relay evaluation (Wave A 143.9 deg, Wave B Rev 225 deg, Wave C 45 deg).
float evalSingleWave(
    int idx,
    float2 q,
    float dNorm,
    float2 halfBox,
    float halfSize,
    float radius,
    float driftT
) {
  float2 dir = idx == 0 ? float2(0.589196, 0.807990)
      : (idx == 1 ? float2(-0.707107, 0.707107) : float2(0.707107, -0.707107));
  float2 asymDir = idx == 0 ? float2(0.987960, 0.154711)
      : (idx == 1 ? float2(0.0, 1.0) : float2(0.0, -1.0));
  float delay = idx == 0 ? 0.0 : (idx == 1 ? 2.5 : 5.0);
  float inDur = idx == 0 ? 0.55 : 0.60;
  float reversed = idx == 1 ? 1.0 : 0.0;
  float opacityW = idx == 0 ? 0.92 : 0.88;
  float bandW = idx == 0 ? 0.45 : 0.44;
  float elapsedWall = posMod(iTime - delay, 7.5);
  if (elapsedWall > 3.2) { return 0.0; }
  float cyclePhase = clamp(elapsedWall / 3.2, 0.0, 1.0);
  float tWave = cyclePhase * 3.2;
  float inEnv = clamp(tWave / inDur, 0.0, 1.0);
  float outEnv = clamp(1.0 - (tWave - 2.15) / 0.95, 0.0, 1.0);
  float globalEnv = inEnv * outEnv;
  if (globalEnv <= 0.0002) { return 0.0; }
  float fi = float(idx);
  float2 wPos = q * 1.12 + float2(driftT * 0.42, -driftT * 0.34) + fi * float2(3.7, 5.3);
  float2 warp = float2(veilFbm(wPos + float2(1.7, 3.1)), veilFbm(wPos + float2(8.3, 4.9))) - 0.5;
  float2 qWarped = q + warp * 0.46;
  float dNormWarped = sdRoundedBox(qWarped * halfBox, halfBox, radius) / halfSize;
  float dIn = max(0.0, -dNormWarped);
  float invEdgeW = 1.0 / 0.145;
  float ef = exp(-pow(max(0.0001, dIn * invEdgeW), 1.68));
  float ex = exp(-pow(max(0.0001, 1.0 - abs(qWarped.x)) * invEdgeW, 1.68));
  float ey = exp(-pow(max(0.0001, 1.0 - abs(qWarped.y)) * invEdgeW, 1.68));
  float rRatio = clamp(radius / min(halfBox.x, halfBox.y), 0.0, 1.0);
  float cornerMask = lvSmoothstep(1.0, 0.45, rRatio);
  float edgeField = ef + 0.56 * cornerMask * ex * ey;
  float uProj = dot(qWarped, dir);
  float asymProj = dot(qWarped, asymDir);
  float asymWeight = clamp(1.0 + 0.85 * asymProj, 0.0, 2.5);
  float phiSec = (1.9082 + 1.2987 * uProj) - edgeField * 0.45 * asymWeight;
  float sweepPhase = reversed > 0.5 ? (1.0 - cyclePhase) : cyclePhase;
  float dtWave = sweepPhase * REF_DUR - phiSec;
  float lateral = (dtWave / MODE_PHASE_PER_Q) + (warp.x - warp.y * 0.62) * 0.52;
  float bw = max(0.16, bandW * iVeilSoftness * 0.68);
  float coreCloud = exp(-0.5 * (lateral / bw) * (lateral / bw));
  float wideFold = exp(-0.5 * (lateral / (bw * 1.65)) * (lateral / (bw * 1.65))) * 0.20;
  float band = clamp(coreCloud * 0.88 + wideFold, 0.0, 1.0);
  float cornerHug = smoothstep(-0.32, 0.02, dNorm) * 0.68 * 0.38 * smoothstep(0.08, 0.68, band);
  float shade = clamp(band * 0.90 + cornerHug, 0.0, 1.0);
  return shade * opacityW * globalEnv;
}

// Evaluates Pass A wave luma & color at any screen UV.
float4 evalFieldAtUv(float2 uv) {
  float t = iTime;
  float driftT = t * iVeilSpeed;
  if (iMode > 1.5) {
    float2 p = (uv - 0.5) * iCanvasRes;
    float halfSize = max(iCanvasRes.x * 0.5, 2.0);
    float2 halfBox = float2(halfSize, max(iCanvasRes.y * 0.5, 2.0));
    float radius = clamp(iCornerRadius, 0.0, min(halfBox.x, halfBox.y));
    float dNorm = sdRoundedBox(p, halfBox, radius) / halfSize;
    float2 q = p / halfBox;
    float w0 = evalSingleWave(0, q, dNorm, halfBox, halfSize, radius, driftT);
    float w1 = evalSingleWave(1, q, dNorm, halfBox, halfSize, radius, driftT);
    float w2 = evalSingleWave(2, q, dNorm, halfBox, halfSize, radius, driftT);
    float shadeAmt = clamp((w0 + w1 + w2) / 1.15, 0.0, 1.0);
    float cIn = clamp(iCreating, 0.0, 1.0);
    float restPerim = lvSmoothstep(-0.68, 0.02, dNorm);
    float2 cloudWarp = float2(
      veilFbm(q * 1.12 + float2(driftT * 0.28, -driftT * 0.21) + float2(2.4, 5.1)) - 0.5,
      veilFbm(q * 1.26 + float2(-driftT * 0.22, driftT * 0.26) + float2(8.7, 1.9)) - 0.5
    );
    float wispFbm = veilFbm((q + cloudWarp * 0.56) * 1.65 + float2(-driftT * 0.19, -driftT * 0.24) + float2(4.3, 7.6));
    float fineWisp = veilFbm((q - cloudWarp * 0.36) * 2.85 + float2(driftT * 0.31, driftT * 0.18) + float2(11.2, 3.4));
    float rWarped = max(
      0.0,
      length(q * float2(1.05, 0.94) + cloudWarp * 0.68)
        - (wispFbm - 0.5) * 0.34
        - (fineWisp - 0.5) * 0.18
    );
    float wallClear = 1.0 - lvSmoothstep(-0.44, -0.02, dNorm + (wispFbm - 0.5) * 0.18);
    float tapCloud = 0.78 * exp(-1.65 * rWarped * rWarped) * (0.54 + 0.46 * wispFbm) * wallClear;
    float radialRamp = mix(restPerim, tapCloud, cIn);
    float perimField = radialRamp * (0.64 + 0.36 * veilFbm(q * 1.32 + float2(driftT * 0.22, -driftT * 0.19)));
    float edgeVignette = mix(1.0, exp(-1.55 * rWarped * rWarped) * wallClear, cIn);
    float haloWeight = clamp(max(0.3864, cIn * 0.94), 0.0, 1.0);
    shadeAmt = clamp(mix(shadeAmt * edgeVignette, max(shadeAmt * 0.68 * edgeVignette, perimField), haloWeight), 0.0, 1.0);
    float twoTone = isDark > 0.5 ? 0.94 : 0.96;
    float toneField = clamp(
      0.5 + 0.44 * q.x - 0.34 * q.y + 0.28 * (veilFbm(q * 0.95 + float2(driftT * 0.16, -driftT * 0.14)) - 0.5),
      0.0, 1.0
    );
    float3 activeVeilTint = mix(cPrimary, cSecondary, toneField * twoTone);
    float3 signedDelta = activeVeilTint - cPaperBase;
    float absMax = max(abs(signedDelta.r), max(abs(signedDelta.g), abs(signedDelta.b)));
    float tintStrength = smoothstep(0.0, 0.015, absMax);
    float3 posVec = absMax > 0.0001 ? (max(float3(0.0), signedDelta) / absMax) * tintStrength : float3(0.0);
    float3 negVec = absMax > 0.0001 ? (max(float3(0.0), -signedDelta) / absMax) * tintStrength : float3(0.0);
    float effectiveDepth = clamp(iVeilDepth + cIn * 0.10, 0.0, 0.85);
    float3 baseInside = clamp(cPaperBase + (posVec - negVec) * (shadeAmt * effectiveDepth), 0.0, 1.0);
    return float4(baseInside, shadeAmt);
  } else {
    float waveTime = t * 0.42;
    float imgWaveAmp = iMode < 0.5 ? 0.0024 : 0.0022;
    float aspect = iCanvasRes.x / max(1.0, iCanvasRes.y);
    float2 wp = uv * float2(aspect, 1.0);
    float2 da = float2(0.8, 0.6);
    float2 db = float2(-0.6, 0.8);
    float wa = sin(dot(wp, da) * 5.0 + waveTime * 1.1);
    float wb = sin(dot(wp, db) * 7.0 - waveTime * 0.8) * 0.5;
    float2 waveUv = clamp(uv + (db * wa + da * wb) * imgWaveAmp * min(iCanvasRes.x, iCanvasRes.y) / max(iCanvasRes, float2(1.0)), 0.0, 1.0);
    float2 q = waveUv * 2.4 + float2(t * 0.14, -t * 0.11);
    float n1 = veilFbm(q);
    float n2 = veilFbm(q + float2(n1 * 1.25 + 2.1, -n1 * 1.05 + 1.5));
    float2 warpedUv = waveUv + (float2(n1, n2) - 0.5) * 0.14;
    float l1 = exp(-((warpedUv.x - 0.26) * (warpedUv.x - 0.26) / 0.16 + (warpedUv.y - 0.30) * (warpedUv.y - 0.30) / 0.22));
    float l2 = exp(-((warpedUv.x - 0.74) * (warpedUv.x - 0.74) / 0.16 + (warpedUv.y - 0.70) * (warpedUv.y - 0.70) / 0.22));
    float l3 = exp(-((warpedUv.x - 0.50) * (warpedUv.x - 0.50) / 0.20 + (warpedUv.y - 0.48) * (warpedUv.y - 0.48) / 0.20));
    float diag = clamp(warpedUv.x * 0.62 + warpedUv.y * 0.58 - 0.10 + (n2 - 0.5) * 0.34, 0.0, 1.0);
    float3 fieldRgb = mix(cPrimary, cSecondary, diag);
    fieldRgb = mix(fieldRgb, cPrimary, clamp(l1 * 0.52, 0.0, 1.0));
    fieldRgb = mix(fieldRgb, cSecondary, clamp(l2 * 0.52, 0.0, 1.0));
    fieldRgb = mix(fieldRgb, cTertiary, clamp(l3 * 0.26, 0.0, 1.0));
    float alpha;
    if (iMode < 0.5) {
      float ug = uv.x + 0.032 * sin(uv.y * 6.0 - t * 2.3)
          + 0.025 * cos(uv.x * 6.8 + uv.y * 4.8 + t * 2.4)
          + 0.017 * sin(uv.x * 11.6 - uv.y * 8.8 - t * 3.1);
      float vg = uv.y + 0.038 * sin(uv.x * 5.6 - t * 2.0)
          + 0.028 * cos(uv.y * 8.6 + t * 1.9) * sin(uv.x * 8.4 - t * 2.7)
          + 0.019 * cos(uv.x * 10.8 + uv.y * 9.6 + t * 2.8);
      float ex = (ug - 0.5) / 0.485;
      float ey = (vg - 0.5) / 0.47;
      float rNorm = length(float2(ex * (0.74 + 0.26 * ex * ex), ey));
      float baseOval = clamp((1.08 - rNorm) / 1.08, 0.0, 1.0);
      float fbmG = 0.20 * sin(uv.x * 5.6 - uv.y * 4.2 + t * 2.3)
          + 0.15 * cos(uv.x * 9.2 + uv.y * 6.6 - t * 2.9)
          + 0.11 * sin(uv.x * 13.6 - uv.y * 10.4 + t * 3.3);
      float wispMod = 0.09 * sin(uv.x * 5.2 + uv.y * 3.8 - t * 1.8);
      float rWarped = max(0.0, rNorm - fbmG * 0.26 - wispMod);
      float wallDx = abs(uv.x - 0.5) / 0.5;
      float wallDy = abs(uv.y - 0.5) / 0.5;
      float wallClear = (1.0 - smoothstep(0.76, 0.99, wallDx))
          * (1.0 - smoothstep(0.76, 0.99, wallDy));
      float gaussBell = exp(-1.78 * rWarped * rWarped);
      float edgeWisp = baseOval * (1.0 - baseOval) * 2.35 * fbmG;
      float rawOval = clamp(baseOval * (0.90 + 0.35 * fbmG) + edgeWisp, 0.0, 1.0);
      float dist = rawOval * 48.0;
      float localCeiling = 39.5 + 7.2 * sin(uv.x * 5.2 + uv.y * 3.8 - t * 1.8);
      float coneRim = smoothstep(5.5, localCeiling, dist);
      float internalMist = 0.84 + 0.16 * sin(uv.x * 7.2 - uv.y * 5.4 + t * 2.6)
          * cos(uv.x * 4.4 + uv.y * 6.8 - t * 2.1);
      alpha = clamp((0.38 * pow(max(0.0001, coneRim), 1.35) + 0.62 * gaussBell) * wallClear * internalMist, 0.0, 1.0);
      float irisDist = length((uv - float2(0.5, 0.46)) * float2(1.4, 1.6));
      float irisMask = lvSmoothstep(iReveal * 1.45, iReveal * 1.45 - 0.38, irisDist);
      float centerCalm = 1.0 - mix(0.20, 0.30, isDark) * exp(-6.5 * dot(uv - 0.5, uv - 0.5));
      alpha *= irisMask * centerCalm;
    } else {
      float ug = uv.x + 0.030 * sin(uv.y * 6.0 - t * 2.3)
          + 0.022 * cos(uv.x * 6.8 + uv.y * 4.8 + t * 2.4)
          + 0.015 * sin(uv.x * 11.6 - uv.y * 8.8 - t * 3.1);
      float vg = uv.y + 0.036 * sin(uv.x * 5.6 - t * 2.0)
          + 0.026 * cos(uv.y * 8.6 + t * 1.9) * sin(uv.x * 8.4 - t * 2.7)
          + 0.017 * cos(uv.x * 10.8 + uv.y * 9.6 + t * 2.8);
      float ex = (ug - 0.5) / 0.62;
      float ey = (vg - 0.5) / 0.62;
      float rNorm = length(float2(ex * (0.74 + 0.26 * ex * ex), ey));
      float fbmS = 0.18 * sin(uv.x * 5.6 - uv.y * 4.2 + t * 2.3)
          + 0.14 * cos(uv.x * 9.2 + uv.y * 6.6 - t * 2.9)
          + 0.10 * sin(uv.x * 13.6 - uv.y * 10.4 + t * 3.3);
      float wispMod = 0.08 * sin(uv.x * 5.2 + uv.y * 3.8 - t * 1.8);
      float rWarped = max(0.0, rNorm - fbmS * 0.28 - wispMod);
      float wallDx = abs(uv.x - 0.5) / 0.5;
      float wallDy = abs(uv.y - 0.5) / 0.5;
      float wallClear = (1.0 - smoothstep(0.76, 0.99, wallDx))
          * (1.0 - smoothstep(0.76, 0.99, wallDy));
      float rimBase = exp(-1.25 * rWarped * rWarped) * wallClear;
      float internalMist = 0.84 + 0.16 * sin(uv.x * 7.2 - uv.y * 5.4 + t * 2.6)
          * cos(uv.x * 4.4 + uv.y * 6.8 - t * 2.1);
      float rim = clamp(rimBase * internalMist, 0.0, 1.0);
      float outerFeather = 1.0 - smoothstep(0.0, 0.48, rim);
      float featherMix = min(0.92, outerFeather * outerFeather * 0.92);
      fieldRgb = mix(fieldRgb, cPaperBase, featherMix);
      float rawR = length((uv - float2(0.5, 0.48)) * 2.0);
      float cssMask = 1.0 - smoothstep(0.38, 1.0, rawR);
      float edgeMask = smoothstep(0.04, 0.52, rim);
      alpha = clamp(rim * cssMask * edgeMask, 0.0, 1.0);
    }
    float rawFieldLuma = clamp(dot(fieldRgb, float3(0.299, 0.587, 0.114)) * 0.55 + n2 * 0.45, 0.0, 1.0);
    float pingPong = 0.08 + 0.84 * (0.5 - 0.5 * cos(3.14159265 * t / 18.0));
    float scanStart = isDark > 0.5 ? (iMode < 0.5 ? 0.679 : 0.723) : 1.095;
    float scanEnd = isDark > 0.5 ? -0.059 : -0.095;
    float scanBandWidth = isDark > 0.5 ? (iMode < 0.5 ? 0.72 : 0.76) : 0.86;
    float scanPos = mix(scanStart, scanEnd, pingPong);
    float envelope = lvSmoothstep(0.0, 0.08, pingPong) * lvSmoothstep(1.0, 0.92, pingPong);
    float scanBand = lvSmoothstep(scanBandWidth, 0.0, abs(rawFieldLuma - scanPos));
    float procLuma = clamp(pow(max(0.0001, scanBand), 1.2) * envelope, 0.0, 1.0) * alpha;
    float dodgeBurn = isDark > 0.5 ? (iMode < 0.5 ? 0.30 : 0.28) : 0.20;
    float3 linB = pow(max(float3(0.0001), fieldRgb), float3(2.2));
    float3 linF = pow(max(float3(0.0001), float3(procLuma)), float3(2.2));
    float3 dodgedRgb = pow(clamp(linB / max(float3(0.0001), 1.0 - linF * dodgeBurn), 0.0, 1.0), float3(0.454545));
    float outFieldAlpha = iMode >= 0.5 ? mix(alpha * 0.78, max(alpha * 0.62, procLuma), 0.50) : procLuma;
    return float4(dodgedRgb, outFieldAlpha);
  }
}

float2 turbulenceNoise2D(float2 p) {
  float3 p1 = float3(p.x * 3.6 + 12.34, p.y * 4.0 + 56.78, (p.x + p.y) * 2.4 + 91.23);
  float3 sinK = float3(-0.76960588, 0.20385969, 0.95559414);
  float3 cosK = float3(0.63851921, -0.97900012, -0.29468600);
  float3 s1 = sin(p1);
  float3 c1 = cos(p1);
  float3 s2 = s1 * cosK + c1 * sinK;
  float3 c2 = c1 * cosK - s1 * sinK;
  float2 val = float2(dot(s1, float3(1.0)), dot(s2, float3(1.0)));
  float3 s1_2 = 2.0 * s1 * c1;
  float3 s2_2 = 2.0 * s2 * c2;
  val += 0.5 * float2(dot(s1_2, float3(1.0)), dot(s2_2, float3(1.0)));
  float3 c1_2 = 1.0 - 2.0 * s1 * s1;
  float3 c2_2 = 1.0 - 2.0 * s2 * s2;
  val += 0.25 * float2(dot(2.0 * s1_2 * c1_2, float3(1.0)), dot(2.0 * s2_2 * c2_2, float3(1.0)));
  return val * 0.57142857;
}

float fbm3D(float3 p) {
  float3 q = p;
  q += 0.35 * sin(q.yzx * 1.4 + float3(0.0, 2.1, 4.2));
  q += 0.25 * cos(q.zxy * 2.3 + float3(1.5, 3.7, 0.8));
  float val = 0.0;
  float amp = 0.5;
  float3 dir1 = float3(0.81, 0.43, -0.39);
  float3 dir2 = float3(-0.42, 0.77, 0.48);
  float3 dir3 = float3(0.41, -0.47, 0.78);
  float3x3 m3 = float3x3(0.00, 0.80, 0.60, -0.80, 0.36, -0.48, -0.60, -0.48, 0.64);
  for (int i = 0; i < 3; i++) {
    float d1 = dot(q, dir1);
    float d2 = dot(q, dir2);
    float d3 = dot(q, dir3);
    float wave = sin(d1) * cos(d2) + sin(d2) * cos(d3) + sin(d3) * cos(d1);
    wave += 0.3 * sin(d1 * 1.3 - d2 * 1.7 + d3 * 1.1);
    val += amp * wave;
    q = m3 * q * 1.97 + float3(1.71, 2.93, 4.17);
    amp *= 0.5;
  }
  return val * 0.55;
}

// Evaluates a single RGB channel of the 135-degree staggered soft-bell honeycomb.
float evalHoneycombChannel(
    float2 samplePixel,
    float localLuma,
    float spacing,
    float invSpacing,
    float dispForceHalf,
    float innerFeatherCircle,
    float rawRadiusBase,
    float noiseFactor,
    float lMin,
    float lMax,
    float2 warpFullVec,
    float2 accTurb,
    float3 visWaveDir
) {
  float cA = -0.70710678;
  float sA = -0.70710678;
  float2 warpedP = samplePixel + warpFullVec * localLuma;
  float2 pUnrot = float2(cA * warpedP.x + sA * warpedP.y, -sA * warpedP.x + cA * warpedP.y);
  float centerRowF = floor(pUnrot.y * invSpacing + 0.5);
  float uvMult = (iMode > 1.5 ? 0.013 : 0.009) * 10.0;
  float waveFreq = (iMode > 1.5 ? 0.00115 : 0.0008) * 100.0;
  float sizeMin = max(0.0, 1.0 - 0.85 * noiseFactor);
  float sizeMax = 1.0 + 0.85 * noiseFactor;
  float minStableRadius = 0.08;
  float aaWidth = 0.12;
  float dotLumaMatte = smoothstep(lMin, lMax, localLuma);
  if (dotLumaMatte <= 0.0001) { return 0.0; }
  float maxDotRadius = max(minStableRadius, rawRadiusBase * sizeMax);
  float maxOuterRadius = max(maxDotRadius * 1.1, maxDotRadius * innerFeatherCircle + aaWidth);
  float maxOuterRadiusSq = maxOuterRadius * maxOuterRadius;
  float maxBound = maxOuterRadius + dispForceHalf;
  float accum = 0.0;
  for (int dr = -1; dr <= 1; dr++) {
    float row = centerRowF + float(dr);
    float isEven = 1.0 - fract(row * 0.5) * 2.0;
    float offsetHex = isEven * spacing * 0.5;
    float centerColF = floor((pUnrot.x - offsetHex) * invSpacing + 0.5);
    for (int dc = -1; dc <= 1; dc++) {
      float col = centerColF + float(dc);
      float2 localPos = float2(col * spacing + offsetHex, row * spacing);
      float2 gridCenter = float2(cA * localPos.x - sA * localPos.y, sA * localPos.x + cA * localPos.y);
      if (abs(warpedP.x - gridCenter.x) > maxBound || abs(warpedP.y - gridCenter.y) > maxBound) {
        continue;
      }
      float2 rawN = turbulenceNoise2D(gridCenter * uvMult + accTurb);
      float2 smN = smoothstep(0.0, 0.74, clamp(rawN * 0.5 + 0.5, 0.0, 1.0));
      float2 displacedCenter = gridCenter + (smN * 2.0 - 1.0) * dispForceHalf;
      float2 diff = warpedP - displacedCenter;
      float distSq = dot(diff, diff);
      if (distSq >= maxOuterRadiusSq) { continue; }
      float noiseMod = 1.0;
      if (noiseFactor > 0.0001) {
        float n3 = fbm3D(float3(displacedCenter * waveFreq, 0.0) + visWaveDir);
        float powN3 = pow(clamp(n3 * 0.5 + 0.5, 0.0001, 1.0), iNoise3DContrast);
        noiseMod = mix(1.0, mix(sizeMin, sizeMax, powN3), min(1.0, noiseFactor));
      }
      float rawRadius = rawRadiusBase * noiseMod;
      float dotRadius = max(minStableRadius, rawRadius);
      float outerRadius = max(dotRadius * 1.1, dotRadius * innerFeatherCircle + aaWidth);
      if (distSq < outerRadius * outerRadius) {
        float innerRadius = dotRadius * innerFeatherCircle;
        float subpixelFade = smoothstep(0.0, minStableRadius, rawRadius);
        float cov = lvSmoothstep(outerRadius, innerRadius, sqrt(distSq)) * subpixelFade;
        accum += cov * dotLumaMatte * (1.0 - accum);
      }
    }
  }
  return clamp(accum, 0.0, 1.0);
}

half4 main(float2 fragCoord) {
  float2 uv = fragCoord / max(iResolution, float2(1.0));
  float tapEase = clamp(iCreating, 0.0, 1.0);
  float isNull = iMode > 1.5 ? 1.0 : 0.0;
  float nullFinalMask = 1.0;
  if (isNull > 0.5) {
    float2 rel = uv - float2(0.5, 0.5);
    float angle = atan(rel.y, rel.x);
    float orbitAngle = iTime * (6.2831853 / mix(61.5, 24.0, tapEase));
    float angDiff = posMod(angle - orbitAngle, 6.2831853);
    float restOrbit = mix(0.22, 1.0, smoothstep(0.0, 1.25, angDiff) * (1.0 - smoothstep(3.21, 4.82, angDiff)));
    float tapOrbit = max(
      exp(-dot(rel / float2(0.44, 0.42), rel / float2(0.44, 0.42)) * 2.2),
      0.56 + 0.40 * (0.5 + 0.5 * sin(angDiff * 2.0))
    );
    float orbitMask = mix(restOrbit, tapOrbit, tapEase);
    float holeDist = length(rel / float2(0.422, 0.360));
    float restHole = lvSmoothstep(0.454, 0.95, holeDist);
    float tapRadialDist = length((uv - float2(0.49, 0.505)) / float2(0.51, 0.49));
    float coreRamp = clamp(tapEase / 0.58, 0.0, 1.0);
    float outerPull = clamp(tapEase / 0.72, 0.0, 1.0);
    float tapHole = mix(0.92 * coreRamp, 0.0, lvSmoothstep(0.18, 1.12, tapRadialDist)) * (1.0 - 0.15 * outerPull * lvSmoothstep(0.7, 1.1, tapRadialDist));
    float holeMask = mix(restHole, tapHole, tapEase);
    nullFinalMask = clamp(orbitMask * holeMask, 0.0, 1.0);
    if (nullFinalMask <= 0.002) {
      return half4(half3(cPaperBase), half(1.0));
    }
  }
  float4 waveSample = evalFieldAtUv(uv);
  if (isNull < 0.5 && waveSample.a <= 0.002) {
    return half4(0.0);
  }
  float edgeRadius = isNull > 0.5 ? mix(iEdgeRadius, 0.58, 0.55 * tapEase) : iEdgeRadius;
  float dispForce = isNull > 0.5 ? (iDispForce + 0.14 * tapEase) : iDispForce;
  float rgbShift = isNull > 0.5 ? iRgbShift * (1.0 - 0.45 * tapEase) : iRgbShift;
  float visWaveAffect = isNull > 0.5 ? max(iVisibleWaveAffect, 0.68 * tapEase) : iVisibleWaveAffect;
  float particleBoost = isNull > 0.5 ? (iParticleBoost + 0.28 * tapEase) : iParticleBoost;
  float lMin = isNull > 0.5 ? 0.24 * (1.0 - 0.85 * tapEase) : 0.02;
  float lMax = isNull > 0.5 ? mix(0.979, 0.68, tapEase) : 0.34;
  float lumaScale = isNull > 0.5 ? 1.55 : 1.0;
  float localLuma = clamp(waveSample.a * lumaScale, 0.0, 1.0);
  float3 loaderRGB = waveSample.rgb;
  if (localLuma > lMin) {
    float2 basePixel = (uv - 0.5) * iCanvasRes * 0.1;
    float2 warpFullVec = float2(iLumaWarp * 0.1);
    float2 rgbShiftVec = float2(-0.156434, 0.987688) * (rgbShift * 0.1);
    float invSpacing = 1.0 / max(0.02, iDotSpacing);
    float innerFeatherCircle = 1.0 - clamp(edgeRadius, 0.01, 0.99);
    float rawRadiusBase = iDotSize * 0.002;
    float2 accTurb = isNull > 0.5 ? iTime * float2(0.15, 0.15) : iTime * float2(0.102, 0.102);
    float3 visWaveDir =
      isNull > 0.5 ? iTime * float3(0.2765, 0.259, 0.35) : iTime * float3(0.1896, 0.1776, 0.24);
    float wR = evalHoneycombChannel(basePixel - rgbShiftVec, localLuma, iDotSpacing, invSpacing, dispForce * 0.5, innerFeatherCircle, rawRadiusBase, visWaveAffect, lMin, lMax, warpFullVec, accTurb, visWaveDir);
    float wG = evalHoneycombChannel(basePixel, localLuma, iDotSpacing, invSpacing, dispForce * 0.5, innerFeatherCircle, rawRadiusBase, visWaveAffect, lMin, lMax, warpFullVec, accTurb, visWaveDir);
    float wB = evalHoneycombChannel(basePixel + rgbShiftVec, localLuma, iDotSpacing, invSpacing, dispForce * 0.5, innerFeatherCircle, rawRadiusBase, visWaveAffect, lMin, lMax, warpFullVec, accTurb, visWaveDir);
    float3 pWeights = float3(wR, wG, wB);
    float pAvg = (wR + wG + wB) * 0.3333333;
    float3 effectiveWeights = mix(float3(pAvg), pWeights, clamp(iRgbOpacity, 0.0, 1.0));
    float3 pChroma = float3(wR - pAvg, wG - pAvg, wB - pAvg) * iRgbOpacity;
    float prismBoost = clamp(particleBoost, 0.25, 2.0);
    float3 effectiveBgRGB = waveSample.rgb;
    float bgLum = dot(effectiveBgRGB, float3(0.299, 0.587, 0.114));
    float loaderPrism = smoothstep(0.42, 0.90, bgLum) * 0.44 * prismBoost;
    float3 blendedParticleRGB;
    if (isDark < 0.5) {
      blendedParticleRGB = mix(effectiveBgRGB, clamp(cParticle, 0.0, 1.0), clamp(0.72 * max(0.25, particleBoost * 0.85), 0.0, 0.94));
    } else {
      blendedParticleRGB = clamp(effectiveBgRGB + cParticle * particleBoost, 0.0, 1.0);
      loaderPrism = max(loaderPrism, smoothstep(0.08, 0.48, bgLum) * 0.44 * prismBoost);
    }
    loaderRGB = clamp(mix(effectiveBgRGB, blendedParticleRGB, effectiveWeights) + pChroma * loaderPrism, 0.0, 1.0);
  }
  if (isNull > 0.5) {
    float effOp = min(1.0, iEffectOpacity + 0.10 * tapEase);
    float3 scaledRGB = clamp(cPaperBase + (loaderRGB - cPaperBase) * effOp, 0.0, 1.0);
    float3 outRgb = mix(cPaperBase, scaledRGB, nullFinalMask);
    return half4(half3(outRgb), half(1.0));
  } else {
    float outAlpha = clamp(waveSample.a * iEffectOpacity, 0.0, 1.0);
    float anchorMix = smoothstep(0.0, 0.26, outAlpha);
    float3 outRgb = mix(cPaperBase, loaderRGB, anchorMix);
    return half4(half3(outRgb) * half(outAlpha), half(outAlpha));
  }
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createParticleRevealShader(): RuntimeShader? = runCatching {
    RuntimeShader(PARTICLE_REVEAL_AGSL)
}.getOrNull()

/**
 * Authentic Particle Reveal AGSL shader (135-degree staggered soft-bell honeycomb lattice
 * with 99-degree RGB chromatic prism shift, 2D turbulence drift, 3D FBM size waves, and
 * gaseous FBM iris reveal) themed to the app's active Material 3 [ColorScheme].
 *
 * Anchored around PixelMusic's bottom navigation bar (portrait) or left navigation rail
 * (landscape), with an Android 10–12 Canvas fallback.
 */
@Composable
fun ParticleRevealNavBarOverlay(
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
    val config = remember(scheme, isDark) { buildThemedParticleRevealConfig(scheme, isDark) }
    val density = LocalDensity.current.density

    val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val shader = remember(supportsAgsl) {
        if (supportsAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            createParticleRevealShader()
        } else {
            null
        }
    }
    val paint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }

    val revealProgress = remember { Animatable(0f) }
    val opacityEnvelope = remember { Animatable(0f) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isRunning = true
        revealProgress.snapTo(0f)
        opacityEnvelope.snapTo(0f)
        coroutineScope {
            launch {
                opacityEnvelope.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = ParticleRevealEnterEasing)
                )
            }
            launch {
                revealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 820, easing = ParticleRevealEnterEasing)
                )
            }
        }
        delay(holdDurationMs)
        opacityEnvelope.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = dissolveDurationMs.toInt(), easing = ParticleRevealExitEasing)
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
                    elapsedSec = (elapsedSec + dt) % 3600f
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
        val currentOpacity = opacityEnvelope.value
        val currentReveal = revealProgress.value
        if (currentOpacity <= 0.002f || size.width <= 1f || size.height <= 1f) return@Canvas

        val virtualWidth = if (isLandscapeRail) size.height else size.width
        val virtualHeight = if (isLandscapeRail) size.width else size.height
        val safeDensity = density.coerceAtLeast(1f)

        if (supportsAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            val widthDp = (virtualWidth / safeDensity).coerceAtLeast(1f)
            val heightDp = (virtualHeight / safeDensity).coerceAtLeast(1f)
            val shortSide = maxOf(84f, (maxOf(80f, min(widthDp, heightDp)) * 1.1692308f) / 1.02f)
            val canvasW: Float
            val canvasH: Float
            if (virtualWidth > virtualHeight) {
                canvasH = shortSide
                canvasW = (virtualWidth / virtualHeight.coerceAtLeast(1f)) * shortSide
            } else {
                canvasW = shortSide
                canvasH = (virtualHeight / virtualWidth.coerceAtLeast(1f)) * shortSide
            }
            val cornerRadiusCanvas = min(
                (plateCornerRadius.value / widthDp) * canvasW,
                min(canvasW, canvasH) * 0.5f
            )

            // Offset iTime into the luminous peak of the 18s contour sweep so the reveal
            // opens immediately with crisp honeycomb particles.
            val shaderTime = 4.4f + elapsedSec

            shader.setFloatUniform("iResolution", virtualWidth, virtualHeight)
            shader.setFloatUniform("iCanvasRes", canvasW, canvasH)
            shader.setFloatUniform("iCornerRadius", cornerRadiusCanvas)
            shader.setFloatUniform("iTime", shaderTime)
            shader.setFloatUniform("iMode", 0.0f)
            shader.setFloatUniform("iCreating", 0.0f)
            shader.setFloatUniform("iReveal", (0.18f + 0.82f * currentReveal).coerceIn(0f, 1f))
            shader.setFloatUniform("cPrimary", config.primary.red, config.primary.green, config.primary.blue)
            shader.setFloatUniform("cSecondary", config.secondary.red, config.secondary.green, config.secondary.blue)
            shader.setFloatUniform("cTertiary", config.tertiary.red, config.tertiary.green, config.tertiary.blue)
            shader.setFloatUniform("cParticle", config.particle.red, config.particle.green, config.particle.blue)
            shader.setFloatUniform("cPaperBase", config.paperBase.red, config.paperBase.green, config.paperBase.blue)
            shader.setFloatUniform("iEffectOpacity", config.effectOpacity * currentOpacity)
            shader.setFloatUniform("iVeilDepth", config.veilDepth)
            shader.setFloatUniform("iVeilSoftness", config.veilSoftness)
            shader.setFloatUniform("iVeilSpeed", config.veilSpeed)
            shader.setFloatUniform("iDotSpacing", config.dotSpacing)
            shader.setFloatUniform("iDotSize", config.dotSize)
            shader.setFloatUniform("iEdgeRadius", config.edgeRadius)
            shader.setFloatUniform("iDispForce", config.dispForce)
            shader.setFloatUniform("iLumaWarp", config.lumaWarp)
            shader.setFloatUniform("iVisibleWaveAffect", config.visibleWaveAffect)
            shader.setFloatUniform("iNoise3DContrast", config.noise3DContrast)
            shader.setFloatUniform("iParticleBoost", config.particleBoost)
            shader.setFloatUniform("iRgbShift", config.rgbShift)
            shader.setFloatUniform("iRgbOpacity", config.rgbOpacity)
            shader.setFloatUniform("isDark", if (config.isDark) 1.0f else 0.0f)
            paint.shader = shader

            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                if (isLandscapeRail) {
                    native.translate(size.width, 0f)
                    native.rotate(90f)
                }
                native.drawRect(0f, 0f, virtualWidth, virtualHeight, paint)
                native.restore()
            }
        } else {
            // Smooth themed particle + gaseous aurora fallback for Android 10–12
            val alpha = currentOpacity * (if (isDark) 0.56f else 0.44f)
            val brush = if (isLandscapeRail) {
                Brush.horizontalGradient(
                    colors = listOf(
                        config.primary.copy(alpha = alpha),
                        config.secondary.copy(alpha = alpha * 0.5f),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = size.width
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        config.secondary.copy(alpha = alpha * 0.5f),
                        config.primary.copy(alpha = alpha)
                    ),
                    startY = size.height * 0.15f,
                    endY = size.height
                )
            }
            drawRect(brush = brush, topLeft = Offset.Zero, size = Size(size.width, size.height))

            val dotCount = 26
            val baseDotRadius = 2.4f * safeDensity
            for (i in 0 until dotCount) {
                val frac = (i + 0.5f) / dotCount
                val wave = sin(elapsedSec * 2.1f + i * 0.9f)
                val drift = cos(elapsedSec * 1.4f + i * 1.3f)
                val cx = if (isLandscapeRail) {
                    size.width * (0.18f + 0.55f * ((i * 37 % 100) / 100f)) + drift * 6f
                } else {
                    size.width * frac + drift * 6f
                }
                val cy = if (isLandscapeRail) {
                    size.height * frac + wave * 6f
                } else {
                    size.height * (0.35f + 0.55f * ((i * 53 % 100) / 100f)) + wave * 6f
                }
                val dotAlpha = (0.35f + 0.65f * (wave * 0.5f + 0.5f)) * currentOpacity * currentReveal
                drawCircle(
                    color = config.particle.copy(alpha = dotAlpha.coerceIn(0f, 0.85f)),
                    radius = baseDotRadius * (0.7f + 0.5f * (wave * 0.5f + 0.5f)),
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
