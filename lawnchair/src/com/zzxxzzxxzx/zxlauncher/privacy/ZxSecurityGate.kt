package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.drop

/**
 * Shared security lifecycle observer for sensitive ZX Launcher screens (Hidden Space,
 * Hidden Space Settings, Security Log, Notification Vault, Smart Vault biometric snippets).
 *
 * Ensures consistent:
 * 1. `FLAG_SECURE` screenshot / recents protection while the screen is active.
 * 2. Automatic re-lock on `Lifecycle.Event.ON_STOP`.
 * 3. Automatic re-lock on `Intent.ACTION_SCREEN_OFF`.
 * 4. Immediate re-lock when [PanicLockManager.triggerPanicLock] fires.
 */
@Keep
@Composable
fun ObserveSecurityLifecycle(
    enableFlagSecure: Boolean = true,
    onRelock: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnRelock by rememberUpdatedState(onRelock)

    if (enableFlagSecure) {
        DisposableEffect(context) {
            val window = (context as? Activity)?.window
            val hadFlagSecure = window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
            if (window != null && !hadFlagSecure) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            onDispose {
                if (window != null && !hadFlagSecure) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                currentOnRelock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        val screenOffReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    currentOnRelock()
                }
            }
        }
        val appContext = context.applicationContext
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                screenOffReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { appContext.unregisterReceiver(screenOffReceiver) }
        }
    }

    LaunchedEffect(Unit) {
        PanicLockManager.panicLockNonce.drop(1).collect {
            currentOnRelock()
        }
    }
}
