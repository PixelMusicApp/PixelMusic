package com.saurav.pixelmusic.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

/**
 * PixelMusic Material 3 Expressive filled text field.
 *
 * Replaces stock Material `OutlinedTextField` wireframes and label-cutout notches with a soft,
 * smooth-corner tonal card that gently morphs corner radius, fill tint, and focus ring on focus.
 */
@Composable
fun ExpressiveTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val surfaceClickInteractionSource = remember { MutableInteractionSource() }
    val resolvedFocusRequester = focusRequester ?: remember { FocusRequester() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = if (isFocused) 22.dp else 18.dp,
        animationSpec = tween(durationMillis = 260),
        label = "expressive_tf_corner"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> colorScheme.surfaceContainerHigh
            isError -> lerp(colorScheme.surfaceContainerHighest, colorScheme.errorContainer, 0.35f)
            isFocused -> lerp(colorScheme.surfaceContainerHighest, colorScheme.primaryContainer, 0.32f)
            else -> colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(durationMillis = 220),
        label = "expressive_tf_bg"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            !enabled -> colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
            isError -> colorScheme.error
            isFocused -> colorScheme.primary
            else -> colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 200),
        label = "expressive_tf_label"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            !enabled -> colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
            isError -> colorScheme.error
            isFocused -> colorScheme.primary
            else -> colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "expressive_tf_icon"
    )

    val shape = AbsoluteSmoothCornerShape(cornerRadius, 60)

    Surface(
        shape = shape,
        color = containerColor,
        border = if (isError) BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.55f)) else null,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = surfaceClickInteractionSource,
                indication = null
            ) {
                resolvedFocusRequester.requestFocus()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (leadingIcon != null) 14.dp else 16.dp,
                    end = if (trailingIcon != null) 6.dp else 16.dp,
                    top = if (!label.isNullOrBlank()) 10.dp else 14.dp,
                    bottom = if (!label.isNullOrBlank()) 10.dp else 14.dp
                ),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (leadingIcon != null) {
                Box(
                    modifier = Modifier.padding(top = if (singleLine) 0.dp else 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalContentColor provides iconTint) {
                        leadingIcon()
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (!label.isNullOrBlank()) {
                    Text(
                        text = label,
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    interactionSource = interactionSource,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Medium,
                        color = if (enabled) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.45f)
                    ),
                    cursorBrush = SolidColor(if (isError) colorScheme.error else colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(resolvedFocusRequester),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (value.isEmpty() && !placeholder.isNullOrBlank()) {
                                Text(
                                    text = placeholder,
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    maxLines = if (singleLine) 1 else maxLines,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }

            if (trailingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides colorScheme.onSurfaceVariant) {
                    trailingIcon()
                }
            }
        }
    }
}

/**
 * Expressive header block for input, account, and utility bottom sheets.
 */
@Composable
fun ExpressiveSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trailing: (@Composable () -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (icon != null) {
            Surface(
                shape = AbsoluteSmoothCornerShape(16.dp, 60),
                color = iconContainerColor,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                        icon()
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontFamily = GoogleSansRounded,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        if (trailing != null) {
            Surface(
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh
            ) {
                trailing()
            }
        }
    }
}

/**
 * Tinted pill banner for inline validation or status errors inside bottom sheets.
 */
@Composable
fun ExpressiveSheetStatusBanner(
    message: String,
    isError: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = AbsoluteSmoothCornerShape(14.dp, 60),
        color = if (isError) {
            colorScheme.errorContainer.copy(alpha = 0.85f)
        } else {
            colorScheme.primaryContainer.copy(alpha = 0.72f)
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            fontFamily = GoogleSansRounded,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (isError) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
