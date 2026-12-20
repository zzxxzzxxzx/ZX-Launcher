package app.lawnchair.ui.preferences.components.layout

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlin.math.abs

@Composable
fun Chip(
    label: String,
    currentOffset: Float,
    page: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val selectedProgress = 1f - abs(currentOffset - page).coerceIn(0f, 1f)
    Chip(
        label = label,
        selectedProgress = selectedProgress,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun Chip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val selectedProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
        label = "chip_selected_progress",
    )
    Chip(
        label = label,
        selectedProgress = selectedProgress,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun Chip(
    label: String,
    selectedProgress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 8.dp
            else -> (10f + 10f * selectedProgress.coerceIn(0f, 1f)).dp
        },
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "chip_corner_morph",
    )
    val shape = RoundedCornerShape(cornerRadius)
    val textColor = lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.onSecondaryContainer,
        selectedProgress.coerceIn(0f, 1f),
    )
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val borderColor = outlineColor.copy(alpha = outlineColor.alpha * (1f - selectedProgress.coerceIn(0f, 1f)))

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
            )
            .clip(shape)
            .background(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = selectedProgress.coerceIn(0f, 1f)))
            .border(width = 1.dp, color = borderColor, shape = shape)
            .semantics { selected = selectedProgress > 0.5f }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selectedProgress > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
        )
    }
}
