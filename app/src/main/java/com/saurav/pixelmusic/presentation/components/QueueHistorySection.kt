package com.saurav.pixelmusic.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.QueueHistoryEntry
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QueueHistorySection(
    entries: List<QueueHistoryEntry>,
    activeQueueHistoryEntryId: String? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    onReplayQueue: (QueueHistoryEntry) -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onOpenQueueDetail: (QueueHistoryEntry) -> Unit,
    onDeleteEntry: (QueueHistoryEntry) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return

    var showHeaderMenu by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val countLabel = if (entries.size == 1) {
        "1 saved queue"
    } else {
        "${entries.size} saved queues"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Queue history",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box {
                IconButton(onClick = { showHeaderMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Queue history options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = showHeaderMenu,
                    onDismissRequest = { showHeaderMenu = false },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Clear all history",
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.rounded_delete_outline_24),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showHeaderMenu = false
                            showClearConfirmDialog = true
                        },
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = entries,
                key = { it.id },
                contentType = { "queue_history_card" },
            ) { entry ->
                val isThisEntryActive = remember(
                    entry.id,
                    entry.startTrackId,
                    entry.tracks.size,
                    activeQueueHistoryEntryId,
                    currentSongId,
                ) {
                    when {
                        activeQueueHistoryEntryId != null -> activeQueueHistoryEntryId == entry.id
                        currentSongId != null -> entry.startTrackId == currentSongId
                        else -> false
                    }
                }
                val isThisEntryPlaying = isThisEntryActive && isPlaying

                QueueHistoryCard(
                    entry = entry,
                    isThisEntryPlaying = isThisEntryPlaying,
                    onPlayPauseOrReplayClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isThisEntryActive) {
                            onTogglePlayPause()
                        } else {
                            onReplayQueue(entry)
                        }
                    },
                    onCardClick = { onOpenQueueDetail(entry) },
                    onDeleteClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDeleteEntry(entry)
                    },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        fadeOutSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        placementSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessLow,
                        ),
                    ),
                )
            }
        }
    }

    if (showClearConfirmDialog) {
        ClearQueueHistoryDialog(
            entryCount = entries.size,
            onDismiss = { showClearConfirmDialog = false },
            onConfirmClear = {
                showClearConfirmDialog = false
                onClearAll()
            },
        )
    }
}

@Composable
fun ClearQueueHistoryDialog(
    entryCount: Int,
    onDismiss: () -> Unit,
    onConfirmClear: () -> Unit,
) {
    SmoothAlertBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                painter = painterResource(R.drawable.rounded_history_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Clear queue history?",
                fontFamily = GoogleSansRounded,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            val plural = if (entryCount == 1) "saved queue" else "saved queues"
            Text(
                text = "Remove all $entryCount $plural from your Home screen? This won't affect your playlists or listening stats.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmClear,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(
                    text = "Clear all",
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = CircleShape,
            ) {
                Text(
                    text = "Cancel",
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QueueHistoryCard(
    entry: QueueHistoryEntry,
    isThisEntryPlaying: Boolean,
    onPlayPauseOrReplayClick: () -> Unit,
    onCardClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val startTrack = entry.startTrack
    val coverArt = remember(entry.id, entry.startTrackId, entry.tracks.size) {
        entry.previewArtworks(maxCount = 1).firstOrNull()
    }
    val relativeTime = remember(entry.savedAtEpochMs) {
        formatQueueRelativeTime(entry.savedAtEpochMs)
    }
    val trackCountLabel = if (entry.tracks.size == 1) {
        "1 track"
    } else {
        "${entry.tracks.size} tracks"
    }

    val cardInteraction = remember { MutableInteractionSource() }
    val isCardPressed by cardInteraction.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isCardPressed) 0.975f else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "queueHistoryCardScale",
    )

    val playInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "queueHistoryCookiePlayScale",
    )

    val cookieShape = MaterialShapes.Cookie12Sided.toShape()
    val playContainerColor by animateColorAsState(
        targetValue = if (isThisEntryPlaying) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "queueHistoryCookieColor",
    )
    val playIconTint by animateColorAsState(
        targetValue = if (isThisEntryPlaying) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "queueHistoryCookieIconTint",
    )

    Surface(
        modifier = modifier
            .width(248.dp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = onCardClick,
                ),
        ) {
            // Edge-to-edge 1st track album artwork hero (tall portrait card: height > width)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                SmartImage(
                    model = coverArt,
                    contentDescription = startTrack?.title ?: entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                // Subtle top & bottom scrims for crisp overlay legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.42f),
                                ),
                            ),
                        ),
                )

                // Track count badge (top-start)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 12.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                ) {
                    Text(
                        text = trackCountLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                // Compact delete button (top-end)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 10.dp, top = 10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDeleteClick),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_delete_outline_24),
                            contentDescription = "Delete saved queue",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Expressive cookie Play / Pause button in the bottom-right corner
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 12.dp)
                        .size(58.dp)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        },
                    shape = cookieShape,
                    color = playContainerColor,
                    // Hardware shadowElevation on concave MaterialShapes.Cookie12Sided triggers a Skia
                    // RenderThread hang in SkBaseShadowTessellator::stitchConcaveRings on Android 16.
                    tonalElevation = 3.dp,
                    shadowElevation = 0.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = playInteraction,
                                indication = null,
                                onClick = onPlayPauseOrReplayClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = isThisEntryPlaying,
                            transitionSpec = {
                                (fadeIn(tween(240)) + scaleIn(initialScale = 0.8f, animationSpec = tween(260))) togetherWith
                                    (fadeOut(tween(180)) + scaleOut(targetScale = 0.8f, animationSpec = tween(200)))
                            },
                            label = "queueHistoryPlayPauseIcon",
                        ) { playing ->
                            Icon(
                                painter = painterResource(
                                    if (playing) R.drawable.rounded_pause_filled_24
                                    else R.drawable.rounded_play_arrow_filled_24
                                ),
                                contentDescription = if (playing) "Pause queue" else "Replay queue",
                                tint = playIconTint,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }

            // Metadata block below edge-to-edge artwork
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isThisEntryPlaying) "Playing now" else "Starts with",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GoogleSansRounded,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                Text(
                    text = startTrack?.title ?: entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = startTrack?.artist?.ifBlank { entry.title } ?: entry.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GoogleSansRounded,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal fun formatQueueRelativeTime(savedAtEpochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffMs = (nowMs - savedAtEpochMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 1L -> "Just now"
        minutes == 1L -> "1 minute ago"
        minutes < 60L -> "$minutes minutes ago"
        hours == 1L -> "1 hour ago"
        hours < 24L -> "$hours hours ago"
        days == 1L -> "Yesterday"
        days < 7L -> "$days days ago"
        else -> {
            val weeks = (days / 7L).coerceAtLeast(1L)
            if (weeks == 1L) "1 week ago" else "$weeks weeks ago"
        }
    }
}
