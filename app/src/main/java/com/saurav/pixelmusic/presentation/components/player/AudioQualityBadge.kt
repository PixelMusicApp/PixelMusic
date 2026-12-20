package com.saurav.pixelmusic.presentation.components.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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
import com.saurav.pixelmusic.presentation.components.SmoothModalBottomSheet
import com.saurav.pixelmusic.presentation.components.grainDissolveContainer
import com.saurav.pixelmusic.presentation.components.grainDissolveOnInteract
import com.saurav.pixelmusic.presentation.components.rememberGrainDissolveController
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlinx.coroutines.delay
import java.util.Locale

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

private data class PipelineField(
    val label: String,
    val value: String,
)

private data class PipelineStage(
    val title: String,
    @DrawableRes val iconRes: Int,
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
        buildList {
            add(PipelineField("Source", details?.providerName?.takeIf { it.isNotBlank() } ?: "Local Storage"))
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
            PipelineStage("TRACK INFO", R.drawable.ic_pipeline_track, trackInfoFields),
            PipelineStage("DECODER", R.drawable.ic_pipeline_decoder, decoderFields),
            PipelineStage("RESAMPLER", R.drawable.ic_pipeline_resampler, resamplerFields),
            PipelineStage("DSP", R.drawable.ic_pipeline_dsp, dspFields),
            PipelineStage("OUTPUT DEVICE", R.drawable.ic_pipeline_output, outputFields),
        )
    }

    // Step smoothly through each pipeline stage and launch PixelMusic's AGSL Grain Dissolve wave
    // from the active stage icon across the Audio Pipeline card.
    val grainController = rememberGrainDissolveController()
    var activeStageIndex by remember { mutableIntStateOf(0) }
    val stageOriginYNorm = remember { floatArrayOf(0.11f, 0.34f, 0.52f, 0.69f, 0.87f) }
    LaunchedEffect(stages.size) {
        delay(220L)
        while (true) {
            for (idx in stages.indices) {
                activeStageIndex = idx
                val yNorm = stageOriginYNorm.getOrElse(idx) { (idx + 0.5f) / stages.size.toFloat() }
                grainController.trigger(Offset(0.10f, yNorm))
                delay(1350L)
            }
        }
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
            // Centered Header matching Audio Pipeline layout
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

            // Live lossless upgrade status banner when searching/buffering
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

            // 5-Stage Animated Pipeline Card with PixelMusic Grain Dissolve wave
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .grainDissolveContainer(
                        controller = grainController,
                        durationMillis = 1550,
                        intensity = 0.95f,
                        surfaceWaveTint = MaterialTheme.colorScheme.primary,
                    ),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                ) {
                    stages.forEachIndexed { index, stage ->
                        AudioPipelineStageRow(
                            stage = stage,
                            isActive = index == activeStageIndex,
                            isPassed = index < activeStageIndex,
                            isLast = index == stages.lastIndex,
                        )
                    }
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
private fun AudioPipelineStageRow(
    stage: PipelineStage,
    isActive: Boolean,
    isPassed: Boolean,
    isLast: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val iconScale by animateFloatAsState(
        targetValue = if (isActive) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pipeline_icon_scale",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isActive -> colorScheme.primary
            isPassed -> colorScheme.primary.copy(alpha = 0.72f)
            else -> colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        },
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "pipeline_icon_tint",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isActive) 0.22f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "pipeline_icon_glow",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "pipeline_title_color",
    )
    val connectorFill by animateFloatAsState(
        targetValue = if (isPassed || isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "pipeline_connector_fill",
    )

    val railBaseColor = colorScheme.outlineVariant.copy(alpha = 0.35f)
    val railActiveColor = colorScheme.primary.copy(alpha = 0.65f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Clean borderless icon with soft ambient radial glow + smooth cascading rail
        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colorScheme.primary.copy(alpha = glowAlpha),
                                Color.Transparent,
                            )
                        ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(stage.iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                )
            }

            if (!isLast) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 5.dp)
                        .width(1.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.verticalGradient(
                                0f to if (connectorFill > 0.05f) railActiveColor else railBaseColor,
                                connectorFill.coerceIn(0.01f, 0.99f) to if (isActive) railActiveColor.copy(alpha = 0.45f) else if (isPassed) railActiveColor else railBaseColor,
                                1f to if (isPassed) railActiveColor else railBaseColor,
                            )
                        )
                )
            }
        }

        // Right stage heading + key/value metadata rows
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = stage.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = titleColor,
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
                                fontWeight = FontWeight.Medium,
                            )
                        ) {
                            append(field.value)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 18.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
