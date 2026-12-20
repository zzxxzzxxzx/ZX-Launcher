package com.zzxxzzxxzx.zxlauncher.privacy

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
enum class AuditPermissionCategory(val permissions: Set<String>) {
    LOCATION(
        setOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        ),
    ),
    CAMERA(
        setOf(
            Manifest.permission.CAMERA,
        ),
    ),
    MICROPHONE(
        setOf(
            Manifest.permission.RECORD_AUDIO,
        ),
    ),
    CONTACTS(
        setOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.GET_ACCOUNTS,
        ),
    ),
    INSTALL_UNKNOWN_APPS(
        setOf(
            Manifest.permission.REQUEST_INSTALL_PACKAGES,
        ),
    ),
}

@Keep
@Stable
data class AuditedAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isSystemApp: Boolean,
    val grantedCategories: Set<AuditPermissionCategory>,
)

@Keep
@Immutable
data class PermissionAuditReport(
    val scannedAtMillis: Long,
    val totalScannedApps: Int,
    val uniqueSensitiveAppCount: Int,
    val appsByCategory: Map<AuditPermissionCategory, List<AuditedAppInfo>>,
)

/**
 * On-demand permission & privacy scanner powered by PackageManager.
 * Performs zero background work and runs only when explicitly invoked by the user.
 */
@Keep
object PermissionAuditScanner {

    suspend fun scanInstalledApps(
        context: Context,
        includeSystemApps: Boolean = false,
    ): PermissionAuditReport = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        val ownPackage = context.packageName

        val packages = getInstalledPackagesWithPermissions(pm)
        val bucketMap = AuditPermissionCategory.entries.associateWith { mutableListOf<AuditedAppInfo>() }
        var scannedCount = 0
        val uniqueSensitivePackages = mutableSetOf<String>()

        for (pkgInfo in packages) {
            val pkgName = pkgInfo.packageName ?: continue
            if (pkgName == ownPackage) continue
            val appInfo = pkgInfo.applicationInfo ?: continue

            val isPureSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isPureSystem && !includeSystemApps) continue

            scannedCount++

            val requested = pkgInfo.requestedPermissions ?: continue
            val flags = pkgInfo.requestedPermissionsFlags

            val grantedRuntime = mutableSetOf<String>()
            var requestsInstallPackages = false
            for (i in requested.indices) {
                val perm = requested[i] ?: continue
                if (perm == Manifest.permission.REQUEST_INSTALL_PACKAGES) {
                    requestsInstallPackages = true
                }
                val isGranted = flags != null &&
                    i < flags.size &&
                    (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                if (isGranted) {
                    grantedRuntime.add(perm)
                }
            }

            val grantedCategories = mutableSetOf<AuditPermissionCategory>()

            for (category in AuditPermissionCategory.entries) {
                when (category) {
                    AuditPermissionCategory.INSTALL_UNKNOWN_APPS -> {
                        if (requestsInstallPackages &&
                            isInstallUnknownAppsGranted(
                                grantedRuntime = grantedRuntime,
                                appOps = appOps,
                                uid = appInfo.uid,
                                packageName = pkgName,
                            )
                        ) {
                            grantedCategories.add(category)
                        }
                    }
                    else -> {
                        if (category.permissions.any { it in grantedRuntime }) {
                            grantedCategories.add(category)
                        }
                    }
                }
            }

            if (grantedCategories.isEmpty()) continue

            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: pkgName
            val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()

            val auditedApp = AuditedAppInfo(
                packageName = pkgName,
                label = label,
                icon = icon,
                isSystemApp = isPureSystem,
                grantedCategories = grantedCategories,
            )

            uniqueSensitivePackages.add(pkgName)
            for (cat in grantedCategories) {
                bucketMap[cat]?.add(auditedApp)
            }
        }

        val sortedMap = bucketMap.mapValues { (_, list) ->
            list.sortedBy { it.label.lowercase() }
        }

        PermissionAuditReport(
            scannedAtMillis = System.currentTimeMillis(),
            totalScannedApps = scannedCount,
            uniqueSensitiveAppCount = uniqueSensitivePackages.size,
            appsByCategory = sortedMap,
        )
    }

    fun openAppDetailsSettings(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackagesWithPermissions(pm: PackageManager): List<PackageInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }
        }.getOrDefault(emptyList())
    }

    @Suppress("DEPRECATION")
    private fun isInstallUnknownAppsGranted(
        grantedRuntime: Set<String>,
        appOps: AppOpsManager?,
        uid: Int,
        packageName: String,
    ): Boolean {
        if (appOps != null) {
            val result = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        "android:request_install_packages",
                        uid,
                        packageName,
                    )
                } else {
                    appOps.checkOpNoThrow(
                        "android:request_install_packages",
                        uid,
                        packageName,
                    )
                }
            }
            val mode = result.getOrNull()
            if (mode != null) {
                return mode == AppOpsManager.MODE_ALLOWED
            }
            // Third-party apps lack GET_APP_OPS_STATS, so AppOps throws SecurityException for
            // other UIDs. Fall back to surfacing apps that declare REQUEST_INSTALL_PACKAGES.
            if (result.exceptionOrNull() is SecurityException) {
                return true
            }
        }
        return Manifest.permission.REQUEST_INSTALL_PACKAGES in grantedRuntime
    }
}
