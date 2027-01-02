package com.saurav.pixelmusic.presentation.components

import android.content.res.Configuration
import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.saurav.pixelmusic.ui.motion.AppMotion
import com.saurav.pixelmusic.ui.motion.MotionCurves
import com.saurav.pixelmusic.ui.motion.MotionGroup
import com.saurav.pixelmusic.ui.motion.spring as motionSpring
import kotlin.math.abs
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.saurav.pixelmusic.ui.liquidglass.LocalGlassEffectConfig
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import com.saurav.pixelmusic.ui.liquidglass.frostedSheetGlass
import com.saurav.pixelmusic.ui.liquidglass.isGlassAllowed
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * CompositionLocal providing a helper lambda to trigger a smooth animated dismiss
 * from any child composable inside [SmoothModalBottomSheet].
 */
val LocalSmoothDismiss = compositionLocalOf<((() -> Unit)?) -> Unit> {
    { it?.invoke() }
}

/**
 * Resting overlap depth (in px from the top of the bottom sheet) occupied by
 * [SmoothModalBottomSheet]'s `floatingOverlayPreviewContent`. Invariant to sheet
 * drag/open/close `translationY` so inner options never jump or scatter mid-animation.
 */
val LocalFloatingPreviewOverlapPx = compositionLocalOf { 0f }

/**
 * Stabilized IME visibility inside the active portrait [SmoothModalBottomSheet].
 * Stays `true` across momentary focus-handoff IME dips (e.g. switching between username and
 * password fields) so inner sheets don't re-add navigation-bar padding mid-typing.
 */
val LocalSheetImeActive = compositionLocalOf { false }

/**
 * Symmetrical 3-dome expressive top-edge [Shape] for portrait [SmoothModalBottomSheet] containers:
 * three gentle rounded crests (left, centered over the drag handle, and right) separated by
 * two shallow smooth valleys, curving seamlessly into the left and right edges.
 */
private class WavyTopSheetShape(
    private val valleyDip: Dp = 9.dp,
    private val cornerDrop: Dp = 42.dp
) : Shape {
    private var cachedSize: Size = Size.Unspecified
    private var cachedDensity: Float = -1f
    private var cachedOutline: Outline? = null

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val existing = cachedOutline
        if (existing != null && cachedSize == size && cachedDensity == density.density) {
            return existing
        }
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val dipY = with(density) { valleyDip.toPx() }.coerceAtMost(h * 0.08f)
        val cornerY = with(density) { cornerDrop.toPx() }.coerceAtMost(h * 0.25f)

        val path = Path().apply {
            // Left vertical edge curving smoothly up to Crest 1
            moveTo(0f, cornerY)
            cubicTo(0f, cornerY * 0.36f, 0.07f * w, 0f, 0.165f * w, 0f)
            // Crest 1 -> Valley 1
            cubicTo(0.225f * w, 0f, 0.255f * w, dipY, 0.31f * w, dipY)
            // Valley 1 -> Center Crest 2 (centered above the drag handle)
            cubicTo(0.375f * w, dipY, 0.415f * w, 0f, 0.50f * w, 0f)
            // Center Crest 2 -> Valley 2
            cubicTo(0.585f * w, 0f, 0.625f * w, dipY, 0.69f * w, dipY)
            // Valley 2 -> Crest 3
            cubicTo(0.745f * w, dipY, 0.775f * w, 0f, 0.835f * w, 0f)
            // Crest 3 curving smoothly down to right vertical edge
            cubicTo(0.93f * w, 0f, w, cornerY * 0.36f, w, cornerY)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        val outline = Outline.Generic(path)
        cachedSize = size
        cachedDensity = density.density
        cachedOutline = outline
        return outline
    }
}

private val SheetOpenEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val SheetCloseEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * PixelMusic bottom sheet motion constants.
 * Uses a single normalized offset (1f = off-screen below, 0f = fully open) so every sheet
 * shares the same physical feel regardless of its content height.
 */
private const val MaxSheetHeightFraction = 0.86f
private const val FlingCloseThresholdPxPerSec = 1200f
private const val DragCloseThresholdFraction = 0.35f
private const val MaxScrimAlpha = 0.50f

val SmoothBottomSheetOpenSpec: FiniteAnimationSpec<Float> = tween(
    durationMillis = 320,
    easing = SheetOpenEasing
)

val SmoothBottomSheetCloseSpec: FiniteAnimationSpec<Float> = tween(
    durationMillis = 560,
    easing = SheetCloseEasing
)

