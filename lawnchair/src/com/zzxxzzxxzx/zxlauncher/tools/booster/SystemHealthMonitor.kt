package com.zzxxzzxxzx.zxlauncher.tools.booster

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.annotation.Keep
import java.util.Locale
import kotlin.math.max

@Keep
data class SystemHealthSnapshot(
    val usedRamBytes: Long,
    val totalRamBytes: Long,
    val availRamBytes: Long,
    val lowMemory: Boolean,
    val usedStorageBytes: Long,
    val totalStorageBytes: Long,
    val availStorageBytes: Long,
    val batteryTempCelsius: Float,
    val batteryLevelPercent: Int,
) {
    val ramUsageFraction: Float
        get() = if (totalRamBytes > 0L) (usedRamBytes.toFloat() / totalRamBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val storageUsageFraction: Float
        get() = if (totalStorageBytes > 0L) (usedStorageBytes.toFloat() / totalStorageBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Keep
data class RamBoostResult(
    val freedBytes: Long,
    val clearedProcessCount: Int,
    val afterSnapshot: SystemHealthSnapshot,
)

object SystemHealthMonitor {

    fun captureSnapshot(context: Context): SystemHealthSnapshot {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }

        val totalRam = memInfo.totalMem.coerceAtLeast(1L)
        val availRam = memInfo.availMem.coerceIn(0L, totalRam)
        val usedRam = (totalRam - availRam).coerceAtLeast(0L)

        var totalStorage = 1L
        var availStorage = 0L
        runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            totalStorage = statFs.totalBytes.coerceAtLeast(1L)
            availStorage = statFs.availableBytes.coerceIn(0L, totalStorage)
        }
        val usedStorage = (totalStorage - availStorage).coerceAtLeast(0L)

        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempCelsius = tempTenths / 10f
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0

        return SystemHealthSnapshot(
            usedRamBytes = usedRam,
            totalRamBytes = totalRam,
            availRamBytes = availRam,
            lowMemory = memInfo.lowMemory,
            usedStorageBytes = usedStorage,
            totalStorageBytes = totalStorage,
            availStorageBytes = availStorage,
            batteryTempCelsius = tempCelsius,
            batteryLevelPercent = batteryPct,
        )
    }

    fun boostRam(context: Context): RamBoostResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val before = captureSnapshot(context)
        var clearedCount = 0

        if (am != null) {
            val myPackage = context.packageName
            val pm = context.packageManager
            val runningPackages = LinkedHashSet<String>()
            val packagesToKill = LinkedHashSet<String>()

            // Include currently running app processes visible to the launcher
            runCatching {
                am.runningAppProcesses.orEmpty().forEach { proc ->
                    proc.pkgList.orEmpty().forEach { pkg ->
                        if (pkg != myPackage) {
                            runningPackages.add(pkg)
                            packagesToKill.add(pkg)
                        }
                    }
                }
            }

            // Include installed non-persistent user apps so background cached processes are trimmed
            runCatching {
                pm.getInstalledApplications(0).forEach { appInfo ->
                    val isPersistent = (appInfo.flags and ApplicationInfo.FLAG_PERSISTENT) != 0
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (!isPersistent && !isSystem && appInfo.packageName != myPackage) {
                        packagesToKill.add(appInfo.packageName)
                    }
                }
            }

            for (pkg in packagesToKill) {
                runCatching {
                    am.killBackgroundProcesses(pkg)
                    if (pkg in runningPackages) {
                        clearedCount++
                    }
                }
            }
        }

        // Request GC in our own process as well to release unused bitmaps/caches
        runCatching { System.gc() }

        val after = captureSnapshot(context)
        val freed = max(0L, after.availRamBytes - before.availRamBytes)
        return RamBoostResult(
            freedBytes = freed,
            clearedProcessCount = clearedCount,
            afterSnapshot = after,
        )
    }

    fun formatBytesGb(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatBytesMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
