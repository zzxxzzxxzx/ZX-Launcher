package com.zzxxzzxxzx.zxlauncher.settings

import android.content.Context
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.About
import app.lawnchair.ui.preferences.navigation.AboutLicenses
import app.lawnchair.ui.preferences.navigation.AppDrawer
import app.lawnchair.ui.preferences.navigation.AppDrawerFolder
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
import app.lawnchair.ui.preferences.navigation.AppDrawerTabs
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.AppWellbeing
import app.lawnchair.ui.preferences.navigation.BackgroundBlur
import app.lawnchair.ui.preferences.navigation.BackupAndRestore
import app.lawnchair.ui.preferences.navigation.CreateBackup
import app.lawnchair.ui.preferences.navigation.PresetModes
import app.lawnchair.ui.preferences.navigation.SecurityLog
import app.lawnchair.ui.preferences.navigation.Dock
import app.lawnchair.ui.preferences.navigation.DockSearchProvider
import app.lawnchair.ui.preferences.navigation.EdgeSidebarSettings
import app.lawnchair.ui.preferences.navigation.ExperimentalFeatures
import app.lawnchair.ui.preferences.navigation.Folders
import app.lawnchair.ui.preferences.navigation.General
import app.lawnchair.ui.preferences.navigation.GeneralAdvancedIcons
import app.lawnchair.ui.preferences.navigation.GeneralIconPack
import app.lawnchair.ui.preferences.navigation.GeneralIconShape
import app.lawnchair.ui.preferences.navigation.GeneralThemedIcons
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.HiddenSpaceSettings
import app.lawnchair.ui.preferences.navigation.HomeScreen
import app.lawnchair.ui.preferences.navigation.HomeScreenGrid
import app.lawnchair.ui.preferences.navigation.HomeScreenPopupEditor
import app.lawnchair.ui.preferences.navigation.IconSwipeActions
import app.lawnchair.ui.preferences.navigation.LayoutProfiles
import app.lawnchair.ui.preferences.navigation.MediaNotifySettings
import app.lawnchair.ui.preferences.navigation.NotificationVault
import app.lawnchair.ui.preferences.navigation.PermissionAudit
import app.lawnchair.ui.preferences.navigation.Predictions
import app.lawnchair.ui.preferences.navigation.PreferenceRoute
import app.lawnchair.ui.preferences.navigation.PrivacySecurity
import app.lawnchair.ui.preferences.navigation.ProtectedApps
import app.lawnchair.ui.preferences.navigation.QuickSettingsTiles
import app.lawnchair.ui.preferences.navigation.Quickstep
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.preferences.navigation.ShakeActionSettings
import app.lawnchair.ui.preferences.navigation.SmartRoutines
import app.lawnchair.ui.preferences.navigation.Smartspace
import app.lawnchair.ui.preferences.navigation.WeeklyUsageReport
import app.lawnchair.ui.preferences.navigation.Widgets
import app.lawnchair.ui.preferences.navigation.ZxEffects
import app.lawnchair.ui.preferences.navigation.ZxTools
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.effects.PresetRecipeImportActivity
import com.zzxxzzxxzx.zxlauncher.onboarding.ZxOnboardingActivity
import com.zzxxzzxxzx.zxlauncher.palette.QuickCommandPaletteActivity
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionActivity
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3BadgePill
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3CapsuleSearchBar
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsMaxWidth
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

@Keep
private data class SettingsSearchEntry(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val categoryRes: Int,
    val keywords: String,
    val route: PreferenceRoute? = null,
    val customAction: ((Context) -> Unit)? = null,
)

