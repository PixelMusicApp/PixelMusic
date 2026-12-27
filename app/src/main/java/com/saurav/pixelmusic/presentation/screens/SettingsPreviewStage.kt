package com.saurav.pixelmusic.presentation.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.preferences.AiGenerationAnimationStyle
import com.saurav.pixelmusic.data.preferences.AppBackgroundStyle
import com.saurav.pixelmusic.data.preferences.LaunchTab
import com.saurav.pixelmusic.data.preferences.LibraryNavigationMode
import com.saurav.pixelmusic.data.preferences.PlayerDesignStyle
import com.saurav.pixelmusic.data.preferences.ThemePreference
import com.saurav.pixelmusic.lyrics.PixelMusicLyricsStyle
import com.saurav.pixelmusic.presentation.components.AiLibraryIndicatorsAnimation
import com.saurav.pixelmusic.presentation.components.EnergyShaderStage
import com.saurav.pixelmusic.presentation.components.ThinkingOrb
import com.saurav.pixelmusic.presentation.components.ThinkingOrbState
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlin.math.sin

/**
 * Unframed live floating preview of the chosen Blob Animation Style.
 */
@Composable
fun BlobAnimationStylePreview(
    styleKey: String,
    heroArtworkUris: List<String> = emptyList()
) {
    val style = runCatching { AiGenerationAnimationStyle.valueOf(styleKey) }
        .getOrDefault(AiGenerationAnimationStyle.DEFAULT)

    when (style) {
        AiGenerationAnimationStyle.THINKING_ORBS -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(220.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color(0xFFD8E6FF).copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.5f
                        )
                    )
                }
                ThinkingOrb(
                    state = ThinkingOrbState.COMPOSING,
                    size = 192.dp,
                    speed = 1.15,
                    appearProgress = 1f,
                    inkColor = Color.White,
                    paperColor = Color(0xFF2B2D38)
                )
            }
        }

        AiGenerationAnimationStyle.ENERGY_SHADER -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(228.dp)
            ) {
                EnergyShaderStage(
                    isGenerating = true,
                    isSuccess = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        AiGenerationAnimationStyle.DEFAULT -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                AiLibraryIndicatorsAnimation(
                    isGenerating = true,
                    isSuccess = false,
                    heroArtworkUris = heroArtworkUris,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Compact miniature Now Playing preview showing Album Art vs. System Dynamic theme colors.
 */
@Composable
fun PlayerThemePreview(
    themeKey: String,
    songTitle: String,
    artistName: String,
    albumArtUri: String?
) {
    val isAlbumTheme = themeKey == ThemePreference.ALBUM_ART
    val scheme = MaterialTheme.colorScheme
    val cardBg = if (isAlbumTheme) Color(0xFF3E241C) else scheme.surfaceContainerHigh
    val cardOnBg = if (isAlbumTheme) Color(0xFFFFEDE6) else scheme.onSurface
    val cardSub = if (isAlbumTheme) Color(0xFFFFD6C7).copy(alpha = 0.78f) else scheme.onSurfaceVariant
    val playBg = if (isAlbumTheme) Color(0xFFFFB59D) else scheme.primary
    val playFg = if (isAlbumTheme) Color(0xFF561F0E) else scheme.onPrimary
    val chipBg = if (isAlbumTheme) Color(0xFF5B3529) else scheme.secondaryContainer

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(216.dp)
            .height(276.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            PreviewArtworkBox(
                albumArtUri = albumArtUri,
                modifier = Modifier
                    .size(128.dp)
                    .clip(RoundedCornerShape(20.dp))
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = songTitle,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = cardOnBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artistName,
                    fontSize = 11.sp,
                    color = cardSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Mini scrubber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(cardOnBg.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.58f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(playBg)
                )
            }

            // Mini controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(chipBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_skip_previous_filled_24),
                        contentDescription = null,
                        tint = cardOnBg,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(playBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                        contentDescription = null,
                        tint = playFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(chipBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_skip_next_filled_24),
                        contentDescription = null,
                        tint = cardOnBg,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Miniature Now Playing layout preview that morphs live across all PlayerDesignStyle options.
 */
@Composable
fun PlayerDesignStylePreview(
    styleKey: String,
    songTitle: String,
    artistName: String,
    albumArtUri: String?
) {
    val style = runCatching { PlayerDesignStyle.valueOf(styleKey) }
        .getOrDefault(PlayerDesignStyle.DEFAULT)
    val scheme = MaterialTheme.colorScheme

    Surface(
        color = scheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(206.dp)
            .height(292.dp)
    ) {
        when (style) {
            PlayerDesignStyle.IMMERSIVE -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    PreviewArtworkBox(
                        albumArtUri = albumArtUri,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Black.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = songTitle,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artistName,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MiniPlayerControlStrip(
                            playBg = Color.White,
                            playFg = Color.Black,
                            sideBg = Color.White.copy(alpha = 0.22f),
                            sideFg = Color.White
                        )
                    }
                }
            }

            PlayerDesignStyle.IMMERSIVE_EXTENDED -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    PreviewArtworkBox(
                        albumArtUri = albumArtUri,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.62f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.45f to Color.Transparent,
                                    0.64f to scheme.surfaceContainerHigh,
                                    1.0f to scheme.surfaceContainerHigh
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = songTitle,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artistName,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MiniPlayerControlStrip(
                            playBg = scheme.primary,
                            playFg = scheme.onPrimary,
                            sideBg = scheme.secondaryContainer,
                            sideFg = scheme.onSecondaryContainer
                        )
                    }
                }
            }

            PlayerDesignStyle.COMPLEX -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PreviewArtworkBox(
                            albumArtUri = albumArtUri,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = songTitle,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artistName,
                                fontSize = 10.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Mini waveform bars
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val heights = listOf(0.35f, 0.7f, 0.95f, 0.5f, 0.85f, 0.6f, 0.9f, 0.45f, 0.75f, 0.4f, 0.65f, 0.3f, 0.55f, 0.8f)
                        heights.forEachIndexed { idx, frac ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(frac)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx < 8) scheme.primary else scheme.onSurface.copy(alpha = 0.18f)
                                    )
                            )
                        }
                    }

                    // Compact action chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(scheme.surfaceContainerHighest)
                            )
                        }
                    }

                    MiniPlayerControlStrip(
                        playBg = scheme.primary,
                        playFg = scheme.onPrimary,
                        sideBg = scheme.secondaryContainer,
                        sideFg = scheme.onSecondaryContainer
                    )
                }
            }

            PlayerDesignStyle.PILLARS -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    PreviewArtworkBox(
                        albumArtUri = albumArtUri,
                        modifier = Modifier
                            .width(114.dp)
                            .height(152.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = songTitle,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artistName,
                            fontSize = 10.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MiniPlayerControlStrip(
                        playBg = scheme.primary,
                        playFg = scheme.onPrimary,
                        sideBg = scheme.secondaryContainer,
                        sideFg = scheme.onSecondaryContainer
                    )
                }
            }

            PlayerDesignStyle.EXPRESSIVE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    PreviewArtworkBox(
                        albumArtUri = albumArtUri,
                        modifier = Modifier
                            .size(134.dp)
                            .clip(CircleShape)
                    )
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = songTitle,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artistName,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(scheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(scheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_skip_next_filled_24),
                                contentDescription = null,
                                tint = scheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            PlayerDesignStyle.LYRIC_STAGE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreviewArtworkBox(
                            albumArtUri = albumArtUri,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = songTitle,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artistName,
                                fontSize = 10.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "Under the starlight",
                            fontSize = 12.sp,
                            color = scheme.onSurface.copy(alpha = 0.36f),
                            maxLines = 1
                        )
                        Text(
                            text = "Every beat feels alive",
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = scheme.primary,
                            maxLines = 2,
                            lineHeight = 19.sp
                        )
                        Text(
                            text = "Dancing through the night",
                            fontSize = 12.sp,
                            color = scheme.onSurface.copy(alpha = 0.42f),
                            maxLines = 1
                        )
                    }

                    MiniPlayerControlStrip(
                        playBg = scheme.primary,
                        playFg = scheme.onPrimary,
                        sideBg = scheme.secondaryContainer,
                        sideFg = scheme.onSecondaryContainer
                    )
                }
            }

            else -> {
                // DEFAULT
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    PreviewArtworkBox(
                        albumArtUri = albumArtUri,
                        modifier = Modifier
                            .size(134.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = songTitle,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artistName,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MiniPlayerControlStrip(
                        playBg = scheme.primary,
                        playFg = scheme.onPrimary,
                        sideBg = scheme.secondaryContainer,
                        sideFg = scheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

/**
 * Miniature Home screen preview for Background Wallpaper styles.
 */
@Composable
fun BackgroundWallpaperPreview(
    styleKey: String,
    albumArtUri: String?
) {
    val style = runCatching { AppBackgroundStyle.valueOf(styleKey) }
        .getOrDefault(AppBackgroundStyle.DEFAULT)
    val scheme = MaterialTheme.colorScheme

    Surface(
        color = scheme.surface,
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(196.dp)
            .height(256.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Top-half background style representation
            when (style) {
                AppBackgroundStyle.DEFAULT -> Unit
                AppBackgroundStyle.GRADIENT_BLUR -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.58f)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        scheme.primary.copy(alpha = 0.45f),
                                        scheme.tertiaryContainer.copy(alpha = 0.25f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
                AppBackgroundStyle.MUSIC_NOTES -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.58f)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        scheme.primaryContainer.copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_music_note_24),
                            contentDescription = null,
                            tint = scheme.primary.copy(alpha = 0.28f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 18.dp, end = 16.dp)
                                .size(34.dp)
                        )
                        Icon(
                            painter = painterResource(R.drawable.rounded_music_note_24),
                            contentDescription = null,
                            tint = scheme.tertiary.copy(alpha = 0.24f),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 24.dp, top = 12.dp)
                                .size(24.dp)
                        )
                    }
                }
                AppBackgroundStyle.LIVE_BLUR -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.60f)
                    ) {
                        PreviewArtworkBox(
                            albumArtUri = albumArtUri,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.55f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            scheme.surface.copy(alpha = 0.7f),
                                            scheme.surface
                                        )
                                    )
                                )
                        )
                    }
                }
                AppBackgroundStyle.CUSTOM -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.56f)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        scheme.secondary.copy(alpha = 0.45f),
                                        scheme.primary.copy(alpha = 0.35f),
                                        Color.Transparent
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_imagesmode_24),
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            // Minimal Home screen skeleton over the background
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(74.dp)
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.85f))
                    )
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(scheme.primary)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(scheme.surfaceContainerHigh)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(scheme.primaryContainer)
                    )
                }
            }
        }
    }
}

