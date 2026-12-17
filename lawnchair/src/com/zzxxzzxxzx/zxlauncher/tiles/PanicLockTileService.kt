package com.zzxxzzxxzx.zxlauncher.tiles

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.PanicLockManager

@Keep
class PanicLockTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        runCatching {
            val tile = qsTile ?: return
            tile.label = getString(R.string.qs_tile_panic_lock_label)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_panic_lock)
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.qs_tile_panic_lock_subtitle)
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        PanicLockManager.triggerPanicLock(this)
    }
}
