@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.saurav.pixelmusic.presentation.components

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight persistence & 12-day active window for the Happy New Year greeting
 * bottom sheet, Android system notification, and in-app notification panel card.
 */
object HappyNewYearSheetPrefs {
    private const val PREFS_NAME = "pixelmusic_seasonal_prefs"
    private const val KEY_DISABLED = "happy_new_year_sheet_disabled"
    private const val KEY_FIRST_SEEN_YEAR = "happy_new_year_first_seen_year"
    private const val KEY_FIRST_SEEN_MS = "happy_new_year_first_seen_ms"
    private const val KEY_IN_APP_DISMISSED_YEAR = "happy_new_year_in_app_dismissed_year"
    private const val KEY_ANDROID_NOTIF_POSTED_YEAR = "happy_new_year_android_notif_posted_year"

    /** Keep the New Year greeting & notifications active for 12 days from activation. */
    const val WINDOW_DURATION_MS: Long = 12L * 24L * 60L * 60L * 1000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    private fun ensureWindowStartMs(context: Context): Long {
        val p = prefs(context)
        val year = currentYear()
        val savedYear = p.getInt(KEY_FIRST_SEEN_YEAR, -1)
        val savedStart = p.getLong(KEY_FIRST_SEEN_MS, 0L)
        if (savedYear == year && savedStart > 0L) {
            return savedStart
        }
        val now = System.currentTimeMillis()
        p.edit()
            .putInt(KEY_FIRST_SEEN_YEAR, year)
            .putLong(KEY_FIRST_SEEN_MS, now)
            .apply()
        return now
    }

    fun remainingWindowMs(context: Context): Long {
        val startMs = ensureWindowStartMs(context)
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        return (WINDOW_DURATION_MS - elapsed).coerceAtLeast(0L)
    }

    fun isWithinGreetingWindow(context: Context): Boolean = remainingWindowMs(context) > 0L

    fun isDisabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DISABLED, false)

    fun setDisabled(context: Context, disabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_DISABLED, disabled)
            .apply()
    }

    fun shouldShow(context: Context): Boolean =
        !isDisabled(context) && isWithinGreetingWindow(context)

    fun shouldShowInAppNotification(context: Context): Boolean {
        if (!isWithinGreetingWindow(context) || isDisabled(context)) return false
        return prefs(context).getInt(KEY_IN_APP_DISMISSED_YEAR, -1) != currentYear()
    }

    fun dismissInAppNotification(context: Context) {
        prefs(context).edit()
            .putInt(KEY_IN_APP_DISMISSED_YEAR, currentYear())
            .apply()
    }

    fun hasPostedAndroidNotificationThisYear(context: Context): Boolean =
        prefs(context).getInt(KEY_ANDROID_NOTIF_POSTED_YEAR, -1) == currentYear()

    fun markAndroidNotificationPosted(context: Context) {
        prefs(context).edit()
            .putInt(KEY_ANDROID_NOTIF_POSTED_YEAR, currentYear())
            .apply()
    }
}

/**
 * Process-wide controller allowing both the Android notification intent and the
 * in-app NotificationTopSheet card to open [HappyNewYearBottomSheet] on demand.
 */
object HappyNewYearSheetController {
    private val _openRequests = MutableStateFlow(0)
    val openRequests: StateFlow<Int> = _openRequests.asStateFlow()

    fun requestOpen() {
        _openRequests.value += 1
    }
}

/**
 * Posts and manages the proper Android system notification for the Happy New Year greeting.
 * Tapping the notification opens PixelMusic directly into [HappyNewYearBottomSheet], and the
 * notification automatically expires after the 12-day greeting window.
 */
object HappyNewYearNotificationManager {
    const val ACTION_OPEN_NEW_YEAR_SHEET = "com.saurav.pixelmusic.ACTION_OPEN_NEW_YEAR_SHEET"
    private const val CHANNEL_ID = "pixelmusic_seasonal_greetings"
    private const val NOTIFICATION_ID = 202701

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Seasonal Greetings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Special seasonal greetings and celebrations from PixelMusic"
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun postIfEligible(context: Context) {
        val appContext = context.applicationContext
        if (!HappyNewYearSheetPrefs.isWithinGreetingWindow(appContext) ||
            HappyNewYearSheetPrefs.isDisabled(appContext)
        ) {
            cancel(appContext)
            return
        }
        if (HappyNewYearSheetPrefs.hasPostedAndroidNotificationThisYear(appContext)) {
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(appContext)
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val remainingMs = HappyNewYearSheetPrefs.remainingWindowMs(appContext)
        if (remainingMs <= 0L) return

        val launchIntent = Intent(appContext, com.saurav.pixelmusic.MainActivity::class.java).apply {
            action = ACTION_OPEN_NEW_YEAR_SHEET
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shortText = "A fresh chapter, a brand new soundtrack — tap to open your greeting."
        val bigText = "Here's to a year of late-night discoveries, timeless favorites, and the songs that turn ordinary moments into memories. Tap to open your PixelMusic $year greeting."

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.pixelmusic_base_monochrome)
            .setContentTitle("Happy New Year, $year! ❄️")
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setTimeoutAfter(remainingMs)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
            HappyNewYearSheetPrefs.markAndroidNotificationPosted(appContext)
        }
    }

