package app.lawnchair.ui.preferences.navigation

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import app.lawnchair.backup.ui.CreateBackupScreen
import app.lawnchair.backup.ui.restoreBackupGraph
import app.lawnchair.backup.ui.restoreNovaBackupGraph
import app.lawnchair.preferences.BasePreferenceManager
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.about.About
import app.lawnchair.ui.preferences.about.acknowledgements.Acknowledgements
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreferenceModelList
import app.lawnchair.ui.preferences.components.colorpreference.ColorSelection
import app.lawnchair.ui.preferences.components.search.SearchProviderId
import app.lawnchair.ui.preferences.components.search.SearchProviderPreferenceScreen
import app.lawnchair.ui.preferences.destinations.AppDrawerFoldersPreference
import app.lawnchair.ui.preferences.destinations.AppDrawerPreferences
import app.lawnchair.ui.preferences.destinations.AppDrawerTabsPreferences
import app.lawnchair.ui.preferences.destinations.AppLockPreferences
import app.lawnchair.ui.preferences.destinations.BackupAndRestorePreference
import app.lawnchair.ui.preferences.destinations.CustomIconShapePreference
import app.lawnchair.ui.preferences.destinations.DebugMenuPreferences
import app.lawnchair.ui.preferences.destinations.DismissedPredictionAppsPreferences
import app.lawnchair.ui.preferences.destinations.DockPreferences
import app.lawnchair.ui.preferences.destinations.DummyPreference
import app.lawnchair.ui.preferences.destinations.ExperimentalFeaturesPreferences
import app.lawnchair.ui.preferences.destinations.FeatureFlagsPreference
import app.lawnchair.ui.preferences.destinations.FolderPreferences
import app.lawnchair.ui.preferences.destinations.FontSelection
import app.lawnchair.ui.preferences.destinations.GeneralPreferences
import app.lawnchair.ui.preferences.destinations.GesturePreferences
import app.lawnchair.ui.preferences.destinations.HiddenAppsPreferences
import app.lawnchair.ui.preferences.destinations.HomeScreenGridPreferences
import app.lawnchair.ui.preferences.destinations.HomeScreenPreferences
import app.lawnchair.ui.preferences.destinations.IconPickerPreference
import app.lawnchair.ui.preferences.destinations.LauncherPopupPreference
import app.lawnchair.ui.preferences.destinations.PickAppForGesture
import app.lawnchair.ui.preferences.destinations.PredictionsPreferences
import app.lawnchair.ui.preferences.destinations.PreferencesDashboard
import app.lawnchair.ui.preferences.destinations.QuickstepPreferences
import app.lawnchair.ui.preferences.destinations.SearchPreferences
import app.lawnchair.ui.preferences.destinations.SearchProviderPreferences
import app.lawnchair.ui.preferences.destinations.SelectAppsForDrawerFolder
import app.lawnchair.ui.preferences.destinations.SelectAppsForDrawerTab
import app.lawnchair.ui.preferences.destinations.SelectIconPreference
import app.lawnchair.ui.preferences.destinations.ShapePreference
import app.lawnchair.ui.preferences.destinations.SmartspacePreferences
import app.lawnchair.ui.preferences.destinations.icons.AdvancedIconPreferences
import app.lawnchair.ui.preferences.destinations.icons.IconPackPreferences
import app.lawnchair.ui.preferences.destinations.icons.ThemedIconsPreferences
import com.android.launcher3.util.ComponentKey
import com.zzxxzzxxzx.zxlauncher.backup.LayoutProfilesScreen
import com.zzxxzzxxzx.zxlauncher.effects.BackgroundBlurPreferences
import com.zzxxzzxxzx.zxlauncher.effects.PresetModesScreen
import com.zzxxzzxxzx.zxlauncher.effects.ZxEffectsPreferences
import com.zzxxzzxxzx.zxlauncher.media_notify.MediaNotifySettingsScreen
import com.zzxxzzxxzx.zxlauncher.media_notify.NotificationVaultScreen
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceSettingsScreen
import com.zzxxzzxxzx.zxlauncher.privacy.PermissionAuditScreen
import com.zzxxzzxxzx.zxlauncher.privacy.PrivacySecurityPreferences
import com.zzxxzzxxzx.zxlauncher.privacy.ProtectedAppsScreen
import com.zzxxzzxxzx.zxlauncher.privacy.SecurityLogScreen
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesScreen
import com.zzxxzzxxzx.zxlauncher.settings.SettingsSearchScreen
import com.zzxxzzxxzx.zxlauncher.sidebar.EdgeSidebarSettingsScreen
import com.zzxxzzxxzx.zxlauncher.tiles.QuickTilesSettingsScreen
import com.zzxxzzxxzx.zxlauncher.tools.ZxToolsPreferences
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingPreferences
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.WeeklyUsageReportScreen
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import com.zzxxzzxxzx.zxlauncher.widgets.ui.ZxWidgetsSettingsScreen

