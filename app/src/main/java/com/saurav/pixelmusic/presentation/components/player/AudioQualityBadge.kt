package com.saurav.pixelmusic.presentation.components.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.service.player.LosslessUpgradeStatus
import com.saurav.pixelmusic.presentation.components.EnergyShaderNodeBadge
import com.saurav.pixelmusic.presentation.components.SmoothModalBottomSheet
import com.saurav.pixelmusic.presentation.components.canRenderEnergyPillShader
import com.saurav.pixelmusic.presentation.components.createMyWidgetEnergyPill
import com.saurav.pixelmusic.presentation.components.grainDissolveOnInteract
import com.saurav.pixelmusic.utils.AndroidVersionCompat
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.isActive

data class AudioQualityDetails(
    val label: String,
    val providerName: String? = null,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channelCount: Int? = null,
    val decoderName: String? = null,
    val decoderIsHardware: Boolean? = null,
    val audioSessionId: Int = 0,
    val outputRouteName: String? = null,
    val losslessSearchStatus: LosslessUpgradeStatus = LosslessUpgradeStatus.IDLE,
    val losslessSearchSource: String? = null,
    val losslessSearchFormat: String? = null,
    val isPlaying: Boolean = true,
    val canSwitchProvider: Boolean = false,
    val isSwitchingProvider: Boolean = false,
    val onSwitchProvider: ((String) -> Unit)? = null,
)

val LocalAudioQualityDetails = staticCompositionLocalOf<AudioQualityDetails?> { null }

private enum class AudioQualityTier { HI_RES, LOSSLESS, HIGH, STANDARD }

private fun detectAudioQualityTier(
    label: String,
    bitrateKbps: Int? = null,
    codec: String? = null,
    losslessSearchStatus: LosslessUpgradeStatus = LosslessUpgradeStatus.IDLE,
    bitDepth: Int? = null,
    sampleRateHz: Int? = null,
): AudioQualityTier {
    val combined = "${label.uppercase(Locale.US)} ${codec?.uppercase(Locale.US).orEmpty()}"
    val isLosslessCodec = losslessSearchStatus == LosslessUpgradeStatus.UPGRADED ||
        combined.contains("FLAC") ||
        combined.contains("ALAC") ||
        combined.contains("WAV") ||
        combined.contains("AIFF") ||
        combined.contains("APE") ||
        combined.contains("DSD") ||
        combined.contains("PCM") ||
        combined.contains("LOSSLESS")
    val isHiResSpec = (bitDepth != null && bitDepth >= 24) ||
        (sampleRateHz != null && sampleRateHz >= 88_200) ||
        combined.contains("24-BIT") ||
        combined.contains("32-BIT") ||
        combined.contains("88.2 KHZ") ||
        combined.contains("96 KHZ") ||
        combined.contains("96.0 KHZ") ||
        combined.contains("176.4 KHZ") ||
        combined.contains("192 KHZ") ||
        combined.contains("192.0 KHZ")
    val extractedKbps = bitrateKbps
        ?: Regex("""(\d{2,4})\s*KBPS""").find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()
    return when {
        isLosslessCodec && isHiResSpec -> AudioQualityTier.HI_RES
        isLosslessCodec -> AudioQualityTier.LOSSLESS
        extractedKbps != null && extractedKbps >= 250 -> AudioQualityTier.HIGH
        combined.contains("320 KBPS") || combined.contains("256 KBPS") -> AudioQualityTier.HIGH
        else -> AudioQualityTier.STANDARD
    }
}

