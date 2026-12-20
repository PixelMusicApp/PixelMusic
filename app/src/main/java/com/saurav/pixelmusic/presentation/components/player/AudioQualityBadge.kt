package com.saurav.pixelmusic.presentation.components.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.service.player.LosslessUpgradeStatus
import com.saurav.pixelmusic.presentation.components.SmoothModalBottomSheet
import com.saurav.pixelmusic.presentation.components.grainDissolveOnInteract
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AudioQualityBadge(
    label: String,
    contentColor: Color,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
) {
    val details = LocalAudioQualityDetails.current
    val tier = remember(
        label,
        details?.bitrateKbps,
        details?.codec,
        details?.losslessSearchStatus,
        details?.bitDepth,
        details?.sampleRateHz,
    ) {
        detectAudioQualityTier(
            label = label,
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
    val haptics = LocalHapticFeedback.current
    var showDetailsSheet by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val (resolvedBg, resolvedFg) = if (containerColor != null) {
        containerColor to contentColor
    } else if (isLossless) {
        contentColor.copy(alpha = 0.11f) to contentColor
    } else {
        when (tier) {
            AudioQualityTier.HIGH -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
            else -> colorScheme.surfaceContainerHighest to colorScheme.onSurfaceVariant
        }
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
                contentDescription = if (isLossless) "Lossless audio. Tap for audio pipeline details" else "$label. Tap for audio pipeline details"
            },
        shape = pillShape,
        color = resolvedBg,
        contentColor = resolvedFg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isLossless) {
                Icon(
                    painter = painterResource(R.drawable.ic_lossless_wave),
                    contentDescription = null,
                    tint = resolvedFg,
                    modifier = Modifier.size(width = 16.dp, height = 12.dp),
                )
                Text(
                    text = if (tier == AudioQualityTier.HI_RES) "Hi-Res Lossless" else "Lossless",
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
                if (isSearchingLossless) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(10.dp),
                        strokeWidth = 1.5.dp,
                        color = resolvedFg,
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.rounded_graphic_eq_24),
                        contentDescription = null,
                        tint = resolvedFg,
                        modifier = Modifier.size(12.dp),
                    )
                }
                Text(
                    text = label,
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

    if (showDetailsSheet) {
        AudioQualityDetailsSheet(
            label = label,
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

    val searchStatusText = if (!isLossless) {
        when (details?.losslessSearchStatus) {
            LosslessUpgradeStatus.SEARCHING -> "Searching for lossless…"
            LosslessUpgradeStatus.BUFFERING -> {
                val fmt = details.losslessSearchFormat?.takeIf { it.isNotBlank() } ?: "FLAC"
                val src = details.losslessSearchSource?.takeIf { it.isNotBlank() }
                if (src != null) "Buffering $fmt ($src)…" else "Buffering $fmt…"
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
            isDirectRateMatch && dstRate != null -> "Passthrough (Direct ${formatKhz(dstRate)})"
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

    // Intro: vertical line draws slowly & smoothly top -> bottom on open.
    val smoothEaseOut = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        intro.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2500, easing = smoothEaseOut),
        )
    }

    // Signal dot: glides slowly down the pipeline with a soft comet trail once intro finishes.
    val infinite = rememberInfiniteTransition(label = "audio_pipeline_signal")
    val signalProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "audio_pipeline_signal_progress",
    )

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
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = searchStatusText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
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
                        introProgress = intro.value,
                        signalProgress = signalProgress,
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .grainDissolveOnInteract(
                        durationMillis = 1050,
                        intensity = 0.9f,
                        waveTint = MaterialTheme.colorScheme.primary,
                    ),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun AudioPipelineTimeline(
    stages: List<PipelineStage>,
    introProgress: Float,
    signalProgress: Float,
) {
    val colorScheme = MaterialTheme.colorScheme
    val lineTrackColor = colorScheme.outlineVariant.copy(alpha = 0.55f)
    val accentColor = colorScheme.onSurface
    val signalColor = colorScheme.primary
    val nodeFillColor = colorScheme.surfaceContainerLowest
    val nodeStrokeColor = colorScheme.outlineVariant
    val nodeIconColor = colorScheme.onSurface

    val smoothEaseOut = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val density = LocalDensity.current
    val nodeSizePx = with(density) { 38.dp.toPx() }
    val lineXPx = with(density) { 19.dp.toPx() }
    val cometTrailPx = with(density) { 52.dp.toPx() }

    val nodeCenters = remember(stages.size) {
        mutableStateListOf<Float>().apply { repeat(stages.size) { add(-1f) } }
    }
    var containerWindowTopY by remember { mutableFloatStateOf(0f) }

    val firstY = nodeCenters.firstOrNull { it >= 0f } ?: 0f
    val lastY = nodeCenters.lastOrNull { it >= 0f } ?: 0f
    val span = (lastY - firstY).coerceAtLeast(1f)
    val measured = nodeCenters.all { it >= 0f } && stages.size > 1 && lastY > firstY

    fun fractionOf(index: Int): Float =
        if (measured) ((nodeCenters[index] - firstY) / span).coerceIn(0f, 1f)
        else if (stages.size <= 1) 0f else index.toFloat() / (stages.size - 1)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                containerWindowTopY = coords.positionInWindow().y
            },
    ) {
        if (measured) {
            Canvas(Modifier.matchParentSize()) {
                val x = lineXPx
                drawLine(
                    color = lineTrackColor,
                    start = Offset(x, firstY),
                    end = Offset(x, lastY),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                )
                val drawnEnd = firstY + span * introProgress
                if (drawnEnd > firstY) {
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor, signalColor),
                            startY = firstY,
                            endY = lastY,
                        ),
                        start = Offset(x, firstY),
                        end = Offset(x, drawnEnd),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round,
                    )
                }
                if (introProgress >= 1f) {
                    val edgeFade = (minOf(signalProgress / 0.10f, (1f - signalProgress) / 0.10f)).coerceIn(0f, 1f)
                    val dotY = firstY + span * signalProgress
                    val trailStartY = (dotY - cometTrailPx).coerceAtLeast(firstY)
                    if (dotY > trailStartY) {
                        drawLine(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    signalColor.copy(alpha = 0.28f * edgeFade),
                                    signalColor.copy(alpha = 0.72f * edgeFade),
                                ),
                                startY = trailStartY,
                                endY = dotY,
                            ),
                            start = Offset(x, trailStartY),
                            end = Offset(x, dotY),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round,
                        )
                    }
                    drawCircle(
                        color = signalColor.copy(alpha = 0.18f * edgeFade),
                        radius = 13f,
                        center = Offset(x, dotY),
                    )
                    drawCircle(
                        color = signalColor.copy(alpha = 0.42f * edgeFade),
                        radius = 7.5f,
                        center = Offset(x, dotY),
                    )
                    drawCircle(
                        color = nodeFillColor.copy(alpha = 0.96f * edgeFade),
                        radius = 4.2f,
                        center = Offset(x, dotY),
                    )
                }
            }
        }

        Column {
            stages.forEachIndexed { index, stage ->
                val threshold = fractionOf(index)
                val reached = introProgress >= threshold

                val nodeScale by animateFloatAsState(
                    targetValue = if (reached) 1f else 0.90f,
                    animationSpec = tween(durationMillis = 680, easing = smoothEaseOut),
                    label = "nodeScale$index",
                )
                val nodeAlpha by animateFloatAsState(
                    targetValue = if (reached) 1f else 0f,
                    animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
                    label = "nodeAlpha$index",
                )
                val textProgress by animateFloatAsState(
                    targetValue = if (reached) 1f else 0f,
                    animationSpec = tween(durationMillis = 720, delayMillis = 120, easing = smoothEaseOut),
                    label = "textProgress$index",
                )
                val rawPulse = if (introProgress >= 1f) {
                    val distance = abs(signalProgress - threshold)
                    (1f - (distance / 0.11f)).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val pulse = rawPulse * rawPulse * (3f - 2f * rawPulse)
                val activeBorderColor = lerp(nodeStrokeColor, signalColor, pulse)
                val activeIconColor = lerp(nodeIconColor, signalColor, pulse)
                val activeTitleColor = lerp(colorScheme.onSurfaceVariant, signalColor, pulse)

                Row(Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .onGloballyPositioned { coords ->
                                val centerY = (coords.positionInWindow().y - containerWindowTopY) + nodeSizePx / 2f
                                if (centerY >= 0f && abs(nodeCenters[index] - centerY) > 0.5f) {
                                    nodeCenters[index] = centerY
                                }
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .scale(nodeScale * (1f + 0.05f * pulse))
                                .alpha(nodeAlpha)
                                .clip(CircleShape)
                                .background(nodeFillColor)
                                .border(
                                    width = (1f + 0.8f * pulse).dp,
                                    color = activeBorderColor,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            PipelineNodeGlyph(
                                icon = stage.icon,
                                color = activeIconColor,
                                knobCenterColor = nodeFillColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(textProgress)
                            .offset {
                                IntOffset(
                                    x = ((1f - textProgress) * 14f).roundToInt(),
                                    y = 0,
                                )
                            }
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
                            color = activeTitleColor,
                            modifier = Modifier.padding(bottom = 2.dp),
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
