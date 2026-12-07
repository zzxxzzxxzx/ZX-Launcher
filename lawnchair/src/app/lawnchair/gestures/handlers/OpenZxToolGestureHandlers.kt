package app.lawnchair.gestures.handlers

import android.content.Context
import app.lawnchair.LawnchairLauncher
import com.zzxxzzxxzx.zxlauncher.assistant.CircleToSearchLauncher
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity

class OpenSmartVaultGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        SmartVaultActivity.launch(launcher)
    }
}

class OpenRamBoosterGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        RamBoosterActivity.launch(launcher)
    }
}

class OpenCircleToSearchGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        CircleToSearchLauncher.launch(launcher)
    }
}
