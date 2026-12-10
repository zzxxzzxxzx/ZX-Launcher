package com.zzxxzzxxzx.zxlauncher.ui.m3

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics

/**
 * Standard Material 3 Switch displaying [Icons.Rounded.Check] inside the thumb when checked,
 * with MSDL/ZXHaptics toggle feedback.
 */
@Keep
@Composable
fun M3Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val view = LocalView.current

    Switch(
        checked = checked,
        onCheckedChange = { newValue ->
            runCatching {
                MSDLPlayerWrapper.INSTANCE.get(context).playToken(
                    if (newValue) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF,
                )
            }
            ZXHaptics.clockTick(view)
            onCheckedChange(newValue)
        },
        modifier = modifier,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

/**
 * Standard Material 3 Switch Preference row combining [M3PreferenceItem] and [M3Switch].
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
    M3PreferenceItem(
        title = title,
        summary = summary,
        icon = icon,
        iconRes = iconRes,
        defaultIcon = Icons.Rounded.ToggleOn,
        emphasizedIcon = emphasizedIcon,
        enabled = enabled,
        modifier = modifier,
        onClick = { onCheckedChange(!checked) },
        trailingContent = {
            M3Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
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
 * Material 3 [SingleChoiceSegmentedButtonRow] for 2–4 mutually exclusive options
 * (e.g., Top/Bottom tab bar position, widget refresh interval, Edge Glow color mode).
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
                SegmentedButton(
                    selected = isSelected,
                    onClick = {
                        if (!isSelected) {
                            ZXHaptics.clockTick(view)
                            onSelect(option.value)
                        }
                    },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = options.size,
                    ),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = isSelected) {
                            Icon(
                                imageVector = option.icon ?: Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                            )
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
 * Material 3 [FlowRow] of [FilterChip]s for multi-option or wrapping selectors.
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
                FilterChip(
                    selected = isSelected,
                    enabled = enabled,
                    onClick = {
                        if (!isSelected) {
                            ZXHaptics.clockTick(view)
                            onSelect(option.value)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else if (option.icon != null) {
                        {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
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
 * Material 3 Slider control with a capsule value badge in [surfaceContainerHighest].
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
            M3TonalIconContainer(icon = icon)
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
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                onValueChangeFinished = onValueChangeFinished,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Full-width Material 3 capsule Search Bar ([CircleShape], [surfaceContainerHigh])
 * for Settings Search, Protected Apps, and other searchable lists.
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
    val border = highContrastBorderStroke()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = border,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBackButton && onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Crossfade(targetState = query.isNotEmpty(), label = "m3_search_clear") { hasText ->
                if (hasText) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(android.R.string.cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            trailingActions()
        }
    }
}
