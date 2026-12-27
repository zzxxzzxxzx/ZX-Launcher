package app.lawnchair.ui.preferences.destinations

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.LawnchairApp
import app.lawnchair.gestures.handlers.SleepMode
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.GestureHandlerPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.IconSwipeActions
import app.lawnchair.ui.preferences.navigation.Quickstep
import app.lawnchair.ui.preferences.navigation.ShakeActionSettings
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.effects.ShakeActionType
import com.zzxxzzxxzx.zxlauncher.effects.ZxEffectsStorage

@Composable
fun GesturePreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager2()
    PreferenceLayout(
        label = stringResource(id = R.string.gestures_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup {
            GestureHandlerPreference(
                adapter = prefs.doubleTapGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_double_tap),
                icon = Icons.Rounded.TouchApp,
            )
            GestureHandlerPreference(
                adapter = prefs.swipeUpGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_swipe_up),
                icon = Icons.Rounded.SwipeUp,
            )
            GestureHandlerPreference(
                adapter = prefs.swipeDownGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_swipe_down),
                icon = Icons.Rounded.SwipeDown,
            )
            GestureHandlerPreference(
                adapter = prefs.twoFingerSwipeUpGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_two_finger_swipe_up),
                icon = Icons.Rounded.KeyboardDoubleArrowUp,
            )
            GestureHandlerPreference(
                adapter = prefs.twoFingerSwipeDownGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_two_finger_swipe_down),
                icon = Icons.Rounded.KeyboardDoubleArrowDown,
            )
            GestureHandlerPreference(
                adapter = prefs.homePressGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_home_tap),
                icon = Icons.Rounded.Home,
            )
            GestureHandlerPreference(
                adapter = prefs.backPressGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_back_tap),
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.sleep_mode_label)) {
            ListPreference(
                adapter = prefs.sleepMode.getAdapter(),
                entries = SleepMode.entries(),
                label = stringResource(id = R.string.sleep_mode_label),
                icon = Icons.Rounded.Bedtime,
            )
        }
        val navController = LocalNavController.current
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            ZxEffectsStorage.ensureLoaded(context)
        }
        val effectsState by ZxEffectsStorage.state.collectAsState()
        val shakeSummary = if (effectsState.shakeAction.enabled && effectsState.shakeAction.action != ShakeActionType.NONE) {
            val actionLabel = when (effectsState.shakeAction.action) {
                ShakeActionType.TOGGLE_FLASHLIGHT -> stringResource(R.string.zx_shake_action_flashlight)
                ShakeActionType.OPEN_CAMERA -> stringResource(R.string.zx_shake_action_camera)
                ShakeActionType.LOCK_SCREEN -> stringResource(R.string.zx_shake_action_lock_screen)
                ShakeActionType.GO_TO_FIRST_HOME -> stringResource(R.string.zx_shake_action_first_home)
                ShakeActionType.PANIC_LOCK -> stringResource(R.string.zx_shake_action_panic_lock)
                ShakeActionType.NONE -> stringResource(R.string.qs_tile_state_off)
            }
            "${stringResource(R.string.qs_tile_state_on)} • $actionLabel"
        } else {
            stringResource(R.string.qs_tile_state_off)
        }
        PreferenceGroup(heading = stringResource(id = R.string.zx_icon_swipe_actions_title)) {
            ClickablePreference(
                label = stringResource(id = R.string.zx_icon_swipe_actions_title),
                subtitle = stringResource(id = R.string.zx_icon_swipe_actions_desc),
                icon = Icons.Rounded.SwipeUp,
                onClick = { navController.navigate(IconSwipeActions) },
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.zx_shake_section)) {
            ClickablePreference(
                label = stringResource(id = R.string.zx_shake_section),
                subtitle = shakeSummary,
                icon = Icons.Rounded.Vibration,
                onClick = { navController.navigate(ShakeActionSettings) },
            )
        }
        if (LawnchairApp.isRecentsEnabled) {
            PreferenceGroup(heading = stringResource(id = R.string.quickstep_label)) {
                ClickablePreference(
                    label = stringResource(id = R.string.quickstep_label),
                    subtitle = stringResource(id = R.string.quickstep_description),
                    icon = Icons.Rounded.ViewCarousel,
                    onClick = { navController.navigate(Quickstep) },
                )
            }
        }
    }
}
