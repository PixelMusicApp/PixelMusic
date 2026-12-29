package com.saurav.pixelmusic.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.saurav.pixelmusic.BuildConfig
import com.saurav.pixelmusic.data.model.HomeSection
import com.saurav.pixelmusic.data.wrapped.WrappedHomeCardMode
import com.saurav.pixelmusic.presentation.components.ClearQueueHistoryDialog
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun CustomizeHomeScreen(
    navController: NavController,
    playerViewModel: PlayerViewModel,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isOffline = BuildConfig.IS_OFFLINE_EDITION

    val persistedOrder by playerViewModel.homeSectionOrder.collectAsStateWithLifecycle()
    val hiddenSections by playerViewModel.hiddenHomeSections.collectAsStateWithLifecycle()
    val savedQueueHistory by playerViewModel.savedQueueHistory.collectAsStateWithLifecycle()
    val wrappedSettings by playerViewModel.userPreferencesRepository.wrappedSettingsFlow
        .collectAsStateWithLifecycle(initialValue = com.saurav.pixelmusic.data.wrapped.WrappedSettings())

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Items, 1 = Options
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    // Local mutable order for smooth drag-to-reorder without stutter
    var localOrder by remember { mutableStateOf(persistedOrder) }
    LaunchedEffect(persistedOrder) {
        if (persistedOrder != localOrder) {
            localOrder = persistedOrder
        }
    }

    val visibleSections = remember(localOrder, hiddenSections) {
        localOrder.filter { it !in hiddenSections }
    }
    val hiddenOrderedSections = remember(localOrder, hiddenSections) {
        localOrder.filter { it in hiddenSections }
    }

    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        if (!fromKey.startsWith("visible_") || !toKey.startsWith("visible_")) {
            return@rememberReorderableLazyListState
        }
        val fromId = fromKey.removePrefix("visible_")
        val toId = toKey.removePrefix("visible_")
        val currentVisible = localOrder.filter { it !in hiddenSections }.toMutableList()
        val fromIdx = currentVisible.indexOfFirst { it.id == fromId }
        val toIdx = currentVisible.indexOfFirst { it.id == toId }
        if (fromIdx == -1 || toIdx == -1 || fromIdx == toIdx) return@rememberReorderableLazyListState

        val moved = currentVisible.removeAt(fromIdx)
        currentVisible.add(toIdx, moved)

        val currentHidden = localOrder.filter { it in hiddenSections }
        val newOrder = currentVisible + currentHidden
        localOrder = newOrder
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 10.dp),
        ) {
            // Top bar: Close, Title, Reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = { navController.popBackStack() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Text(
                    text = "Customize Home",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        playerViewModel.resetHomeCustomization()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset Home layout",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Smooth segmented pill tabs: Items | Options
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(50.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("Items", "Options").forEachIndexed { idx, label ->
                        val isSelected = selectedTab == idx
                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                            label = "customizeTabBg_$idx",
                        )
                        val pillText by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                            label = "customizeTabText_$idx",
                        )
                        Surface(
                            onClick = {
                                if (selectedTab != idx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedTab = idx
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            shape = CircleShape,
                            color = pillBg,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = pillText,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(durationMillis = 420, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(durationMillis = 320, easing = FastOutSlowInEasing))
                },
                label = "customizeHomeTabContent",
                modifier = Modifier.weight(1f),
            ) { tab ->
                if (tab == 0) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 4.dp,
                            bottom = navBottom + 104.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "subtitle") {
                            Text(
                                text = "Build a Home screen around how you listen. Changes are saved automatically.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = GoogleSansRounded,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }

                        item(key = "header_visible") {
                            CustomizeSectionHeader(
                                title = "On your Home",
                                count = visibleSections.size,
                            )
                        }

                        items(
                            items = visibleSections,
                            key = { "visible_${it.id}" },
                        ) { section ->
                            ReorderableItem(
                                state = reorderableState,
                                key = "visible_${section.id}",
                            ) { isDragging ->
                                val elevation by animateDpAsState(
                                    targetValue = if (isDragging) 10.dp else 0.dp,
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                    label = "dragElevation_${section.id}",
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.02f else 1f,
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                    label = "dragScale_${section.id}",
                                )
                                CustomizeHomeItemCard(
                                    section = section,
                                    isOffline = isOffline,
                                    isVisibleOnHome = true,
                                    wrappedMode = wrappedSettings.homeCardMode,
                                    onWrappedModeChange = { mode ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            playerViewModel.userPreferencesRepository.setWrappedHomeCardMode(mode)
                                        }
                                    },
                                    onToggleVisibility = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        playerViewModel.setHomeSectionVisible(section, visible = false)
                                    },
                                    dragHandleModifier = Modifier.draggableHandle(
                                        onDragStarted = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragStopped = {
                                            playerViewModel.setHomeSectionOrder(localOrder)
                                        },
                                    ),
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                            fadeOutSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                                            placementSpec = spring(
                                                dampingRatio = 0.85f,
                                                stiffness = Spring.StiffnessLow,
                                            ),
                                        )
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        },
                                    tonalElevation = elevation,
                                )
                            }
                        }

                        if (hiddenOrderedSections.isNotEmpty()) {
                            item(key = "header_hidden") {
                                Spacer(Modifier.height(10.dp))
                                CustomizeSectionHeader(
                                    title = "Hidden",
                                    count = hiddenOrderedSections.size,
                                )
                            }

                            items(
                                items = hiddenOrderedSections,
                                key = { "hidden_${it.id}" },
                            ) { section ->
                                CustomizeHomeItemCard(
                                    section = section,
                                    isOffline = isOffline,
                                    isVisibleOnHome = false,
                                    wrappedMode = wrappedSettings.homeCardMode,
                                    onWrappedModeChange = {},
                                    onToggleVisibility = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        playerViewModel.setHomeSectionVisible(section, visible = true)
                                    },
                                    dragHandleModifier = Modifier,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                        fadeOutSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                                        placementSpec = spring(
                                            dampingRatio = 0.85f,
                                            stiffness = Spring.StiffnessLow,
                                        ),
                                    ),
                                    tonalElevation = 0.dp,
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 4.dp,
                            bottom = navBottom + 104.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "opt_queue_history") {
                            val queueHistoryShown = HomeSection.QUEUE_HISTORY !in hiddenSections
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.size(40.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.History,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = "Queue history",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = GoogleSansRounded,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = "Show saved queues on your Home screen",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = queueHistoryShown,
                                            onCheckedChange = { checked ->
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                playerViewModel.setHomeSectionVisible(
                                                    HomeSection.QUEUE_HISTORY,
                                                    visible = checked,
                                                )
                                            },
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = savedQueueHistory.isNotEmpty(),
                                        enter = expandVertically(tween(400, easing = FastOutSlowInEasing)) +
                                            fadeIn(tween(360)),
                                        exit = shrinkVertically(tween(340, easing = FastOutSlowInEasing)) +
                                            fadeOut(tween(260)),
                                    ) {
                                        Surface(
                                            onClick = { showClearHistoryDialog = true },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                val plural = if (savedQueueHistory.size == 1) "saved queue" else "saved queues"
                                                Text(
                                                    text = "Clear queue history (${savedQueueHistory.size} $plural)",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = GoogleSansRounded,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "opt_collage_style") {
                            Surface(
                                onClick = { navController.navigateSafely(Screen.CollageStyle.route) },
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = "Your Mix collage style",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = GoogleSansRounded,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Customize shapes, motion, and spacing",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating "Done" pill FAB
        ExtendedFloatingActionButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.popBackStack()
            },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                )
            },
            text = {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = navBottom + 20.dp),
        )
    }

    if (showClearHistoryDialog) {
        ClearQueueHistoryDialog(
            entryCount = savedQueueHistory.size,
            onDismiss = { showClearHistoryDialog = false },
            onConfirmClear = {
                showClearHistoryDialog = false
                playerViewModel.clearQueueHistory()
            },
        )
    }
}

