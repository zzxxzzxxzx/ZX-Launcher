# Changelog

All notable changes to **ZX Launcher** (`com.zzxxzzxxzx.zxlauncher`) are documented in this file.

## [16.1.0] - 2026-12-07 (Stable Release)
### Added
- **Enhanced `.zxbackup` Backup & Restore (`com.zzxxzzxxzx.zxlauncher.backup`)**:
  - Extended `.zxbackup` export/import to include **App Drawer Custom Tabs** and **Biometric App Lock** lists alongside Home Screen layout, Dock, and Preferences.
  - Added pre-restore summary metadata (grid size, custom tabs count, locked apps count) and improved external file manager `content://` URI detection.
- **Smart Auto-Categorize for App Drawer Custom Tabs (`com.zzxxzzxxzx.zxlauncher.tabs`)**:
  - One-tap **Auto-Categorize Apps** button in Custom Tabs settings that classifies installed apps using Android's `ApplicationInfo.category` (Games, Social, Video/Audio, Productivity, etc.) with confirmation dialog.
- **Home Layout Lock & Auto-Pack Icons (`com.zzxxzzxxzx.zxlauncher.workspace`)**:
  - Added throttled Toast feedback when attempting to drag icons or folders while **Lock Home Layout** is enabled.
  - Added **Auto-Pack Icons** action in Home Screen settings to shift icons together and remove empty gaps while preserving widgets and Smartspace.
- **App Usage Timer & Focus Mode (`com.zzxxzzxxzx.zxlauncher.tools.wellbeing`)**:
  - Daily per-app usage tracking via `UsageStatsManager` (with guided `PACKAGE_USAGE_STATS` permission setup) and per-app daily limits.
  - **Focus Mode** with automatic Social & Games selection; blocked apps display a guard dialog integrated with **Biometric App Lock** for temporary unlock.
- **ZX RAM & Cache Quick Booster (`com.zzxxzzxxzx.zxlauncher.tools.booster`)**:
  - Compact real-time dashboard displaying RAM usage (`ActivityManager.MemoryInfo`), internal storage (`StatFs`), and battery temperature/level (`BatteryManager`), plus one-tap background process cleanup showing freed RAM.
- **Smart App Vault (`com.zzxxzzxxzx.zxlauncher.tools.vault`)**:
  - Floating Material 3 Modal Bottom Sheet with **Clipboard History & Links** (auto-capture, pin, copy, open URL, share) and **Quick Notes & To-Do** tabs, triggerable via Home Screen Gestures or Launcher Shortcuts.
- **ZX Edge Glow & Charging Aura (`com.zzxxzzxxzx.zxlauncher.effects`)**:
  - Battery-safe smooth neon edge glow following system theme colors (`primary` / `tertiary`) for 3–5 seconds when plugging in a charger or unlocking into Home, with thickness, speed, duration, and live preview settings.
- **Shake to Action (`com.zzxxzzxxzx.zxlauncher.effects`)**:
  - Home-only (`onResume`/`onPause`) accelerometer shake detector with configurable sensitivity and quick actions (**Toggle Flashlight**, **Open Camera**, **Lock Screen**, **Jump to First Home Page**).

### Improved
- Updated `README.md` with comprehensive Bilingual (English / Thai) documentation, feature showcase, permissions table, and ZX logo.
- Completed Thai translations (`res/values-th/strings.xml`) for all Phase 1–3 features and synced R8/ProGuard `-keep` rules across `proguard.pro` and `proguard.flags`.

## [16.0.6] - 2026-12-05
### Fixed
- Fixed App Drawer custom tab bar overlapping the top row (Top mode) and bottom row (Bottom mode) of app icons by dynamically measuring the tab bar height, tracking `WindowInsetsCompat` (status bar & navigation bar), and integrating extra padding directly into `ActivityAllAppsContainerView.AdapterHolder.applyPadding()` with `clipToPadding = false`.

### Added
- Added complete Thai localization (`res/values-th/strings.xml`) for ZX Minimal Glance Widget, Biometric App Lock, App Drawer Custom Tabs, Sky Blue Fast Scroller, and Crash Catcher.
- Added `CHANGELOG.md` covering version history from `v16.0.0` to `v16.0.6`.

## [16.0.5] - 2026-12-05
### Added
- Added Crash Catcher (`CrashHandler` & `CrashActivity`) to capture uncaught exceptions and provide a crash screen with copyable error logs and launcher restart.

### Fixed
- Fixed App Drawer custom tab switching layout/lifecycle issues and `AlphabeticalAppsList` update stability.

## [16.0.4] - 2026-12-05
### Added
- **ZX Minimal Glance Widget**: Minimal Deep Navy clock, date, and battery widget with opacity and battery display customization.
- **Biometric App Lock**: Lock selected apps with biometric/device credential authentication, configurable re-lock timeout, search hiding, and notification dot/preview suppression.
- **App Drawer Custom Tabs & Sky Blue Fast Scroller**: Organize apps into custom category tabs (Top or Bottom position) and Sky Blue fast scroller accent.

### Fixed
- Prevented crashes when switching custom tabs in App Drawer and added ProGuard keep rules.

## [16.0.3] - 2026-12-04
### Added
- Added `.zxbackup` backup/restore support with a pre-restore summary card and external file open handling.
- Added GitHub Actions CI/CD workflow for building and publishing signed release APKs (`ZXLauncher.16.apk`).

### Changed
- Simplified the About screen to display the app header, version info, and GitHub repository link.

## [16.0.0 - 16.0.2] - 2026-12-04
### Changed
- Initial fork from Lawnchair 16 (`16-dev`) and rebranded to **ZX Launcher** (`com.zzxxzzxxzx.zxlauncher`).
- Updated visual identity with ZX logo, blue theme palette, and updated `README.md`.
