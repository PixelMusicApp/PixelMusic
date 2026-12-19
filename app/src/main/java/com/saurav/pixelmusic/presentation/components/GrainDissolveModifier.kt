package com.saurav.pixelmusic.presentation.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val GrainWaveEasing = CubicBezierEasing(0.0f, 0.0f, 0.30f, 1.0f)

private const val GRAIN_DISSOLVE_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float2 uOriginNorm;
uniform float uProgress;
uniform float uSeed;
uniform float uIntensity;
uniform float uHasSurfaceTint;
layout(color) uniform half4 uSurfaceTint;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    half4 base = content.eval(fragCoord);
    if (base.a < 0.001 && uHasSurfaceTint < 0.5) {
        return base;
    }

    float p = clamp(uProgress, 0.0, 1.0);
    // Instant entry on touch, silky fade-out as the wave glides past the far edges
    float envIn = smoothstep(0.0, 0.02, p);
    float envOut = 1.0 - smoothstep(0.76, 1.0, p);
    float env = envIn * envOut;
    if (env < 0.001) {
        return base;
    }

    float2 res = max(uResolution, float2(1.0));
    float2 uv = fragCoord / res;
    float2 orig = clamp(uOriginNorm, float2(0.0), float2(1.0));

    // Normalized UV-space distance stays 100% continuous even while a button's width/weight animates
    float2 deltaUv = uv - orig;
    float maxUvDist = max(
        max(length(orig), length(orig - float2(1.0, 0.0))),
        max(length(orig - float2(0.0, 1.0)), length(orig - float2(1.0, 1.0)))
    );
    maxUvDist = max(maxUvDist, 0.001);
    float distNorm = length(deltaUv) / maxUvDist;

    // Gentle organic wave modulation that smoothly fades to 0 near the touch center (no pinwheel break)
    float angle = atan(deltaUv.y, deltaUv.x);
    float patternWeight = smoothstep(0.0, 0.18, distNorm);
    float wavePattern = patternWeight * (
        0.028 * sin(angle * 4.0 - p * 3.0 + uSeed)
        + 0.016 * cos(angle * 2.0 + p * 2.0 - uSeed * 0.6)
    );
    float shapedDist = distNorm + wavePattern;

    // Single unbroken Gaussian wave crest sweeping smoothly from touch point out through all edges
    float waveFront = p * 1.28;
    float distFromFront = shapedDist - waveFront;
    float sigma = distFromFront >= 0.0 ? 0.11 : 0.19;
    float waveBand = exp(-(distFromFront * distFromFront) / (2.0 * sigma * sigma)) * env;

    if (waveBand < 0.002) {
        return base;
    }

    float edgePx = min(
        min(fragCoord.x, res.x - fragCoord.x),
        min(fragCoord.y, res.y - fragCoord.y)
    );
    float minDim = max(min(res.x, res.y), 1.0);
    float edgeBoost = 1.0 + 0.42 * smoothstep(minDim * 0.24, 0.0, edgePx);

    // Crisp 1px physical micro-grain
    float2 pxCoord = floor(fragCoord);
    float fineGrain = hash21(pxCoord + float2(uSeed * 13.7, uSeed * 29.3));
    float microStipple = hash21(floor(fragCoord * 0.75) + float2(-uSeed * 19.1, uSeed * 7.9));
    float grain = mix(fineGrain, microStipple, 0.22);

    float crest = exp(-(distFromFront * distFromFront) / (2.0 * 0.055 * 0.055)) * env * edgeBoost * uIntensity;

    // On transparent container regions (e.g. MiniPlayer pill body), render the continuous passing grain wave
    if (base.a < 0.001) {
        float speck = smoothstep(0.56, 0.96, fineGrain) * waveBand * edgeBoost * uIntensity * 0.25;
        float a = clamp(crest * 0.10 + speck, 0.0, 0.34);
        half3 tintRgb = mix(uSurfaceTint.rgb, half3(1.0), half(0.28));
        return half4(tintRgb * half(a), half(a));
    }

    // Single smooth outward micro-ripple (no oscillating double-stripe break)
    float2 deltaPx = fragCoord - (orig * res);
    float2 dir = length(deltaPx) > 0.5 ? normalize(deltaPx) : float2(1.0, 0.0);
    float2 rippleOffset = dir * (waveBand * 0.9 * uIntensity);
    float2 samplePos = clamp(
        fragCoord + rippleOffset,
        float2(0.5),
        max(res - float2(0.5), float2(0.5))
    );
    half4 rippled = content.eval(samplePos);
    half4 col = mix(base, rippled, half(waveBand * 0.32));

    float darkStipple = smoothstep(0.64, 0.96, grain) * waveBand * edgeBoost * uIntensity * 0.14;
    float brightSpeck = smoothstep(0.66, 0.985, fineGrain) * waveBand * edgeBoost * uIntensity * 0.30;

    col.rgb *= half(1.0 - darkStipple);
    col.a = min(col.a, base.a);
    col.rgb = clamp(col.rgb + half3(brightSpeck + crest * 0.09) * col.a, half3(0.0), half3(col.a));

    return col;
}
"""

/**
 * External trigger controller for [Modifier.grainDissolveContainer], allowing child buttons
 * (e.g. Mini Player Previous, Play/Pause, Next) to launch a grain dissolve wave from their
 * normalized position across the entire parent container.
 */
@Stable
class GrainDissolveController {
    internal var triggerCount by mutableIntStateOf(0)
        private set
    internal var originNorm by mutableStateOf<Offset?>(null)
        private set

    fun trigger(originNorm: Offset? = null) {
        this.originNorm = originNorm
        triggerCount += 1
    }
}

@Composable
fun rememberGrainDissolveController(): GrainDissolveController = remember { GrainDissolveController() }

/*
 * Keep RuntimeShader & android.graphics.RenderEffect isolated behind Any / @RequiresApi(35)
 * so ART on Android 10-14 never resolves API 33+ classes when verifying this modifier.
 */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun createGrainDissolveShader(): Any? =
    runCatching { RuntimeShader(GRAIN_DISSOLVE_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun buildGrainDissolveRenderEffect(
    shader: Any,
    width: Float,
    height: Float,
    originNormX: Float,
    originNormY: Float,
    progress: Float,
    seed: Float,
    intensity: Float,
    surfaceTintArgb: Int?
): RenderEffect {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uResolution", width, height)
    runtimeShader.setFloatUniform("uOriginNorm", originNormX, originNormY)
    runtimeShader.setFloatUniform("uProgress", progress)
    runtimeShader.setFloatUniform("uSeed", seed)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    if (surfaceTintArgb != null) {
        runtimeShader.setFloatUniform("uHasSurfaceTint", 1f)
        runtimeShader.setColorUniform("uSurfaceTint", surfaceTintArgb)
    } else {
        runtimeShader.setFloatUniform("uHasSurfaceTint", 0f)
        runtimeShader.setColorUniform("uSurfaceTint", 0xFFFFFFFF.toInt())
    }
    return AndroidRenderEffect
        .createRuntimeShaderEffect(runtimeShader, "content")
        .asComposeRenderEffect()
}

/**
 * Applies a continuous, slow-flowing AGSL [RuntimeShader] micro-grain wave dissolve via
 * [Modifier.graphicsLayer] that starts immediately on touch and glides smoothly out through
 * the edges without interruption even while button dimensions animate.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed. At rest (`progress == 0f || progress == 1f`),
 * `renderEffect` is cleared to `null` for zero idle GPU overhead.
 */
fun Modifier.grainDissolveOnInteract(
    enabled: Boolean = true,
    durationMillis: Int = 1800,
    intensity: Float = 1f
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val shader = remember { createGrainDissolveShader() } ?: return@composed this
        val progress = remember { Animatable(0f) }
        val coroutineScope = rememberCoroutineScope()
        var touchOriginNorm by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
        var seed by remember { mutableFloatStateOf(1.37f) }
        var activeJob by remember { mutableStateOf<Job?>(null) }

        this
            .pointerInput(enabled, durationMillis) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    touchOriginNorm = Offset(
                        (down.position.x / w).coerceIn(0f, 1f),
                        (down.position.y / h).coerceIn(0f, 1f)
                    )
                    seed = (seed + 7.13f) % 97.0f
                    activeJob?.cancel()
                    activeJob = coroutineScope.launch {
                        progress.snapTo(0.015f)
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = durationMillis,
                                easing = GrainWaveEasing
                            )
                        )
                        progress.snapTo(0f)
                    }
                }
            }
            .graphicsLayer {
                val p = progress.value
                if (p > 0.001f && p < 0.999f && size.width > 1f && size.height > 1f) {
                    renderEffect = buildGrainDissolveRenderEffect(
                        shader = shader,
                        width = size.width,
                        height = size.height,
                        originNormX = touchOriginNorm.x,
                        originNormY = touchOriginNorm.y,
                        progress = p,
                        seed = seed,
                        intensity = intensity,
                        surfaceTintArgb = null
                    )
                } else {
                    renderEffect = null
                }
            }
    }
}

/**
 * Container-wide variant of [grainDissolveOnInteract] driven externally by a [GrainDissolveController].
 * Used on the Mini Player container so tapping Previous, Play/Pause, or Next sends a continuous slow
 * micro-grain wave sweeping across the entire Mini Player from that button's position.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher.
 */
fun Modifier.grainDissolveContainer(
    controller: GrainDissolveController,
    enabled: Boolean = true,
    durationMillis: Int = 2200,
    intensity: Float = 1f,
    surfaceWaveTint: Color = Color.Unspecified
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val shader = remember { createGrainDissolveShader() } ?: return@composed this
        val progress = remember { Animatable(0f) }
        var seed by remember { mutableFloatStateOf(2.19f) }
        val tintArgb = if (surfaceWaveTint != Color.Unspecified) surfaceWaveTint.toArgb() else null

        LaunchedEffect(controller.triggerCount) {
            if (controller.triggerCount == 0) return@LaunchedEffect
            seed = (seed + 7.13f) % 97.0f
            progress.snapTo(0.015f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMillis,
                    easing = GrainWaveEasing
                )
            )
            progress.snapTo(0f)
        }

        this.graphicsLayer {
            val p = progress.value
            if (p > 0.001f && p < 0.999f && size.width > 1f && size.height > 1f) {
                val origin = controller.originNorm ?: Offset(0.8f, 0.5f)
                renderEffect = buildGrainDissolveRenderEffect(
                    shader = shader,
                    width = size.width,
                    height = size.height,
                    originNormX = origin.x,
                    originNormY = origin.y,
                    progress = p,
                    seed = seed,
                    intensity = intensity,
                    surfaceTintArgb = tintArgb
                )
            } else {
                renderEffect = null
            }
        }
    }
}
