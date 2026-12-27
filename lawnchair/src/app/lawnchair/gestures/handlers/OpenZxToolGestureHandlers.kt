package app.lawnchair.gestures.handlers

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.Keep
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.palette.QuickCommandPaletteActivity
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceActivity
import com.zzxxzzxxzx.zxlauncher.privacy.PanicLockManager
import com.zzxxzzxxzx.zxlauncher.sidebar.QuickLaunchPadActivity
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService

@Keep
class OpenSmartVaultGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        SmartVaultActivity.launch(launcher)
    }
}

@Keep
class OpenRamBoosterGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        RamBoosterActivity.launch(launcher)
    }
}

@Keep
class OpenCommandPaletteGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        QuickCommandPaletteActivity.launch(launcher)
    }
}

@Keep
class OpenHiddenSpaceGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        HiddenSpaceActivity.launch(launcher)
    }
}

@Keep
class ToggleFocusSessionGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        if (FocusSessionService.state.value.isActive) {
            FocusSessionService.stopSession(launcher)
        } else {
            FocusSessionActivity.launch(launcher)
        }
    }
}

@Keep
class TriggerPanicLockGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        PanicLockManager.triggerPanicLock(launcher)
    }
}

@Keep
class ToggleFlashlightGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        val state = QuickLaunchPadActivity.toggleFlashlight(launcher)
        val msg = when (state) {
            true -> R.string.zx_shake_flashlight_on
            false -> R.string.zx_shake_flashlight_off
            null -> R.string.zx_shake_flashlight_unavailable
        }
        launcher.runOnUiThread {
            Toast.makeText(launcher, msg, Toast.LENGTH_SHORT).show()
        }
    }
}

@Keep
class OpenSmartRoutinesGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("zxlauncher://settings/smart-routines"),
        ).apply {
            `package` = launcher.packageName
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { launcher.startActivity(intent) }
    }
}
