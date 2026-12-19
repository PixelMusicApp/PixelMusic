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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val GrainWaveEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

private const val GRAIN_DISSOLVE_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uSeed;
uniform float uIntensity;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    half4 base = content.eval(fragCoord);
    if (base.a < 0.001) {
        return base;
    }

    float p = clamp(uProgress, 0.0, 1.0);
    // Smooth slow fade-in and graceful fade-out as the wave exits past the edges
    float envIn = smoothstep(0.0, 0.14, p);
    float envOut = 1.0 - smoothstep(0.76, 1.0, p);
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

    // Organic silk-like undulating wave pattern that sweeps slowly out through the edges
    float wavePattern = 0.042 * sin(angle * 5.0 - p * 4.2 + uSeed)
        + 0.026 * cos(angle * 3.0 + p * 2.8 - uSeed * 0.7);
    float shapedDist = distNorm + wavePattern;

    // Wave front travels from touch point well past 1.0 so it glides cleanly through the edges
    float waveFront = p * 1.34 - 0.08;
    float bandWidth = 0.24;
    float distFromFront = shapedDist - waveFront;

    // Soft asymmetric crest: slightly tighter leading edge, silky trailing grain tail
    float leadMask = smoothstep(bandWidth * 0.65, 0.0, max(distFromFront, 0.0));
    float trailMask = smoothstep(bandWidth * 1.25, 0.0, max(-distFromFront, 0.0));
    float waveBand = (distFromFront >= 0.0 ? leadMask : trailMask) * env;

    if (waveBand < 0.001) {
        return base;
    }

    // Distance to button edges so the grain softly highlights as the wave passes through the edges
    float edgePx = min(
        min(fragCoord.x, res.x - fragCoord.x),
        min(fragCoord.y, res.y - fragCoord.y)
    );
    float minDim = max(min(res.x, res.y), 1.0);
    float edgeBoost = 1.0 + 0.45 * smoothstep(minDim * 0.24, 0.0, edgePx);

    // Crisp 1px physical micro-grain (never chunky/blurry blocks)
    float2 pxCoord = floor(fragCoord);
    float fineGrain = hash21(pxCoord + float2(uSeed * 13.7, uSeed * 29.3));
    float microStipple = hash21(floor(fragCoord * 0.75) + float2(-uSeed * 19.1, uSeed * 7.9));
    float grain = mix(fineGrain, microStipple, 0.25);

    // Subtle crisp 1.2px tangential wave shimmer (zero blurry icon smearing)
    float2 dir = length(delta) > 0.5 ? normalize(delta) : float2(1.0, 0.0);
    float2 rippleOffset = dir * (sin(distFromFront * 18.0) * waveBand * 1.25 * uIntensity);
    float2 samplePos = clamp(
        fragCoord + rippleOffset,
        float2(0.5),
        max(res - float2(0.5), float2(0.5))
    );
    half4 rippled = content.eval(samplePos);
    half4 col = mix(base, rippled, half(waveBand * 0.45));

    // Crisp crystalline grain dissolve stipple: subtle micro-contrast + delicate luminous specks
    float darkStipple = smoothstep(0.62, 0.96, grain) * waveBand * edgeBoost * uIntensity * 0.16;
    float brightSpeck = smoothstep(0.70, 0.985, fineGrain) * waveBand * edgeBoost * uIntensity * 0.30;

    // Gentle edge-passing sheen right along the wave crest
    float crest = smoothstep(bandWidth * 0.35, 0.0, abs(distFromFront)) * env * edgeBoost * 0.08 * uIntensity;

    col.rgb *= half(1.0 - darkStipple);
    col.a = min(col.a, base.a);
    col.rgb = clamp(col.rgb + half3(brightSpeck + crest) * col.a, half3(0.0), half3(col.a));

    return col;
}
"""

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
    intensity: Float
): RenderEffect {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uResolution", width, height)
    runtimeShader.setFloatUniform("uOrigin", originX, originY)
    runtimeShader.setFloatUniform("uProgress", progress)
    runtimeShader.setFloatUniform("uSeed", seed)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    return AndroidRenderEffect
        .createRuntimeShaderEffect(runtimeShader, "content")
        .asComposeRenderEffect()
}

/**
 * Applies a crisp, slow-flowing AGSL [RuntimeShader] micro-grain wave dissolve via
 * [Modifier.graphicsLayer] that ripples smoothly from the touch point and passes out
 * through the button edges on interaction.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed. At rest (`progress == 0f || progress == 1f`),
 * `renderEffect` is cleared to `null` for zero idle GPU overhead.
 */
fun Modifier.grainDissolveOnInteract(
    enabled: Boolean = true,
    durationMillis: Int = 820,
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
                        progress.snapTo(0.005f)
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
                        intensity = intensity
                    )
                } else {
                    renderEffect = null
                }
            }
    }
}
