package com.zzxxzzxxzx.zxlauncher.tabs

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.util.Log
import androidx.annotation.Keep
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Zero-idle-drain package monitor backed directly by the system [LauncherApps.Callback]
 * attached to the active Launcher lifecycle (no background BroadcastReceiver or polling).
 */
@Keep
class CustomTabPackageMonitor(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps? = appContext.getSystemService(LauncherApps::class.java)
    private val errorHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled error in CustomTabPackageMonitor", throwable)
    }
    private var scope: CoroutineScope? = null
    private var registered = false

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            scope?.launch {
                CustomTabLifecycleManager.handlePackageRemoved(appContext, packageName)
            }
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            scope?.launch {
                CustomTabLifecycleManager.handlePackageAdded(appContext, packageName)
            }
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            scope?.launch {
                CustomTabLifecycleManager.handlePackageChanged(appContext, packageName)
            }
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) {
            if (replacing) return
            scope?.launch {
                packageNames.forEach { pkg ->
                    CustomTabLifecycleManager.handlePackageAdded(appContext, pkg)
                }
            }
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) {
            if (replacing) return
            scope?.launch {
                packageNames.forEach { pkg ->
                    CustomTabLifecycleManager.handlePackageRemoved(appContext, pkg)
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val service = launcherApps ?: return
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + errorHandler)
        runCatching {
            service.registerCallback(callback, Handler(Looper.getMainLooper()))
            registered = true
        }.onFailure { throwable ->
            Log.w(TAG, "Failed to register LauncherApps.Callback", throwable)
            scope?.cancel()
            scope = null
        }
    }

    fun triggerOnDemandReconcile() {
        val activeScope = scope ?: return
        activeScope.launch {
            CustomTabLifecycleManager.reconcile(
                context = appContext,
                applyAutoAssignForNewApps = true,
                force = false,
            )
        }
    }

    fun unregister() {
        if (registered) {
            runCatching { launcherApps?.unregisterCallback(callback) }
                .onFailure { throwable ->
                    Log.w(TAG, "Failed to unregister LauncherApps.Callback", throwable)
                }
            registered = false
        }
        scope?.cancel()
        scope = null
    }

    companion object {
        private const val TAG = "CustomTabPkgMonitor"
    }
}
