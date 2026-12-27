package com.zzxxzzxxzx.zxlauncher.ui.m3

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.motion.ExpressiveRollingValue
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressNudge
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/**
 * Grouped Expressive Material 3 Card container for settings items.
 * Features rounded 28.dp expressive geometry ([surfaceContainerLow]), subtle hairline border,
 * spring-driven content resize, and staggered entrance animation.
 */
@Keep
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3PreferenceGroup(
    modifier: Modifier = Modifier,
    heading: String? = null,
    description: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
    entranceIndex: Int = 0,
    content: @Composable ColumnScope.() -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_group_container_color",
    )
    val border = highContrastBorderStroke()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .expressiveEntrance(index = entranceIndex),
    ) {
        if (!heading.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .padding(
                        start = M3SettingsTokens.CategoryHeaderStartInset,
                        end = M3SettingsTokens.CategoryHeaderStartInset,
                        bottom = M3SettingsTokens.CategoryHeaderBottomSpacing,
                    )
                    .semantics { heading() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 6.dp)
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

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = ZXMotionSpecs.defaultSpatialSpec(
                        enabled = expressiveEnabled,
                        durationScale = durationScale,
                    ),
                ),
            shape = shape,
            color = animatedContainerColor,
            border = border,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }

        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = M3SettingsTokens.CategoryHeaderStartInset,
                    end = M3SettingsTokens.CategoryHeaderStartInset,
                    top = M3SettingsTokens.CategoryHeaderBottomSpacing,
                ),
            )
        }
    }
}

/**
 * Expressive Material 3 tonal icon container that smoothly morphs between a circle and a
 * soft expressive squircle when [emphasized] or [pressed] is active, with spring color
 * transitions and a subtle tactile pop.
 */
@Keep
@Composable
fun M3TonalIconContainer(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    size: Dp = M3SettingsTokens.IconContainerSize,
    shape: Shape? = null,
    containerColor: Color = if (emphasized) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    },
    contentColor: Color = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    },
    contentDescription: String? = null,
    pressed: Boolean = false,
) {
    M3TonalIconShell(
        modifier = modifier,
        emphasized = emphasized,
        pressed = pressed,
        size = size,
        explicitShape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
    ) { resolvedContentColor ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedContentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Drawable-resource overload of [M3TonalIconContainer].
 */
@Keep
@Composable
fun M3TonalIconContainer(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    size: Dp = M3SettingsTokens.IconContainerSize,
    shape: Shape? = null,
    containerColor: Color = if (emphasized) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    },
    contentColor: Color = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    },
    contentDescription: String? = null,
    pressed: Boolean = false,
) {
    M3TonalIconShell(
        modifier = modifier,
        emphasized = emphasized,
        pressed = pressed,
        size = size,
        explicitShape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
    ) { resolvedContentColor ->
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = resolvedContentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun M3TonalIconShell(
    emphasized: Boolean,
    pressed: Boolean,
    size: Dp,
    explicitShape: Shape?,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    iconContent: @Composable (Color) -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_icon_bg",
    )
    val animatedContentColor by animateColorAsState(
        targetValue = contentColor,
        animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_icon_tint",
    )

    val morphActive = emphasized || pressed
    val targetRadius = if (morphActive) (size * 0.32f) else (size / 2f)
    val cornerRadius by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "m3_icon_corner_morph",
    )

    val popScale = remember { Animatable(1f) }
    LaunchedEffect(emphasized) {
        if (expressiveEnabled && durationScale > 0f && emphasized) {
            popScale.snapTo(0.88f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = ZXMotionSpecs.expressivePop(durationScale = durationScale),
            )
        } else {
            popScale.snapTo(1f)
        }
    }

    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed && expressiveEnabled) 0.92f else 1f,
        animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
        label = "m3_icon_press_scale",
    )

    val resolvedShape = explicitShape ?: RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val s = popScale.value * pressScaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(resolvedShape)
            .background(animatedContainerColor),
        contentAlignment = Alignment.Center,
    ) {
        iconContent(animatedContentColor)
    }
}

/**
 * Standard Material 3 Expressive Preference Item with morphing Tonal Icon Container,
 * M3 typography hierarchy (`titleMedium` / `bodyMedium`), rolling animated badge,
 * trailing widget with subtle press nudge, and haptic feedback.
 */
