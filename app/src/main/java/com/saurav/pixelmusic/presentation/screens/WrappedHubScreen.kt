@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.saurav.pixelmusic.presentation.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.saurav.pixelmusic.data.wrapped.WrappedCadence
import com.saurav.pixelmusic.data.wrapped.WrappedColorSource
import com.saurav.pixelmusic.data.wrapped.WrappedEditionBadge
import com.saurav.pixelmusic.data.wrapped.WrappedHomeCardMode
import com.saurav.pixelmusic.data.wrapped.WrappedSettings
import com.saurav.pixelmusic.data.wrapped.WrappedStatsCardMode
import com.saurav.pixelmusic.data.wrapped.WrappedStoryKind
import com.saurav.pixelmusic.data.wrapped.WrappedTeaser
import com.saurav.pixelmusic.presentation.components.MiniPlayerHeight
import com.saurav.pixelmusic.presentation.components.PixelWrappedBadge
import com.saurav.pixelmusic.presentation.components.PixelWrappedEntryCard
import com.saurav.pixelmusic.presentation.components.formatWrappedNumber
import com.saurav.pixelmusic.presentation.components.rememberPixelWrappedDisplayStyle
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.viewmodel.WrappedViewModel
import com.saurav.pixelmusic.utils.AppAnimationManager
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