private data class QualityPillDisplayState(
    val isLossless: Boolean,
    val isSearching: Boolean,
    val text: String,
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AudioQualityBadge(
    label: String?,
    contentColor: Color,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
) {
    val details = LocalAudioQualityDetails.current
    val haptics = LocalHapticFeedback.current
    var showDetailsSheet by remember { mutableStateOf(false) }
    var lastValidLabel by remember { mutableStateOf<String?>(null) }

    if (!label.isNullOrBlank()) {
        lastValidLabel = label
    }

    // Keep the badge & sheet alive across transient null labels during lossless stream swaps.
    val effectiveLabel = label?.takeIf { it.isNotBlank() }
        ?: lastValidLabel?.takeIf { showDetailsSheet || details != null }

    val safeLabel = effectiveLabel.orEmpty()
    val tier = remember(
        safeLabel,
        details?.bitrateKbps,
        details?.codec,
        details?.losslessSearchStatus,
        details?.bitDepth,
        details?.sampleRateHz,
    ) {
        detectAudioQualityTier(
            label = safeLabel,
            bitrateKbps = details?.bitrateKbps,
            codec = details?.codec,
            losslessSearchStatus = details?.losslessSearchStatus ?: LosslessUpgradeStatus.IDLE,
            bitDepth = details?.bitDepth,
            sampleRateHz = details?.sampleRateHz,
        )
    }
    val isLossless = tier == AudioQualityTier.HI_RES || tier == AudioQualityTier.LOSSLESS
    val isSearchingLossless = !isLossless && (
        details?.losslessSearchStatus == LosslessUpgradeStatus.SEARCHING ||
            details?.losslessSearchStatus == LosslessUpgradeStatus.BUFFERING
        )

    if (effectiveLabel != null) {
        val colorScheme = MaterialTheme.colorScheme
        val (targetBg, targetFg) = if (containerColor != null) {
            containerColor to contentColor
        } else if (isLossless) {
            contentColor.copy(alpha = 0.11f) to contentColor
        } else {
            when (tier) {
                AudioQualityTier.HIGH -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
                else -> colorScheme.surfaceContainerHighest to colorScheme.onSurfaceVariant
            }
        }
        val animatedBg by animateColorAsState(
            targetValue = targetBg,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            label = "quality_pill_bg",
        )
        val animatedFg by animateColorAsState(
            targetValue = targetFg,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            label = "quality_pill_fg",
        )

        val pillDisplay = remember(isLossless, tier, isSearchingLossless, effectiveLabel) {
            QualityPillDisplayState(
                isLossless = isLossless,
                isSearching = isSearchingLossless,
                text = when {
                    tier == AudioQualityTier.HI_RES -> "Hi-Res Lossless"
                    isLossless -> "Lossless"
                    else -> effectiveLabel
                },
            )
        }

        val pillShape = RoundedCornerShape(999.dp)
        Surface(
            modifier = modifier
                .clip(pillShape)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDetailsSheet = true
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showDetailsSheet = true
                    },
                )
                .semantics {
                    contentDescription = if (isLossless) "Lossless audio. Tap for audio pipeline details" else "$effectiveLabel. Tap for audio pipeline details"
                },
            shape = pillShape,
            color = animatedBg,
            contentColor = animatedFg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            AnimatedContent(
                targetState = pillDisplay,
                modifier = Modifier
                    .animateContentSize(animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                transitionSpec = {
                    (
                        fadeIn(animationSpec = tween(durationMillis = 360, delayMillis = 60, easing = FastOutSlowInEasing)) +
                            slideInVertically(animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)) { height -> height / 2 } +
                            scaleIn(animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing), initialScale = 0.92f)
                        ) togetherWith (
                        fadeOut(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                            slideOutVertically(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)) { height -> -height / 2 } +
                            scaleOut(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing), targetScale = 0.92f)
                        ) using SizeTransform(clip = false)
                },
                label = "quality_pill_morph",
            ) { state ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (state.isLossless) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lossless_wave),
                            contentDescription = null,
                            tint = animatedFg,
                            modifier = Modifier.size(width = 16.dp, height = 12.dp),
                        )
                        Text(
                            text = state.text,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                letterSpacing = 0.15.sp,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    } else {
                        if (state.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.5.dp,
                                color = animatedFg,
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.rounded_graphic_eq_24),
                                contentDescription = null,
                                tint = animatedFg,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = state.text,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.25.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (showDetailsSheet) {
        AudioQualityDetailsSheet(
            label = safeLabel.ifBlank { "Audio" },
            tier = tier,
            details = details,
            onDismiss = { showDetailsSheet = false },
        )
    }
}

private data class OutputHardwareInfo(
    val sampleRateHz: Int?,
    val framesPerBuffer: Int?,
    val deviceName: String,
    val routeName: String,
    val transportName: String,
)

