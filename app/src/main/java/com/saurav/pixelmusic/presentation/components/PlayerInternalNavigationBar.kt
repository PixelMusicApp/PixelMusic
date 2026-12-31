package com.saurav.pixelmusic.presentation.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import android.os.Build
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import kotlinx.coroutines.launch
import androidx.navigation.NavHostController
import com.saurav.pixelmusic.BottomNavItem
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.preferences.NavBarStyle
import com.saurav.pixelmusic.presentation.navigation.Screen
import com.saurav.pixelmusic.presentation.navigation.navigateSafely
import com.saurav.pixelmusic.presentation.navigation.navigateToSettingsSafely
import com.saurav.pixelmusic.presentation.navigation.navigateToTopLevelSafely
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateFloatAsState
import com.saurav.pixelmusic.ui.liquidglass.GlassComponent
import com.saurav.pixelmusic.ui.liquidglass.LocalGlassEffectConfig
import com.saurav.pixelmusic.ui.liquidglass.isGlassAllowed
import com.saurav.pixelmusic.ui.liquidglass.liquidGlass
import com.saurav.pixelmusic.ui.liquidglass.shapes.ContinuousRoundedRectangle



internal val NavBarContentHeight = 84.dp
internal val NavBarCompactContentHeight = 72.dp
internal val NavBarContentHeightFullWidth = NavBarContentHeight
private val MainScreenBottomGradientExtraHeight = 64.dp + MiniPlayerBottomSpacer + 8.dp
internal val MaxNavigationBarBottomInset = 96.dp

internal fun sanitizeNavigationBarBottomInset(systemNavBarInset: Dp): Dp {
    if (!systemNavBarInset.value.isFinite()) return 0.dp
    return systemNavBarInset.coerceIn(0.dp, MaxNavigationBarBottomInset)
}

internal fun calculatePlayerSheetCollapsedTargetY(
    containerHeightPx: Float,
    collapsedContentHeightPx: Float,
    bottomMarginPx: Float,
    bottomSpacerPx: Float
): Float {
    val safeContainerHeightPx = containerHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeCollapsedContentHeightPx = collapsedContentHeightPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeBottomMarginPx = bottomMarginPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val safeBottomSpacerPx = bottomSpacerPx.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
    val maxTargetY = (safeContainerHeightPx - safeCollapsedContentHeightPx).coerceAtLeast(0f)

    return (safeContainerHeightPx - safeCollapsedContentHeightPx - safeBottomMarginPx - safeBottomSpacerPx)
        .coerceIn(0f, maxTargetY)
}

internal fun resolveNavBarContentHeight(compactMode: Boolean): Dp =
    if (compactMode) NavBarCompactContentHeight else NavBarContentHeight

internal fun resolveMainScreenBottomGradientHeight(compactMode: Boolean): Dp =
    resolveNavBarContentHeight(compactMode) + MainScreenBottomGradientExtraHeight

internal fun resolveNavBarSurfaceHeight(
    navBarStyle: String,
    systemNavBarInset: Dp,
    compactMode: Boolean
): Dp {
    return if (navBarStyle == NavBarStyle.FULL_WIDTH) {
        resolveNavBarContentHeight(compactMode) + systemNavBarInset
    } else {
        resolveNavBarContentHeight(compactMode)
    }
}

