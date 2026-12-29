package com.saurav.pixelmusic.ui.glancewidget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle

/** Layouts that render floating expressive shapes without an outer rectangular card. */
val floatingWidgetLayouts = setOf(
    "FLOATING_DISC",
    "COOKIE_ART",
    "GRID_2X2",
    "DIAGONAL_SPLIT",
    "PILL_COOKIES",
    "VINYL_WHEEL"
)

/** Ready-made widget layouts that size proportionally across every launcher grid. */
val expressiveLibraryLayouts = setOf(
    "FLOATING_DISC",
    "COOKIE_ART",
    "GRID_2X2",
    "DIAGONAL_SPLIT",
    "FULL_ART_SCRIM",
    "WAVY_MINI",
    "PILL_COOKIES",
    "COMPACT_DISC",
    "VINYL_WHEEL",
    "PILL_BAR",
    "PROGRESS_PILL",
    "COOKIE_BAR",
    "EXPRESSIVE_OVAL",
    "MEDIA_WAVY",
    "SPLIT_STADIUM",
    "M3_PLAYER_CARD",
    "LYRICS_BLOBS"
)

fun formatWidgetTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

private fun blendRgb(color: Int, alpha: Int): Int {
    return (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
}

/**
 * Converts a Material 3 Expressive [MaterialShapes] polygon into an Android [Path]
 * scaled tightly to [sizePx] x [sizePx] for crisp Glance & Compose rendering.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun materialExpressivePath(shapeName: String, sizePx: Int): Path {
    val polygon: RoundedPolygon = when (shapeName) {
        "COOKIE_4", "COOKIE4" -> MaterialShapes.Cookie4Sided
        "COOKIE_6" -> MaterialShapes.Cookie6Sided
        "COOKIE_7" -> MaterialShapes.Cookie7Sided
        "COOKIE", "COOKIE_9" -> MaterialShapes.Cookie9Sided
        "COOKIE_12" -> MaterialShapes.Cookie12Sided
        "SUNNY" -> MaterialShapes.Sunny
        "VERY_SUNNY" -> MaterialShapes.VerySunny
        "FLOWER" -> MaterialShapes.Flower
        "SOFT_BURST", "BURST" -> MaterialShapes.SoftBurst
        "CLOVER", "CLOVER_4" -> MaterialShapes.Clover4Leaf
        "CLOVER_8" -> MaterialShapes.Clover8Leaf
        "HEART" -> MaterialShapes.Heart
        "PUFFY" -> MaterialShapes.Puffy
        "DIAMOND" -> MaterialShapes.Diamond
        "CIRCLE" -> MaterialShapes.Circle
        "SQUIRCLE" -> RoundedPolygon.rectangle(
            width = 1f,
            height = 1f,
            rounding = CornerRounding(radius = 0.34f, smoothing = 0.6f)
        )
        "ROUNDED" -> RoundedPolygon.rectangle(
            width = 1f,
            height = 1f,
            rounding = CornerRounding(radius = 0.24f, smoothing = 0.5f)
        )
        else -> MaterialShapes.Cookie9Sided
    }
    val bounds = FloatArray(4)
    polygon.calculateBounds(bounds, approximate = false)
    val minX = bounds[0]
    val minY = bounds[1]
    val bw = (bounds[2] - minX).coerceAtLeast(1e-4f)
    val bh = (bounds[3] - minY).coerceAtLeast(1e-4f)
    val pad = sizePx * 0.02f
    val scale = (sizePx - pad * 2f) / maxOf(bw, bh)
    val ox = (sizePx - bw * scale) * 0.5f - minX * scale
    val oy = (sizePx - bh * scale) * 0.5f - minY * scale
    val path = Path()
    polygon.cubics.forEachIndexed { idx, c ->
        if (idx == 0) {
            path.moveTo(c.anchor0X * scale + ox, c.anchor0Y * scale + oy)
        }
        path.cubicTo(
            c.control0X * scale + ox,
            c.control0Y * scale + oy,
            c.control1X * scale + ox,
            c.control1Y * scale + oy,
            c.anchor1X * scale + ox,
            c.anchor1Y * scale + oy
        )
    }
    path.close()
    return path
}

/**
 * Draws a thick Material You Expressive linear progress bar:
 * bold rounded active capsule + clean M3 segmented gap + thick remaining track + end stop dot.
 */
fun renderLinearProgressBitmap(
    widthPx: Int,
    heightPx: Int,
    progress: Float,
    activeColor: Int,
    trackColor: Int
): Bitmap {
    val w = widthPx.coerceAtLeast(48)
    val h = heightPx.coerceAtLeast(12)
    val p = progress.coerceIn(0f, 1f)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)

    val barH = (h * 0.84f).coerceIn(8f, h.toFloat())
    val top = (h - barH) / 2f
    val bottom = top + barH
    val r = barH / 2f
    val gap = (barH * 0.45f).coerceIn(4f, 10f)

    val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = activeColor
        style = Paint.Style.FILL
    }
    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = blendRgb(trackColor, 95)
        style = Paint.Style.FILL
    }

    val fillW = (w * p).coerceAtLeast(if (p > 0.01f) barH else 0f).coerceAtMost(w.toFloat())
    if (fillW > 0f) {
        c.drawRoundRect(RectF(0f, top, fillW, bottom), r, r, activePaint)
    }

    val trackStart = if (fillW > 0f) (fillW + gap).coerceAtMost(w.toFloat()) else 0f
    if (w - trackStart >= barH * 0.6f) {
        c.drawRoundRect(RectF(trackStart, top, w.toFloat(), bottom), r, r, trackPaint)
        // Subtle Material 3 Expressive end-stop indicator dot
        val dotR = (barH * 0.24f).coerceAtLeast(2f)
        c.drawCircle(w - r, h / 2f, dotR, activePaint)
    }
    return out
}

