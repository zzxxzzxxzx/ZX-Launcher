package app.lawnchair.ui.preferences.navigation

import app.lawnchair.ui.preferences.components.search.SearchProviderId
import app.lawnchair.ui.preferences.destinations.SearchRoute
import app.lawnchair.ui.preferences.destinations.ShapeRoute
import androidx.annotation.Keep
import kotlinx.serialization.Serializable

private const val URI = "zxlauncher://settings"

/**
 * Represents a route in the Lawnchair preferences navigation graph.
 *
 * This sealed interface is the base for all navigation destinations within the preferences.
 * Each implementing object or data class defines a specific screen or action.
 *
 * The `@Serializable` annotation indicates that this interface and its implementations
 * can be serialized, which is useful for state saving and deep linking.
 */
@Keep
@Serializable
sealed interface PreferenceRoute

/**
 * determines whether this is one of the root routes shown in the preference dashboard
 */
@Keep
@Serializable
sealed interface PreferenceRootRoute : PreferenceRoute

@Keep
@Serializable
sealed interface PreferenceDeepLink {
    val deepLink: String
}

// Misc routes

@Keep
@Serializable
data object Root : PreferenceRootRoute

@Keep
@Serializable
data object SettingsSearch : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/settings-search"
}

@Keep
@Serializable
data object Dummy : PreferenceRootRoute

// Top-level destinations
@Keep
@Serializable
data object General : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/general"
}

@Keep
@Serializable
data object HomeScreen : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/home-screen"
}

@Keep
@Serializable
data object Dock : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/dock"
}

@Keep
@Serializable
data object AppDrawer : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/app-drawer"
}

// technically the search screen, selectedId selects the default tab inside this
@Keep
@Serializable
data class Search(val selectedId: SearchRoute = SearchRoute.DOCK_SEARCH) :
    PreferenceRootRoute,
    PreferenceDeepLink {
    override val deepLink = "$URI/search"
}

@Keep
@Serializable
data object Folders : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/folders"
}

@Keep
@Serializable
data object Quickstep : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/quickstep"
}

@Keep
@Serializable
data object BackupAndRestore : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/backup-restore"
}

@Keep
@Serializable
data object Gestures : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/gestures"
}

@Keep
@Serializable
data object IconSwipeActions : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/icon-swipe-actions"
}

@Keep
@Serializable
data object Smartspace : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/smartspace"
}

@Keep
@Serializable
data object Widgets : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/widgets"
}

@Keep
@Serializable
data object PrivacySecurity : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/privacy-security"
}

@Keep
@Serializable
data object ZxTools : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/zx-tools"
}

@Keep
@Serializable
data object AppWellbeing : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/app-wellbeing"
}

@Keep
@Serializable
data object WeeklyUsageReport : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/weekly-usage-report"
}

@Keep
@Serializable
data object ZxEffects : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/zx-effects"
}

@Keep
@Serializable
data object BackgroundBlur : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/background-blur"
}

@Keep
@Serializable
data object PresetModes : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/preset-modes"
}

@Keep
@Serializable
data object SmartRoutines : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/smart-routines"
}

@Keep
@Serializable
data object ShakeActionSettings : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/shake-action"
}

@Keep
@Serializable
data object MediaNotifySettings : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/media-notify"
}

@Keep
@Serializable
data object NotificationVault : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/notification-vault"
}

@Keep
@Serializable
data object EdgeSidebarSettings : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/edge-sidebar"
}

@Keep
@Serializable
data object QuickSettingsTiles : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/quick-settings-tiles"
}

@Keep
@Serializable
data object HiddenSpaceSettings : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/hidden-space"
}

@Keep
@Serializable
data object ProtectedApps : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/protected-apps"
}

@Keep
@Serializable
data object PermissionAudit : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/permission-audit"
}

@Keep
@Serializable
data object SecurityLog : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/security-log"
}

@Keep
@Serializable
data object About : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/about"
}

@Keep
@Serializable
data object ExperimentalFeatures : PreferenceRootRoute, PreferenceDeepLink {
    override val deepLink = "$URI/experimental-features"
}

@Keep
@Serializable
data object Predictions : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/predictions"
}

@Keep
@Serializable
data object DismissedPredictionApps : PreferenceRoute

@Keep
@Serializable
data object DebugMenu : PreferenceRootRoute

@Keep
@Serializable
data object FeatureFlags : PreferenceRoute

// General section routes
@Keep
@Serializable
data class GeneralFontSelection(val prefKey: String) : PreferenceRoute

@Keep
@Serializable
data object GeneralIconPack : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/general-iconpack"
}

@Keep
@Serializable
data object GeneralThemedIcons : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/general-themedicons"
}

@Keep
@Serializable
data object GeneralAdvancedIcons : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/general-advanced-icons"
}

@Keep
@Serializable
data class GeneralIconShape(val selectedId: ShapeRoute = ShapeRoute.APP_SHAPE) : PreferenceRoute

@Keep
@Serializable
data class GeneralCustomIconShapeCreator(val selectedId: ShapeRoute = ShapeRoute.APP_SHAPE) :
    PreferenceRoute,
    PreferenceDeepLink {
    override val deepLink = "$URI/general-icon-shape-creator"
}

// Home Screen section routes
@Keep
@Serializable
data object HomeScreenGrid : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/home-screen-grid"
}

@Keep
@Serializable
data object HomeScreenPopupEditor : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/home-screen-popup-editor"
}

// Dock section routes
@Keep
@Serializable
data object DockSearchProvider : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/dock-search-provider"
}

// App Drawer section routes
@Keep
@Serializable
data object AppDrawerHiddenApps : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/app-drawer-hidden-apps"
}

@Keep
@Serializable
data object AppLock : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/app-lock"
}

@Keep
@Serializable
data object AppDrawerFolder : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/app-drawer-folder"
}

@Keep
@Serializable
data class AppDrawerAppListToFolder(val id: Int) : PreferenceRoute

@Keep
@Serializable
data object AppDrawerTabs : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/app-drawer-tabs"
}

@Keep
@Serializable
data class AppDrawerTabApps(val tabId: String) : PreferenceRoute

// Search section routes
@Keep
@Serializable
data class SearchProviderPreference(val id: SearchProviderId) :
    PreferenceRoute,
    PreferenceDeepLink {
    override val deepLink = "$URI/search-provider"
}

// Smartspace section routes
@Keep
@Serializable
data object SmartspaceWidget : PreferenceRoute

// Gestures section routes
@Keep
@Serializable
data object GesturesPickApp : PreferenceRoute

// About section routes
@Keep
@Serializable
data object AboutLicenses : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/about-licenses"
}

// Data/Action oriented routes (might be used across sections or are specific actions)
// These are intentionally not prefixed as per your instruction,
// as they might be used across different sections or are standalone actions.
@Keep
@Serializable
data class SelectIcon(
    // assuming componentKey is a ComponentKey.toString()
    val componentKey: String,
) : PreferenceRoute

// default to empty
@Keep
@Serializable
data class IconPicker(val packageName: String = "") : PreferenceRoute

@Keep
@Serializable
data class ColorSelection(val prefKey: String) : PreferenceRoute

@Keep
@Serializable
data object CreateBackup : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/create-backup"
}

@Keep
@Serializable
data object LayoutProfiles : PreferenceRoute, PreferenceDeepLink {
    override val deepLink = "$URI/layout-profiles"
}

@Keep
@Serializable
data class RestoreBackup(val base64Uri: String) : PreferenceRoute

@Keep
@Serializable
data class RestoreNovaBackup(val base64Uri: String) : PreferenceRoute