internal fun resolveNavBarOccupiedHeight(
    systemNavBarInset: Dp,
    compactMode: Boolean
): Dp = resolveNavBarContentHeight(compactMode) + systemNavBarInset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerInternalNavigationBar(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    modifier: Modifier = Modifier,
    navBarStyle: String,
    compactMode: Boolean,
    bottomBarPadding: Dp = 0.dp,
    particleRevealProgressProvider: () -> Float = { 0f },
    onSearchIconDoubleTap: () -> Unit = {}
) {
    if (navBarStyle == NavBarStyle.FULL_WIDTH) {
        DockedNavigationBar(
            navController = navController,
            navItems = navItems,
            currentRoute = currentRoute,
            modifier = modifier,
            compactMode = compactMode,
            bottomBarPadding = bottomBarPadding,
            onSearchIconDoubleTap = onSearchIconDoubleTap
        )
        return
    }

    val latestCurrentRoute by rememberUpdatedState(currentRoute)
    val latestNavigationEnabled by rememberUpdatedState(currentRoute != null)

    val haptic = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    val screenWidth = configuration.screenWidthDp

    // Online pill contains Home, Explore, and Library (Search is detached); offline pill contains Home, Search, and Library.
    val isOfflineNav = com.saurav.pixelmusic.BuildConfig.IS_OFFLINE_EDITION
    val mainItems = remember(navItems, isOfflineNav) {
        if (isOfflineNav) navItems.toImmutableList()
        else navItems.filter { it.screen.route != Screen.Search.route }.toImmutableList()
    }

    val isLargeFont = fontScale > 1.25f
    val isCompactScreen = screenWidth < 400
    val shouldHideLabel = isLargeFont || (isCompactScreen && mainItems.size > 3) || compactMode

    val selectedIndex = mainItems.indexOfFirst { it.screen.route == latestCurrentRoute }

    // IMPORTANT: these sizes must always sum (with the bottom padding below) to
    // exactly resolveNavBarContentHeight(compactMode), because that is the value
    // parent screens use to reserve layout space (mini player position, gradient
    // height, etc). Previously these were hardcoded regardless of compactMode,
    // so when compactMode flipped to true the reserved space shrank to 64dp but
    // the bar kept drawing at 76dp worth of content -> squished/cut-off nav bar.
    //   non-compact: 72dp settings button + 12dp bottom padding = 84dp = NavBarContentHeight
    //   compact:     60dp settings button + 12dp bottom padding = 72dp = NavBarCompactContentHeight
    val isOffline = com.saurav.pixelmusic.BuildConfig.IS_OFFLINE_EDITION
    val toolbarRowHeight = if (compactMode) 40.dp else 48.dp
    val settingsButtonSize = if (compactMode) 60.dp else 72.dp
    val itemIconSize = if (compactMode) 20.dp else 24.dp
    val horizontalOuterPadding = if (isOffline) {
        if (compactMode) 20.dp else 32.dp
    } else {
        if (compactMode) 10.dp else 16.dp
    }
    val itemSpacing = if (compactMode) 8.dp else 12.dp
    val selectedItemWeight = if (isOffline) {
        if (compactMode) 1.6f else 2.0f
    } else {
        if (compactMode) 1.7f else 2.2f
    }
    val maxToolbarWidth = if (compactMode) 272.dp else 310.dp
    val bottomPadding = 12.dp

    val navColorScheme = MaterialTheme.colorScheme
    val isDarkNav = navColorScheme.surface.luminance() < 0.5f
    val pillOuterHaloColor = remember(navColorScheme, isDarkNav) {
        lerpColor(navColorScheme.primary, navColorScheme.scrim, if (isDarkNav) 0.62f else 0.16f)
            .copy(alpha = if (isDarkNav) 0.62f else 0.36f)
    }
    val pillInnerHaloColor = remember(navColorScheme, isDarkNav) {
        navColorScheme.primary.copy(alpha = if (isDarkNav) 0.42f else 0.24f)
    }
    val pillPrismRedColor = remember(navColorScheme) {
        navColorScheme.tertiary.copy(alpha = 0.56f)
    }
    val pillPrismBlueColor = remember(navColorScheme) {
        navColorScheme.secondary.copy(alpha = 0.56f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalOuterPadding, end = horizontalOuterPadding, bottom = bottomPadding),
        horizontalArrangement = if (isOffline) Arrangement.Center else Arrangement.spacedBy(itemSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Material 3 Standard Floating Toolbar: dissolves into blurred RGB prism veil during particle reveal, then solidifies
        HorizontalFloatingToolbar(
            modifier = (if (isOffline) Modifier.widthIn(max = maxToolbarWidth).fillMaxWidth() else Modifier.weight(1f))
                .geminiPillBlurHalo(
                    outerColor = pillOuterHaloColor,
                    innerColor = pillInnerHaloColor,
                    prismRedColor = pillPrismRedColor,
                    prismBlueColor = pillPrismBlueColor,
                    revealProgressProvider = particleRevealProgressProvider,
                    outerBlurRadius = 18.dp,
                    innerBlurRadius = 8.dp
                )
                .graphicsLayer {
                    alpha = lerp(1f, 0.92f, particleRevealProgressProvider().coerceIn(0f, 1f))
                },
            expanded = true,
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
                toolbarContentColor = MaterialTheme.colorScheme.onSurface,
                toolbarContainerColor = MaterialTheme.colorScheme.primary
            ),
            content = {
                Row(
                    modifier = Modifier.fillMaxWidth().height(toolbarRowHeight),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    mainItems.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex

                        val containerColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.background else Color.Transparent,
                            animationSpec = tween(200),
                            label = "container_color_$index"
                        )

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                            animationSpec = tween(200),
                            label = "content_color_$index"
                        )

                        val animatedWeight by animateFloatAsState(
                            targetValue = if (isSelected) selectedItemWeight else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "weight_$index"
                        )

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!latestNavigationEnabled) return@Surface
                                if (latestCurrentRoute != item.screen.route) {
                                    navController.navigateToTopLevelSafely(item.screen.route)
                                } else if (isOffline && item.screen.route == Screen.Search.route) {
                                    onSearchIconDoubleTap()
                                }
                            },
                            modifier = Modifier
                                .weight(animatedWeight)
                                .height(toolbarRowHeight),
                            shape = CircleShape,
                            color = containerColor,
                            contentColor = contentColor
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                val iconRes = if (isSelected && item.selectedIconResId != null && item.selectedIconResId != 0) {
                                    item.selectedIconResId
                                } else {
                                    item.iconResId
                                }

                                Icon(
                                    painter = painterResource(id = iconRes),
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(itemIconSize)
                                )

                                AnimatedVisibility(
                                    visible = isSelected && !shouldHideLabel,
                                    enter = fadeIn(animationSpec = tween(200)) + expandHorizontally(expandFrom = Alignment.Start),
                                    exit = fadeOut(animationSpec = tween(150)) + shrinkHorizontally(shrinkTowards = Alignment.Start)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = item.label,
                                            fontFamily = GoogleSansRounded,
                                            style = if (compactMode) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )

        if (!isOffline) {
            // Detached Search Button
            val isSearchSelected = latestCurrentRoute == Screen.Search.route
            val searchContainerColor = if (isSearchSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
            Surface(
                onClick = {
                    if (!latestNavigationEnabled) return@Surface
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!isSearchSelected) {
                        navController.navigateToTopLevelSafely(Screen.Search.route)
                    } else {
                        onSearchIconDoubleTap()
                    }
                },
                modifier = Modifier
                    .size(settingsButtonSize)
                    .geminiPillBlurHalo(
                        outerColor = pillOuterHaloColor,
                        innerColor = pillInnerHaloColor,
                        prismRedColor = pillPrismRedColor,
                        prismBlueColor = pillPrismBlueColor,
                        revealProgressProvider = particleRevealProgressProvider,
                        outerBlurRadius = 15.dp,
                        innerBlurRadius = 7.dp
                    )
                    .graphicsLayer {
                        alpha = lerp(1f, 0.92f, particleRevealProgressProvider().coerceIn(0f, 1f))
                    },
                shape = CircleShape,
                color = searchContainerColor,
                contentColor = if (isSearchSelected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 8.dp
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_search_24),
                        contentDescription = "Search",
                        modifier = Modifier.size(itemIconSize)
                    )
                }
            }
        }
    }
}