/**
 * Pre-allocated rounded shapes (0.dp .. 28.dp in 0.5.dp steps) so the receding background
 * in MainActivity never allocates per-frame Shape objects during sheet motion.
 */
const val BottomSheetBackdropMaxStep: Int = 28

val BottomSheetBackdropShape: RoundedCornerShape = RoundedCornerShape(28.dp)

val BottomSheetBackdropShapes: Array<RoundedCornerShape> =
    Array(BottomSheetBackdropMaxStep + 1) { step ->
        RoundedCornerShape(step.dp)
    }

/**
 * Coordinates the live background recede / rounded-corner animation in
 * [com.saurav.pixelmusic.MainActivity] whenever any [SmoothModalBottomSheet]
 * opens, is dragged, or closes.
 *
 * [livePresence] is updated continuously (0f = closed, 1f = fully open) and read
 * strictly inside `graphicsLayer` in MainActivity so zero root recompositions occur.
 */
object BottomSheetSceneController {
    private val nextId = AtomicInteger(1)
    private val activeSheetPresence = HashMap<Int, Float>()
    private val animatingSheets = HashSet<Int>()

    var livePresence by mutableFloatStateOf(0f)
        private set

    @Volatile
    var isAnySheetAnimating: Boolean = false
        private set

    fun allocateSheetId(): Int = nextId.getAndIncrement()

    fun setSheetAnimating(id: Int, animating: Boolean) {
        val changed = if (animating) animatingSheets.add(id) else animatingSheets.remove(id)
        if (changed) {
            isAnySheetAnimating = animatingSheets.isNotEmpty()
        }
    }

    fun updateSheetPresence(id: Int, presence: Float) {
        val clamped = presence.coerceIn(0f, 1f)
        activeSheetPresence[id] = clamped
        recomputePresence()
    }

    fun updateSheetTarget(id: Int, fraction: Float) {
        updateSheetPresence(id, fraction)
    }

    fun removeSheet(id: Int) {
        if (animatingSheets.remove(id)) {
            isAnySheetAnimating = animatingSheets.isNotEmpty()
        }
        if (activeSheetPresence.remove(id) != null) {
            recomputePresence()
        }
    }

    private fun recomputePresence() {
        var maxVal = 0f
        for (v in activeSheetPresence.values) {
            if (v > maxVal) maxVal = v
        }
        if (maxVal == 0f || maxVal == 1f || abs(maxVal - livePresence) >= 0.002f) {
            livePresence = maxVal
        }
    }
}

internal class BottomSheetOverlayEntry(
    val id: Int,
    val content: MutableState<@Composable () -> Unit>,
)

/**
 * In-window overlay host mounted once at the root of [com.saurav.pixelmusic.MainActivity].
 * Rendering [SmoothModalBottomSheet] inside the Activity's single ViewRootImpl eliminates
 * per-open Android Dialog window/Surface creation stalls, focus transitions, and dual-window
 * frame desync between the rising sheet and the receding backdrop.
 */
@Stable
class BottomSheetOverlayHostState {
    internal val entries = mutableStateListOf<BottomSheetOverlayEntry>()

    internal fun upsert(id: Int, content: @Composable () -> Unit) {
        val existing = entries.firstOrNull { it.id == id }
        if (existing != null) {
            existing.content.value = content
        } else {
            entries.add(BottomSheetOverlayEntry(id, mutableStateOf(content)))
        }
    }

    internal fun remove(id: Int) {
        entries.removeAll { it.id == id }
    }
}

val LocalBottomSheetOverlayHost = staticCompositionLocalOf<BottomSheetOverlayHostState?> { null }

@Composable
fun BottomSheetOverlayHost(
    hostState: BottomSheetOverlayHostState,
    modifier: Modifier = Modifier,
) {
    if (hostState.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        for (entry in hostState.entries) {
            key(entry.id) {
                entry.content.value()
            }
        }
    }
}

