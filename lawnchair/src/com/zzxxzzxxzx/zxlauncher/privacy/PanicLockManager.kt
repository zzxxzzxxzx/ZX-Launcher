package com.zzxxzzxxzx.zxlauncher.privacy

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.Keep
import app.lawnchair.applock.AppLockManager
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Immediate Panic Lock controller:
 * Clears all temporarily unlocked App Lock sessions, closes active Hidden Space & Smart App Vault
 * instances, logs the event, and gives crisp haptic + toast confirmation.
 */
@Keep
object PanicLockManager {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _panicLockNonce = MutableStateFlow(0L)
    val panicLockNonce: StateFlow<Long> = _panicLockNonce.asStateFlow()

    @JvmStatic
    fun triggerPanicLock(context: Context) {
        val appContext = context.applicationContext
        _panicLockNonce.value = _panicLockNonce.value + 1L
        AppLockManager.clearUnlocked()
        HiddenSpaceActivity.closeActiveInstance()
        SmartVaultActivity.closeActiveInstance()
        SecurityLogStorage.recordPanicLock(appContext)
        ZXHaptics.widgetToggleClick(appContext)
        mainHandler.post {
            Toast.makeText(appContext, R.string.zx_panic_lock_triggered_toast, Toast.LENGTH_SHORT).show()
        }
    }
}
