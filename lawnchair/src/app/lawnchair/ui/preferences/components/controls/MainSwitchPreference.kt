package app.lawnchair.ui.preferences.components.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/**
 * A Material 3 Expressive master toggle banner that morphs shape and color when toggled,
 * and smoothly unfolds child preferences with spatial spring animation.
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
    ExpandAndShrink(visible = checked) {
        Column {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val isPressed by interactionSource.collectIsPressedAsState()
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    val wrappedOnCheckedChange: (Boolean) -> Unit = { newValue ->
        mMSDLPlayerWrapper.playToken(if (newValue) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF)
        onCheckedChange(newValue)
    }

    val targetCorner = when {
        isPressed -> 18.dp
        checked -> 36.dp
        else -> M3SettingsTokens.CardCornerRadius
    }
    val cornerRadius by animateDpAsState(
        targetValue = targetCorner,
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "main_switch_corner_morph",
    )
    val morphShape = RoundedCornerShape(cornerRadius)

    val containerColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
        label = "main_switch_bg",
    )

    Column(
        modifier
            .padding(horizontal = contentPadding)
            .expressiveEntrance(index = 0),
    ) {
        SegmentedListItem(
            modifier = Modifier
                .defaultMinSize(minHeight = 72.dp)
                .expressivePressScale(
                    interactionSource = interactionSource,
                    pressedScale = ZXMotionSpecs.PRESS_SCALE_CARD,
                    enabled = enabled && expressiveEnabled,
                ),
            onClick = { wrappedOnCheckedChange(!checked) },
            selected = checked,
            interactionSource = interactionSource,
            shapes = ListItemDefaults.shapes().copy(
                shape = morphShape,
                selectedShape = morphShape,
                pressedShape = morphShape,
                focusedShape = morphShape,
                hoveredShape = morphShape,
            ),
            enabled = enabled,
            leadingContent = {
                M3TonalIconContainer(
                    icon = icon ?: Icons.Rounded.ToggleOn,
                    emphasized = checked,
                    pressed = isPressed,
                    containerColor = if (checked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (checked) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            },
            trailingContent = {
                Switch(
                    modifier = Modifier.padding(start = contentPadding),
                    checked = checked,
                    onCheckedChange = wrappedOnCheckedChange,
                    enabled = enabled,
                    interactionSource = interactionSource,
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
                            label = "main_switch_thumb",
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
            },
            colors = ListItemDefaults.colors(
                containerColor = containerColor,
                selectedContainerColor = containerColor,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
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
