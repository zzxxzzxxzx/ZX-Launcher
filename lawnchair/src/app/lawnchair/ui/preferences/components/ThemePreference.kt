package app.lawnchair.ui.preferences.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SegmentedSelector

object ThemeChoice {
    const val LIGHT = "light"
    const val DARK = "dark"
    const val SYSTEM = "system"
}

@Composable
fun ThemePreference() {
    val adapter = preferenceManager().launcherTheme.getAdapter()
    val options = buildList {
        add(
            M3Option(
                value = ThemeChoice.LIGHT,
                label = stringResource(id = R.string.theme_light),
                icon = Icons.Rounded.LightMode,
            ),
        )
        add(
            M3Option(
                value = ThemeChoice.DARK,
                label = stringResource(id = R.string.theme_dark),
                icon = Icons.Rounded.DarkMode,
            ),
        )
        if (Utilities.ATLEAST_O_MR1) {
            add(
                M3Option(
                    value = ThemeChoice.SYSTEM,
                    label = stringResource(
                        id = if (Utilities.ATLEAST_P) R.string.theme_system_default else R.string.theme_follow_wallpaper,
                    ),
                    icon = Icons.Rounded.BrightnessAuto,
                ),
            )
        }
    }

    M3SegmentedSelector(
        title = stringResource(id = R.string.theme_label),
        options = options,
        selected = adapter.state.value,
        onSelect = adapter::onChange,
    )
}
