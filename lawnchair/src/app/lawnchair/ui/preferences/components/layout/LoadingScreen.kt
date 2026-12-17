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

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/**
 * Creates a Material 3 Expressive loading transition with [AnimatedContent] scale+fade
 * and morphing [ContainedLoadingIndicator].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingScreen(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    AnimatedContent(
        targetState = isLoading,
        transitionSpec = {
            ZXMotionSpecs.expressiveScaleFadeTransform(
                enabled = expressiveEnabled,
                durationScale = durationScale,
            )
        },
        label = "expressive_loading_screen",
        modifier = modifier,
    ) { loading ->
        if (loading) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ContainedLoadingIndicator(
                    modifier = Modifier
                        .size(112.dp)
                        .expressiveBreathe(minScale = 0.96f, maxScale = 1.04f, durationMs = 2000),
                )
            }
        } else {
            content()
        }
    }
}

/**
 * Creates a Material 3 Expressive loading transition with [ContainedLoadingIndicator].
 * [obj] will be passed as a parameter of [content].
 */
@Composable
fun <T> LoadingScreen(
    obj: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    LoadingScreen(
        isLoading = obj == null,
        modifier = modifier,
    ) {
        content(obj!!)
    }
}
