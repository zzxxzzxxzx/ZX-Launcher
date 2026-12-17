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

package app.lawnchair.ui.preferences.components.layout

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressNudge
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/***
 * Material 3 Expressive template used across Preference UI rows, with tactile press scale,
 * morphing leading tonal icon container, animated container color & alpha, and smooth resize.
 */
@Composable
fun PreferenceTemplate(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    enabled: Boolean = true,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    description: (@Composable () -> Unit)? = null,
    startWidget: (@Composable () -> Unit)? = null,
    icon: ImageVector? = null,
    defaultIcon: ImageVector = Icons.Rounded.Tune,
    endWidget: (@Composable () -> Unit)? = null,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    onClick: (() -> Unit)? = null,
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    interactionSource: MutableInteractionSource? = null,
    emphasizedIcon: Boolean = false,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val effectiveInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by effectiveInteractionSource.collectIsPressedAsState()

    val baseContainerColor = if (enabled) colors.containerColor else colors.disabledContainerColor
    val containerColor by animateColorAsState(
        targetValue = baseContainerColor,
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "pref_template_bg",
    )
    val contentAlphaState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "pref_template_alpha",
    )

    val titleColor = MaterialTheme.colorScheme.onSurface
    val descriptionColor = MaterialTheme.colorScheme.onSurfaceVariant

    val effectiveStartWidget: @Composable () -> Unit = startWidget ?: {
        M3TonalIconContainer(
            icon = icon ?: defaultIcon,
            emphasized = emphasizedIcon,
            pressed = isPressed && onClick != null && enabled,
        )
    }

    val clickableModifier = if (onClick != null) {
        Modifier
            .expressivePressScale(
                interactionSource = effectiveInteractionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_SUBTLE,
                enabled = enabled && expressiveEnabled,
            )
            .clickable(
                enabled = enabled,
                interactionSource = effectiveInteractionSource,
                indication = ripple(),
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shapes.shape,
        color = containerColor,
    ) {
        Row(
            modifier = contentModifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = M3SettingsTokens.RowMinHeight)
                .then(clickableModifier)
                .graphicsLayer { alpha = contentAlphaState.value }
                .padding(
                    horizontal = M3SettingsTokens.RowHorizontalPadding,
                    vertical = M3SettingsTokens.RowVerticalPadding,
                ),
            verticalAlignment = verticalAlignment,
        ) {
            effectiveStartWidget()
            Spacer(modifier = Modifier.width(M3SettingsTokens.IconToTextSpacing))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(
                        animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                    ),
                verticalArrangement = Arrangement.spacedBy(M3SettingsTokens.TitleToSummarySpacing),
            ) {
                CompositionLocalProvider(LocalContentColor provides titleColor) {
                    ProvideTitleTextStyle {
                        title()
                    }
                }
                if (description != null) {
                    CompositionLocalProvider(LocalContentColor provides descriptionColor) {
                        ProvideDescriptionTextStyle {
                            description()
                        }
                    }
                }
            }

            if (endWidget != null) {
                Spacer(modifier = Modifier.width(M3SettingsTokens.TextToTrailingSpacing))
                Box(
                    modifier = if (onClick != null && enabled) {
                        Modifier.expressivePressNudge(
                            interactionSource = effectiveInteractionSource,
                            nudgeX = 2.5.dp,
                        )
                    } else {
                        Modifier
                    },
                ) {
                    endWidget()
                }
            }
        }
    }
}

@Composable
fun ProvideTitleTextStyle(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.titleMedium,
        content = content,
    )
}

@Composable
fun ProvideDescriptionTextStyle(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
        content = content,
    )
}
