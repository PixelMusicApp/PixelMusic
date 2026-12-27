package com.saurav.pixelmusic.presentation.components.collage

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class CollageShape(
    val cornerPercentages: IntArray? = null,
    val isRotatable: Boolean = false
) {
    COOKIE_4(isRotatable = true),
    COOKIE_6(isRotatable = true),
    COOKIE_7(isRotatable = true),
    COOKIE_9(isRotatable = true),
    COOKIE_12(isRotatable = true),
    SUNNY(isRotatable = true),
    VERY_SUNNY(isRotatable = true),
    FLOWER(isRotatable = true),
    SOFT_BURST(isRotatable = true),
    CLOVER_4(isRotatable = true),
    CLOVER_8(isRotatable = true),
    CIRCLE(isRotatable = false),
    SQUIRCLE(isRotatable = false),
    HEART(isRotatable = false),
    PUFFY(isRotatable = false),
    DIAMOND(isRotatable = false),
    CELL_SQUIRCLE(cornerPercentages = intArrayOf(28, 28, 28, 28)),
    CELL_STADIUM(cornerPercentages = intArrayOf(50, 50, 50, 50)),
    CELL_LEAF_A(cornerPercentages = intArrayOf(50, 12, 50, 12)),
    CELL_LEAF_B(cornerPercentages = intArrayOf(12, 50, 12, 50)),
    CELL_ARCH_UP(cornerPercentages = intArrayOf(50, 50, 14, 14)),
    CELL_ARCH_DOWN(cornerPercentages = intArrayOf(14, 14, 50, 50));

    val isRoundedBox: Boolean get() = cornerPercentages != null
}

class ScaledCollagePolygon(
    polygon: RoundedPolygon,
    val isRotatable: Boolean
) {
    val basePath: Path = Path().apply { appendCubics(polygon.cubics) }
    val centerX: Float
    val centerY: Float
    val maxRadius: Float
    val minX: Float
    val minY: Float
    val width: Float
    val height: Float

    init {
        // Sample every cubic curve accurately so we get true tight bounds AND the exact
        // circumscribed radius from the polygon center. This prevents rotatable polygons
        // (e.g. Cookie4, Clover4, Flower, Sunny) from clipping against their square box
        // when lobes rotate from diagonals onto the X/Y axes.
        var loX = Float.POSITIVE_INFINITY
        var loY = Float.POSITIVE_INFINITY
        var hiX = Float.NEGATIVE_INFINITY
        var hiY = Float.NEGATIVE_INFINITY
        val steps = 24
        for (c in polygon.cubics) {
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val u = 1f - t
                val uu = u * u
                val tt = t * t
                val uuu = uu * u
                val ttt = tt * t
                val px = uuu * c.anchor0X +
                    3f * uu * t * c.control0X +
                    3f * u * tt * c.control1X +
                    ttt * c.anchor1X
                val py = uuu * c.anchor0Y +
                    3f * uu * t * c.control0Y +
                    3f * u * tt * c.control1Y +
                    ttt * c.anchor1Y
                if (px < loX) loX = px
                if (py < loY) loY = py
                if (px > hiX) hiX = px
                if (py > hiY) hiY = py
            }
        }
        if (!loX.isFinite() || !loY.isFinite() || !hiX.isFinite() || !hiY.isFinite()) {
            val bounds = FloatArray(4)
            polygon.calculateBounds(bounds, approximate = false)
            loX = bounds[0]
            loY = bounds[1]
            hiX = bounds[2]
            hiY = bounds[3]
        }
        minX = loX
        minY = loY
        width = (hiX - loX).coerceAtLeast(1e-4f)
        height = (hiY - loY).coerceAtLeast(1e-4f)
        centerX = (loX + hiX) * 0.5f
        centerY = (loY + hiY) * 0.5f

        var rMax = max(width, height) * 0.5f
        for (c in polygon.cubics) {
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val u = 1f - t
                val uu = u * u
                val tt = t * t
                val uuu = uu * u
                val ttt = tt * t
                val px = uuu * c.anchor0X +
                    3f * uu * t * c.control0X +
                    3f * u * tt * c.control1X +
                    ttt * c.anchor1X
                val py = uuu * c.anchor0Y +
                    3f * uu * t * c.control0Y +
                    3f * u * tt * c.control1Y +
                    ttt * c.anchor1Y
                val dist = hypot(px - centerX, py - centerY)
                if (dist > rMax) rMax = dist
            }
        }
        maxRadius = rMax.coerceAtLeast(1e-4f)
    }

    fun buildPath(size: Size, rotationDegrees: Float = 0f, destination: Path = Path()): Path {
        destination.reset()
        destination.addPath(basePath)
        val matrix = Matrix()
        val inset = 0.992f
        if (isRotatable) {
            val scale = (min(size.width, size.height) * 0.5f * inset) / maxRadius
            matrix.translate(size.width * 0.5f, size.height * 0.5f)
            if (rotationDegrees != 0f) {
                matrix.rotateZ(rotationDegrees)
            }
            matrix.scale(scale, scale)
            matrix.translate(-centerX, -centerY)
        } else {
            val scale = min(size.width / width, size.height / height) * inset
            matrix.translate(size.width * 0.5f, size.height * 0.5f)
            matrix.scale(scale, scale)
            matrix.translate(-centerX, -centerY)
        }
        destination.transform(matrix)
        return destination
    }
}