inline fun <reified T> getDeepLink(route: T) where T : PreferenceRoute, T : PreferenceDeepLink = listOf(navDeepLink<T>(basePath = route.deepLink))

@Composable
fun PreferenceNavigation(
    navController: NavHostController,
    startDestination: PreferenceRoute,
    intent: Intent? = null,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val rawDurationScale = rememberAnimatorDurationScale()
    val durationScale = if (expressiveEnabled) rawDurationScale else 0f

    LaunchedEffect(intent) {
        intent?.let { navController.handleDeepLink(it) }
    }

    // TODO: navigate to nav3: https://developer.android.com/guide/navigation/navigation-3
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { ZXMotionSpecs.sharedAxisXEnter(forward = !isRtl, durationScale = durationScale) },
        exitTransition = { ZXMotionSpecs.sharedAxisXExit(forward = !isRtl, durationScale = durationScale) },
        popEnterTransition = { ZXMotionSpecs.sharedAxisXEnter(forward = isRtl, durationScale = durationScale) },
        popExitTransition = { ZXMotionSpecs.sharedAxisXExit(forward = isRtl, durationScale = durationScale) },
        predictivePopEnterTransition = { ZXMotionSpecs.sharedAxisXEnter(forward = isRtl, durationScale = durationScale) },
        predictivePopExitTransition = { ZXMotionSpecs.sharedAxisXExit(forward = isRtl, durationScale = durationScale) },
    ) {
        composable<Root>(
            deepLinks = listOf(
                navDeepLink { uriPattern = "zxlauncher://settings" },
                navDeepLink { uriPattern = "zxlauncher://settings/" },
            ),
        ) {
            val isExpandedScreen = LocalIsExpandedScreen.current

            PreferencesDashboard(
                currentRoute = Root,
                onNavigate = {
                    navController.navigate(it)
                },
            )

            LaunchedEffect(isExpandedScreen) {
                if (isExpandedScreen) {
                    navController.navigate(General) {
                        launchSingleTop = true
                        popUpTo(navController.graph.id)
                    }
                }
            }
        }
        composable<Dummy> {
            DummyPreference()
        }
        composable<SettingsSearch>(
            deepLinks = getDeepLink(SettingsSearch),
        ) {
            SettingsSearchScreen()
        }

        composable<General>(
            deepLinks = getDeepLink(General),
        ) { GeneralPreferences() }
        composable<GeneralFontSelection> { backStackEntry ->
            val route: GeneralFontSelection = backStackEntry.toRoute()
            val pref = preferenceManager().prefsMap[route.prefKey]
                as? BasePreferenceManager.FontPref ?: return@composable
            FontSelection(pref)
        }
        composable<GeneralIconPack>(
            deepLinks = getDeepLink(GeneralIconPack),
        ) { IconPackPreferences() }
        composable<GeneralThemedIcons>(
            deepLinks = getDeepLink(GeneralThemedIcons),
        ) { ThemedIconsPreferences() }
        composable<GeneralAdvancedIcons>(
            deepLinks = getDeepLink(GeneralAdvancedIcons),
        ) { AdvancedIconPreferences() }
        composable<GeneralIconShape> { backStackEntry ->
            val route: GeneralIconShape = backStackEntry.toRoute()
            ShapePreference(currentTab = route.selectedId)
        }
        composable<GeneralCustomIconShapeCreator>(
            deepLinks = getDeepLink(GeneralCustomIconShapeCreator()),
        ) { backStackEntry ->
            val route: GeneralCustomIconShapeCreator = backStackEntry.toRoute()
            CustomIconShapePreference(currentTab = route.selectedId)
        }

        composable<HomeScreen>(
            deepLinks = getDeepLink(HomeScreen),
        ) { HomeScreenPreferences() }
        composable<HomeScreenGrid>(
            deepLinks = getDeepLink(HomeScreenGrid),
        ) { HomeScreenGridPreferences() }
        composable<HomeScreenPopupEditor>(
            deepLinks = getDeepLink(HomeScreenPopupEditor),
        ) { LauncherPopupPreference() }

        composable<Dock>(
            deepLinks = getDeepLink(Dock),
        ) { DockPreferences() }
        composable<DockSearchProvider>(
            deepLinks = getDeepLink(DockSearchProvider),
        ) { SearchProviderPreferences() }

        composable<Smartspace>(
            deepLinks = getDeepLink(Smartspace),
        ) { SmartspacePreferences(fromWidget = false) }
        composable<SmartspaceWidget> { SmartspacePreferences(fromWidget = true) }

        composable<Widgets>(
            deepLinks = getDeepLink(Widgets),
        ) { ZxWidgetsSettingsScreen() }

        composable<PrivacySecurity>(
            deepLinks = getDeepLink(PrivacySecurity),
        ) { PrivacySecurityPreferences() }

        composable<ZxTools>(
            deepLinks = getDeepLink(ZxTools),
        ) { ZxToolsPreferences() }

        composable<AppWellbeing>(
            deepLinks = getDeepLink(AppWellbeing),
        ) { AppWellbeingPreferences() }

        composable<WeeklyUsageReport>(
            deepLinks = getDeepLink(WeeklyUsageReport),
        ) { WeeklyUsageReportScreen() }

        composable<QuickSettingsTiles>(
            deepLinks = getDeepLink(QuickSettingsTiles),
        ) { QuickTilesSettingsScreen() }

        composable<ZxEffects>(
            deepLinks = getDeepLink(ZxEffects),
        ) { ZxEffectsPreferences(showEdgeGlow = true, showShakeAction = false) }

        composable<BackgroundBlur>(
            deepLinks = getDeepLink(BackgroundBlur),
        ) { BackgroundBlurPreferences() }

        composable<PresetModes>(
            deepLinks = getDeepLink(PresetModes),
        ) { PresetModesScreen() }

        composable<SmartRoutines>(
            deepLinks = getDeepLink(SmartRoutines),
        ) { SmartRoutinesScreen() }

        composable<ShakeActionSettings>(
            deepLinks = getDeepLink(ShakeActionSettings),
        ) { ZxEffectsPreferences(showEdgeGlow = false, showShakeAction = true) }

        composable<AppDrawer>(
            deepLinks = getDeepLink(AppDrawer),
        ) { AppDrawerPreferences() }
        composable<AppDrawerHiddenApps>(
            deepLinks = getDeepLink(AppDrawerHiddenApps),
        ) { HiddenAppsPreferences() }
        composable<AppLock>(
            deepLinks = getDeepLink(AppLock),
        ) { AppLockPreferences() }
        composable<AppDrawerAppListToFolder> { backStackEntry ->
            val route: AppDrawerAppListToFolder = backStackEntry.toRoute()
            SelectAppsForDrawerFolder(route.id)
        }
        composable<AppDrawerFolder>(
            deepLinks = getDeepLink(AppDrawerFolder),
        ) { AppDrawerFoldersPreference() }
        composable<AppDrawerTabs>(
            deepLinks = getDeepLink(AppDrawerTabs),
        ) { AppDrawerTabsPreferences() }
        composable<AppDrawerTabApps> { backStackEntry ->
            val route: AppDrawerTabApps = backStackEntry.toRoute()
            SelectAppsForDrawerTab(route.tabId)
        }

        composable<Search>(
            deepLinks = getDeepLink(Search()),
        ) { backStackEntry ->
            val route: Search = backStackEntry.toRoute()
            SearchPreferences(currentTab = route.selectedId)
        }
        composable<SearchProviderPreference>(
            deepLinks = getDeepLink(SearchProviderPreference(SearchProviderId.entries.first())),
        ) { backStackEntry ->
            val route: SearchProviderPreference = backStackEntry.toRoute()
            SearchProviderPreferenceScreen(route.id)
        }

        composable<Folders>(
            deepLinks = getDeepLink(Folders),
        ) { FolderPreferences() }

        composable<Gestures>(
            deepLinks = getDeepLink(Gestures),
        ) { GesturePreferences() }
        composable<GesturesPickApp> { PickAppForGesture() }
        composable<IconSwipeActions>(
            deepLinks = getDeepLink(IconSwipeActions),
        ) { com.zzxxzzxxzx.zxlauncher.workspace.IconSwipeActionsScreen() }

        composable<Quickstep>(
            deepLinks = getDeepLink(Quickstep),
        ) { QuickstepPreferences() }
        composable<BackupAndRestore>(
            deepLinks = getDeepLink(BackupAndRestore),
        ) { BackupAndRestorePreference() }

        composable<About>(
            deepLinks = getDeepLink(About),
        ) { About() }
        composable<AboutLicenses>(
            deepLinks = getDeepLink(AboutLicenses),
        ) { Acknowledgements() }

        composable<DebugMenu> { DebugMenuPreferences() }
        composable<FeatureFlags> { FeatureFlagsPreference() }

        composable<SelectIcon> { backStackEntry ->
            val args: SelectIcon = backStackEntry.toRoute()
            val componentKey = args.componentKey
            val key = ComponentKey.fromString(componentKey) ?: return@composable
            SelectIconPreference(key)
        }
        composable<IconPicker> { backStackEntry ->
            val args: IconPicker = backStackEntry.toRoute()
            IconPickerPreference(packageName = args.packageName)
        }

        composable<ExperimentalFeatures>(
            deepLinks = getDeepLink(ExperimentalFeatures),
        ) { ExperimentalFeaturesPreferences() }
        composable<Predictions>(
            deepLinks = getDeepLink(Predictions),
        ) { PredictionsPreferences() }
        composable<DismissedPredictionApps> { DismissedPredictionAppsPreferences() }
        composable<ColorSelection> { backStackEntry ->
            val screen: ColorSelection = backStackEntry.toRoute()
            val modelList = ColorPreferenceModelList.INSTANCE.get(LocalContext.current)
            val model = modelList[screen.prefKey]
            ColorSelection(
                label = stringResource(id = model.labelRes),
                preference = model.prefObject,
                dynamicEntries = model.dynamicEntries,
            )
        }

        composable<CreateBackup>(
            deepLinks = getDeepLink(CreateBackup),
        ) { CreateBackupScreen(viewModel()) }

        composable<LayoutProfiles>(
            deepLinks = getDeepLink(LayoutProfiles),
        ) { LayoutProfilesScreen() }

        composable<MediaNotifySettings>(
            deepLinks = getDeepLink(MediaNotifySettings),
        ) { MediaNotifySettingsScreen() }

        composable<NotificationVault>(
            deepLinks = getDeepLink(NotificationVault),
        ) { NotificationVaultScreen() }

        composable<EdgeSidebarSettings>(
            deepLinks = getDeepLink(EdgeSidebarSettings),
        ) { EdgeSidebarSettingsScreen() }

        composable<HiddenSpaceSettings>(
            deepLinks = getDeepLink(HiddenSpaceSettings),
        ) { HiddenSpaceSettingsScreen() }

        composable<ProtectedApps>(
            deepLinks = getDeepLink(ProtectedApps),
        ) { ProtectedAppsScreen() }

        composable<PermissionAudit>(
            deepLinks = getDeepLink(PermissionAudit),
        ) { PermissionAuditScreen() }

        composable<SecurityLog>(
            deepLinks = getDeepLink(SecurityLog),
        ) { SecurityLogScreen() }

        restoreBackupGraph()
        restoreNovaBackupGraph()
    }
}
