package com.zzxxzzxxzx.zxlauncher.tiles

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import java.util.Locale

@Keep
class RamBoosterTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        runCatching {
            val tile = qsTile ?: return
            tile.label = getString(R.string.qs_tile_ram_booster_label)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_ram_booster)
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val availBytes = readAvailableRamBytes()
                tile.subtitle = if (availBytes > 0L) {
                    getString(R.string.qs_tile_ram_booster_subtitle, formatRamSize(availBytes))
                } else {
                    getString(R.string.qs_tile_ram_booster_subtitle_fallback)
                }
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val launchIntent = Intent(this, RamBoosterActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    REQUEST_CODE,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launchIntent)
            }
        }
    }

    private fun readAvailableRamBytes(): Long {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val memInfo = ActivityManager.MemoryInfo()
        return runCatching {
            am.getMemoryInfo(memInfo)
            memInfo.availMem.coerceAtLeast(0L)
        }.getOrDefault(0L)
    }

    private fun formatRamSize(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) {
            String.format(Locale.getDefault(), "%.1f GB", gb)
        } else {
            val mb = (bytes / (1024.0 * 1024.0)).toInt().coerceAtLeast(1)
            "$mb MB"
        }
    }

    companion object {
        private const val REQUEST_CODE = 41020
    }
}
