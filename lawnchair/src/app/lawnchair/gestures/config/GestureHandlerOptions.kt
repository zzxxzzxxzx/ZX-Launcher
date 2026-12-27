package app.lawnchair.gestures.config

import android.app.Activity
import android.content.Context

val gestureHandlerOptions = listOf(
    GestureHandlerOption.NoOp,
    GestureHandlerOption.Sleep,
    GestureHandlerOption.Recents,
    GestureHandlerOption.OpenNotifications,
    GestureHandlerOption.OpenQuickSettings,
    GestureHandlerOption.OpenAppDrawer,
    GestureHandlerOption.OpenAppSearch,
    GestureHandlerOption.OpenSearch,
    GestureHandlerOption.OpenApp,
    GestureHandlerOption.OpenAssistant,
    GestureHandlerOption.OpenSmartVault,
    GestureHandlerOption.OpenRamBooster,
    GestureHandlerOption.OpenCommandPalette,
    GestureHandlerOption.OpenHiddenSpace,
    GestureHandlerOption.ToggleFocusSession,
    GestureHandlerOption.TriggerPanicLock,
    GestureHandlerOption.ToggleFlashlight,
    GestureHandlerOption.OpenSmartRoutines,
)

suspend fun GestureHandlerOption.buildConfigFrom(context: Context): GestureHandlerConfig? {
    val activity = context as? Activity ?: return null
    return buildConfig(activity)
}
