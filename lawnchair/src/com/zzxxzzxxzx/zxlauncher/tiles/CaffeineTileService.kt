package com.zzxxzzxxzx.zxlauncher.tiles

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import com.android.launcher3.R
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@Keep
class CaffeineTileService : TileService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private var tileScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        tileScope?.cancel()
        tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + exceptionHandler)
        updateTileUi(CaffeineService.state.value)
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onDestroy() {
        tileScope?.cancel()
        tileScope = null
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        val scope = tileScope ?: CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate + exceptionHandler,
        ).also {
            tileScope = it
        }
        scope.launch {
            val config = QuickTilesDataStore.getConfig(this@CaffeineTileService)
            val current = CaffeineService.state.value
            val currentDuration = if (current.isActive) current.selectedDurationMinutes else null
            val nextDuration = QuickTilesDataStore.nextDuration(
                currentDurationMinutes = currentDuration,
                configuredDurations = config.selectedDurationsMinutes,
            )

            if (nextDuration == null) {
                CaffeineService.stop(this@CaffeineTileService)
                updateTileUi(CaffeineState(isActive = false))
            } else {
                val initialRemaining = if (nextDuration == QuickTilesDataStore.DURATION_INFINITE) {
                    0L
                } else {
                    nextDuration * 60L
                }
                CaffeineService.start(
                    context = this@CaffeineTileService,
                    durationMinutes = nextDuration,
                    autoOffOnScreenOff = config.autoOffOnScreenOff,
                )
                updateTileUi(
                    CaffeineState(
                        isActive = true,
                        selectedDurationMinutes = nextDuration,
                        remainingSeconds = initialRemaining,
                    ),
                )
            }
        }
    }

    private fun updateTileUi(state: CaffeineState) {
        runCatching {
            val tile = qsTile ?: return
            tile.label = getString(R.string.qs_tile_caffeine_label)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_caffeine)
            tile.state = if (state.isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (state.isActive && state.selectedDurationMinutes != null) {
                    QuickTilesDataStore.formatRemainingSubtitle(
                        context = this,
                        durationMinutes = state.selectedDurationMinutes,
                        remainingSeconds = state.remainingSeconds,
                    )
                } else {
                    getString(R.string.qs_tile_state_off)
                }
            }
            tile.updateTile()
        }
    }
}