private fun readOutputHardwareInfo(context: Context, routeOverride: String?): OutputHardwareInfo {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val outputRate = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.takeIf { it > 0 }
    val outputFrames = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()?.takeIf { it > 0 }

    val devices = am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
    val active = devices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
    }

    val (deviceName, routeName, transportBase) = when (active?.type) {
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> Triple(
            active.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB Audio Device",
            "USB DAC / Headset",
            "USB Audio Bus",
        )
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> Triple(
            "Wired Audio",
            "3.5mm / Wired Headphones",
            "Analog Audio Bus",
        )
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> Triple(
            active.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Device",
            "Bluetooth A2DP",
            "Bluetooth Audio Stack",
        )
        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && active?.type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                Triple(
                    active.productName?.toString()?.takeIf { it.isNotBlank() } ?: "LE Audio Device",
                    "Bluetooth LE Audio",
                    "BLE Audio Stack",
                )
            } else {
                Triple(
                    routeOverride?.takeIf { it.isNotBlank() } ?: "This Phone (${Build.MODEL})",
                    "Built-in speaker",
                    "Internal Audio Bus",
                )
            }
        }
    }

    val finalDeviceName = if (!routeOverride.isNullOrBlank() && active?.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) {
        routeOverride.removePrefix("Bluetooth · ").ifBlank { deviceName }
    } else {
        deviceName
    }

    val transportSuffix = listOfNotNull(
        outputRate?.let { formatKhz(it) },
        outputFrames?.let { "$it frames" },
    ).joinToString(" · ")
    val transportName = if (transportSuffix.isNotBlank()) {
        "$transportBase · $transportSuffix"
    } else {
        transportBase
    }

    return OutputHardwareInfo(
        sampleRateHz = outputRate,
        framesPerBuffer = outputFrames,
        deviceName = finalDeviceName,
        routeName = routeName,
        transportName = transportName,
    )
}

private fun formatKhz(hz: Int): String {
    val khz = hz / 1000.0
    return if (hz % 1000 == 0) {
        String.format(Locale.US, "%.0f kHz", khz)
    } else {
        String.format(Locale.US, "%.1f kHz", khz)
    }
}

private enum class PipelineNodeIcon { FILE, CHIP, SLIDERS, WAVE, SPEAKER }

private data class PipelineField(
    val label: String,
    val value: String,
)