    fun cancel(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
        }
    }
}

private val NewYearSlowEaseOut = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

private data class SnowflakeParticle(
    val xSeed: Float,
    val ySeed: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val swayAmpDp: Float,
    val swayFreq: Float,
    val phase: Float,
    val alpha: Float,
    val rotSpeedDeg: Float,
    val isCrystal: Boolean
)

/**
 * Native Compose Canvas falling snowflake animation inspired by lightweight HTML5 canvas snow
 * (layered crystalline 6-branch flakes + soft distant snow dots with sinusoidal wind sway).
 */
@Composable
private fun FallingSnowflakesCanvas(
    snowflakeColor: Color,
    animationsRemoved: Boolean,
    modifier: Modifier = Modifier
) {
    val particles = remember {
        val rng = Random(2027)
        List(28) { index ->
            val depth = rng.nextFloat() // 0f = far/small, 1f = near/larger
            SnowflakeParticle(
                xSeed = rng.nextFloat(),
                ySeed = rng.nextFloat(),
                radiusDp = 2.2f + depth * 5.0f,
                speedFactor = 0.026f + depth * 0.040f,
                swayAmpDp = 8f + depth * 16f,
                swayFreq = 0.48f + rng.nextFloat() * 0.65f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.22f + depth * 0.42f,
                rotSpeedDeg = (if (index % 2 == 0) 1f else -1f) * (8f + rng.nextFloat() * 18f),
                isCrystal = depth > 0.42f
            )
        }
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animationsRemoved) {
        if (animationsRemoved) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val t = elapsedSec
        for (p in particles) {
            val yNorm = (p.ySeed + t * p.speedFactor) % 1.08f - 0.04f
            val yPx = yNorm * h
            val swayPx = sin(t * p.swayFreq + p.phase) * p.swayAmpDp.dp.toPx()
            val xPx = ((p.xSeed * w + swayPx) % w + w) % w
            val rPx = p.radiusDp.dp.toPx()
            val edgeFade = when {
                yNorm < 0.08f -> ((yNorm + 0.04f) / 0.12f).coerceIn(0f, 1f)
                yNorm > 0.86f -> ((1.04f - yNorm) / 0.18f).coerceIn(0f, 1f)
                else -> 1f
            }
            val color = snowflakeColor.copy(alpha = (p.alpha * edgeFade).coerceIn(0f, 1f))
            if (color.alpha <= 0.01f) continue

            if (p.isCrystal) {
                drawCrystalSnowflake(
                    center = Offset(xPx, yPx),
                    radius = rPx,
                    rotationDeg = (p.phase * 57.3f) + t * p.rotSpeedDeg,
                    color = color
                )
            } else {
                drawCircle(
                    color = color,
                    radius = rPx * 0.62f,
                    center = Offset(xPx, yPx)
                )
            }
        }
    }
}

