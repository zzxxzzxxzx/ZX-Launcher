package com.zzxxzzxxzx.zxlauncher.tiles

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.routines.RoutineTriggerType
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesManager
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesStorage

@Keep
class SmartRoutineTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val state = SmartRoutinesStorage.ensureLoaded(applicationContext)
        val manualRoutines = state.routines.filter {
            it.enabled && it.triggerType == RoutineTriggerType.MANUAL
        }
        if (manualRoutines.isEmpty()) {
            SmartRoutinesManager.syncAndEvaluate(applicationContext, force = true)
        } else {
            val currentIdx = manualRoutines.indexOfFirst { it.id == state.manualActiveRoutineId }
            when {
                currentIdx < 0 -> SmartRoutinesManager.triggerManualRoutine(applicationContext, manualRoutines.first().id)
                currentIdx + 1 < manualRoutines.size -> SmartRoutinesManager.triggerManualRoutine(
                    applicationContext,
                    manualRoutines[currentIdx + 1].id,
                )
                else -> SmartRoutinesManager.clearManualRoutine(applicationContext)
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = SmartRoutinesStorage.ensureLoaded(applicationContext)
        val activeRoutine = state.routines.firstOrNull { it.id == state.activeRoutineId }
        runCatching {
            tile.label = getString(R.string.qs_tile_smart_routine_label)
            tile.state = if (activeRoutine != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = activeRoutine?.name ?: getString(
                    if (state.masterEnabled) R.string.zx_routines_idle_short else R.string.qs_tile_state_off,
                )
            }
            tile.updateTile()
        }
    }
}