@Composable
private fun SheetWindowOrOverlay(
    entryId: Int,
    shouldDismissOnBackPress: Boolean,
    isDismissing: Boolean,
    onBack: () -> Unit,
    body: @Composable (isDialogFallback: Boolean) -> Unit,
) {
    val localView = LocalView.current
    val isInsideDialogWindow = remember(localView) {
        var parent = localView.parent
        var found = false
        while (parent != null) {
            if (parent is DialogWindowProvider) {
                found = true
                break
            }
            parent = parent.parent
        }
        found
    }
    val overlayHost = LocalBottomSheetOverlayHost.current
    if (overlayHost != null && !isInsideDialogWindow) {
        val latestCallerLocals = rememberUpdatedState(currentCompositionLocalContext)
        val latestOnBack = rememberUpdatedState(onBack)
        val latestBody = rememberUpdatedState(body)
        val latestIsDismissing = rememberUpdatedState(isDismissing)
        val latestShouldDismissOnBackPress = rememberUpdatedState(shouldDismissOnBackPress)

        DisposableEffect(overlayHost, entryId) {
            overlayHost.upsert(entryId) {
                CompositionLocalProvider(latestCallerLocals.value) {
                    BackHandler(
                        enabled = !latestIsDismissing.value && latestShouldDismissOnBackPress.value
                    ) {
                        latestOnBack.value()
                    }
                    latestBody.value(false)
                }
            }
            onDispose {
                overlayHost.remove(entryId)
            }
        }
    } else {
        Dialog(
            onDismissRequest = { if (!isDismissing) onBack() },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogView = LocalView.current
            DisposableEffect(dialogView) {
                (dialogView.parent as? DialogWindowProvider)?.window?.let { win ->
                    win.setDimAmount(0f)
                    win.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
                }
                onDispose { }
            }

            DisposableEffect(dialogView, shouldDismissOnBackPress) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldDismissOnBackPress) {
                    val dispatcher = dialogView.findOnBackInvokedDispatcher()
                    val callback = OnBackInvokedCallback { onBack() }
                    dispatcher?.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                        callback
                    )
                    onDispose { dispatcher?.unregisterOnBackInvokedCallback(callback) }
                } else {
                    onDispose { }
                }
            }

            BackHandler(enabled = !isDismissing && shouldDismissOnBackPress) {
                onBack()
            }

            body(true)
        }
    }
}

/**
 * Compatibility state holder exposing [BottomSheetSceneController.livePresence].
 */
@Composable
fun rememberBottomSheetZoomProgress(): State<Float> {
    return remember { derivedStateOf { BottomSheetSceneController.livePresence } }
}

