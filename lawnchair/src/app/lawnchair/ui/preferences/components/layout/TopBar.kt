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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.m3.SettingsBackButton

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TopBar(
    backArrowVisible: Boolean,
    label: String,
    isExpandedScreen: Boolean,
    modifier: Modifier = Modifier,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val buttonPadding = 6.dp

    val topBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (isExpandedScreen) {
        TopAppBar(
            modifier = modifier,
            title = {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            actions = {
                Row(
                    modifier = Modifier.padding(horizontal = buttonPadding),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    actions()
                }
            },
            navigationIcon = {
                if (backArrowVisible) {
                    SettingsBackButton(
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            },
            scrollBehavior = scrollBehavior,
            colors = topBarColors,
        )
    } else {
        LargeTopAppBar(
            modifier = modifier,
            title = {
                Text(
                    text = label,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            actions = {
                Row(
                    modifier = Modifier.padding(horizontal = buttonPadding),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    actions()
                }
            },
            navigationIcon = {
                if (backArrowVisible) {
                    SettingsBackButton(
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            },
            scrollBehavior = scrollBehavior,
            colors = topBarColors,
        )
    }
}
