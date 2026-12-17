package app.lawnchair.ui.preferences.components.controls

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.components.layout.ProvideDescriptionTextStyle
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.preview.PreferenceGroupPreviewContainer
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance

@Composable
fun WarningPreference(
    text: String,
    modifier: Modifier = Modifier,
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ),
    iconTint: Color = MaterialTheme.colorScheme.error,
    textColor: Color = MaterialTheme.colorScheme.error,
) {
    WarningPreference(
        text = text,
        modifier = modifier,
        standalone = false,
        colors = colors,
        iconTint = iconTint,
        textColor = textColor,
    )
}

@Composable
fun WarningPreference(
    text: String,
    modifier: Modifier = Modifier,
    standalone: Boolean = true,
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ),
    iconTint: Color = MaterialTheme.colorScheme.error,
    textColor: Color = MaterialTheme.colorScheme.error,
) {
    val standaloneShape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius)
    PreferenceTemplate(
        modifier = modifier.expressiveEntrance(index = 0),
        title = {
            ProvideDescriptionTextStyle {
                Text(
                    text = text,
                    color = textColor,
                )
            }
        },
        startWidget = {
            M3TonalIconContainer(
                icon = Icons.Rounded.Warning,
                emphasized = true,
                containerColor = iconTint.copy(alpha = 0.14f),
                contentColor = iconTint,
                modifier = Modifier.expressiveBreathe(minScale = 0.96f, maxScale = 1.04f, durationMs = 2400),
            )
        },
        shapes = if (standalone) {
            ListItemShapes(
                shape = standaloneShape,
                selectedShape = standaloneShape,
                pressedShape = standaloneShape,
                focusedShape = standaloneShape,
                hoveredShape = standaloneShape,
                draggedShape = standaloneShape,
            )
        } else {
            ListItemDefaults.shapes()
        },
        colors = colors,
    )
}

@PreviewLawnchair
@Composable
private fun WarningPreferencePreview() {
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            WarningPreference(
                text = "Text",
            )
        }
    }
}

@PreviewLawnchair
@Composable
private fun WarningPreferenceStandalonePreview() {
    LawnchairTheme {
        WarningPreference(
            text = "Text",
            standalone = true,
        )
    }
}
