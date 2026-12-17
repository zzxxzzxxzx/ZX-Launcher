/*
 * Copyright 2022, Lawnchair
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

package app.lawnchair.ui.preferences.about

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.AboutLicenses
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsLazyColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import com.zzxxzzxxzx.zxlauncher.updater.VersionChangelogBottomSheet
import com.zzxxzzxxzx.zxlauncher.updater.VersionChangelogProvider
import com.zzxxzzxxzx.zxlauncher.updater.ZxUpdaterSection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun About(
    modifier: Modifier = Modifier,
    viewModel: AboutViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val navController = LocalNavController.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()

    val sheetState = rememberModalBottomSheetState(true)
    var openBottomSheet by remember { mutableStateOf(false) }
    val versionChangelogSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showVersionChangelogSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val prefs: PreferenceManager = PreferenceManager.getInstance(context)
    val currentChangelogVersion = BuildConfig.VERSION_DISPLAY_NAME.ifBlank { BuildConfig.VERSION_NAME }
    val versionChangelogEntry = remember(context, currentChangelogVersion) {
        VersionChangelogProvider.getChangelogForVersion(
            context = context,
            targetVersion = currentChangelogVersion,
        )
    }

    if (showVersionChangelogSheet) {
        VersionChangelogBottomSheet(
            versionDisplay = currentChangelogVersion,
            entry = versionChangelogEntry,
            sheetState = versionChangelogSheetState,
            onDismiss = {
                scope.launch {
                    versionChangelogSheetState.hide()
                }.invokeOnCompletion {
                    showVersionChangelogSheet = false
                }
            },
        )
    }

    if (openBottomSheet) {
        val updateState = uiState.updateState
        if (updateState is UpdateState.Available) {
            ChangesDialog(
                changelogState = updateState.changelogState,
                onDismiss = {
                    scope.launch {
                        sheetState.hide()
                    }.invokeOnCompletion {
                        openBottomSheet = false
                    }
                },
                onDownload = {
                    viewModel.downloadUpdate()
                },
                sheetState = sheetState,
            )
        }
    }

    val versionDisplay = if (prefs.hideVersionInfo.get()) {
        prefs.pseudonymVersion.get() + " (pseudonym)"
    } else {
        BuildConfig.VERSION_DISPLAY_NAME
    }

    M3SettingsLazyColumnScreen(
        title = stringResource(id = R.string.about_label),
        modifier = modifier,
        backArrowVisible = !LocalIsExpandedScreen.current,
    ) {
        // Material 3 Expressive Hero Card with gently rotating organic scalloped aura
        item(key = "hero_card") {
            val auraRotation = if (expressiveEnabled) {
                val infiniteTransition = rememberInfiniteTransition(label = "about_aura_spin")
                infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 24000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "about_aura_deg",
                ).value
            } else {
                0f
            }

            val auraColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            val auraInnerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
            val versionChipInteraction = remember { MutableInteractionSource() }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(index = 0),
                shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .expressiveBreathe(minScale = 0.97f, maxScale = 1.035f, durationMs = 2800),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(116.dp)) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = size.minDimension / 2f
                            val lobes = 10
                            val path = Path()
                            val steps = 120
                            for (i in 0..steps) {
                                val theta = (2.0 * PI * i) / steps
                                val r = outerR * (0.88f + 0.10f * cos(lobes * theta).toFloat())
                                val x = cx + r * cos(theta).toFloat()
                                val y = cy + r * sin(theta).toFloat()
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            path.close()
                            rotate(degrees = auraRotation) {
                                drawPath(path = path, color = auraColor)
                            }
                            rotate(degrees = -auraRotation * 0.65f) {
                                drawCircle(
                                    color = auraInnerColor,
                                    radius = outerR * 0.78f,
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = 2.dp,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_home_comp),
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(76.dp)
                                    .clip(CircleShape),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.derived_app_name),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                    )
                    AssistChip(
                        onClick = {
                            ZXHaptics.contextClick(view)
                            showVersionChangelogSheet = true
                        },
                        interactionSource = versionChipInteraction,
                        modifier = Modifier.expressivePressScale(
                            interactionSource = versionChipInteraction,
                        ),
                        label = {
                            Text(
                                text = versionDisplay,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = stringResource(id = R.string.zx_changelog_tap_version_hint),
                                modifier = Modifier.size(AssistChipDefaults.IconSize),
                            )
                        },
                        shape = CircleShape,
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            trailingIconContentColor = MaterialTheme.colorScheme.primary,
                        ),
                        border = null,
                    )
                    Text(
                        text = stringResource(id = R.string.zx_changelog_tap_version_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Nightly Update Section (preserved)
        item(key = "nightly_update") {
            UpdateSection(
                updateState = uiState.updateState,
                onInstall = {
                    viewModel.installUpdate(it)
                },
                onForceInstall = {
                    viewModel.installUpdate(it, forceInstall = true)
                },
                onViewChanges = {
                    openBottomSheet = true
                    scope.launch {
                        sheetState.show()
                    }
                },
                onDismissMajorUpdate = {
                    viewModel.resetToDownloaded(it)
                },
            )
        }

        // GitHub App Updates Section
        item(key = "app_updates") {
            ZxUpdaterSection()
        }

        // Links & Open Source Licenses
        item(key = "links_and_licenses") {
            M3PreferenceGroup(entranceIndex = 2) {
                uiState.topLinks.forEachIndexed { index, link ->
                    if (index > 0) {
                        M3GroupDivider()
                    }
                    M3PreferenceItem(
                        title = stringResource(id = link.labelResId),
                        summary = link.url,
                        icon = Icons.Rounded.Code,
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, link.url.toUri()))
                            }
                        },
                    )
                }

                if (uiState.topLinks.isNotEmpty()) {
                    M3GroupDivider()
                }

                M3PreferenceItem(
                    title = stringResource(id = R.string.acknowledgements),
                    icon = Icons.Rounded.Description,
                    onClick = {
                        runCatching {
                            navController.navigate(AboutLicenses) {
                                launchSingleTop = true
                            }
                        }
                    },
                )
            }
        }
    }
}
