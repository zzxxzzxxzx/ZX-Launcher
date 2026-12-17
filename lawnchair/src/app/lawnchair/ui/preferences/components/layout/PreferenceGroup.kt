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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

@Composable
fun PreferenceGroup(
    modifier: Modifier = Modifier,
    heading: String? = null,
    description: String? = null,
    showDescription: Boolean = true,
    itemSpacing: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val border = highContrastBorderStroke()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .expressiveEntrance(index = 0),
    ) {
        PreferenceGroupHeading(heading)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = M3SettingsTokens.ScreenHorizontalPadding)
                .animateContentSize(
                    animationSpec = ZXMotionSpecs.defaultSpatialSpec(
                        enabled = expressiveEnabled,
                        durationScale = durationScale,
                    ),
                ),
            shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border,
        ) {
            if (itemSpacing > 0.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(itemSpacing),
                ) {
                    content()
                }
            } else {
                DividerColumn(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    thickness = 1.dp,
                    startIndent = M3SettingsTokens.DividerStartInset,
                    endIndent = M3SettingsTokens.DividerEndInset,
                ) {
                    content()
                }
            }
        }
        PreferenceGroupDescription(description = description, showDescription = showDescription)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PreferenceGroupHeading(
    heading: String?,
    modifier: Modifier = Modifier,
) {
    if (!heading.isNullOrBlank()) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(
                    start = M3SettingsTokens.ScreenHorizontalPadding + M3SettingsTokens.CategoryHeaderStartInset,
                    end = M3SettingsTokens.ScreenHorizontalPadding + M3SettingsTokens.CategoryHeaderStartInset,
                    bottom = M3SettingsTokens.CategoryHeaderBottomSpacing,
                )
                .semantics { this.heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Text(
                text = heading,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun PreferenceGroupDescription(
    modifier: Modifier = Modifier,
    description: String? = null,
    showDescription: Boolean = true,
) {
    description?.let {
        ExpandAndShrink(
            modifier = modifier,
            visible = showDescription,
        ) {
            Row(
                modifier = Modifier.padding(
                    start = M3SettingsTokens.ScreenHorizontalPadding + M3SettingsTokens.CategoryHeaderStartInset,
                    end = M3SettingsTokens.ScreenHorizontalPadding + M3SettingsTokens.CategoryHeaderStartInset,
                    top = M3SettingsTokens.CategoryHeaderBottomSpacing,
                ),
            ) {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
