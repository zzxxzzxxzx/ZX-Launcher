package app.lawnchair.deck

import android.content.Context
import android.os.UserHandle
import com.android.launcher3.model.ModelTaskController

class LawndeckManager(@Suppress("UNUSED_PARAMETER") private val context: Context) {

    fun addNewlyInstalledApp(
        @Suppress("UNUSED_PARAMETER") packageName: String,
        @Suppress("UNUSED_PARAMETER") user: UserHandle,
        @Suppress("UNUSED_PARAMETER") taskController: ModelTaskController,
    ) {
        // No-op: Deck layout is removed in ZX Launcher.
    }
}
