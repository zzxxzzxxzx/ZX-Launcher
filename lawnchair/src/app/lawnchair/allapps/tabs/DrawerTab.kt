package app.lawnchair.allapps.tabs

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class DrawerTab(
    val id: String,
    val title: String,
    val packageNames: Set<String> = emptySet(),
)

@Keep
@Serializable
enum class DrawerTabPosition(val id: String) {
    TOP("top"),
    BOTTOM("bottom"),
    ;

    companion object {
        fun fromId(id: String): DrawerTabPosition = entries.firstOrNull { it.id == id } ?: TOP
    }
}
