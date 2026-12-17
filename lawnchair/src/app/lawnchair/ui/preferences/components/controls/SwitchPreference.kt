/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.components.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.preview.PreferenceGroupPreviewContainer
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

@Composable
fun SwitchPreference(
    adapter: PreferenceAdapter<Boolean>,
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val checked = adapter.state.value
    SwitchPreference(
        checked = checked,
        onCheckedChange = adapter::onChange,
        label = label,
        modifier = modifier,
        description = description,
        onClick = onClick,
        enabled = enabled,
        icon = icon,
    )
}

/**
 * A Material 3 Expressive Preference that provides a two-state toggleable option
 * with animated thumb icon pop and reactive leading tonal icon emphasis.
 */
@Composable
fun SwitchPreference(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    val wrappedOnCheckedChange: (Boolean) -> Unit = { newValue ->
        mMSDLPlayerWrapper.playToken(if (newValue) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF)
        onCheckedChange(newValue)
    }

    PreferenceTemplate(
        title = { Text(text = label) },
        modifier = modifier,
        enabled = enabled,
        description = description?.let { { Text(text = it) } },
        icon = icon,
        defaultIcon = Icons.Rounded.ToggleOn,
        emphasizedIcon = checked,
        endWidget = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onClick != null) {
                    VerticalDivider(
                        modifier = Modifier.height(32.dp),
                    )
                }
                Switch(
                    modifier = Modifier
                        .padding(start = if (onClick != null) 12.dp else 0.dp),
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
                            label = "switch_pref_thumb",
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
        },
        onClick = {
            if (onClick != null) {
                onClick()
            } else {
                wrappedOnCheckedChange(!checked)
            }
        },
        interactionSource = interactionSource,
    )
}

@PreviewLawnchair
@Composable
private fun SwitchPreferencePreview(
    @PreviewParameter(SwitchPreferencePreviewParameterProvider::class) checked: Boolean,
) {
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            SwitchPreference(
                checked = checked,
                onCheckedChange = {},
                label = "Label",
                description = "Description",
                onClick = { },
            )
            SwitchPreference(
                checked = checked,
                onCheckedChange = {},
                label = "Label",
                description = "Description",
                onClick = { },
            )
            SwitchPreference(
                checked = checked,
                onCheckedChange = {},
                label = "Label",
                description = "Description",
                onClick = { },
            )
        }
    }
}

private class SwitchPreferencePreviewParameterProvider : PreviewParameterProvider<Boolean> {
    override val values = sequenceOf(true, false)
}
