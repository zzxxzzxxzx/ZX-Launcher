package app.lawnchair.deck

import android.content.Context
import android.os.UserHandle
import com.android.launcher3.model.BgDataModel
import com.android.launcher3.model.ModelWriter

/**
 * Compile-time stub retained solely for upstream AOSP Launcher3 references in `src/`.
 * Home Screen Layout Deck (Beta) has been removed from ZX Launcher.
 */
class LawndeckManager(@Suppress("UNUSED_PARAMETER") private val context: Context) {

    fun addNewlyInstalledApp(
        @Suppress("UNUSED_PARAMETER") packageName: String,
        @Suppress("UNUSED_PARAMETER") user: UserHandle,
        @Suppress("UNUSED_PARAMETER") modelWriter: ModelWriter,
        @Suppress("UNUSED_PARAMETER") dataModel: BgDataModel,
    ) {
        // No-op: Deck layout is removed.
    }
}