private fun DrawScope.drawCrystalSnowflake(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color
) {
    val strokeW = (radius * 0.18f).coerceAtLeast(1.1f)
    rotate(degrees = rotationDeg, pivot = center) {
        for (arm in 0 until 6) {
            val angleRad = arm * (PI / 3.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val tip = Offset(center.x + cosA * radius, center.y + sinA * radius)
            drawLine(
                color = color,
                start = center,
                end = tip,
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            // Delicate crystal V-twigs along each arm
            val branchOrigin = Offset(center.x + cosA * (radius * 0.58f), center.y + sinA * (radius * 0.58f))
            val branchLen = radius * 0.34f
            for (side in -1..1 step 2) {
                val bAngle = angleRad + side * (PI / 4.2)
                val bEnd = Offset(
                    branchOrigin.x + cos(bAngle).toFloat() * branchLen,
                    branchOrigin.y + sin(bAngle).toFloat() * branchLen
                )
                drawLine(
                    color = color,
                    start = branchOrigin,
                    end = bEnd,
                    strokeWidth = strokeW * 0.8f,
                    cap = StrokeCap.Round
                )
            }
        }
        drawCircle(color = color, radius = strokeW * 0.9f, center = center)
    }
}

/**
 * Cozy animated M3E Snowman with gentle tilt, waving twig arm, scarf, carrot nose, and top hat.
 */
@Composable
private fun AnimatedSnowman(
    scarfColor: Color,
    hatColor: Color,
    hatBandColor: Color,
    snowColor: Color,
    snowOutlineColor: Color,
    animationsRemoved: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "snowman_motion")
    val swayDeg by infiniteTransition.animateFloat(
        initialValue = -3.2f,
        targetValue = 3.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "snowman_sway"
    )
    val waveDeg by infiniteTransition.animateFloat(
        initialValue = -14f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "snowman_wave"
    )

    val actualSway = if (animationsRemoved) 0f else swayDeg
    val actualWave = if (animationsRemoved) 0f else waveDeg

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pivotBottom = Offset(w * 0.5f, h * 0.94f)

        // Soft snow ground shadow
        drawOval(
            color = snowOutlineColor.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.16f, h * 0.86f),
            size = Size(w * 0.68f, h * 0.11f)
        )

        rotate(degrees = actualSway, pivot = pivotBottom) {
            val bodyCenter = Offset(w * 0.5f, h * 0.70f)
            val bodyRadius = w * 0.28f
            val headCenter = Offset(w * 0.5f, h * 0.39f)
            val headRadius = w * 0.19f
            val twigColor = Color(0xFF6D4C41)

            // Left twig arm
            val leftShoulder = Offset(bodyCenter.x - bodyRadius * 0.82f, bodyCenter.y - bodyRadius * 0.25f)
            val leftHand = Offset(w * 0.08f, h * 0.49f)
            drawLine(
                color = twigColor,
                start = leftShoulder,
                end = leftHand,
                strokeWidth = w * 0.036f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = twigColor,
                start = Offset(w * 0.15f, h * 0.53f),
                end = Offset(w * 0.10f, h * 0.43f),
                strokeWidth = w * 0.024f,
                cap = StrokeCap.Round
            )

            // Right waving twig arm
            val rightShoulder = Offset(bodyCenter.x + bodyRadius * 0.82f, bodyCenter.y - bodyRadius * 0.25f)
            rotate(degrees = actualWave, pivot = rightShoulder) {
                val rightHand = Offset(w * 0.91f, h * 0.44f)
                drawLine(
                    color = twigColor,
                    start = rightShoulder,
                    end = rightHand,
                    strokeWidth = w * 0.036f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = twigColor,
                    start = Offset(w * 0.84f, h * 0.49f),
                    end = Offset(w * 0.88f, h * 0.38f),
                    strokeWidth = w * 0.024f,
                    cap = StrokeCap.Round
                )
            }

            // Lower snowball body
            drawCircle(color = snowColor, radius = bodyRadius, center = bodyCenter)
            drawCircle(
                color = snowOutlineColor.copy(alpha = 0.32f),
                radius = bodyRadius,
                center = bodyCenter,
                style = Stroke(width = w * 0.024f)
            )

            // Coal buttons
            val buttonColor = hatColor.copy(alpha = 0.88f)
            drawCircle(color = buttonColor, radius = w * 0.028f, center = Offset(bodyCenter.x, bodyCenter.y - bodyRadius * 0.20f))
            drawCircle(color = buttonColor, radius = w * 0.028f, center = Offset(bodyCenter.x, bodyCenter.y + bodyRadius * 0.24f))

            // Head snowball
            drawCircle(color = snowColor, radius = headRadius, center = headCenter)
            drawCircle(
                color = snowOutlineColor.copy(alpha = 0.32f),
                radius = headRadius,
                center = headCenter,
                style = Stroke(width = w * 0.024f)
            )

            // Cozy scarf around neck
            val neckY = headCenter.y + headRadius * 0.78f
            drawRoundRect(
                color = scarfColor,
                topLeft = Offset(headCenter.x - headRadius * 0.92f, neckY - h * 0.028f),
                size = Size(headRadius * 1.84f, h * 0.072f),
                cornerRadius = CornerRadius(h * 0.036f, h * 0.036f)
            )
            // Scarf fluttering tail
            drawRoundRect(
                color = scarfColor,
                topLeft = Offset(headCenter.x + headRadius * 0.35f, neckY + h * 0.015f),
                size = Size(w * 0.095f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )

            // Cheerful eyes
            val eyeY = headCenter.y - headRadius * 0.16f
            drawCircle(color = buttonColor, radius = w * 0.023f, center = Offset(headCenter.x - headRadius * 0.34f, eyeY))
            drawCircle(color = buttonColor, radius = w * 0.023f, center = Offset(headCenter.x + headRadius * 0.34f, eyeY))

            // Rosy cheeks
            val blushColor = Color(0xFFFF8A80).copy(alpha = 0.45f)
            drawCircle(color = blushColor, radius = w * 0.032f, center = Offset(headCenter.x - headRadius * 0.56f, headCenter.y + headRadius * 0.12f))
            drawCircle(color = blushColor, radius = w * 0.032f, center = Offset(headCenter.x + headRadius * 0.56f, headCenter.y + headRadius * 0.12f))

            // Carrot nose
            val carrotPath = Path().apply {
                moveTo(headCenter.x, headCenter.y - headRadius * 0.02f)
                lineTo(headCenter.x + headRadius * 0.62f, headCenter.y + headRadius * 0.12f)
                lineTo(headCenter.x, headCenter.y + headRadius * 0.22f)
                close()
            }
            drawPath(path = carrotPath, color = Color(0xFFFF8A3D))

            // Tiny cozy top hat tilted slightly
            rotate(degrees = -7f, pivot = Offset(headCenter.x, headCenter.y - headRadius)) {
                val brimY = headCenter.y - headRadius * 0.92f
                // Hat crown
                drawRoundRect(
                    color = hatColor,
                    topLeft = Offset(headCenter.x - headRadius * 0.56f, brimY - h * 0.15f),
                    size = Size(headRadius * 1.12f, h * 0.165f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                // Hat ribbon band
                drawRect(
                    color = hatBandColor,
                    topLeft = Offset(headCenter.x - headRadius * 0.56f, brimY - h * 0.045f),
                    size = Size(headRadius * 1.12f, h * 0.042f)
                )
                // Hat brim
                drawRoundRect(
                    color = hatColor,
                    topLeft = Offset(headCenter.x - headRadius * 0.88f, brimY - h * 0.015f),
                    size = Size(headRadius * 1.76f, h * 0.045f),
                    cornerRadius = CornerRadius(h * 0.022f, h * 0.022f)
                )
            }
        }
    }
}

/**
 * Festive Compose Canvas fireworks show rendered in the dimmed sky area above the bottom sheet.
 * A central rocket rises to its peak and bursts into radial sparks while revealing "2026",
 * accompanied by two softer offset accent bursts.
 */
@Composable
private fun NewYearFireworksSky(
    animationsRemoved: Boolean,
    primaryColor: Color,
    tertiaryColor: Color,
    modifier: Modifier = Modifier
) {
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animationsRemoved) {
        if (animationsRemoved) {
            elapsedSec = 1.9f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    val cycleDuration = 4.6f
    val mainPhase = if (animationsRemoved) 0.48f else (elapsedSec % cycleDuration) / cycleDuration
    val leftPhase = if (animationsRemoved) 0.55f else ((elapsedSec + 1.45f) % cycleDuration) / cycleDuration
    val rightPhase = if (animationsRemoved) 0.62f else ((elapsedSec + 2.85f) % cycleDuration) / cycleDuration

    // Compute "2026" reveal alpha & scale synced to the main firework's peak burst (phase 0.28..0.82)
    val burstProgress = ((mainPhase - 0.28f) / 0.54f).coerceIn(0f, 1f)
    val revealAlpha = when {
        mainPhase < 0.28f -> 0f
        mainPhase < 0.36f -> ((mainPhase - 0.28f) / 0.08f).coerceIn(0f, 1f)
        mainPhase < 0.72f -> 1f
        mainPhase < 0.88f -> (1f - (mainPhase - 0.72f) / 0.16f).coerceIn(0f, 1f)
        else -> 0f
    }
    val revealScale = if (mainPhase < 0.28f) {
        0.45f
    } else {
        val pop = ((mainPhase - 0.28f) / 0.14f).coerceIn(0f, 1f)
        val easedPop = 1f - (1f - pop) * (1f - pop) * (1f - pop)
        0.48f + 0.56f * easedPop + 0.04f * burstProgress
    }

    val goldColor = Color(0xFFFFD54F)
    val warmWhite = Color(0xFFFFF8E1)
    val coralColor = Color(0xFFFF8A65)
    val skySparkColor = Color(0xFF80D8FF)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            // Main center 2026 firework
            drawFireworkCycle(
                phase = mainPhase,
                peakCenter = Offset(w * 0.50f, h * 0.44f),
                launchStartY = h * 0.98f,
                maxRadius = minOf(w, h) * 0.44f,
                rayCount = 26,
                colors = listOf(goldColor, warmWhite, coralColor, primaryColor, tertiaryColor),
                seedOffset = 0.0f
            )

            // Left ambient accent firework
            drawFireworkCycle(
                phase = leftPhase,
                peakCenter = Offset(w * 0.20f, h * 0.36f),
                launchStartY = h * 0.96f,
                maxRadius = minOf(w, h) * 0.27f,
                rayCount = 16,
                colors = listOf(skySparkColor, warmWhite, tertiaryColor, goldColor),
                seedOffset = 1.7f
            )

            // Right ambient accent firework
            drawFireworkCycle(
                phase = rightPhase,
                peakCenter = Offset(w * 0.81f, h * 0.38f),
                launchStartY = h * 0.96f,
                maxRadius = minOf(w, h) * 0.26f,
                rayCount = 16,
                colors = listOf(coralColor, goldColor, warmWhite, primaryColor),
                seedOffset = 3.1f
            )
        }

        // Luminous "2026" revealed right inside the main firework's peak burst
        if (revealAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .offset(y = (-10).dp)
                    .graphicsLayer {
                        alpha = revealAlpha
                        scaleX = revealScale
                        scaleY = revealScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "2026",
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 46.sp,
                        lineHeight = 50.sp,
                        letterSpacing = 2.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = warmWhite
                )
            }
        }
    }
}

