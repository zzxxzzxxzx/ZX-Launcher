package app.lawnchair.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.preferences.components.layout.ClickableIcon
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

@Composable
fun OverflowMenuGrouped(
    modifier: Modifier = Modifier,
    block: @Composable OverflowMenuGroupedScope.() -> Unit,
) {
    val showMenu = remember { mutableStateOf(false) }
    val overflowMenuGroupedScope = remember { OverflowMenuGroupedScopeImpl(showMenu) }
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val iconRotation by animateFloatAsState(
        targetValue = if (showMenu.value && expressiveEnabled) 90f else 0f,
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "overflow_menu_icon_rotation",
    )

    Box(
        modifier = modifier,
    ) {
        ClickableIcon(
            imageVector = Icons.Rounded.MoreVert,
            onClick = { showMenu.value = true },
            contentDescription = stringResource(id = R.string.action_more_options),
            modifier = Modifier.graphicsLayer { rotationZ = iconRotation },
        )
        DropdownMenuPopup(
            expanded = showMenu.value,
            onDismissRequest = { showMenu.value = false },
        ) {
            block(overflowMenuGroupedScope)
        }
    }
}

sealed interface OverflowMenuGroupedScope {
    fun hideMenu()
}

private class OverflowMenuGroupedScopeImpl(private val showState: MutableState<Boolean>) : OverflowMenuGroupedScope {
    override fun hideMenu() {
        showState.value = false
    }
}
