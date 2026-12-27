package com.zzxxzzxxzx.zxlauncher.tiles

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionPolicy
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionStorage

@Keep
class FocusSessionTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val current = FocusSessionService.state.value
        if (current.isActive) {
            FocusSessionService.stopSession(applicationContext)
        } else {
            FocusSessionStorage.ensureLoaded(applicationContext)
            FocusSessionService.startSession(applicationContext, FocusSessionStorage.lastConfig.value)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val session = FocusSessionService.state.value
        runCatching {
            tile.label = getString(R.string.qs_tile_focus_session_label)
            if (session.isActive) {
                tile.state = Tile.STATE_ACTIVE
                val formatted = FocusSessionPolicy.formatRemainingMmSs(session.remainingSeconds)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (session.isPaused) {
                        getString(R.string.zx_focus_session_paused_short, formatted)
                    } else {
                        formatted
                    }
                }
            } else {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    FocusSessionStorage.ensureLoaded(applicationContext)
                    val mins = FocusSessionStorage.lastConfig.value.durationMinutes
                    tile.subtitle = getString(R.string.zx_widget_duration_m, mins.toLong())
                }
            }
            tile.updateTile()
        }
    }
}
