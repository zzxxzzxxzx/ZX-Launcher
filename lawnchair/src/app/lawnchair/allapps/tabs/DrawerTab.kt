package app.lawnchair.allapps.tabs

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Keep
@Immutable
@Serializable
data class DrawerTab(
    val id: String,
    val title: String,
    val packageNames: Set<String> = emptySet(),
) {
    @Keep
    companion object
}

@Keep
@Serializable
enum class DrawerTabPosition(val id: String) {
    TOP("top"),
    BOTTOM("bottom"),
    ;

    @Keep
    companion object {
        @Keep
        fun fromId(id: String): DrawerTabPosition = entries.firstOrNull { it.id == id } ?: TOP
    }
}
