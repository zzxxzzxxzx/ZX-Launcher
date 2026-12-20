package com.zzxxzzxxzx.zxlauncher.ui.m3

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import com.android.launcher3.R
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/**
 * Expressive Material 3 Switch displaying an animated spring-pop [Icons.Rounded.Check]
 * inside the thumb when checked, with MSDL/ZXHaptics toggle feedback.
 */
@Keep
@Composable
fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    Switch(
        checked = checked,
        onCheckedChange = if (onCheckedChange != null) {
            { newValue ->
                runCatching {
                    MSDLPlayerWrapper.INSTANCE.get(context).playToken(
                        if (newValue) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF,
                    )
                }
                ZXHaptics.clockTick(view)
                onCheckedChange(newValue)
            }
        } else {
            null
        },
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            AnimatedContent(
                targetState = checked,
                transitionSpec = {
                    (scaleIn(
                        initialScale = 0.5f,
                        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                    ) + fadeIn(
                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                    )) togetherWith (scaleOut(
                        targetScale = 0.5f,
                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                    ) + fadeOut(
                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                    ))
                },
                label = "m3_switch_thumb",
            ) { isChecked ->
                if (isChecked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                } else {
                    Box(modifier = Modifier.size(0.dp))
                }
            }
        },
    )
}

/**
 * Standard Material 3 Expressive Switch Preference row combining [M3PreferenceItem] and [M3Switch].
 * Toggling dynamically illuminates & shape-morphs the leading tonal icon container.
 */
@Keep
@Composable
fun M3SwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    emphasizedIcon: Boolean = false,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val view = LocalView.current
    M3PreferenceItem(
        title = title,
        summary = summary,
        icon = icon,
        iconRes = iconRes,
        defaultIcon = Icons.Rounded.ToggleOn,
        emphasizedIcon = emphasizedIcon || checked,
        enabled = enabled,
        nudgeTrailingOnPress = false,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = { newValue ->
                runCatching {
                    MSDLPlayerWrapper.INSTANCE.get(context).playToken(
                        if (newValue) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF,
                    )
                }
                ZXHaptics.clockTick(view)
                onCheckedChange(newValue)
            },
        ),
        onClick = null,
        trailingContent = {
            M3Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
    )
}

/**
 * [PreferenceAdapter] overload of [M3SwitchPreference].
 */
@Keep
@Composable
fun M3SwitchPreference(
    title: String,
    adapter: PreferenceAdapter<Boolean>,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    emphasizedIcon: Boolean = false,
    enabled: Boolean = true,
) {
    M3SwitchPreference(
        title = title,
        checked = adapter.state.value,
        onCheckedChange = adapter::onChange,
        modifier = modifier,
        summary = summary,
        icon = icon,
        iconRes = iconRes,
        emphasizedIcon = emphasizedIcon,
        enabled = enabled,
    )
}

/**
 * Data holder for segmented / chip option selectors.
 */
@Keep
data class M3Option<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * Material 3 Expressive [SingleChoiceSegmentedButtonRow] for 2–4 mutually exclusive options
 * with tactile press scale and spring icon transitions.
 */
