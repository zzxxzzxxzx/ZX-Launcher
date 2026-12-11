package com.zzxxzzxxzx.zxlauncher.ui.m3

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale

/**
 * Grouped Expressive Material 3 Card container for settings items.
 * Replaces legacy flat dividers with a rounded 24.dp tonal card ([surfaceContainerLow])
 * and subtle hairline border, matching Android 15/16 Settings.
 */
@Keep
@Composable
fun M3PreferenceGroup(
    modifier: Modifier = Modifier,
    heading: String? = null,
    description: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = highContrastBorderStroke()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

    Column(modifier = modifier.fillMaxWidth()) {
        if (!heading.isNullOrBlank()) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(
                        start = M3SettingsTokens.CategoryHeaderStartInset,
                        end = M3SettingsTokens.CategoryHeaderStartInset,
                        bottom = M3SettingsTokens.CategoryHeaderBottomSpacing,
                    )
                    .semantics { heading() },
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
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
 * Tonal circular/squircle 40.dp container for leading icons in M3 settings rows.
 */
@Keep
@Composable
fun M3TonalIconContainer(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    size: Dp = 40.dp,
    shape: Shape = CircleShape,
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
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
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
    size: Dp = 40.dp,
    shape: Shape = CircleShape,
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
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Standard Material 3 Preference Item with optional Tonal Icon Container,
 * M3 typography hierarchy (`titleMedium` / `bodyMedium`), optional badge,
 * trailing widget, and haptic feedback.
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
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val rowBg = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }

    val clickableModifier = if (onClick != null && enabled) {
        Modifier
            .expressivePressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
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
            .then(clickableModifier)
            .alpha(if (enabled) 1f else 0.45f)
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
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
            iconRes != null -> {
                M3TonalIconContainer(
                    iconRes = iconRes,
                    emphasized = emphasizedIcon || selected,
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
            else -> {
                M3TonalIconContainer(
                    icon = defaultIcon,
                    emphasized = emphasizedIcon || selected,
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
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

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailingContent()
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
 * Capsule pill badge using Material 3 `surfaceContainerHighest` or `secondaryContainer`.
 */
@Keep
@Composable
fun M3BadgePill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * Expressive Material 3 Card surface for previews, banners, and hero sections.
 */
@Keep
@Composable
fun M3ExpressiveCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = highContrastBorderStroke()
        ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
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
 * Material 3 Expressive Permission Banner Card ([RoundedCornerShape(24.dp)], [errorContainer] or [tertiaryContainer])
 * shown at the top of feature screens requiring special Android system permissions (e.g., Usage Access, Notification Access).
 */
@Keep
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
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
        color = containerColor,
        border = highContrastBorderStroke(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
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
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.9f),
            )
            androidx.compose.material3.Button(
                onClick = onActionClick,
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = buttonContainerColor,
                    contentColor = buttonContentColor,
                ),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}
