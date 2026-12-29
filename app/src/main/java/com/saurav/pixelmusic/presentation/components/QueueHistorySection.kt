package com.saurav.pixelmusic.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
    onReplayQueue: (QueueHistoryEntry) -> Unit,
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
                QueueHistoryCard(
                    entry = entry,
                    onReplayClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReplayQueue(entry)
                    },
                    onArtworkClick = { onOpenQueueDetail(entry) },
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
    AlertDialog(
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
    onReplayClick: () -> Unit,
    onArtworkClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val startTrack = entry.startTrack
    val previewArtworks = remember(entry.id, entry.startTrackId, entry.tracks.size) {
        entry.previewArtworks(maxCount = 3)
    }
    val relativeTime = remember(entry.savedAtEpochMs) {
        formatQueueRelativeTime(entry.savedAtEpochMs)
    }
    val trackCountLabel = if (entry.tracks.size == 1) {
        "1 track"
    } else {
        "${entry.tracks.size} tracks"
    }

    val artInteraction = remember { MutableInteractionSource() }
    val isArtPressed by artInteraction.collectIsPressedAsState()
    val artScale by animateFloatAsState(
        targetValue = if (isArtPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "queueHistoryArtScale",
    )

    val mainShape = MaterialShapes.Cookie12Sided.toShape()
    val secondShape = MaterialShapes.Clover4Leaf.toShape()
    val thirdShape = MaterialShapes.Cookie4Sided.toShape()

    val heroGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.50f),
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
        ),
    )

    Surface(
        modifier = modifier.width(284.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Expressive artwork preview (tappable to open full track list)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(heroGradient)
                    .clickable(
                        interactionSource = artInteraction,
                        indication = null,
                        onClick = onArtworkClick,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Prominent 1st / starting track artwork in expressive 12-sided cookie shape
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .clip(mainShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        SmartImage(
                            model = previewArtworks.firstOrNull(),
                            contentDescription = startTrack?.title ?: entry.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Companion expressive shapes on the right (matching PixelMusic expressive style)
                    Column(
                        modifier = Modifier.padding(end = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (previewArtworks.size >= 2) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(secondShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                SmartImage(
                                    model = previewArtworks[1],
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        if (previewArtworks.size >= 3) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(thirdShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                SmartImage(
                                    model = previewArtworks[2],
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }

                // Track count badge
                Surface(
                    modifier = Modifier.align(Alignment.TopStart),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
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
            }

            // Metadata block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Starts with",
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
                        fontSize = 16.sp,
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

            // Bottom actions: Replay queue + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onReplayClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Replay queue",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalIconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_delete_outline_24),
                        contentDescription = "Delete saved queue",
                        modifier = Modifier.size(20.dp),
                    )
                }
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
