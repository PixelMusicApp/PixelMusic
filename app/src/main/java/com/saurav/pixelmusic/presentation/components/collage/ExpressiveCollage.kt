package com.saurav.pixelmusic.presentation.components.collage

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.saurav.pixelmusic.data.preferences.CollageMotion
import com.saurav.pixelmusic.data.preferences.CollagePattern
import com.saurav.pixelmusic.data.preferences.CollageSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

@Composable
fun rememberCollageAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) != 0f
        }.getOrDefault(true)
    }
}

@Composable
fun ExpressiveCollageFrame(
    pattern: CollagePattern,
    motion: CollageMotion,
    spacing: CollageSpacing,
    height: Dp,
    padding: Dp = 0.dp,
    modifier: Modifier = Modifier,
    onTileClick: ((index: Int) -> Unit)? = null,
    tileContent: @Composable (index: Int) -> Unit
) {
    val animationsEnabled = rememberCollageAnimationsEnabled()
    val speed = if (animationsEnabled) motion.speedMultiplier else 0f
    val isRunning = speed > 0f
    val timeSec = remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(isRunning, lifecycleOwner) {
        if (!isRunning) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                timeSec.floatValue += (now - lastNanos) / 1_000_000_000f
                lastNanos = now
            }
        }
    }

    val phaseProvider = remember(speed) {
        { (timeSec.floatValue * speed) / 7f }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        if (pattern == CollagePattern.CLASSIC) {
            ClassicAnimatedCollage(
                requestedHeight = height,
                timeSecondsProvider = { timeSec.floatValue },
                speed = speed,
                onTileClick = onTileClick,
                tileContent = tileContent
            )
        } else {
            val layout = remember(pattern) { CollageLayouts.layoutFor(pattern) }
            ShapedAnimatedCollage(
                layout = layout,
                spacing = spacing,
                speed = speed,
                animationsEnabled = animationsEnabled,
                phaseProvider = phaseProvider,
                onTileClick = onTileClick,
                tileContent = tileContent
            )
        }
    }
}

private sealed interface ClassicMotion {
    data class Rotate(val amplitudeDeg: Float, val cycles: Float) : ClassicMotion
    data class Drift(val dxDp: Float, val dyDp: Float, val cycles: Float) : ClassicMotion
    data object MorphRotate : ClassicMotion
}

private data class ClassicTileSpec(
    val width: Dp,
    val height: Dp,
    val alignment: Alignment,
    val baseRotation: Float,
    val shape: Shape,
    val offsetX: Dp,
    val offsetY: Dp,
    val motion: ClassicMotion,
    val backgroundColor: Color? = null
)