/**
 * Draws a Gemini-style soft feathered blur halo and 99°-axis RGB chromatic prism around the
 * floating navigation pill and detached Search button. During particle reveal (`revealProgress > 0`),
 * the pill boundary blurs and dissolves into the veil/dots with RGB prism dispersion; as particles
 * vanish (`revealProgress -> 0`), the prism fades and the pill solidifies cleanly.
 */
private fun Modifier.geminiPillBlurHalo(
    outerColor: Color,
    innerColor: Color,
    prismRedColor: Color,
    prismBlueColor: Color,
    revealProgressProvider: () -> Float = { 0f },
    outerBlurRadius: Dp = 18.dp,
    innerBlurRadius: Dp = 8.dp
): Modifier = drawWithCache {
    // Allocate fixed-radius BlurMaskFilter paints once per size/density so Skia caches
    // the blurred mask textures across frames instead of re-blurring 8 masks per frame.
    val outerBlurPx = outerBlurRadius.toPx().coerceAtLeast(1f)
    val innerBlurPx = innerBlurRadius.toPx().coerceAtLeast(1f)
    val prismBlurPx = 11.dp.toPx().coerceAtLeast(1f)
    val prismFilter = BlurMaskFilter(prismBlurPx, BlurMaskFilter.Blur.NORMAL)

    val redPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = prismRedColor.toArgb()
        maskFilter = prismFilter
    }
    val bluePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = prismBlueColor.toArgb()
        maskFilter = prismFilter
    }
    val outerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = outerColor.toArgb()
        maskFilter = BlurMaskFilter(outerBlurPx, BlurMaskFilter.Blur.NORMAL)
    }
    val innerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = innerColor.toArgb()
        maskFilter = BlurMaskFilter(innerBlurPx, BlurMaskFilter.Blur.NORMAL)
    }
    val minExpandPx = 1.dp.toPx()
    val maxExpandPx = 6.dp.toPx()
    val maxPrismShiftPx = 4.dp.toPx()

    onDrawBehind {
        val p = revealProgressProvider().coerceIn(0f, 1f)
        // Remove all blur/halo/shadow completely once the particle reveal finishes
        if (p <= 0.002f) return@onDrawBehind

        val expandPx = lerp(minExpandPx, maxExpandPx, p)
        val cornerRadius = size.height * 0.5f + expandPx
        val prismShiftPx = maxPrismShiftPx * p
        val dx = -0.156434f * prismShiftPx
        val dy = 0.987688f * prismShiftPx

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas

            redPaint.alpha = (prismRedColor.alpha * 0.55f * p * 255f).roundToInt().coerceIn(0, 255)
            native.drawRoundRect(
                -expandPx - dx,
                -expandPx - dy,
                size.width + expandPx - dx,
                size.height + expandPx - dy,
                cornerRadius,
                cornerRadius,
                redPaint
            )

            bluePaint.alpha = (prismBlueColor.alpha * 0.55f * p * 255f).roundToInt().coerceIn(0, 255)
            native.drawRoundRect(
                -expandPx + dx,
                -expandPx + dy,
                size.width + expandPx + dx,
                size.height + expandPx + dy,
                cornerRadius,
                cornerRadius,
                bluePaint
            )

            outerPaint.alpha = (outerColor.alpha * 0.55f * p * 255f).roundToInt().coerceIn(0, 255)
            native.drawRoundRect(
                -expandPx,
                -expandPx,
                size.width + expandPx,
                size.height + expandPx,
                cornerRadius,
                cornerRadius,
                outerPaint
            )

            innerPaint.alpha = (innerColor.alpha * 0.45f * p * 255f).roundToInt().coerceIn(0, 255)
            native.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                size.height * 0.5f,
                size.height * 0.5f,
                innerPaint
            )
        }
    }
}

