@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.saurav.pixelmusic.presentation.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.DrawableCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.saurav.pixelmusic.R
import androidx.palette.graphics.Palette
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.saurav.pixelmusic.data.stats.PlaybackStatsRepository.SongPlaybackSummary
import com.saurav.pixelmusic.data.stats.PlaybackStatsRepository.WrappedSummary
import com.saurav.pixelmusic.data.wrapped.WrappedColorSource
import com.saurav.pixelmusic.data.wrapped.WrappedStoryKind
import com.saurav.pixelmusic.presentation.components.ExpressiveGroupedCardSpacing
import com.saurav.pixelmusic.presentation.components.SmartImage
import com.saurav.pixelmusic.presentation.components.expressiveGroupedCardShape
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.presentation.viewmodel.WrappedViewModel
import com.saurav.pixelmusic.ui.theme.FontSettings
import com.saurav.pixelmusic.utils.CustomFontManager
import com.saurav.pixelmusic.utils.formatListeningDurationCompact
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Emil Kowalski's strong ease-out and ease-in-out curves for deliberate UI motion
private val WrappedEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
private val WrappedEaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

@Composable
private fun rememberReducedMotion(): Boolean =
    com.saurav.pixelmusic.utils.AppAnimationManager.isAnimationsRemoved

private enum class WrappedSlide(val headerTitle: String) {
    INTRO("Intro"),
    MINUTES("Minutes listened"),
    TOP_SONG_3("#3 Top song"),
    TOP_SONG_2("#2 Top song"),
    TOP_SONG("#1 Top song"),
    TOP_SONGS("Top songs"),
    ARTIST_DECK("Artist cards"),
    ARTIST_QUIZ("Guess who"),
    TOP_ARTISTS("Top artists"),
    TOP_ALBUMS("Top albums"),
    GENRES("Genres"),
    CLOCK("Listening clock"),
    HABITS("Habits"),
    DISCOVERY("Discovery"),
    OBSESSION("Obsession"),
    MILESTONES("Milestones"),
    PERSONALITY("Listening personality"),
    PLAYLIST_REVEAL("Your playlist"),
    SUMMARY("Summary")
}

private data class SlidePalette(
    val background: Color,
    val onBackground: Color,
    val pillBg: Color,
    val onPill: Color,
    val cardBg: Color,
    val onCard: Color,
    val accent: Color,
    val blobColor: Color
)

@Composable
private fun slidePaletteFor(slide: WrappedSlide): SlidePalette {
    val cs = MaterialTheme.colorScheme
    return when (slide) {
        WrappedSlide.INTRO -> SlidePalette(
            background = Color(0xFFB7C472),
            onBackground = Color(0xFF1F2705),
            pillBg = Color(0xFF2E380B),
            onPill = Color(0xFFE9F5A6),
            cardBg = Color(0xFF2E380B),
            onCard = Color(0xFFE9F5A6),
            accent = Color(0xFF2E380B),
            blobColor = Color(0xFF9EAD56).copy(alpha = 0.55f)
        )
        WrappedSlide.MINUTES -> SlidePalette(
            background = Color(0xFF1F4D3F),
            onBackground = Color(0xFFCFF4E4),
            pillBg = Color(0xFFCFF4E4),
            onPill = Color(0xFF0E3328),
            cardBg = Color(0xFF2C6050),
            onCard = Color(0xFFCFF4E4),
            accent = Color(0xFFA8E6CE),
            blobColor = Color(0xFF2B6150).copy(alpha = 0.6f)
        )
        WrappedSlide.TOP_SONG_3 -> SlidePalette(
            background = Color(0xFF2B2440),
            onBackground = Color(0xFFEDE4FF),
            pillBg = Color(0xFFD5BFFF),
            onPill = Color(0xFF22183B),
            cardBg = Color(0xFF3E345C),
            onCard = Color(0xFFEDE4FF),
            accent = Color(0xFFD5BFFF),
            blobColor = Color(0xFF433763).copy(alpha = 0.58f)
        )
        WrappedSlide.TOP_SONG_2 -> SlidePalette(
            background = Color(0xFF3B2438),
            onBackground = Color(0xFFFFE4F5),
            pillBg = Color(0xFFFFBBE4),
            onPill = Color(0xFF38142C),
            cardBg = Color(0xFF52324E),
            onCard = Color(0xFFFFE4F5),
            accent = Color(0xFFFFBBE4),
            blobColor = Color(0xFF5A3755).copy(alpha = 0.58f)
        )
        WrappedSlide.TOP_SONG -> SlidePalette(
            background = Color(0xFFE9E9DF),
            onBackground = Color(0xFF1E2216),
            pillBg = Color(0xFF474E31),
            onPill = Color(0xFFF3F4E7),
            cardBg = Color(0xFF474E31),
            onCard = Color(0xFFF3F4E7),
            accent = Color(0xFF474E31),
            blobColor = Color(0xFFD9DBD0).copy(alpha = 0.7f)
        )
        WrappedSlide.TOP_SONGS -> SlidePalette(
            background = Color(0xFF4C5910),
            onBackground = Color(0xFFF3F8C8),
            pillBg = Color(0xFFDDE88E),
            onPill = Color(0xFF222A04),
            cardBg = Color(0xFFDDE88E),
            onCard = Color(0xFF222A04),
            accent = Color(0xFFDDE88E),
            blobColor = Color(0xFF5D6C17).copy(alpha = 0.6f)
        )
        WrappedSlide.ARTIST_DECK -> SlidePalette(
            background = Color(0xFF1E222B),
            onBackground = Color(0xFFE7ECF8),
            pillBg = Color(0xFFC5D5FF),
            onPill = Color(0xFF14213D),
            cardBg = Color(0xFF2B3140),
            onCard = Color(0xFFE7ECF8),
            accent = Color(0xFFC5D5FF),
            blobColor = Color(0xFF31384A).copy(alpha = 0.58f)
        )
        WrappedSlide.ARTIST_QUIZ -> SlidePalette(
            background = Color(0xFF282B4A),
            onBackground = Color(0xFFE7EAFF),
            pillBg = Color(0xFFC5CCFF),
            onPill = Color(0xFF171A36),
            cardBg = Color(0xFF393E68),
            onCard = Color(0xFFE7EAFF),
            accent = Color(0xFFC5CCFF),
            blobColor = Color(0xFF3E4370).copy(alpha = 0.56f)
        )
        WrappedSlide.TOP_ARTISTS -> SlidePalette(
            background = Color(0xFFC8CCB1),
            onBackground = Color(0xFF1E2211),
            pillBg = Color(0xFF4B5233),
            onPill = Color(0xFFF2F5DE),
            cardBg = Color(0xFF3E4528),
            onCard = Color(0xFFF2F5DE),
            accent = Color(0xFF1F240D),
            blobColor = Color(0xFFB7BCA0).copy(alpha = 0.6f)
        )
        WrappedSlide.TOP_ALBUMS -> SlidePalette(
            background = Color(0xFF555E3D),
            onBackground = Color(0xFFF4F6E6),
            pillBg = Color(0xFFD9E3B2),
            onPill = Color(0xFF242B12),
            cardBg = Color(0xFF3A4227),
            onCard = Color(0xFFF4F6E6),
            accent = Color(0xFFD9E3B2),
            blobColor = Color(0xFF67724B).copy(alpha = 0.55f)
        )
        WrappedSlide.GENRES -> SlidePalette(
            background = Color(0xFF9AD3C0),
            onBackground = Color(0xFF0A2E24),
            pillBg = Color(0xFF0E3A2D),
            onPill = Color(0xFFCFF5E7),
            cardBg = Color(0xFF0E3A2D),
            onCard = Color(0xFFCFF5E7),
            accent = Color(0xFF0E3A2D),
            blobColor = Color(0xFF81C2AC).copy(alpha = 0.55f)
        )
        WrappedSlide.CLOCK -> SlidePalette(
            background = Color(0xFF3A3C2E),
            onBackground = Color(0xFFF1F2E4),
            pillBg = Color(0xFF4B4E3C),
            onPill = Color(0xFFF1F2E4),
            cardBg = Color(0xFF535643),
            onCard = Color(0xFFF1F2E4),
            accent = Color(0xFFF1F2E4),
            blobColor = Color(0xFF4B4E3C).copy(alpha = 0.5f)
        )
        WrappedSlide.HABITS -> SlidePalette(
            background = Color(0xFF49580B),
            onBackground = Color(0xFFF2F7C5),
            pillBg = Color(0xFFDCE88B),
            onPill = Color(0xFF212902),
            cardBg = Color(0xFF596A13),
            onCard = Color(0xFFF2F7C5),
            accent = Color(0xFFDCE88B),
            blobColor = Color(0xFF5B6E10).copy(alpha = 0.55f)
        )
        WrappedSlide.DISCOVERY -> SlidePalette(
            background = Color(0xFF173D4A),
            onBackground = Color(0xFFD5F4FF),
            pillBg = Color(0xFF9BE5FF),
            onPill = Color(0xFF0A2A36),
            cardBg = Color(0xFF235262),
            onCard = Color(0xFFD5F4FF),
            accent = Color(0xFF9BE5FF),
            blobColor = Color(0xFF235667).copy(alpha = 0.58f)
        )
        WrappedSlide.OBSESSION -> SlidePalette(
            background = Color(0xFF4A1F31),
            onBackground = Color(0xFFFFDFE9),
            pillBg = Color(0xFFFFB2CE),
            onPill = Color(0xFF3A0E22),
            cardBg = Color(0xFF632B42),
            onCard = Color(0xFFFFDFE9),
            accent = Color(0xFFFFB2CE),
            blobColor = Color(0xFF692D46).copy(alpha = 0.58f)
        )
        WrappedSlide.MILESTONES -> SlidePalette(
            background = Color(0xFF4A2E2B),
            onBackground = Color(0xFFFFE5E0),
            pillBg = Color(0xFFFFCFC7),
            onPill = Color(0xFF3D1C18),
            cardBg = Color(0xFF623D39),
            onCard = Color(0xFFFFE5E0),
            accent = Color(0xFFFFCFC7),
            blobColor = Color(0xFF663F3A).copy(alpha = 0.55f)
        )
        WrappedSlide.PERSONALITY -> SlidePalette(
            background = Color(0xFF5A5D3B),
            onBackground = Color(0xFFF5F6E4),
            pillBg = Color(0xFF6F734B),
            onPill = Color(0xFFF5F6E4),
            cardBg = Color(0xFFE7E8CC),
            onCard = Color(0xFF282B13),
            accent = Color(0xFFE7E8CC),
            blobColor = Color(0xFF6A6D47).copy(alpha = 0.55f)
        )
        WrappedSlide.PLAYLIST_REVEAL -> SlidePalette(
            background = Color(0xFF1F384A),
            onBackground = Color(0xFFDDF1FF),
            pillBg = Color(0xFFB3DFFF),
            onPill = Color(0xFF0E2636),
            cardBg = Color(0xFF2C4D64),
            onCard = Color(0xFFDDF1FF),
            accent = Color(0xFFB3DFFF),
            blobColor = Color(0xFF2C4E66).copy(alpha = 0.58f)
        )
        WrappedSlide.SUMMARY -> SlidePalette(
            background = lerp(Color(0xFFE8E9DC), cs.surface, 0.12f),
            onBackground = Color(0xFF1F2217),
            pillBg = Color(0xFF2C2F23),
            onPill = Color(0xFFF4F5E8),
            cardBg = Color(0xFF2C2F23),
            onCard = Color(0xFFF4F5E8),
            accent = Color(0xFF3E4528),
            blobColor = Color(0xFFD7D9CA).copy(alpha = 0.7f)
        )
    }
}

private fun WrappedSlide.toStoryKind(): WrappedStoryKind? = when (this) {
    WrappedSlide.INTRO -> WrappedStoryKind.INTRO
    WrappedSlide.MINUTES -> WrappedStoryKind.MINUTES
    WrappedSlide.TOP_SONG -> WrappedStoryKind.TOP_SONG
    WrappedSlide.TOP_SONGS -> WrappedStoryKind.TOP_SONGS
    WrappedSlide.TOP_ARTISTS -> WrappedStoryKind.TOP_ARTISTS
    WrappedSlide.TOP_ALBUMS -> WrappedStoryKind.TOP_ALBUMS
    WrappedSlide.GENRES -> WrappedStoryKind.GENRES
    WrappedSlide.CLOCK -> WrappedStoryKind.CLOCK
    WrappedSlide.HABITS -> WrappedStoryKind.HABITS
    WrappedSlide.DISCOVERY -> WrappedStoryKind.DISCOVERY
    WrappedSlide.OBSESSION -> WrappedStoryKind.OBSESSION
    WrappedSlide.PERSONALITY -> WrappedStoryKind.PERSONALITY
    WrappedSlide.SUMMARY -> WrappedStoryKind.SUMMARY
    else -> null
}

