package com.saurav.pixelmusic.presentation.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.preferences.CollageMotion
import com.saurav.pixelmusic.data.preferences.CollagePattern
import com.saurav.pixelmusic.data.preferences.CollageSpacing
import com.saurav.pixelmusic.presentation.components.collage.CollagePatternGlyph
import com.saurav.pixelmusic.presentation.components.collage.ExpressiveCollageFrame
import com.saurav.pixelmusic.presentation.viewmodel.SettingsViewModel
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollageStyleScreen(
    onBackClick: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme

    val savedPattern = uiState.collagePattern
    val savedMotion = uiState.collageMotion
    val savedSpacing = uiState.collageSpacing
    val savedAutoRotate = uiState.collageAutoRotate

    var pendingPatternKey by rememberSaveable { mutableStateOf(savedPattern.storageKey) }
    var pendingMotionKey by rememberSaveable { mutableStateOf(savedMotion.storageKey) }
    var pendingSpacingKey by rememberSaveable { mutableStateOf(savedSpacing.storageKey) }
    var pendingAutoRotate by rememberSaveable { mutableStateOf(savedAutoRotate) }

    LaunchedEffect(savedPattern) { pendingPatternKey = savedPattern.storageKey }
    LaunchedEffect(savedMotion) { pendingMotionKey = savedMotion.storageKey }
    LaunchedEffect(savedSpacing) { pendingSpacingKey = savedSpacing.storageKey }
    LaunchedEffect(savedAutoRotate) { pendingAutoRotate = savedAutoRotate }

    val activePattern = remember(pendingPatternKey) { CollagePattern.fromStorageKey(pendingPatternKey) }
    val activeMotion = remember(pendingMotionKey) { CollageMotion.fromStorageKey(pendingMotionKey) }
    val activeSpacing = remember(pendingSpacingKey) { CollageSpacing.fromStorageKey(pendingSpacingKey) }

    val isDirty = activePattern != savedPattern ||
        activeMotion != savedMotion ||
        activeSpacing != savedSpacing ||
        pendingAutoRotate != savedAutoRotate

    val listState = rememberLazyListState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bgColor = cs.surface

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        val columns = ((maxWidth.value - 32f) / 104f).toInt().coerceIn(3, 6)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onBackClick,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = cs.surfaceContainerHigh,
                        contentColor = cs.onSurface
                    ),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.collage_settings_back)
                    )
                }
                Text(
                    text = stringResource(R.string.collage_settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            CollagePreviewCard(
                pattern = activePattern,
                motion = activeMotion,
                spacing = activeSpacing,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 24.dp,
                        end = 16.dp,
                        bottom = navBarBottom + 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item(key = "styles") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollageSectionHeader(text = stringResource(R.string.collage_settings_styles_section))
                            Spacer(modifier = Modifier.height(4.dp))
                            val allPatterns = remember { CollagePattern.entries.toList() }
                            val rows = remember(allPatterns, columns) { allPatterns.chunked(columns) }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                rows.forEachIndexed { rowIdx, rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        rowItems.forEachIndexed { colIdx, item ->
                                            val flatIndex = rowIdx * columns + colIdx
                                            val isSelected = item == activePattern
                                            CollageStyleTile(
                                                pattern = item,
                                                label = collagePatternLabel(item),
                                                index = flatIndex,
                                                totalCount = allPatterns.size,
                                                columns = columns,
                                                selected = isSelected,
                                                onClick = {
                                                    if (item != activePattern) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        pendingPatternKey = item.storageKey
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(columns - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "motion") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollageSectionHeader(text = stringResource(R.string.collage_settings_motion_section))
                            Spacer(modifier = Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CollageSegmentedOptionRow(
                                    options = CollageMotion.entries,
                                    selected = activeMotion,
                                    labelFor = { collageMotionLabel(it) },
                                    onSelect = { motion ->
                                        if (motion != activeMotion) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            pendingMotionKey = motion.storageKey
                                        }
                                    }
                                )
                                Text(
                                    text = stringResource(R.string.collage_motion_summary),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    item(key = "spacing") {
                        val spacingEnabled = activePattern != CollagePattern.CLASSIC
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollageSectionHeader(text = stringResource(R.string.collage_settings_spacing_section))
                            Spacer(modifier = Modifier.height(4.dp))
                            Column(
                                modifier = Modifier.alpha(if (spacingEnabled) 1f else 0.38f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CollageSegmentedOptionRow(
                                    options = CollageSpacing.entries,
                                    selected = activeSpacing,
                                    enabled = spacingEnabled,
                                    labelFor = { collageSpacingLabel(it) },
                                    onSelect = { spacing ->
                                        if (spacingEnabled && spacing != activeSpacing) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            pendingSpacingKey = spacing.storageKey
                                        }
                                    }
                                )
                                Text(
                                    text = stringResource(
                                        if (spacingEnabled) R.string.collage_spacing_summary
                                        else R.string.collage_spacing_classic_note
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    item(key = "options") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollageSectionHeader(text = stringResource(R.string.collage_settings_options_section))
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cs.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            pendingAutoRotate = !pendingAutoRotate
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(cs.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.rounded_auto_awesome_motion_24),
                                            contentDescription = null,
                                            tint = cs.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.setcat_auto_rotate_patterns_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = cs.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.setcat_auto_rotate_patterns_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = pendingAutoRotate,
                                        onCheckedChange = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            pendingAutoRotate = it
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = cs.onPrimary,
                                            checkedTrackColor = cs.primary
                                        )
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.collage_settings_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to bgColor,
                                0.45f to bgColor.copy(alpha = 0.7f),
                                1f to bgColor.copy(alpha = 0f)
                            )
                        )
                )
            }
        }

        CollageApplyFloatingPill(
            isDirty = isDirty,
            onApply = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                settingsViewModel.applyCollageSettings(
                    pattern = activePattern,
                    motion = activeMotion,
                    spacing = activeSpacing,
                    autoRotate = pendingAutoRotate
                )
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = navBarBottom + 16.dp)
        )
    }
}

@Composable
private fun CollagePreviewCard(
    pattern: CollagePattern,
    motion: CollageMotion,
    spacing: CollageSpacing,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tonalPairs = remember(cs) {
        listOf(
            cs.primaryContainer to cs.onPrimaryContainer,
            cs.tertiaryContainer to cs.onTertiaryContainer,
            cs.secondaryContainer to cs.onSecondaryContainer,
            cs.primary to cs.onPrimary,
            cs.tertiary to cs.onTertiary,
            cs.secondary to cs.onSecondary
        )
    }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val virtualHeightDp = when {
        isLandscape && configuration.screenHeightDp < 480 -> 248f
        isLandscape -> 300f
        else -> 400f
    }
    val virtualWidthDp = if (isLandscape) {
        ((configuration.screenWidthDp - 80) / 2f).coerceAtLeast(240f)
    } else {
        configuration.screenWidthDp.toFloat().coerceAtLeast(280f)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = cs.surfaceContainer
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val scale = min(
                maxWidth.value / virtualWidthDp,
                224f / virtualHeightDp
            ).coerceAtMost(1f)

            Box(
                modifier = Modifier.layout { measurable, _ ->
                    val wPx = virtualWidthDp.dp.roundToPx()
                    val hPx = virtualHeightDp.dp.roundToPx()
                    val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
                    layout(
                        width = (placeable.width * scale).roundToInt(),
                        height = (placeable.height * scale).roundToInt()
                    ) {
                        placeable.placeWithLayer(0, 0) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                    }
                }
            ) {
                ExpressiveCollageFrame(
                    pattern = pattern,
                    motion = motion,
                    spacing = spacing,
                    height = virtualHeightDp.dp,
                    padding = 14.dp
                ) { index ->
                    val (bg, fg) = tonalPairs[index % tonalPairs.size]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_music_note_24),
                            contentDescription = null,
                            tint = fg.copy(alpha = 0.78f),
                            modifier = Modifier.fillMaxSize(0.42f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollageSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollageStyleTile(
    pattern: CollagePattern,
    label: String,
    index: Int,
    totalCount: Int,
    columns: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val selectionProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "tileSelection"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "tilePress"
    )

    val cornerMorph = maxOf(selectionProgress, pressProgress * 0.6f).coerceIn(0f, 1f)
    val col = index % columns
    val isTopRow = index < columns
    val isBottomRow = index + columns >= totalCount

    fun cornerFor(isOuter: Boolean): Dp = lerp(if (isOuter) 24.dp else 8.dp, 28.dp, cornerMorph)

    val shape = RoundedCornerShape(
        topStart = cornerFor(isTopRow && col == 0),
        topEnd = cornerFor(isTopRow && col == columns - 1),
        bottomEnd = cornerFor(isBottomRow && col == columns - 1),
        bottomStart = cornerFor(isBottomRow && col == 0)
    )

    val containerColor by animateColorAsState(
        targetValue = if (selected) cs.primaryContainer else cs.surfaceContainer,
        animationSpec = tween(durationMillis = 200),
        label = "tileContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) cs.onPrimaryContainer else cs.onSurface,
        animationSpec = tween(durationMillis = 200),
        label = "tileContent"
    )
    val glyphScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "tileVisualScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = 1f - pressProgress * 0.05f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = glyphScale
                        scaleY = glyphScale
                    },
                contentAlignment = Alignment.Center
            ) {
                CollagePatternGlyph(
                    pattern = pattern,
                    selected = selected,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.4f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            val badgeRotation = remember { Animatable(-90f) }
            LaunchedEffect(selected) {
                badgeRotation.snapTo(-90f)
                badgeRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
                )
            }
            Surface(
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = cs.primary,
                contentColor = cs.onPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = badgeRotation.value }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> CollageSegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            val isFirst = index == 0
            val isLast = index == options.lastIndex

            val topStart by animateDpAsState(
                targetValue = if (isSelected || isFirst) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "segTs"
            )
            val bottomStart by animateDpAsState(
                targetValue = if (isSelected || isFirst) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "segBs"
            )
            val topEnd by animateDpAsState(
                targetValue = if (isSelected || isLast) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "segTe"
            )
            val bottomEnd by animateDpAsState(
                targetValue = if (isSelected || isLast) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "segBe"
            )
            val bg by animateColorAsState(
                targetValue = if (isSelected) cs.primary else cs.surfaceContainer,
                animationSpec = tween(180),
                label = "segBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) cs.onPrimary else cs.onSurface,
                animationSpec = tween(180),
                label = "segFg"
            )

            val segShape = RoundedCornerShape(
                topStart = topStart,
                topEnd = topEnd,
                bottomEnd = bottomEnd,
                bottomStart = bottomStart
            )

            Surface(
                shape = segShape,
                color = bg,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(segShape)
                    .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(option) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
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
private fun CollageApplyFloatingPill(
    isDirty: Boolean,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && isDirty) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "applyScale"
    )
    val bg by animateColorAsState(
        targetValue = if (isDirty) cs.primary else cs.surfaceContainerHigh,
        animationSpec = tween(220),
        label = "applyBg"
    )
    val fg by animateColorAsState(
        targetValue = if (isDirty) cs.onPrimary else cs.onSurfaceVariant,
        animationSpec = tween(220),
        label = "applyFg"
    )

    Surface(
        shape = CircleShape,
        color = bg,
        shadowElevation = 6.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(56.dp)
            .clip(CircleShape)
            .clickable(
                enabled = isDirty,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onApply
            )
    ) {
        AnimatedContent(
            targetState = isDirty,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.92f))
            },
            label = "applyState"
        ) { dirty ->
            Row(
                modifier = Modifier.padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(
                        if (dirty) R.string.collage_apply_button else R.string.collage_applied_label
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun collagePatternLabel(pattern: CollagePattern): String = stringResource(
    when (pattern) {
        CollagePattern.FLUID_BLOB -> R.string.collage_style_fluid_blob
        CollagePattern.CLASSIC -> R.string.collage_style_classic
        CollagePattern.COOKIE_GARDEN -> R.string.collage_style_cookie_garden
        CollagePattern.ORBIT -> R.string.collage_style_orbit
        CollagePattern.PYRAMID -> R.string.collage_style_pyramid
        CollagePattern.PLAYGROUND -> R.string.collage_style_playground
        CollagePattern.CASCADE -> R.string.collage_style_cascade
        CollagePattern.GALLERY -> R.string.collage_style_gallery
        CollagePattern.CONFETTI -> R.string.collage_style_confetti
        CollagePattern.SHAPESHIFT -> R.string.collage_style_shapeshift
        CollagePattern.FLUX -> R.string.collage_style_flux
        CollagePattern.SEESAW -> R.string.collage_style_seesaw
    }
)

@Composable
private fun collageMotionLabel(motion: CollageMotion): String = stringResource(
    when (motion) {
        CollageMotion.STILL -> R.string.collage_motion_still
        CollageMotion.GENTLE -> R.string.collage_motion_gentle
        CollageMotion.LIVELY -> R.string.collage_motion_lively
    }
)

@Composable
private fun collageSpacingLabel(spacing: CollageSpacing): String = stringResource(
    when (spacing) {
        CollageSpacing.SNUG -> R.string.collage_spacing_snug
        CollageSpacing.BALANCED -> R.string.collage_spacing_balanced
        CollageSpacing.AIRY -> R.string.collage_spacing_airy
    }
)