/** Draws a capsule pill background split cleanly left-to-right at the current track progress. */
fun renderProgressPillBgBitmap(
    widthPx: Int,
    heightPx: Int,
    progress: Float,
    filledColor: Int,
    trackColor: Int
): Bitmap {
    val w = widthPx.coerceAtLeast(32)
    val h = heightPx.coerceAtLeast(24)
    val p = progress.coerceIn(0f, 1f)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)

    val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val radius = h / 2f
    val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
    c.clipPath(clipPath)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    paint.color = trackColor
    c.drawRect(rect, paint)

    val splitX = (w * p).coerceAtLeast(0f)
    if (splitX > 0f) {
        paint.color = filledColor
        c.drawRect(0f, 0f, splitX, h.toFloat(), paint)
    }
    return out
}

/** Draws full-bleed center-cropped rounded album art with a crisp readability scrim. */
fun renderFullArtScrimBitmap(
    art: Bitmap?,
    widthPx: Int,
    heightPx: Int,
    cornerRadiusPx: Float,
    scrimColor: Int
): Bitmap {
    val w = widthPx.coerceAtLeast(48)
    val h = heightPx.coerceAtLeast(48)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val r = cornerRadiusPx.coerceIn(0f, minOf(w, h) / 2f)

    val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
    c.clipPath(clip)

    if (art != null && !art.isRecycled) {
        val scale = maxOf(w.toFloat() / art.width.toFloat(), h.toFloat() / art.height.toFloat())
        val dx = (w - art.width * scale) * 0.5f
        val dy = (h - art.height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
        }
        c.drawRect(rect, paint)
    } else {
        val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                scrimColor,
                0xFF1D1B20.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(rect, fallbackPaint)
    }

    val baseDark = 0xFF121016.toInt()
    val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                blendRgb(scrimColor, 110),
                blendRgb(baseDark, 155),
                blendRgb(baseDark, 225)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    c.drawRect(rect, scrimPaint)
    return out
}

/** Draws center-cropped album art clipped to a full stadium / pill shape. */
fun renderStadiumArtBitmap(
    art: Bitmap?,
    widthPx: Int,
    heightPx: Int,
    fallbackColor: Int
): Bitmap {
    val w = widthPx.coerceAtLeast(32)
    val h = heightPx.coerceAtLeast(32)
    val r = minOf(w, h) / 2f
    if (art != null && !art.isRecycled) {
        return centerCropAndRoundBitmap(art, w, h, r)
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fallbackColor
        style = Paint.Style.FILL
    }
    c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
    return out
}

/** Draws a circular Vinyl Ring widget base: outer tonal disc + thick M3 progress ring + circular album art. */
fun renderCircularProgressArtBitmap(
    art: Bitmap?,
    sizePx: Int,
    progress: Float,
    ringBgColor: Int,
    accentColor: Int,
    trackColor: Int
): Bitmap {
    val s = sizePx.coerceAtLeast(96)
    val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val cx = s / 2f
    val cy = s / 2f

    // Outer tactile disc
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ringBgColor
        style = Paint.Style.FILL
    }
    c.drawCircle(cx, cy, s * 0.49f, bgPaint)

    // Thick Material You progress ring around center art
    val ringRadius = s * 0.24f
    val strokeW = (s * 0.042f).coerceAtLeast(6f)
    val arcRect = RectF(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = blendRgb(trackColor, 85)
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        strokeCap = Paint.Cap.ROUND
    }
    c.drawArc(arcRect, 0f, 360f, false, trackPaint)

    val sweep = (progress.coerceIn(0f, 1f) * 360f).coerceAtLeast(18f)
    val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        strokeCap = Paint.Cap.ROUND
    }
    c.drawArc(arcRect, -90f, sweep, false, activePaint)

    // Centered circular album art inside the progress ring
    val artR = ringRadius - strokeW * 0.85f
    val artRect = RectF(cx - artR, cy - artR, cx + artR, cy + artR)
    c.save()
    val clip = Path().apply { addOval(artRect, Path.Direction.CW) }
    c.clipPath(clip)
    if (art != null && !art.isRecycled) {
        val diam = artR * 2f
        val scale = maxOf(diam / art.width.toFloat(), diam / art.height.toFloat())
        val dx = cx - (art.width * scale) * 0.5f
        val dy = cy - (art.height * scale) * 0.5f
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(m)
            }
        }
        c.drawRect(artRect, paint)
    } else {
        val fallback = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        c.drawOval(artRect, fallback)
    }
    c.restore()
    return out
}