@Composable
private fun DockedNavigationBar(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    modifier: Modifier = Modifier,
    compactMode: Boolean,
    bottomBarPadding: Dp = 0.dp,
    onSearchIconDoubleTap: () -> Unit = {}
) {
    val latestCurrentRoute by rememberUpdatedState(currentRoute)
    val latestNavigationEnabled by rememberUpdatedState(currentRoute != null)
    val haptic = LocalHapticFeedback.current

    // Online commonNavItems omits Search (Default pill detaches it), so synthesize it here
    val dockedItems = remember(navItems) {
        if (navItems.any { it.screen.route == Screen.Search.route }) {
            navItems
        } else {
            (navItems + BottomNavItem(
                label = "Search",
                iconResId = R.drawable.rounded_search_24,
                selectedIconResId = R.drawable.rounded_search_24,
                screen = Screen.Search
            )).toImmutableList()
        }
    }

    val dockedShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
    val topInnerPadding = if (compactMode) 8.dp else 10.dp
    val bottomInnerPadding = bottomBarPadding + if (compactMode) 6.dp else 8.dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = dockedShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = topInnerPadding,
                    bottom = bottomInnerPadding
                ),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            dockedItems.forEach { item ->
                val isSelected = latestCurrentRoute == item.screen.route
                val iconRes = if (isSelected && item.selectedIconResId != null && item.selectedIconResId != 0) {
                    item.selectedIconResId
                } else {
                    item.iconResId
                }

                DockedNavigationBarItem(
                    label = item.label,
                    iconRes = iconRes,
                    isSelected = isSelected,
                    compact = compactMode,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!latestNavigationEnabled) return@DockedNavigationBarItem
                        if (latestCurrentRoute != item.screen.route) {
                            navController.navigateToTopLevelSafely(item.screen.route)
                        } else if (item.screen.route == Screen.Search.route) {
                            onSearchIconDoubleTap()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DockedNavigationBarItem(
    label: String,
    iconRes: Int,
    isSelected: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val coroutineScope = rememberCoroutineScope()
    val tapBounce = remember { Animatable(1f) }

    val pillMaxWidth = if (compact) 56.dp else 64.dp
    val pillHeight = if (compact) 28.dp else 32.dp
    val iconSize = if (compact) 21.dp else 24.dp

    val indicatorWidth by animateDpAsState(
        targetValue = when {
            isSelected -> pillMaxWidth
            isPressed -> pillMaxWidth * 0.78f
            else -> 0.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "docked_nav_indicator_width_$label"
    )
    val indicatorColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            isPressed -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "docked_nav_indicator_color_$label"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "docked_nav_icon_tint_$label"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "docked_nav_label_color_$label"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    coroutineScope.launch {
                        tapBounce.snapTo(0.86f)
                        tapBounce.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.5f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    onClick()
                }
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(width = pillMaxWidth, height = pillHeight)
        ) {
            if (indicatorWidth > 1.dp) {
                Box(
                    modifier = Modifier
                        .size(width = indicatorWidth, height = pillHeight)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
            }
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = tapBounce.value
                        scaleY = tapBounce.value
                    }
            )
        }
        Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))
        Text(
            text = label,
            fontFamily = GoogleSansRounded,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = if (compact) 11.sp else 12.sp,
            lineHeight = if (compact) 14.sp else 16.sp,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelMedium.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
    }
}