@Composable
private fun CustomizeSectionHeader(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = GoogleSansRounded,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CustomizeHomeItemCard(
    section: HomeSection,
    isOffline: Boolean,
    isVisibleOnHome: Boolean,
    wrappedMode: WrappedHomeCardMode,
    onWrappedModeChange: (WrappedHomeCardMode) -> Unit,
    onToggleVisibility: () -> Unit,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier,
    tonalElevation: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val cardColor by animateColorAsState(
        targetValue = if (isVisibleOnHome) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "homeCardColor_${section.id}",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = cardColor,
        tonalElevation = tonalElevation,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isVisibleOnHome) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        modifier = Modifier
                            .size(38.dp)
                            .then(dragHandleModifier),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = "Reorder ${section.displayTitle(isOffline)}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = sectionIcon(section),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Text(
                    text = section.displayTitle(isOffline),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    onClick = onToggleVisibility,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVisibleOnHome) Icons.Rounded.Remove else Icons.Rounded.Add,
                            contentDescription = if (isVisibleOnHome) {
                                "Hide ${section.displayTitle(isOffline)}"
                            } else {
                                "Show ${section.displayTitle(isOffline)}"
                            },
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Inline mode selector for PixelWrapped when shown on Home
            if (isVisibleOnHome && section == HomeSection.PIXEL_WRAPPED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val modes = listOf(
                        WrappedHomeCardMode.WHEN_READY to "When ready",
                        WrappedHomeCardMode.ALWAYS to "Always",
                    )
                    modes.forEach { (mode, label) ->
                        val selected = wrappedMode == mode ||
                            (wrappedMode == WrappedHomeCardMode.OFF && mode == WrappedHomeCardMode.WHEN_READY)
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                            },
                            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                            label = "wrappedModeBg_${mode.name}",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(bg)
                                .clickable { onWrappedModeChange(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sectionIcon(section: HomeSection): ImageVector = when (section) {
    HomeSection.QUICK_PICKS -> Icons.Rounded.Bolt
    HomeSection.YOUR_MIX -> Icons.Rounded.Shuffle
    HomeSection.DAILY_MIX -> Icons.Rounded.AutoAwesome
    HomeSection.RECENTLY_PLAYED -> Icons.Rounded.History
    HomeSection.QUEUE_HISTORY -> Icons.Rounded.History
    HomeSection.FAVORITE_ARTIST_RELEASES -> Icons.Rounded.NewReleases
    HomeSection.PIXEL_WRAPPED -> Icons.Rounded.AutoAwesome
    HomeSection.LISTENING_STATS -> Icons.Rounded.BarChart
}
