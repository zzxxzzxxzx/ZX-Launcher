package com.zzxxzzxxzx.zxlauncher.effects.blur

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class WallpaperPreviewData(
    val bitmap: ImageBitmap?,
    val fallbackColors: List<Color>,
    val baseLuminance: Float,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalBlurSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val systemDarkMode = isSystemInDarkTheme()
    val schemePrimary = MaterialTheme.colorScheme.primary
    val schemeSecondary = MaterialTheme.colorScheme.secondary
    val schemeTertiary = MaterialTheme.colorScheme.tertiary

    LaunchedEffect(Unit) {
        UniversalBlurStorage.ensureLoaded(context)
    }

    val config by UniversalBlurStorage.config.collectAsState()
    var previewMode by remember { mutableStateOf(BlurContextMode.HOME) }
    var previewData by remember {
        mutableStateOf(
            WallpaperPreviewData(
                bitmap = null,
                fallbackColors = listOf(schemePrimary, schemeSecondary, schemeTertiary),
                baseLuminance = if (systemDarkMode) 0.28f else 0.68f,
            ),
        )
    }

    LaunchedEffect(context, systemDarkMode) {
        previewData = withContext(Dispatchers.IO) {
            loadWallpaperPreviewData(
                context = context,
                defaultFallback = listOf(schemePrimary, schemeSecondary, schemeTertiary),
                isDarkMode = systemDarkMode,
            )
        }
    }

    PreferenceLayout(
        label = stringResource(R.string.universal_blur_title),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        // Live Blur & Contrast Preview Card at the top
        PreferenceGroup(
            heading = stringResource(R.string.universal_blur_preview_section),
        ) {
            LiveBlurContrastPreviewCard(
                config = config,
                previewMode = previewMode,
                previewData = previewData,
                systemDarkMode = systemDarkMode,
                onModeSelected = { previewMode = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        // Master Switch & Adaptive Contrast
        PreferenceGroup(
            heading = stringResource(R.string.universal_blur_master_section),
        ) {
            BlurSwitchRow(
                title = stringResource(R.string.universal_blur_enable_title),
                subtitle = stringResource(R.string.universal_blur_enable_desc),
                checked = config.enabled,
                onCheckedChange = { enabled ->
                    UniversalBlurStorage.update(context) { it.copy(enabled = enabled) }
                },
            )

            if (config.enabled) {
                BlurSwitchRow(
                    title = stringResource(R.string.universal_blur_adaptive_text_title),
                    subtitle = stringResource(R.string.universal_blur_adaptive_text_desc),
                    checked = config.adaptiveTextContrast,
                    onCheckedChange = { enabled ->
                        UniversalBlurStorage.update(context) { it.copy(adaptiveTextContrast = enabled) }
                    },
                )
            }
        }

        // Per-Context Blur Profiles
        if (config.enabled) {
            PreferenceGroup(
                heading = stringResource(R.string.universal_blur_profiles_section),
            ) {
                BlurSliderRow(
                    title = stringResource(R.string.universal_blur_home_title),
                    subtitle = stringResource(R.string.universal_blur_home_desc),
                    valueLabel = "${config.homeBlurPercent}%",
                    value = config.homeBlurPercent.toFloat(),
                    valueRange = 0f..100f,
                    onValueChange = { v ->
                        previewMode = BlurContextMode.HOME
                        UniversalBlurStorage.update(context) { it.copy(homeBlurPercent = v.roundToInt()) }
                    },
                )

                BlurSliderRow(
                    title = stringResource(R.string.universal_blur_drawer_title),
                    subtitle = stringResource(R.string.universal_blur_drawer_desc),
                    valueLabel = "${config.drawerBlurPercent}%",
                    value = config.drawerBlurPercent.toFloat(),
                    valueRange = 0f..100f,
                    onValueChange = { v ->
                        previewMode = BlurContextMode.APP_DRAWER
                        UniversalBlurStorage.update(context) { it.copy(drawerBlurPercent = v.roundToInt()) }
                    },
                )

                BlurSliderRow(
                    title = stringResource(R.string.universal_blur_folder_vault_title),
                    subtitle = stringResource(R.string.universal_blur_folder_vault_desc),
                    valueLabel = "${config.folderVaultBlurPercent}%",
                    value = config.folderVaultBlurPercent.toFloat(),
                    valueRange = 0f..100f,
                    onValueChange = { v ->
                        previewMode = BlurContextMode.FOLDER_VAULT
                        UniversalBlurStorage.update(context) { it.copy(folderVaultBlurPercent = v.roundToInt()) }
                    },
                )
            }

            // Smart Night Dimming
            PreferenceGroup(
                heading = stringResource(R.string.universal_blur_dimming_section),
            ) {
                BlurSliderRow(
                    title = stringResource(R.string.universal_blur_night_dim_title),
                    subtitle = stringResource(R.string.universal_blur_night_dim_desc),
                    valueLabel = "${config.nightDimmingPercent}%",
                    value = config.nightDimmingPercent.toFloat(),
                    valueRange = 0f..UniversalBlurConfig.MAX_DIMMING_PERCENT.toFloat(),
                    onValueChange = { v ->
                        previewMode = BlurContextMode.NIGHT_MODE
                        UniversalBlurStorage.update(context) { it.copy(nightDimmingPercent = v.roundToInt()) }
                    },
                )

                BlurSwitchRow(
                    title = stringResource(R.string.universal_blur_auto_dim_dark_title),
                    subtitle = stringResource(R.string.universal_blur_auto_dim_dark_desc),
                    checked = config.autoDimInDarkMode,
                    onCheckedChange = { checked ->
                        UniversalBlurStorage.update(context) { it.copy(autoDimInDarkMode = checked) }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveBlurContrastPreviewCard(
    config: UniversalBlurConfig,
    previewMode: BlurContextMode,
    previewData: WallpaperPreviewData,
    systemDarkMode: Boolean,
    onModeSelected: (BlurContextMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val isNightSimulated = previewMode == BlurContextMode.NIGHT_MODE || systemDarkMode

    val rawBlurPercent = when {
        !config.enabled -> 0
        previewMode == BlurContextMode.HOME -> config.homeBlurPercent
        previewMode == BlurContextMode.APP_DRAWER -> config.drawerBlurPercent
        previewMode == BlurContextMode.FOLDER_VAULT -> config.folderVaultBlurPercent
        previewMode == BlurContextMode.NIGHT_MODE -> maxOf(config.homeBlurPercent, 25)
        else -> 0
    }

    val targetBlurFraction = rawBlurPercent / 100f
    val targetDimFraction = AdaptiveTextContrastEngine.computeEffectiveDimFraction(
        config = config,
        isDarkMode = isNightSimulated,
        forceNightPreview = previewMode == BlurContextMode.NIGHT_MODE,
    )

    val animatedBlur by animateFloatAsState(
        targetValue = targetBlurFraction,
        animationSpec = tween(durationMillis = 240),
        label = "preview_blur_fraction",
    )
    val animatedDim by animateFloatAsState(
        targetValue = targetDimFraction,
        animationSpec = tween(durationMillis = 240),
        label = "preview_dim_fraction",
    )

    val contrastStyle = remember(
        previewData.baseLuminance,
        animatedBlur,
        animatedDim,
        config.adaptiveTextContrast,
        isNightSimulated,
    ) {
        if (config.adaptiveTextContrast) {
            AdaptiveTextContrastEngine.computeContrastStyle(
                baseWallpaperLuminance = previewData.baseLuminance,
                blurFraction = animatedBlur,
                dimFraction = animatedDim,
            )
        } else {
            val useLight = isNightSimulated || previewData.baseLuminance < 0.46f
            AdaptiveContrastStyle(
                effectiveLuminance = previewData.baseLuminance,
                useLightText = useLight,
                textColor = if (useLight) 0xFFF8FAFC.toInt() else 0xFF111318.toInt(),
                secondaryTextColor = if (useLight) 0xD9E2E8F0.toInt() else 0xCC1E242E.toInt(),
                scrimColor = 0x00000000,
                scrimRadiusDp = 0f,
                scrimDyDp = 0f,
            )
        }
    }

    val animatedTextColor by animateColorAsState(
        targetValue = Color(contrastStyle.textColor),
        animationSpec = tween(durationMillis = 220),
        label = "preview_text_color",
    )
    val animatedSecondaryTextColor by animateColorAsState(
        targetValue = Color(contrastStyle.secondaryTextColor),
        animationSpec = tween(durationMillis = 220),
        label = "preview_secondary_text_color",
    )
    val animatedScrimColor by animateColorAsState(
        targetValue = Color(contrastStyle.scrimColor),
        animationSpec = tween(durationMillis = 220),
        label = "preview_scrim_color",
    )

    val textShadow = remember(animatedScrimColor, contrastStyle.scrimRadiusDp, contrastStyle.scrimDyDp, density) {
        if (contrastStyle.scrimRadiusDp > 0.1f) {
            with(density) {
                Shadow(
                    color = animatedScrimColor,
                    offset = Offset(0f, contrastStyle.scrimDyDp.dp.toPx()),
                    blurRadius = contrastStyle.scrimRadiusDp.dp.toPx(),
                )
            }
        } else {
            null
        }
    }

    val blurRadiusPx = with(density) {
        (animatedBlur * UniversalBlurConfig.MAX_BLUR_RADIUS_DP).dp.toPx()
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                // 1. Live Wallpaper (or scenic gradient fallback) with Hardware RenderEffect CLAMP blur
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadiusPx > 0.5f) {
                                renderEffect = AndroidRenderEffect.createBlurEffect(
                                    blurRadiusPx,
                                    blurRadiusPx,
                                    Shader.TileMode.CLAMP,
                                ).asComposeRenderEffect()
                            }
                        },
                ) {
                    if (previewData.bitmap != null) {
                        Image(
                            bitmap = previewData.bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        FallbackScenicWallpaper(
                            colors = previewData.fallbackColors,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Fallback frosted mist for Android < 12 where RenderEffect is unavailable
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && animatedBlur > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                (if (isNightSimulated) Color.Black else Color.White)
                                    .copy(alpha = animatedBlur * 0.28f),
                            ),
                    )
                }

                // 2. Smart Night Dimming Layer
                if (animatedDim > 0.004f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = animatedDim)),
                    )
                }

                // 3. Context-specific simulated Launcher UI (Clock + App Icons + Labels)
                when (previewMode) {
                    BlurContextMode.HOME,
                    BlurContextMode.NIGHT_MODE,
                    -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Top status badge + Clock
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column {
                                    Text(
                                        text = "09:41",
                                        style = TextStyle(
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = animatedTextColor,
                                            shadow = textShadow,
                                        ),
                                    )
                                    Text(
                                        text = stringResource(R.string.universal_blur_preview_date_sample),
                                        style = TextStyle(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = animatedSecondaryTextColor,
                                            shadow = textShadow,
                                        ),
                                    )
                                }
                                ContrastStatusPill(
                                    useLightText = contrastStyle.useLightText,
                                    effectiveLuminance = contrastStyle.effectiveLuminance,
                                )
                            }

                            // Sample Home Screen App Icons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                PreviewAppIcon(
                                    icon = Icons.Rounded.CameraAlt,
                                    label = stringResource(R.string.universal_blur_preview_app_camera),
                                    tint = MaterialTheme.colorScheme.primaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                                PreviewAppIcon(
                                    icon = Icons.Rounded.PhotoLibrary,
                                    label = stringResource(R.string.universal_blur_preview_app_photos),
                                    tint = MaterialTheme.colorScheme.secondaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                                PreviewAppIcon(
                                    icon = Icons.Rounded.ChatBubble,
                                    label = stringResource(R.string.universal_blur_preview_app_messages),
                                    tint = MaterialTheme.colorScheme.tertiaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                                PreviewAppIcon(
                                    icon = Icons.Rounded.MusicNote,
                                    label = stringResource(R.string.universal_blur_preview_app_music),
                                    tint = MaterialTheme.colorScheme.primaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                            }
                        }
                    }

                    BlurContextMode.APP_DRAWER -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    (if (contrastStyle.useLightText) Color.Black else Color.White)
                                        .copy(alpha = 0.14f + animatedBlur * 0.12f),
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(17.dp))
                                        .background(
                                            (if (contrastStyle.useLightText) Color.White else Color.Black)
                                                .copy(alpha = 0.16f),
                                        )
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = stringResource(R.string.universal_blur_preview_search_apps),
                                        style = TextStyle(
                                            fontSize = 12.sp,
                                            color = animatedSecondaryTextColor,
                                            shadow = textShadow,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                ContrastStatusPill(
                                    useLightText = contrastStyle.useLightText,
                                    effectiveLuminance = contrastStyle.effectiveLuminance,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                PreviewAppIcon(
                                    icon = Icons.Rounded.CameraAlt,
                                    label = stringResource(R.string.universal_blur_preview_app_camera),
                                    tint = MaterialTheme.colorScheme.primaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                                PreviewAppIcon(
                                    icon = Icons.Rounded.PhotoLibrary,
                                    label = stringResource(R.string.universal_blur_preview_app_photos),
                                    tint = MaterialTheme.colorScheme.secondaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                                PreviewAppIcon(
                                    icon = Icons.Rounded.ChatBubble,
                                    label = stringResource(R.string.universal_blur_preview_app_messages),
                                    tint = MaterialTheme.colorScheme.tertiaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                                PreviewAppIcon(
                                    icon = Icons.Rounded.MusicNote,
                                    label = stringResource(R.string.universal_blur_preview_app_music),
                                    tint = MaterialTheme.colorScheme.primaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textColor = animatedTextColor,
                                    textShadow = textShadow,
                                )
                            }
                        }
                    }

                    BlurContextMode.FOLDER_VAULT -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                        ) {
                            ContrastStatusPill(
                                useLightText = contrastStyle.useLightText,
                                effectiveLuminance = contrastStyle.effectiveLuminance,
                                modifier = Modifier.align(Alignment.TopEnd),
                            )

                            // Glassmorphic Folder / Vault Card
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth(0.84f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        (if (contrastStyle.useLightText) Color.White else Color.Black)
                                            .copy(alpha = 0.14f),
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = (if (contrastStyle.useLightText) Color.White else Color.Black)
                                            .copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(22.dp),
                                    )
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.universal_blur_preview_folder_name),
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = animatedTextColor,
                                        shadow = textShadow,
                                    ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    PreviewAppIcon(
                                        icon = Icons.Rounded.CameraAlt,
                                        label = stringResource(R.string.universal_blur_preview_app_camera),
                                        tint = MaterialTheme.colorScheme.primaryContainer,
                                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        textColor = animatedTextColor,
                                        textShadow = textShadow,
                                    )
                                    PreviewAppIcon(
                                        icon = Icons.Rounded.ChatBubble,
                                        label = stringResource(R.string.universal_blur_preview_app_messages),
                                        tint = MaterialTheme.colorScheme.tertiaryContainer,
                                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        textColor = animatedTextColor,
                                        textShadow = textShadow,
                                    )
                                    PreviewAppIcon(
                                        icon = Icons.Rounded.MusicNote,
                                        label = stringResource(R.string.universal_blur_preview_app_music),
                                        tint = MaterialTheme.colorScheme.secondaryContainer,
                                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        textColor = animatedTextColor,
                                        textShadow = textShadow,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mode switcher chips (Home / App Drawer / Folder / Night Mode)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val modeItems = listOf(
                Triple(BlurContextMode.HOME, R.string.universal_blur_mode_home, Icons.Rounded.Home),
                Triple(BlurContextMode.APP_DRAWER, R.string.universal_blur_mode_drawer, Icons.Rounded.Apps),
                Triple(BlurContextMode.FOLDER_VAULT, R.string.universal_blur_mode_folder, Icons.Rounded.Folder),
                Triple(BlurContextMode.NIGHT_MODE, R.string.universal_blur_mode_night, Icons.Rounded.DarkMode),
            )
            modeItems.forEach { (mode, labelRes, icon) ->
                FilterChip(
                    selected = previewMode == mode,
                    onClick = { onModeSelected(mode) },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
    }
}

@Composable
private fun ContrastStatusPill(
    useLightText: Boolean,
    effectiveLuminance: Float,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(
        if (useLightText) R.string.universal_blur_contrast_light_text else R.string.universal_blur_contrast_dark_text,
    )
    val brightnessPct = (effectiveLuminance * 100f).roundToInt().coerceIn(0, 100)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "$label · $brightnessPct%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PreviewAppIcon(
    icon: ImageVector,
    label: String,
    tint: Color,
    iconTint: Color,
    textColor: Color,
    textShadow: Shadow?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = textColor,
                shadow = textShadow,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FallbackScenicWallpaper(
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val c0 = colors.getOrElse(0) { MaterialTheme.colorScheme.primary }
    val c1 = colors.getOrElse(1) { MaterialTheme.colorScheme.secondary }
    val c2 = colors.getOrElse(2) { MaterialTheme.colorScheme.tertiary }
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(c0, c1, c2),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(size.width * 0.22f, size.height * 0.28f),
                radius = size.width * 0.48f,
            ),
            radius = size.width * 0.48f,
            center = Offset(size.width * 0.22f, size.height * 0.28f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c0.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(size.width * 0.82f, size.height * 0.78f),
                radius = size.width * 0.52f,
            ),
            radius = size.width * 0.52f,
            center = Offset(size.width * 0.82f, size.height * 0.78f),
        )
    }
}

private fun loadWallpaperPreviewData(
    context: Context,
    defaultFallback: List<Color>,
    isDarkMode: Boolean,
): WallpaperPreviewData {
    val wm = WallpaperManager.getInstance(context.applicationContext)
    val wallpaperColors = runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
    val baseLum = AdaptiveTextContrastEngine.extractWallpaperLuminance(
        colors = wallpaperColors,
        fallbackDarkMode = isDarkMode,
    )

    val fallbackPalette = if (wallpaperColors != null) {
        listOfNotNull(
            Color(wallpaperColors.primaryColor.toArgb()),
            wallpaperColors.secondaryColor?.toArgb()?.let { Color(it) },
            wallpaperColors.tertiaryColor?.toArgb()?.let { Color(it) },
        ).let { extracted ->
            when {
                extracted.size >= 3 -> extracted
                extracted.size == 2 -> listOf(extracted[0], extracted[1], defaultFallback.last())
                extracted.size == 1 -> listOf(extracted[0], defaultFallback[1], defaultFallback.last())
                else -> defaultFallback
            }
        }
    } else {
        defaultFallback
    }

    val bitmap = runCatching {
        val drawable = wm.drawable ?: return@runCatching null
        val maxSide = 480
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            val scale = minOf(maxSide.toFloat() / src.width.coerceAtLeast(1), maxSide.toFloat() / src.height.coerceAtLeast(1), 1f)
            val w = (src.width * scale).roundToInt().coerceAtLeast(1)
            val h = (src.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, w, h, true).asImageBitmap()
        } else {
            val bmp = Bitmap.createBitmap(maxSide, (maxSide * 0.6f).roundToInt(), Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }
    }.getOrNull()

    return WallpaperPreviewData(
        bitmap = bitmap,
        fallbackColors = fallbackPalette,
        baseLuminance = baseLum,
    )
}

@Composable
private fun BlurSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun BlurSliderRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}
