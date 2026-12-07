# Changelog

All notable changes to **ZX Launcher** are listed here.

## [16.2.0] - 2026-12-08
### Added
- **App Usage Insights & Weekly Report**: 7-day screen time bar chart (`Canvas` themed with `MaterialTheme.colorScheme`), top 5 most-used apps of the week, and daily screen unlock/wakeup counts powered by `UsageStatsManager`.
- **Auto-Backup Scheduler**: Automatic daily or weekly `.zxbackup` snapshots saved to `Downloads` (`ZXLauncher_AutoBackup_YYYYMMDD.zxbackup`) with automatic retention of the 3 latest auto-backups, last backup status, and a one-tap **Back Up Now** button in Backup & Restore Settings.
- **Circle to Search & Digital Assistant**:
  - New **Circle to Search** action with automatic fallback to Google Lens / Google Search, available in Home button tap, Launcher Gestures, and Shake to Action.
  - Registered `VoiceInteractionService`, `VoiceInteractionSessionService`, and Assist Activity so ZX Launcher can be selected as Android's Default Digital Assistant for long-press Home from any screen.
  - Dedicated **Circle to Search** settings page under Gestures with live Default Assistant status, shortcut to system Voice Input/Assistant settings, and quick test trigger.
- **Layout Profiles**: Save and switch between multiple home screen layout profiles.
- **Now Playing Media Pill & Notification Vault**: Floating Now Playing pill and searchable notification history vault via `ZXNotificationService`.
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