@Composable
fun WrappedScreen(
    navController: NavController,
    playerViewModel: PlayerViewModel,
    initialYear: Int? = null,
    initialPeriodId: String? = null,
    wrappedViewModel: WrappedViewModel = hiltViewModel()
) {
    val uiState by wrappedViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slides = remember(
        uiState.summary?.quizArtistOptions,
        uiState.summary?.topSongs,
        uiState.summary?.obsessionSong,
        uiState.settings.disabledStories
    ) {
        val hasQuiz = (uiState.summary?.quizArtistOptions?.size ?: 0) >= 2
        val songCount = uiState.summary?.topSongs?.size ?: 0
        val hasObsession = uiState.summary?.obsessionSong != null
        val filtered = WrappedSlide.entries.filter { slide ->
            val kindEnabled = slide.toStoryKind()?.let { kind ->
                uiState.settings.isStoryEnabled(kind)
            } ?: true
            if (!kindEnabled) return@filter false
            when (slide) {
                WrappedSlide.ARTIST_QUIZ -> hasQuiz
                WrappedSlide.TOP_SONG_3 -> songCount >= 3
                WrappedSlide.TOP_SONG_2 -> songCount >= 2
                WrappedSlide.OBSESSION -> hasObsession
                else -> true
            }
        }
        filtered.ifEmpty { listOf(WrappedSlide.INTRO, WrappedSlide.SUMMARY) }
    }
    val pagerState = rememberPagerState(pageCount = { slides.size })

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        // Pause main player so Wrapped's isolated soundtrack never overlaps active playback
        if (playerViewModel.stablePlayerState.value.isPlaying) {
            playerViewModel.playPause()
        }
    }

    LaunchedEffect(initialYear, initialPeriodId) {
        wrappedViewModel.load(initialYear = initialYear, initialPeriodId = initialPeriodId)
    }

    // Pause Wrapped audio when app goes to background and release cleanly on exit
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wrappedViewModel.onLifecycleBackgrounded()
                Lifecycle.Event.ON_START -> wrappedViewModel.onLifecycleForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            wrappedViewModel.releasePreviewPlayer()
        }
    }

    // Continuous shuffled soundtrack of most-listened & recently played tracks with smooth crossfades
    // Completely isolated from MiniPlayer and Now Playing screen!
    LaunchedEffect(uiState.summary?.periodId, uiState.settings.playMusic) {
        val summary = uiState.summary ?: return@LaunchedEffect
        if (uiState.settings.playMusic) {
            wrappedViewModel.startWrappedSoundtrack(summary)
        } else {
            wrappedViewModel.stopBackgroundHighlight()
        }
    }

    LaunchedEffect(pagerState.settledPage, uiState.summary, uiState.settings.playMusic) {
        if (!uiState.settings.playMusic) return@LaunchedEffect
        val summary = uiState.summary ?: return@LaunchedEffect
        val settledSlide = slides.getOrNull(pagerState.settledPage) ?: return@LaunchedEffect
        when (settledSlide) {
            WrappedSlide.TOP_SONG_3 -> summary.topSongs.getOrNull(2)?.let { wrappedViewModel.playHighlightSong(it) }
            WrappedSlide.TOP_SONG_2 -> summary.topSongs.getOrNull(1)?.let { wrappedViewModel.playHighlightSong(it) }
            WrappedSlide.TOP_SONG -> summary.topSongs.getOrNull(0)?.let { wrappedViewModel.playHighlightSong(it) }
            WrappedSlide.OBSESSION -> summary.obsessionSong?.let { wrappedViewModel.playHighlightSong(it) }
            else -> if (pagerState.settledPage > 0) wrappedViewModel.onWrappedPageBrowsed()
        }
    }

    val reducedMotion = rememberReducedMotion()
    // Extract vibrant accent color from #1 song artwork when TOP_SONG_ARTWORK color source is enabled
    var artworkAccentColor by remember { mutableStateOf<Color?>(null) }
    val topArtworkUri = uiState.summary?.topSongs?.firstOrNull()?.albumArtUri
    LaunchedEffect(uiState.settings.colorSource, topArtworkUri) {
        if (uiState.settings.colorSource != WrappedColorSource.TOP_SONG_ARTWORK || topArtworkUri.isNullOrBlank()) {
            artworkAccentColor = null
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(topArtworkUri)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
                val bmp = result.image.toBitmap()
                val pal = Palette.from(bmp).generate()
                val argb = pal.getVibrantColor(pal.getMutedColor(pal.getDominantColor(0)))
                if (argb != 0) Color(argb) else null
            }.getOrNull()
        }
        artworkAccentColor = extracted
    }

    // Hold-to-pause state + Share preview sheet state matching base.apk z0c.l / d69.r
    var isHoldingToPause by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    // Optional auto-advance story timer when enabled in Hub Settings (pauses while holding)
    val autoAdvanceProgress = remember { Animatable(0f) }
    val canAutoAdvance = uiState.settings.autoAdvance && (uiState.summary?.totalPlayCount ?: 0) > 0 && pagerState.currentPage < slides.lastIndex
    LaunchedEffect(canAutoAdvance, pagerState.settledPage) {
        autoAdvanceProgress.snapTo(0f)
    }
    LaunchedEffect(canAutoAdvance, pagerState.settledPage, isHoldingToPause) {
        if (!canAutoAdvance || isHoldingToPause) return@LaunchedEffect
        val remaining = (1f - autoAdvanceProgress.value).coerceIn(0f, 1f)
        if (remaining <= 0f) return@LaunchedEffect
        autoAdvanceProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = (6_500f * remaining).roundToInt().coerceAtLeast(1), easing = LinearEasing)
        )
        if (!isHoldingToPause && pagerState.currentPage < slides.lastIndex) {
            pagerState.animateScrollToPage(
                page = pagerState.currentPage + 1,
                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420, easing = WrappedEaseInOut)
            )
        }
    }

    val safePage = pagerState.currentPage.coerceIn(0, slides.lastIndex)
    val currentSlide = slides[safePage]
    val basePalette = slidePaletteFor(currentSlide)
    val palette = remember(basePalette, artworkAccentColor, uiState.settings.colorSource) {
        val art = artworkAccentColor
        if (uiState.settings.colorSource == WrappedColorSource.TOP_SONG_ARTWORK && art != null) {
            basePalette.copy(
                background = lerp(basePalette.background, art, 0.34f),
                blobColor = lerp(basePalette.blobColor, art, 0.42f)
            )
        } else {
            basePalette
        }
    }
    val colorAnimDuration = if (reducedMotion) 180 else 420
    val animatedBg by animateColorAsState(
        targetValue = palette.background,
        animationSpec = tween(durationMillis = colorAnimDuration, easing = WrappedEaseOut),
        label = "wrapped_bg"
    )
    val animatedOnBg by animateColorAsState(
        targetValue = palette.onBackground,
        animationSpec = tween(durationMillis = colorAnimDuration, easing = WrappedEaseOut),
        label = "wrapped_on_bg"
    )
    val animatedBlobColor by animateColorAsState(
        targetValue = palette.blobColor,
        animationSpec = tween(durationMillis = colorAnimDuration, easing = WrappedEaseOut),
        label = "wrapped_blob_color"
    )
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pageCaptureLayer = rememberGraphicsLayer()
    var isCapturingCard by remember { mutableStateOf(false) }
    var isSavingImage by remember { mutableStateOf(false) }
    var capturedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val nowPlayingTitle = uiState.activeTrackTitle
    val nowPlayingArt = remember(uiState.activeHighlightSongId, uiState.summary) {
        val activeId = uiState.activeHighlightSongId ?: return@remember null
        uiState.summary?.topSongs?.firstOrNull { it.songId == activeId }?.albumArtUri
            ?: uiState.summary?.topSongs?.firstOrNull()?.albumArtUri
    }
    val showPill = !nowPlayingTitle.isNullOrBlank() && uiState.settings.playMusic && currentSlide != WrappedSlide.SUMMARY
    val animatedLiveBottomPadding by animateDpAsState(
        targetValue = if (showPill) navBarBottom + 88.dp else navBarBottom + 18.dp,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 240, easing = WrappedEaseOut),
        label = "wrapped_slide_bottom_clearance"
    )
    val slideBottomPadding = if (isCapturingCard) navBarBottom + 58.dp else animatedLiveBottomPadding

    suspend fun captureCurrentSlideBitmap(): Bitmap? {
        isCapturingCard = true
        return try {
            // Wait two frames so Compose recomposes cleanly (hiding interactive buttons & showing watermark)
            withFrameNanos { }
            withFrameNanos { }
            val raw = pageCaptureLayer.toImageBitmap().asAndroidBitmap()
            if (raw.config == Bitmap.Config.ARGB_8888) {
                raw
            } else {
                raw.copy(Bitmap.Config.ARGB_8888, false)
            }
        } catch (_: Throwable) {
            null
        } finally {
            isCapturingCard = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(animatedBg)
    ) {
        // Layer 1: Recorded visual card (background + blobs + current slide + optional capture watermark)
        // Excludes top progress bars, chrome buttons, and floating Now Playing pill so saved cards are clean.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    pageCaptureLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(pageCaptureLayer)
                }
                .background(animatedBg)
        ) {
            WrappedDecorativeBlobs(slide = currentSlide, blobColor = animatedBlobColor, reducedMotion = reducedMotion)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusBarTop + 96.dp, bottom = slideBottomPadding)
            ) {
                if (uiState.isLoading || uiState.summary == null) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                } else if (uiState.summary!!.totalPlayCount == 0) {
                    val summary = uiState.summary!!
                    WrappedEmptyState(
                        summary = summary,
                        palette = palette,
                        onSelectYear = { year -> wrappedViewModel.selectYear(year) },
                        onBack = { navController.popBackStack() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    val summary = uiState.summary!!
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(slides.size, reducedMotion) {
                                detectTapGestures(
                                    onPress = {
                                        isHoldingToPause = true
                                        tryAwaitRelease()
                                        isHoldingToPause = false
                                    },
                                    onTap = { offset ->
                                        if (slides[pagerState.currentPage] == WrappedSlide.SUMMARY) return@detectTapGestures
                                        val widthPx = size.width.toFloat()
                                        if (widthPx <= 0f) return@detectTapGestures
                                        when {
                                            offset.x < widthPx * 0.28f && pagerState.currentPage > 0 -> {
                                                scope.launch {
                                                    if (reducedMotion) {
                                                        pagerState.scrollToPage(pagerState.currentPage - 1)
                                                    } else {
                                                        pagerState.animateScrollToPage(
                                                            pagerState.currentPage - 1,
                                                            animationSpec = tween(420, easing = WrappedEaseInOut)
                                                        )
                                                    }
                                                }
                                            }
                                            offset.x > widthPx * 0.72f && pagerState.currentPage < slides.lastIndex -> {
                                                scope.launch {
                                                    if (reducedMotion) {
                                                        pagerState.scrollToPage(pagerState.currentPage + 1)
                                                    } else {
                                                        pagerState.animateScrollToPage(
                                                            pagerState.currentPage + 1,
                                                            animationSpec = tween(420, easing = WrappedEaseInOut)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize()
                        ) { pageIndex ->
                            val slide = slides[pageIndex]
                            val p = slidePaletteFor(slide)
                            val isSettled = pagerState.settledPage == pageIndex
                            val isOffScreen = pagerState.currentPage != pageIndex && pagerState.settledPage != pageIndex
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (!reducedMotion && !isCapturingCard) {
                                            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                                                .absoluteValue
                                                .coerceIn(0f, 1f)
                                            val scaleFactor = 1f - (0.04f * pageOffset)
                                            scaleX = scaleFactor
                                            scaleY = scaleFactor
                                            alpha = 1f - (0.28f * pageOffset)
                                        }
                                    }
                            ) {
                                when (slide) {
                                    WrappedSlide.INTRO -> IntroStorySlide(
                                        summary = summary,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        onSelectYear = { year -> wrappedViewModel.selectYear(year) }
                                    )
                                    WrappedSlide.MINUTES -> MinutesStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.TOP_SONG_3 -> PodiumSongStorySlide(
                                        rank = 3,
                                        song = summary.topSongs.getOrNull(2),
                                        badgeText = "${summary.uniqueSongs} songs kept you company",
                                        year = summary.year,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        onPlaySong = { song -> wrappedViewModel.playHighlightSong(song) }
                                    )
                                    WrappedSlide.TOP_SONG_2 -> PodiumSongStorySlide(
                                        rank = 2,
                                        song = summary.topSongs.getOrNull(1),
                                        badgeText = "Runner-up of ${summary.year}",
                                        year = summary.year,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        onPlaySong = { song -> wrappedViewModel.playHighlightSong(song) }
                                    )
                                    WrappedSlide.TOP_SONG -> TopSongStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.TOP_SONGS -> TopSongsStorySlide(
                                        summary = summary,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        activeSongId = uiState.activeHighlightSongId,
                                        onPlaySong = { song -> wrappedViewModel.playHighlightSong(song) }
                                    )
                                    WrappedSlide.ARTIST_DECK -> ArtistDeckStorySlide(summary, p, isSettled, isOffScreen, uiState.artistArtUrls)
                                    WrappedSlide.ARTIST_QUIZ -> ArtistQuizStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.TOP_ARTISTS -> TopArtistsStorySlide(summary, p, isSettled, isOffScreen, uiState.artistArtUrls)
                                    WrappedSlide.TOP_ALBUMS -> TopAlbumsStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.GENRES -> GenresStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.CLOCK -> ListeningClockStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.HABITS -> HabitsStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.DISCOVERY -> DiscoveryStorySlide(
                                        summary = summary,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        isCloudBacked = uiState.editionBadge?.isCloudBacked ?: !com.saurav.pixelmusic.BuildConfig.IS_OFFLINE_EDITION
                                    )
                                    WrappedSlide.OBSESSION -> ObsessionStorySlide(
                                        summary = summary,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        onPlaySong = { song -> wrappedViewModel.playHighlightSong(song) }
                                    )
                                    WrappedSlide.MILESTONES -> MilestonesStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.PERSONALITY -> PersonalityStorySlide(summary, p, isSettled, isOffScreen)
                                    WrappedSlide.PLAYLIST_REVEAL -> PlaylistRevealStorySlide(
                                        summary = summary,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        isSavingPlaylist = uiState.isSavingPlaylist,
                                        savedPlaylistId = uiState.savedPlaylistId,
                                        isCapturing = isCapturingCard,
                                        onSavePlaylist = {
                                            wrappedViewModel.saveWrappedPlaylist { createdId ->
                                                if (createdId != null) {
                                                    navController.navigateSafely(Screen.PlaylistDetail.createRoute(createdId))
                                                }
                                            }
                                        }
                                    )
                                    WrappedSlide.SUMMARY -> SummaryStorySlide(
                                        summary = summary,
                                        palette = p,
                                        isSettled = isSettled,
                                        isOffScreen = isOffScreen,
                                        isSavingPlaylist = uiState.isSavingPlaylist,
                                        savedPlaylistId = uiState.savedPlaylistId,
                                        isSavingImage = isSavingImage,
                                        isCapturing = isCapturingCard,
                                        onReplay = {
                                            scope.launch {
                                                if (reducedMotion) {
                                                    pagerState.scrollToPage(0)
                                                } else {
                                                    pagerState.animateScrollToPage(
                                                        page = 0,
                                                        animationSpec = tween(560, easing = WrappedEaseInOut)
                                                    )
                                                }
                                            }
                                        },
                                        onSaveImage = {
                                            if (isSavingImage) return@SummaryStorySlide
                                            scope.launch {
                                                isSavingImage = true
                                                try {
                                                    val captured = captureCurrentSlideBitmap()
                                                    saveWrappedPosterToPictures(
                                                        context = context,
                                                        summary = summary,
                                                        slideTag = currentSlide.name.lowercase(Locale.ROOT),
                                                        capturedBitmap = captured,
                                                        bgArgb = p.background.toArgb(),
                                                        cardArgb = p.cardBg.toArgb(),
                                                        onCardArgb = p.onCard.toArgb(),
                                                        textArgb = p.onBackground.toArgb()
                                                    )
                                                } finally {
                                                    isSavingImage = false
                                                }
                                            }
                                        },
                                        onShare = {
                                            scope.launch {
                                                val captured = captureCurrentSlideBitmap()
                                                shareWrappedPoster(
                                                    context = context,
                                                    summary = summary,
                                                    slideTag = currentSlide.name.lowercase(Locale.ROOT),
                                                    capturedBitmap = captured,
                                                    bgArgb = p.background.toArgb(),
                                                    cardArgb = p.cardBg.toArgb(),
                                                    onCardArgb = p.onCard.toArgb(),
                                                    textArgb = p.onBackground.toArgb()
                                                )
                                            }
                                        },
                                        onSavePlaylist = {
                                            wrappedViewModel.saveWrappedPlaylist { createdId ->
                                                if (createdId != null) {
                                                    navController.navigateSafely(Screen.PlaylistDetail.createRoute(createdId))
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isCapturingCard) {
                uiState.summary?.let { capSummary ->
                    Surface(
                        shape = CircleShape,
                        color = animatedOnBg.copy(alpha = 0.12f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = navBarBottom + 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.pixelmusic_base_monochrome),
                                contentDescription = null,
                                tint = animatedOnBg.copy(alpha = 0.90f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PixelMusic · PixelWrapped ${capSummary.periodLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = animatedOnBg.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }

        // Layer 2: Top Chrome Overlay (Story Progress Indicators + Slide Title + Controls) — excluded from saved PNGs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = statusBarTop + 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                slides.forEachIndexed { idx, slideItem ->
                    val staticFilled = idx < pagerState.currentPage || (idx == pagerState.currentPage && !canAutoAdvance)
                    val animatedStaticFrac by animateFloatAsState(
                        targetValue = if (staticFilled) 1f else 0f,
                        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420, easing = WrappedEaseOut),
                        label = "story_bar_$idx"
                    )
                    val frac = if (idx == pagerState.currentPage && canAutoAdvance) {
                        autoAdvanceProgress.value
                    } else {
                        animatedStaticFrac
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .semantics {
                                contentDescription = "Slide ${idx + 1} of ${slides.size}: ${slideItem.headerTitle}"
                            }
                            .clickable(enabled = (uiState.summary?.totalPlayCount ?: 0) > 0) {
                                scope.launch {
                                    if (reducedMotion) {
                                        pagerState.scrollToPage(idx)
                                    } else {
                                        pagerState.animateScrollToPage(
                                            page = idx,
                                            animationSpec = tween(durationMillis = 420, easing = WrappedEaseInOut)
                                        )
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (idx == pagerState.currentPage) 4.dp else 3.dp)
                                .clip(CircleShape)
                                .background(animatedOnBg.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(animatedOnBg)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AnimatedContent(
                        targetState = currentSlide.headerTitle,
                        transitionSpec = {
                            fadeIn(tween(if (reducedMotion) 0 else 280, easing = WrappedEaseOut))
                                .togetherWith(fadeOut(tween(if (reducedMotion) 0 else 180, easing = WrappedEaseOut)))
                        },
                        label = "slide_header"
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = animatedOnBg
                        )
                    }
                    val trackDisplay = uiState.activeTrackTitle?.let { trackTitle ->
                        val trackLabel = buildString {
                            append(trackTitle)
                            uiState.activeTrackArtist?.takeIf { it.isNotBlank() }?.let {
                                append(" · ")
                                append(it)
                            }
                        }
                        if (uiState.isAudioPaused) "Paused · $trackLabel" else "♪ $trackLabel"
                    }
                    AnimatedContent(
                        targetState = trackDisplay,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
                            } else {
                                (fadeIn(tween(280, easing = WrappedEaseOut)) +
                                    slideInVertically(tween(280, easing = WrappedEaseOut)) { it / 2 })
                                    .togetherWith(
                                        fadeOut(tween(180, easing = WrappedEaseOut)) +
                                            slideOutVertically(tween(180, easing = WrappedEaseOut)) { -it / 2 }
                                    )
                            }
                        },
                        label = "wrapped_track_banner"
                    ) { label ->
                        if (label != null) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = animatedOnBg.copy(alpha = 0.74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.activeHighlightSongId != null) {
                        IconButton(onClick = { wrappedViewModel.toggleAudioPause() }) {
                            Icon(
                                painter = painterResource(
                                    if (uiState.isAudioPaused) R.drawable.rounded_play_arrow_24
                                    else R.drawable.rounded_pause_24
                                ),
                                contentDescription = if (uiState.isAudioPaused) "Play preview" else "Pause preview",
                                tint = animatedOnBg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    val currentSummary = uiState.summary
                    if (currentSummary != null && currentSummary.totalPlayCount > 0) {
                        IconButton(
                            enabled = !isSavingImage,
                            onClick = {
                                if (isSavingImage) return@IconButton
                                scope.launch {
                                    isSavingImage = true
                                    try {
                                        val captured = captureCurrentSlideBitmap()
                                        saveWrappedPosterToPictures(
                                            context = context,
                                            summary = currentSummary,
                                            slideTag = currentSlide.name.lowercase(Locale.ROOT),
                                            capturedBitmap = captured,
                                            bgArgb = palette.background.toArgb(),
                                            cardArgb = palette.cardBg.toArgb(),
                                            onCardArgb = palette.onCard.toArgb(),
                                            textArgb = palette.onBackground.toArgb()
                                        )
                                    } finally {
                                        isSavingImage = false
                                    }
                                }
                            },
                            modifier = Modifier.semantics { contentDescription = "Download PNG" }
                        ) {
                            ComposeCanvas(modifier = Modifier.size(20.dp)) {
                                val stroke = 2.dp.toPx()
                                val w = size.width
                                val h = size.height
                                val cx = w / 2f
                                drawLine(
                                    color = animatedOnBg,
                                    start = Offset(cx, h * 0.14f),
                                    end = Offset(cx, h * 0.68f),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = animatedOnBg,
                                    start = Offset(cx - w * 0.22f, h * 0.46f),
                                    end = Offset(cx, h * 0.68f),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = animatedOnBg,
                                    start = Offset(cx + w * 0.22f, h * 0.46f),
                                    end = Offset(cx, h * 0.68f),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = animatedOnBg,
                                    start = Offset(w * 0.18f, h * 0.86f),
                                    end = Offset(w * 0.82f, h * 0.86f),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    capturedPreviewBitmap = captureCurrentSlideBitmap()
                                    showShareSheet = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share",
                                tint = animatedOnBg,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = animatedOnBg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Floating inverted Now Playing pill matching base.apk z0c.e ("wrappedNowPlaying" / "wrappedPillBottom")
        val pillOffset by animateDpAsState(
            targetValue = if (showPill) 0.dp else 44.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
            label = "wrappedPillBottom"
        )
        AnimatedVisibility(
            visible = showPill,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarBottom + 16.dp, start = 24.dp, end = 24.dp)
                .offset(y = pillOffset)
        ) {
            Surface(
                onClick = { wrappedViewModel.toggleAudioPause() },
                shape = CircleShape,
                color = animatedOnBg,
                contentColor = animatedBg,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartImage(
                        model = nowPlayingArt,
                        contentDescription = nowPlayingTitle,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                    )
                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = nowPlayingTitle.orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.Bold,
                            color = animatedBg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        uiState.activeTrackArtist?.takeIf { it.isNotBlank() }?.let { artist ->
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = animatedBg.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(
                            if (uiState.isAudioPaused) R.drawable.rounded_play_arrow_24
                            else R.drawable.rounded_pause_24
                        ),
                        contentDescription = if (uiState.isAudioPaused) "Play soundtrack" else "Pause soundtrack",
                        tint = animatedBg,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    // Story Share Preview Sheet showing the actual captured page card
    val shareSummary = uiState.summary
    if (showShareSheet && shareSummary != null) {
        WrappedSharePreviewSheet(
            summary = shareSummary,
            slideTitle = currentSlide.headerTitle,
            previewBitmap = capturedPreviewBitmap,
            palette = palette,
            onDismiss = {
                showShareSheet = false
                capturedPreviewBitmap = null
            },
            onShare = {
                val bitmapToShare = capturedPreviewBitmap
                showShareSheet = false
                capturedPreviewBitmap = null
                scope.launch {
                    shareWrappedPoster(
                        context = context,
                        summary = shareSummary,
                        slideTag = currentSlide.name.lowercase(Locale.ROOT),
                        capturedBitmap = bitmapToShare,
                        bgArgb = palette.background.toArgb(),
                        cardArgb = palette.cardBg.toArgb(),
                        onCardArgb = palette.onCard.toArgb(),
                        textArgb = palette.onBackground.toArgb()
                    )
                }
            },
            onSave = {
                if (isSavingImage) return@WrappedSharePreviewSheet
                val bitmapToSave = capturedPreviewBitmap
                showShareSheet = false
                capturedPreviewBitmap = null
                scope.launch {
                    isSavingImage = true
                    try {
                        saveWrappedPosterToPictures(
                            context = context,
                            summary = shareSummary,
                            slideTag = currentSlide.name.lowercase(Locale.ROOT),
                            capturedBitmap = bitmapToSave,
                            bgArgb = palette.background.toArgb(),
                            cardArgb = palette.cardBg.toArgb(),
                            onCardArgb = palette.onCard.toArgb(),
                            textArgb = palette.onBackground.toArgb()
                        )
                    } finally {
                        isSavingImage = false
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WrappedSharePreviewSheet(
    summary: WrappedSummary,
    slideTitle: String,
    previewBitmap: Bitmap?,
    palette: SlidePalette,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Share PixelWrapped",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (previewBitmap != null && !previewBitmap.isRecycled) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = palette.background,
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .aspectRatio(
                            (previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1).toFloat())
                                .coerceIn(0.45f, 1.0f)
                        )
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Preview of $slideTitle",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = palette.background,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "PixelWrapped ${summary.periodLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onBackground
                        )
                        Surface(shape = RoundedCornerShape(22.dp), color = palette.cardBg, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "${(summary.totalDurationMs / 60000L).coerceAtLeast(0)} min",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.onCard
                                )
                                Text(
                                    text = "${summary.totalPlayCount} plays · ${summary.uniqueSongs} songs · $slideTitle",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onCard.copy(alpha = 0.82f)
                                )
                            }
                        }
                        Text(
                            text = summary.listeningPersonaTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onBackground.copy(alpha = 0.9f)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onSave,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save PNG", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onShare,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun Modifier.wrappedCardFill(
    fillColor: Color,
    progressProvider: () -> Float
): Modifier = drawWithCache {
    val fillPath = Path()
    onDrawBehind {
        val fraction = progressProvider().coerceIn(0f, 1f)
        if (fraction > 0f) {
            val fillWidth = size.width * fraction
            // True semicircle / circle-style pill cap on the leading edge
            val rightRadius = minOf(size.height / 2f, fillWidth / 2f)
            val rightCorner = CornerRadius(rightRadius, rightRadius)
            fillPath.reset()
            fillPath.addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = fillWidth,
                    bottom = size.height,
                    topLeftCornerRadius = CornerRadius.Zero,
                    bottomLeftCornerRadius = CornerRadius.Zero,
                    topRightCornerRadius = rightCorner,
                    bottomRightCornerRadius = rightCorner
                )
            )
            drawPath(path = fillPath, color = fillColor)
        }
    }
}

@Composable
private fun rememberSlideRevealState(isSettled: Boolean, isOffScreen: Boolean, key: Any): Boolean {
    var revealed by remember(key) { mutableStateOf(isSettled) }
    LaunchedEffect(isSettled, isOffScreen, key) {
        if (isSettled) {
            revealed = true
        } else if (isOffScreen) {
            revealed = false
        }
    }
    return revealed
}

private const val WRAPPED_BLOB_STEPS = 180
private val WRAPPED_COS = FloatArray(WRAPPED_BLOB_STEPS) { i ->
    cos((2.0 * PI * i) / WRAPPED_BLOB_STEPS).toFloat()
}
private val WRAPPED_SIN = FloatArray(WRAPPED_BLOB_STEPS) { i ->
    sin((2.0 * PI * i) / WRAPPED_BLOB_STEPS).toFloat()
}

private enum class WrappedBlobShapeKind {
    VERY_SUNNY {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.135 * cos(10.0 * th)
    },
    SUNNY {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.095 * cos(8.0 * th)
    },
    SOFT_BURST {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.115 * cos(10.0 * th + PI / 10.0)
    },
    COOKIE_12 {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.065 * cos(12.0 * th)
    },
    COOKIE_9 {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.080 * cos(9.0 * th)
    },
    CLOVER_8 {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.100 * cos(8.0 * th + PI / 8.0)
    },
    CLOVER_4 {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.130 * cos(4.0 * th + PI / 4.0)
    },
    COOKIE_4 {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.085 * cos(4.0 * th)
    },
    GEM {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.072 * cos(6.0 * th)
    },
    PENTAGON {
        override fun rawRadiusAt(th: Double): Double = 1.0 + 0.078 * cos(5.0 * th - PI / 2.0)
    },
    ARCH {
        override fun rawRadiusAt(th: Double): Double =
            1.0 + 0.105 * cos(3.0 * th - PI / 2.0) + 0.036 * cos(6.0 * th)
    };

    abstract fun rawRadiusAt(th: Double): Double

    val radii: FloatArray by lazy {
        val raw = DoubleArray(WRAPPED_BLOB_STEPS) { i ->
            rawRadiusAt((2.0 * PI * i) / WRAPPED_BLOB_STEPS)
        }
        val maxR = raw.maxOrNull()?.coerceAtLeast(0.001) ?: 1.0
        FloatArray(WRAPPED_BLOB_STEPS) { i -> (raw[i] / maxR).toFloat() }
    }
}

private fun wrappedCornerShapesFor(slide: WrappedSlide): Pair<WrappedBlobShapeKind, WrappedBlobShapeKind> = when (slide) {
    WrappedSlide.INTRO -> WrappedBlobShapeKind.VERY_SUNNY to WrappedBlobShapeKind.CLOVER_4
    WrappedSlide.MINUTES -> WrappedBlobShapeKind.COOKIE_12 to WrappedBlobShapeKind.GEM
    WrappedSlide.TOP_SONG_3 -> WrappedBlobShapeKind.SOFT_BURST to WrappedBlobShapeKind.ARCH
    WrappedSlide.TOP_SONG_2 -> WrappedBlobShapeKind.ARCH to WrappedBlobShapeKind.COOKIE_12
    WrappedSlide.TOP_SONG -> WrappedBlobShapeKind.CLOVER_8 to WrappedBlobShapeKind.SUNNY
    WrappedSlide.TOP_SONGS -> WrappedBlobShapeKind.COOKIE_9 to WrappedBlobShapeKind.PENTAGON
    WrappedSlide.ARTIST_DECK -> WrappedBlobShapeKind.GEM to WrappedBlobShapeKind.COOKIE_4
    WrappedSlide.ARTIST_QUIZ -> WrappedBlobShapeKind.COOKIE_4 to WrappedBlobShapeKind.SOFT_BURST
    WrappedSlide.TOP_ARTISTS -> WrappedBlobShapeKind.CLOVER_4 to WrappedBlobShapeKind.VERY_SUNNY
    WrappedSlide.TOP_ALBUMS -> WrappedBlobShapeKind.ARCH to WrappedBlobShapeKind.COOKIE_12
    WrappedSlide.GENRES -> WrappedBlobShapeKind.SUNNY to WrappedBlobShapeKind.SOFT_BURST
    WrappedSlide.CLOCK -> WrappedBlobShapeKind.PENTAGON to WrappedBlobShapeKind.CLOVER_8
    WrappedSlide.HABITS -> WrappedBlobShapeKind.COOKIE_4 to WrappedBlobShapeKind.COOKIE_9
    WrappedSlide.DISCOVERY -> WrappedBlobShapeKind.VERY_SUNNY to WrappedBlobShapeKind.PENTAGON
    WrappedSlide.OBSESSION -> WrappedBlobShapeKind.SOFT_BURST to WrappedBlobShapeKind.CLOVER_8
    WrappedSlide.MILESTONES -> WrappedBlobShapeKind.SOFT_BURST to WrappedBlobShapeKind.GEM
    WrappedSlide.PERSONALITY -> WrappedBlobShapeKind.CLOVER_8 to WrappedBlobShapeKind.VERY_SUNNY
    WrappedSlide.PLAYLIST_REVEAL -> WrappedBlobShapeKind.SUNNY to WrappedBlobShapeKind.ARCH
    WrappedSlide.SUMMARY -> WrappedBlobShapeKind.COOKIE_9 to WrappedBlobShapeKind.CLOVER_4
}

@Composable
private fun WrappedDecorativeBlobs(slide: WrappedSlide, blobColor: Color, reducedMotion: Boolean = false) {
    val (desiredTop, desiredBottom) = wrappedCornerShapesFor(slide)
    val fromTopRadii = remember { desiredTop.radii.copyOf() }
    val toTopRadii = remember { desiredTop.radii.copyOf() }
    val fromBottomRadii = remember { desiredBottom.radii.copyOf() }
    val toBottomRadii = remember { desiredBottom.radii.copyOf() }
    var currentTargetTop by remember { mutableStateOf(desiredTop) }
    var currentTargetBottom by remember { mutableStateOf(desiredBottom) }
    val morphAnim = remember { Animatable(1f) }
    val topPath = remember { Path() }
    val bottomPath = remember { Path() }

    LaunchedEffect(slide) {
        if (desiredTop != currentTargetTop || desiredBottom != currentTargetBottom) {
            val t = morphAnim.value.coerceIn(0f, 1f)
            for (i in 0 until WRAPPED_BLOB_STEPS) {
                fromTopRadii[i] += (toTopRadii[i] - fromTopRadii[i]) * t
                fromBottomRadii[i] += (toBottomRadii[i] - fromBottomRadii[i]) * t
            }
            desiredTop.radii.copyInto(toTopRadii)
            desiredBottom.radii.copyInto(toBottomRadii)
            currentTargetTop = desiredTop
            currentTargetBottom = desiredBottom
            morphAnim.snapTo(0f)
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 180 else 760,
                    easing = WrappedEaseOut
                )
            )
        }
    }

    val blobRotation = if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        val blobTransition = rememberInfiniteTransition(label = "wrapped_blobs")
        blobTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob_rot"
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 70.dp, y = (-40).dp)
                .size(216.dp)
                .graphicsLayer { rotationZ = blobRotation.value }
                .drawBehind {
                    val t = morphAnim.value.coerceIn(0f, 1f)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val baseR = size.minDimension * 0.485f
                    topPath.rewind()
                    for (i in 0 until WRAPPED_BLOB_STEPS) {
                        val r = (fromTopRadii[i] + (toTopRadii[i] - fromTopRadii[i]) * t) * baseR
                        val x = cx + r * WRAPPED_COS[i]
                        val y = cy + r * WRAPPED_SIN[i]
                        if (i == 0) topPath.moveTo(x, y) else topPath.lineTo(x, y)
                    }
                    topPath.close()
                    drawPath(path = topPath, color = blobColor)
                }
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-75).dp, y = 60.dp)
                .size(236.dp)
                .graphicsLayer { rotationZ = -blobRotation.value * 0.7f }
                .drawBehind {
                    val t = morphAnim.value.coerceIn(0f, 1f)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val baseR = size.minDimension * 0.485f
                    bottomPath.rewind()
                    for (i in 0 until WRAPPED_BLOB_STEPS) {
                        val r = (fromBottomRadii[i] + (toBottomRadii[i] - fromBottomRadii[i]) * t) * baseR
                        val x = cx + r * WRAPPED_COS[i]
                        val y = cy + r * WRAPPED_SIN[i]
                        if (i == 0) bottomPath.moveTo(x, y) else bottomPath.lineTo(x, y)
                    }
                    bottomPath.close()
                    drawPath(path = bottomPath, color = blobColor)
                }
        )
    }
}

@Composable
private fun WrappedEmptyState(
    summary: WrappedSummary,
    palette: SlidePalette,
    onSelectYear: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemShape = MaterialShapes.VerySunny.toShape()
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(emblemShape)
                .background(palette.cardBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${summary.year}",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp),
                fontWeight = FontWeight.ExtraBold,
                color = palette.onCard
            )
        }
        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "No listening history for ${summary.year} yet",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 32.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Play a few tracks and check back to see your minutes, top artists, and listening persona.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.onBackground.copy(alpha = 0.82f),
            textAlign = TextAlign.Center
        )
        if (summary.availableYears.size > 1) {
            Spacer(modifier = Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.availableYears.take(4).forEach { year ->
                    val selected = year == summary.year
                    Surface(
                        shape = CircleShape,
                        color = if (selected) palette.pillBg else palette.onBackground.copy(alpha = 0.12f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !selected) { onSelectYear(year) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                            Text(
                                text = "$year",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) palette.onPill else palette.onBackground
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onBack,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.pillBg,
                contentColor = palette.onPill
            ),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Text("Back to Library", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StoryBadgePill(
    text: String,
    palette: SlidePalette,
    leadingIconRes: Int? = null
) {
    Surface(
        shape = CircleShape,
        color = palette.pillBg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (leadingIconRes != null) {
                Icon(
                    painter = painterResource(leadingIconRes),
                    contentDescription = null,
                    tint = palette.onPill,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.onPill
            )
        }
    }
}

@Composable
private fun WrappedExpressiveHaloFrame(
    shape: Shape,
    size: Dp,
    haloColor: Color,
    backgroundColor: Color,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val spinDeg: () -> Float
    val glowScale: () -> Float
    val glowAlpha: () -> Float
    val breatheScale: () -> Float

    if (reducedMotion) {
        spinDeg = { 0f }
        glowScale = { 1f }
        glowAlpha = { 0.85f }
        breatheScale = { 1f }
    } else {
        val transition = rememberInfiniteTransition(label = "wrapped_halo_ai")
        val spin = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 52000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wrapped_halo_spin"
        )
        val gScale = transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wrapped_glow_scale"
        )
        val gAlpha = transition.animateFloat(
            initialValue = 0.68f,
            targetValue = 0.96f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wrapped_glow_alpha"
        )
        val bScale = transition.animateFloat(
            initialValue = 0.988f,
            targetValue = 1.018f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wrapped_breathe_scale"
        )
        spinDeg = { spin.value }
        glowScale = { gScale.value }
        glowAlpha = { gAlpha.value }
        breatheScale = { bScale.value }
    }

    val outerHaloColor = remember(backgroundColor, haloColor) {
        lerp(backgroundColor, haloColor, 0.34f)
    }
    val midHaloColor = remember(outerHaloColor, haloColor) {
        lerp(outerHaloColor, haloColor, 0.44f)
    }

    Box(
        modifier = modifier.size(size * 1.18f),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Unclipped ambient radial palette glow (matching AI generation, slower tempo)
        Box(
            modifier = Modifier
                .requiredSize(size * 1.65f)
                .graphicsLayer {
                    val s = glowScale()
                    scaleX = s
                    scaleY = s
                    alpha = glowAlpha()
                }
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloColor.copy(alpha = 0.34f),
                            haloColor.copy(alpha = 0.11f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Layer 2: Signature +18° tonal expressive backing halo
        Box(
            modifier = Modifier
                .requiredSize(size * 1.13f)
                .graphicsLayer {
                    val s = breatheScale()
                    scaleX = s
                    scaleY = s
                    rotationZ = spinDeg() + 18f
                    alpha = 0.48f
                }
                .clip(shape)
                .background(outerHaloColor)
        )
        // Layer 3: Counter-rotated -14° expressive cushion halo
        Box(
            modifier = Modifier
                .requiredSize(size * 1.055f)
                .graphicsLayer {
                    val s = breatheScale()
                    scaleX = s
                    scaleY = s
                    rotationZ = spinDeg() - 14f
                    alpha = 0.42f
                }
                .clip(shape)
                .background(midHaloColor)
        )
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    val s = breatheScale()
                    scaleX = s
                    scaleY = s
                },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
private fun IntroStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    onSelectYear: (Int) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val visible = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val scale = animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0.90f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 160, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "intro_blob_scale"
    )
    val rotation = animateFloatAsState(
        targetValue = if (visible || reducedMotion) 0f else -10f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 680, easing = WrappedEaseOut),
        label = "intro_blob_rot"
    )
    val badgeShape = MaterialShapes.VerySunny.toShape()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(260, easing = WrappedEaseOut)) +
                if (reducedMotion) fadeIn(tween(150)) else slideInVertically(
                    initialOffsetY = { -it / 3 },
                    animationSpec = tween(360, easing = WrappedEaseOut)
                )
        ) {
            StoryBadgePill(
                text = "PixelWrapped",
                palette = palette,
                leadingIconRes = R.drawable.pixelmusic_base_monochrome
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        WrappedExpressiveHaloFrame(
            shape = badgeShape,
            size = 204.dp,
            haloColor = palette.cardBg,
            backgroundColor = palette.background,
            reducedMotion = reducedMotion,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(badgeShape)
                    .background(palette.cardBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${summary.year}",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 54.sp,
                        lineHeight = 58.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onCard
                )
            }
        }
        Spacer(modifier = Modifier.height(34.dp))
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(380, delayMillis = if (reducedMotion) 0 else 90, easing = WrappedEaseOut)) +
                if (reducedMotion) fadeIn(tween(150)) else slideInVertically(
                    initialOffsetY = { it / 3 },
                    animationSpec = tween(420, delayMillis = 90, easing = WrappedEaseOut)
                )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Your ${summary.year} in\nmusic",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 42.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Tap right or swipe to explore your year.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onBackground.copy(alpha = 0.84f),
                    textAlign = TextAlign.Center
                )
                if (summary.availableYears.size > 1) {
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.availableYears.take(4).forEach { year ->
                            val selected = year == summary.year
                            Surface(
                                shape = CircleShape,
                                color = if (selected) palette.pillBg else palette.onBackground.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !selected) { onSelectYear(year) }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "$year",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) palette.onPill else palette.onBackground
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinutesStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val totalMinutes = (summary.totalDurationMs / 60000L).toInt().coerceAtLeast(0)
    val animatedMinutes by animateIntAsState(
        targetValue = if (revealed || reducedMotion) totalMinutes else 0,
        animationSpec = tween(if (reducedMotion) 0 else 1100, easing = WrappedEaseOut),
        label = "minutes_tick"
    )
    val daysOfMusic = summary.totalDurationMs / 86_400_000.0
    val minPerDay = if (summary.activeDays > 0) (totalMinutes / summary.activeDays).coerceAtLeast(1) else 0
    val maxMonthMs = summary.monthlyTrend.maxOfOrNull { it.totalDurationMs }?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StoryBadgePill("You listened for", palette)
            Text(
                text = "$animatedMinutes",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 80.sp,
                    lineHeight = 84.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.ExtraBold,
                color = palette.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "minutes",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 34.sp),
                fontWeight = FontWeight.Bold,
                color = palette.onBackground.copy(alpha = 0.9f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = CircleShape, color = palette.cardBg) {
                    Text(
                        text = String.format(Locale.US, "≈ %.1f days of music", daysOfMusic),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onCard,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Surface(shape = CircleShape, color = palette.cardBg) {
                    Text(
                        text = "$minPerDay min a day",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onCard,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            summary.durationDeltaPercent?.let { delta ->
                val sign = if (delta >= 0) "+" else ""
                val vsLabel = if (summary.periodId.contains("-")) "vs last month" else "vs last year"
                Surface(shape = CircleShape, color = palette.pillBg) {
                    Text(
                        text = "$sign$delta% $vsLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onPill,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // 12-month interactive pill bars inside a solid tonal container
        var selectedMonthIdx by remember(summary.year, isOffScreen) { mutableStateOf<Int?>(null) }
        val selectedEntry = selectedMonthIdx?.let { summary.monthlyTrend.getOrNull(it) }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.cardBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    summary.monthlyTrend.forEachIndexed { idx, entry ->
                        val target = (entry.totalDurationMs.toFloat() / maxMonthMs.toFloat()).coerceIn(0.06f, 1f)
                        val animFrac by animateFloatAsState(
                            targetValue = if (revealed || reducedMotion) target else 0.06f,
                            animationSpec = tween(if (reducedMotion) 0 else 860, delayMillis = if (reducedMotion) 0 else idx * 35, easing = WrappedEaseOut),
                            label = "min_month_$idx"
                        )
                        val isPeak = entry.label == summary.peakMonthLabel && entry.totalDurationMs > 0L
                        val isSelected = selectedMonthIdx == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(animFrac)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> palette.accent
                                        isPeak && selectedMonthIdx == null -> palette.onCard
                                        else -> palette.onCard.copy(alpha = 0.28f)
                                    }
                                )
                                .semantics {
                                    contentDescription = "${entry.label}: ${(entry.totalDurationMs / 60000L).toInt()} minutes"
                                }
                                .clickable {
                                    selectedMonthIdx = if (selectedMonthIdx == idx) null else idx
                                }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Jan", style = MaterialTheme.typography.labelMedium, color = palette.onCard.copy(alpha = 0.76f))
                    Text(
                        text = when {
                            selectedEntry != null -> "${selectedEntry.label}: ${(selectedEntry.totalDurationMs / 60000L).toInt()} min"
                            summary.peakMonthLabel != null -> "Peak: ${summary.peakMonthLabel} (tap a bar)"
                            else -> ""
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCard
                    )
                    Text("Dec", style = MaterialTheme.typography.labelMedium, color = palette.onCard.copy(alpha = 0.76f))
                }
            }
        }
    }
}

@Composable
private fun PodiumSongStorySlide(
    rank: Int,
    song: SongPlaybackSummary?,
    badgeText: String,
    year: Int,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    onPlaySong: (SongPlaybackSummary) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, year)
    val artScale by animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0.90f,
        animationSpec = if (reducedMotion) {
            tween(160, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "podium_song_scale_$rank"
    )
    val shapeForRank = if (rank == 3) MaterialShapes.Clover4Leaf.toShape() else MaterialShapes.Arch.toShape()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill(badgeText, palette)
        Spacer(modifier = Modifier.height(16.dp))
        Surface(shape = CircleShape, color = palette.cardBg) {
            Text(
                text = "#$rank Song of $year",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = palette.onCard,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        if (song != null) {
            WrappedExpressiveHaloFrame(
                shape = shapeForRank,
                size = 212.dp,
                haloColor = palette.pillBg,
                backgroundColor = palette.background,
                reducedMotion = reducedMotion,
                modifier = Modifier.graphicsLayer {
                    scaleX = artScale
                    scaleY = artScale
                }
            ) {
                SmartImage(
                    model = song.albumArtUri,
                    contentDescription = "Play ${song.title}",
                    shape = shapeForRank,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shapeForRank)
                        .clickable { onPlaySong(song) }
                )
            }
            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = song.title,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp, lineHeight = 34.sp),
                fontWeight = FontWeight.ExtraBold,
                color = palette.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onBackground.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(20.dp))
            Surface(shape = CircleShape, color = palette.cardBg) {
                Text(
                    text = "${song.playCount} plays · ${formatListeningDurationCompact(song.totalDurationMs)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = palette.onCard,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun TopSongStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val topSong = summary.topSongs.firstOrNull()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val entryScale = animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0.90f,
        animationSpec = if (reducedMotion) {
            tween(140, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "top_song_entry"
    )
    val artShape = MaterialShapes.SoftBurst.toShape()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(
            visible = revealed || reducedMotion,
            enter = fadeIn(tween(if (reducedMotion) 0 else 280, easing = WrappedEaseOut))
        ) {
            StoryBadgePill("Your song of ${summary.year}", palette)
        }
        Spacer(modifier = Modifier.height(28.dp))
        if (topSong == null) {
            Text(
                text = "No tracks logged yet.",
                style = MaterialTheme.typography.titleLarge,
                color = palette.onBackground
            )
        } else {
            WrappedExpressiveHaloFrame(
                shape = artShape,
                size = 216.dp,
                haloColor = palette.cardBg,
                backgroundColor = palette.background,
                reducedMotion = reducedMotion,
                modifier = Modifier.graphicsLayer {
                    scaleX = entryScale.value
                    scaleY = entryScale.value
                }
            ) {
                SmartImage(
                    model = topSong.albumArtUri,
                    contentDescription = topSong.title,
                    shape = artShape,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(artShape)
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
            AnimatedVisibility(
                visible = revealed || reducedMotion,
                enter = if (reducedMotion) {
                    fadeIn(tween(0))
                } else {
                    fadeIn(tween(360, delayMillis = 90, easing = WrappedEaseOut)) +
                        slideInVertically(initialOffsetY = { it / 3 }, animationSpec = tween(400, delayMillis = 90, easing = WrappedEaseOut))
                }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = topSong.title,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp, lineHeight = 36.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topSong.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onBackground.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Surface(shape = CircleShape, color = palette.cardBg) {
                        Text(
                            text = "${topSong.playCount} plays · ${formatListeningDurationCompact(topSong.totalDurationMs)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = palette.onCard,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSongsStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    activeSongId: String?,
    onPlaySong: (SongPlaybackSummary) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val visible = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val topSongs = remember(summary.topSongs) { summary.topSongs.take(5) }
    val maxDuration = remember(topSongs) { topSongs.maxOfOrNull { it.totalDurationMs }?.coerceAtLeast(1L) ?: 1L }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StoryBadgePill("Top songs", palette)
        Text(
            text = "The songs you\ncouldn't skip",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 40.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)) {
            topSongs.forEachIndexed { idx, song ->
                val isFirst = idx == 0
                val targetFill = (song.totalDurationMs.toFloat() / maxDuration.toFloat()).coerceIn(0.12f, 1f)
                val animatedFill = animateFloatAsState(
                    targetValue = if (visible || reducedMotion) targetFill else 0f,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else 560,
                        delayMillis = if (reducedMotion) 0 else idx * 55,
                        easing = WrappedEaseOut
                    ),
                    label = "top_song_fill_$idx"
                )
                AnimatedVisibility(
                    visible = visible || reducedMotion,
                    enter = if (reducedMotion) {
                        fadeIn(tween(0))
                    } else {
                        fadeIn(tween(320, delayMillis = idx * 55, easing = WrappedEaseOut)) +
                            slideInVertically(
                                initialOffsetY = { it / 4 },
                                animationSpec = tween(360, delayMillis = idx * 55, easing = WrappedEaseOut)
                            )
                    }
                ) {
                    val isCurrentlyPlaying = song.songId == activeSongId
                    Surface(
                        shape = expressiveGroupedCardShape(idx, topSongs.size),
                        color = palette.onBackground.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(expressiveGroupedCardShape(idx, topSongs.size))
                            .clickable { onPlaySong(song) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrappedCardFill(
                                    fillColor = if (isFirst) palette.cardBg else palette.onBackground.copy(alpha = 0.14f)
                                ) { animatedFill.value }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isFirst) palette.onCard else palette.onBackground.copy(alpha = 0.88f),
                                modifier = Modifier.width(24.dp)
                            )
                            SmartImage(
                                model = song.albumArtUri,
                                contentDescription = song.title,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFirst) palette.onCard else palette.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isFirst) palette.onCard.copy(alpha = 0.78f) else palette.onBackground.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isCurrentlyPlaying) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Now previewing",
                                        tint = if (isFirst) palette.onCard else palette.onBackground,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "${song.playCount}×",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFirst) palette.onCard else palette.onBackground.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistDeckStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    artistArtUrls: Map<String, String> = emptyMap()
) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val artists = remember(summary.topArtists) { summary.topArtists.take(5) }
    val totalListeningMs = summary.totalDurationMs.coerceAtLeast(1L)
    var selectedIdx by remember(summary.year, isOffScreen) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragOffsetY = remember(summary.year, isOffScreen) { Animatable(0f) }
    val dismissThresholdPx = with(density) { 68.dp.toPx() }
    val flyOutPx = with(density) { 210.dp.toPx() }

    val cardShapes = listOf(
        MaterialShapes.Clover8Leaf.toShape(),
        MaterialShapes.Gem.toShape(),
        MaterialShapes.Cookie9Sided.toShape(),
        MaterialShapes.Sunny.toShape(),
        MaterialShapes.VerySunny.toShape()
    )
    val rankAccents = listOf(
        Color(0xFFC5D5FF) to Color(0xFF14213D),
        Color(0xFFD7C6FF) to Color(0xFF241642),
        Color(0xFFB5EAD7) to Color(0xFF0E3328),
        Color(0xFFFFD6A5) to Color(0xFF3E2408),
        Color(0xFFFFC6D9) to Color(0xFF3E1223)
    )

    fun cycleToNextCard(directionUp: Boolean = true) {
        if (artists.size <= 1) return
        scope.launch {
            if (!reducedMotion) {
                dragOffsetY.animateTo(
                    targetValue = if (directionUp) -flyOutPx else flyOutPx,
                    animationSpec = tween(durationMillis = 200, easing = WrappedEaseOut)
                )
            }
            selectedIdx = (selectedIdx + 1) % artists.size
            dragOffsetY.snapTo(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Top artist stack", palette)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Your stacked lineup",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(22.dp))

        if (artists.isEmpty()) {
            Text(
                text = "Listen to more artists to unlock your stack.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.onBackground.copy(alpha = 0.8f)
            )
        } else {
            val visibleDepthCount = minOf(artists.size, 4)
            val dragProgress = (dragOffsetY.value.absoluteValue / dismissThresholdPx).coerceIn(0f, 1f)

            // Keyed iOS Notification-style layered stack so the next card smoothly rises to the front
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(312.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                for (depth in (visibleDepthCount - 1) downTo 0) {
                    val artistIdx = (selectedIdx + depth) % artists.size
                    val artist = artists[artistIdx]
                    androidx.compose.runtime.key(artist.artist) {
                        val isFront = depth == 0

                        val targetScale = when (depth) {
                            0 -> 1f
                            1 -> 0.94f + (0.06f * dragProgress)
                            2 -> 0.88f + (0.06f * dragProgress)
                            else -> 0.82f + (0.06f * dragProgress)
                        }
                        val targetOffsetDp = when (depth) {
                            0 -> 0.dp
                            1 -> (24f - 24f * dragProgress).dp
                            2 -> (44f - 20f * dragProgress).dp
                            else -> (60f - 16f * dragProgress).dp
                        }
                        val targetAlpha = when {
                            !revealed -> 0f
                            depth == 0 -> (1f - (dragOffsetY.value.absoluteValue / (flyOutPx * 1.15f))).coerceIn(0.15f, 1f)
                            depth == 1 -> 0.96f
                            depth == 2 -> 0.84f
                            else -> 0.62f
                        }

                        val animatedScale by animateFloatAsState(
                            targetValue = if (revealed) targetScale else 0.90f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "ios_stack_scale_${artist.artist}"
                        )
                        val animatedOffsetY by animateDpAsState(
                            targetValue = if (revealed) targetOffsetDp else 0.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "ios_stack_offset_${artist.artist}"
                        )
                        val animatedAlpha by animateFloatAsState(
                            targetValue = targetAlpha,
                            animationSpec = tween(durationMillis = 280, easing = WrappedEaseOut),
                            label = "ios_stack_alpha_${artist.artist}"
                        )

                        val surfaceColor = when (depth) {
                            0 -> palette.cardBg
                            1 -> lerp(palette.cardBg, palette.background, 0.22f)
                            2 -> lerp(palette.cardBg, palette.background, 0.42f)
                            else -> lerp(palette.cardBg, palette.background, 0.58f)
                        }
                        val (accentBg, accentOnBg) = rankAccents[artistIdx % rankAccents.size]
                        val artShape = cardShapes[artistIdx % cardShapes.size]
                        val artistArt = remember(artist.artist, artist.artistArtUri, summary.topSongs, artistArtUrls) {
                            artistArtUrls[artist.artist.trim().lowercase()]
                                ?: artist.artistArtUri?.takeIf { it.isNotBlank() }
                                ?: summary.topSongs.firstOrNull {
                                    it.artist.contains(artist.artist, ignoreCase = true)
                                }?.albumArtUri
                        }
                        val sharePct = ((artist.totalDurationMs.toFloat() / totalListeningMs.toFloat()) * 100f)
                            .roundToInt()
                            .coerceIn(1, 100)

                        val frontGestureModifier = if (isFront && artists.size > 1) {
                            Modifier
                                .pointerInput(artists.size) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            val current = dragOffsetY.value
                                            if (current.absoluteValue > dismissThresholdPx) {
                                                cycleToNextCard(directionUp = current < 0f)
                                            } else {
                                                scope.launch {
                                                    dragOffsetY.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch {
                                                dragOffsetY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            scope.launch {
                                                dragOffsetY.snapTo(
                                                    (dragOffsetY.value + dragAmount).coerceIn(-flyOutPx, flyOutPx)
                                                )
                                            }
                                        }
                                    )
                                }
                                .clickable { cycleToNextCard(directionUp = true) }
                        } else {
                            Modifier
                        }

                        Surface(
                            shape = RoundedCornerShape(30.dp),
                            color = surfaceColor,
                            shadowElevation = when (depth) {
                                0 -> 10.dp
                                1 -> 6.dp
                                2 -> 3.dp
                                else -> 1.dp
                            },
                            modifier = Modifier
                                .zIndex((visibleDepthCount - depth).toFloat())
                                .fillMaxWidth()
                                .height(242.dp)
                                .graphicsLayer {
                                    scaleX = animatedScale
                                    scaleY = animatedScale
                                    translationY = animatedOffsetY.toPx() + if (isFront) dragOffsetY.value else 0f
                                    rotationX = if (isFront) (-dragOffsetY.value / flyOutPx) * 8f else 0f
                                    cameraDistance = 16f * this.density
                                    alpha = animatedAlpha
                                }
                                .clip(RoundedCornerShape(30.dp))
                                .then(frontGestureModifier)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accentBg
                                    ) {
                                        Text(
                                            text = if (artistIdx == 0) "#1 Top Artist" else "#${artistIdx + 1} Artist",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accentOnBg,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.onCard.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "${summary.year}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.onCard.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    SmartImage(
                                        model = artistArt,
                                        contentDescription = artist.artist,
                                        shape = artShape,
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clip(artShape)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = artist.artist,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp, lineHeight = 27.sp),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.onCard,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artist.uniqueSongs} ${if (artist.uniqueSongs == 1) "song" else "songs"} in rotation",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onCard.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val chipBg = palette.onCard.copy(alpha = 0.10f)
                                    listOf(
                                        formatListeningDurationCompact(artist.totalDurationMs) to "Time",
                                        "${artist.playCount}×" to "Plays",
                                        "$sharePct%" to "Share"
                                    ).forEach { (value, label) ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = chipBg,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = value,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = palette.onCard,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.onCard.copy(alpha = 0.78f),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Swipe up or tap card for next",
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackground.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun ArtistQuizStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val visible = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val options = remember(summary.quizArtistOptions) { summary.quizArtistOptions.take(4) }
    val correctArtist = summary.topArtists.firstOrNull()?.artist ?: ""
    var selectedArtist by remember(summary.year, isOffScreen) { mutableStateOf<String?>(null) }
    val answered = selectedArtist != null
    val isCorrect = selectedArtist != null && selectedArtist.equals(correctArtist, ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Pop quiz", palette)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Who was your #1\nartist in ${summary.year}?",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 38.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)) {
            options.forEachIndexed { idx, artistName ->
                val isThisCorrect = artistName.equals(correctArtist, ignoreCase = true)
                val isThisSelected = artistName == selectedArtist
                val cardAlpha by animateFloatAsState(
                    targetValue = if (visible || reducedMotion) 1f else 0f,
                    animationSpec = tween(if (reducedMotion) 120 else 340, delayMillis = if (reducedMotion) 0 else idx * 45, easing = WrappedEaseOut),
                    label = "quiz_opt_$idx"
                )
                val bgColor by animateColorAsState(
                    targetValue = when {
                        !answered -> palette.cardBg
                        isThisCorrect -> palette.pillBg
                        isThisSelected -> palette.onBackground.copy(alpha = 0.22f)
                        else -> palette.cardBg.copy(alpha = 0.55f)
                    },
                    animationSpec = tween(220, easing = WrappedEaseOut),
                    label = "quiz_bg_$idx"
                )
                val textColor = if (answered && isThisCorrect) palette.onPill else palette.onCard
                Surface(
                    shape = expressiveGroupedCardShape(idx, options.size),
                    color = bgColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .graphicsLayer { alpha = cardAlpha }
                        .clip(expressiveGroupedCardShape(idx, options.size))
                        .clickable(enabled = !answered) { selectedArtist = artistName }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = artistName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (answered && isThisCorrect) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Top artist",
                                tint = textColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        AnimatedVisibility(
            visible = answered,
            enter = fadeIn(tween(240, easing = WrappedEaseOut))
        ) {
            Surface(
                shape = CircleShape,
                color = palette.onBackground.copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (isCorrect) "Spot on — $correctArtist led your year." else "Close! $correctArtist took the #1 spot.",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun TopArtistsStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    artistArtUrls: Map<String, String> = emptyMap()
) {
    val visible = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val topArtist = summary.topArtists.firstOrNull()
    val otherArtists = remember(summary.topArtists) { summary.topArtists.drop(1).take(4) }
    val maxDuration = remember(summary.topArtists) {
        summary.topArtists.maxOfOrNull { it.totalDurationMs }?.coerceAtLeast(1L) ?: 1L
    }
    val topArtistArt = remember(summary, artistArtUrls) {
        val name = topArtist?.artist
        if (name != null) {
            artistArtUrls[name.trim().lowercase()]
                ?: topArtist.artistArtUri?.takeIf { it.isNotBlank() }
                ?: summary.topSongs.firstOrNull {
                    it.artist.contains(name, ignoreCase = true)
                }?.albumArtUri
        } else {
            null
        }
    }
    val heroScale = animateFloatAsState(
        targetValue = if (visible) 1f else 0.8f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "top_artist_hero"
    )
    val artistHeroShape = MaterialShapes.Clover4Leaf.toShape()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StoryBadgePill("Your top artist", palette)
            StoryBadgePill(summary.topFanBadge, palette)
        }
        Spacer(modifier = Modifier.height(22.dp))
        if (topArtist != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                WrappedExpressiveHaloFrame(
                    shape = artistHeroShape,
                    size = 114.dp,
                    haloColor = palette.cardBg,
                    backgroundColor = palette.background,
                    reducedMotion = rememberReducedMotion(),
                    modifier = Modifier.graphicsLayer {
                        scaleX = heroScale.value
                        scaleY = heroScale.value
                    }
                ) {
                    SmartImage(
                        model = topArtistArt,
                        contentDescription = topArtist.artist,
                        shape = artistHeroShape,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(artistHeroShape)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = topArtist.artist,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp, lineHeight = 36.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatListeningDurationCompact(topArtist.totalDurationMs)} · ${topArtist.uniqueSongs} songs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onBackground.copy(alpha = 0.78f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(26.dp))
            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)) {
                otherArtists.forEachIndexed { idx, artist ->
                    val artistArt = remember(artist.artist, artist.artistArtUri, summary.topSongs, artistArtUrls) {
                        artistArtUrls[artist.artist.trim().lowercase()]
                            ?: artist.artistArtUri?.takeIf { it.isNotBlank() }
                            ?: summary.topSongs.firstOrNull {
                                it.artist.contains(artist.artist, ignoreCase = true)
                            }?.albumArtUri
                    }
                    val reducedMotion = rememberReducedMotion()
                    val targetFill = (artist.totalDurationMs.toFloat() / maxDuration.toFloat()).coerceIn(0.10f, 1f)
                    val animatedFill = animateFloatAsState(
                        targetValue = if (visible || reducedMotion) targetFill else 0f,
                        animationSpec = tween(
                            durationMillis = if (reducedMotion) 0 else 540,
                            delayMillis = if (reducedMotion) 0 else (idx + 1) * 55,
                            easing = WrappedEaseOut
                        ),
                        label = "artist_fill_$idx"
                    )
                    AnimatedVisibility(
                        visible = visible || reducedMotion,
                        enter = if (reducedMotion) {
                            fadeIn(tween(0))
                        } else {
                            fadeIn(tween(320, delayMillis = idx * 55, easing = WrappedEaseOut)) +
                                slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(360, delayMillis = idx * 55, easing = WrappedEaseOut))
                        }
                    ) {
                        Surface(
                            shape = expressiveGroupedCardShape(idx, otherArtists.size),
                            color = palette.onBackground.copy(alpha = 0.07f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .wrappedCardFill(fillColor = palette.onBackground.copy(alpha = 0.13f)) { animatedFill.value }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "${idx + 2}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onBackground.copy(alpha = 0.78f),
                                    modifier = Modifier.width(24.dp)
                                )
                                SmartImage(
                                    model = artistArt,
                                    contentDescription = artist.artist,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                )
                                Text(
                                    text = artist.artist,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatListeningDurationCompact(artist.totalDurationMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onBackground.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAlbumsStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val topAlbum = summary.topAlbums.firstOrNull()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val heroScale = animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0.92f,
        animationSpec = if (reducedMotion) {
            tween(140, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "top_album_scale"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Top albums", palette)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Albums on heavy\nrotation",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 38.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground
        )
        Spacer(modifier = Modifier.height(22.dp))
        if (topAlbum == null) {
            Text(
                text = "Keep listening to reveal your top albums.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.onBackground.copy(alpha = 0.8f)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .graphicsLayer {
                        scaleX = heroScale.value
                        scaleY = heroScale.value
                    }
                    .clip(RoundedCornerShape(30.dp))
                    .background(palette.cardBg)
            ) {
                SmartImage(
                    model = topAlbum.albumArtUri,
                    contentDescription = topAlbum.album,
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1F2217).copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(shape = CircleShape, color = palette.pillBg, modifier = Modifier.size(22.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "1",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onPill
                                )
                            }
                        }
                        Text(
                            text = topAlbum.album,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                summary.topAlbums.drop(1).take(3).forEachIndexed { idx, album ->
                    val cardAlpha by animateFloatAsState(
                        targetValue = if (revealed || reducedMotion) 1f else 0f,
                        animationSpec = tween(if (reducedMotion) 0 else 320, delayMillis = if (reducedMotion) 0 else 80 + idx * 50, easing = WrappedEaseOut),
                        label = "album_card_alpha_$idx"
                    )
                    val cardScale by animateFloatAsState(
                        targetValue = if (revealed || reducedMotion) 1f else 0.92f,
                        animationSpec = tween(if (reducedMotion) 0 else 340, delayMillis = if (reducedMotion) 0 else 80 + idx * 50, easing = WrappedEaseOut),
                        label = "album_card_scale_$idx"
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.cardBg,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                alpha = cardAlpha
                                scaleX = cardScale
                                scaleY = cardScale
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SmartImage(
                                model = album.albumArtUri,
                                contentDescription = album.album,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Text(
                                text = "${idx + 2}. ${album.album}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.onCard,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${album.playCount} plays",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onCard.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenresStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val topGenres = remember(summary.topGenres) { summary.topGenres.take(4) }
    val topGenre = topGenres.firstOrNull()?.genre
    val totalGenreMs = remember(summary.topGenres) { summary.topGenres.sumOf { it.totalDurationMs }.coerceAtLeast(1L) }
    val maxGenreMs = remember(topGenres) { topGenres.firstOrNull()?.totalDurationMs?.coerceAtLeast(1L) ?: 1L }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Genres", palette)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (topGenre != null) "Your sound was\n$topGenre" else "Your sound\nwithout borders",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 40.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(26.dp))
        if (topGenres.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.cardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Your ${summary.uniqueSongs} songs spanned ${summary.uniqueArtists} artists. Tag genres on your tracks to see a genre breakdown next time.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onCard,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
        Column(verticalArrangement = Arrangement.spacedBy(ExpressiveGroupedCardSpacing)) {
            topGenres.forEachIndexed { idx, genre ->
                val share = ((genre.totalDurationMs.toFloat() / totalGenreMs.toFloat()) * 100f).roundToInt()
                val targetFill = (genre.totalDurationMs.toFloat() / maxGenreMs.toFloat()).coerceIn(0.12f, 1f)
                val animatedFill = animateFloatAsState(
                    targetValue = if (revealed || reducedMotion) targetFill else 0f,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else 560,
                        delayMillis = if (reducedMotion) 0 else idx * 55,
                        easing = WrappedEaseOut
                    ),
                    label = "genre_fill_$idx"
                )
                val isFirst = idx == 0
                AnimatedVisibility(
                    visible = revealed || reducedMotion,
                    enter = if (reducedMotion) {
                        fadeIn(tween(0))
                    } else {
                        fadeIn(tween(300, delayMillis = idx * 55, easing = WrappedEaseOut)) +
                            slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(340, delayMillis = idx * 55, easing = WrappedEaseOut))
                    }
                ) {
                Surface(
                    shape = expressiveGroupedCardShape(idx, topGenres.size),
                    color = palette.onBackground.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrappedCardFill(
                                fillColor = if (isFirst) palette.cardBg else palette.onBackground.copy(alpha = 0.16f)
                            ) { animatedFill.value }
                            .padding(horizontal = 20.dp, vertical = 17.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = genre.genre,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isFirst) palette.onCard else palette.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$share%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (isFirst) palette.onCard.copy(alpha = 0.9f) else palette.onBackground.copy(alpha = 0.85f)
                        )
                    }
                }
                }
            }
        }
        }
    }
}

@Composable
private fun ListeningClockStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val sweepProgress by animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 760, easing = WrappedEaseOut),
        label = "clock_rays"
    )
    val hourly = if (summary.hourlyDurationsMs.size == 24) summary.hourlyDurationsMs else List(24) { 0L }
    val maxHr = hourly.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val peakHourText = String.format(Locale.US, "%02d:00", summary.peakHourOfDay)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Listening clock", palette)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "You're a ${summary.peakTimeOfDayLabel.lowercase(Locale.US)}\nlistener",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp, lineHeight = 36.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))

        // 24-Hour Radial Sun/Clock Burst with cardinal hour markers & tap-to-inspect
        var inspectedHour by remember(summary.year, isOffScreen) { mutableStateOf<Int?>(null) }
        val activeHour = inspectedHour ?: summary.peakHourOfDay
        val activeHourText = String.format(Locale.US, "%02d:00", activeHour)
        val activeHourMins = (hourly[activeHour] / 60000L).toInt()
        Box(
            modifier = Modifier.size(286.dp),
            contentAlignment = Alignment.Center
        ) {
            ComposeCanvas(
                modifier = Modifier
                    .size(240.dp)
                    .pointerInput(summary.year) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            if (dx * dx + dy * dy > (size.width * 0.18f) * (size.width * 0.18f)) {
                                var angle = atan2(dy.toDouble(), dx.toDouble()) + (PI / 2.0)
                                if (angle < 0.0) angle += 2.0 * PI
                                val hour = ((angle / (2.0 * PI)) * 24.0).roundToInt() % 24
                                inspectedHour = if (inspectedHour == hour) null else hour
                            }
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val innerR = size.minDimension * 0.25f
                val maxRayLen = size.minDimension * 0.22f
                for (hour in 0 until 24) {
                    val angleRad = ((hour / 24.0) * 2.0 * PI) - (PI / 2.0)
                    val norm = (hourly[hour].toFloat() / maxHr.toFloat()).coerceIn(0.08f, 1f)
                    val isHighlighted = hour == activeHour
                    val rayLen = maxRayLen * norm * sweepProgress
                    val start = Offset(
                        center.x + (innerR * cos(angleRad)).toFloat(),
                        center.y + (innerR * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        center.x + ((innerR + rayLen) * cos(angleRad)).toFloat(),
                        center.y + ((innerR + rayLen) * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = if (isHighlighted) palette.accent else palette.onBackground.copy(alpha = 0.34f),
                        start = start,
                        end = end,
                        strokeWidth = if (isHighlighted) 18f else 10f,
                        cap = StrokeCap.Round
                    )
                }
            }
            Text(
                text = "12a",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground.copy(alpha = 0.80f),
                modifier = Modifier.align(Alignment.TopCenter)
            )
            Text(
                text = "6a",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground.copy(alpha = 0.80f),
                modifier = Modifier.align(Alignment.CenterEnd)
            )
            Text(
                text = "12p",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground.copy(alpha = 0.80f),
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            Text(
                text = "6p",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground.copy(alpha = 0.80f),
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Surface(
                shape = CircleShape,
                color = palette.cardBg,
                modifier = Modifier
                    .size(106.dp)
                    .clip(CircleShape)
                    .clickable { inspectedHour = null }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = activeHourText,
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = palette.onCard
                    )
                    Text(
                        text = if (inspectedHour != null) "$activeHourMins min" else "peak hour",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onCard.copy(alpha = 0.82f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = summary.peakDayLabel?.let { "$it was your loudest day of the week." }
                ?: "Your listening rhythm across the 24-hour clock.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.onBackground.copy(alpha = 0.85f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun HabitsStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val animatedActiveDays by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.activeDays else 0,
        animationSpec = tween(if (reducedMotion) 0 else 640, easing = WrappedEaseOut),
        label = "habits_days"
    )
    val animatedStreak by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.longestStreakDays else 0,
        animationSpec = tween(if (reducedMotion) 0 else 640, delayMillis = if (reducedMotion) 0 else 55, easing = WrappedEaseOut),
        label = "habits_streak"
    )
    val animatedSessions by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.totalSessions else 0,
        animationSpec = tween(if (reducedMotion) 0 else 680, delayMillis = if (reducedMotion) 0 else 110, easing = WrappedEaseOut),
        label = "habits_sessions"
    )
    val animatedUniqueSongs by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.uniqueSongs else 0,
        animationSpec = tween(if (reducedMotion) 0 else 680, delayMillis = if (reducedMotion) 0 else 160, easing = WrappedEaseOut),
        label = "habits_unique"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Habits", palette)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "How you listened",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 40.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(22.dp))
        AnimatedVisibility(
            visible = revealed || reducedMotion,
            enter = if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                fadeIn(tween(340, easing = WrappedEaseOut)) +
                    slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(380, easing = WrappedEaseOut))
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 142.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = palette.pillBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$animatedActiveDays",
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 42.sp, lineHeight = 46.sp, fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onPill
                        )
                        Text(
                            text = "active days\nin ${summary.year}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onPill.copy(alpha = 0.84f)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 142.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = palette.cardBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$animatedStreak",
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 42.sp, lineHeight = 46.sp, fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onCard
                        )
                        Text(
                            text = "day\nstreak",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onCard.copy(alpha = 0.84f)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        AnimatedVisibility(
            visible = revealed || reducedMotion,
            enter = if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                fadeIn(tween(340, delayMillis = 70, easing = WrappedEaseOut)) +
                    slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(380, delayMillis = 70, easing = WrappedEaseOut))
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 142.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = palette.cardBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatListeningDurationCompact(summary.longestSessionDurationMs),
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 40.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onCard
                        )
                        Text(
                            text = "longest\nsession",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onCard.copy(alpha = 0.84f)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 142.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = palette.cardBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$animatedSessions",
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 36.sp, lineHeight = 40.sp, fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.onCard
                        )
                        Text(
                            text = "listening\nsessions",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onCard.copy(alpha = 0.84f)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        AnimatedVisibility(
            visible = revealed || reducedMotion,
            enter = if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                fadeIn(tween(340, delayMillis = 140, easing = WrappedEaseOut)) +
                    slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(380, delayMillis = 140, easing = WrappedEaseOut))
            }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = palette.cardBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "$animatedUniqueSongs",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 34.sp, fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onCard
                    )
                    Text(
                        text = "different songs from ${summary.uniqueArtists} artists",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.onCard.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestonesStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val animatedAge by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.listeningAge else 0,
        animationSpec = tween(if (reducedMotion) 0 else 640, easing = WrappedEaseOut),
        label = "milestone_age"
    )
    val animatedPlays by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.totalPlayCount else 0,
        animationSpec = tween(if (reducedMotion) 0 else 680, delayMillis = if (reducedMotion) 0 else 60, easing = WrappedEaseOut),
        label = "milestone_plays"
    )
    val badgeScale = animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0.90f,
        animationSpec = if (reducedMotion) {
            tween(140, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "milestone_badge_scale"
    )
    val ageShape = MaterialShapes.Gem.toShape()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Listening milestones", palette)
        Spacer(modifier = Modifier.height(16.dp))
        WrappedExpressiveHaloFrame(
            shape = ageShape,
            size = 152.dp,
            haloColor = palette.pillBg,
            backgroundColor = palette.background,
            reducedMotion = reducedMotion,
            modifier = Modifier.graphicsLayer {
                scaleX = badgeScale.value
                scaleY = badgeScale.value
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(ageShape)
                    .background(palette.pillBg),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$animatedAge",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 52.sp,
                            lineHeight = 56.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onPill
                    )
                    Text(
                        text = "music age",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPill.copy(alpha = 0.82f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Your standout moments",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 118.dp),
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBg
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = summary.peakMonthLabel ?: "This year",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "loudest month",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onCard.copy(alpha = 0.8f)
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 118.dp),
                shape = RoundedCornerShape(26.dp),
                color = palette.cardBg
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$animatedPlays",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onCard
                    )
                    Text(
                        text = "total plays",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onCard.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonalityStorySlide(summary: WrappedSummary, palette: SlidePalette, isSettled: Boolean, isOffScreen: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val badgeScale = animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0.88f,
        animationSpec = if (reducedMotion) {
            tween(140, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "personality_badge_scale"
    )
    val badgeShape = MaterialShapes.Clover8Leaf.toShape()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Listening personality", palette)
        Spacer(modifier = Modifier.height(28.dp))
        WrappedExpressiveHaloFrame(
            shape = badgeShape,
            size = 156.dp,
            haloColor = palette.cardBg,
            backgroundColor = palette.background,
            reducedMotion = reducedMotion,
            modifier = Modifier.graphicsLayer {
                scaleX = badgeScale.value
                scaleY = badgeScale.value
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(badgeShape)
                    .background(palette.cardBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = palette.onCard,
                    modifier = Modifier.size(54.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        AnimatedVisibility(
            visible = revealed || reducedMotion,
            enter = if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                fadeIn(tween(360, delayMillis = 90, easing = WrappedEaseOut)) +
                    slideInVertically(initialOffsetY = { it / 3 }, animationSpec = tween(400, delayMillis = 90, easing = WrappedEaseOut))
            }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = summary.listeningPersonaTitle,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 38.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = summary.listeningPersonaSubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onBackground.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoryBadgePill(summary.peakTimeOfDayLabel.lowercase(Locale.US), palette)
                    summary.topGenres.firstOrNull()?.let { StoryBadgePill(it.genre, palette) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                StoryBadgePill("${summary.longestStreakDays}-day streak · Age ${summary.listeningAge}", palette)
            }
        }
    }
}

@Composable
private fun PlaylistRevealStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    isSavingPlaylist: Boolean,
    savedPlaylistId: String?,
    isCapturing: Boolean = false,
    onSavePlaylist: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val coverScale = animateFloatAsState(
        targetValue = if (revealed || reducedMotion) 1f else 0.90f,
        animationSpec = if (reducedMotion) {
            tween(140, easing = WrappedEaseOut)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        },
        label = "playlist_cover_scale"
    )
    val collageArt = remember(summary.topSongs) { summary.topSongs.take(4).map { it.albumArtUri } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StoryBadgePill("Your ${summary.year} soundtrack", palette)
        Spacer(modifier = Modifier.height(24.dp))
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = palette.cardBg,
            modifier = Modifier
                .size(236.dp)
                .graphicsLayer {
                    scaleX = coverScale.value
                    scaleY = coverScale.value
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SmartImage(
                            model = collageArt.getOrNull(0),
                            contentDescription = null,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        SmartImage(
                            model = collageArt.getOrNull(1) ?: collageArt.getOrNull(0),
                            contentDescription = null,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        SmartImage(
                            model = collageArt.getOrNull(2) ?: collageArt.getOrNull(0),
                            contentDescription = null,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        SmartImage(
                            model = collageArt.getOrNull(3) ?: collageArt.getOrNull(1) ?: collageArt.getOrNull(0),
                            contentDescription = null,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = palette.pillBg,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = "Top Songs ${summary.year}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onPill,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "All your favorite songs\nin one playlist",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 34.sp),
            fontWeight = FontWeight.ExtraBold,
            color = palette.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "${summary.topSongs.size} tracks ready to replay anytime.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.onBackground.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        if (!isCapturing) {
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onSavePlaylist,
                enabled = summary.topSongs.isNotEmpty() && !isSavingPlaylist,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.pillBg,
                    contentColor = palette.onPill
                )
            ) {
                Icon(
                    imageVector = if (savedPlaylistId != null) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    when {
                        savedPlaylistId != null -> "Saved to Library"
                        isSavingPlaylist -> "Saving Playlist…"
                        else -> "Save Top Songs Playlist"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SummaryStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    isSavingPlaylist: Boolean,
    savedPlaylistId: String?,
    isSavingImage: Boolean = false,
    isCapturing: Boolean = false,
    onReplay: () -> Unit,
    onSaveImage: () -> Unit,
    onShare: () -> Unit,
    onSavePlaylist: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.year)
    val rawMinutes = (summary.totalDurationMs / 60000L).toInt().coerceAtLeast(0)
    val totalMinutes by animateIntAsState(
        targetValue = if (revealed || reducedMotion) rawMinutes else 0,
        animationSpec = tween(if (reducedMotion) 0 else 900, easing = WrappedEaseOut),
        label = "summary_minutes"
    )
    val tonalSurface = palette.onBackground.copy(alpha = 0.09f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.cardBg,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.pixelmusic_base_monochrome),
                            contentDescription = "PixelMusic",
                            tint = palette.onCard,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Text(
                    text = "PixelWrapped ${summary.periodLabel}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
            }
            Surface(
                shape = CircleShape,
                color = tonalSurface
            ) {
                Text(
                    text = summary.topFanBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Hero minutes card
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.cardBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                SmartImage(
                    model = summary.topSongs.firstOrNull()?.albumArtUri,
                    contentDescription = null,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$totalMinutes",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 44.sp,
                            lineHeight = 48.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onCard
                    )
                    Text(
                        text = "minutes · ${summary.totalPlayCount} plays",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onCard.copy(alpha = 0.88f)
                    )
                    Text(
                        text = "${summary.longestStreakDays}d best streak · ${summary.repeatRatePercent}% repeat",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onCard.copy(alpha = 0.74f)
                    )
                }
            }
        }

        // Two-column Top Artists & Top Songs inside matching tonal bento cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                color = tonalSurface
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Top artists",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground.copy(alpha = 0.76f)
                    )
                    summary.topArtists.take(5).forEachIndexed { idx, artist ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = palette.onBackground.copy(alpha = 0.60f)
                            )
                            Text(
                                text = artist.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                color = tonalSurface
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Top songs",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground.copy(alpha = 0.76f)
                    )
                    summary.topSongs.take(5).forEachIndexed { idx, song ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = palette.onBackground.copy(alpha = 0.60f)
                            )
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Top Genre + Personality tiles (equal-height grid, 2-line personality so it never truncates early)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(22.dp),
                color = tonalSurface
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Top genre", style = MaterialTheme.typography.labelMedium, color = palette.onBackground.copy(alpha = 0.76f))
                    Text(
                        text = summary.topGenres.firstOrNull()?.genre ?: "Diverse",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(22.dp),
                color = tonalSurface
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Personality", style = MaterialTheme.typography.labelMedium, color = palette.onBackground.copy(alpha = 0.76f))
                    Text(
                        text = summary.listeningPersonaTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!isCapturing) {
            // Palette-matched Save Top Songs Playlist button
            FilledTonalButton(
                onClick = onSavePlaylist,
                enabled = summary.topSongs.isNotEmpty() && !isSavingPlaylist,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = palette.onBackground.copy(alpha = 0.12f),
                    contentColor = palette.onBackground
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = if (savedPlaylistId != null) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        savedPlaylistId != null -> "Saved PixelWrapped ${summary.year} Playlist"
                        isSavingPlaylist -> "Saving Playlist…"
                        else -> "Save Top Songs Playlist"
                    },
                    maxLines = 1,
                    softWrap = false,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Bottom Replay / Save PNG / Share Recap row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onReplay,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.onBackground.copy(alpha = 0.12f),
                        contentColor = palette.onBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Replay", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                }
                FilledTonalButton(
                    onClick = onSaveImage,
                    enabled = !isSavingImage,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.onBackground.copy(alpha = 0.12f),
                        contentColor = palette.onBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_download_24),
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSavingImage) "Saving…" else "Save",
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Button(
                    onClick = onShare,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.cardBg,
                        contentColor = palette.onCard
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun ellipsizeCanvasText(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    val avail = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(0f)
    val count = paint.breakText(text, true, avail, null)
    return text.take(count.coerceAtLeast(1)).trimEnd() + ellipsis
}

@Composable
private fun DiscoveryStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    isCloudBacked: Boolean
) {
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.periodId)
    val animNewSongs by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.newSongsCount else 0,
        animationSpec = tween(if (reducedMotion) 0 else 900, easing = WrappedEaseOut),
        label = "disc_songs"
    )
    val animNewArtists by animateIntAsState(
        targetValue = if (revealed || reducedMotion) summary.newArtistsCount else 0,
        animationSpec = tween(if (reducedMotion) 0 else 900, easing = WrappedEaseOut),
        label = "disc_artists"
    )
    val discoveryRate = if (summary.uniqueSongs > 0) {
        ((summary.newSongsCount.toFloat() / summary.uniqueSongs.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else 0
    val totalBlendTracks = (summary.cloudTracksCount + summary.localTracksCount).coerceAtLeast(1)
    val cloudShare = (summary.cloudTracksCount.toFloat() / totalBlendTracks.toFloat()).coerceIn(0f, 1f)
    val animCloudShare by animateFloatAsState(
        targetValue = if (revealed || reducedMotion) cloudShare else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 850, easing = WrappedEaseOut),
        label = "disc_cloud_share"
    )
    val animCoverage by animateFloatAsState(
        targetValue = if (revealed || reducedMotion) (summary.libraryCoveragePercent / 100f).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 850, easing = WrappedEaseOut),
        label = "disc_coverage"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StoryBadgePill("New discoveries", palette)
            Text(
                text = "$animNewSongs",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 80.sp,
                    lineHeight = 84.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.ExtraBold,
                color = palette.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = if (summary.newSongsCount == 1) "fresh track discovered" else "fresh tracks discovered",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground.copy(alpha = 0.9f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = palette.cardBg) {
                    Text(
                        text = "$animNewArtists new ${if (summary.newArtistsCount == 1) "artist" else "artists"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onCard,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
                    )
                }
                if (summary.uniqueSongs > 0) {
                    Surface(shape = CircleShape, color = palette.cardBg) {
                        Text(
                            text = "$discoveryRate% fresh",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.cardBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isCloudBacked) {
                    Text(
                        text = "Your listening blend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCard
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.cloudTracksCount}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.accent
                            )
                            Text(
                                text = "YouTube Music",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onCard.copy(alpha = 0.8f)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.localTracksCount}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.onCard
                            )
                            Text(
                                text = "Local files",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onCard.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(palette.onCard.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animCloudShare.coerceAtLeast(if (summary.cloudTracksCount > 0) 0.04f else 0f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                    }
                } else {
                    Text(
                        text = "Local library explored",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCard
                    )
                    Text(
                        text = "${summary.libraryCoveragePercent}%",
                        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accent
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(palette.onCard.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animCoverage.coerceAtLeast(if (summary.libraryCoveragePercent > 0) 0.04f else 0f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                    }
                    Text(
                        text = "of your on-device music library heard during ${summary.periodLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onCard.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ObsessionStorySlide(
    summary: WrappedSummary,
    palette: SlidePalette,
    isSettled: Boolean,
    isOffScreen: Boolean,
    onPlaySong: (SongPlaybackSummary) -> Unit
) {
    val song = summary.obsessionSong ?: return
    val reducedMotion = rememberReducedMotion()
    val revealed = rememberSlideRevealState(isSettled, isOffScreen, summary.periodId + song.songId)
    val animPlays by animateIntAsState(
        targetValue = if (revealed || reducedMotion) song.playCount else 0,
        animationSpec = tween(if (reducedMotion) 0 else 850, easing = WrappedEaseOut),
        label = "obsess_plays"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StoryBadgePill("Most replayed obsession", palette)
            Text(
                text = "You couldn't stop playing this",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground,
                modifier = Modifier.semantics { heading() }
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = palette.cardBg,
                modifier = Modifier
                    .size(220.dp)
                    .clickable { onPlaySong(song) }
            ) {
                SmartImage(
                    model = song.albumArtUri,
                    contentDescription = song.title,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onBackground.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.cardBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$animPlays×",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accent
                    )
                    Text(
                        text = "plays",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onCard.copy(alpha = 0.8f)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(song.totalDurationMs / 60000L).coerceAtLeast(1)}m",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onCard
                    )
                    Text(
                        text = "on repeat",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onCard.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

private suspend fun renderWrappedFallbackBitmap(
    context: Context,
    summary: WrappedSummary,
    bgArgb: Int,
    cardArgb: Int,
    onCardArgb: Int,
    textArgb: Int
): Bitmap {
    val artBitmap = summary.topSongs.firstOrNull()?.albumArtUri?.takeIf { it.isNotBlank() }?.let { artUri ->
        runCatching {
            val req = ImageRequest.Builder(context)
                .data(artUri)
                .size(256)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(req) as? SuccessResult
            result?.image?.let { (it as? BitmapImage)?.bitmap ?: it.toBitmap() }
        }.getOrNull()
    }

    val width = 1080
    val height = 1600
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(bgArgb)

    val regularTypeface = CustomFontManager.resolveTypeface(context, FontSettings.appFontMode, bold = false)
    val boldTypeface = CustomFontManager.resolveTypeface(context, FontSettings.appFontMode, bold = true)

    val appIconDrawable = runCatching {
        ContextCompat.getDrawable(context, R.drawable.pixelmusic_base_monochrome)?.mutate()?.also { drawable ->
            DrawableCompat.setTint(drawable, textArgb)
        }
    }.getOrNull()

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = textArgb
    paint.typeface = boldTypeface
    paint.textSize = 60f
    var titleX = 80f
    if (appIconDrawable != null) {
        val iconSize = 56
        val iconTop = 100
        appIconDrawable.setBounds(80, iconTop, 80 + iconSize, iconTop + iconSize)
        appIconDrawable.draw(canvas)
        titleX = 152f
    }
    canvas.drawText("PixelWrapped ${summary.periodLabel}", titleX, 150f, paint)

    // Hero pill card with album art
    paint.color = cardArgb
    canvas.drawRoundRect(RectF(72f, 200f, width - 72f, 470f), 64f, 64f, paint)

    var heroTextX = 130f
    if (artBitmap != null && !artBitmap.isRecycled) {
        val artRect = RectF(118f, 246f, 296f, 424f)
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(artRect, 36f, 36f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(artBitmap, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
        heroTextX = 336f
    }

    paint.color = onCardArgb
    paint.typeface = boldTypeface
    paint.textSize = 104f
    val mins = (summary.totalDurationMs / 60000L).toInt()
    canvas.drawText("$mins", heroTextX, 340f, paint)
    paint.typeface = regularTypeface
    paint.textSize = 40f
    canvas.drawText("minutes · ${summary.totalPlayCount} plays", heroTextX, 398f, paint)
    paint.alpha = 195
    paint.textSize = 30f
    canvas.drawText("${summary.longestStreakDays}d best streak · ${summary.repeatRatePercent}% repeat", heroTextX, 442f, paint)
    paint.alpha = 255

    // Top artists & Top songs tonal cards
    paint.color = textArgb
    paint.alpha = 24
    canvas.drawRoundRect(RectF(72f, 510f, 524f, 980f), 48f, 48f, paint)
    canvas.drawRoundRect(RectF(556f, 510f, width - 72f, 980f), 48f, 48f, paint)

    paint.color = textArgb
    paint.alpha = 255
    paint.typeface = boldTypeface
    paint.textSize = 34f
    canvas.drawText("Top artists", 108f, 578f, paint)
    canvas.drawText("Top songs", 592f, 578f, paint)

    paint.typeface = regularTypeface
    paint.textSize = 32f
    val colMaxWidth = 380f
    summary.topArtists.take(5).forEachIndexed { idx, artist ->
        val line = ellipsizeCanvasText("${idx + 1}  ${artist.artist}", paint, colMaxWidth)
        canvas.drawText(line, 108f, 646f + idx * 66f, paint)
    }
    summary.topSongs.take(5).forEachIndexed { idx, song ->
        val line = ellipsizeCanvasText("${idx + 1}  ${song.title}", paint, colMaxWidth)
        canvas.drawText(line, 592f, 646f + idx * 66f, paint)
    }

    // Bottom Genre & Personality tiles
    paint.color = textArgb
    paint.alpha = 24
    canvas.drawRoundRect(RectF(72f, 1020f, 524f, 1230f), 48f, 48f, paint)
    canvas.drawRoundRect(RectF(556f, 1020f, width - 72f, 1230f), 48f, 48f, paint)

    paint.color = textArgb
    paint.alpha = 255
    paint.textSize = 30f
    canvas.drawText("Top genre", 112f, 1090f, paint)
    canvas.drawText("Personality", 596f, 1090f, paint)

    paint.typeface = boldTypeface
    paint.textSize = 38f
    val tileTextWidth = 376f
    canvas.drawText(
        ellipsizeCanvasText(summary.topGenres.firstOrNull()?.genre ?: "Mixed", paint, tileTextWidth),
        112f,
        1165f,
        paint
    )
    canvas.drawText(
        ellipsizeCanvasText(summary.listeningPersonaTitle, paint, tileTextWidth),
        596f,
        1165f,
        paint
    )

    paint.typeface = regularTypeface
    paint.textSize = 32f
    val footer = "PixelMusic · PixelWrapped ${summary.periodLabel}"
    val footerTextW = paint.measureText(footer)
    val footerIconSize = if (appIconDrawable != null) 34 else 0
    val footerIconGap = if (appIconDrawable != null) 14f else 0f
    val totalFooterW = footerIconSize + footerIconGap + footerTextW
    val footerStartX = (width - totalFooterW) / 2f
    if (appIconDrawable != null) {
        val iconLeft = footerStartX.toInt()
        val iconTop = 1452
        appIconDrawable.setBounds(iconLeft, iconTop, iconLeft + footerIconSize, iconTop + footerIconSize)
        appIconDrawable.draw(canvas)
    }
    canvas.drawText(footer, footerStartX + footerIconSize + footerIconGap, 1480f, paint)

    return bitmap
}

private suspend fun saveWrappedPosterToPictures(
    context: Context,
    summary: WrappedSummary,
    slideTag: String = "summary",
    capturedBitmap: Bitmap? = null,
    bgArgb: Int,
    cardArgb: Int,
    onCardArgb: Int,
    textArgb: Int
) {
    val saved = withContext(Dispatchers.IO) {
        val ownsBitmap = capturedBitmap == null || capturedBitmap.isRecycled
        val bitmap = if (!ownsBitmap) {
            capturedBitmap
        } else {
            renderWrappedFallbackBitmap(context, summary, bgArgb, cardArgb, onCardArgb, textArgb)
        }
        var insertedUri: android.net.Uri? = null
        try {
            val safePeriod = summary.periodId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val filename = "pixelwrapped_${safePeriod}_${slideTag}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PixelMusic")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            insertedUri = uri
            val compressed = resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: false
            if (!compressed) {
                runCatching { resolver.delete(uri, null, null) }
                return@withContext false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publishValues, null, null)
            }
            true
        } catch (_: Throwable) {
            insertedUri?.let { uri ->
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
            false
        } finally {
            if (ownsBitmap && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }
    Toast.makeText(
        context,
        if (saved) "Saved to Pictures/PixelMusic" else "Could not save recap image",
        Toast.LENGTH_SHORT
    ).show()
}

private suspend fun shareWrappedPoster(
    context: Context,
    summary: WrappedSummary,
    slideTag: String = "summary",
    capturedBitmap: Bitmap? = null,
    bgArgb: Int,
    cardArgb: Int,
    onCardArgb: Int,
    textArgb: Int
) {
    val uri = withContext(Dispatchers.IO) {
        val ownsBitmap = capturedBitmap == null || capturedBitmap.isRecycled
        val bitmap = if (!ownsBitmap) {
            capturedBitmap
        } else {
            renderWrappedFallbackBitmap(context, summary, bgArgb, cardArgb, onCardArgb, textArgb)
        }
        val outFile = File(context.cacheDir, "pixelwrapped_${summary.periodId}_${slideTag}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        if (ownsBitmap) bitmap.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.provider", outFile)
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My PixelWrapped ${summary.periodLabel} on PixelMusic")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share PixelWrapped"))
}