private data class PipelineStage(
    val icon: PipelineNodeIcon,
    val title: String,
    val fields: List<PipelineField>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioQualityDetailsSheet(
    label: String,
    tier: AudioQualityTier,
    details: AudioQualityDetails?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val outputHw = remember(context, details?.outputRouteName) {
        readOutputHardwareInfo(context, details?.outputRouteName)
    }

    val isLossless = tier == AudioQualityTier.HI_RES || tier == AudioQualityTier.LOSSLESS
    val isHiRes = tier == AudioQualityTier.HI_RES ||
        (details?.bitDepth != null && details.bitDepth >= 24) ||
        (details?.sampleRateHz != null && details.sampleRateHz >= 88_200)

    val codecValue = details?.codec?.takeIf { it.isNotBlank() }
        ?: label.substringBefore("·").trim().takeIf { it.isNotBlank() }
        ?: if (isLossless) "FLAC" else "AUDIO"

    val isPoorMatch = !isLossless && details?.losslessSearchStatus == LosslessUpgradeStatus.POOR_MATCH
    val searchStatusText = if (!isLossless) {
        when (details?.losslessSearchStatus) {
            LosslessUpgradeStatus.SEARCHING -> "Searching for lossless…"
            LosslessUpgradeStatus.BUFFERING -> {
                val fmt = details.losslessSearchFormat?.takeIf { it.isNotBlank() } ?: "FLAC"
                val src = details.losslessSearchSource?.takeIf { it.isNotBlank() }
                if (src != null) "Buffering $fmt ($src)…" else "Buffering $fmt…"
            }
            LosslessUpgradeStatus.POOR_MATCH -> {
                val src = details.losslessSearchSource?.takeIf { it.isNotBlank() }
                if (src != null) {
                    "Lossless skipped ($src) — poor matches aren't accepted"
                } else {
                    "Lossless skipped — poor matches aren't accepted"
                }
            }
            else -> null
        }
    } else {
        null
    }

    val srcRate = details?.sampleRateHz?.takeIf { it > 0 }
    val dstRate = outputHw.sampleRateHz?.takeIf { it > 0 }
    val isDirectRateMatch = srcRate != null && dstRate != null && srcRate == dstRate
    val channelsValue = when (details?.channelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        null, 0 -> "Stereo"
        else -> "${details.channelCount} ch"
    }

    val trackInfoFields = remember(details, codecValue, srcRate, channelsValue, isLossless) {
        val rawProvider = details?.providerName?.takeIf { it.isNotBlank() } ?: "Local Storage"
        val displayProvider = if (rawProvider.equals("Muzo (Built-in)", ignoreCase = true)) {
            "Lossless Proxy"
        } else {
            rawProvider
        }
        buildList {
            add(PipelineField("Source", displayProvider))
            val formatBadge = when {
                isHiRes && isLossless -> "$codecValue (Hi-Res Lossless)"
                isLossless && details?.bitDepth == 16 && srcRate == 44_100 -> "$codecValue (CD Lossless)"
                isLossless -> "$codecValue (Lossless)"
                else -> codecValue
            }
            add(PipelineField("Format", formatBadge))
            srcRate?.let { add(PipelineField("Sample Rate", formatKhz(it))) }
            details?.bitDepth?.takeIf { it > 0 }?.let { add(PipelineField("Bit Depth", "$it-bit")) }
            details?.bitrateKbps?.takeIf { it > 0 && (!isLossless || it >= 400) }?.let {
                add(PipelineField("Bitrate", "$it kbps"))
            }
            add(PipelineField("Channels", channelsValue))
        }
    }

    val decoderFields = remember(details?.decoderName, details?.decoderIsHardware, details?.bitDepth, srcRate) {
        val decName = details?.decoderName?.takeIf { it.isNotBlank() }?.let { name ->
            val mode = if (details.decoderIsHardware == true) "Hardware" else "Software"
            "$name ($mode)"
        } ?: "ExoPlayer MediaCodec"
        val pcmBits = details?.bitDepth?.takeIf { it > 0 }?.let { "$it-bit" } ?: "Float32"
        val pcmRate = srcRate?.let { formatKhz(it) } ?: dstRate?.let { formatKhz(it) } ?: "48 kHz"
        listOf(
            PipelineField("Decoder Name", decName),
            PipelineField("Format", "PCM $pcmBits / $pcmRate"),
        )
    }

    val resamplerFields = remember(srcRate, dstRate, isDirectRateMatch) {
        val status = when {
            isDirectRateMatch -> "Passthrough (Direct ${formatKhz(dstRate)})"
            srcRate != null && dstRate != null -> "Resampled (${formatKhz(srcRate)} → ${formatKhz(dstRate)})"
            dstRate != null -> "Android Mixer (${formatKhz(dstRate)})"
            else -> "System Audio Mixer"
        }
        listOf(PipelineField("Status", status))
    }

    val dspFields = remember(details?.audioSessionId, isLossless, isDirectRateMatch) {
        val chain = if ((details?.audioSessionId ?: 0) > 0) {
            "Float32 DSP · Session #${details?.audioSessionId}"
        } else {
            "Bypassed (Flat)"
        }
        val bitExact = when {
            isLossless && isDirectRateMatch -> "Yes — Direct sample rate match"
            isLossless -> "No — downstream mixer resampling"
            else -> "No — lossy source stream"
        }
        listOf(
            PipelineField("DSP Chain", chain),
            PipelineField("Bit-Exact", bitExact),
        )
    }

    val outputFields = remember(outputHw) {
        listOf(
            PipelineField("Device Name", outputHw.deviceName),
            PipelineField("Route", outputHw.routeName),
            PipelineField("Transport", outputHw.transportName),
        )
    }

    val stages = remember(trackInfoFields, decoderFields, resamplerFields, dspFields, outputFields) {
        listOf(
            PipelineStage(PipelineNodeIcon.FILE, "TRACK INFO", trackInfoFields),
            PipelineStage(PipelineNodeIcon.CHIP, "DECODER", decoderFields),
            PipelineStage(PipelineNodeIcon.SLIDERS, "RESAMPLER", resamplerFields),
            PipelineStage(PipelineNodeIcon.WAVE, "DSP", dspFields),
            PipelineStage(PipelineNodeIcon.SPEAKER, "OUTPUT DEVICE", outputFields),
        )
    }

    SmoothModalBottomSheet(
        onDismissRequest = onDismiss,
        slowAndSmooth = true,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Audio Pipeline",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isLossless) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = codecValue,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (isLossless) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = "Live signal path, decoder to output",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (searchStatusText != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isPoorMatch) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isPoorMatch) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = searchStatusText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (isPoorMatch) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            maxLines = if (isPoorMatch) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                ) {
                    AudioPipelineTimeline(
                        stages = stages,
                        isPlaying = details?.isPlaying ?: true,
                        isLossless = isLossless,
                    )
                }
            }

            if (details?.canSwitchProvider == true && details.onSwitchProvider != null) {
                val activeProvider = details.providerName.orEmpty()
                val isOnJioSaavn = activeProvider.equals("JioSaavn", ignoreCase = true)
                val isOnYouTube = activeProvider.equals("YouTube Music", ignoreCase = true)
                val isSwitching = details.isSwitchingProvider
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Wrong stream? Change provider",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isSwitching) {
                                        "Searching exact match and reloading stream…"
                                    } else {
                                        "Re-search this track on YouTube Music or JioSaavn"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSwitching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                onClick = { details.onSwitchProvider.invoke("youtube_music") },
                                enabled = !isSwitching,
                                shape = RoundedCornerShape(16.dp),
                                color = if (isOnYouTube) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (isOnYouTube) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isOnYouTube) "YouTube Music · Active" else "YouTube Music",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = GoogleSansRounded,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                }
                            }
                            Surface(
                                onClick = { details.onSwitchProvider.invoke("jiosaavn") },
                                enabled = !isSwitching,
                                shape = RoundedCornerShape(16.dp),
                                color = if (isOnJioSaavn) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (isOnJioSaavn) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isOnJioSaavn) "JioSaavn · Active" else "JioSaavn",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = GoogleSansRounded,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val isDarkSheet = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val useEnergyDonePill = canRenderEnergyPillShader()
            val doneFallbackContainer by animateColorAsState(
                targetValue = if (isLossless) {
                    MaterialTheme.colorScheme.primary
                } else if (isDarkSheet) {
                    Color(0xFFF2F2F2)
                } else {
                    Color(0xFF1A1A1A)
                },
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                label = "pipelineDoneContainer",
            )
            val doneContentColor by animateColorAsState(
                targetValue = if (isLossless) {
                    MaterialTheme.colorScheme.onPrimary
                } else if (isDarkSheet) {
                    Color(0xFF141414)
                } else {
                    Color.White
                },
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                label = "pipelineDoneContent",
            )
            Surface(
                onClick = onDismiss,
                shape = RoundedCornerShape(28.dp),
                color = if (useEnergyDonePill) Color.Transparent else doneFallbackContainer,
                contentColor = doneContentColor,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .then(
                        if (AndroidVersionCompat.supportsInteractiveAgslButtonEffects) {
                            Modifier.createMyWidgetEnergyPill(
                                enabled = true,
                                cornerRadius = 28.dp,
                                spread = 32.dp,
                                isDark = isDarkSheet,
                                useColor = isLossless,
                            )
                        } else {
                            Modifier
                        }
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioPipelineTimeline(
    stages: List<PipelineStage>,
    isPlaying: Boolean,
    isLossless: Boolean,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val isLight = colorScheme.surfaceContainerLow.luminance() > 0.5f
    val accentColor = colorScheme.primary
    val glowColor by animateColorAsState(
        targetValue = if (isLossless) {
            if (isLight) accentColor else Color.White
        } else {
            if (isLight) Color(0xFF424242) else Color(0xFFE0E0E0)
        },
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "pipelineGlowColor",
    )
    val baseInkColor = if (isLight) Color.Black else Color.White

    val reduceMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
    val flowActive = isPlaying && !reduceMotion
    val flowAlphaState = animateFloatAsState(
        targetValue = if (flowActive) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (flowActive) 300 else 200,
            easing = if (flowActive) LinearOutSlowInEasing else FastOutLinearInEasing,
        ),
        label = "pipelineFlowAlpha",
    )

    val density = LocalDensity.current
    val nodeSizeDp = 42.dp
    val nodeSizePx = with(density) { nodeSizeDp.toPx() }
    val nodeRadiusPx = nodeSizePx / 2f
    val segmentInsetPx = nodeRadiusPx - with(density) { 1.dp.toPx() }
    val lineXPx = nodeRadiusPx
    val pulseRadiusPx = with(density) { 20.dp.toPx() }
    val touchLeadPx = with(density) { 6.dp.toPx() }

    val glyphColor by animateColorAsState(
        targetValue = if (isLossless) {
            if (isLight) colorScheme.onPrimary else colorScheme.onPrimaryContainer
        } else {
            if (isLight) Color(0xFF1A1A1A) else Color(0xFFF5F5F5)
        },
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "pipelineGlyphColor",
    )
    val glyphKnobCenterColor by animateColorAsState(
        targetValue = if (isLossless) {
            colorScheme.primary
        } else {
            if (isLight) Color(0xFFFFFFFF) else Color(0xFF262626)
        },
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "pipelineGlyphKnobCenter",
    )

    val nodeWindowCenterYs = remember(stages.size) {
        mutableStateListOf<Float>().apply { repeat(stages.size) { add(Float.NaN) } }
    }
    val nodeTouchCounts = remember(stages.size) {
        mutableStateListOf<Int>().apply { repeat(stages.size) { add(0) } }
    }
    var containerWindowTopY by remember { mutableFloatStateOf(Float.NaN) }

    val flowPhase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(flowActive, reduceMotion, stages.size) {
        if (!flowActive || reduceMotion) {
            flowPhase.floatValue = 0f
            return@LaunchedEffect
        }
        flowPhase.floatValue = 0f
        val anim = Animatable(0f, visibilityThreshold = 0.005f)
        val touchedInCycle = BooleanArray(stages.size)
        while (isActive) {
            touchedInCycle.fill(false)
            anim.snapTo(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 4800,
                    easing = LinearEasing,
                ),
            ) {
                flowPhase.floatValue = value
                val topY = containerWindowTopY
                if (value <= 0.85f && !topY.isNaN() && stages.size >= 2 &&
                    nodeWindowCenterYs.none { it.isNaN() }
                ) {
                    val firstNodeY = nodeWindowCenterYs[0] - topY
                    val lastNodeY = nodeWindowCenterYs[stages.lastIndex] - topY
                    val spanY = lastNodeY - firstNodeY
                    if (spanY > 0f) {
                        val travelY = firstNodeY + (value / 0.85f).coerceIn(0f, 1f) * spanY
                        for (i in stages.indices) {
                            if (!touchedInCycle[i] && travelY >= (nodeWindowCenterYs[i] - topY) - touchLeadPx) {
                                touchedInCycle[i] = true
                                nodeTouchCounts[i] = nodeTouchCounts[i] + 1
                            }
                        }
                    }
                }
            }
        }
    }

    val nodePulse: (Int) -> Float = remember(flowAlphaState, flowPhase, nodeWindowCenterYs, pulseRadiusPx) {
        { index ->
            val alpha = flowAlphaState.value
            val phase = flowPhase.floatValue
            val topY = containerWindowTopY
            if (alpha <= 0.001f || topY.isNaN() || stages.size < 2 ||
                nodeWindowCenterYs.any { it.isNaN() }
            ) {
                0f
            } else {
                val firstNodeY = nodeWindowCenterYs[0] - topY
                val lastNodeY = nodeWindowCenterYs[stages.lastIndex] - topY
                val spanY = lastNodeY - firstNodeY
                if (spanY <= 0f) {
                    0f
                } else {
                    val travelY = if (phase <= 0.85f) {
                        firstNodeY + (phase / 0.85f).coerceIn(0f, 1f) * spanY
                    } else {
                        lastNodeY
                    }
                    val targetY = nodeWindowCenterYs[index] - topY
                    val dist = abs(travelY - targetY)
                    if (dist > pulseRadiusPx) {
                        0f
                    } else {
                        val bell = (0.5f - cos((1f - dist / pulseRadiusPx) * PI.toFloat()) * 0.5f)
                            .coerceIn(0f, 1f)
                        val endFade = if (index == stages.lastIndex && phase > 0.85f) {
                            if (phase >= 0.95f) 0f else 1f - (phase - 0.85f) / 0.1f
                        } else {
                            1f
                        }
                        (bell * endFade * alpha).coerceIn(0f, 1f)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val y = coords.positionInWindow().y
                if (containerWindowTopY.isNaN() || abs(containerWindowTopY - y) > 0.5f) {
                    containerWindowTopY = y
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val topY = containerWindowTopY
            if (stages.size < 2 || topY.isNaN() || nodeWindowCenterYs.any { it.isNaN() }) {
                return@Canvas
            }
            val centers = List(stages.size) { i -> nodeWindowCenterYs[i] - topY }
            val firstY = centers.first()
            val lastY = centers.last()
            val spanY = lastY - firstY
            if (spanY <= 0f) return@Canvas

            val flowAlpha = flowAlphaState.value
            val phase = flowPhase.floatValue

            // Base connector line segments between circular nodes.
            val baseLineAlpha = if (flowAlpha > 0f) 0.22f + flowAlpha * 0.08f else 0.18f
            val baseStrokePx = 2.dp.toPx()
            val ambientStrokePx = 4.5.dp.toPx()
            for (i in 0 until centers.lastIndex) {
                val segStart = centers[i] + segmentInsetPx
                val segEnd = centers[i + 1] - segmentInsetPx
                if (segEnd > segStart) {
                    drawLine(
                        color = baseInkColor.copy(alpha = baseLineAlpha),
                        start = Offset(lineXPx, segStart),
                        end = Offset(lineXPx, segEnd),
                        strokeWidth = baseStrokePx,
                    )
                    if (flowAlpha > 0f) {
                        drawLine(
                            color = glowColor.copy(alpha = flowAlpha * 0.08f),
                            start = Offset(lineXPx, segStart),
                            end = Offset(lineXPx, segEnd),
                            strokeWidth = ambientStrokePx,
                        )
                    }
                }
            }

            // Traveling comet pulse along the connector segments.
            if (flowAlpha > 0f && phase <= 0.95f) {
                val phaseFade = if (phase <= 0.85f) {
                    1f
                } else {
                    (1f - (phase - 0.85f) / 0.1f).coerceIn(0f, 1f)
                }
                val cometAlpha = phaseFade * flowAlpha
                if (cometAlpha > 0.01f) {
                    val pulseY = firstY + (phase / 0.85f).coerceIn(0f, 1f) * spanY
                    val gradTop = pulseY - 38.dp.toPx()
                    val gradBottom = pulseY + 8.dp.toPx()
                    val outerStrokePx = 6.dp.toPx()
                    val coreStrokePx = 2.25.dp.toPx()
                    val headGlowRadiusPx = 7.dp.toPx()
                    val headDotRadiusPx = 1.75.dp.toPx()
                    for (i in 0 until centers.lastIndex) {
                        val segStart = centers[i] + segmentInsetPx
                        val segEnd = centers[i + 1] - segmentInsetPx
                        if (segEnd <= segStart) continue
                        val drawStart = max(segStart, gradTop)
                        val drawEnd = min(segEnd, gradBottom)
                        if (drawEnd <= drawStart) continue

                        drawLine(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.6f to glowColor.copy(alpha = cometAlpha * 0.18f),
                                0.88f to glowColor.copy(alpha = cometAlpha * 0.38f),
                                1f to Color.Transparent,
                                startY = gradTop,
                                endY = gradBottom,
                            ),
                            start = Offset(lineXPx, drawStart),
                            end = Offset(lineXPx, drawEnd),
                            strokeWidth = outerStrokePx,
                        )
                        drawLine(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.5f to Color.White.copy(alpha = cometAlpha * 0.55f),
                                0.86f to Color.White.copy(alpha = cometAlpha * 0.98f),
                                1f to Color.Transparent,
                                startY = gradTop,
                                endY = gradBottom,
                            ),
                            start = Offset(lineXPx, drawStart),
                            end = Offset(lineXPx, drawEnd),
                            strokeWidth = coreStrokePx,
                        )
                        if (pulseY in segStart..segEnd) {
                            val headCenter = Offset(lineXPx, pulseY)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glowColor.copy(alpha = cometAlpha * 0.45f),
                                        Color.Transparent,
                                    ),
                                    center = headCenter,
                                    radius = headGlowRadiusPx,
                                ),
                                radius = headGlowRadiusPx,
                                center = headCenter,
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = cometAlpha * 0.98f),
                                radius = headDotRadiusPx,
                                center = headCenter,
                            )
                        }
                    }
                }
            }

        }

        Column {
            stages.forEachIndexed { index, stage ->
                Row(Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .width(nodeSizeDp)
                            .onGloballyPositioned { coords ->
                                val centerY = coords.positionInWindow().y + nodeRadiusPx
                                if (nodeWindowCenterYs[index].isNaN() ||
                                    abs(nodeWindowCenterYs[index] - centerY) > 0.5f
                                ) {
                                    nodeWindowCenterYs[index] = centerY
                                }
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        EnergyShaderNodeBadge(
                            nodeIndex = index,
                            touchCount = nodeTouchCounts[index],
                            pulse = { nodePulse(index) },
                            useColor = isLossless,
                            modifier = Modifier.size(nodeSizeDp),
                        ) {
                            PipelineNodeGlyph(
                                icon = stage.icon,
                                color = glyphColor,
                                knobCenterColor = glyphKnobCenterColor,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        alpha = (0.88f + nodePulse(index) * 0.12f).coerceIn(0f, 1f)
                                    },
                            )
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (index == stages.lastIndex) 2.dp else 18.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stage.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                            ),
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .graphicsLayer {
                                    alpha = (0.65f + nodePulse(index) * 0.32f).coerceIn(0f, 1f)
                                },
                        )
                        stage.fields.forEach { field ->
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Normal,
                                        )
                                    ) {
                                        append("${field.label}: ")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    ) {
                                        append(field.value)
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PipelineNodeGlyph(
    icon: PipelineNodeIcon,
    color: Color,
    knobCenterColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        when (icon) {
            PipelineNodeIcon.FILE -> {
                val left = w * 0.24f
                val right = w * 0.76f
                val top = h * 0.10f
                val bottom = h * 0.90f
                val fold = w * 0.20f
                drawLine(color, Offset(left, top), Offset(right - fold, top), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(right - fold, top), Offset(right, top + fold), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(right, top + fold), Offset(right, bottom), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(right, bottom), Offset(left, bottom), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(left, bottom), Offset(left, top), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(left + w * 0.12f, h * 0.48f), Offset(right - w * 0.12f, h * 0.48f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(left + w * 0.12f, h * 0.66f), Offset(right - w * 0.12f, h * 0.66f), stroke.width, StrokeCap.Round)
            }
            PipelineNodeIcon.CHIP -> {
                val inset = w * 0.26f
                drawRect(
                    color = color,
                    topLeft = Offset(inset, inset),
                    size = Size(w - inset * 2, h - inset * 2),
                    style = stroke,
                )
                drawRect(
                    color = color,
                    topLeft = Offset(w * 0.42f, h * 0.42f),
                    size = Size(w * 0.16f, h * 0.16f),
                    style = stroke,
                )
                val pinPositions = listOf(0.36f, 0.5f, 0.64f)
                pinPositions.forEach { p ->
                    drawLine(color, Offset(w * p, h * 0.10f), Offset(w * p, inset), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(w * p, h - inset), Offset(w * p, h * 0.90f), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(w * 0.10f, h * p), Offset(inset, h * p), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(w - inset, h * p), Offset(w * 0.90f, h * p), stroke.width, StrokeCap.Round)
                }
            }
            PipelineNodeIcon.SLIDERS -> {
                val rows = listOf(0.28f to 0.68f, 0.50f to 0.36f, 0.72f to 0.58f)
                rows.forEach { (yFrac, knobFrac) ->
                    val y = h * yFrac
                    drawLine(color, Offset(w * 0.14f, y), Offset(w * 0.86f, y), stroke.width, StrokeCap.Round)
                    drawCircle(color, radius = w * 0.10f, center = Offset(w * knobFrac, y))
                    drawCircle(knobCenterColor, radius = w * 0.045f, center = Offset(w * knobFrac, y))
                }
            }
            PipelineNodeIcon.WAVE -> {
                val heights = listOf(0.30f, 0.58f, 0.92f, 0.58f, 0.30f)
                heights.forEachIndexed { i, frac ->
                    val x = w * (0.18f + i * 0.16f)
                    val half = h * frac / 2f
                    drawLine(
                        color,
                        Offset(x, h / 2f - half),
                        Offset(x, h / 2f + half),
                        stroke.width * 1.15f,
                        StrokeCap.Round,
                    )
                }
            }
            PipelineNodeIcon.SPEAKER -> {
                val cy = h / 2f
                drawLine(color, Offset(w * 0.14f, cy - h * 0.14f), Offset(w * 0.34f, cy - h * 0.14f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.34f, cy - h * 0.14f), Offset(w * 0.58f, cy - h * 0.34f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, cy - h * 0.34f), Offset(w * 0.58f, cy + h * 0.34f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, cy + h * 0.34f), Offset(w * 0.34f, cy + h * 0.14f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.34f, cy + h * 0.14f), Offset(w * 0.14f, cy + h * 0.14f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.14f, cy + h * 0.14f), Offset(w * 0.14f, cy - h * 0.14f), stroke.width, StrokeCap.Round)
                drawArc(
                    color = color,
                    startAngle = -52f,
                    sweepAngle = 104f,
                    useCenter = false,
                    topLeft = Offset(w * 0.52f, cy - h * 0.26f),
                    size = Size(w * 0.34f, h * 0.52f),
                    style = stroke,
                )
                drawArc(
                    color = color,
                    startAngle = -52f,
                    sweepAngle = 104f,
                    useCenter = false,
                    topLeft = Offset(w * 0.60f, cy - h * 0.38f),
                    size = Size(w * 0.34f, h * 0.76f),
                    style = stroke,
                )
            }
        }
    }
}
