package app.lawnchair.ui.preferences.components.controls

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.preview.PreferenceGroupPreviewContainer
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer

/**
 * A toggle to enable a list of preferences.
 */
@Composable
fun MainSwitchPreference(
    adapter: PreferenceAdapter<Boolean>,
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    content: @Composable () -> Unit,
) {
    MainSwitchPreference(
        checked = adapter.state.value,
        onCheckedChange = adapter::onChange,
        label = label,
        modifier = modifier,
        description = description,
        enabled = enabled,
        icon = icon,
        content = content,
    )
}

@Composable
fun MainSwitchPreference(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    content: @Composable () -> Unit,
) {
    MainSwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = label,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
    )

    ExpandAndShrink(description != null) {
        if (description != null) {
            Row(
                modifier = Modifier.padding(
                    start = M3SettingsTokens.ScreenHorizontalPadding + M3SettingsTokens.CategoryHeaderStartInset,
                    end = M3SettingsTokens.ScreenHorizontalPadding + M3SettingsTokens.CategoryHeaderStartInset,
                    top = M3SettingsTokens.CategoryHeaderBottomSpacing,
                ),
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    Crossfade(targetState = checked, label = "") { targetState ->
        if (targetState) {
            Column {
                content()
            }
        }
    }
}

@Composable
fun MainSwitchPreference(
    checked: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val contentPadding = 16.dp // This must match [PreferenceGroup]'s padding
    val interactionSource = remember { MutableInteractionSource() }
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)

    val wrappedOnCheckedChange: (Boolean) -> Unit = { newValue ->
        mMSDLPlayerWrapper.playToken(if (newValue) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF)
        onCheckedChange(newValue)
    }

    Column(
        modifier.padding(horizontal = contentPadding),
    ) {
        SegmentedListItem(
            modifier = Modifier.defaultMinSize(minHeight = M3SettingsTokens.RowMinHeight),
            onClick = { wrappedOnCheckedChange(!checked) },
            selected = checked,
            shapes = ListItemDefaults.shapes().copy(
                shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
                selectedShape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
                pressedShape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
                focusedShape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
                hoveredShape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
            ),
            enabled = enabled,
            leadingContent = {
                M3TonalIconContainer(
                    icon = icon ?: Icons.Rounded.ToggleOn,
                    emphasized = checked,
                )
            },
            trailingContent = {
                Switch(
                    modifier = Modifier
                        .padding(start = contentPadding),
                    checked = checked,
                    onCheckedChange = wrappedOnCheckedChange,
                    enabled = enabled,
                    interactionSource = interactionSource,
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
            },
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@PreviewLawnchair
@Composable
private fun MainSwitchPreferenceCheckedPreview() {
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            MainSwitchPreference(
                checked = true,
                onCheckedChange = {},
                label = "Main Switch Preference",
                description = "Description of the main switch preference",
            ) {
                Text(
                    text = "Expanded content",
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@PreviewLawnchair
@Composable
private fun MainSwitchPreferenceUncheckedPreview() {
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            MainSwitchPreference(
                checked = false,
                onCheckedChange = {},
                label = "Main Switch Preference",
                description = "Description of the main switch preference",
            ) {
                Text(
                    text = "Expanded content",
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                )
            }
        }
    }
}
