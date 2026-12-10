# Changelog

All notable changes to **ZX Launcher** are listed here.

## [16.3.0] - 2026-12-10
### Added
- **Material 3 Expressive Motion & Haptics**:
  - New centralized `ZXHaptics` and `ZXMotionSpecs` utilities with Android 14–17 standard haptic constants (`CLOCK_TICK`, `CONTEXT_CLICK`, `CONFIRM`, `REJECT`, `GESTURE_START`, `GESTURE_END`) and Material 3 Expressive spring physics, controlled by a toggle in **Appearance & Effects**.
  - Sliding spring pill indicator (`dampingRatio = 0.75f`, `StiffnessMediumLow`) with press scale (`0.96f`) and tick haptics in App Drawer Custom Tabs.
  - Responsive touch-expanding Edge Sidebar handle, spring-animated Quick Launch Pad with icon-scrub haptics, swipe-to-delete spring rows in Smart App Vault & Notification Vault, wrong-PIN horizontal shake spring in Hidden Space, and tactile ripple + instant haptic pulse on the Quick Toggles Widget.
- **Unified Protected Apps Hub**: LineageOS-inspired **Protected Apps** screen under **Privacy & Security** (behind Biometric/PIN verification) to configure **Require Authentication**, **Hide from Drawer & Search**, and **Hide & Archive Notifications** per app in one place, with direct shortcuts to **Notification Vault** and **Secret Code & Decoy Mode**.
- **Hide Drawer Search Bar**: New **Hide Search Bar** toggle in **App Drawer** settings with smooth animated transitions and automatic `paddingTop` / `WindowInsets` recalculation for `AllAppsRecyclerView` and Custom Tabs without status-bar overlap.
- **Smart Battery Saver Mode**: Automatic power-saving mode under **Tools & Digital Wellbeing** that activates below 20% battery or when system Battery Saver (`PowerManager.isPowerSaveMode`) is active—pausing Edge Glow and switching all 9 widgets to **Screen-On Only** refresh until charging or battery ≥ 20%.
- **Reorganized 8-Category Settings**: Streamlined the Settings dashboard into 8 clear sections (**Home Screen**, **App Drawer**, **Appearance & Effects**, **Privacy & Security**, **Tools & Digital Wellbeing**, **Gestures & Actions**, **Backup & Restore**, and **About**) with concise, user-friendly English and Thai descriptions.

### Improved
- **Zero-Idle-Drain Battery & Power Optimization**:
  - **Shake to Action**: Switched accelerometer polling to `SENSOR_DELAY_NORMAL`, cached config in memory, and added `ACTION_SCREEN_OFF` auto-unregister for zero background sensor drain.
  - **Edge Glow**: Dynamically attaches the overlay only while animating and immediately detaches & releases its GPU hardware layer on completion, pause, or screen off.
  - **Widget & Background Jobs**: Removed `ACTION_BATTERY_CHANGED` background wakeups in favor of `ACTION_SCREEN_ON`-only Smart updates, enforced `setRequiresBatteryNotLow(true)` and Battery Saver checks across Widget, Updater, and Auto-Backup jobs, and automatically cancels widget jobs when no widgets are placed.
  - **RAM & Storage Booster**: Eliminated the 1.5s background polling loop in favor of on-demand status capture with a manual refresh button.
  - **Notification Service**: Disabled `ZXNotificationService` by default in `AndroidManifest.xml` and dynamically toggles component state only when Notification Vault is enabled.
- **Cleaner Feature Naming**: Removed redundant "ZX" prefixes from all feature names, widgets, and settings entries (keeping "ZX Launcher" only for app branding and About), and updated both English and Thai translations.
- **Stability & R8 Hardening**: Added `runCatching` guards around overlay attachment, activity launches, and lifecycle callbacks, plus `@Keep` and ProGuard rules for all custom activities, services, motion, and power utilities.

### Removed
- **Expanded Folder Mode (2x2 / 3x3)**: Removed the expanded 2x2 and 3x3 Home Screen folder grid overlay and related storage/settings to keep the Home Screen clean, simple, and stable (standard Lawnchair 16 folders and **Auto-Group Apps to Folder** remain intact).
- **Floating Mini-Player / Now Playing Pill**: Removed the floating media capsule overlay, `MediaSessionManager` listeners, Smart App Vault embed, and related settings/strings to eliminate unnecessary background media/notification wakeups.

## [16.2.0] - 2026-12-08
### Added
- **App Usage Insights & Weekly Report**: 7-day screen time bar chart (`Canvas` themed with `MaterialTheme.colorScheme`), top 5 most-used apps of the week, and daily screen unlock/wakeup counts powered by `UsageStatsManager`.
- **Auto-Backup Scheduler**: Automatic daily or weekly `.zxbackup` snapshots saved to `Downloads` (`ZXLauncher_AutoBackup_YYYYMMDD.zxbackup`) with automatic retention of the 3 latest auto-backups, last backup status, and a one-tap **Back Up Now** button in Backup & Restore Settings.
- **Circle to Search & Digital Assistant**:
  - New **Circle to Search** action with automatic fallback to Google Lens / Google Search, available in Home button tap, Launcher Gestures, and Shake to Action.
  - Registered `VoiceInteractionService`, `VoiceInteractionSessionService`, and Assist Activity so ZX Launcher can be selected as Android's Default Digital Assistant for long-press Home from any screen.
  - Dedicated **Circle to Search** settings page under **Gestures & Actions**.