@Composable
fun WrappedHubScreen(
    navController: NavController,
    wrappedViewModel: WrappedViewModel = hiltViewModel()
) {
    val hubState by wrappedViewModel.hubState.collectAsStateWithLifecycle()
    var showSettingsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        wrappedViewModel.loadHub()
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val columns = when {
        screenWidthDp >= 840 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
    val cs = MaterialTheme.colorScheme
    val featured = hubState.featuredTeaser
    val pastPreviews = remember(hubState.previews, featured?.period?.id) {
        hubState.previews.filterNot { it.period.id == featured?.period?.id }
    }
    val titleStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 26.sp,
        weight = 860,
        width = 122f,
        round = 100f
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = cs.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "PixelWrapped",
                    style = titleStyle,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(
                    onClick = { wrappedViewModel.loadHub(forceRefresh = true) },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh recaps",
                        tint = cs.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Customize PixelWrapped",
                        tint = cs.onSurface
                    )
                }
            }

            if (hubState.isLoading && featured == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ContainedLoadingIndicator()
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 6.dp,
                        bottom = MiniPlayerHeight + navBottom + 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Edition perspective header pill
                    hubState.editionBadge?.let { badge ->
                        item(span = { GridItemSpan(columns) }, key = "edition_banner") {
                            WrappedEditionBanner(
                                badge = badge,
                                libraryCoveragePercent = hubState.libraryCoveragePercent
                            )
                        }
                    }

                    // Featured current period card
                    featured?.let { hero ->
                        item(span = { GridItemSpan(columns) }, key = "featured_hero") {
                            val isUnseen = hero.isReady && hero.period.id !in hubState.settings.seenRecapIds
                            val subtitle = buildString {
                                append(hero.period.label)
                                hubState.editionBadge?.subtitleName?.takeIf { it.isNotBlank() }?.let {
                                    append(" · ")
                                    append(it)
                                }
                            }
                            PixelWrappedEntryCard(
                                teaser = hero,
                                subtitle = subtitle,
                                showReadyDot = isUnseen,
                                onClick = {
                                    wrappedViewModel.markRecapSeen(hero.period.id)
                                    navController.navigateSafely(
                                        Screen.Wrapped.createRoute(
                                            year = hero.period.year,
                                            periodId = hero.period.id
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // Cadence toggle (Yearly vs Monthly)
                    item(span = { GridItemSpan(columns) }, key = "cadence_toggle") {
                        WrappedCadenceSelector(
                            selected = hubState.settings.cadence,
                            onSelect = { cadence -> wrappedViewModel.setCadence(cadence) }
                        )
                    }

                    if (pastPreviews.isNotEmpty()) {
                        item(span = { GridItemSpan(columns) }, key = "past_header") {
                            Text(
                                text = if (hubState.settings.cadence == WrappedCadence.MONTHLY) {
                                    "Previous months"
                                } else {
                                    "Previous years"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }

                        itemsIndexed(
                            items = pastPreviews,
                            key = { _, item -> item.period.id }
                        ) { index, preview ->
                            val isUnseen = preview.isReady && preview.period.id !in hubState.settings.seenRecapIds
                            WrappedPeriodPreviewCard(
                                teaser = preview,
                                index = index,
                                isUnseen = isUnseen,
                                onClick = {
                                    wrappedViewModel.markRecapSeen(preview.period.id)
                                    navController.navigateSafely(
                                        Screen.Wrapped.createRoute(
                                            year = preview.period.year,
                                            periodId = preview.period.id
                                        )
                                    )
                                }
                            )
                        }
                    } else {
                        item(span = { GridItemSpan(columns) }, key = "single_period_hint") {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cs.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = cs.primary
                                    )
                                    Text(
                                        text = if (hubState.editionBadge?.isCloudBacked == true) {
                                            "Keep streaming or playing local tracks to build more monthly and yearly recaps."
                                        } else {
                                            "Keep playing music from your local library to unlock more monthly and yearly recaps."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        WrappedCustomizeSheet(
            settings = hubState.settings,
            onDismiss = { showSettingsSheet = false },
            onCadenceChange = wrappedViewModel::setCadence,
            onColorSourceChange = wrappedViewModel::setColorSource,
            onAutoAdvanceChange = wrappedViewModel::setAutoAdvance,
            onPlayMusicChange = wrappedViewModel::setPlayMusic,
            onHomeCardModeChange = wrappedViewModel::setHomeCardMode,
            onStatsCardModeChange = wrappedViewModel::setStatsCardMode,
            onStoryEnabledChange = wrappedViewModel::setStoryEnabled
        )
    }
}

@Composable
private fun WrappedEditionBanner(
    badge: WrappedEditionBadge,
    libraryCoveragePercent: Int?
) {
    val cs = MaterialTheme.colorScheme
    val container = if (badge.isCloudBacked) cs.secondaryContainer else cs.tertiaryContainer
    val content = if (badge.isCloudBacked) cs.onSecondaryContainer else cs.onTertiaryContainer
    Surface(
        shape = AbsoluteSmoothCornerShape(
            cornerRadiusTL = 28.dp,
            smoothnessAsPercentTR = 60,
            cornerRadiusTR = 28.dp,
            smoothnessAsPercentTL = 60,
            cornerRadiusBR = 28.dp,
            smoothnessAsPercentBL = 60,
            cornerRadiusBL = 28.dp,
            smoothnessAsPercentBR = 60
        ),
        color = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = content.copy(alpha = 0.14f)
            ) {
                Text(
                    text = badge.accentTag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = content,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = badge.editionLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (!badge.isCloudBacked && libraryCoveragePercent != null && libraryCoveragePercent > 0) {
                        "${badge.sourceCaption} · $libraryCoveragePercent% library heard"
                    } else {
                        badge.sourceCaption
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WrappedCadenceSelector(
    selected: WrappedCadence,
    onSelect: (WrappedCadence) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WrappedCadence.entries.forEach { cadence ->
                val isSelected = cadence == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) cs.primary else Color.Transparent,
                    animationSpec = tween(220),
                    label = "cadence_bg_${cadence.name}"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "cadence_fg_${cadence.name}"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelect(cadence) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cadence.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedPeriodPreviewCard(
    teaser: WrappedTeaser,
    index: Int,
    isUnseen: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val reducedMotion = AppAnimationManager.isAnimationsRemoved
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "period_press"
    )
    val (bg, fg) = when {
        !teaser.isReady -> cs.surfaceContainerHigh to cs.onSurfaceVariant
        index % 3 == 0 -> cs.secondaryContainer to cs.onSecondaryContainer
        index % 3 == 1 -> cs.tertiaryContainer to cs.onTertiaryContainer
        else -> cs.primaryContainer to cs.onPrimaryContainer
    }
    // Expressive asymmetric corner matching reference Hub grid (44dp cycling corner, 24dp others)
    val cornerSlot = index % 3
    val shape = remember(cornerSlot) {
        RoundedCornerShape(
            topStart = if (cornerSlot == 0) 44.dp else 22.dp,
            topEnd = if (cornerSlot == 1) 44.dp else 22.dp,
            bottomStart = if (cornerSlot == 2) 44.dp else 22.dp,
            bottomEnd = 22.dp
        )
    }
    val headingStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 20.sp,
        weight = 820,
        width = 114f,
        round = 100f
    )

    Surface(
        onClick = onClick,
        enabled = teaser.isReady,
        shape = shape,
        color = bg,
        contentColor = fg,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            PixelWrappedBadge(
                containerColor = fg.copy(alpha = if (teaser.isReady) 1f else 0.35f),
                contentColor = bg,
                size = 38.dp,
                glyphSize = 18.sp,
                animateRotation = false,
                showReadyDot = isUnseen,
                readyDotRingColor = bg,
                readyDotColor = cs.primary,
                modifier = Modifier.align(Alignment.TopStart)
            )
            if (teaser.isReady) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = fg.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.TopEnd).size(22.dp)
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = teaser.period.shortLabel,
                    style = headingStyle,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (teaser.isReady) {
                        "${formatWrappedNumber(teaser.minutes)} min"
                    } else {
                        "Not enough plays"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = fg.copy(alpha = 0.85f),
                    maxLines = 1
                )
                if (teaser.isReady) {
                    Text(
                        text = "${teaser.uniqueSongs} songs · ${teaser.activeDays}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WrappedCustomizeSheet(
    settings: WrappedSettings,
    onDismiss: () -> Unit,
    onCadenceChange: (WrappedCadence) -> Unit,
    onColorSourceChange: (WrappedColorSource) -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onPlayMusicChange: (Boolean) -> Unit,
    onHomeCardModeChange: (WrappedHomeCardMode) -> Unit,
    onStatsCardModeChange: (WrappedStatsCardMode) -> Unit,
    onStoryEnabledChange: (WrappedStoryKind, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Customize PixelWrapped",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )

            // Cadence
            WrappedSheetSection("Recap cadence") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WrappedCadence.entries.forEach { cadence ->
                        FilterChip(
                            selected = settings.cadence == cadence,
                            onClick = { onCadenceChange(cadence) },
                            label = { Text(cadence.label) },
                            leadingIcon = if (settings.cadence == cadence) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors()
                        )
                    }
                }
            }

            // Story colors
            WrappedSheetSection("Story colors") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WrappedColorSource.entries.forEach { source ->
                        FilterChip(
                            selected = settings.colorSource == source,
                            onClick = { onColorSourceChange(source) },
                            label = { Text(source.label) },
                            leadingIcon = if (settings.colorSource == source) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            // Playback toggles
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    WrappedSwitchRow(
                        title = "Auto-advance stories",
                        subtitle = "Move to the next slide automatically",
                        checked = settings.autoAdvance,
                        onCheckedChange = onAutoAdvanceChange
                    )
                    WrappedSwitchRow(
                        title = "Play soundtrack",
                        subtitle = "Crossfade top tracks while viewing",
                        checked = settings.playMusic,
                        onCheckedChange = onPlayMusicChange
                    )
                }
            }

            // Home card visibility
            WrappedSheetSection("Home card") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WrappedHomeCardMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.homeCardMode == mode,
                            onClick = { onHomeCardModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            // Stats card visibility
            WrappedSheetSection("Listening Stats card") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WrappedStatsCardMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.statsCardMode == mode,
                            onClick = { onStatsCardModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            // Story slides toggles
            WrappedSheetSection("Included stories") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        WrappedStoryKind.toggleable.forEach { story ->
                            WrappedSwitchRow(
                                title = story.title,
                                subtitle = null,
                                checked = settings.isStoryEnabled(story),
                                onCheckedChange = { enabled -> onStoryEnabledChange(story, enabled) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedSheetSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun WrappedSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