@Keep
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> M3SegmentedSelector(
    options: List<M3Option<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = M3SettingsTokens.RowHorizontalPadding,
                vertical = M3SettingsTokens.RowVerticalPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (!summary.isNullOrBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option.value == selected
                val interactionSource = remember { MutableInteractionSource() }
                SegmentedButton(
                    selected = isSelected,
                    onClick = {
                        if (!isSelected) {
                            ZXHaptics.clockTick(view)
                            onSelect(option.value)
                        }
                    },
                    enabled = enabled,
                    interactionSource = interactionSource,
                    modifier = Modifier.expressivePressScale(
                        interactionSource = interactionSource,
                        pressedScale = ZXMotionSpecs.PRESS_SCALE_SUBTLE,
                    ),
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = options.size,
                    ),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = isSelected) {
                            AnimatedContent(
                                targetState = isSelected,
                                transitionSpec = {
                                    (scaleIn(
                                        initialScale = 0.6f,
                                        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                                    ) + fadeIn(
                                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                    )) togetherWith fadeOut(
                                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                    )
                                },
                                label = "m3_segmented_icon",
                            ) { _ ->
                                Icon(
                                    imageVector = option.icon ?: Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                                )
                            }
                        }
                    },
                    label = {
                        Text(
                            text = option.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}

/**
 * Material 3 Expressive [FlowRow] of morphing [FilterChip]s:
 * unselected chips have rounded-rect geometry (`12.dp`) and spring-morph into a full pill (`24.dp`)
 * with animated pop-in checkmark and press feedback when selected.
 */
@Keep
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> M3FilterChipSelector(
    options: List<M3Option<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = M3SettingsTokens.RowHorizontalPadding,
                vertical = M3SettingsTokens.RowVerticalPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option.value == selected
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val cornerRadius by animateDpAsState(
                    targetValue = when {
                        isPressed -> 10.dp
                        isSelected -> 24.dp
                        else -> 12.dp
                    },
                    animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                    label = "m3_chip_corner_morph",
                )

                FilterChip(
                    selected = isSelected,
                    enabled = enabled,
                    interactionSource = interactionSource,
                    modifier = Modifier.expressivePressScale(
                        interactionSource = interactionSource,
                        pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
                    ),
                    onClick = {
                        if (!isSelected) {
                            ZXHaptics.clockTick(view)
                            onSelect(option.value)
                        }
                    },
                    shape = RoundedCornerShape(cornerRadius),
                    leadingIcon = if (isSelected || option.icon != null) {
                        {
                            AnimatedContent(
                                targetState = isSelected,
                                transitionSpec = {
                                    (scaleIn(
                                        initialScale = 0.55f,
                                        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                                    ) + fadeIn(
                                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                    )) togetherWith (scaleOut(
                                        targetScale = 0.6f,
                                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                    ) + fadeOut(
                                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                    ))
                                },
                                label = "m3_chip_leading_icon",
                            ) { active ->
                                val iconVec = if (active) Icons.Rounded.Check else option.icon
                                if (iconVec != null) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    label = { Text(option.label) },
                )
            }
        }
        if (!summary.isNullOrBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Material 3 Expressive Slider control with a live rolling value pill that highlights and
 * subtly scales up with spring physics while dragging.
 */
@Keep
@Composable
fun M3SliderControl(
    title: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val isDragged by sliderInteractionSource.collectIsDraggedAsState()
    val isPressed by sliderInteractionSource.collectIsPressedAsState()
    val isActive = isDragged || isPressed

    val badgeScaleState = animateFloatAsState(
        targetValue = if (isActive && expressiveEnabled) 1.09f else 1f,
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "m3_slider_badge_scale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = M3SettingsTokens.RowMinHeight)
            .padding(
                horizontal = M3SettingsTokens.RowHorizontalPadding,
                vertical = M3SettingsTokens.RowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            M3TonalIconContainer(
                icon = icon,
                emphasized = isActive,
                pressed = isActive,
            )
            Spacer(modifier = Modifier.width(M3SettingsTokens.IconToTextSpacing))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(M3SettingsTokens.TitleToSummarySpacing),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!summary.isNullOrBlank()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(M3SettingsTokens.TextToTrailingSpacing))
                M3BadgePill(
                    text = valueText,
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.graphicsLayer {
                        val s = badgeScaleState.value
                        scaleX = s
                        scaleY = s
                    },
                )
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                interactionSource = sliderInteractionSource,
                onValueChangeFinished = onValueChangeFinished,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Full-width Material 3 Expressive capsule Search Bar ([CircleShape]) with focus-reactive
 * border glow, surface elevation tint, subtle focus scale, and spring-animated clear button.
 */
@Keep
@Composable
fun M3CapsuleSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBackClick: (() -> Unit)? = null,
    trailingActions: @Composable () -> Unit = {},
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    var isFocused by remember { mutableStateOf(false) }

    val activeBorderColor by animateColorAsState(
        targetValue = if (isFocused || query.isNotEmpty()) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_search_border",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_search_bg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isFocused || query.isNotEmpty()) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_search_icon_tint",
    )
    val focusScaleState = animateFloatAsState(
        targetValue = if (isFocused && expressiveEnabled) 1.012f else 1f,
        animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
        label = "m3_search_focus_scale",
    )

    val border = highContrastBorderStroke()
        ?: BorderStroke(if (isFocused) 1.5.dp else 1.dp, activeBorderColor)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer {
                val s = focusScaleState.value
                scaleX = s
                scaleY = s
            },
        shape = CircleShape,
        color = containerColor,
        border = border,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBackButton && onBackClick != null) {
                SettingsBackButton(
                    onClick = onBackClick,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.padding(end = 8.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.padding(start = 10.dp, end = 8.dp),
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused },
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = scaleIn(
                    initialScale = 0.6f,
                    animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                ) + fadeIn(
                    animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                ) + expandHorizontally(
                    animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                ),
                exit = scaleOut(
                    targetScale = 0.6f,
                    animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                ) + fadeOut(
                    animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                ) + shrinkHorizontally(
                    animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                ),
            ) {
                val clearInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { onQueryChange("") },
                    interactionSource = clearInteraction,
                    modifier = Modifier.expressivePressScale(
                        interactionSource = clearInteraction,
                        pressedScale = ZXMotionSpecs.PRESS_SCALE_ICON,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.search_input_action_clear_results),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailingActions()
        }
    }
}