private val SETTINGS_SEARCH_ENTRIES: List<SettingsSearchEntry> = listOf(
    // 1. Home Screen
    SettingsSearchEntry(
        id = "home_screen",
        titleRes = R.string.home_screen_label,
        subtitleRes = R.string.home_screen_description,
        categoryRes = R.string.home_screen_label,
        keywords = "home screen desktop layout lock auto pack auto group folder หน้าจอหลัก ล็อกผังหน้าจอ จัดเรียงไอคอน จัดกลุ่ม โฟลเดอร์",
        route = HomeScreen,
    ),
    SettingsSearchEntry(
        id = "home_grid",
        titleRes = R.string.home_screen_grid,
        subtitleRes = R.string.home_screen_label,
        categoryRes = R.string.home_screen_label,
        keywords = "grid columns rows icon size layout กริด คอลัมน์ แถว ขนาดไอคอน",
        route = HomeScreenGrid,
    ),
    SettingsSearchEntry(
        id = "home_popup",
        titleRes = R.string.edit_menu_items,
        subtitleRes = R.string.home_screen_label,
        categoryRes = R.string.home_screen_label,
        keywords = "popup menu long press shortcuts เมนู ป๊อปอัพ กดค้าง ทางลัด",
        route = HomeScreenPopupEditor,
    ),
    SettingsSearchEntry(
        id = "dock",
        titleRes = R.string.dock_label,
        subtitleRes = R.string.dock_description,
        categoryRes = R.string.home_screen_label,
        keywords = "dock hotseat bottom bar search bar แถบ dock ด้านล่าง ช่องค้นหา",
        route = Dock,
    ),
    SettingsSearchEntry(
        id = "dock_search_provider",
        titleRes = R.string.search_provider,
        subtitleRes = R.string.dock_label,
        categoryRes = R.string.dock_label,
        keywords = "dock search provider google duckduckgo brave bing ecosia แถบค้นหา ผู้ให้บริการค้นหา",
        route = DockSearchProvider,
    ),
    SettingsSearchEntry(
        id = "quickstep",
        titleRes = R.string.quickstep_label,
        subtitleRes = R.string.quickstep_description,
        categoryRes = R.string.home_screen_label,
        keywords = "quickstep recents overview multitasking task switcher แอปล่าสุด สลับแอป มัลติทาสก์",
        route = Quickstep,
    ),
    SettingsSearchEntry(
        id = "folders",
        titleRes = R.string.folders_label,
        subtitleRes = R.string.folders_description,
        categoryRes = R.string.home_screen_label,
        keywords = "folders โฟลเดอร์",
        route = Folders,
    ),
    SettingsSearchEntry(
        id = "smartspace",
        titleRes = R.string.smartspace_widget,
        subtitleRes = R.string.smartspace_widget_description,
        categoryRes = R.string.home_screen_label,
        keywords = "smartspace at a glance weather date clock calendar สภาพอากาศ วันที่ เวลา",
        route = Smartspace,
    ),
    SettingsSearchEntry(
        id = "widgets",
        titleRes = R.string.zx_widgets_settings_title,
        subtitleRes = R.string.zx_widgets_settings_description,
        categoryRes = R.string.home_screen_label,
        keywords = "widgets native clock analog vertical battery gauge calendar quick note toggles search pill system monitor minimal glance screen time focus habit countdown now playing music media refresh interval opacity วิดเจ็ต นาฬิกา แบตเตอรี่ ปฏิทิน โน้ต โปร่งใส ความถี่อัปเดต เวลาหน้าจอ นับถอยหลัง นิสัย เพลง",
        route = Widgets,
    ),

    // 2. App Drawer
    SettingsSearchEntry(
        id = "app_drawer",
        titleRes = R.string.app_drawer_label,
        subtitleRes = R.string.app_drawer_description,
        categoryRes = R.string.app_drawer_label,
        keywords = "app drawer scroll bar fast scroller search bar opacity columns หน้ารวมแอป แถบเลื่อน ช่องค้นหา คอลัมน์",
        route = AppDrawer,
    ),
    SettingsSearchEntry(
        id = "app_drawer_tabs",
        titleRes = R.string.app_drawer_tabs_label,
        subtitleRes = R.string.app_drawer_tabs_description,
        categoryRes = R.string.app_drawer_label,
        keywords = "custom tabs category auto categorize reorder top bottom new app uncategorized uninstall cleanup แท็บ หมวดหมู่ จัดหมวดหมู่อัตโนมัติ เรียงลำดับแท็บ แอปใหม่ ยังไม่จัดหมวดหมู่ ล้างแอปที่ถูกลบ",
        route = AppDrawerTabs,
    ),
    SettingsSearchEntry(
        id = "app_drawer_new_app_handling",
        titleRes = R.string.app_drawer_tabs_new_app_handling_title,
        subtitleRes = R.string.app_drawer_tabs_new_app_handling_desc,
        categoryRes = R.string.app_drawer_label,
        keywords = "new app handling auto assign uncategorized queue custom tabs install uninstall cleanup จัดการแอปที่ติดตั้งใหม่ จัดเข้าแท็บอัตโนมัติ รวมไว้รอจัดเอง แอปใหม่ ยังไม่จัดหมวดหมู่ แท็บหมวดหมู่",
        route = AppDrawerTabs,
    ),
    SettingsSearchEntry(
        id = "app_drawer_folders",
        titleRes = R.string.app_drawer_folder,
        subtitleRes = R.string.app_drawer_label,
        categoryRes = R.string.app_drawer_label,
        keywords = "app drawer folder group โฟลเดอร์หน้ารวมแอป",
        route = AppDrawerFolder,
    ),
    SettingsSearchEntry(
        id = "search",
        titleRes = R.string.search_bar_label,
        subtitleRes = R.string.drawer_search_description,
        categoryRes = R.string.app_drawer_label,
        keywords = "search bar web suggestions fuzzy history providers ช่องค้นหา คำแนะนำ ประวัติการค้นหา",
        route = Search(),
    ),
    SettingsSearchEntry(
        id = "predictions",
        titleRes = R.string.suggestion_pref_screen_title,
        subtitleRes = R.string.app_drawer_label,
        categoryRes = R.string.app_drawer_label,
        keywords = "suggestions predictions recommended apps แอปแนะนำ การคาดเดา",
        route = Predictions,
    ),

    // 3. Appearance & Effects
    SettingsSearchEntry(
        id = "general",
        titleRes = R.string.general_label,
        subtitleRes = R.string.general_description,
        categoryRes = R.string.general_label,
        keywords = "appearance theme dark mode material you dynamic color font icon รูปลักษณ์ ธีม โหมดมืด สี ฟอนต์ ไอคอน",
        route = General,
    ),
    SettingsSearchEntry(
        id = "expressive_motion_haptics",
        titleRes = R.string.expressive_motion_haptics_title,
        subtitleRes = R.string.expressive_motion_haptics_description,
        categoryRes = R.string.general_label,
        keywords = "expressive motion haptics vibration spring animation feedback material 3 การสั่น แอนิเมชัน สปริง ตอบสนอง ไดนามิก",
        route = General,
    ),
    SettingsSearchEntry(
        id = "edge_glow",
        titleRes = R.string.zx_edge_glow_section,
        subtitleRes = R.string.zx_edge_glow_summary,
        categoryRes = R.string.general_label,
        keywords = "edge glow lighting neon border ambient bloom aurora sweep ripple pulse gradient color แสงขอบจอ เอฟเฟกต์ ขอบจอ สี ไล่เฉด",
        route = ZxEffects,
    ),
    SettingsSearchEntry(
        id = "background_blur",
        titleRes = R.string.background_blur_title,
        subtitleRes = R.string.background_blur_enable_desc,
        categoryRes = R.string.general_label,
        keywords = "background blur depth intensity slider app drawer slide up transition frosted glass เบลอพื้นหลัง ความเบลอ ระดับความเบลอ ปัดขึ้น หน้ารวมแอป",
        route = BackgroundBlur,
    ),
    SettingsSearchEntry(
        id = "preset_modes",
        titleRes = R.string.zx_presets_title,
        subtitleRes = R.string.zx_presets_description,
        categoryRes = R.string.general_label,
        keywords = "preset mode theme profile minimalist neon ultra battery balanced one tap โปรไฟล์อารมณ์ โหมดสำเร็จรูป มินิมอล ประหยัดแบต",
        route = PresetModes,
    ),
    SettingsSearchEntry(
        id = "smart_routines",
        titleRes = R.string.zx_routines_title,
        subtitleRes = R.string.zx_routines_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "smart routines schedule automation bedtime charging work focus preset กิจวัตร อัตโนมัติ ตั้งเวลา นอน ชาร์จ โฟกัส",
        route = SmartRoutines,
    ),
    SettingsSearchEntry(
        id = "icon_pack",
        titleRes = R.string.icon_pack,
        subtitleRes = R.string.general_label,
        categoryRes = R.string.general_label,
        keywords = "icon pack theme icons ชุดไอคอน ไอคอน",
        route = GeneralIconPack,
    ),
    SettingsSearchEntry(
        id = "themed_icons",
        titleRes = R.string.themed_icon_title,
        subtitleRes = R.string.general_label,
        categoryRes = R.string.general_label,
        keywords = "themed icons monochrome material you ไอคอนตามธีม",
        route = GeneralThemedIcons,
    ),
    SettingsSearchEntry(
        id = "icon_shape",
        titleRes = R.string.icon_shape_label,
        subtitleRes = R.string.general_label,
        categoryRes = R.string.general_label,
        keywords = "icon shape squircle circle rounded รูปทรงไอคอน",
        route = GeneralIconShape(),
    ),
    SettingsSearchEntry(
        id = "advanced_icons",
        titleRes = R.string.advanced_icon_settings_title,
        subtitleRes = R.string.general_label,
        categoryRes = R.string.general_label,
        keywords = "advanced icons adaptive reshape legacy icon size ไอคอนขั้นสูง ปรับทรงไอคอน",
        route = GeneralAdvancedIcons,
    ),

    // 4. Privacy & Security
    SettingsSearchEntry(
        id = "privacy_security",
        titleRes = R.string.privacy_security_label,
        subtitleRes = R.string.privacy_security_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "privacy security protected apps app lock hidden space notification vault ความเป็นส่วนตัว ความปลอดภัย พื้นที่ปกป้องแอป ล็อกแอป ซ่อนแอป แจ้งเตือน",
        route = PrivacySecurity,
    ),
    SettingsSearchEntry(
        id = "protected_apps",
        titleRes = R.string.protected_apps_title,
        subtitleRes = R.string.protected_apps_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "protected apps lock hide archive notifications lineage security พื้นที่ปกป้องแอป ล็อกแอป ซ่อนแอป ซ่อนการแจ้งเตือน ความปลอดภัย",
        route = ProtectedApps,
    ),
    SettingsSearchEntry(
        id = "permission_audit",
        titleRes = R.string.privacy_audit_title,
        subtitleRes = R.string.privacy_audit_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "permission privacy audit location gps camera microphone contacts install unknown apps scan ตรวจสอบสิทธิ์ ความเป็นส่วนตัว ตำแหน่ง กล้อง ไมโครโฟน รายชื่อติดต่อ ติดตั้งแอปภายนอก",
        route = PermissionAudit,
    ),
    SettingsSearchEntry(
        id = "security_log_panic_lock",
        titleRes = R.string.zx_security_log_title,
        subtitleRes = R.string.zx_security_log_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "security log intruder failed pin biometric panic lock emergency ประวัติความปลอดภัย ล็อกด่วน รหัสผิด",
        route = SecurityLog,
    ),
    SettingsSearchEntry(
        id = "app_lock",
        titleRes = R.string.app_lock_label,
        subtitleRes = R.string.app_lock_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "app lock biometric fingerprint face pin timeout security ล็อกแอป สแกนนิ้ว สแกนหน้า รหัสผ่าน ความปลอดภัย",
        route = AppLock,
    ),
    SettingsSearchEntry(
        id = "hidden_space",
        titleRes = R.string.zx_hidden_space_title,
        subtitleRes = R.string.zx_hidden_space_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "hidden space decoy mode secret code pin hide apps พื้นที่ลับ ซ่อนแอป โหมดรหัสหลอก รหัสลับ",
        route = HiddenSpaceSettings,
    ),
    SettingsSearchEntry(
        id = "hidden_apps_legacy",
        titleRes = R.string.hidden_apps_label,
        subtitleRes = R.string.privacy_security_label,
        categoryRes = R.string.privacy_security_label,
        keywords = "hidden apps hide drawer แอปที่ซ่อน พื้นที่ซ่อนแอป",
        route = AppDrawerHiddenApps,
    ),
    SettingsSearchEntry(
        id = "media_notify_settings",
        titleRes = R.string.zx_media_notify_title,
        subtitleRes = R.string.zx_media_notify_description,
        categoryRes = R.string.privacy_security_label,
        keywords = "notification vault quiet mode silence history คลังแจ้งเตือน ประวัติแจ้งเตือน โหมดเงียบ การแจ้งเตือน",
        route = MediaNotifySettings,
    ),
    SettingsSearchEntry(
        id = "notification_vault",
        titleRes = R.string.zx_notif_vault_open_title,
        subtitleRes = R.string.zx_notif_vault_title,
        categoryRes = R.string.privacy_security_label,
        keywords = "open notification vault saved notifications เปิดคลังแจ้งเตือน ประวัติการแจ้งเตือน",
        route = NotificationVault,
    ),

    // 5. Tools & Digital Wellbeing
    SettingsSearchEntry(
        id = "zx_tools",
        titleRes = R.string.zx_tools_label,
        subtitleRes = R.string.zx_tools_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "tools digital wellbeing focus timer booster vault sidebar เครื่องมือ สุขภาพดิจิทัล โฟกัส บูสต์แรม",
        route = ZxTools,
    ),
    SettingsSearchEntry(
        id = "app_wellbeing",
        titleRes = R.string.zx_wellbeing_title,
        subtitleRes = R.string.zx_wellbeing_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "app timer focus mode daily limit digital wellbeing usage stats จำกัดเวลา โหมดโฟกัส สุขภาพดิจิทัล",
        route = AppWellbeing,
    ),
    SettingsSearchEntry(
        id = "weekly_usage",
        titleRes = R.string.zx_usage_insights_title,
        subtitleRes = R.string.zx_usage_insights_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "weekly usage insights report chart screen time unlocks รายงาน สถิติการใช้งาน กราฟ รายสัปดาห์ ปลดล็อก",
        route = WeeklyUsageReport,
    ),
    SettingsSearchEntry(
        id = "smart_battery_saver",
        titleRes = R.string.smart_battery_saver_title,
        subtitleRes = R.string.smart_battery_saver_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "smart battery saver power save low battery 20% edge glow widgets screen on ประหยัดพลังงาน แบตเตอรี่ โหมดประหยัดแบต",
        route = ZxTools,
    ),
    SettingsSearchEntry(
        id = "ram_booster",
        titleRes = R.string.zx_booster_title,
        subtitleRes = R.string.zx_booster_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "ram storage booster memory cache clean speed บูสต์แรม ล้างแรม หน่วยความจำ พื้นที่เก็บข้อมูล",
        customAction = { ctx -> RamBoosterActivity.launch(ctx) },
    ),
    SettingsSearchEntry(
        id = "command_palette",
        titleRes = R.string.zx_palette_title,
        subtitleRes = R.string.zx_palette_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "command palette spotlight calculator math unit converter currency split bill timer alarm search quick actions ค้นหาด่วน เครื่องคิดเลข แปลงหน่วย ค่าเงิน หารบิล ตั้งปลุก จับเวลา คำสั่งลัด",
        customAction = { ctx -> QuickCommandPaletteActivity.launch(ctx) },
    ),
    SettingsSearchEntry(
        id = "mindful_launch",
        titleRes = R.string.zx_mindful_title,
        subtitleRes = R.string.zx_mindful_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "mindful launch breathe pause delay social media digital wellbeing ชะลอเปิดแอป หายใจ พักก่อนเปิดแอป สุขภาพดิจิทัล",
        route = AppWellbeing,
    ),
    SettingsSearchEntry(
        id = "onboarding_wizard",
        titleRes = R.string.zx_onboarding_title,
        subtitleRes = R.string.zx_onboarding_subtitle,
        categoryRes = R.string.zx_tools_label,
        keywords = "setup wizard onboarding first run welcome guide ตั้งค่าเริ่มต้น วิซาร์ด แนะนำใช้งาน",
        customAction = { ctx -> ZxOnboardingActivity.launch(ctx) },
    ),
    SettingsSearchEntry(
        id = "smart_vault",
        titleRes = R.string.zx_vault_title,
        subtitleRes = R.string.zx_vault_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "smart app vault clipboard notes todo links snippets qr code คลิปบอร์ด โน้ต บันทึก ลิงก์ ข้อความใช้บ่อย คิวอาร์โค้ด",
        customAction = { ctx -> SmartVaultActivity.launch(ctx) },
    ),
    SettingsSearchEntry(
        id = "web_app_shortcuts",
        titleRes = R.string.webapp_settings_title,
        subtitleRes = R.string.webapp_settings_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "web app shortcut pin url favicon custom tabs browser เว็บแอป ทางลัด ปักหมุด ลิงก์ เบราว์เซอร์",
        customAction = { ctx ->
            SmartVaultActivity.launch(ctx, initialTab = SmartVaultActivity.TAB_WEB_APPS)
        },
    ),
    SettingsSearchEntry(
        id = "edge_sidebar",
        titleRes = R.string.zx_sidebar_title,
        subtitleRes = R.string.zx_sidebar_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "edge sidebar quick launch pad handle favorites แถบข้างขอบจอ แผงทางลัดด่วน แอปโปรด",
        route = EdgeSidebarSettings,
    ),
    SettingsSearchEntry(
        id = "quick_settings_tiles",
        titleRes = R.string.qs_tiles_settings_title,
        subtitleRes = R.string.qs_tiles_settings_description,
        categoryRes = R.string.zx_tools_label,
        keywords = "quick settings tiles caffeine keep screen awake focus mode smart vault ram booster command palette panic lock ปุ่มลัดแถบแจ้งเตือน เปิดจอค้างไว้ คาเฟอีน โหมดโฟกัส ค้นหาด่วน ล็อกด่วน",
        route = QuickSettingsTiles,
    ),

    // 6. Gestures & Actions
    SettingsSearchEntry(
        id = "gestures",
        titleRes = R.string.gestures_label,
        subtitleRes = R.string.gestures_description,
        categoryRes = R.string.gestures_label,
        keywords = "gestures swipe double tap home button ท่าทาง ปัด แตะสองครั้ง ปุ่มโฮม",
        route = Gestures,
    ),
    SettingsSearchEntry(
        id = "shake_action",
        titleRes = R.string.zx_shake_section,
        subtitleRes = R.string.zx_shake_enable_desc,
        categoryRes = R.string.gestures_label,
        keywords = "shake action sensor flashlight camera lock screen เขย่าเครื่อง ไฟฉาย กล้อง ล็อกหน้าจอ",
        route = ShakeActionSettings,
    ),
    SettingsSearchEntry(
        id = "icon_swipe_actions",
        titleRes = R.string.zx_icon_swipe_actions_title,
        subtitleRes = R.string.zx_icon_swipe_actions_desc,
        categoryRes = R.string.gestures_label,
        keywords = "icon swipe up down per app shortcut gesture ปัดไอคอน ปัดขึ้น ปัดลง ท่าทางแอป",
        route = IconSwipeActions,
    ),
    SettingsSearchEntry(
        id = "focus_session",
        titleRes = R.string.zx_focus_session_title,
        subtitleRes = R.string.zx_focus_session_desc,
        categoryRes = R.string.zx_tools_label,
        keywords = "focus session deep work pomodoro timer streak จับเวลาโฟกัส สมาธิ โพโมโดโร",
        customAction = { ctx -> FocusSessionActivity.launch(ctx) },
    ),
    SettingsSearchEntry(
        id = "notification_digest",
        titleRes = R.string.zx_digest_section_title,
        subtitleRes = R.string.zx_digest_enable_desc,
        categoryRes = R.string.zx_tools_label,
        keywords = "notification digest batch schedule summary สรุปแจ้งเตือน รวบแจ้งเตือน ตั้งเวลา",
        route = MediaNotifySettings,
    ),
    SettingsSearchEntry(
        id = "preset_recipe_import",
        titleRes = R.string.zx_preset_import_title,
        subtitleRes = R.string.zx_preset_import_desc,
        categoryRes = R.string.zx_effects_title,
        keywords = "preset recipe import qr zxp1 zxpreset share นำเข้าพรีเซต คิวอาร์ แชร์ธีม",
        customAction = { ctx -> PresetRecipeImportActivity.launch(ctx) },
    ),

    // 7. Backup & Restore
    SettingsSearchEntry(
        id = "backup_restore",
        titleRes = R.string.backup_and_restore_label,
        subtitleRes = R.string.backup_and_restore_description,
        categoryRes = R.string.backup_and_restore_label,
        keywords = "backup restore export import zxbackup auto backup สำรองข้อมูล กู้คืน นำเข้า ส่งออก อัตโนมัติ",
        route = BackupAndRestore,
    ),
    SettingsSearchEntry(
        id = "create_backup",
        titleRes = R.string.create_backup,
        subtitleRes = R.string.create_backup_description,
        categoryRes = R.string.backup_and_restore_label,
        keywords = "create backup export zxbackup สร้างไฟล์สำรอง ส่งออก",
        route = CreateBackup,
    ),
    SettingsSearchEntry(
        id = "layout_profiles",
        titleRes = R.string.zx_layout_profiles_title,
        subtitleRes = R.string.zx_layout_profiles_subtitle,
        categoryRes = R.string.backup_and_restore_label,
        keywords = "layout profiles switch work weekend minimal โปรไฟล์หน้าจอ สลับผังหน้าจอ",
        route = LayoutProfiles,
    ),

    // 8. About & Updates
    SettingsSearchEntry(
        id = "about",
        titleRes = R.string.about_label,
        subtitleRes = R.string.zx_updater_check_desc,
        categoryRes = R.string.about_label,
        keywords = "about version update github release prerelease changelog licenses เกี่ยวกับ เวอร์ชัน อัปเดต รุ่นทดสอบ",
        route = About,
    ),
    SettingsSearchEntry(
        id = "about_licenses",
        titleRes = R.string.acknowledgements,
        subtitleRes = R.string.about_label,
        categoryRes = R.string.about_label,
        keywords = "licenses open source credits acknowledgements สัญญาอนุญาต โอเพนซอร์ส",
        route = AboutLicenses,
    ),
    SettingsSearchEntry(
        id = "experimental",
        titleRes = R.string.experimental_features_label,
        subtitleRes = R.string.settings,
        categoryRes = R.string.settings,
        keywords = "experimental features labs ฟีเจอร์ทดลอง",
        route = ExperimentalFeatures,
    ),
)

