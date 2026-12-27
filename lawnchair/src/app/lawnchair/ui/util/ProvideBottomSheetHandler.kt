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

package app.lawnchair.ui.util

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import app.lawnchair.blur.GlassSurface
import app.lawnchair.blur.glassBlur
import app.lawnchair.blur.rememberGlassConfig
import com.android.launcher3.R
import com.android.systemui.shared.system.BlurUtils
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlinx.coroutines.launch

internal val LocalBottomSheetHandler = staticCompositionLocalOf { BottomSheetHandler() }

val bottomSheetHandler: BottomSheetHandler
    @Composable
    @ReadOnlyComposable
    get() = LocalBottomSheetHandler.current

/**
 * Provides the Material 3 Expressive handler for managing bottom sheets in preferences,
 * with spring-driven background depth scaling, window blur, and expressive 32.dp sheet corners.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvideBottomSheetHandler(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    var onDismiss by remember { mutableStateOf({}) }
    var sheetSessionId by remember { mutableLongStateOf(0L) }
    val bottomSheetState = rememberModalBottomSheetState(
        confirmValueChange = {
            if (it == SheetValue.Hidden) {
                val callback = onDismiss
                onDismiss = {}
                callback()
            }
            true
        },
    )
    var bottomSheetContent by remember { mutableStateOf(emptyBottomSheetContent) }
    var showBottomSheet by remember { mutableStateOf(false) }
    val bottomSheetHandler = remember {
        BottomSheetHandler(
            show = { sheetContent ->
                sheetSessionId++
                onDismiss = {}
                showBottomSheet = true
                bottomSheetContent = BottomSheetContent(content = sheetContent)
            },
            hide = {
                val hideSession = sheetSessionId
                coroutineScope.launch { bottomSheetState.hide() }.invokeOnCompletion {
                    if (sheetSessionId == hideSession && !bottomSheetState.isVisible) {
                        val callback = onDismiss
                        onDismiss = {}
                        showBottomSheet = false
                        callback()
                    }
                }
            },
        ) {
            onDismiss = it
        }
    }

    CompositionLocalProvider(LocalBottomSheetHandler provides bottomSheetHandler) {
        val windowInsets = if (bottomSheetState.isVisible) WindowInsets.navigationBars else WindowInsets(0.dp)

        val animatedFraction by animateFloatAsState(
            targetValue = if (
                showBottomSheet && (
                    bottomSheetState.targetValue == SheetValue.PartiallyExpanded ||
                        bottomSheetState.targetValue == SheetValue.Expanded
                    )
            ) {
                1f
            } else {
                0f
            },
            animationSpec = ZXMotionSpecs.defaultSpatialSpec(
                enabled = expressiveEnabled,
                durationScale = durationScale,
            ),
            label = "BottomSheetDepthFraction",
        )

        val clampedFraction = animatedFraction.coerceIn(0f, 1f)
        val glass = rememberGlassConfig(GlassSurface.SHEETS)
        val supportsBlur = BlurUtils.supportsBlursOnWindows()
        val blur = dimensionResource(R.dimen.max_depth_blur_radius_enhanced) * clampedFraction
        val scrimAlpha = 0.34f * clampedFraction
        val depthScale = if (expressiveEnabled) 1f - (0.032f * clampedFraction) else 1f

        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = depthScale
                        scaleY = depthScale
                    }
                    .addIf(supportsBlur && glass == null && clampedFraction > 0.005f) {
                        blur(blur)
                    },
            ) {
                content()
            }

            if (glass != null && (showBottomSheet || animatedFraction > 0f)) {
                // blur-engine blur sits over the page and under the sheet window, only while a
                // sheet is showing. It is a backdrop, not a panel, so it never uses liquid glass.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .glassBlur(
                            config = glass.copy(liquidGlass = false),
                            // Same scrim as without glass; glass only adds the blur under it.
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
                            progress = { animatedFraction },
                        ),
                )
            }

            if (showBottomSheet) {
                if (supportsBlur && glass == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha)),
                    )
                }

                ModalBottomSheet(
                    sheetState = bottomSheetState,
                    onDismissRequest = {
                        val callback = onDismiss
                        onDismiss = {}
                        showBottomSheet = false
                        callback()
                    },
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    dragHandle = { BottomSheetDefaults.DragHandle() },
                    contentWindowInsets = {
                        windowInsets
                    },
                    scrimColor = if (supportsBlur || glass != null) Color.Transparent else BottomSheetDefaults.ScrimColor,
                ) {
                    bottomSheetContent.content()
                }
            }
        }
    }
}

class BottomSheetHandler(
    val show: (@Composable () -> Unit) -> Unit = {},
    val hide: () -> Unit = {},
    val onDismiss: (() -> Unit) -> Unit = {},
)
