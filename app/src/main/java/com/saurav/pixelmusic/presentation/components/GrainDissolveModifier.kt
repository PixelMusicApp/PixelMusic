package com.saurav.pixelmusic.presentation.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val GRAIN_DISSOLVE_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float2 uOrigin;
uniform float uProgress;
uniform float uSeed;
uniform float uGrainSize;
uniform float uIntensity;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    half4 base = content.eval(fragCoord);
    if (base.a < 0.001) {
        return base;
    }

    float p = clamp(uProgress, 0.0, 1.0);
    float env = sin(p * 3.14159265);
    if (env < 0.001) {
        return base;
    }

    float maxR = max(length(uResolution), 1.0);
    float dist = length(fragCoord - uOrigin);
    float wave = p * (maxR * 1.15);
    float band = max(maxR * 0.44, 48.0);
    float ring = smoothstep(band, 0.0, abs(dist - wave)) * env;

    float cellSize = max(uGrainSize, 1.0);
    float2 cell = floor(fragCoord / cellSize);
    float g1 = hash21(cell + uSeed);
    float g2 = hash21(floor(fragCoord / (cellSize * 2.0)) + uSeed * 1.37);
    float grain = mix(g1, g2, 0.35);

    float dissolve = smoothstep(0.30, 0.78, grain) * ring * uIntensity;
    float angle = g1 * 6.2831853;
    float2 jitter = float2(cos(angle), sin(angle)) * (dissolve * cellSize * 3.2);
    float2 samplePos = clamp(
        fragCoord + jitter,
        float2(0.0),
        max(uResolution - float2(1.0), float2(0.0))
    );
    half4 scattered = content.eval(samplePos);

    half4 col = mix(base, scattered, half(dissolve * 0.85));

    float cut = smoothstep(0.62, 0.96, grain) * ring * uIntensity * 0.48;
    col *= half(1.0 - cut);

    float speck = smoothstep(0.76, 0.98, g1) * ring * uIntensity * 0.24;
    col.a = min(col.a, base.a);
    col.rgb = clamp(col.rgb + half3(speck) * col.a, half3(0.0), half3(col.a));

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
    grainSizePx: Float,
    intensity: Float
): RenderEffect {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uResolution", width, height)
    runtimeShader.setFloatUniform("uOrigin", originX, originY)
    runtimeShader.setFloatUniform("uProgress", progress)
    runtimeShader.setFloatUniform("uSeed", seed)
    runtimeShader.setFloatUniform("uGrainSize", grainSizePx)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    return AndroidRenderEffect
        .createRuntimeShaderEffect(runtimeShader, "content")
        .asComposeRenderEffect()
}

/**
 * Applies a tactile AGSL [RuntimeShader] grain dissolve burst via [Modifier.graphicsLayer]
 * radiating from the user's touch point on interaction.
 *
 * Capped strictly to Android 15 (API 35 / VANILLA_ICE_CREAM) and higher; no-op on older versions
 * or when system animations are removed. At rest (`progress == 0f || progress == 1f`),
 * `renderEffect` is cleared to `null` for zero idle GPU overhead.
 */
fun Modifier.grainDissolveOnInteract(
    enabled: Boolean = true,
    durationMillis: Int = 440,
    intensity: Float = 1f
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val density = LocalDensity.current
        val grainSizePx = remember(density) { with(density) { 1.5.dp.toPx() }.coerceAtLeast(1.5f) }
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
                        progress.snapTo(0.01f)
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = durationMillis,
                                easing = FastOutSlowInEasing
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
                        grainSizePx = grainSizePx,
                        intensity = intensity
                    )
                } else {
                    renderEffect = null
                }
            }
    }
}