- **Layout Profiles**: Save and switch between multiple home screen layout profiles.
- **Notification Vault**: Searchable notification history vault for locked and Focus Mode apps (disabled by default until explicitly enabled).
- **Hidden Space & Decoy Mode**: Biometric and Master/Decoy PIN protected hidden app space accessible via secret search code or Edge Sidebar shortcut.
- **Edge Sidebar & Quick Launch Pad**: Customizable edge handle with quick-launch app pad.
- **Smart Folders & Home Auto-Grouper**: Automatic home screen app grouping and smart folder support.

### Improved
- Removed the upstream Lawnchair 16 promotional announcement banner from the top of the main Settings dashboard for a cleaner UI.
- Added complete English and Thai translations (`res/values-th/strings.xml`) and R8/ProGuard keep rules for all new services, widgets, and serialization models.

## [16.1.2] - 2026-12-07
### Fixed
- Synchronized build version metadata in `build.gradle` so in-app version display and GitHub Releases match properly.

## [16.1.1] - 2026-12-07
### Added
- **ZX Edge Glow 2.0 (5 Styles & Custom Colors)**:
  - True edge-to-edge rendering beneath the Status Bar and Navigation Bar with 4-corner hardware rounded corner matching on Android 12+.
  - Multi-layer Ambient Bloom with soft `BlurMaskFilter`, `BlendMode.SCREEN`/`PLUS` blending, and smooth ease-in-out fade transitions.
  - 5 glow styles: **Ambient Bloom**, **Aurora Sweep**, **Dual Comet Trail**, **Top & Bottom Horizon Glow**, and **Ripple Pulse**.
  - 6 built-in color presets (*Cyber Blue*, *Neon Aurora*, *Sunset Gold*, *Emerald Mist*, *Sakura Glow*, *RGB Rainbow*) plus **Custom Solid** and **Custom 2–3 Stop Gradient** color editors with live preview.
- **App Drawer Custom Tab Reordering**: Move custom category tabs up or down in Settings with real-time syncing to the App Drawer tab bar while keeping the **"All"** tab pinned at the top.

### Improved
- Added complete English and Thai translations for all new Edge Glow styles, presets, color controls, and tab reordering actions.
- Hardened R8/ProGuard keep rules for `com.zzxxzzxxzx.zxlauncher.effects.*` serialization models.

## [16.1.0] - 2026-12-07
### Added
- **Full Backup & Restore**: `.zxbackup` now saves and restores App Drawer Custom Tabs and Biometric App Lock lists, with a preview summary before restoring.
- **Auto-Categorize Tabs**: One-tap button in Custom Tabs settings to automatically sort your apps into categories (Games, Social, Media, Productivity, etc.).
- **Home Layout Lock & Auto-Pack**: Shows a reminder when trying to move locked icons, plus a one-tap **Auto-Pack Icons** button to remove empty gaps on your home screen.
- **App Usage Timer & Focus Mode**: Track daily app screen time, set per-app limits, and block distracting apps with optional biometric unlock.
- **RAM & Storage Quick Booster**: Check live RAM, storage, and battery status, and clear background apps in one tap.
- **Smart App Vault**: Quick pop-up sheet for clipboard history, saved links, quick notes, and to-do lists.
- **Edge Glow & Charging Aura**: Smooth neon edge glow animation when charging or unlocking your phone, with customizable style and speed.
- **Shake to Action**: Shake your phone on the home screen to toggle the flashlight, open the camera, lock the screen, or jump to the first page.

### Improved
- Updated Thai translations for all new features.
- Simplified and improved documentation and app stability.

## [16.0.6] - 2026-12-05
### Fixed
- Fixed App Drawer custom tab bar overlapping the top or bottom row of app icons.

### Added
- Added Thai translations for ZX widgets, App Lock, Custom Tabs, and Crash Catcher.

## [16.0.5] - 2026-12-05
### Added
- **Crash Catcher**: Shows a helpful recovery screen with copyable logs and a quick restart button if the launcher crashes.

### Fixed
- Fixed layout glitches and stability issues when switching App Drawer custom tabs.

## [16.0.4] - 2026-12-05
### Added
- **ZX Minimal Glance Widget**: Clean clock, date, and battery widget with customizable opacity.
- **Biometric App Lock**: Lock selected apps with fingerprint/face unlock, auto re-lock timer, and hidden notification previews.
- **App Drawer Custom Tabs & Sky Blue Fast Scroller**: Group apps into custom tabs (top or bottom) with a Sky Blue fast scroller.

### Fixed
- Fixed crashes when switching custom tabs in the App Drawer.

## [16.0.3] - 2026-12-04
### Added
- **Backup & Restore (`.zxbackup`)**: Export and import your launcher layout and settings with a preview before restoring.
- Automated signed APK builds on GitHub Releases.

### Changed
- Simplified the About screen with app version info and GitHub link.

## [16.0.0 - 16.0.2] - 2026-12-04
### Changed
- Initial release of **ZX Launcher**, forked from Lawnchair 16.
- Updated app name, ZX logo, and blue theme identity.