/**
 * Live continuously animated Lyrics Style preview card.
 */
@Composable
fun LyricsStylePreview(styleKey: String) {
    val style = PixelMusicLyricsStyle.fromName(styleKey)
    val scheme = MaterialTheme.colorScheme
    val infinite = rememberInfiniteTransition(label = "lyricsPreview")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lyricsPhase"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lyricsPulse"
    )

    Surface(
        color = Color(0xFF1A1820),
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(268.dp)
            .height(184.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (style.shaded) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val glowX = size.width * (0.2f + 0.6f * phase)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                scheme.primary.copy(alpha = 0.28f + 0.14f * pulse),
                                Color.Transparent
                            ),
                            center = Offset(glowX, size.height * 0.5f),
                            radius = size.width * 0.52f
                        )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "Lost inside the melody",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.34f),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(10.dp))

                val words = listOf("Every", "note", "glows", "bright")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    words.forEachIndexed { idx, word ->
                        val wordStart = idx / words.size.toFloat()
                        val local = ((phase - wordStart) * words.size.toFloat()).coerceIn(0f, 1f)
                        val liftY = when (style) {
                            PixelMusicLyricsStyle.MOTION, PixelMusicLyricsStyle.BORING -> -6f * local
                            PixelMusicLyricsStyle.LEGACY -> -5f * sin((phase * 6.283f) - idx * 0.9f)
                            else -> 0f
                        }
                        val wordScale = when (style) {
                            PixelMusicLyricsStyle.PIXELMUSIC -> 1.04f + 0.04f * pulse
                            PixelMusicLyricsStyle.MOTION -> 1f + 0.06f * local
                            else -> 1f
                        }
                        val wordAlpha = when (style) {
                            PixelMusicLyricsStyle.PIXELMUSIC -> 1f
                            else -> 0.42f + 0.58f * local
                        }
                        Text(
                            text = word,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White.copy(alpha = wordAlpha),
                            modifier = Modifier.graphicsLayer {
                                translationY = liftY
                                scaleX = wordScale
                                scaleY = wordScale
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Echoing into the night",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.40f),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Miniature Library header preview comparing Tab Row vs. Compact Pill navigation.
 */
@Composable
fun LibraryNavigationPreview(modeKey: String) {
    val isCompact = modeKey == LibraryNavigationMode.COMPACT_PILL
    val scheme = MaterialTheme.colorScheme

    Surface(
        color = scheme.surfaceContainerHigh,
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(256.dp)
            .height(142.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (isCompact) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = scheme.primary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Playlists ▾",
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = scheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Library",
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = scheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Songs" to false, "Albums" to false, "Playlists" to true).forEach { (tab, active) ->
                            Surface(
                                color = if (active) scheme.primary else scheme.surfaceContainerHighest,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = tab,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.surfaceContainerHighest)
                    )
                }
            }
        }
    }
}

