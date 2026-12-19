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

private val GrainWaveEasing = CubicBezierEasing(0.0f, 0.0f, 0.35f, 1.0f)

private const val GRAIN_DISSOLVE_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float2 uOrigin;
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
    // Instant visibility on touch, graceful fade-out as the wave exits past the edges
    float envIn = smoothstep(0.0, 0.015, p);
    float envOut = 1.0 - smoothstep(0.78, 1.0, p);
    float env = envIn * envOut;
    if (env < 0.001) {
        return base;
    }

    float2 res = max(uResolution, float2(1.0));
    float2 delta = fragCoord - uOrigin;
    float maxDist = max(
        max(length(uOrigin), length(uOrigin - float2(res.x, 0.0))),
        max(length(uOrigin - float2(0.0, res.y)), length(uOrigin - res))
    );
    maxDist = max(maxDist, 1.0);

    float distNorm = length(delta) / maxDist;
    float angle = atan(delta.y, delta.x);

    // Organic silk-like undulating wave pattern sweeping slowly across and out through the edges
    float wavePattern = 0.038 * sin(angle * 5.0 - p * 3.6 + uSeed)
        + 0.022 * cos(angle * 3.0 + p * 2.4 - uSeed * 0.7);
    float shapedDist = distNorm + wavePattern;

    float waveFront = 0.02 + p * 1.26;
    float bandWidth = 0.22;
    float distFromFront = shapedDist - waveFront;

    float leadMask = smoothstep(bandWidth * 0.65, 0.0, max(distFromFront, 0.0));
    float trailMask = smoothstep(bandWidth * 1.35, 0.0, max(-distFromFront, 0.0));
    float waveBand = (distFromFront >= 0.0 ? leadMask : trailMask) * env;

    if (waveBand < 0.001) {
        return base;
    }

    float edgePx = min(
        min(fragCoord.x, res.x - fragCoord.x),
        min(fragCoord.y, res.y - fragCoord.y)
    );
    float minDim = max(min(res.x, res.y), 1.0);
    float edgeBoost = 1.0 + 0.48 * smoothstep(minDim * 0.24, 0.0, edgePx);

    // Crisp 1px physical micro-grain (zero chunky or blurry blocks)
    float2 pxCoord = floor(fragCoord);
    float fineGrain = hash21(pxCoord + float2(uSeed * 13.7, uSeed * 29.3));
    float microStipple = hash21(floor(fragCoord * 0.75) + float2(-uSeed * 19.1, uSeed * 7.9));
    float grain = mix(fineGrain, microStipple, 0.25);

    float crest = smoothstep(bandWidth * 0.38, 0.0, abs(distFromFront)) * env * edgeBoost * uIntensity;

    // On transparent container regions (e.g. MiniPlayer pill body), render the silky passing grain wave
    if (base.a < 0.001) {
        float speck = smoothstep(0.58, 0.96, fineGrain) * waveBand * edgeBoost * uIntensity * 0.24;
        float veil = (crest * 0.09 + speck);
        float a = clamp(veil, 0.0, 0.34);
        half3 tintRgb = mix(uSurfaceTint.rgb, half3(1.0), half(0.28));
        return half4(tintRgb * half(a), half(a));
    }

    // Subtle crisp 1.1px wave shimmer (keeps icons & text razor-sharp)
    float2 dir = length(delta) > 0.5 ? normalize(delta) : float2(1.0, 0.0);
    float2 rippleOffset = dir * (sin(distFromFront * 16.0) * waveBand * 1.1 * uIntensity);
    float2 samplePos = clamp(
        fragCoord + rippleOffset,
        float2(0.5),
        max(res - float2(0.5), float2(0.5))
    );
    half4 rippled = content.eval(samplePos);
    half4 col = mix(base, rippled, half(waveBand * 0.40));

    float darkStipple = smoothstep(0.64, 0.96, grain) * waveBand * edgeBoost * uIntensity * 0.15;
    float brightSpeck = smoothstep(0.68, 0.985, fineGrain) * waveBand * edgeBoost * uIntensity * 0.30;

    col.rgb *= half(1.0 - darkStipple);
    col.a = min(col.a, base.a);
    col.rgb = clamp(col.rgb + half3(brightSpeck + crest * 0.08) * col.a, half3(0.0), half3(col.a));

    return col;
}
"""

/**
 * External trigger controller for [Modifier.grainDissolveContainer], allowing child buttons
 * (e.g. Mini Player Previous, Play/Pause, Next) to launch a grain dissolve wave from their
 * position across the entire parent container.
 */
@Stable
class GrainDissolveController {
    internal var triggerCount by mutableIntStateOf(0)
        private set
    internal var origin by mutableStateOf<Offset?>(null)
        private set

    fun trigger(origin: Offset? = null) {
        this.origin = origin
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
    originX: Float,
    originY: Float,
    progress: Float,
    seed: Float,
    intensity: Float,
    surfaceTintArgb: Int?
): RenderEffect {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uResolution", width, height)
    runtimeShader.setFloatUniform("uOrigin", originX, originY)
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
 * Applies a slow, crisp AGSL [RuntimeShader] micro-grain wave dissolve via [Modifier.graphicsLayer]
 * that ripples smoothly from the touch point and passes out through the button edges on interaction.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed. At rest (`progress == 0f || progress == 1f`),
 * `renderEffect` is cleared to `null` for zero idle GPU overhead.
 */
fun Modifier.grainDissolveOnInteract(
    enabled: Boolean = true,
    durationMillis: Int = 1900,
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
        var touchOrigin by remember { mutableStateOf<Offset?>(null) }
        var seed by remember { mutableFloatStateOf(1.37f) }
        var activeJob by remember { mutableStateOf<Job?>(null) }

        this
            .pointerInput(enabled, durationMillis) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    touchOrigin = down.position
                    seed = (seed + 7.13f) % 97.0f
                    activeJob?.cancel()
                    activeJob = coroutineScope.launch {
                        progress.snapTo(0.02f)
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
                    val origin = touchOrigin ?: Offset(size.width * 0.5f, size.height * 0.5f)
                    renderEffect = buildGrainDissolveRenderEffect(
                        shader = shader,
                        width = size.width,
                        height = size.height,
                        originX = origin.x,
                        originY = origin.y,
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
 * Used on the Mini Player container so tapping Previous, Play/Pause, or Next sends a slow micro-grain
 * wave sweeping across the entire Mini Player from that button's position.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher.
 */
fun Modifier.grainDissolveContainer(
    controller: GrainDissolveController,
    enabled: Boolean = true,
    durationMillis: Int = 2300,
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
            progress.snapTo(0.02f)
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
                val origin = controller.origin ?: Offset(size.width * 0.8f, size.height * 0.5f)
                renderEffect = buildGrainDissolveRenderEffect(
                    shader = shader,
                    width = size.width,
                    height = size.height,
                    originX = origin.x,
                    originY = origin.y,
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
