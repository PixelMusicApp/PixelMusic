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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.saurav.pixelmusic.ui.theme.LocalPixelMusicDarkTheme
import com.saurav.pixelmusic.utils.shapes.FluidBlobShape
import com.saurav.pixelmusic.utils.shapes.FluidBlobType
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
        when (pattern) {
            CollagePattern.FLUID_BLOB -> {
                FluidBlobAnimatedCollage(
                    spacing = spacing,
                    speed = speed,
                    phaseProvider = phaseProvider,
                    onTileClick = onTileClick,
                    tileContent = tileContent
                )
            }
            CollagePattern.CLASSIC -> {
                ClassicAnimatedCollage(
                    timeSecondsProvider = { timeSec.floatValue },
                    speed = speed,
                    onTileClick = onTileClick,
                    tileContent = tileContent
                )
            }
            else -> {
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

private data class FluidBlobTileSpec(
    val type: FluidBlobType,
    val widthFrac: Float,
    val heightFrac: Float,
    val offsetXFrac: Float,
    val offsetYFrac: Float,
    val haloScale: Float
)

@Composable
private fun FluidBlobAnimatedCollage(
    spacing: CollageSpacing,
    speed: Float,
    phaseProvider: () -> Float,
    onTileClick: ((Int) -> Unit)?,
    tileContent: @Composable (Int) -> Unit
) {
    val isDark = LocalPixelMusicDarkTheme.current
    val haloColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    } else {
        Color(0xFFE5D4C6).copy(alpha = 0.88f)
    }
    val orbColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.60f)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val totalWidth = maxWidth
        val totalHeight = maxHeight
        val isWide = maxWidth > 600.dp

        val largeHalo = (totalHeight * 0.018f).coerceIn(5.dp, 8.dp)
        val mediumHalo = (totalHeight * 0.015f).coerceIn(4.dp, 7.dp)
        val smallHalo = (totalHeight * 0.013f).coerceIn(4.dp, 6.dp)

        val blobSpecs = remember(isWide) {
            listOf(
                FluidBlobTileSpec(
                    type = FluidBlobType.BLOB_TOP_LEFT,
                    widthFrac = if (isWide) 0.430f else 0.440f,
                    heightFrac = if (isWide) 0.340f else 0.350f,
                    offsetXFrac = if (isWide) 0.020f else 0.015f,
                    offsetYFrac = 0.020f,
                    haloScale = 1f
                ),
                FluidBlobTileSpec(
                    type = FluidBlobType.BLOB_TOP_RIGHT,
                    widthFrac = if (isWide) 0.370f else 0.365f,
                    heightFrac = if (isWide) 0.310f else 0.318f,
                    offsetXFrac = if (isWide) 0.610f else 0.575f,
                    offsetYFrac = if (isWide) 0.010f else 0.020f,
                    haloScale = 0.85f
                ),
                FluidBlobTileSpec(
                    type = FluidBlobType.BLOB_CENTER,
                    widthFrac = if (isWide) 0.370f else 0.365f,
                    heightFrac = if (isWide) 0.320f else 0.318f,
                    offsetXFrac = if (isWide) 0.340f else 0.295f,
                    offsetYFrac = if (isWide) 0.280f else 0.335f,
                    haloScale = 0.85f
                ),
                FluidBlobTileSpec(
                    type = FluidBlobType.BLOB_RIGHT_CIRCLE,
                    widthFrac = if (isWide) 0.220f else 0.215f,
                    heightFrac = if (isWide) 0.200f else 0.192f,
                    offsetXFrac = if (isWide) 0.760f else 0.745f,
                    offsetYFrac = if (isWide) 0.400f else 0.425f,
                    haloScale = 0.7f
                ),
                FluidBlobTileSpec(
                    type = FluidBlobType.BLOB_BOTTOM_LEFT,
                    widthFrac = if (isWide) 0.470f else 0.485f,
                    heightFrac = if (isWide) 0.330f else 0.335f,
                    offsetXFrac = if (isWide) 0.020f else 0.015f,
                    offsetYFrac = if (isWide) 0.620f else 0.615f,
                    haloScale = 1f
                ),
                FluidBlobTileSpec(
                    type = FluidBlobType.COOKIE_BOTTOM_RIGHT,
                    widthFrac = if (isWide) 0.310f else 0.305f,
                    heightFrac = 0.270f,
                    offsetXFrac = if (isWide) 0.560f else 0.635f,
                    offsetYFrac = if (isWide) 0.660f else 0.685f,
                    haloScale = 0.7f
                )
            )
        }

        val scaleFactor = spacing.scaleFactor

        Box(modifier = Modifier.fillMaxSize()) {
            // 3 floating radial accent orbs from the original Fluid Blob collage
            FluidFloatingOrb(
                color = orbColor,
                size = if (isWide) 22.dp else 28.dp,
                offsetX = totalWidth * (if (isWide) 0.92f else 0.90f),
                offsetY = totalHeight * 0.04f
            )
            FluidFloatingOrb(
                color = orbColor,
                size = if (isWide) 20.dp else 26.dp,
                offsetX = totalWidth * (if (isWide) 0.24f else 0.22f),
                offsetY = totalHeight * 0.45f
            )
            FluidFloatingOrb(
                color = orbColor,
                size = if (isWide) 18.dp else 24.dp,
                offsetX = totalWidth * (if (isWide) 0.46f else 0.57f),
                offsetY = totalHeight * (if (isWide) 0.88f else 0.91f)
            )

            blobSpecs.forEachIndexed { index, spec ->
                val shape = remember(spec.type) { FluidBlobShape(spec.type) }
                val haloPad = when {
                    spec.haloScale >= 0.95f -> largeHalo
                    spec.haloScale >= 0.8f -> mediumHalo
                    else -> smallHalo
                }
                val baseW = totalWidth * spec.widthFrac
                val baseH = totalHeight * spec.heightFrac
                val w = baseW * scaleFactor
                val h = baseH * scaleFactor
                val offsetX = totalWidth * spec.offsetXFrac + (baseW - w) * 0.5f
                val offsetY = totalHeight * spec.offsetYFrac + (baseH - h) * 0.5f
                val phaseOffset = index * 0.19f

                Box(
                    modifier = Modifier
                        .offset(x = offsetX, y = offsetY)
                        .size(width = w, height = h)
                        .graphicsLayer {
                            if (speed > 0f) {
                                val phase = phaseProvider()
                                val driftY = sin((phase * 0.75f + phaseOffset) * TWO_PI) * 3.dp.toPx()
                                val breathe = 1f + sin((phase * 0.55f + phaseOffset) * TWO_PI) * 0.018f
                                translationY = driftY
                                scaleX = breathe
                                scaleY = breathe
                            }
                        }
                        .drawWithCache {
                            val cachedPath = shape.getCachedPath(size)
                            onDrawBehind {
                                drawPath(path = cachedPath, color = haloColor)
                            }
                        }
                        .padding(haloPad)
                        .clip(shape)
                        .let { m ->
                            if (onTileClick != null) {
                                m.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onTileClick(index) }
                                )
                            } else m
                        }
                ) {
                    tileContent(index)
                }
            }
        }
    }
}

