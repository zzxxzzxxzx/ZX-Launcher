package app.lawnchair.ui.preferences.about

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * Represents the UI state for the "About" screen.
 */
data class AboutUiState(
    val versionName: String = "",
    val commitHash: String = "",
    val topLinks: List<Link> = emptyList(),
)

/**
 * Represents a social or community link.
 */
data class Link(
    @DrawableRes val iconResId: Int,
    @StringRes val labelResId: Int,
    val url: String,
)
