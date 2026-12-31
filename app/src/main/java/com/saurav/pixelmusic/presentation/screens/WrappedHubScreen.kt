@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.saurav.pixelmusic.presentation.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import com.saurav.pixelmusic.data.wrapped.WrappedFontStyle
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

@Composable
fun WrappedHubScreen(
    navController: NavController,
    wrappedViewModel: WrappedViewModel = hiltViewModel()
) {
    val hubState by wrappedViewModel.hubState.collectAsStateWithLifecycle()
    val recapsGridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        wrappedViewModel.loadHub()
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val collapsedHeight = 64.dp + statusTop
    val expandedHeight = 140.dp + statusTop
    val minHeightPx = with(density) { collapsedHeight.toPx() }
    val maxHeightPx = with(density) { expandedHeight.toPx() }
    val headerHeight = remember { Animatable(maxHeightPx) }

    val collapseFraction = (1f - ((headerHeight.value - minHeightPx) / (maxHeightPx - minHeightPx)).coerceIn(0f, 1f))
    val currentHeaderDp = with(density) { headerHeight.value.toDp() }

    val nestedScrollConnection = remember(minHeightPx, maxHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                val atTop = recapsGridState.firstVisibleItemIndex == 0 && recapsGridState.firstVisibleItemScrollOffset == 0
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
    val bakingMonth = hubState.bakingMonthlyTeaser
    val pastMonths = remember(hubState.monthlyPreviews, featured?.period?.id) {
        hubState.monthlyPreviews.filterNot { it.period.id == featured?.period?.id || it.period.isInProgress }
    }
    val yearlyRecaps = remember(hubState.yearlyPreviews, featured?.period?.id) {
        hubState.yearlyPreviews.filterNot { it.period.id == featured?.period?.id }
    }
    val contentBottomPadding = MiniPlayerHeight + navBottom + 24.dp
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
        // Collapsible curved header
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
                    hubState.editionBadge?.subtitleName?.takeIf { it.isNotBlank() }?.let { displayName ->
                        Text(
                            text = displayName,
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
            if (hubState.isLoading && featured == null && bakingMonth == null) {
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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

                    bakingMonth?.let { baking ->
                        item(span = { GridItemSpan(columns) }, key = "baking_${baking.period.id}") {
                            WrappedBakingPeriodCard(teaser = baking)
                        }
                    }

                    if (pastMonths.isNotEmpty()) {
                        item(span = { GridItemSpan(columns) }, key = "pastMonthsHeader") {
                            Text(
                                text = "Past months",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp, bottom = 2.dp)
                            )
                        }

                        itemsIndexed(
                            items = pastMonths,
                            key = { _, item -> "month_${item.period.id}" }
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
                    }

                    if (yearlyRecaps.isNotEmpty()) {
                        item(span = { GridItemSpan(columns) }, key = "yearlyRecapsHeader") {
                            Text(
                                text = "Yearly recaps",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                modifier = Modifier.padding(top = 12.dp, start = 4.dp, bottom = 2.dp)
                            )
                        }

                        itemsIndexed(
                            items = yearlyRecaps,
                            key = { _, item -> "year_${item.period.id}" }
                        ) { index, preview ->
                            val isUnseen = preview.isReady && preview.period.id !in hubState.settings.seenRecapIds
                            WrappedEditorialPeriodCard(
                                teaser = preview,
                                index = index + pastMonths.size,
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
                    }

                    if (pastMonths.isEmpty() && yearlyRecaps.isEmpty()) {
                        item(span = { GridItemSpan(columns) }, key = "empty") {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cs.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Keep listening to unlock more monthly and yearly recaps.",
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
    val (bg, fg) = when {
        !teaser.isReady -> cs.surfaceContainerHigh to cs.onSurfaceVariant
        index % 4 == 0 -> cs.secondaryContainer to cs.onSecondaryContainer
        index % 4 == 1 -> cs.tertiaryContainer to cs.onTertiaryContainer
        index % 4 == 2 -> cs.primaryContainer to cs.onPrimaryContainer
        else -> cs.surfaceContainerHighest to cs.onSurface
    }
    val cardShape = remember { RoundedCornerShape(28.dp) }
    val decoShape = when (index % 3) {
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
    val titleStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 22.sp,
        weight = 820,
        width = 108f,
        round = 100f,
        letterSpacingEm = -0.01f
    )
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
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle bottom-right decorative shape confined cleanly to each card
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 28.dp, y = 28.dp)
                    .size(96.dp)
                    .graphicsLayer { rotationZ = decoAngle }
                    .clip(decoShape)
                    .background(fg.copy(alpha = 0.08f))
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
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

                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = teaser.period.shortLabel,
                        style = titleStyle,
                        color = fg,
                        maxLines = 2,
                        textAlign = TextAlign.Start,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            teaser.isReady -> "${formatWrappedNumber(teaser.minutes)} min"
                            teaser.period.isBaking -> "Baking · ${teaser.period.unlockDateLabel()}"
                            else -> "No listens yet"
                        },
                        style = subtitleStyle,
                        color = fg.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (teaser.isReady) {
                        val songsLabel = if (teaser.uniqueSongs == 1) "1 song" else "${teaser.uniqueSongs} songs"
                        Text(
                            text = "$songsLabel · ${teaser.activeDays}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = fg.copy(alpha = 0.70f),
                            maxLines = 1
                        )
                    } else if (teaser.period.isBaking) {
                        val progress = remember(teaser.period.id) { teaser.period.bakingProgress() }
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(fg.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(cs.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedBakingPeriodCard(
    teaser: WrappedTeaser,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val progress = remember(teaser.period.id) { teaser.period.bakingProgress() }
    val daysLeft = remember(teaser.period.id) { teaser.period.daysUntilUnlock() }
    val unlockLabel = remember(teaser.period.id) { teaser.period.unlockDateLabel() }
    val titleStyle = rememberPixelWrappedDisplayStyle(
        fontSize = 18.sp,
        weight = 800,
        width = 108f,
        round = 100f,
        letterSpacingEm = -0.01f
    )

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = cs.surfaceContainerHigh,
        contentColor = cs.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PixelWrappedBadge(
                    containerColor = cs.secondaryContainer,
                    contentColor = cs.onSecondaryContainer,
                    size = 44.dp,
                    glyphSize = 20.sp,
                    animateRotation = true
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Baking ${teaser.period.label}",
                        style = titleStyle,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$unlockLabel · ${daysLeft}d left",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = cs.secondaryContainer
                ) {
                    Text(
                        text = "Baking",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(cs.primary)
                )
            }
        }
    }
}
