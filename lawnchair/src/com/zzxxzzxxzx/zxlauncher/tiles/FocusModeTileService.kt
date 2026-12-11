package com.zzxxzzxxzx.zxlauncher.tiles

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage

@Keep
class FocusModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val enabled = AppWellbeingStorage.ensureLoaded(this).focusModeEnabled
        updateTileUi(enabled)
    }

    override fun onClick() {
        super.onClick()
        val current = AppWellbeingStorage.ensureLoaded(this)
        val nextEnabled = !current.focusModeEnabled
        AppWellbeingStorage.setFocusModeEnabled(this, nextEnabled)
        updateTileUi(nextEnabled)
    }

    private fun updateTileUi(enabled: Boolean) {
        runCatching {
            val tile = qsTile ?: return
            tile.label = getString(R.string.qs_tile_focus_mode_label)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_focus_mode)
            tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(
                    if (enabled) R.string.qs_tile_state_on else R.string.qs_tile_state_off,
                )
            }
            tile.updateTile()
        }
    }

    companion object {
        fun requestTileRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, FocusModeTileService::class.java),
                )
            }
        }
    }
}
