package com.saurav.pixelmusic.presentation.components

import androidx.annotation.OptIn
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.currentBackStackEntryAsState
import com.saurav.pixelmusic.presentation.navigation.isMainRootRoute
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel

@OptIn(UnstableApi::class)
@Composable
fun ScreenWrapper(
    navController: androidx.navigation.NavController,
    playerViewModel: PlayerViewModel,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    // Collect without STARTED lifecycle gating so exiting entries (which immediately drop to
    // CREATED while exitTransition/popExitTransition plays) still receive the updated stack
    // and round their corners on Frame 0 of both forward push and backward pop.
    val visibleEntries by navController.visibleEntries.collectAsState()
    val myEntry = lifecycleOwner as? androidx.navigation.NavBackStackEntry

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val isNavigationTarget = myEntry != null && currentBackStackEntry?.id == myEntry.id
    val myRoute = myEntry?.destination?.route
    val targetRoute = currentBackStackEntry?.destination?.route
    val isMainRootScreen = isMainRootRoute(myRoute)
    val hasVisibleNonMainRootScreen =
        (targetRoute != null && !isMainRootRoute(targetRoute)) ||
            visibleEntries.any { entry ->
                entry.destination.route?.let { route -> !isMainRootRoute(route) } == true
            }
    val shouldRunDepthEffects = !isMainRootScreen || hasVisibleNonMainRootScreen

    // True immediately whenever another destination is the active navigation target
    // (covers both outgoing forward-push screens and exiting pop screens without relying on
    // non-reactive Lifecycle.State reads that lag behind forward navigation).
    val isReceding = myEntry != null && currentBackStackEntry != null && !isNavigationTarget

    val depthEasing = remember { CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f) }

    // Subtle dim overlay and rounded corner recession on the background page when a new screen opens.
    val targetDim = if (shouldRunDepthEffects && isReceding) 0.28f else 0f
    val dimAlphaState = animateFloatAsState(
        targetValue = targetDim,
        animationSpec = tween(durationMillis = 420, easing = depthEasing),
        label = "dimAlpha"
    )
    val shouldClipReceding = shouldRunDepthEffects && isReceding

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                if (shouldClipReceding) {
                    shape = RecedingScreenCornerShape
                    clip = true
                } else {
                    clip = false
                }
            }
            .background(MaterialTheme.colorScheme.background)
    ) {
        content()

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = dimAlphaState.value
                    if (alpha > 0.005f) {
                        drawRect(color = Color.Black, alpha = alpha)
                    }
                }
        )
    }
}

private val RecedingScreenCornerShape = RoundedCornerShape(32.dp)
