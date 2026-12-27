package com.saurav.pixelmusic.presentation.components.collage

import com.saurav.pixelmusic.data.preferences.CollagePattern
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CollageTileMotion {
    NONE,
    SPIN,
    SWAY,
    BREATHE,
    MORPH
}

data class CollageTileSpec(
    val shape: CollageShape,
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float = width,
    val turns: Int = 1,
    val motion: CollageTileMotion = if (shape.isRotatable) CollageTileMotion.SPIN else CollageTileMotion.NONE,
    val morphTo: CollageShape? = null
)

data class CollageRect(
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float
)

data class CollageLayout(
    val tiles: List<CollageTileSpec>,
    val animateRects: ((phase: Float) -> List<CollageRect>)? = null
)

private data class FluxCell(
    val colStart: Int,
    val colEnd: Int,
    val rowStart: Int,
    val rowEnd: Int
)

private const val TWO_PI = (2.0 * PI).toFloat()
private const val FLUX_MARGIN = 0.01f
private const val FLUX_GAP = 0.035f

object CollageLayouts {

    private fun tile(
        shape: CollageShape,
        cx: Float,
        cy: Float,
        width: Float,
        height: Float = width,
        turns: Int = 1,
        motion: CollageTileMotion = if (shape.isRotatable) CollageTileMotion.SPIN else CollageTileMotion.NONE,
        morphTo: CollageShape? = null
    ) = CollageTileSpec(shape, cx, cy, width, height, turns, motion, morphTo)

    private val cookieGarden = CollageLayout(
        tiles = listOf(
            tile(CollageShape.COOKIE_9, 0.34f, 0.36f, 0.54f),
            tile(CollageShape.COOKIE_6, 0.80f, 0.20f, 0.30f, turns = 0),
            tile(CollageShape.COOKIE_12, 0.83f, 0.56f, 0.26f),
            tile(CollageShape.COOKIE_7, 0.17f, 0.81f, 0.30f, turns = 0),
            tile(CollageShape.COOKIE_4, 0.52f, 0.80f, 0.32f),
            tile(CollageShape.SUNNY, 0.88f, 0.86f, 0.20f, turns = 0)
        )
    )

    private val orbit = run {
        val center = tile(CollageShape.VERY_SUNNY, 0.50f, 0.50f, 0.32f, turns = 1)
        val ringSpecs = listOf(
            tile(CollageShape.SQUIRCLE, 0f, 0f, 0.22f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.COOKIE_7, 0f, 0f, 0.24f, turns = -1),
            tile(CollageShape.HEART, 0f, 0f, 0.22f, turns = 0, motion = CollageTileMotion.BREATHE),
            tile(CollageShape.COOKIE_12, 0f, 0f, 0.24f, turns = 1),
            tile(CollageShape.PUFFY, 0f, 0f, 0.22f, turns = 0, motion = CollageTileMotion.SWAY)
        ).mapIndexed { index, spec ->
            val radians = (index * 72.0 - 90.0) * PI / 180.0
            spec.copy(
                cx = 0.5f + cos(radians).toFloat() * 0.37f,
                cy = 0.5f + sin(radians).toFloat() * 0.37f
            )
        }
        CollageLayout(tiles = listOf(center) + ringSpecs)
    }

    private val pyramid = CollageLayout(
        tiles = listOf(
            tile(CollageShape.SQUIRCLE, 0.15f, 0.14f, 0.20f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.COOKIE_6, 0.50f, 0.14f, 0.24f, turns = 1, motion = CollageTileMotion.MORPH, morphTo = CollageShape.SQUIRCLE),
            tile(CollageShape.PUFFY, 0.85f, 0.14f, 0.20f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.FLOWER, 0.28f, 0.47f, 0.34f, turns = -1),
            tile(CollageShape.SUNNY, 0.72f, 0.47f, 0.34f, turns = 1),
            tile(CollageShape.COOKIE_12, 0.50f, 0.80f, 0.36f, turns = 0)
        )
    )

    private val playground = CollageLayout(
        tiles = listOf(
            tile(CollageShape.SQUIRCLE, 0.20f, 0.22f, 0.36f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.COOKIE_9, 0.70f, 0.24f, 0.44f, turns = 1),
            tile(CollageShape.CELL_STADIUM, 0.30f, 0.61f, 0.56f, 0.22f, turns = 0, motion = CollageTileMotion.NONE),
            tile(CollageShape.FLOWER, 0.80f, 0.66f, 0.28f, turns = -1),
            tile(CollageShape.HEART, 0.14f, 0.88f, 0.20f, turns = 0, motion = CollageTileMotion.BREATHE),
            tile(CollageShape.COOKIE_12, 0.50f, 0.87f, 0.22f, turns = 1, motion = CollageTileMotion.MORPH, morphTo = CollageShape.SQUIRCLE)
        )
    )