@Composable
fun SettingsSearchScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    var query by rememberSaveable { mutableStateOf("") }

    val configuration = LocalConfiguration.current
    val resolvedItems = remember(context, configuration) {
        SETTINGS_SEARCH_ENTRIES.map { entry ->
            val title = runCatching { context.getString(entry.titleRes) }.getOrDefault("")
            val subtitle = runCatching { context.getString(entry.subtitleRes) }.getOrDefault("")
            val category = runCatching { context.getString(entry.categoryRes) }.getOrDefault("")
            ResolvedSearchItem(
                entry = entry,
                title = title,
                subtitle = subtitle,
                category = category,
                searchableText = "$title $subtitle $category ${entry.keywords}".lowercase(),
            )
        }
    }

    val filteredItems by remember(resolvedItems) {
        derivedStateOf {
            val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) {
                resolvedItems
            } else {
                resolvedItems.filter { item ->
                    tokens.all { token -> item.searchableText.contains(token) }
                }
            }
        }
    }

    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                M3CapsuleSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.settings_search_placeholder),
                    showBackButton = true,
                    onBackClick = { backDispatcher?.onBackPressed() },
                    modifier = Modifier.widthIn(max = M3SettingsMaxWidth),
                )
            }
        },
    ) { innerPadding ->
        val expressiveEnabled = rememberExpressiveMotionEnabled()
        val durationScale = rememberAnimatorDurationScale()
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedContent(
                targetState = filteredItems.isEmpty(),
                transitionSpec = {
                    ZXMotionSpecs.expressiveScaleFadeTransform(
                        enabled = expressiveEnabled,
                        durationScale = durationScale,
                    )
                },
                label = "settings_search_content",
            ) { isEmpty ->
                if (isEmpty) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = M3SettingsMaxWidth)
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            M3TonalIconContainer(
                                icon = Icons.Rounded.SearchOff,
                                emphasized = false,
                                size = 56.dp,
                                modifier = Modifier.expressiveBreathe(minScale = 0.96f, maxScale = 1.05f),
                            )
                            Text(
                                text = stringResource(R.string.settings_search_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_search_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val corner = M3SettingsTokens.CardCornerRadius
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = M3SettingsMaxWidth)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = innerPadding.calculateBottomPadding() + 24.dp,
                        ),
                    ) {
                        val lastIdx = filteredItems.lastIndex
                        itemsIndexed(
                            items = filteredItems,
                            key = { _, item -> item.entry.id },
                            contentType = { _, _ -> "settings_search_result" },
                        ) { index, item ->
                            val shape = when {
                                lastIdx == 0 -> RoundedCornerShape(corner)
                                index == 0 -> RoundedCornerShape(topStart = corner, topEnd = corner)
                                index == lastIdx -> RoundedCornerShape(bottomStart = corner, bottomEnd = corner)
                                else -> RoundedCornerShape(0.dp)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                        fadeOutSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                                        placementSpec = ZXMotionSpecs.defaultSpatialSpec(
                                            enabled = expressiveEnabled,
                                            durationScale = durationScale,
                                            visibilityThreshold = IntOffset(1, 1),
                                        ),
                                    ),
                                shape = shape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (index > 0) {
                                        M3GroupDivider()
                                    }
                                    val summaryText = if (item.subtitle.isNotBlank() && item.subtitle != item.category) {
                                        item.subtitle
                                    } else {
                                        null
                                    }
                                    M3PreferenceItem(
                                        title = item.title,
                                        summary = summaryText,
                                        trailingContent = {
                                            M3BadgePill(
                                                text = item.category,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        },
                                        onClick = {
                                            navigateSafely(navController, context, item.entry)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Immutable
private data class ResolvedSearchItem(
    val entry: SettingsSearchEntry,
    val title: String,
    val subtitle: String,
    val category: String,
    val searchableText: String,
)

private fun navigateSafely(
    navController: NavController,
    context: Context,
    entry: SettingsSearchEntry,
) {
    runCatching {
        val customAction = entry.customAction
        if (customAction != null) {
            customAction(context)
        } else if (entry.route != null) {
            navController.navigate(entry.route) {
                launchSingleTop = true
            }
        }
    }
}