@Keep
@Composable
fun M3PreferenceItem(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    defaultIcon: ImageVector = Icons.Rounded.Tune,
    emphasizedIcon: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    badgeText: String? = null,
    nudgeTrailingOnPress: Boolean = true,
    showChevron: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val rowBg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f)
            isPressed && onClick != null && enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_pref_item_bg",
    )

    val titleColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_pref_item_title_color",
    )

    val contentAlphaState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_pref_item_alpha",
    )

    val clickableModifier = if (onClick != null && enabled) {
        Modifier
            .expressivePressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
            ) {
                ZXHaptics.contextClick(view)
                onClick()
            }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = M3SettingsTokens.RowMinHeight)
            .background(rowBg)
            .then(if (!enabled) Modifier.semantics { disabled() } else Modifier)
            .then(clickableModifier)
            .graphicsLayer { alpha = contentAlphaState.value }
            .padding(
                horizontal = M3SettingsTokens.RowHorizontalPadding,
                vertical = M3SettingsTokens.RowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            icon != null -> {
                M3TonalIconContainer(
                    icon = icon,
                    emphasized = emphasizedIcon || selected,
                    pressed = isPressed && onClick != null && enabled,
                )
                Spacer(modifier = Modifier.width(M3SettingsTokens.IconToTextSpacing))
            }
            iconRes != null -> {
                M3TonalIconContainer(
                    iconRes = iconRes,
                    emphasized = emphasizedIcon || selected,
                    pressed = isPressed && onClick != null && enabled,
                )
                Spacer(modifier = Modifier.width(M3SettingsTokens.IconToTextSpacing))
            }
            else -> {
                M3TonalIconContainer(
                    icon = defaultIcon,
                    emphasized = emphasizedIcon || selected,
                    pressed = isPressed && onClick != null && enabled,
                )
                Spacer(modifier = Modifier.width(M3SettingsTokens.IconToTextSpacing))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .animateContentSize(
                    animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                ),
            verticalArrangement = Arrangement.spacedBy(M3SettingsTokens.TitleToSummarySpacing),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badgeText.isNullOrBlank()) {
                    M3BadgePill(text = badgeText)
                }
            }
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val resolvedTrailingContent: (@Composable () -> Unit)? = trailingContent ?: if (showChevron) {
            {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            null
        }
        if (resolvedTrailingContent != null) {
            Spacer(modifier = Modifier.width(M3SettingsTokens.TextToTrailingSpacing))
            Box(
                modifier = if (nudgeTrailingOnPress && onClick != null && enabled) {
                    Modifier.expressivePressNudge(
                        interactionSource = interactionSource,
                        nudgeX = 3.dp,
                    )
                } else {
                    Modifier
                },
            ) {
                resolvedTrailingContent()
            }
        }
    }
}

/**
 * Subtle inset divider for separating items inside an [M3PreferenceGroup] when desired.
 */
@Keep
@Composable
fun M3GroupDivider(
    modifier: Modifier = Modifier,
    insetStart: Dp = M3SettingsTokens.DividerStartInset,
) {
    HorizontalDivider(
        modifier = modifier.padding(
            start = insetStart,
            end = M3SettingsTokens.DividerEndInset,
        ),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    )
}

/**
 * Capsule pill badge using Material 3 `surfaceContainerHighest` or `secondaryContainer`
 * with rolling expressive text animation when the value changes.
 */
@Keep
@Composable
fun M3BadgePill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val animatedBg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_badge_bg",
    )
    val animatedFg by animateColorAsState(
        targetValue = contentColor,
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_badge_fg",
    )

    Surface(
        modifier = modifier.animateContentSize(
            animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
        ),
        shape = CircleShape,
        color = animatedBg,
    ) {
        ExpressiveRollingValue(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) { targetText ->
            Text(
                text = targetText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = animatedFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Expressive Material 3 Card surface for previews, banners, and hero sections.
 */
@Keep
@Composable
fun M3ExpressiveCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = highContrastBorderStroke()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    content: @Composable ColumnScope.() -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
        label = "m3_card_bg",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
            ),
        shape = shape,
        color = animatedContainerColor,
        border = border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content,
        )
    }
}

/**
 * Material 3 Expressive Permission Banner Card ([RoundedCornerShape(28.dp)], [errorContainer] or [tertiaryContainer])
 * shown at the top of feature screens requiring special Android system permissions.
 */
@Keep
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3PermissionBannerCard(
    title: String,
    description: String,
    actionLabel: String,
    icon: ImageVector,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    useTertiaryContainer: Boolean = false,
) {
    val view = LocalView.current
    val buttonInteractionSource = remember { MutableInteractionSource() }
    val containerColor = if (useTertiaryContainer) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (useTertiaryContainer) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    val buttonContainerColor = if (useTertiaryContainer) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.error
    }
    val buttonContentColor = if (useTertiaryContainer) {
        MaterialTheme.colorScheme.onTertiary
    } else {
        MaterialTheme.colorScheme.onError
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .expressiveEntrance(index = 0),
        shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
        color = containerColor,
        border = highContrastBorderStroke(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .expressiveBreathe(minScale = 0.96f, maxScale = 1.05f, durationMs = 2200)
                        .clip(RoundedCornerShape(14.dp))
                        .background(contentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.9f),
            )
            Button(
                onClick = {
                    ZXHaptics.contextClick(view)
                    onActionClick()
                },
                shapes = ButtonDefaults.shapes(),
                interactionSource = buttonInteractionSource,
                modifier = Modifier.expressivePressScale(interactionSource = buttonInteractionSource),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonContainerColor,
                    contentColor = buttonContentColor,
                ),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}