/**
 * PixelMusic's custom full-screen [Dialog]-backed modal bottom sheet.
 *
 * Built for PixelMusic with:
 * - Single fractional offset (1f -> 0f) so short and tall sheets animate with identical timing
 * - Entrance held until measured and drawn once off-screen (eliminating first-frame pop)
 * - Continuous drag + nested-scroll handoff with release velocity carried directly into the settle spring
 * - Interruptible entrance (grabbing mid-open takes over seamlessly) and uninterruptible exit
 * - Live background recede (`livePresence`) driving MainActivity's `graphicsLayer` with zero recomposition
 * - Existing frosted glass appearance (`frostedSheetGlass`) preserved untouched when Liquid Glass is active
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SmoothModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    sheetState: SheetState? = null,
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    @Suppress("UNUSED_PARAMETER")
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    @Suppress("UNUSED_PARAMETER")
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets(0, 0, 0, 0) },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
    slowAndSmooth: Boolean = false,
    showEnergyAura: Boolean = false,
    smoothHeightChanges: Boolean = false,
    topPreviewContent: (@Composable BoxScope.() -> Unit)? = null,
    floatingOverlayPreviewContent: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val latestOnDismissRequest by rememberUpdatedState(onDismissRequest)
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val glassConfig = LocalGlassEffectConfig.current
    val useFrostedGlass = glassConfig.globalEnabled && isGlassAllowed()

    val sheetCurve = MotionCurves[MotionGroup.SHEETS]
    val openSpring = remember(slowAndSmooth, sheetCurve) {
        MotionGroup.SHEETS.motionSpring(
            dampingRatio = 1.0f,
            stiffness = if (slowAndSmooth) 190f else 240f,
            visibilityThreshold = 0.0005f,
        )
    }
    val closeSpring = remember(slowAndSmooth, sheetCurve) {
        MotionGroup.SHEETS.motionSpring(
            dampingRatio = 1.0f,
            stiffness = if (slowAndSmooth) 240f else 310f,
            visibilityThreshold = 0.0005f,
        )
    }

    // In landscape mode, present bottom sheets as a GPU-driven right-side modal panel.
    if (isLandscape) {
        val sheetId = remember { BottomSheetSceneController.allocateSheetId() }
        val density = LocalDensity.current
        val panelWidthDp = (configuration.screenWidthDp.dp * 0.50f).coerceIn(320.dp, 460.dp)
        val panelWidthPx = with(density) { panelWidthDp.toPx() }
        val offset = remember { Animatable(1f) }
        var isDragging by remember { mutableStateOf(false) }
        var dragOffset by remember { mutableFloatStateOf(1f) }
        var isDismissing by remember { mutableStateOf(false) }
        var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

        fun currentLandscapeOffset(): Float = if (isDragging) dragOffset else offset.value

        DisposableEffect(sheetId) {
            onDispose { BottomSheetSceneController.removeSheet(sheetId) }
        }

        SideEffect {
            BottomSheetSceneController.setSheetAnimating(
                sheetId,
                isDragging || offset.isRunning || isDismissing
            )
        }

        LaunchedEffect(Unit) {
            withFrameNanos { }
            if (!isDismissing && !isDragging) {
                if (!AppMotion.enabled) {
                    offset.snapTo(0f)
                } else {
                    withContext(AppMotion.durationScale) {
                        offset.animateTo(targetValue = 0f, animationSpec = openSpring)
                    }
                }
            }
        }

        fun dismissRightSheetSmoothly(
            initialVelocity: Float = 0f,
            afterDismiss: (() -> Unit)? = null
        ) {
            if (isDismissing) return
            val start = currentLandscapeOffset().coerceIn(0f, 1f)
            settleJob?.cancel()
            isDismissing = true
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    offset.snapTo(start)
                    isDragging = false
                    if (!AppMotion.enabled) {
                        offset.snapTo(1f)
                    } else {
                        withContext(AppMotion.durationScale) {
                            offset.animateTo(
                                targetValue = 1f,
                                animationSpec = closeSpring,
                                initialVelocity = initialVelocity
                            )
                        }
                    }
                } finally {
                    BottomSheetSceneController.removeSheet(sheetId)
                    latestOnDismissRequest()
                    afterDismiss?.invoke()
                }
            }
        }

        SheetWindowOrOverlay(
            entryId = sheetId,
            shouldDismissOnBackPress = properties.shouldDismissOnBackPress,
            isDismissing = isDismissing,
            onBack = { dismissRightSheetSmoothly() },
        ) { isDialogFallback ->
            val landscapePreviewContent = topPreviewContent ?: floatingOverlayPreviewContent
            val effectiveScrimAlpha = if (landscapePreviewContent != null) 0.66f else MaxScrimAlpha
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val presence = (1f - currentLandscapeOffset()).coerceIn(0f, 1f)
                            alpha = effectiveScrimAlpha * presence
                        }
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isDismissing) dismissRightSheetSmoothly()
                        }
                )

                if (landscapePreviewContent != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = panelWidthDp + 16.dp, top = 16.dp, bottom = 16.dp)
                            .graphicsLayer {
                                val presence = (1f - currentLandscapeOffset()).coerceIn(0f, 1f)
                                alpha = presence
                                val s = 0.88f + 0.12f * presence
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center,
                        content = landscapePreviewContent
                    )
                }

                val landscapeSheetShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(panelWidthDp)
                        .fillMaxHeight()
                        .pointerInput(panelWidthPx) {
                            val tracker = VelocityTracker()
                            var cumulativeDragX = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    if (!isDismissing) {
                                        settleJob?.cancel()
                                        tracker.resetTracking()
                                        cumulativeDragX = 0f
                                        dragOffset = currentLandscapeOffset().coerceIn(0f, 1f)
                                        isDragging = true
                                        if (offset.isRunning) {
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.stop() }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (!isDismissing) {
                                        val vx = tracker.calculateVelocity().x
                                        val travel = panelWidthPx.coerceAtLeast(1f)
                                        val normalizedVel = (vx / travel).coerceIn(-6f, 6f)
                                        val start = currentLandscapeOffset().coerceIn(0f, 1f)
                                        val shouldClose = vx > FlingCloseThresholdPxPerSec ||
                                            (start > DragCloseThresholdFraction && vx > -FlingCloseThresholdPxPerSec * 0.5f)
                                        if (shouldClose) {
                                            dismissRightSheetSmoothly(initialVelocity = normalizedVel.coerceAtLeast(0f))
                                        } else {
                                            settleJob?.cancel()
                                            settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                offset.snapTo(start)
                                                isDragging = false
                                                if (!AppMotion.enabled) {
                                                    offset.snapTo(0f)
                                                } else {
                                                    withContext(AppMotion.durationScale) {
                                                        offset.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = openSpring,
                                                            initialVelocity = normalizedVel
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    if (!isDismissing) {
                                        val start = currentLandscapeOffset().coerceIn(0f, 1f)
                                        settleJob?.cancel()
                                        settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            offset.snapTo(start)
                                            isDragging = false
                                            if (!AppMotion.enabled) {
                                                offset.snapTo(0f)
                                            } else {
                                                withContext(AppMotion.durationScale) {
                                                    offset.animateTo(0f, animationSpec = openSpring)
                                                }
                                            }
                                        }
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    if (!isDismissing) {
                                        change.consume()
                                        cumulativeDragX += dragAmount
                                        tracker.addPosition(change.uptimeMillis, Offset(cumulativeDragX, 0f))
                                        val travel = panelWidthPx.coerceAtLeast(1f)
                                        dragOffset = (dragOffset + dragAmount / travel).coerceIn(0f, 1f)
                                    }
                                }
                            )
                        }
                        .graphicsLayer {
                            translationX = (currentLandscapeOffset() * panelWidthPx).coerceAtLeast(0f)
                        }
                        .then(
                            if (useFrostedGlass || !showEnergyAura) {
                                Modifier
                            } else {
                                Modifier.energyAuraLeftEdgeReaction(
                                    cornerRadius = 28.dp,
                                    bandWidth = 196.dp,
                                    outerSpread = 78.dp,
                                    surfaceColor = containerColor,
                                    continuous = true
                                )
                            }
                        ),
                    shape = landscapeSheetShape,
                    color = if (useFrostedGlass) Color.Transparent else containerColor,
                    contentColor = contentColor,
                    tonalElevation = if (useFrostedGlass) 0.dp else tonalElevation,
                    shadowElevation = if (useFrostedGlass) 0.dp else 12.dp
                ) {
                    CompositionLocalProvider(
                        LocalSmoothDismiss provides { afterDismiss ->
                            dismissRightSheetSmoothly(afterDismiss = afterDismiss)
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (useFrostedGlass) {
                                        Modifier.frostedSheetGlass(
                                            shape = landscapeSheetShape,
                                            containerColor = containerColor,
                                            frozen = { isDragging || offset.isRunning || isDismissing },
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .statusBarsPadding()
                                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                .padding(top = 12.dp)
                        ) {
                            content()
                        }
                    }
                    if (isDialogFallback) {
                        SourceSyncBeaconHost(usePopup = true)
                        PixelToastHost(usePopup = true)
                    }
                }
            }
        }
        return
    }

    // Portrait mode: custom full-screen Dialog sheet engine with live background recede.
    val sheetId = remember { BottomSheetSceneController.allocateSheetId() }
    val offset = remember { Animatable(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(1f) }
    var dialogHeightPx by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var floatingPreviewHeightPx by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var nestedDragActive by remember { mutableStateOf(false) }

    fun currentPortraitOffset(): Float = if (isDragging) dragOffset else offset.value

    fun syncPresence(currentOffset: Float) {
        val presence = if (sheetHeightPx > 0f) {
            (1f - currentOffset).coerceIn(0f, 1f)
        } else {
            0f
        }
        BottomSheetSceneController.updateSheetPresence(sheetId, presence)
    }

    DisposableEffect(sheetId) {
        onDispose {
            BottomSheetSceneController.removeSheet(sheetId)
        }
    }

    SideEffect {
        BottomSheetSceneController.setSheetAnimating(
            sheetId,
            isDragging || offset.isRunning || isDismissing
        )
    }

    // Hold entrance until the sheet is measured and settled off-screen so Frame-1
    // glyph/path rasterization never eats the start of the opening spring.
    LaunchedEffect(Unit) {
        snapshotFlow { sheetHeightPx }.first { it > 0f }
        withFrameNanos { }
        withFrameNanos { }
        if (!isDismissing && !isDragging) {
            if (!AppMotion.enabled) {
                offset.snapTo(0f)
                syncPresence(0f)
            } else {
                withContext(AppMotion.durationScale) {
                    offset.animateTo(
                        targetValue = 0f,
                        animationSpec = openSpring
                    ) {
                        syncPresence(value)
                    }
                }
            }
        }
    }

    fun dismissSmoothly(
        initialVelocity: Float = 0f,
        afterDismiss: (() -> Unit)? = null
    ) {
        if (isDismissing) return
        val start = currentPortraitOffset().coerceIn(0f, 1f)
        settleJob?.cancel()
        nestedDragActive = false
        isDismissing = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                offset.snapTo(start)
                isDragging = false
                if (!AppMotion.enabled) {
                    offset.snapTo(1f)
                    syncPresence(1f)
                } else {
                    withContext(AppMotion.durationScale) {
                        offset.animateTo(
                            targetValue = 1f,
                            animationSpec = closeSpring,
                            initialVelocity = initialVelocity
                        ) {
                            syncPresence(value)
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                BottomSheetSceneController.removeSheet(sheetId)
                latestOnDismissRequest()
                afterDismiss?.invoke()
            }
        }
    }

    fun settleFromDrag(velocityYPxPerSec: Float) {
        if (isDismissing) return
        val start = currentPortraitOffset().coerceIn(0f, 1f)
        nestedDragActive = false
        if (start <= 0.001f && velocityYPxPerSec <= 0f) {
            settleJob?.cancel()
            settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                offset.snapTo(0f)
                isDragging = false
                syncPresence(0f)
            }
            return
        }
        val travel = sheetHeightPx.coerceAtLeast(1f)
        val normalizedVelocity = (velocityYPxPerSec / travel).coerceIn(-6f, 6f)
        val shouldClose = velocityYPxPerSec > FlingCloseThresholdPxPerSec ||
            (start > DragCloseThresholdFraction && velocityYPxPerSec > -FlingCloseThresholdPxPerSec * 0.5f)
        if (shouldClose) {
            dismissSmoothly(initialVelocity = normalizedVelocity.coerceAtLeast(0f))
        } else {
            settleJob?.cancel()
            settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                offset.snapTo(start)
                isDragging = false
                if (!AppMotion.enabled) {
                    offset.snapTo(0f)
                    syncPresence(0f)
                } else {
                    withContext(AppMotion.durationScale) {
                        offset.animateTo(
                            targetValue = 0f,
                            animationSpec = openSpring,
                            initialVelocity = normalizedVelocity
                        ) {
                            syncPresence(value)
                        }
                    }
                }
            }
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isDismissing || source != NestedScrollSource.UserInput) return Offset.Zero
                val current = currentPortraitOffset()
                // While the sheet is partially pulled down, upward drags restore the sheet first
                // before the inner scrollable list resumes scrolling.
                if (available.y < 0f && current > 0f && sheetHeightPx > 0f) {
                    if (!isDragging) {
                        settleJob?.cancel()
                        dragOffset = current.coerceIn(0f, 1f)
                        isDragging = true
                        if (offset.isRunning) {
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.stop() }
                        }
                    }
                    nestedDragActive = true
                    val currentPx = dragOffset * sheetHeightPx
                    val consumedY = available.y.coerceAtLeast(-currentPx)
                    dragOffset = ((currentPx + consumedY) / sheetHeightPx).coerceIn(0f, 1f)
                    syncPresence(dragOffset)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isDismissing || source != NestedScrollSource.UserInput) return Offset.Zero
                // Downward overscroll when inner list is at top pulls the sheet down seamlessly.
                if (available.y > 0f && sheetHeightPx > 0f) {
                    if (!isDragging) {
                        settleJob?.cancel()
                        dragOffset = currentPortraitOffset().coerceIn(0f, 1f)
                        isDragging = true
                        if (offset.isRunning) {
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.stop() }
                        }
                    }
                    nestedDragActive = true
                    dragOffset = (dragOffset + available.y / sheetHeightPx).coerceIn(0f, 1f)
                    syncPresence(dragOffset)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isDismissing && nestedDragActive) {
                    settleFromDrag(available.y)
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!isDismissing && nestedDragActive) {
                    settleFromDrag(available.y)
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
        }
    }

    val maxSheetHeightDp = (configuration.screenHeightDp * MaxSheetHeightFraction).dp

    SheetWindowOrOverlay(
        entryId = sheetId,
        shouldDismissOnBackPress = properties.shouldDismissOnBackPress,
        isDismissing = isDismissing,
        onBack = { dismissSmoothly() },
    ) { isDialogFallback ->
        val density = LocalDensity.current
        val rawImeBottomPx = WindowInsets.ime.getBottom(density)
        var stabilizedImeTargetPx by remember { mutableIntStateOf(0) }
        LaunchedEffect(rawImeBottomPx) {
            if (rawImeBottomPx > 0) {
                stabilizedImeTargetPx = rawImeBottomPx
            } else if (stabilizedImeTargetPx > 0) {
                // Absorb brief 0px IME dips during focus handoff between text/password fields.
                delay(140L)
                stabilizedImeTargetPx = 0
            }
        }

        val animatedImeBottomPx = remember { Animatable(0f) }
        LaunchedEffect(stabilizedImeTargetPx) {
            val target = stabilizedImeTargetPx.toFloat()
            if (!AppMotion.enabled) {
                animatedImeBottomPx.snapTo(target)
            } else {
                val spec = if (target > 0f) {
                    spring<Float>(dampingRatio = 1.0f, stiffness = 520f)
                } else {
                    tween<Float>(durationMillis = 240, easing = FastOutSlowInEasing)
                }
                withContext(AppMotion.durationScale) {
                    animatedImeBottomPx.animateTo(targetValue = target, animationSpec = spec)
                }
            }
        }
        val imeBottomDp = with(density) { animatedImeBottomPx.value.coerceAtLeast(0f).toDp() }
        val isSheetImeActive = stabilizedImeTargetPx > 0 || animatedImeBottomPx.value > 1f

        var contentSizeAnimationEnabled by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            snapshotFlow { sheetHeightPx }.first { it > 0f }
            withFrameNanos { }
            withFrameNanos { }
            contentSizeAnimationEnabled = true
        }

        val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val statusBarTopDp = with(density) { statusBarTopPx.toDp() }
        val effectiveMaxSheetHeightDp = if (isSheetImeActive) {
            (configuration.screenHeightDp.dp - statusBarTopDp - 16.dp).coerceAtLeast(maxSheetHeightDp)
        } else {
            maxSheetHeightDp
        }
        val floatingTopPadPx = with(density) { 12.dp.toPx() }
        // Resting (offset == 0f) overlap depth of the floating preview from the top of the sheet.
        // Completely invariant to sheet translationY so items never scatter during open/close/drag.
        val restingOverlapDepthPx = if (
            floatingOverlayPreviewContent != null &&
            dialogHeightPx > 0f &&
            sheetHeightPx > 0f &&
            floatingPreviewHeightPx > 0f
        ) {
            val sheetRestingTopPx = dialogHeightPx - sheetHeightPx
            val previewRestingBottomPx = statusBarTopPx + floatingTopPadPx + floatingPreviewHeightPx
            (previewRestingBottomPx - sheetRestingTopPx).coerceAtLeast(0f)
        } else {
            0f
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (floatingOverlayPreviewContent != null) {
                        Modifier.onSizeChanged { size ->
                            if (size.height > 0) {
                                dialogHeightPx = size.height.toFloat()
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            val effectivePortraitScrim = if (topPreviewContent != null || floatingOverlayPreviewContent != null) 0.68f else MaxScrimAlpha
            // Live-synced dim scrim inside the Dialog (alpha tracks presence in graphicsLayer).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val presence = if (sheetHeightPx > 0f) {
                            (1f - currentPortraitOffset()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        alpha = effectivePortraitScrim * presence
                    }
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!isDismissing) dismissSmoothly()
                    }
            )

            // Floating Live Preview Stage centered in the open dimmed area above the bottom sheet.
            if (topPreviewContent != null) {
                val previewBottomPad = with(LocalDensity.current) { sheetHeightPx.toDp() }.coerceAtLeast(180.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = previewBottomPad + 8.dp)
                        .graphicsLayer {
                            val presence = if (sheetHeightPx > 0f) {
                                (1f - currentPortraitOffset()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            alpha = presence
                            val s = 0.88f + 0.12f * presence
                            scaleX = s
                            scaleY = s
                            translationY = (1f - presence) * 28.dp.toPx()
                        },
                    contentAlignment = Alignment.Center,
                    content = topPreviewContent
                )
            }

            // Sheet surface aligned to bottom edge; pointerInput/nestedScroll stay BEFORE
            // graphicsLayer translationY so touch deltas are measured in untranslated space.
            Box(
                modifier = modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = sheetMaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = effectiveMaxSheetHeightDp)
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            sheetHeightPx = size.height.toFloat()
                        }
                    }
                    .nestedScroll(nestedScrollConnection)
                    .pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        var cumulativeDragY = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                if (!isDismissing) {
                                    settleJob?.cancel()
                                    tracker.resetTracking()
                                    cumulativeDragY = 0f
                                    dragOffset = currentPortraitOffset().coerceIn(0f, 1f)
                                    isDragging = true
                                    if (offset.isRunning) {
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.stop() }
                                    }
                                }
                            },
                            onDragEnd = {
                                if (!isDismissing) {
                                    settleFromDrag(tracker.calculateVelocity().y)
                                }
                            },
                            onDragCancel = {
                                if (!isDismissing) {
                                    settleFromDrag(0f)
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (!isDismissing && sheetHeightPx > 0f) {
                                    change.consume()
                                    cumulativeDragY += dragAmount
                                    tracker.addPosition(change.uptimeMillis, Offset(0f, cumulativeDragY))
                                    dragOffset = (dragOffset + dragAmount / sheetHeightPx).coerceIn(0f, 1f)
                                    syncPresence(dragOffset)
                                }
                            }
                        )
                    }
                    .graphicsLayer {
                        val h = sheetHeightPx
                        if (h <= 0f) {
                            // Keep invisible until measured so first frame never flashes in place.
                            alpha = 0f
                        } else {
                            alpha = 1f
                            translationY = (currentPortraitOffset() * h).coerceAtLeast(0f)
                        }
                    }
            ) {
                val wavyPortraitShape: Shape = remember { WavyTopSheetShape() }
                val sheetContentSizeModifier = if (smoothHeightChanges) {
                    Modifier.animateContentSize(
                        animationSpec = if (contentSizeAnimationEnabled) {
                            tween(durationMillis = 280, easing = FastOutSlowInEasing)
                        } else {
                            snap()
                        },
                        alignment = Alignment.TopCenter
                    )
                } else {
                    Modifier
                }
                CompositionLocalProvider(
                    LocalSmoothDismiss provides { afterDismiss ->
                        dismissSmoothly(afterDismiss = afterDismiss)
                    },
                    LocalFloatingPreviewOverlapPx provides restingOverlapDepthPx,
                    LocalSheetImeActive provides isSheetImeActive
                ) {
                    if (useFrostedGlass) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .frostedSheetGlass(
                                    shape = wavyPortraitShape,
                                    containerColor = containerColor,
                                    frozen = { isDragging || offset.isRunning || isDismissing },
                                )
                                .padding(top = 8.dp, bottom = imeBottomDp)
                        ) {
                            if (dragHandle != null) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    dragHandle()
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(sheetContentSizeModifier)
                            ) {
                                content()
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (showEnergyAura) {
                                        Modifier.energyAuraTopEdgeReaction(
                                            cornerRadius = 28.dp,
                                            bandHeight = 196.dp,
                                            outerSpread = 78.dp,
                                            surfaceColor = containerColor,
                                            continuous = true
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            shape = wavyPortraitShape,
                            color = containerColor,
                            contentColor = contentColor,
                            tonalElevation = tonalElevation,
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = imeBottomDp)
                            ) {
                                if (dragHandle != null) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        dragHandle()
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(sheetContentSizeModifier)
                                ) {
                                    content()
                                }
                            }
                        }
                    }
                }
                if (isDialogFallback) {
                    SourceSyncBeaconHost(usePopup = true)
                    PixelToastHost(usePopup = true)
                }
            }

            // Floating overlay preview rendered ABOVE the wavy sheet so tall previews can span
            // both the open blank area and the upper-right side of the sheet seamlessly.
            if (floatingOverlayPreviewContent != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 12.dp, end = 16.dp)
                        .onSizeChanged { size ->
                            if (size.height > 0) {
                                floatingPreviewHeightPx = size.height.toFloat()
                            }
                        }
                        .graphicsLayer {
                            val cur = currentPortraitOffset()
                            val presence = if (sheetHeightPx > 0f) {
                                (1f - cur).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            alpha = presence
                            val s = 0.90f + 0.10f * presence
                            scaleX = s
                            scaleY = s
                            translationY = (cur * sheetHeightPx * 0.45f).coerceAtLeast(0f)
                        },
                    contentAlignment = Alignment.TopEnd,
                    content = floatingOverlayPreviewContent
                )
            }
        }
    }
}

/**
 * PixelMusic expressive replacement for Material `AlertDialog`, backed by [SmoothModalBottomSheet].
 *
 * Accepts the same high-level slots as `AlertDialog` (`icon`, `title`, `text`, `confirmButton`,
 * `dismissButton`) while presenting inside a smooth, slow-animated wavy bottom sheet with
 * keyboard/nav-bar insets and rounded PixelMusic typography.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SmoothAlertBottomSheet(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tonalElevation: Dp = 0.dp,
    properties: DialogProperties = DialogProperties(),
    slowAndSmooth: Boolean = true,
) {
    SmoothModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = shape,
        containerColor = containerColor,
        contentColor = titleContentColor,
        tonalElevation = tonalElevation,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = properties.dismissOnBackPress
        ),
        slowAndSmooth = slowAndSmooth,
        smoothHeightChanges = true,
    ) {
        val isSheetImeActive = LocalSheetImeActive.current
        val navBarBottomDp = if (isSheetImeActive) {
            0.dp
        } else {
            with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = navBarBottomDp)
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                                icon()
                            }
                        }
                    }
                }
            }
            if (title != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (icon != null) Alignment.Center else Alignment.CenterStart
                ) {
                    CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                        ProvideTextStyle(
                            value = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            title()
                        }
                    }
                }
            }
            if (text != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    CompositionLocalProvider(LocalContentColor provides textContentColor) {
                        ProvideTextStyle(value = MaterialTheme.typography.bodyMedium) {
                            text()
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dismissButton != null) {
                    dismissButton()
                }
                confirmButton()
            }
        }
    }
}