private fun DrawScope.drawFireworkCycle(
    phase: Float,
    peakCenter: Offset,
    launchStartY: Float,
    maxRadius: Float,
    rayCount: Int,
    colors: List<Color>,
    seedOffset: Float
) {
    val launchEnd = 0.28f
    val burstEnd = 0.88f

    if (phase < launchEnd) {
        // 1. Rising rocket trail smoothly decelerating toward peak
        val t = (phase / launchEnd).coerceIn(0f, 1f)
        val eased = 1f - (1f - t) * (1f - t)
        val headY = launchStartY + (peakCenter.y - launchStartY) * eased
        val tailY = (headY + (launchStartY - peakCenter.y) * 0.22f * (1f - t * 0.45f)).coerceAtMost(launchStartY)
        val x = peakCenter.x + sin(t * PI.toFloat() * 2f + seedOffset) * 3.dp.toPx()

        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(colors.first().copy(alpha = 0.95f), Color.Transparent),
                startY = headY,
                endY = tailY
            ),
            start = Offset(x, headY),
            end = Offset(x, tailY),
            strokeWidth = 2.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.95f),
            radius = 3.2.dp.toPx(),
            center = Offset(x, headY)
        )
        drawCircle(
            color = colors.first().copy(alpha = 0.35f),
            radius = 8.dp.toPx(),
            center = Offset(x, headY)
        )
    } else if (phase < burstEnd) {
        // 2. Peak burst: soft radial flash + expanding sparkling rays with gentle gravity droop
        val t = ((phase - launchEnd) / (burstEnd - launchEnd)).coerceIn(0f, 1f)
        val easeOut = 1f - (1f - t) * (1f - t) * (1f - t)
        val fade = when {
            t < 0.14f -> (t / 0.14f).coerceIn(0f, 1f)
            t > 0.62f -> (1f - (t - 0.62f) / 0.38f).coerceIn(0f, 1f)
            else -> 1f
        }

        // Soft glowing core halo at peak
        val haloAlpha = ((1f - t * 1.35f).coerceIn(0f, 1f)) * 0.36f
        if (haloAlpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.first().copy(alpha = haloAlpha),
                        colors.last().copy(alpha = haloAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = peakCenter,
                    radius = maxRadius * (0.45f + 0.55f * easeOut)
                ),
                radius = maxRadius * (0.45f + 0.55f * easeOut),
                center = peakCenter
            )
        }

        val gravityDrop = t * t * maxRadius * 0.30f
        for (i in 0 until rayCount) {
            val angle = (i.toFloat() / rayCount) * (2.0 * PI) + seedOffset
            val ringFactor = if (i % 2 == 0) 1.0f else 0.66f
            val dist = maxRadius * easeOut * ringFactor
            val trailStartDist = (dist - maxRadius * 0.22f * (1f - t * 0.6f)).coerceAtLeast(0f)

            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()

            val startPt = Offset(
                peakCenter.x + cosA * trailStartDist,
                peakCenter.y + sinA * trailStartDist + gravityDrop * 0.55f
            )
            val endPt = Offset(
                peakCenter.x + cosA * dist,
                peakCenter.y + sinA * dist + gravityDrop
            )

            val sparkColor = colors[i % colors.size]
            val twinkle = 0.72f + 0.28f * sin(t * 22f + i * 1.9f)
            val alpha = (fade * twinkle).coerceIn(0f, 1f)

            drawLine(
                color = sparkColor.copy(alpha = alpha * 0.78f),
                start = startPt,
                end = endPt,
                strokeWidth = (2.1.dp.toPx() * (1f - t * 0.35f)).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.92f),
                radius = (2.4.dp.toPx() * (1f - t * 0.4f)).coerceAtLeast(1.1f),
                center = endPt
            )
        }
    }
}