@Composable
private fun FluidFloatingOrb(
    color: Color,
    size: Dp,
    offsetX: Dp,
    offsetY: Dp
) {
    Box(
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .size(size)
            .drawWithCache {
                val brush = Brush.radialGradient(
                    colors = listOf(color, color.copy(alpha = 0f))
                )
                onDrawBehind {
                    drawCircle(brush = brush)
                }
            }
    )
}

@Composable
private fun ClassicAnimatedCollage(
    timeSecondsProvider: () -> Float,
    speed: Float,
    onTileClick: ((Int) -> Unit)?,
    tileContent: @Composable (Int) -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val board = minOf(maxWidth, maxHeight)
        val tiles = remember(board) {
            listOf(
                ClassicTileSpec(
                    width = board * 0.58f,
                    height = board * 0.33f,
                    alignment = Alignment.TopCenter,
                    baseRotation = -45f,
                    shape = RoundedCornerShape(50),
                    offsetX = 0.dp,
                    offsetY = board * 0.14f,
                    motion = ClassicMotion.Rotate(4f, 1f),
                    backgroundColor = surfaceColor
                ),
                ClassicTileSpec(
                    width = board * 0.18f,
                    height = board * 0.18f,
                    alignment = Alignment.TopStart,
                    baseRotation = 0f,
                    shape = CircleShape,
                    offsetX = board * 0.07f,
                    offsetY = board * 0.06f,
                    motion = ClassicMotion.Drift(3f, 2f, 1f),
                    backgroundColor = surfaceColor
                ),
                ClassicTileSpec(
                    width = board * 0.19f,
                    height = board * 0.19f,
                    alignment = Alignment.CenterEnd,
                    baseRotation = 0f,
                    shape = CircleShape,
                    offsetX = -board * 0.07f,
                    offsetY = -board * 0.06f,
                    motion = ClassicMotion.Drift(-3f, -2f, 0.8f),
                    backgroundColor = surfaceColor
                ),
                ClassicTileSpec(
                    width = board * 0.29f,
                    height = board * 0.29f,
                    alignment = Alignment.BottomStart,
                    baseRotation = -15f,
                    shape = RoundedCornerShape(22.dp),
                    offsetX = board * 0.09f,
                    offsetY = -board * 0.08f,
                    motion = ClassicMotion.Rotate(-3.5f, 1.25f)
                ),
                ClassicTileSpec(
                    width = board * 0.32f,
                    height = board * 0.32f,
                    alignment = Alignment.BottomEnd,
                    baseRotation = 0f,
                    shape = CollageShapeCatalog.toShape(CollageShape.COOKIE_6),
                    offsetX = -board * 0.12f,
                    offsetY = -board * 0.08f,
                    motion = ClassicMotion.MorphRotate
                )
            )
        }

        Box(modifier = Modifier.size(board)) {
            tiles.forEachIndexed { idx, spec ->
                ClassicTile(
                    index = idx,
                    spec = spec,
                    timeSecondsProvider = timeSecondsProvider,
                    speed = speed,
                    onClick = onTileClick?.let { cb -> { cb(idx) } },
                    tileContent = tileContent
                )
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
                            val angle = (spec.turns * phase * 360f + tilePhaseOffset * 100f + tapSpin.value) % 360f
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

        if (pattern == CollagePattern.FLUID_BLOB) {
            val glyphBlobs = listOf(
                Triple(FluidBlobType.BLOB_TOP_LEFT, Offset(0.02f, 0.03f), Size(0.44f, 0.35f)),
                Triple(FluidBlobType.BLOB_TOP_RIGHT, Offset(0.56f, 0.03f), Size(0.37f, 0.32f)),
                Triple(FluidBlobType.BLOB_CENTER, Offset(0.29f, 0.34f), Size(0.37f, 0.32f)),
                Triple(FluidBlobType.BLOB_RIGHT_CIRCLE, Offset(0.74f, 0.43f), Size(0.22f, 0.20f)),
                Triple(FluidBlobType.BLOB_BOTTOM_LEFT, Offset(0.02f, 0.62f), Size(0.48f, 0.34f)),
                Triple(FluidBlobType.COOKIE_BOTTOM_RIGHT, Offset(0.62f, 0.68f), Size(0.31f, 0.27f))
            )
            glyphBlobs.forEachIndexed { idx, (blobType, pos, sz) ->
                val path = FluidBlobShape(blobType).getCachedPath(Size(sz.width * d, sz.height * d))
                withTransform({
                    translate(left = ox + pos.x * d, top = oy + pos.y * d)
                }) {
                    drawPath(path = path, color = palette[idx % palette.size])
                }
            }
        } else if (pattern == CollagePattern.CLASSIC) {
            // Diagonal hero capsule (pivot at Offset.Zero after translating to its center)
            withTransform({
                translate(left = ox + d * 0.49f, top = oy + d * 0.34f)
                rotate(degrees = -38f, pivot = Offset.Zero)
            }) {
                drawRoundRect(
                    color = palette[0],
                    topLeft = Offset(-d * 0.28f, -d * 0.15f),
                    size = Size(d * 0.56f, d * 0.30f),
                    cornerRadius = CornerRadius(d * 0.15f, d * 0.15f)
                )
            }
            // Top-left circle
            drawCircle(color = palette[1], radius = d * 0.105f, center = Offset(ox + d * 0.17f, oy + d * 0.20f))
            // Mid-right circle
            drawCircle(color = palette[2], radius = d * 0.10f, center = Offset(ox + d * 0.84f, oy + d * 0.42f))
            // Bottom-left tilted rounded square
            withTransform({
                translate(left = ox + d * 0.25f, top = oy + d * 0.77f)
                rotate(degrees = -14f, pivot = Offset.Zero)
            }) {
                drawRoundRect(
                    color = palette[1],
                    topLeft = Offset(-d * 0.15f, -d * 0.13f),
                    size = Size(d * 0.30f, d * 0.26f),
                    cornerRadius = CornerRadius(d * 0.06f, d * 0.06f)
                )
            }
            // Bottom-right scalloped cookie
            val cookieSize = d * 0.32f
            val cookiePath = CollageShapeCatalog.buildPath(CollageShape.COOKIE_6, Size(cookieSize, cookieSize))
            withTransform({
                translate(
                    left = ox + d * 0.73f - cookieSize * 0.5f,
                    top = oy + d * 0.75f - cookieSize * 0.5f
                )
            }) {
                drawPath(path = cookiePath, color = palette[2])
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
