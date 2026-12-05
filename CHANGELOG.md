# Changelog

All notable changes to **ZX Launcher** (`com.zzxxzzxxzx.zxlauncher`) are documented in this file.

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
