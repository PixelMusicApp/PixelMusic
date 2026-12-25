@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.saurav.pixelmusic.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.saurav.pixelmusic.data.wrapped.WrappedCadence
import com.saurav.pixelmusic.data.wrapped.WrappedColorSource
import com.saurav.pixelmusic.data.wrapped.WrappedEditionBadge
import com.saurav.pixelmusic.data.wrapped.WrappedFontStyle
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
import com.saurav.pixelmusic.presentation.components.rememberWrappedFontStyle
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.viewmodel.WrappedViewModel
import com.saurav.pixelmusic.utils.AppAnimationManager
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

private enum class WrappedHubTab { RECAPS, SETTINGS }

@Composable
fun WrappedHubScreen(
    navController: NavController,
    wrappedViewModel: WrappedViewModel = hiltViewModel()
) {
    val hubState by wrappedViewModel.hubState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(WrappedHubTab.RECAPS) }
    val recapsGridState = rememberLazyGridState()
    val settingsListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        wrappedViewModel.loadHub()
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Exact collapsible header dimensions from base.apk u0c.i: 64dp collapsed -> 140dp expanded + status bar
    val collapsedHeight = 64.dp + statusTop
    val expandedHeight = 140.dp + statusTop
    val minHeightPx = with(density) { collapsedHeight.toPx() }
    val maxHeightPx = with(density) { expandedHeight.toPx() }
    val headerHeight = remember { Animatable(maxHeightPx) }

    val collapseFraction = (1f - ((headerHeight.value - minHeightPx) / (maxHeightPx - minHeightPx)).coerceIn(0f, 1f))
    val currentHeaderDp = with(density) { headerHeight.value.toDp() }

    val nestedScrollConnection = remember(activeTab, minHeightPx, maxHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                val atTop = if (activeTab == WrappedHubTab.RECAPS) {
                    recapsGridState.firstVisibleItemIndex == 0 && recapsGridState.firstVisibleItemScrollOffset == 0
                } else {
                    settingsListState.firstVisibleItemIndex == 0 && settingsListState.firstVisibleItemScrollOffset == 0
                }
                if (delta > 0f && !atTop) return Offset.Zero
                val prev = headerHeight.value
                val next = (prev + delta).coerceIn(minHeightPx, maxHeightPx)
                val consumed = next - prev
                if (consumed.roundToInt() != 0) {
                    scope.launch { headerHeight.snapTo(next) }
                }
                return if (delta < 0f && next == minHeightPx) Offset.Zero else Offset(0f, consumed)
            }
        }
    }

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
    val floatingPillBottom by animateDpAsState(
        targetValue = MiniPlayerHeight + navBottom + 10.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "wrappedHubBarBottom"
    )
    val contentBottomPadding = floatingPillBottom + 68.dp + 20.dp
    val headerTitleStyle = rememberWrappedFontStyle(
        style = WrappedFontStyle.BUBBLE,
        baseSizeSp = 30f - (8f * collapseFraction)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surfaceContainerHigh)
            .nestedScroll(nestedScrollConnection)
    ) {
        // Collapsible curved header matching base.apk u0c.i
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(currentHeaderDp)
                .padding(top = statusTop)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainerHighest)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = cs.onSurface
                    )
                }
                if (collapseFraction > 0.35f) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "PixelWrapped",
                        style = headerTitleStyle,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { alpha = ((collapseFraction - 0.35f) / 0.65f).coerceIn(0f, 1f) }
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                IconButton(
                    onClick = { wrappedViewModel.loadHub(forceRefresh = true) },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceContainerHighest)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh recaps",
                        tint = cs.onSurface
                    )
                }
            }

            if (collapseFraction < 0.85f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .graphicsLayer {
                            alpha = (1f - (collapseFraction * 1.4f)).coerceIn(0f, 1f)
                            translationY = -collapseFraction * 20f
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "PixelWrapped",
                        style = headerTitleStyle,
                        color = cs.onSurface,
                        maxLines = 1
                    )
                    hubState.editionBadge?.let { badge ->
                        Text(
                            text = "${badge.editionLabel} · ${badge.subtitleName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Main surface sheet rising cleanly under collapsible header
        Surface(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = cs.surface,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = currentHeaderDp)
        ) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(tween(220)).togetherWith(fadeOut(tween(160)))
                },
                label = "wrappedHubTab"
            ) { tab ->
                when (tab) {
                    WrappedHubTab.RECAPS -> {
                        if (hubState.isLoading && featured == null) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                ContainedLoadingIndicator()
                            }
                        } else {
                            LazyVerticalGrid(
                                state = recapsGridState,
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = 18.dp,
                                    bottom = contentBottomPadding
                                ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                featured?.let { hero ->
                                    item(span = { GridItemSpan(columns) }, key = "hero") {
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

                                hubState.editionBadge?.let { badge ->
                                    item(span = { GridItemSpan(columns) }, key = "privacy") {
                                        WrappedEditionCaptionCard(
                                            badge = badge,
                                            libraryCoveragePercent = hubState.libraryCoveragePercent
                                        )
                                    }
                                }

                                if (pastPreviews.isNotEmpty()) {
                                    item(span = { GridItemSpan(columns) }, key = "pastHeader") {
                                        Text(
                                            text = if (hubState.settings.cadence == WrappedCadence.MONTHLY) {
                                                "Past months"
                                            } else {
                                                "Past years"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onSurface,
                                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, bottom = 2.dp)
                                        )
                                    }

                                    itemsIndexed(
                                        items = pastPreviews,
                                        key = { _, item -> item.period.id }
                                    ) { index, preview ->
                                        val isUnseen = preview.isReady && preview.period.id !in hubState.settings.seenRecapIds
                                        WrappedEditorialPeriodCard(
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
                                    item(span = { GridItemSpan(columns) }, key = "empty") {
                                        Surface(
                                            shape = RoundedCornerShape(24.dp),
                                            color = cs.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (hubState.editionBadge?.isCloudBacked == true) {
                                                    "Keep listening to YouTube Music and local tracks to unlock more monthly and yearly recaps."
                                                } else {
                                                    "Keep playing songs from your local library to build more monthly and yearly recaps."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = cs.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    WrappedHubTab.SETTINGS -> {
                        // Inline expressive settings tab matching base.apk u0c.e / ka1
                        WrappedHubSettingsList(
                            settings = hubState.settings,
                            editionBadge = hubState.editionBadge,
                            listState = settingsListState,
                            bottomPadding = contentBottomPadding,
                            onCadenceChange = wrappedViewModel::setCadence,
                            onHomeCardModeChange = wrappedViewModel::setHomeCardMode,
                            onStatsCardModeChange = wrappedViewModel::setStatsCardMode,
                            onColorSourceChange = wrappedViewModel::setColorSource,
                            onAutoAdvanceChange = wrappedViewModel::setAutoAdvance,
                            onPlayMusicChange = wrappedViewModel::setPlayMusic,
                            onStoryEnabledChange = wrappedViewModel::setStoryEnabled
                        )
                    }
                }
            }
        }

        // Floating bottom pill switcher ("Recaps" | "Settings") matching base.apk u0c.i
        WrappedHubFloatingPill(
            activeTab = activeTab,
            onSelectTab = { activeTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = floatingPillBottom)
        )
    }
}

@Composable
private fun WrappedHubFloatingPill(
    activeTab: WrappedHubTab,
    onSelectTab: (WrappedHubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHighest,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple(WrappedHubTab.RECAPS, "Recaps", Icons.Rounded.Star),
                Triple(WrappedHubTab.SETTINGS, "Settings", Icons.Rounded.Settings)
            ).forEach { (tab, label, icon) ->
                val selected = tab == activeTab
                val bg by animateColorAsState(
                    targetValue = if (selected) cs.primaryContainer else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "hub_pill_bg_${tab.name}"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "hub_pill_fg_${tab.name}"
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedEditionCaptionCard(
    badge: WrappedEditionBadge,
    libraryCoveragePercent: Int?
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (badge.isCloudBacked) cs.secondaryContainer else cs.tertiaryContainer
            ) {
                Text(
                    text = badge.accentTag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (badge.isCloudBacked) cs.onSecondaryContainer else cs.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
            Text(
                text = if (!badge.isCloudBacked && libraryCoveragePercent != null && libraryCoveragePercent > 0) {
                    "${badge.sourceCaption} · $libraryCoveragePercent% library heard"
                } else {
                    badge.sourceCaption
                },
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WrappedEditorialPeriodCard(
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
        label = "period_card_press"
    )
    val fontStyle = remember(teaser.period) { WrappedFontStyle.forPeriod(teaser.period) }
    val (bg, fg) = when {
        !teaser.isReady -> cs.surfaceContainerHigh to cs.onSurfaceVariant
        index % 4 == 0 -> cs.secondaryContainer to cs.onSecondaryContainer
        index % 4 == 1 -> cs.tertiaryContainer to cs.onTertiaryContainer
        index % 4 == 2 -> cs.primaryContainer to cs.onPrimaryContainer
        else -> cs.surfaceContainerHighest to cs.onSurface
    }
    // Exact asymmetric corners from base.apk q1c.f (48dp cycling corner, 24dp others)
    val slot = index % 3
    val cardShape = remember(slot) {
        RoundedCornerShape(
            topStart = if (slot == 0) 48.dp else 24.dp,
            topEnd = if (slot == 1) 48.dp else 24.dp,
            bottomStart = if (slot == 2) 48.dp else 24.dp,
            bottomEnd = 24.dp
        )
    }
    val decoShape = when (slot) {
        0 -> MaterialShapes.Cookie9Sided.toShape()
        1 -> MaterialShapes.Clover8Leaf.toShape()
        else -> MaterialShapes.SoftBurst.toShape()
    }
    val infinite = rememberInfiniteTransition(label = "period_deco_$index")
    val decoAngle by if (!reducedMotion && teaser.isReady) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "period_angle_$index"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val titleStyle = rememberWrappedFontStyle(style = fontStyle, baseSizeSp = 22f)
    val subtitleStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 13.sp,
        weight = 640,
        width = 104f,
        round = 100f,
        letterSpacingEm = 0f
    )

    Surface(
        onClick = onClick,
        enabled = teaser.isReady,
        shape = cardShape,
        color = bg,
        contentColor = fg,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .height(184.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Expressive morphing scalloped corner decoration
            Box(
                modifier = Modifier
                    .align(if (slot == 2) Alignment.TopEnd else Alignment.BottomEnd)
                    .offset(x = 30.dp, y = if (slot == 2) (-26).dp else 28.dp)
                    .size(104.dp)
                    .graphicsLayer { rotationZ = decoAngle }
                    .clip(decoShape)
                    .background(fg.copy(alpha = 0.12f))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = if (slot == 1) Arrangement.Top else Arrangement.SpaceBetween,
                horizontalAlignment = if (slot == 2) Alignment.CenterHorizontally else Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelWrappedBadge(
                        containerColor = fg.copy(alpha = if (teaser.isReady) 1f else 0.35f),
                        contentColor = bg,
                        size = 38.dp,
                        glyphSize = 18.sp,
                        animateRotation = false,
                        showReadyDot = isUnseen,
                        readyDotRingColor = bg,
                        readyDotColor = cs.primary
                    )
                    if (teaser.isReady) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = fg.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (slot == 1) Spacer(modifier = Modifier.weight(1f))

                Column(
                    horizontalAlignment = if (slot == 2) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = teaser.period.shortLabel,
                        style = titleStyle,
                        color = fg,
                        maxLines = 2,
                        textAlign = if (slot == 2) TextAlign.Center else TextAlign.Start,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (teaser.isReady) {
                            "${formatWrappedNumber(teaser.minutes)} min"
                        } else {
                            "Keep listening"
                        },
                        style = subtitleStyle,
                        color = fg.copy(alpha = 0.86f),
                        maxLines = 1
                    )
                    if (teaser.isReady) {
                        Text(
                            text = "${teaser.uniqueSongs} songs · ${teaser.activeDays}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = fg.copy(alpha = 0.70f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun groupedRowShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> AbsoluteSmoothCornerShape(
            cornerRadiusTL = outer, smoothnessAsPercentTR = 60,
            cornerRadiusTR = outer, smoothnessAsPercentTL = 60,
            cornerRadiusBR = outer, smoothnessAsPercentBL = 60,
            cornerRadiusBL = outer, smoothnessAsPercentBR = 60
        )
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
private fun WrappedHubSettingsList(
    settings: WrappedSettings,
    editionBadge: WrappedEditionBadge?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onCadenceChange: (WrappedCadence) -> Unit,
    onHomeCardModeChange: (WrappedHomeCardMode) -> Unit,
    onStatsCardModeChange: (WrappedStatsCardMode) -> Unit,
    onColorSourceChange: (WrappedColorSource) -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onPlayMusicChange: (Boolean) -> Unit,
    onStoryEnabledChange: (WrappedStoryKind, Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val toggleable = WrappedStoryKind.toggleable

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 18.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item(key = "cadenceHeader") { WrappedSettingsHeader("Recap cadence", isFirst = true) }
        item(key = "cadence") {
            WrappedSegmentedRow(
                options = WrappedCadence.entries,
                selected = settings.cadence,
                labelOf = { it.label },
                onSelect = onCadenceChange
            )
        }
        item(key = "cadenceBody") {
            WrappedSettingsCaption("Choose whether recaps group your listening by year or month.")
        }

        item(key = "homeHeader") { WrappedSettingsHeader("Home card") }
        item(key = "homeCard") {
            WrappedSegmentedRow(
                options = WrappedHomeCardMode.entries,
                selected = settings.homeCardMode,
                labelOf = { it.label },
                onSelect = onHomeCardModeChange
            )
        }
        item(key = "homeBody") {
            WrappedSettingsCaption("Show the PixelWrapped shortcut card on the Home screen.")
        }

        item(key = "statsHeader") { WrappedSettingsHeader("Listening Stats card") }
        item(key = "statsCard") {
            WrappedSegmentedRow(
                options = WrappedStatsCardMode.entries,
                selected = settings.statsCardMode,
                labelOf = { it.label },
                onSelect = onStatsCardModeChange
            )
        }
        item(key = "statsBody") {
            WrappedSettingsCaption("Display the recap card at the top of Listening Stats.")
        }

        item(key = "colorHeader") { WrappedSettingsHeader("Story colors") }
        item(key = "color") {
            WrappedSegmentedRow(
                options = WrappedColorSource.entries,
                selected = settings.colorSource,
                labelOf = { it.label },
                onSelect = onColorSourceChange
            )
        }

        item(key = "playbackHeader") { WrappedSettingsHeader("Playback") }
        item(key = "autoAdvance") {
            WrappedGroupedSwitchRow(
                title = "Auto-advance stories",
                subtitle = "Move through slides automatically; hold to pause",
                checked = settings.autoAdvance,
                shape = groupedRowShape(0, 2),
                onCheckedChange = onAutoAdvanceChange
            )
        }
        item(key = "music") {
            WrappedGroupedSwitchRow(
                title = "Play soundtrack",
                subtitle = if (editionBadge?.isCloudBacked == true) {
                    "Crossfade top tracks while viewing your recap"
                } else {
                    "Crossfade local tracks from your library while viewing"
                },
                checked = settings.playMusic,
                shape = groupedRowShape(1, 2),
                onCheckedChange = onPlayMusicChange
            )
        }

        item(key = "chaptersHeader") { WrappedSettingsHeader("Story chapters") }
        items(toggleable.size, key = { toggleable[it].key }) { idx ->
            val story = toggleable[idx]
            WrappedGroupedSwitchRow(
                title = story.title,
                subtitle = null,
                checked = settings.isStoryEnabled(story),
                shape = groupedRowShape(idx, toggleable.size),
                onCheckedChange = { enabled -> onStoryEnabledChange(story, enabled) }
            )
        }

        editionBadge?.let { badge ->
            item(key = "privacy") {
                Text(
                    text = "${badge.editionLabel} — ${badge.sourceCaption}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun WrappedSettingsHeader(title: String, isFirst: Boolean = false) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = 8.dp,
            end = 8.dp,
            top = if (isFirst) 2.dp else 14.dp,
            bottom = 4.dp
        )
    )
}

@Composable
private fun WrappedSettingsCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun <T> WrappedSegmentedRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) cs.primary else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "seg_bg_${labelOf(option)}"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "seg_fg_${labelOf(option)}"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelect(option) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(option),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedGroupedSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (checked) cs.surfaceContainerHighest else cs.surfaceContainerLow,
        animationSpec = tween(180),
        label = "sw_bg_$title"
    )
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