@Composable
private fun ClassicAnimatedCollage(
    requestedHeight: Dp,
    timeSecondsProvider: () -> Float,
    speed: Float,
    onTileClick: ((Int) -> Unit)?,
    tileContent: @Composable (Int) -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boxHeight = maxHeight
        val size = minOf(300.dp, requestedHeight)
        val tiles = remember(size, boxHeight) {
            listOf(
                ClassicTileSpec(
                    width = size * 0.8f,
                    height = size * 0.48f,
                    alignment = Alignment.Center,
                    baseRotation = 45f,
                    shape = RoundedCornerShape(50),
                    offsetX = 0.dp,
                    offsetY = 0.dp,
                    motion = ClassicMotion.Rotate(5f, 1f)
                ),
                ClassicTileSpec(
                    width = size * 0.4f,
                    height = size * 0.24f,
                    alignment = Alignment.TopStart,
                    baseRotation = 0f,
                    shape = CircleShape,
                    offsetX = 15.dp,
                    offsetY = boxHeight * 0.05f,
                    motion = ClassicMotion.Drift(3f, 2f, 1f)
                ),
                ClassicTileSpec(
                    width = size * 0.4f,
                    height = size * 0.24f,
                    alignment = Alignment.TopEnd,
                    baseRotation = 0f,
                    shape = CircleShape,
                    offsetX = (-15).dp,
                    offsetY = -boxHeight * 0.05f,
                    motion = ClassicMotion.Drift(-3f, -2f, 0.8f)
                ),
                ClassicTileSpec(
                    width = size * 0.6f,
                    height = size * 0.35f,
                    alignment = Alignment.TopStart,
                    baseRotation = -20f,
                    shape = RoundedCornerShape(20.dp),
                    offsetX = 30.dp,
                    offsetY = boxHeight * 0.1f,
                    motion = ClassicMotion.Rotate(-4f, 1.25f)
                ),
                ClassicTileSpec(
                    width = size * 0.9f,
                    height = size * 0.9f,
                    alignment = Alignment.TopEnd,
                    baseRotation = 0f,
                    shape = CollageShapeCatalog.toShape(CollageShape.COOKIE_6),
                    offsetX = 42.dp,
                    offsetY = 0.dp,
                    motion = ClassicMotion.MorphRotate
                )
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(boxHeight * 0.6f)
            ) {
                tiles.take(3).forEachIndexed { idx, spec ->
                    ClassicTile(
                        index = idx,
                        spec = spec.copy(backgroundColor = surfaceColor),
                        timeSecondsProvider = timeSecondsProvider,
                        speed = speed,
                        onClick = onTileClick?.let { cb -> { cb(idx) } },
                        tileContent = tileContent
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(boxHeight * 0.4f)
            ) {
                tiles.drop(3).forEachIndexed { idx, spec ->
                    ClassicTile(
                        index = idx + 3,
                        spec = spec,
                        timeSecondsProvider = timeSecondsProvider,
                        speed = speed,
                        onClick = onTileClick?.let { cb -> { cb(idx + 3) } },
                        tileContent = tileContent
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.ClassicTile(
    index: Int,
    spec: ClassicTileSpec,
    timeSecondsProvider: () -> Float,
    speed: Float,
    onClick: (() -> Unit)?,
    tileContent: @Composable (Int) -> Unit
) {
    val polygon = remember(spec.motion) {
        if (spec.motion is ClassicMotion.MorphRotate) {
            CollageShapeCatalog.scaledPolygon(CollageShape.COOKIE_6)
        } else null
    }

    val motionModifier = Modifier.graphicsLayer {
        val phase = (timeSecondsProvider() * speed) / 7f
        when (val m = spec.motion) {
            is ClassicMotion.Rotate -> {
                rotationZ = spec.baseRotation + m.amplitudeDeg * sin(phase * TWO_PI * m.cycles)
            }
            is ClassicMotion.Drift -> {
                rotationZ = spec.baseRotation
                val p = phase * m.cycles
                translationX = m.dxDp * density * sin(TWO_PI * p)
                translationY = m.dyDp * density * sin(2f * TWO_PI * p)
            }
            ClassicMotion.MorphRotate -> {
                rotationZ = spec.baseRotation
                if (polygon != null) {
                    val spin = (timeSecondsProvider() * speed * 10f) % 360f
                    shape = CollagePolygonShape(polygon, rotationDegrees = spin)
                    clip = true
                }
            }
        }
    }

    val baseMod = Modifier
        .size(spec.width, spec.height)
        .align(spec.alignment)
        .offset(x = spec.offsetX, y = spec.offsetY)
        .then(motionModifier)
        .let { m ->
            if (spec.motion !is ClassicMotion.MorphRotate) m.clip(spec.shape) else m
        }
        .let { m ->
            if (onClick != null) {
                m.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
            } else m
        }
        .let { m ->
            if (spec.backgroundColor != null) m.background(spec.backgroundColor) else m
        }

    Box(modifier = baseMod) {
        tileContent(index)
    }
}

@Composable
private fun ShapedAnimatedCollage(
    layout: CollageLayout,
    spacing: CollageSpacing,
    speed: Float,
    animationsEnabled: Boolean,
    phaseProvider: () -> Float,
    onTileClick: ((Int) -> Unit)?,
    tileContent: @Composable (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val boardSize = minOf(maxWidth, maxHeight)
        val animatedRectsState = remember(layout, speed) {
            layout.animateRects?.let { fn ->
                derivedStateOf { fn(phaseProvider()) }
            }
        }

        Box(modifier = Modifier.size(boardSize)) {
            layout.tiles.forEachIndexed { index, spec ->
                ShapedCollageTile(
                    index = index,
                    spec = spec,
                    boardSize = boardSize,
                    spacingScale = spacing.scaleFactor,
                    speed = speed,
                    animationsEnabled = animationsEnabled,
                    phaseProvider = phaseProvider,
                    animatedRect = { animatedRectsState?.value?.getOrNull(index) },
                    onClick = onTileClick?.let { cb -> { cb(index) } },
                    tileContent = tileContent
                )
            }
        }
    }
}

@Composable
private fun ShapedCollageTile(
    index: Int,
    spec: CollageTileSpec,
    boardSize: Dp,
    spacingScale: Float,
    speed: Float,
    animationsEnabled: Boolean,
    phaseProvider: () -> Float,
    animatedRect: () -> CollageRect?,
    onClick: (() -> Unit)?,
    tileContent: @Composable (Int) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val entrance = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val tapSpin = remember { Animatable(0f) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) {
            entrance.snapTo(1f)
            return@LaunchedEffect
        }
        delay(index * 48L)
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "collagePress"
    )

    val scaledPolygon = remember(spec.shape) {
        if (!spec.shape.isRoundedBox) CollageShapeCatalog.scaledPolygon(spec.shape) else null
    }
    val morph = remember(spec.shape, spec.morphTo) {
        val target = spec.morphTo
        if (spec.motion == CollageTileMotion.MORPH && target != null && !spec.shape.isRoundedBox && !target.isRoundedBox) {
            CollageShapeCatalog.morphBetween(spec.shape, target)
        } else null
    }
    val fallbackShape = remember(spec.shape) { CollageShapeCatalog.toShape(spec.shape) }

    val rect = animatedRect()
    val cx = rect?.cx ?: spec.cx
    val cy = rect?.cy ?: spec.cy
    val w = (rect?.width ?: spec.width) * spacingScale
    val h = (rect?.height ?: spec.height) * spacingScale
    val tileWidthDp = boardSize * w
    val tileHeightDp = boardSize * h
    val offsetXPx = with(density) { (boardSize * (cx - w * 0.5f)).toPx().roundToInt() }
    val offsetYPx = with(density) { (boardSize * (cy - h * 0.5f)).toPx().roundToInt() }
    val tilePhaseOffset = index * 0.17f

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = {
                if (spec.motion == CollageTileMotion.SPIN && speed > 0f) {
                    scope.launch {
                        val target = tapSpin.value + (if (spec.turns >= 0) 120f else -120f)
                        tapSpin.animateTo(
                            targetValue = target,
                            animationSpec = spring(
                                dampingRatio = 0.6f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
                onClick()
            }
        )
    } else Modifier

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetXPx, offsetYPx) }
            .size(tileWidthDp, tileHeightDp)
            .graphicsLayer {
                val e = entrance.value.coerceIn(0f, 1f)
                var scale = (0.6f + 0.4f * e) * pressScale
                alpha = e
                val phase = phaseProvider()

                when (spec.motion) {
                    CollageTileMotion.NONE -> {
                        shape = fallbackShape
                    }
                    CollageTileMotion.SPIN -> {
                        val poly = scaledPolygon
                        if (poly != null) {
                            val angle = (spec.turns * phase * 360f * speed + tilePhaseOffset * 100f + tapSpin.value) % 360f
                            shape = CollagePolygonShape(poly, rotationDegrees = angle)
                        } else {
                            shape = fallbackShape
                        }
                    }
                    CollageTileMotion.SWAY -> {
                        shape = fallbackShape
                        rotationZ = sin((phase * 0.8f + tilePhaseOffset) * TWO_PI) * 6.3f
                    }
                    CollageTileMotion.BREATHE -> {
                        shape = fallbackShape
                        val breatheWave = sin((phase * 0.8f + tilePhaseOffset) * TWO_PI) * 0.5f + 0.5f
                        scale *= (1f - breatheWave * 0.06f)
                    }
                    CollageTileMotion.MORPH -> {
                        val m = morph
                        if (m != null) {
                            val raw = (sin((phase + tilePhaseOffset) * TWO_PI) * 0.75f + 0.5f).coerceIn(0f, 1f)
                            val eased = raw * raw * (3f - 2f * raw)
                            shape = CollageMorphShape(m, eased)
                        } else {
                            shape = fallbackShape
                        }
                    }
                }
                scaleX = scale
                scaleY = scale
                clip = true
            }
            .then(clickMod)
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        tileContent(index)
    }
}

@Composable
fun CollagePatternGlyph(
    pattern: CollagePattern,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val palette = remember(selected, cs.primary, cs.tertiary, cs.secondary, cs.onSurfaceVariant) {
        if (selected) {
            listOf(cs.primary, cs.tertiary, cs.secondary)
        } else {
            listOf(
                cs.onSurfaceVariant.copy(alpha = 0.55f),
                cs.onSurfaceVariant.copy(alpha = 0.38f),
                cs.onSurfaceVariant.copy(alpha = 0.26f)
            )
        }
    }

    Canvas(modifier = modifier) {
        val d = min(size.width, size.height)
        val ox = (size.width - d) * 0.5f
        val oy = (size.height - d) * 0.5f

        if (pattern == CollagePattern.CLASSIC) {
            withTransform({
                translate(left = ox + d * 0.50f, top = oy + d * 0.44f)
                rotate(degrees = -42f)
            }) {
                drawRoundRect(
                    color = palette[0],
                    topLeft = Offset(-d * 0.34f, -d * 0.12f),
                    size = Size(d * 0.68f, d * 0.24f),
                    cornerRadius = CornerRadius(d * 0.12f, d * 0.12f)
                )
            }
            drawCircle(color = palette[1], radius = d * 0.105f, center = Offset(ox + d * 0.20f, oy + d * 0.22f))
            drawCircle(color = palette[2], radius = d * 0.085f, center = Offset(ox + d * 0.80f, oy + d * 0.46f))
            drawCircle(color = palette[1], radius = d * 0.135f, center = Offset(ox + d * 0.72f, oy + d * 0.74f))
            withTransform({
                translate(left = ox + d * 0.28f, top = oy + d * 0.74f)
                rotate(degrees = -18f)
            }) {
                drawRoundRect(
                    color = palette[0],
                    topLeft = Offset(-d * 0.11f, -d * 0.11f),
                    size = Size(d * 0.22f, d * 0.22f),
                    cornerRadius = CornerRadius(d * 0.06f, d * 0.06f)
                )
            }
            val tinyPath = CollageShapeCatalog.buildPath(CollageShape.COOKIE_6, Size(d * 0.14f, d * 0.14f))
            withTransform({
                translate(left = ox + d * 0.52f, top = oy + d * 0.08f)
            }) {
                drawPath(path = tinyPath, color = palette[2])
            }
        } else {
            val layout = CollageLayouts.layoutFor(pattern)
            layout.tiles.forEachIndexed { idx, spec ->
                val tw = spec.width * d * 0.9f
                val th = spec.height * d * 0.9f
                val path = CollageShapeCatalog.buildPath(spec.shape, Size(tw, th))
                withTransform({
                    translate(
                        left = ox + spec.cx * d - tw * 0.5f,
                        top = oy + spec.cy * d - th * 0.5f
                    )
                }) {
                    drawPath(path = path, color = palette[idx % palette.size])
                }
            }
        }
    }
}