/**
 * Floating miniature navigation pill showing which tab opens on launch.
 */
@Composable
fun DefaultTabPreview(tabKey: String) {
    val scheme = MaterialTheme.colorScheme
    val tabs = listOf(
        Triple(LaunchTab.HOME, "Home", R.drawable.rounded_home_24),
        Triple(LaunchTab.EXPLORE, "Explore", R.drawable.rounded_album_24),
        Triple(LaunchTab.LIBRARY, "Library", R.drawable.rounded_library_music_24),
        Triple(LaunchTab.SEARCH, "Search", R.drawable.rounded_search_24)
    )

    Surface(
        color = scheme.primary,
        shape = CircleShape,
        shadowElevation = 10.dp,
        modifier = Modifier.padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (key, label, iconRes) ->
                val active = key == tabKey
                Surface(
                    color = if (active) scheme.surface else Color.Transparent,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (active) 14.dp else 10.dp,
                            vertical = 10.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (active) scheme.primary else scheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        if (active) {
                            Text(
                                text = label,
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = scheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewArtworkBox(
    albumArtUri: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    Color(0xFFEFB8C8),
                    Color(0xFF7D5FC2),
                    Color(0xFF21005D)
                )
            )
        )
    ) {
        if (!albumArtUri.isNullOrBlank()) {
            AsyncImage(
                model = albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MiniPlayerControlStrip(
    playBg: Color,
    playFg: Color,
    sideBg: Color,
    sideFg: Color,
    height: Dp = 34.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(height)
                .clip(CircleShape)
                .background(sideBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.rounded_skip_previous_filled_24),
                contentDescription = null,
                tint = sideFg,
                modifier = Modifier.size(16.dp)
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(playBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.rounded_play_arrow_filled_24),
                contentDescription = null,
                tint = playFg,
                modifier = Modifier.size(18.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(height)
                .clip(CircleShape)
                .background(sideBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.rounded_skip_next_filled_24),
                contentDescription = null,
                tint = sideFg,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