@Composable
fun PlayerInternalNavigationRail(
    navController: NavHostController,
    navItems: ImmutableList<BottomNavItem>,
    currentRoute: String?,
    modifier: Modifier = Modifier,
    navBarStyle: String = NavBarStyle.DEFAULT,
    profileAvatarSpec: String = "",
    profileDisplayName: String = "Guest",
    profileAvatarCacheKey: Long = 0L,
    onProfileClick: () -> Unit = { navController.navigateToSettingsSafely() },
    onSearchIconDoubleTap: () -> Unit = {}
) {
    val latestCurrentRoute by rememberUpdatedState(currentRoute)
    val latestNavigationEnabled by rememberUpdatedState(currentRoute != null)
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isCompactHeight = configuration.screenHeightDp < 400

    val railItems = remember(navItems) {
        val base = navItems.filter { it.screen.route != Screen.Search.route }
        val searchItem = navItems.firstOrNull { it.screen.route == Screen.Search.route }
            ?: BottomNavItem(
                label = "Search",
                iconResId = R.drawable.rounded_search_24,
                selectedIconResId = R.drawable.rounded_search_24,
                screen = Screen.Search
            )
        (base + searchItem).toImmutableList()
    }

    val isSettingsSelected = remember(latestCurrentRoute) {
        val route = latestCurrentRoute ?: return@remember false
        route == Screen.Settings.route ||
            route.startsWith("settings") ||
            route == Screen.Profile.route ||
            route == Screen.Accounts.route ||
            route == Screen.About.route ||
            route == Screen.PixelJamSettings.route ||
            route == Screen.PaletteStyle.route ||
            route == Screen.Experimental.route ||
            route == Screen.ArtistSettings.route ||
            route == Screen.MusicLiveWallpaper.route ||
            route == Screen.DelimiterConfig.route ||
            route == Screen.WordDelimiterConfig.route ||
            route == Screen.DeviceCapabilities.route ||
            route == Screen.FeatureCompatibility.route
    }
    val isAtSettingsRoot = latestCurrentRoute == Screen.Settings.route

    val performExpressiveHaptic: (Boolean) -> Unit = remember(view, haptic) {
        { isPrimaryAction ->
            val constant = if (isPrimaryAction) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            if (!view.performHapticFeedback(constant)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val capsuleSpacing = if (isCompactHeight) 2.dp else 4.dp
    val capsuleVerticalPadding = if (isCompactHeight) 6.dp else 8.dp
    val profileSpacing = if (isCompactHeight) 8.dp else 12.dp
    val profileButtonSize = if (isCompactHeight) 48.dp else 54.dp
    val profileAvatarSize = if (isCompactHeight) 38.dp else 42.dp

    if (navBarStyle == NavBarStyle.FULL_WIDTH) {
        val glassConfig = LocalGlassEffectConfig.current
        val useSidePanelGlass = glassConfig.isEnabledFor(GlassComponent.SIDE_PANEL) && isGlassAllowed()
        val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
        val dockedRailShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)

        Surface(
            shape = dockedRailShape,
            color = if (useSidePanelGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = if (useSidePanelGlass) 0.dp else 2.dp,
            shadowElevation = if (useSidePanelGlass) 0.dp else 4.dp,
            modifier = modifier
                .fillMaxHeight()
                .padding(end = 6.dp)
                .then(
                    if (useSidePanelGlass) {
                        Modifier.liquidGlass(
                            config = glassConfig.forSidePanel(isDarkTheme),
                            shape = ContinuousRoundedRectangle(28.dp),
                            outerShadow = false
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Start))
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .verticalScroll(rememberScrollState())
                    .width(78.dp)
                    .padding(vertical = if (isCompactHeight) 8.dp else 14.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 8.dp, Alignment.CenterVertically)
            ) {
                railItems.forEach { item ->
                    val isSelected = latestCurrentRoute == item.screen.route
                    val iconRes = if (isSelected && item.selectedIconResId != null && item.selectedIconResId != 0) {
                        item.selectedIconResId
                    } else {
                        item.iconResId
                    }
                    DockedNavigationBarItem(
                        label = item.label,
                        iconRes = iconRes,
                        isSelected = isSelected,
                        compact = isCompactHeight,
                        onClick = {
                            if (!latestNavigationEnabled) return@DockedNavigationBarItem
                            performExpressiveHaptic(!isSelected)
                            if (item.screen.route == Screen.Search.route && isSelected) {
                                onSearchIconDoubleTap()
                            } else if (!isSelected) {
                                navController.navigateToTopLevelSafely(item.screen.route)
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))

                Surface(
                    onClick = {
                        if (!latestNavigationEnabled) return@Surface
                        performExpressiveHaptic(!isAtSettingsRoot)
                        if (!isAtSettingsRoot) {
                            onProfileClick()
                        }
                    },
                    shape = CircleShape,
                    color = if (isSettingsSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(if (isCompactHeight) 44.dp else 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        if (com.saurav.pixelmusic.BuildConfig.IS_OFFLINE_EDITION) {
                            Icon(
                                painter = painterResource(R.drawable.rounded_settings_24),
                                contentDescription = "Settings",
                                tint = if (isSettingsSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            ProfileAvatar(
                                avatarSpec = profileAvatarSpec,
                                displayName = profileDisplayName,
                                size = if (isCompactHeight) 36.dp else 40.dp,
                                cacheKey = profileAvatarCacheKey,
                                fallbackInitial = "G"
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Start)
            )
            .windowInsetsPadding(
                WindowInsets.navigationBars.only(WindowInsetsSides.Start)
            )
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val glassConfig = LocalGlassEffectConfig.current
        val useSidePanelGlass = glassConfig.isEnabledFor(GlassComponent.SIDE_PANEL) && isGlassAllowed()
        val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
        val railContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh

        // Main Floating Material 3 Expressive Navigation Capsule (or Liquid Glass Side Panel)
        Surface(
            shape = if (useSidePanelGlass) ContinuousRoundedRectangle(30.dp) else AbsoluteSmoothCornerShape(30.dp, 60),
            color = if (useSidePanelGlass) Color.Transparent else railContainerColor,
            tonalElevation = if (useSidePanelGlass) 0.dp else 4.dp,
            shadowElevation = if (useSidePanelGlass) 0.dp else 6.dp,
            modifier = if (useSidePanelGlass) {
                Modifier.liquidGlass(
                    config = glassConfig.forSidePanel(isDarkTheme),
                    shape = ContinuousRoundedRectangle(30.dp),
                    outerShadow = false
                )
            } else {
                Modifier
            }
        ) {
            Column(
                modifier = Modifier
                    .width(68.dp)
                    .padding(vertical = capsuleVerticalPadding, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(capsuleSpacing)
            ) {
                railItems.forEach { item ->
                    val isSelected = latestCurrentRoute == item.screen.route
                    val iconRes = if (isSelected && item.selectedIconResId != null && item.selectedIconResId != 0) {
                        item.selectedIconResId
                    } else {
                        item.iconResId
                    }

                    ExpressiveNavigationRailItem(
                        label = item.label,
                        iconRes = iconRes,
                        isSelected = isSelected,
                        compact = isCompactHeight,
                        onClick = {
                            if (!latestNavigationEnabled) return@ExpressiveNavigationRailItem
                            performExpressiveHaptic(!isSelected)
                            if (item.screen.route == Screen.Search.route && isSelected) {
                                onSearchIconDoubleTap()
                            } else if (!isSelected) {
                                navController.navigateToTopLevelSafely(item.screen.route)
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(profileSpacing))

        // Detached Profile / Settings Expressive Pill
        val profileInteractionSource = remember { MutableInteractionSource() }
        val isProfilePressed by profileInteractionSource.collectIsPressedAsState()
        val profilePressScale by animateFloatAsState(
            targetValue = if (isProfilePressed) 0.88f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "rail_profile_press_scale"
        )
        val profileTapBounce = remember { Animatable(1f) }
        val profileCorner by animateDpAsState(
            targetValue = when {
                isProfilePressed -> 16.dp
                isSettingsSelected -> 18.dp
                else -> profileButtonSize / 2
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "rail_profile_corner"
        )
        val profileContainerColor by animateColorAsState(
            targetValue = if (isSettingsSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            animationSpec = tween(220),
            label = "rail_profile_container_color"
        )

        val profileGlassActive = useSidePanelGlass && !isSettingsSelected
        Surface(
            onClick = {
                if (!latestNavigationEnabled) return@Surface
                performExpressiveHaptic(!isAtSettingsRoot)
                coroutineScope.launch {
                    profileTapBounce.snapTo(0.86f)
                    profileTapBounce.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.48f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                // Tapping while on a Settings sub-screen pops back to Settings root;
                // tapping from any other screen opens Settings cleanly.
                if (!isAtSettingsRoot) {
                    onProfileClick()
                }
            },
            interactionSource = profileInteractionSource,
            shape = if (profileGlassActive) ContinuousRoundedRectangle(profileCorner) else AbsoluteSmoothCornerShape(profileCorner, 60),
            color = if (profileGlassActive) Color.Transparent else profileContainerColor,
            tonalElevation = if (profileGlassActive) 0.dp else 4.dp,
            shadowElevation = if (profileGlassActive) 0.dp else 6.dp,
            modifier = Modifier
                .size(profileButtonSize)
                .graphicsLayer {
                    val combinedScale = profilePressScale * profileTapBounce.value
                    scaleX = combinedScale
                    scaleY = combinedScale
                }
                .then(
                    if (profileGlassActive) {
                        Modifier.liquidGlass(
                            config = glassConfig.forSidePanel(isDarkTheme),
                            shape = ContinuousRoundedRectangle(profileCorner),
                            outerShadow = false
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                if (com.saurav.pixelmusic.BuildConfig.IS_OFFLINE_EDITION) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_settings_24),
                        contentDescription = "Settings",
                        tint = if (isSettingsSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    ProfileAvatar(
                        avatarSpec = profileAvatarSpec,
                        displayName = profileDisplayName,
                        size = profileAvatarSize,
                        cacheKey = profileAvatarCacheKey,
                        fallbackInitial = "G"
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveNavigationRailItem(
    label: String,
    iconRes: Int,
    isSelected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val coroutineScope = rememberCoroutineScope()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rail_item_press_scale_$label"
    )
    val tapBounce = remember { Animatable(1f) }

    val indicatorHeight = if (compact) 30.dp else 34.dp
    val indicatorWidth by animateDpAsState(
        targetValue = when {
            isSelected -> 52.dp
            isPressed -> 44.dp
            else -> 0.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "rail_item_indicator_width_$label"
    )
    val indicatorCorner by animateDpAsState(
        targetValue = when {
            isPressed -> 13.dp
            isSelected -> 17.dp
            else -> 24.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rail_item_indicator_corner_$label"
    )
    val indicatorColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isPressed -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "rail_item_indicator_color_$label"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "rail_item_icon_tint_$label"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
        },
        animationSpec = tween(200),
        label = "rail_item_label_color_$label"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(AbsoluteSmoothCornerShape(20.dp, 60))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    coroutineScope.launch {
                        tapBounce.snapTo(0.84f)
                        tapBounce.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.45f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    onClick()
                }
            )
            .padding(vertical = if (compact) 2.dp else 3.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(width = 52.dp, height = indicatorHeight)
        ) {
            if (indicatorWidth > 1.dp) {
                Box(
                    modifier = Modifier
                        .size(width = indicatorWidth, height = indicatorHeight)
                        .clip(AbsoluteSmoothCornerShape(indicatorCorner, 60))
                        .background(indicatorColor)
                )
            }
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier
                    .size(if (compact) 20.dp else 21.dp)
                    .graphicsLayer {
                        scaleX = tapBounce.value
                        scaleY = tapBounce.value
                    }
            )
        }
        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
        Text(
            text = label,
            fontFamily = GoogleSansRounded,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (compact) 10.sp else 10.5.sp,
            lineHeight = 12.sp,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
    }
}
