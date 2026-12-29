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
import kotlin.math.PI
import kotlin.math.sin

/** Layouts that render floating expressive shapes without an outer rectangular card. */
val floatingWidgetLayouts = setOf(
    "FLOATING_DISC",
    "COOKIE_ART",
    "GRID_2X2",
    "DIAGONAL_SPLIT"
)

/** New launcher-adaptive expressive widget layouts that size proportionally to any cell grid. */
val expressiveLibraryLayouts = setOf(
    "FLOATING_DISC",
    "COOKIE_ART",
    "GRID_2X2",
    "DIAGONAL_SPLIT",
    "FULL_ART_SCRIM",
    "WAVY_MINI",
    "PILL_BAR",
    "PROGRESS_PILL",
    "MEDIA_WAVY",
    "SPLIT_STADIUM"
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

/** Draws a Material 3 Expressive wavy squiggly progress bar with circular thumb and straight remaining track. */
fun renderWavyProgressBitmap(
    widthPx: Int,
    heightPx: Int,
    progress: Float,
    activeColor: Int,
    trackColor: Int,
    thumbColor: Int = activeColor
): Bitmap {
    val w = widthPx.coerceAtLeast(32)
    val h = heightPx.coerceAtLeast(12)
    val p = progress.coerceIn(0f, 1f)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)

    val padX = h * 0.45f
    val startX = padX
    val endX = (w - padX).coerceAtLeast(startX + 4f)
    val cy = h / 2f
    val thumbX = startX + (endX - startX) * p
    val strokeW = (h * 0.14f).coerceIn(2.5f, 6f)
    val amp = (h * 0.24f).coerceIn(2.5f, 9f)
    val waveLen = (h * 1.15f).coerceIn(14f, 36f)

    // Remaining straight track
    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = blendRgb(trackColor, 115)
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        strokeCap = Paint.Cap.ROUND
    }
    if (thumbX < endX) {
        c.drawLine(thumbX, cy, endX, cy, trackPaint)
    }

    // Active wavy progress path
    if (thumbX > startX + 1f) {
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColor
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        val steps = ((thumbX - startX) / 2f).toInt().coerceIn(8, 160)
        for (i in 0..steps) {
            val frac = i.toFloat() / steps.toFloat()
            val x = startX + (thumbX - startX) * frac
            val edgeFade = (if (frac > 0.88f) (1f - frac) / 0.12f else 1f).coerceIn(0f, 1f)
            val y = cy + sin(((x - startX) / waveLen) * 2f * PI.toFloat()) * amp * edgeFade
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        c.drawPath(path, wavePaint)
    }

    // Circular thumb
    val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = thumbColor
        style = Paint.Style.FILL
    }
    c.drawCircle(thumbX, cy, (h * 0.30f).coerceIn(4f, 12f), thumbPaint)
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

/** Draws full-bleed center-cropped rounded album art with a rich tonal readability scrim. */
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

    // Smooth tonal scrim so white text & controls stay crisp on any album cover
    val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                blendRgb(scrimColor, 115),
                blendRgb(scrimColor, 155),
                blendRgb(scrimColor, 220)
            ),
            floatArrayOf(0f, 0.45f, 1f),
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
    // Counter-rotate artwork so the cover itself stays upright inside the diagonal window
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

/** Draws an expressive shaped button (e.g., COOKIE, CIRCLE, SQUIRCLE, FLOWER) as a tinted bitmap. */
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
    Canvas(out).drawPath(studioArtPath(shapeName, s), paint)
    return out
}
