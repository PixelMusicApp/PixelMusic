package com.saurav.pixelmusic.presentation.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BorealisTapWaveEasing = CubicBezierEasing(0.28f, 0.72f, 0.36f, 1.0f)

private data class BorealisTapPalette(
    val base0: Color,
    val base1: Color,
    val base2: Color,
    val edge0: Color,
    val edge1: Color
)

private fun buildBorealisTapPalette(
    scheme: ColorScheme,
    isDark: Boolean,
    waveTint: Color
): BorealisTapPalette {
    val rawBase0 = if (isDark) {
        lerp(scheme.primary, scheme.primaryContainer, 0.35f)
    } else {
        lerp(scheme.primary, Color.White, 0.14f)
    }
    val rawBase1 = if (isDark) {
        lerp(scheme.tertiary, scheme.primary, 0.45f)
    } else {
        lerp(scheme.tertiary, scheme.primary, 0.38f)
    }
    val rawBase2 = if (isDark) {
        lerp(scheme.secondary, scheme.tertiary, 0.50f)
    } else {
        lerp(scheme.secondary, scheme.tertiary, 0.45f)
    }
    val rawEdge0 = if (isDark) {
        lerp(scheme.primary, Color.White, 0.36f)
    } else {
        lerp(scheme.primary, scheme.tertiary, 0.28f)
    }
    val rawEdge1 = if (isDark) {
        lerp(scheme.tertiary, Color.White, 0.30f)
    } else {
        lerp(scheme.tertiary, scheme.secondary, 0.32f)
    }

    return if (waveTint != Color.Unspecified) {
        BorealisTapPalette(
            base0 = lerp(rawBase0, waveTint, 0.38f),
            base1 = lerp(rawBase1, waveTint, 0.25f),
            base2 = rawBase2,
            edge0 = lerp(rawEdge0, waveTint, 0.35f),
            edge1 = rawEdge1
        )
    } else {
        BorealisTapPalette(
            base0 = rawBase0,
            base1 = rawBase1,
            base2 = rawBase2,
            edge0 = rawEdge0,
            edge1 = rawEdge1
        )
    }
}

private const val BOREALIS_TAP_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float2 uOriginNorm;
uniform float uProgress;
uniform float uTime;
uniform float uIntensity;
uniform float uHasSurfaceTint;
layout(color) uniform half4 uBase0;
layout(color) uniform half4 uBase1;
layout(color) uniform half4 uBase2;
layout(color) uniform half4 uEdge0;
layout(color) uniform half4 uEdge1;
layout(color) uniform half4 uSurfaceTint;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

float smoothNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float borealisDither(float2 pixel) {
    return fract(sin(dot(pixel, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

float3 borealisGradient(float3 c1, float3 c2, float3 c3, float x) {
    float3 g = mix(c1, c2, smoothstep(0.0, 0.48, x));
    return mix(g, c3, smoothstep(0.48, 1.0, x));
}

half4 main(float2 fragCoord) {
    half4 base = content.eval(fragCoord);
    if (base.a < 0.001 && uHasSurfaceTint < 0.5) {
        return base;
    }

    float p = clamp(uProgress, 0.0, 1.0);
    float envIn = smoothstep(0.0, 0.18, p);
    float envOut = 1.0 - smoothstep(0.45, 1.0, p);
    float env = envIn * envOut;
    if (env < 0.001) {
        return base;
    }

    float2 res = max(uResolution, float2(1.0));
    float2 orig = clamp(uOriginNorm, float2(0.0), float2(1.0));
    float2 originPx = orig * res;

    float2 deltaPx = fragCoord - originPx;
    float maxPxDist = max(
        max(length(originPx), length(originPx - float2(res.x, 0.0))),
        max(length(originPx - float2(0.0, res.y)), length(originPx - res))
    );
    maxPxDist = max(maxPxDist, 1.0);
    float distNorm = length(deltaPx) / maxPxDist;

    // Undulating organic Borealis aurora curtain noise
    float2 uv = fragCoord / res;
    float flowT = uTime + p * 1.45;
    float n1 = smoothNoise(uv * float2(3.0, 2.4) + float2(flowT * 0.42, -flowT * 0.28));
    float n2 = smoothNoise(uv * float2(5.4, 4.2) - float2(flowT * 0.30, flowT * 0.38));
    float auroraNoise = n1 * 0.65 + n2 * 0.35;

    // Soft organic displacement of the expanding Borealis wave front
    float waveFront = p * 1.38 + (auroraNoise - 0.5) * 0.12;
    float distFromFront = distNorm - waveFront;
    float sigma = distFromFront >= 0.0 ? 0.30 : 0.48;
    float waveBand = exp(-(distFromFront * distFromFront) / (2.0 * sigma * sigma)) * env;
    float coreCrest = exp(-(distFromFront * distFromFront) / (2.0 * 0.16 * 0.16)) * env;

    if (waveBand < 0.002) {
        return base;
    }

    // Perimeter rim / lighting-wrap boost as the Borealis wave kisses the button edges
    float edgePx = min(
        min(fragCoord.x, res.x - fragCoord.x),
        min(fragCoord.y, res.y - fragCoord.y)
    );
    float minDim = max(min(res.x, res.y), 1.0);
    float rimMask = smoothstep(minDim * 0.24, 0.0, edgePx);
    float edgeBoost = 1.0 + 0.36 * rimMask;

    // 3-color Borealis core + iridescent aurora ribbon edge
    float gradX = clamp(uv.x * 0.72 + auroraNoise * 0.42 - p * 0.18, 0.0, 1.0);
    float3 coreRgb = borealisGradient(float3(uBase0.rgb), float3(uBase1.rgb), float3(uBase2.rgb), gradX);
    float ribbon = sin(uv.x * 6.5 + flowT * 1.55 + auroraNoise * 2.6) * 0.5 + 0.5;
    float3 edgeRgb = mix(float3(uEdge0.rgb), float3(uEdge1.rgb), ribbon);
    float3 auroraRgb = mix(coreRgb, edgeRgb, clamp(coreCrest * 0.58 + rimMask * 0.40, 0.0, 0.80));

    float strength = clamp((waveBand * 0.54 + coreCrest * 0.24) * edgeBoost * uIntensity, 0.0, 1.0);
    float dither = borealisDither(fragCoord) / 255.0;

    // On transparent container regions (e.g. MiniPlayer pill body), render soft flowing Borealis wash
    if (base.a < 0.001) {
        float3 tintMix = mix(auroraRgb, float3(uSurfaceTint.rgb), 0.22);
        float a = clamp(strength * 0.34, 0.0, 0.44);
        float3 outRgb = clamp(tintMix * a + dither * a, 0.0, a);
        return half4(half3(outRgb), half(a));
    }

    // Gentle liquid-gel refraction along the Borealis wave normal
    float2 dir = length(deltaPx) > 0.5 ? normalize(deltaPx) : float2(1.0, 0.0);
    float2 samplePos = clamp(
        fragCoord + dir * (waveBand * 0.85 * uIntensity),
        float2(0.5),
        max(res - float2(0.5), float2(0.5))
    );
    half4 refracted = content.eval(samplePos);
    half4 col = mix(base, refracted, half(waveBand * 0.26));

    half safeAlpha = max(col.a, half(0.001));
    float3 unpremul = clamp(float3(col.rgb / safeAlpha), 0.0, 1.0);
    float lum = dot(unpremul, float3(0.299, 0.587, 0.114));
    float isLightSurface = smoothstep(0.56, 0.84, lum);

    // Dark & mid-tone surfaces: luminous Borealis screen blend + subtle rim sheen
    float3 screenBlend = 1.0 - (1.0 - unpremul) * (1.0 - auroraRgb * clamp(strength * 0.72, 0.0, 0.82));
    float3 darkSurfaceRgb = clamp(screenBlend + edgeRgb * (rimMask * coreCrest * 0.26 * uIntensity), 0.0, 1.0);

    // Light & bright surfaces: crisp chromatic Borealis aurora wash that stays vivid without washing out
    float lightMix = clamp(strength * 0.44 + rimMask * coreCrest * 0.18 * uIntensity, 0.0, 0.58);
    float3 lightSurfaceRgb = mix(unpremul, auroraRgb, lightMix);

    float3 finalRgb = clamp(mix(darkSurfaceRgb, lightSurfaceRgb, isLightSurface) + dither, 0.0, 1.0);
    half outAlpha = min(col.a, base.a);
    return half4(half3(finalRgb) * outAlpha, outAlpha);
}
"""

/**
 * External trigger controller for [Modifier.borealisTapContainer], allowing child buttons
 * (e.g. Mini Player Previous, Play/Pause, Next) to launch a Borealis aurora wave from their
 * normalized position across the entire parent container.
 */
@Stable
class BorealisTapController {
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
fun rememberBorealisTapController(): BorealisTapController = remember { BorealisTapController() }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createBorealisTapShader(): Any? =
    runCatching { RuntimeShader(BOREALIS_TAP_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildBorealisTapRenderEffect(
    shader: Any,
    width: Float,
    height: Float,
    originNormX: Float,
    originNormY: Float,
    progress: Float,
    timeSeed: Float,
    intensity: Float,
    palette: BorealisTapPalette,
    surfaceTintArgb: Int?
): RenderEffect {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uResolution", width, height)
    runtimeShader.setFloatUniform("uOriginNorm", originNormX, originNormY)
    runtimeShader.setFloatUniform("uProgress", progress)
    runtimeShader.setFloatUniform("uTime", timeSeed)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    runtimeShader.setColorUniform("uBase0", palette.base0.toArgb())
    runtimeShader.setColorUniform("uBase1", palette.base1.toArgb())
    runtimeShader.setColorUniform("uBase2", palette.base2.toArgb())
    runtimeShader.setColorUniform("uEdge0", palette.edge0.toArgb())
    runtimeShader.setColorUniform("uEdge1", palette.edge1.toArgb())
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
 * Applies a touch-reactive Google Borealis AGSL aurora wave via [Modifier.graphicsLayer]
 * that starts immediately on touch and glides smoothly out through the edges.
 *
 * Uses Android 13+ (API 33+) [RuntimeShader]; no-op on older versions or when system
 * animations are removed. At rest (`progress == 0f || progress == 1f`), `renderEffect`
 * is cleared to `null` for zero idle GPU overhead.
 */
fun Modifier.borealisTapOnInteract(
    enabled: Boolean = true,
    durationMillis: Int = 1750,
    intensity: Float = 1f,
    waveTint: Color = Color.Unspecified
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.surface.luminance() < 0.5f
        val palette = remember(scheme, isDark, waveTint) {
            buildBorealisTapPalette(scheme, isDark, waveTint)
        }
        var shader by remember { mutableStateOf<Any?>(null) }
        val progress = remember { Animatable(0f) }
        val coroutineScope = rememberCoroutineScope()
        var touchOriginNorm by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
        var timeSeed by remember { mutableFloatStateOf(0.85f) }
        var activeJob by remember { mutableStateOf<Job?>(null) }

        this
            .pointerInput(enabled, durationMillis) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    // Never cut off or burst over an in-flight wave: only one smooth wave at a time.
                    if (activeJob?.isActive == true || (progress.value > 0.001f && progress.value < 0.999f)) {
                        return@awaitEachGesture
                    }
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    touchOriginNorm = Offset(
                        (down.position.x / w).coerceIn(0f, 1f),
                        (down.position.y / h).coerceIn(0f, 1f)
                    )
                    timeSeed = (timeSeed + 2.37f) % 60f
                    activeJob = coroutineScope.launch {
                        if (shader == null) {
                            shader = withContext(Dispatchers.Default) { createBorealisTapShader() }
                        }
                        if (shader == null) return@launch
                        progress.snapTo(0f)
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = durationMillis,
                                easing = BorealisTapWaveEasing
                            )
                        )
                        progress.snapTo(0f)
                    }
                }
            }
            .graphicsLayer {
                val activeShader = shader
                val p = progress.value
                if (activeShader != null && p > 0.001f && p < 0.999f && size.width > 1f && size.height > 1f) {
                    renderEffect = buildBorealisTapRenderEffect(
                        shader = activeShader,
                        width = size.width,
                        height = size.height,
                        originNormX = touchOriginNorm.x,
                        originNormY = touchOriginNorm.y,
                        progress = p,
                        timeSeed = timeSeed,
                        intensity = intensity,
                        palette = palette,
                        surfaceTintArgb = null
                    )
                } else {
                    renderEffect = null
                }
            }
    }
}

/**
 * Container-wide variant of [borealisTapOnInteract] driven externally by a [BorealisTapController].
 * Used on the Mini Player container so tapping Previous, Play/Pause, or Next sends a flowing
 * Borealis aurora wave sweeping across the entire Mini Player from that button's position.
 */
fun Modifier.borealisTapContainer(
    controller: BorealisTapController,
    enabled: Boolean = true,
    durationMillis: Int = 2050,
    intensity: Float = 1f,
    surfaceWaveTint: Color = Color.Unspecified
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        return this
    }
    return composed {
        if (!enabled || AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.surface.luminance() < 0.5f
        val palette = remember(scheme, isDark, surfaceWaveTint) {
            buildBorealisTapPalette(scheme, isDark, surfaceWaveTint)
        }
        var shader by remember { mutableStateOf<Any?>(null) }
        val progress = remember { Animatable(0f) }
        var timeSeed by remember { mutableFloatStateOf(1.64f) }
        val tintArgb = if (surfaceWaveTint != Color.Unspecified) surfaceWaveTint.toArgb() else null

        val coroutineScope = rememberCoroutineScope()
        var activeJob by remember { mutableStateOf<Job?>(null) }

        LaunchedEffect(controller.triggerCount) {
            if (controller.triggerCount == 0) return@LaunchedEffect
            // Only one smooth wave at a time: never break or restart an in-flight container wave.
            if (activeJob?.isActive == true || (progress.value > 0.001f && progress.value < 0.999f)) {
                return@LaunchedEffect
            }
            timeSeed = (timeSeed + 2.37f) % 60f
            activeJob = coroutineScope.launch {
                if (shader == null) {
                    shader = withContext(Dispatchers.Default) { createBorealisTapShader() }
                }
                if (shader == null) return@launch
                progress.snapTo(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = durationMillis,
                        easing = BorealisTapWaveEasing
                    )
                )
                progress.snapTo(0f)
            }
        }

        this.graphicsLayer {
            val activeShader = shader
            val p = progress.value
            if (activeShader != null && p > 0.001f && p < 0.999f && size.width > 1f && size.height > 1f) {
                val origin = controller.originNorm ?: Offset(0.8f, 0.5f)
                renderEffect = buildBorealisTapRenderEffect(
                    shader = activeShader,
                    width = size.width,
                    height = size.height,
                    originNormX = origin.x,
                    originNormY = origin.y,
                    progress = p,
                    timeSeed = timeSeed,
                    intensity = intensity,
                    palette = palette,
                    surfaceTintArgb = tintArgb
                )
            } else {
                renderEffect = null
            }
        }
    }
}

private const val BOREALIS_CONTINUOUS_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float uTime;
uniform float uReveal;
uniform float uIntensity;
layout(color) uniform half4 uBase0;
layout(color) uniform half4 uBase1;
layout(color) uniform half4 uBase2;
layout(color) uniform half4 uEdge0;
layout(color) uniform half4 uEdge1;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

float smoothNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float borealisDither(float2 pixel) {
    return fract(sin(dot(pixel, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

float3 borealisGradient(float3 c1, float3 c2, float3 c3, float x) {
    float3 g = mix(c1, c2, smoothstep(0.0, 0.48, x));
    return mix(g, c3, smoothstep(0.48, 1.0, x));
}

half4 main(float2 fragCoord) {
    half4 base = content.eval(fragCoord);
    float reveal = clamp(uReveal, 0.0, 1.0);
    if (base.a < 0.001 || reveal < 0.001) {
        return base;
    }

    float2 res = max(uResolution, float2(1.0));
    float2 uv = fragCoord / res;

    // One continuous, lazily drifting Borealis aurora curtain
    float t = uTime;
    float n1 = smoothNoise(uv * float2(2.6, 2.1) + float2(t * 0.24, -t * 0.14));
    float n2 = smoothNoise(uv * float2(4.8, 3.6) - float2(t * 0.18, t * 0.20));
    float auroraNoise = n1 * 0.65 + n2 * 0.35;

    // Traveling silky Borealis wave band sitting gently across the surface
    float wavePhase = uv.x * 3.1 - t * 0.62 + (auroraNoise - 0.5) * 1.9;
    float waveBand = pow(sin(wavePhase) * 0.5 + 0.5, 1.55);
    float secondaryBand = pow(sin(uv.x * 1.8 + uv.y * 1.6 - t * 0.38 + auroraNoise * 1.5) * 0.5 + 0.5, 1.7);
    float combinedWave = clamp(waveBand * 0.68 + secondaryBand * 0.32, 0.0, 1.0);

    float edgePx = min(
        min(fragCoord.x, res.x - fragCoord.x),
        min(fragCoord.y, res.y - fragCoord.y)
    );
    float minDim = max(min(res.x, res.y), 1.0);
    float rimMask = smoothstep(minDim * 0.28, 0.0, edgePx);
    float edgeBoost = 1.0 + 0.34 * rimMask;

    float gradX = clamp(uv.x * 0.68 + auroraNoise * 0.42 + sin(t * 0.30) * 0.12, 0.0, 1.0);
    float3 coreRgb = borealisGradient(float3(uBase0.rgb), float3(uBase1.rgb), float3(uBase2.rgb), gradX);
    float ribbon = sin(uv.x * 5.2 - t * 0.85 + auroraNoise * 2.4) * 0.5 + 0.5;
    float3 edgeRgb = mix(float3(uEdge0.rgb), float3(uEdge1.rgb), ribbon);
    float3 auroraRgb = mix(coreRgb, edgeRgb, clamp(combinedWave * 0.50 + rimMask * 0.42, 0.0, 0.82));

    float strength = clamp((0.22 + combinedWave * 0.48) * edgeBoost * uIntensity * reveal, 0.0, 1.0);
    float dither = borealisDither(fragCoord) / 255.0;

    half safeAlpha = max(base.a, half(0.001));
    float3 unpremul = clamp(float3(base.rgb / safeAlpha), 0.0, 1.0);
    float lum = dot(unpremul, float3(0.299, 0.587, 0.114));
    float isLightSurface = smoothstep(0.56, 0.84, lum);

    // Dark & vivid surfaces (e.g. primary pill buttons): luminous Borealis screen blend + rim sheen
    float3 screenBlend = 1.0 - (1.0 - unpremul) * (1.0 - auroraRgb * clamp(strength * 0.72, 0.0, 0.80));
    float3 darkSurfaceRgb = clamp(screenBlend + edgeRgb * (rimMask * combinedWave * 0.22 * uIntensity * reveal), 0.0, 1.0);

    // Light surfaces (e.g. bottom sheet): soft chromatic Borealis aurora veil preserving legibility
    float lightMix = clamp(strength * 0.34 + rimMask * combinedWave * 0.14 * uIntensity * reveal, 0.0, 0.46);
    float3 lightSurfaceRgb = mix(unpremul, auroraRgb, lightMix);

    float3 finalRgb = clamp(mix(darkSurfaceRgb, lightSurfaceRgb, isLightSurface) + dither, 0.0, 1.0);
    return half4(half3(finalRgb) * base.a, base.a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createBorealisContinuousShader(): Any? =
    runCatching { RuntimeShader(BOREALIS_CONTINUOUS_AGSL) }.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildBorealisContinuousRenderEffect(
    shader: Any,
    width: Float,
    height: Float,
    timeSec: Float,
    reveal: Float,
    intensity: Float,
    palette: BorealisTapPalette
): RenderEffect {
    val runtimeShader = shader as RuntimeShader
    runtimeShader.setFloatUniform("uResolution", width, height)
    runtimeShader.setFloatUniform("uTime", timeSec)
    runtimeShader.setFloatUniform("uReveal", reveal)
    runtimeShader.setFloatUniform("uIntensity", intensity)
    runtimeShader.setColorUniform("uBase0", palette.base0.toArgb())
    runtimeShader.setColorUniform("uBase1", palette.base1.toArgb())
    runtimeShader.setColorUniform("uBase2", palette.base2.toArgb())
    runtimeShader.setColorUniform("uEdge0", palette.edge0.toArgb())
    runtimeShader.setColorUniform("uEdge1", palette.edge1.toArgb())
    return AndroidRenderEffect
        .createRuntimeShaderEffect(runtimeShader, "content")
        .asComposeRenderEffect()
}

private val BorealisContinuousRevealEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Renders one continuous, smoothly undulating Google Borealis AGSL aurora wave sitting
 * on a pill button or container. Smoothly fades in/out via [active] with zero bursts or
 * restarts; clears `renderEffect` to `null` when fully inactive for zero idle GPU overhead.
 */
fun Modifier.borealisContinuousGlow(
    active: Boolean = true,
    intensity: Float = 0.92f,
    waveTint: Color = Color.Unspecified,
    revealDurationMillis: Int = 900
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        return this
    }
    return composed {
        if (AppAnimationManager.isAnimationsRemoved) {
            return@composed this
        }

        val scheme = MaterialTheme.colorScheme
        val isDark = scheme.surface.luminance() < 0.5f
        val palette = remember(scheme, isDark, waveTint) {
            buildBorealisTapPalette(scheme, isDark, waveTint)
        }
        var shader by remember { mutableStateOf<Any?>(null) }
        val reveal by animateFloatAsState(
            targetValue = if (active) 1f else 0f,
            animationSpec = tween(
                durationMillis = revealDurationMillis,
                easing = BorealisContinuousRevealEasing
            ),
            label = "borealis_continuous_reveal"
        )
        var timeSec by remember { mutableFloatStateOf(0f) }

        LaunchedEffect(active || reveal > 0.001f) {
            if (!active && reveal <= 0.001f) return@LaunchedEffect
            if (shader == null) {
                shader = withContext(Dispatchers.Default) { createBorealisContinuousShader() }
            }
            if (shader == null) return@LaunchedEffect
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        timeSec = (timeSec + dt) % 600f
                    }
                    lastNanos = frameNanos
                }
            }
        }

        this.graphicsLayer {
            val activeShader = shader
            if (activeShader != null && reveal > 0.001f && size.width > 1f && size.height > 1f) {
                renderEffect = buildBorealisContinuousRenderEffect(
                    shader = activeShader,
                    width = size.width,
                    height = size.height,
                    timeSec = timeSec,
                    reveal = reveal,
                    intensity = intensity,
                    palette = palette
                )
            } else {
                renderEffect = null
            }
        }
    }
}