/** Draws a rounded M3 card decorated with soft Material You Cookie blobs in opposite corners (Lyrics Stage). */
fun renderLyricsBlobsBgBitmap(
    widthPx: Int,
    heightPx: Int,
    bgColor: Int,
    blobColorA: Int,
    blobColorB: Int
): Bitmap {
    val w = widthPx.coerceAtLeast(96)
    val h = heightPx.coerceAtLeast(96)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val r = minOf(w, h) * 0.16f
    val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
    c.clipPath(clip)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }
    c.drawRect(rect, paint)

    val blobSize = (minOf(w, h) * 0.62f).toInt().coerceAtLeast(48)
    val blobPath = materialExpressivePath("COOKIE_9", blobSize)

    c.save()
    c.translate(w * 0.08f, -blobSize * 0.58f)
    paint.color = blendRgb(blobColorA, 78)
    c.drawPath(blobPath, paint)
    c.restore()

    c.save()
    c.translate(w - blobSize * 0.72f, h - blobSize * 0.36f)
    paint.color = blendRgb(blobColorB, 85)
    c.drawPath(blobPath, paint)
    c.restore()

    return out
}

/** Draws the iconic 45-degree diagonal stadium album art centered inside a 2x2 square. */
fun renderDiagonalArtBitmap(
    art: Bitmap?,
    sizePx: Int,
    fallbackColor: Int
): Bitmap {
    val s = sizePx.coerceAtLeast(64)
    val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val half = s / 2f
    val pillW = s * 1.12f
    val pillH = s * 0.46f
    val pillRect = RectF(half - pillW / 2f, half - pillH / 2f, half + pillW / 2f, half + pillH / 2f)

    c.save()
    c.rotate(-45f, half, half)
    val clip = Path().apply { addRoundRect(pillRect, pillH / 2f, pillH / 2f, Path.Direction.CW) }
    c.clipPath(clip)
    c.rotate(45f, half, half)
    if (art != null && !art.isRecycled) {
        val scale = maxOf(s.toFloat() / art.width.toFloat(), s.toFloat() / art.height.toFloat())
        val dx = (s - art.width * scale) * 0.5f
        val dy = (s - art.height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), paint)
    } else {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fallbackColor }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), paint)
    }
    c.restore()
    return out
}

/** Draws a rounded triangular corner wedge for the Diagonal Split 2x2 widget. */
fun renderDiagonalCornerButtonBitmap(
    sizePx: Int,
    isTopLeft: Boolean,
    bgColor: Int
): Bitmap {
    val s = sizePx.coerceAtLeast(32)
    val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val pad = s * 0.05f
    val r = s * 0.24f
    val path = Path()
    if (isTopLeft) {
        path.moveTo(pad, pad + r)
        path.quadTo(pad, pad, pad + r, pad)
        path.lineTo(s - pad - r * 0.7f, pad)
        path.quadTo(s - pad, pad, s - pad - r * 0.5f, pad + r * 0.7f)
        path.lineTo(pad + r * 0.7f, s - pad - r * 0.5f)
        path.quadTo(pad, s - pad, pad, s - pad - r * 0.7f)
        path.close()
    } else {
        path.moveTo(s - pad, s - pad - r)
        path.quadTo(s - pad, s - pad, s - pad - r, s - pad)
        path.lineTo(pad + r * 0.7f, s - pad)
        path.quadTo(pad, s - pad, pad + r * 0.5f, s - pad - r * 0.7f)
        path.lineTo(s - pad - r * 0.7f, pad + r * 0.5f)
        path.quadTo(s - pad, pad, s - pad, pad + r * 0.7f)
        path.close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }
    c.drawPath(path, paint)
    return out
}

/** Draws a Material You Expressive shaped button container using [MaterialShapes] polygons. */
fun renderScallopButtonBitmap(
    sizePx: Int,
    shapeName: String,
    bgColor: Int
): Bitmap {
    val s = sizePx.coerceAtLeast(32)
    val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }
    Canvas(out).drawPath(materialExpressivePath(shapeName, s), paint)
    return out
}
