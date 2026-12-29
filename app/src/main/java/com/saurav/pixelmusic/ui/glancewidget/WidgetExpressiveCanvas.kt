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
 * Draws a Material You Expressive progress bar with a scalloped Cookie thumb,
 * thick rounded active capsule on the left, and thick rounded track on the right.
 */
fun renderLinearProgressBitmap(
    widthPx: Int,
    heightPx: Int,
    progress: Float,
    activeColor: Int,
    trackColor: Int
): Bitmap {
    val w = widthPx.coerceAtLeast(64)
    val h = heightPx.coerceAtLeast(24)
    val p = progress.coerceIn(0f, 1f)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)

    val thumbDiam = (h * 0.92f).toInt().coerceIn(18, h)
    val thumbR = thumbDiam / 2f
    val trackH = (h * 0.44f).coerceIn(8f, h * 0.52f)
    val top = (h - trackH) / 2f
    val bottom = top + trackH
    val r = trackH / 2f
    val gap = (trackH * 0.30f).coerceIn(3f, 8f)

    val thumbCx = thumbR + (w - thumbDiam).coerceAtLeast(0) * p

    val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = activeColor
        style = Paint.Style.FILL
    }
    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = blendRgb(trackColor, 95)
        style = Paint.Style.FILL
    }

    // Active filled pill to the left of the Cookie thumb
    val activeEnd = (thumbCx - thumbR - gap).coerceAtLeast(0f)
    if (activeEnd >= trackH * 0.6f) {
        c.drawRoundRect(RectF(0f, top, activeEnd, bottom), r, r, activePaint)
    }

    // Remaining pill track to the right of the Cookie thumb
    val trackStart = (thumbCx + thumbR + gap).coerceAtMost(w.toFloat())
    if (w - trackStart >= trackH * 0.6f) {
        c.drawRoundRect(RectF(trackStart, top, w.toFloat(), bottom), r, r, trackPaint)
    }

    // Scalloped Material You Cookie thumb centered at current progress
    val cookiePath = materialExpressivePath("COOKIE_12", thumbDiam)
    c.save()
    c.translate(thumbCx - thumbR, (h - thumbDiam) / 2f)
    c.drawPath(cookiePath, activePaint)
    c.restore()

    return out
}

/**
 * Draws shaped album artwork (e.g., CIRCLE or COOKIE_9) wrapped in a bold Material You border.
 */
fun renderBorderedShapedArtBitmap(
    art: Bitmap?,
    shapeName: String,
    sizePx: Int,
    borderColor: Int,
    fallbackBgColor: Int
): Bitmap {
    val s = sizePx.coerceAtLeast(64)
    val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)

    // Bold outer Material You shape border
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.FILL
    }
    c.drawPath(materialExpressivePath(shapeName, s), borderPaint)

    // Inset shaped artwork inside the bold border
    val borderPx = (s * 0.055f).coerceIn(6f, 20f)
    val innerSize = (s - borderPx * 2f).toInt().coerceAtLeast(32)
    val offset = (s - innerSize) / 2f
    val innerPath = materialExpressivePath(shapeName, innerSize)

    c.save()
    c.translate(offset, offset)
    c.clipPath(innerPath)
    if (art != null && !art.isRecycled) {
        val scale = maxOf(innerSize.toFloat() / art.width.toFloat(), innerSize.toFloat() / art.height.toFloat())
        val dx = (innerSize - art.width * scale) * 0.5f
        val dy = (innerSize - art.height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
        }
        c.drawRect(0f, 0f, innerSize.toFloat(), innerSize.toFloat(), artPaint)
    } else {
        val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fallbackBgColor
            style = Paint.Style.FILL
        }
        c.drawRect(0f, 0f, innerSize.toFloat(), innerSize.toFloat(), fallbackPaint)
    }
    c.restore()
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

/**
 * Draws a smooth rounded M3 card decorated with dynamically scaled Material You Cookie blobs
 * peeking cleanly from opposite corners. Adapts cleanly to any resized widget aspect ratio.
 */
fun renderLyricsBlobsBgBitmap(
    widthPx: Int,
    heightPx: Int,
    bgColor: Int,
    blobColorA: Int,
    blobColorB: Int,
    cornerRadiusPx: Float = -1f
): Bitmap {
    val w = widthPx.coerceAtLeast(96)
    val h = heightPx.coerceAtLeast(96)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val r = if (cornerRadiusPx > 0f) {
        cornerRadiusPx.coerceIn(16f, minOf(w, h) * 0.45f)
    } else {
        (minOf(w, h) * 0.20f).coerceIn(24f, 84f)
    }
    val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
    c.clipPath(clip)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }
    c.drawRect(rect, paint)

    // Dynamically scale blobs proportionally to the current widget dimensions
    val minSide = minOf(w, h).toFloat()
    val blobA = (minSide * 0.66f).toInt().coerceIn(56, (w * 0.58f).toInt().coerceAtLeast(56))
    val blobB = (minSide * 0.58f).toInt().coerceIn(48, (w * 0.52f).toInt().coerceAtLeast(48))
    val pathA = materialExpressivePath("COOKIE_9", blobA)
    val pathB = materialExpressivePath("COOKIE_7", blobB)

    c.save()
    c.translate(w * 0.06f, -blobA * 0.54f)
    paint.color = blendRgb(blobColorA, 72)
    c.drawPath(pathA, paint)
    c.restore()

    c.save()
    c.translate(w - blobB * 0.68f, h - blobB * 0.40f)
    paint.color = blendRgb(blobColorB, 82)
    c.drawPath(pathB, paint)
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