    private val cascade = CollageLayout(
        tiles = listOf(
            tile(CollageShape.COOKIE_7, 0.24f, 0.24f, 0.44f, turns = 1),
            tile(CollageShape.COOKIE_12, 0.66f, 0.17f, 0.28f, turns = 0),
            tile(CollageShape.SUNNY, 0.82f, 0.48f, 0.30f, turns = 1),
            tile(CollageShape.HEART, 0.50f, 0.58f, 0.24f, turns = 0, motion = CollageTileMotion.BREATHE),
            tile(CollageShape.SQUIRCLE, 0.18f, 0.68f, 0.24f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.FLOWER, 0.74f, 0.84f, 0.30f, turns = 0)
        )
    )

    private val gallery = CollageLayout(
        tiles = listOf(
            tile(CollageShape.SQUIRCLE, 0.25f, 0.25f, 0.46f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.CELL_STADIUM, 0.76f, 0.12f, 0.44f, 0.20f, turns = 0, motion = CollageTileMotion.NONE),
            tile(CollageShape.PUFFY, 0.65f, 0.38f, 0.18f, turns = 0, motion = CollageTileMotion.BREATHE),
            tile(CollageShape.COOKIE_9, 0.88f, 0.40f, 0.18f, turns = 1),
            tile(CollageShape.HEART, 0.19f, 0.74f, 0.34f, turns = 0, motion = CollageTileMotion.BREATHE),
            tile(CollageShape.CELL_ARCH_UP, 0.70f, 0.75f, 0.46f, 0.36f, turns = 0, motion = CollageTileMotion.NONE)
        )
    )

    private val confetti = CollageLayout(
        tiles = listOf(
            tile(CollageShape.CLOVER_8, 0.20f, 0.20f, 0.30f, turns = 1),
            tile(CollageShape.DIAMOND, 0.62f, 0.14f, 0.22f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.COOKIE_6, 0.88f, 0.34f, 0.22f, turns = 0),
            tile(CollageShape.SQUIRCLE, 0.50f, 0.50f, 0.28f, turns = 0, motion = CollageTileMotion.SWAY),
            tile(CollageShape.HEART, 0.17f, 0.74f, 0.26f, turns = 0, motion = CollageTileMotion.BREATHE),
            tile(CollageShape.SOFT_BURST, 0.78f, 0.82f, 0.32f, turns = 1)
        )
    )

    private val shapeshift = CollageLayout(
        tiles = listOf(
            tile(CollageShape.COOKIE_9, 0.27f, 0.27f, 0.50f, turns = 0, motion = CollageTileMotion.MORPH, morphTo = CollageShape.SQUIRCLE),
            tile(CollageShape.FLOWER, 0.775f, 0.225f, 0.41f, turns = 0, motion = CollageTileMotion.MORPH, morphTo = CollageShape.CIRCLE),
            tile(CollageShape.CLOVER_4, 0.66f, 0.57f, 0.18f, turns = 0, motion = CollageTileMotion.MORPH, morphTo = CollageShape.SQUIRCLE),
            tile(CollageShape.SUNNY, 0.89f, 0.57f, 0.18f, turns = 0, motion = CollageTileMotion.MORPH, morphTo = CollageShape.CIRCLE),
            tile(CollageShape.PUFFY, 0.18f, 0.73f, 0.32f, turns = 0, motion = CollageTileMotion.MORPH, morphTo = CollageShape.COOKIE_7),
            tile(CollageShape.HEART, 0.515f, 0.855f, 0.25f, turns = 0, motion = CollageTileMotion.MORPH, morphTo = CollageShape.PUFFY)
        )
    )

    private val fluxCells = listOf(
        FluxCell(0, 1, 0, 1),
        FluxCell(2, 2, 0, 0),
        FluxCell(2, 2, 1, 1),
        FluxCell(0, 0, 2, 2),
        FluxCell(1, 1, 2, 2),
        FluxCell(2, 2, 2, 2)
    )
    private val fluxColA = floatArrayOf(1.0f, 1.0f, 0.7f)
    private val fluxColB = floatArrayOf(0.7f, 0.7f, 1.2f)
    private val fluxRowA = floatArrayOf(1.0f, 1.0f, 0.7f)
    private val fluxRowB = floatArrayOf(0.7f, 0.7f, 1.2f)
    private val fluxShapes = listOf(
        CollageShape.CELL_SQUIRCLE,
        CollageShape.CELL_ARCH_DOWN,
        CollageShape.CELL_LEAF_A,
        CollageShape.CELL_LEAF_B,
        CollageShape.CELL_STADIUM,
        CollageShape.CELL_ARCH_UP
    )