/**
 * Expressive year-rollover animation inside the centerpiece M3E Cookie12Sided badge:
 * the outgoing digit (e.g. "6") trembles with cute falling Canvas teardrops and slides
 * sadly out while the incoming digit (e.g. "7") morphs/bounces joyfully in with tiny
 * celebratory sparkles.
 */
@Composable
private fun AnimatedYearRolloverText(
    currentYear: Int,
    textColor: Color,
    sparkleColor: Color,
    animationsRemoved: Boolean,
    modifier: Modifier = Modifier
) {
    val currentStr = remember(currentYear) { currentYear.toString() }
    val prevStr = remember(currentYear) { (currentYear - 1).toString() }
    val prefix = remember(currentStr, prevStr) {
        if (currentStr.length == prevStr.length && currentStr.length > 1) {
            currentStr.dropLast(1)
        } else {
            ""
        }
    }
    val outgoingDigit = remember(prevStr, prefix) {
        if (prefix.isNotEmpty()) prevStr.last().toString() else prevStr
    }
    val incomingDigit = remember(currentStr, prefix) {
        if (prefix.isNotEmpty()) currentStr.last().toString() else currentStr
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animationsRemoved) {
        if (animationsRemoved) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    // 6.4s calm storytelling cycle:
    // 0.00..0.28: outgoing digit ("6") trembles and cries teardrops
    // 0.28..0.54: "6" cries & slides sadly downward/out while "7" morphs & bounces joyfully in
    // 0.54..0.92: "2027" rests proudly with subtle landing sparkles
    // 0.92..1.00: gentle crossfade back to "6" for the next cycle
    val cycleSec = 6.4f
    val phase = if (animationsRemoved) 0.72f else (elapsedSec % cycleSec) / cycleSec

    // Outgoing digit ("6") motion
    val cryTrembleX = when {
        animationsRemoved -> 0f
        phase < 0.28f -> sin(elapsedSec * 24f) * 1.15f
        phase < 0.44f -> sin(elapsedSec * 28f) * 0.9f
        else -> 0f
    }
    val outExitT = ((phase - 0.26f) / 0.20f).coerceIn(0f, 1f)
    val outExitEase = outExitT * outExitT
    val outAlpha = when {
        animationsRemoved -> 0f
        phase < 0.26f -> 1f
        phase < 0.46f -> (1f - outExitEase).coerceIn(0f, 1f)
        phase >= 0.92f -> ((phase - 0.92f) / 0.08f).coerceIn(0f, 1f)
        else -> 0f
    }
    val outOffsetYDp = when {
        phase < 0.26f -> sin(elapsedSec * 6f) * 1.2f
        phase < 0.46f -> outExitEase * 30f
        phase >= 0.92f -> (1f - ((phase - 0.92f) / 0.08f).coerceIn(0f, 1f)) * -10f
        else -> 30f
    }
    val outRotation = when {
        phase < 0.26f -> -5f + sin(elapsedSec * 7f) * 2.5f
        phase < 0.46f -> -5f - outExitEase * 18f
        else -> -5f
    }
    val outScaleX = if (phase in 0.26f..0.46f) 1f - outExitEase * 0.22f else 1f
    val outScaleY = if (phase in 0.26f..0.46f) 1f + outExitEase * 0.14f else 1f

    // Incoming digit ("7") morphing bounce-in motion
    val inEnterT = ((phase - 0.34f) / 0.20f).coerceIn(0f, 1f)
    val inEaseOut = 1f - (1f - inEnterT) * (1f - inEnterT) * (1f - inEnterT)
    val inBounce = if (inEnterT in 0.45f..1f) {
        val bt = ((inEnterT - 0.45f) / 0.55f).coerceIn(0f, 1f)
        sin(bt * PI.toFloat()) * 0.11f
    } else {
        0f
    }
    val inAlpha = when {
        animationsRemoved -> 1f
        phase < 0.34f -> 0f
        phase < 0.44f -> ((phase - 0.34f) / 0.10f).coerceIn(0f, 1f)
        phase < 0.92f -> 1f
        else -> (1f - (phase - 0.92f) / 0.08f).coerceIn(0f, 1f)
    }
    val inOffsetYDp = when {
        animationsRemoved -> 0f
        phase < 0.34f -> -28f
        phase < 0.54f -> -28f * (1f - inEaseOut)
        else -> 0f
    }
    val inRotation = when {
        animationsRemoved -> 0f
        phase < 0.54f -> 14f * (1f - inEaseOut)
        else -> 0f
    }
    val inScaleX = if (animationsRemoved) 1f else (0.72f + 0.28f * inEaseOut + inBounce)
    val inScaleY = if (animationsRemoved) 1f else (1.18f - 0.18f * inEaseOut - inBounce * 0.65f)

    // Teardrop progress (active while "6" is crying & sliding out: phase 0.02..0.44)
    val tearsVisible = !animationsRemoved && phase in 0.02f..0.44f
    val tear1Progress = ((elapsedSec * 1.45f) % 1f)
    val tear2Progress = (((elapsedSec * 1.45f) + 0.5f) % 1f)

    // Celebratory landing sparkles when "7" arrives (phase 0.48..0.68)
    val sparkleT = ((phase - 0.48f) / 0.20f).coerceIn(0f, 1f)
    val sparklesVisible = !animationsRemoved && phase in 0.48f..0.68f

    val digitStyle = MaterialTheme.typography.headlineLarge.copy(
        fontSize = 36.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = "tnum"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (prefix.isNotEmpty()) {
            Text(
                text = prefix,
                fontFamily = GoogleSansRounded,
                style = digitStyle,
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
        }

        // Morphing digit stage for "6" (crying/exiting) -> "7" (arriving)
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(66.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outgoing crying digit ("6")
            if (outAlpha > 0.01f) {
                Text(
                    text = outgoingDigit,
                    fontFamily = GoogleSansRounded,
                    style = digitStyle,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    modifier = Modifier.graphicsLayer {
                        alpha = outAlpha
                        translationX = cryTrembleX.dp.toPx()
                        translationY = outOffsetYDp.dp.toPx()
                        rotationZ = outRotation
                        scaleX = outScaleX
                        scaleY = outScaleY
                    }
                )
            }

            // Incoming joyful digit ("7")
            if (inAlpha > 0.01f) {
                Text(
                    text = incomingDigit,
                    fontFamily = GoogleSansRounded,
                    style = digitStyle,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    modifier = Modifier.graphicsLayer {
                        alpha = inAlpha
                        translationY = inOffsetYDp.dp.toPx()
                        rotationZ = inRotation
                        scaleX = inScaleX
                        scaleY = inScaleY
                    }
                )
            }

            // Cute animated Canvas teardrops falling from "6" + landing sparkles for "7"
            if (tearsVisible || sparklesVisible) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f

                    if (tearsVisible) {
                        val tearsEnvelope = when {
                            phase < 0.06f -> ((phase - 0.02f) / 0.04f).coerceIn(0f, 1f)
                            phase > 0.36f -> (1f - (phase - 0.36f) / 0.08f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        val tearColor = Color(0xFF38BDF8)

                        drawTeardrop(
                            origin = Offset(cx - 5.dp.toPx(), cy - 1.dp.toPx() + outOffsetYDp.dp.toPx() * 0.5f),
                            progress = tear1Progress,
                            fallDistancePx = 22.dp.toPx(),
                            driftXPx = -4.5.dp.toPx(),
                            radiusPx = 2.6.dp.toPx(),
                            color = tearColor,
                            envelope = tearsEnvelope
                        )
                        drawTeardrop(
                            origin = Offset(cx + 6.dp.toPx(), cy + 2.dp.toPx() + outOffsetYDp.dp.toPx() * 0.5f),
                            progress = tear2Progress,
                            fallDistancePx = 20.dp.toPx(),
                            driftXPx = 5.dp.toPx(),
                            radiusPx = 2.3.dp.toPx(),
                            color = tearColor,
                            envelope = tearsEnvelope
                        )
                    }

                    if (sparklesVisible) {
                        val spFade = sin(sparkleT * PI.toFloat()).coerceIn(0f, 1f)
                        val spDist = (8.dp.toPx() + 14.dp.toPx() * sparkleT)
                        val angles = floatArrayOf(-0.85f, -2.25f, 0.75f, 2.35f)
                        for (a in angles) {
                            val pt = Offset(
                                cx + cos(a) * spDist,
                                cy + sin(a) * spDist
                            )
                            drawCircle(
                                color = sparkleColor.copy(alpha = spFade * 0.9f),
                                radius = (2.4.dp.toPx() * (1f - sparkleT * 0.45f)).coerceAtLeast(0.8f),
                                center = pt
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawTeardrop(
    origin: Offset,
    progress: Float,
    fallDistancePx: Float,
    driftXPx: Float,
    radiusPx: Float,
    color: Color,
    envelope: Float
) {
    val dropAlpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * envelope * 0.92f
    if (dropAlpha <= 0.02f) return

    val x = origin.x + driftXPx * progress
    val y = origin.y + fallDistancePx * (progress * progress * 0.75f + progress * 0.25f)
    val r = radiusPx * (0.85f + 0.25f * sin(progress * PI.toFloat()))

    val dropPath = Path().apply {
        moveTo(x, y - r * 1.85f)
        cubicTo(
            x + r * 1.25f, y - r * 0.2f,
            x + r * 1.15f, y + r * 1.05f,
            x, y + r * 1.05f
        )
        cubicTo(
            x - r * 1.15f, y + r * 1.05f,
            x - r * 1.25f, y - r * 0.2f,
            x, y - r * 1.85f
        )
        close()
    }
    drawPath(path = dropPath, color = color.copy(alpha = dropAlpha))
    drawCircle(
        color = Color.White.copy(alpha = dropAlpha * 0.65f),
        radius = r * 0.28f,
        center = Offset(x - r * 0.26f, y + r * 0.12f)
    )
}

@Composable
fun HappyNewYearBottomSheet(
    onDismiss: () -> Unit,
    onTurnOff: () -> Unit
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val animationsRemoved = AppAnimationManager.isAnimationsRemoved
    val haptic = LocalHapticFeedback.current

    // Pure GPU-composited entrance progress (0f -> 1f) so the sheet's measured height
    // never changes mid-open or mid-close (zero layout jumps or stuttering).
    val pillProgress = remember { Animatable(if (animationsRemoved) 1f else 0f) }
    val emblemProgress = remember { Animatable(if (animationsRemoved) 1f else 0f) }
    val titleProgress = remember { Animatable(if (animationsRemoved) 1f else 0f) }
    val messageProgress = remember { Animatable(if (animationsRemoved) 1f else 0f) }
    val actionsProgress = remember { Animatable(if (animationsRemoved) 1f else 0f) }

    LaunchedEffect(animationsRemoved) {
        if (animationsRemoved) {
            pillProgress.snapTo(1f)
            emblemProgress.snapTo(1f)
            titleProgress.snapTo(1f)
            messageProgress.snapTo(1f)
            actionsProgress.snapTo(1f)
            return@LaunchedEffect
        }
        val easeSpec = tween<Float>(durationMillis = 680, easing = NewYearSlowEaseOut)
        delay(120L)
        launch { pillProgress.animateTo(1f, easeSpec) }
        delay(70L)
        launch { emblemProgress.animateTo(1f, tween(durationMillis = 760, easing = NewYearSlowEaseOut)) }
        delay(80L)
        launch { titleProgress.animateTo(1f, easeSpec) }
        delay(70L)
        launch { messageProgress.animateTo(1f, easeSpec) }
        delay(70L)
        launch { actionsProgress.animateTo(1f, easeSpec) }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "new_year_ambient")
    val emblemFloatY by infiniteTransition.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "new_year_float_y"
    )
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "new_year_halo_rot"
    )
    val accentRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "new_year_accent_rot"
    )

    val cookie12Shape = MaterialShapes.Cookie12Sided.toShape()
    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val cookie4Shape = MaterialShapes.Cookie4Sided.toShape()
    val messageCardShape = remember { AbsoluteSmoothCornerShape(24.dp, 60) }

    val energyAuraActive = isEnergyAuraActive()
    val useEnergyPill = energyAuraActive && canRenderEnergyPillShader()
    val snowflakeTint = if (isDark) Color.White else colorScheme.primary

    SmoothModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surfaceContainerLow,
        slowAndSmooth = true,
        showEnergyAura = true,
        topPreviewContent = {
            NewYearFireworksSky(
                animationsRemoved = animationsRemoved,
                primaryColor = colorScheme.primary,
                tertiaryColor = colorScheme.tertiary,
                modifier = Modifier.fillMaxSize()
            )
        }
    ) {
        val smoothDismiss = LocalSmoothDismiss.current

        Box(modifier = Modifier.fillMaxWidth()) {
            // Falling crystalline snowflakes across the entire sheet backdrop
            FallingSnowflakesCanvas(
                snowflakeColor = snowflakeTint,
                animationsRemoved = animationsRemoved,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Clean Top-Left App Icon + "Happy New Year" Header (no pill)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp)
                        .graphicsLayer {
                            val p = pillProgress.value
                            alpha = p
                            translationY = (1f - p) * -10.dp.toPx()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(
                        painter = painterResource(R.drawable.pixelmusic_base_monochrome),
                        contentDescription = "PixelMusic",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Happy New Year",
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            lineHeight = 26.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 2. Centerpiece M3E Cookie12Sided + EnergyShaderStage + Waving Snowman Hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                        .graphicsLayer {
                            val p = emblemProgress.value
                            alpha = p
                            val s = 0.88f + 0.12f * p
                            scaleX = s
                            scaleY = s
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Main floating 2027 EnergyShader + Cookie12Sided emblem
                    Box(
                        modifier = Modifier
                            .size(190.dp)
                            .graphicsLayer {
                                translationY = if (animationsRemoved) 0f else emblemFloatY
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        EnergyShaderStage(
                            isGenerating = false,
                            modifier = Modifier.size(188.dp)
                        )

                        // Floating M3E Cookie4Sided sparkle accent (top-left)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 12.dp, y = 12.dp)
                                .size(30.dp)
                                .graphicsLayer {
                                    rotationZ = if (animationsRemoved) 0f else accentRotation
                                }
                                .clip(cookie4Shape)
                                .background(colorScheme.tertiaryContainer.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_auto_awesome_24),
                                contentDescription = null,
                                tint = colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        // Floating M3E Cookie9Sided music accent (top-right)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-10).dp, y = 20.dp)
                                .size(34.dp)
                                .graphicsLayer {
                                    rotationZ = if (animationsRemoved) 0f else -accentRotation * 0.7f
                                }
                                .clip(cookie9Shape)
                                .background(colorScheme.secondaryContainer.copy(alpha = 0.94f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_music_note_24),
                                contentDescription = null,
                                tint = colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Soft rotating outer M3E Cookie12Sided halo
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .graphicsLayer {
                                    rotationZ = if (animationsRemoved) 0f else haloRotation
                                }
                                .clip(cookie12Shape)
                                .background(colorScheme.primaryContainer.copy(alpha = 0.42f))
                        )

                        // Tappable centerpiece M3E Cookie12Sided badge (gentle one-wave-at-a-time Borealis)
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .clip(cookie12Shape)
                                .borealisTapOnInteract(
                                    durationMillis = 1950,
                                    waveTint = colorScheme.onPrimaryContainer
                                )
                                .background(colorScheme.primaryContainer)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedYearRolloverText(
                                currentYear = currentYear,
                                textColor = colorScheme.onPrimaryContainer,
                                sparkleColor = colorScheme.tertiary,
                                animationsRemoved = animationsRemoved
                            )
                        }
                    }

                    // Cozy animated waving Snowman nestled beside the 2027 emblem
                    AnimatedSnowman(
                        scarfColor = colorScheme.tertiary,
                        hatColor = if (isDark) Color(0xFF1F242D) else colorScheme.onSurface,
                        hatBandColor = colorScheme.primary,
                        snowColor = if (isDark) Color(0xFFF3F6FB) else Color.White,
                        snowOutlineColor = colorScheme.outlineVariant,
                        animationsRemoved = animationsRemoved,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-10).dp, y = (-6).dp)
                            .size(width = 74.dp, height = 88.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 3. Expressive Headline
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        val p = titleProgress.value
                        alpha = p
                        translationY = (1f - p) * 14.dp.toPx()
                    }
                ) {
                    Text(
                        text = "Happy New Year, $currentYear",
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 27.sp,
                            lineHeight = 33.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "A fresh chapter, a brand new soundtrack",
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 4. Heartfelt Message Card
                Surface(
                    shape = messageCardShape,
                    color = colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    contentColor = colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = messageProgress.value
                            alpha = p
                            translationY = (1f - p) * 16.dp.toPx()
                        }
                ) {
                    Text(
                        text = "Here's to a year of late-night discoveries, timeless favorites, and the songs that turn ordinary moments into memories. Thank you for making PixelMusic part of your everyday rhythm — may $currentYear bring you calm mornings, joyful nights, and music that moves you.",
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp
                        ),
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // 5. Primary Energy+Borealis CTA & Turn Off Button
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = actionsProgress.value
                            alpha = p
                            translationY = (1f - p) * 18.dp.toPx()
                        },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val ctaInteraction = remember { MutableInteractionSource() }
                    val ctaPressed by ctaInteraction.collectIsPressedAsState()
                    val ctaScale by animateFloatAsState(
                        targetValue = if (ctaPressed) 0.96f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.65f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "new_year_cta_scale"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .graphicsLayer {
                                scaleX = ctaScale
                                scaleY = ctaScale
                            }
                            .then(
                                if (useEnergyPill) {
                                    Modifier.createMyWidgetEnergyPill(
                                        enabled = true,
                                        cornerRadius = 28.dp,
                                        isDark = isDark
                                    )
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                smoothDismiss(null)
                            },
                            interactionSource = ctaInteraction,
                            shape = CircleShape,
                            color = if (useEnergyPill) Color.Transparent else colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .borealisTapOnInteract(
                                    durationMillis = 1950,
                                    waveTint = colorScheme.onPrimary
                                )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.rounded_auto_awesome_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Celebrate & Listen",
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            smoothDismiss { onTurnOff() }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                            contentColor = colorScheme.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .borealisTapOnInteract(
                                durationMillis = 1850,
                                waveTint = colorScheme.onSurfaceVariant
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Turn off New Year greeting",
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