private fun Path.appendCubics(cubics: List<Cubic>) {
    if (cubics.isEmpty()) return
    val first = cubics.first()
    moveTo(first.anchor0X, first.anchor0Y)
    for (i in cubics.indices) {
        val c = cubics[i]
        cubicTo(
            c.control0X, c.control0Y,
            c.control1X, c.control1Y,
            c.anchor1X, c.anchor1Y
        )
    }
    close()
}

private fun Morph.buildPath(
    progress: Float,
    size: Size,
    destination: Path = Path()
): Path {
    destination.reset()
    val cubics = asCubics(progress)
    destination.appendCubics(cubics)
    val bounds = destination.getBounds()
    val bw = bounds.width.coerceAtLeast(1e-4f)
    val bh = bounds.height.coerceAtLeast(1e-4f)
    val scale = min(size.width / bw, size.height / bh) * 0.992f
    val matrix = Matrix()
    matrix.translate(
        size.width * 0.5f - bounds.center.x * scale,
        size.height * 0.5f - bounds.center.y * scale
    )
    matrix.scale(scale, scale)
    destination.transform(matrix)
    return destination
}

class CollagePolygonShape(
    private val polygon: ScaledCollagePolygon,
    private val rotationDegrees: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = Outline.Generic(polygon.buildPath(size, rotationDegrees))
}

class CollageMorphShape(
    private val morph: Morph,
    private val progress: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = Outline.Generic(morph.buildPath(progress, size))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object CollageShapeCatalog {
    private val polygonCache: Map<CollageShape, ScaledCollagePolygon> by lazy {
        CollageShape.entries
            .filter { !it.isRoundedBox }
            .associateWith { shape ->
                ScaledCollagePolygon(rawPolygon(shape), isRotatable = shape.isRotatable)
            }
    }

    private val rawPolygonCache: Map<CollageShape, RoundedPolygon> by lazy {
        CollageShape.entries
            .filter { !it.isRoundedBox }
            .associateWith { rawPolygon(it).normalized() }
    }

    private val morphCache = HashMap<Pair<CollageShape, CollageShape>, Morph>()

    private fun rawPolygon(shape: CollageShape): RoundedPolygon = when (shape) {
        CollageShape.COOKIE_4 -> MaterialShapes.Cookie4Sided
        CollageShape.COOKIE_6 -> MaterialShapes.Cookie6Sided
        CollageShape.COOKIE_7 -> MaterialShapes.Cookie7Sided
        CollageShape.COOKIE_9 -> MaterialShapes.Cookie9Sided
        CollageShape.COOKIE_12 -> MaterialShapes.Cookie12Sided
        CollageShape.SUNNY -> MaterialShapes.Sunny
        CollageShape.VERY_SUNNY -> MaterialShapes.VerySunny
        CollageShape.FLOWER -> MaterialShapes.Flower
        CollageShape.SOFT_BURST -> MaterialShapes.SoftBurst
        CollageShape.CLOVER_4 -> MaterialShapes.Clover4Leaf
        CollageShape.CLOVER_8 -> MaterialShapes.Clover8Leaf
        CollageShape.CIRCLE -> MaterialShapes.Circle
        CollageShape.SQUIRCLE -> RoundedPolygon.rectangle(
            width = 2f,
            height = 2f,
            rounding = CornerRounding(radius = 0.62f, smoothing = 1f)
        )
        CollageShape.HEART -> MaterialShapes.Heart
        CollageShape.PUFFY -> MaterialShapes.Puffy
        CollageShape.DIAMOND -> MaterialShapes.Diamond
        else -> error("$shape is a rounded box, not a polygon")
    }

    fun scaledPolygon(shape: CollageShape): ScaledCollagePolygon =
        requireNotNull(polygonCache[shape]) { "$shape is not a polygon shape" }

    fun morphBetween(from: CollageShape, to: CollageShape): Morph = synchronized(morphCache) {
        morphCache.getOrPut(from to to) {
            val start = requireNotNull(rawPolygonCache[from]) { "$from is not a polygon shape" }
            val end = requireNotNull(rawPolygonCache[to]) { "$to is not a polygon shape" }
            Morph(start, end)
        }
    }

    fun toShape(shape: CollageShape): Shape {
        val corners = shape.cornerPercentages ?: return CollagePolygonShape(scaledPolygon(shape))
        return RoundedCornerShape(
            topStartPercent = corners[0],
            topEndPercent = corners[1],
            bottomEndPercent = corners[2],
            bottomStartPercent = corners[3]
        )
    }

    fun buildPath(shape: CollageShape, size: Size): Path {
        val corners = shape.cornerPercentages
        if (corners == null) {
            return scaledPolygon(shape).buildPath(size, 0f)
        }
        val minDim = min(size.width, size.height)
        return Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    topLeftCornerRadius = CornerRadius(minDim * corners[0] / 100f),
                    topRightCornerRadius = CornerRadius(minDim * corners[1] / 100f),
                    bottomRightCornerRadius = CornerRadius(minDim * corners[2] / 100f),
                    bottomLeftCornerRadius = CornerRadius(minDim * corners[3] / 100f)
                )
            )
        }
    }
}