    private val flux = run {
        val initial = fluxRects(0f)
        val specs = fluxShapes.mapIndexed { i, shape ->
            val r = initial[i]
            CollageTileSpec(
                shape = shape,
                cx = r.cx,
                cy = r.cy,
                width = r.width,
                height = r.height,
                turns = 1,
                motion = CollageTileMotion.NONE
            )
        }
        CollageLayout(tiles = specs, animateRects = ::fluxRects)
    }

    private val seesawShapes = listOf(
        CollageShape.CELL_LEAF_A,
        CollageShape.CELL_STADIUM,
        CollageShape.CELL_STADIUM,
        CollageShape.CELL_LEAF_B,
        CollageShape.CELL_ARCH_UP,
        CollageShape.CELL_SQUIRCLE
    )

    private val seesaw = run {
        val initial = seesawRects(0f)
        val specs = seesawShapes.mapIndexed { i, shape ->
            val r = initial[i]
            CollageTileSpec(
                shape = shape,
                cx = r.cx,
                cy = r.cy,
                width = r.width,
                height = r.height,
                turns = 1,
                motion = CollageTileMotion.NONE
            )
        }
        CollageLayout(tiles = specs, animateRects = ::seesawRects)
    }

    private fun distributeTrack(t: Float, a: FloatArray, b: FloatArray): Pair<FloatArray, FloatArray> {
        val weights = FloatArray(a.size) { i -> a[i] + (b[i] - a[i]) * t }
        val totalWeight = weights.sum()
        val usable = (1f - 2f * FLUX_MARGIN) - (a.size - 1) * FLUX_GAP
        val sizes = FloatArray(a.size) { i -> (weights[i] / totalWeight) * usable }
        val starts = FloatArray(a.size)
        var cursor = FLUX_MARGIN
        for (i in a.indices) {
            starts[i] = cursor
            cursor += sizes[i] + FLUX_GAP
        }
        return starts to sizes
    }

    private fun fluxRects(phase: Float): List<CollageRect> {
        val tx = 0.5f - cos(phase * TWO_PI) * 0.5f
        val ty = 0.5f - cos((phase - 0.25f) * TWO_PI) * 0.5f
        val (colStarts, colSizes) = distributeTrack(tx, fluxColA, fluxColB)
        val (rowStarts, rowSizes) = distributeTrack(ty, fluxRowA, fluxRowB)
        return fluxCells.map { cell ->
            val left = colStarts[cell.colStart]
            val right = colStarts[cell.colEnd] + colSizes[cell.colEnd]
            val top = rowStarts[cell.rowStart]
            val bottom = rowStarts[cell.rowEnd] + rowSizes[cell.rowEnd]
            CollageRect(
                cx = (left + right) * 0.5f,
                cy = (top + bottom) * 0.5f,
                width = right - left,
                height = bottom - top
            )
        }
    }

    private fun seesawRects(phase: Float): List<CollageRect> {
        val result = ArrayList<CollageRect>(6)
        val usableH = 1f - 2f * FLUX_MARGIN - FLUX_GAP
        val colW = (1f - 2f * FLUX_MARGIN - 2f * FLUX_GAP) / 3f
        for (col in 0 until 3) {
            val wave = sin(((col / 3f) + phase) * TWO_PI)
            val fraction = 0.2f + (wave * 0.5f + 0.5f) * 0.3f
            val topH = fraction * usableH
            val botH = usableH - topH
            val cx = FLUX_MARGIN + col * (colW + FLUX_GAP) + colW * 0.5f
            result.add(CollageRect(cx = cx, cy = FLUX_MARGIN + topH * 0.5f, width = colW, height = topH))
            result.add(CollageRect(cx = cx, cy = FLUX_MARGIN + topH + FLUX_GAP + botH * 0.5f, width = colW, height = botH))
        }
        return result
    }

    fun layoutFor(pattern: CollagePattern): CollageLayout = when (pattern) {
        CollagePattern.FLUID_BLOB -> CollageLayout(emptyList())
        CollagePattern.CLASSIC -> CollageLayout(emptyList())
        CollagePattern.COOKIE_GARDEN -> cookieGarden
        CollagePattern.ORBIT -> orbit
        CollagePattern.PYRAMID -> pyramid
        CollagePattern.PLAYGROUND -> playground
        CollagePattern.CASCADE -> cascade
        CollagePattern.GALLERY -> gallery
        CollagePattern.CONFETTI -> confetti
        CollagePattern.SHAPESHIFT -> shapeshift
        CollagePattern.FLUX -> flux
        CollagePattern.SEESAW -> seesaw
    }
}
