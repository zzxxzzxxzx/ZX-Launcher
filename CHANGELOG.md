# Changelog

All notable changes to **ZX Launcher** are listed here.

## [16.7.3] - 2026-12-28
### Fixed
- **Backup & Restore UI & Layout Fixes:** Enabled scrolling and `imePadding()` in portrait mode on both **Create Backup** and **Restore Backup** screens with bounded `240.dp` previews so encryption password fields and action buttons are never clipped or hidden behind the keyboard, fixed `CreateBackupScreen` top app bar consistency on phones, refreshed wallpaper permissions on resume via `LifecycleResumeEffect`, added live-wallpaper unavailable description, and hid empty/1×1 placeholder previews when restoring Auto-Backups or Layout Profiles.
- **Safer Restore & Archive Handling:** Staged extracted backup files and validated `launcher.db` before replacing live databases (with zip-slip path checks), checked `RestoreDbTask.performRestore(...)` result, called `closeEntry()` cleanly, cleared decrypted cache files in `finally` and `RestoreBackupViewModel.onCleared()`, fixed `Error.isLoading = false`, and added URL-safe Base64 encoding/decoding (with legacy fallback) for Backup & Nova Backup navigation routes.
- **Auto-Backup & Encrypted Unlock Polish:** Published `IS_PENDING = 0` and verified row updates *before* deleting prior same-day backups in Downloads, ran manual **Back Up Now** on an application-lifetime scope with shared running state, surfaced failed auto-backup errors directly in settings, and added password keyboard options, visibility toggle accessibility labels, visible progress indicators, and stale error clearing on encrypted backup prompts.
- **Layout Profiles Fixes:** Prevented long profile names from pushing the **Active** badge off-screen, fixed badge icon sizing, kept cards visible while busy, and added `runCatching` / `finally` guards across profile actions with 5 new synchronized EN/TH strings.

## [16.7.2] - 2026-12-28
### Added
- **Launcher-Wide Glass & Blur (Upstream Lawnchair `#7809`):** Adopted Lawnchair's full frosted **Glass & blur** system (**Standard** & **Liquid glass**, blur radius, max opacity cap, optional fine grain texture, per-surface toggles, in-app wallpaper blur fallback, and optional **Shizuku** live wallpaper capture fallback), synced with **Preset Modes**, **Onboarding**, **Settings Search**, **Command Palette**, and `.zxbackup` / `.zxpreset` (keeping full backward compatibility).
- **Hide Private Space Apps in Search (`#7802`):** Added a Drawer Search toggle to hide Private Space apps from search results while keeping ZX Launcher's **Hidden Space** and **App Lock** search filters intact.

### Improved
- **Upstream Lawnchair `16-dev` Sync (43 commits):** Synced all latest upstream improvements and fixes (`#7868`–`#7809`) covering `LawnchairWidgetHolder` lifecycle serialization, widget persistence after background recreate, rounded widget corners, Private Space & hidden-app prediction filtering, quick-launch search result marking, folder cover close clipping & notification counts, infinite-scroll indicator animation, quick switch with third-party recents, Shizuku/blur-engine dependencies, and Gradle cleanup.
- **Removed Duplicate ZX Background Blur:** Replaced ZX's standalone `BackgroundBlurDepthController` / `BackgroundBlurPreferences` and unused `background_blur_*` strings with upstream **Glass & blur** (`GlassBlur` route on Settings Dashboard), and added full Thai (`values-th`) translations for 42 new upstream strings.

### Fixed
- **Merge Safety & Release Hardening:** Guarded `PreferenceManager.glassBlurEnabled` / `glassBlurRadius` updates from Presets, Onboarding, and Backup restore onto `Dispatchers.Main` (only when changed), mirrored upstream ProGuard rules (`enum *`, `WallpaperCaptureService`) into `proguard.flags`, and restored `@Keep` on `Quickstep` route.

## [16.7.1] - 2026-12-27
### Improved
- **Settings UI Reorganization & Cleanup:** Grouped the Settings Dashboard into 3 labeled Material 3 Expressive sections (**Personalization**, **Controls & Privacy**, **System**), moved **Setup Wizard** to the overflow menu, standardized chevron indicators (`showChevron`) and divider insets across M3 Settings screens, clarified overlapping section headings (`General`, `Appearance`, `Notification Vault & Digest`, `Hidden apps in drawer`), and updated expanded-screen two-pane navigation to start on **Home Screen**.
- **Removed Dead, Phantom & Duplicate Entries:** Removed unused `DummyPreference` / `Dummy` route, dead upstream Live Information toggles and sync calls, no-op Debug Menu entry, stale descriptions (`Circle to Search`, `Scrolling style`), and duplicate shortcuts across Home Screen, Gestures, Privacy & Security, App Lock, Preset Modes, ZX Tools, and App Wellbeing while keeping all `zxlauncher://settings/...` deep links intact.
- **Cleaner Settings Search:** Merged 6 duplicate search entries while preserving all English & Thai keywords, fixed category badges, and gated **Quickstep / Recents** in both Gestures and Settings Search when recents integration is unavailable.

### Fixed
- **Local App Search Toggle (`searchResultApps`):** Wired `PreferenceManager.searchResultApps` into `LawnchairLocalSearchAlgorithm.doSearch` so disabling app results in Drawer Search settings takes effect properly.

## [16.7.0] - 2026-12-27
### Added
- **Material 3 Expressive Widget Overhaul (All 13 Widgets):** Full Dynamic Color token system (`values`, `values-night`, `values-v31`, `values-night-v31`), 5 selectable M3 surface styles (**Surface Tonal**, **Primary Tonal**, **Secondary Tonal**, **Tertiary Tonal**, **Outlined Glass**) configurable globally and per widget, 12-lobe scalloped M3 Expressive Analog Clock, semantic progress/chip/ripple drawables, and **ZX Smart Stack 8-in-1** adding **Habit & Countdown** and **Focus Timer**, custom card enable/reorder, and Focus Timer top context priority.
- **Focus Session / Deep Work Timer:** Dedicated `FocusSessionService`, Material 3 Expressive timer screen (`15m` / `25m` / `45m` / `60m` / Custom), **Focus Session** Quick Settings Tile, Edge Sidebar live Focus tile, notification shielding counter, Weekly Usage Insights Focus Minutes card, and `.zxbackup` coverage.
- **ZX Smart Routines 2.0:** Added **Bluetooth Audio Connected** and **Manual** triggers, automatic **Home Layout Profile** switching, pre-routine state snapshot & restore, and **Smart Routine** Quick Settings Tile.
- **Quick Command Palette 2.0:** Inline EN/TH actions (`note`/`จด`, `todo`/`งาน`, `focus <m>`, `mode`, `profile`, `routine`, `habit`, `import`), Clipboard History search, async pinned App Shortcuts search, and Custom Aliases chips + inline editor dialog.
- **Scheduled Notification Digest:** Opt-in batched notification delivery (`NotificationDigestScheduler` / `JobService`) with configurable time slots, searchable app picker, **Deliver Now**, and Digest Batch history in Notification Vault (zero background drain when disabled).
- **Shareable Preset Recipes & Offline QR (`ZXP1_` / `.zxpreset`):** Expanded pure-Kotlin QR generator to ISO/IEC 18004 EC-L Versions 1–14, added `zxlauncher://import-preset?data=ZXP1_...` deep links & `.zxpreset` import with confirmation preview (**Apply** / **Save Only**), and QR Share / Import controls in Preset Modes (synced with ZX Launcher Web Preset Studio).
- **Icon Swipe Actions Hub & 5 Extended ZX Gestures:** Centralized **Icon Swipe Actions** screen reusing Lawnchair's native per-app Swipe Up/Down gestures, plus 5 new gesture handlers (`OpenHiddenSpace`, `ToggleFocusSession`, `TriggerPanicLock`, `ToggleFlashlight`, `OpenSmartRoutines`).

### Improved
- **Localization, Release Safety & CI Quality Gates:** Added 111 synchronized English & Thai (`values-th`) strings, synchronized `proguard.pro` and `proguard.flags`, added automated `scripts/validate_zx_quality.py` CI checks, and expanded automated JVM JUnit 4 unit tests to 10 suites.

## [16.6.0] - 2026-12-24
### Added
- **Mindful Launch:** Optional breathing pause overlay (`3s` / `5s` / `8s` / `10s`) before opening selected distracting apps, with a midnight-resetting daily open counter, usage summary, **Stay Mindful** / **Open 5 min** / **Open 15 min** options, and one-tap **Auto-select Social & Games**.
- **ZX Smart Routines:** Zero-idle-drain automation by time window (including overnight wrap-around and day-of-week filters), charging state, or low battery to switch **Preset Modes**, **Focus Mode**, and **Mindful Launch** automatically with optional restore-to-Balanced when idle.
- **Upgraded Quick Command Palette & Triggers:** Added percentage & discount math (`15% of 200`, `1200 - 15%`), bill splitting (`split 850 4` / `หาร 850 4`), offline reference currency estimates (`USD`, `THB`, `EUR`, `JPY`, `GBP`, `CNY`, `KRW`, `SGD`), EN/TH quick actions (`timer`, `alarm`, `wifi`, `bt`, `dnd`, `battery`, `display`, `routine`, `mindful`, `setup`), Pinned & Recent command chips, `OpenCommandPalette` gesture handler, and a **Search Pill opens Command Palette** toggle.
- **ZX Smart Stack Widget (13th Native Widget):** All-in-one Material You card cycling through **Glance**, **Now Playing**, **Battery**, **Screen Time**, **Calendar**, and **Quick Note** with optional **Smart Context** auto-switching.
- **First-Run Setup Wizard & Automated Unit Tests:** Added a 4-step Material 3 Expressive onboarding wizard (auto-shown only on fresh installs; accessible anytime from Tools or Command Palette `setup`) and 6 JVM JUnit 4 test suites wired into CI (`testLawnWithQuickstepGithubDebugUnitTest`).

### Improved
- **App-Wide Performance, Power & Animation Smoothness:** Converted `expressivePressMorph` to a single draw-phase `graphicsLayer` with zero per-frame recomposition, short-circuited disabled motion modifiers, made `expressiveBreathe` lifecycle- and Smart Battery Saver-aware, sharpened spring `visibilityThreshold` for 90/120Hz displays, cached blur/wallpaper-zoom/`SurfaceControl`/`RenderEffect` updates in `BackgroundBlurDepthController`, pre-bound `EdgeGlowOverlayView` shaders and cached `BlurMaskFilter`s, added hardware-layered open springs on `ZxPopupContainerWithArrow`, moved startup initializers off the main thread, added `AppIconCache.trimToHalf()`, and debounced `ACTION_SCREEN_ON` widget refreshes.
- **Localization & Release Safety:** Added 73 synchronized English & Thai (`values-th`) strings, updated ProGuard/R8 rules (`proguard.pro` & `proguard.flags`), and added `.zxbackup` coverage for Smart Routines & Command Palette preferences.

### Fixed
- **Upstream Lawnchair `16-dev` Sync (16 commits):** Integrated search result icon tap fix (`#7746`), stale App Drawer folder key recovery on icon/alias changes (`#7736`), App Drawer folder redraw fix (`#7601`), suggested apps alignment (`#7709`), unreadable recent wallpaper cleanup (`#7710`), `BlendModeCompat` submodule update (`#7766`), `HotseatEduController` crash guard (`#7768`), database cleanup hardening (`#7769`), `LawnchairWidgetHolder` binding retention (`#7771`), pre-Q `AppPredictionManager` guard (`#7765`), and cached `AppInfo` categorization flags (`#7686`) while preserving ZX Launcher's encrypted backups, tabs, and branding.

## [16.5.2] - 2026-12-22
### Added
- **Themed Icons Priority Control:** Reorderable source priority in Themed Icons settings (**Icons from supported apps** vs. **Themed icon pack**) with backported monochrome/calendar/clock themed icon support for Android 12L and below, while keeping ZX Launcher's Material 3 Expressive icons and theme-switch cache optimizations.
- **Improved Folder Cover Mode Customization:** Dedicated Customize Folder dialog with an inline Cover Mode toggle and smoother counter-scaled cover icon open/close animations.

### Fixed
- **Folder & App Drawer Fixes:** Prevented crashes when a folder preview is empty during create/destroy, restored notification dots on apps inside opened App Drawer folders, and avoided class literals in lazy initializers in `TaskSnapshotCompat`.
- **Backup Database Integrity:** Added Room `AppDatabase.checkpoint()` before zipping backups so pending App Drawer folders and icon overrides in WAL are always included alongside ZX Launcher's encrypted `.zxbackup` pipeline.

### Improved
- **Upstream Lawnchair `16-dev` Sync & Dependencies:** Synced 16 upstream commits (prioritizing ZX Launcher features and branding), cleaned up Tilt to Switch Pages settings/controller, updated `androidx-core-ktx` (`1.20.0`), `androidx-activity-compose` (`1.13.1`), `protobuf` (`4.37.1`), `error_prone_annotations` (`2.54.0`), `platform_frameworks_libs_systemui` submodule, and synced English & Thai (`values-th`) translations.

## [16.5.1] - 2026-12-20
### Security
- **Hardened Updater, WebApps & Exports:** Fail-closed APK signature verification, strict GitHub HTTPS allowlist + redirect checks + 512 MB download cap in cache, APK re-verification before install, URL/IP validation for WebApp shortcuts & favicons, removed root external storage FileProvider path, moved `REQUEST_INSTALL_PACKAGES` strictly to the `github` flavor, set internal activities non-exported, and restricted exported AppWidget providers to `APPWIDGET_UPDATE` via internal non-exported `ZxWidgetActionReceiver` / `ZxWidgetSystemEventReceiver`.
- **Stronger Privacy, Vaults & Backup Crypto:** Added unified `ZxSecurityGate` (`FLAG_SECURE` + auto relock on stop, screen off, and Panic Lock), AES-256-GCM encryption for Notification Vault storage, streaming `.zxbackup` v2 encryption with full-header AAD (backward-compatible with v1), sensitive-data exclusion on auto-backup / layout profiles, canonical path checks in Layout Profiles, and sensitive clipboard handling.

### Fixed
- **Core Stability & AOSP/Quickstep:** Fixed DST 25-hour infinite loop in Weekly Usage Insights, race conditions in Home Auto-Pack/Group and Wellbeing storage, main-thread Room `runBlocking` in wallpaper popup check, Caffeine foreground service countdown & lifecycle, Smart Battery Saver state sync, `NotificationListener` null-safety & hidden-app filtering, and App Lock enforcement across launcher/taskbar/app pairs.
- **Widgets, Sidebar & Settings:** Routed widget actions through non-exported receivers with proper `goAsync()` awaiting, fixed Now Playing hardware-bitmap cropping and missing click intents, fixed Quick Launch Pad torch camera filtering and scrub bounds, fixed `RestoreBackupScreen` Base64 decoding guard, and synced two-pane Settings navigation with back stack.

### Improved
- **Performance, UI & Accessibility:** Consolidated motion and high-contrast `ContentObserver`s into process-wide singletons, wired `AppIconCache.clear()` on icon/theme changes and `onTrimMemory`, moved search & icon decoding off the main thread, switched Protected Apps to lazy list rendering, improved touch targets (44–48dp) and TalkBack labels across M3 controls, widgets, and pickers, and removed dead legacy Lawnchair nightly updater code.
- **Complete Thai Localization (`values-th`):** Consolidated and removed legacy `values-th-rTH` shadow strings, fixed typos/mistranslations, added 40 missing Thai translations + 7 plurals, and localized widget preview layouts and file-size formatting.

## [16.5.0] - 2026-12-18
### Added
- **Quick Command Palette**: instant calculator and unit converter (length, weight, temperature, data, volume; English & Thai), plus unified search across apps, Web Apps, notes, snippets, and launcher commands. Open from the Edge Sidebar, a new Quick Settings Tile, or Tools & Digital Wellbeing.
- **Smart App Vault Pinned Snippets & QR Share**: save frequently used text with optional biometric lock, and show an offline QR Code (pure Kotlin) for clipboard items, notes, snippets, and Web Apps.
- **3 New Widgets**: Screen Time & Focus (today's usage, top 3 apps, Focus toggle), Habit & Countdown (streak check-in or date countdown), and Now Playing (album art and playback controls).
- **Encrypted `.zxbackup`**: optional password protection with AES-256-GCM + PBKDF2-HMAC-SHA256; encrypted backups prompt for the password on restore, and existing backups still open normally.
- **Security Log & Panic Lock**: local log of failed Hidden Space PIN / biometric attempts with an unread banner, and Panic Lock (Quick Settings Tile, Edge Sidebar, Shake to Action, Command Palette) to re-lock apps and close Hidden Space & Smart App Vault instantly.
- **One-Tap Preset Modes**: Balanced, Minimalist Focus, Expressive Neon, Ultra Battery, plus custom presets covering Edge Glow, Background Blur, Expressive Motion, Smart Battery Saver, and widget refresh.
- **One-Shot Edge Glow Triggers**: battery-reactive charging color and a glow pulse on incoming notifications while on the Home Screen (zero idle drain, paused by Smart Battery Saver).

## [16.4.9] - 2026-12-17
### Improved
- **Complete Material 3 Expressive UI & Animation Overhaul (App-Wide)**:
  - **Expressive Motion Physics (`ZXMotionSpecs`)**: Upgraded Spatial Springs (`FastSpatial`, `DefaultSpatial`, `SlowSpatial`, `ExpressivePop`) and Effects Springs with organic spring bounce; upgraded Settings `NavHost` Shared-Axis X transitions to spring glide + subtle depth scale; added reusable GPU-accelerated `expressivePressScale`, `expressivePressMorph`, `expressiveEntrance` (staggered cascade), `expressiveBreathe`, `expressivePressNudge`, and `ExpressiveRollingValue` primitives (all honoring Expressive Motion & system animator duration scale).
  - **Core M3 Expressive Design System & Shared Preference UI**: Upgraded all Settings cards to `28.dp` expressive containers with spring `animateContentSize`, `NestedScrollStretch` overscroll, emphasized typography (`headlineMediumEmphasized` / `titleSmallEmphasized`) with accent dots, morphing `M3TonalIconContainer` (circle ↔ squircle + pop on press/active), morphing `SettingsBackButton` with leftward arrow nudge, spring `ExpandAndShrink`, `ContainedLoadingIndicator` loading transitions, modal bottom-sheet background depth scaling (`1.0f → 0.968f`) + `32.dp` corners, rotating `OverflowMenuGrouped` icon, and spring sliding pill `TwoTabPreferenceLayout`.
  - **Interactive Controls & Dialogs**: Added spring-pop checkmark thumbs & reactive icon emphasis to `SwitchPreference`, `TwoTargetSwitchPreference`, and `M3Switch`; transformed `MainSwitchPreference` into a shape-morphing hero toggle banner; added live rolling value badges + active drag highlight + animated Reset button to `SliderPreference` / `M3SliderControl`; added pill shape morphing to `M3FilterChipSelector`, `Chip`, and `ListPreference` options; added focus-reactive border glow and scale to `M3CapsuleSearchBar`.
  - **Flagship Screens, Tools & Native Launcher Views**: Clustered **Settings Dashboard** into 3 staggered M3 Expressive groups with a morphing search pill; added a rotating scalloped expressive aura to the **About** Hero Card; added `animateItem()` spring filtering to **Settings Search**; upgraded **RAM Booster**, **Smart App Vault** (directional tab transitions), **Hidden Space** (spring-popping PIN dot indicators & staggered app grid), **Weekly Usage Report** (spring-growing bar chart & animated day detail card), **Layout Profiles**, **Notification Vault**, **App Drawer Custom Tabs** (elastic pill bounce + auto-scroll), **Quick Launch Pad** (morphing tiles), **Home Screen Long-Press Popup** (`SpringAnimation` pop-in), and **Edge Sidebar Handle** (AndroidX `SpringAnimation` physics).

## [16.4.8] - 2026-12-14
### Fixed
- **Search Bar Disappearing on Dark/Light Mode Switch (`LawnchairLauncher`, `LawnQsbLayout`, `AllAppsSearchInput`)**:
  - Updated `ViewTreeLifecycleOwner` and `ViewTreeSavedStateRegistryOwner` and cleared any stale `WindowRecomposer` on the preserved `DecorView` inside `LawnchairLauncher.setContentView()` before attaching the recreated view hierarchy, preventing Dock QSB, App Drawer Search Bar, and Drawer Tabs `ComposeView`s from binding to a destroyed Activity lifecycle during `Activity.recreate()`.
  - Added a defensive `Recomposer.State` check on attach in `LawnQsbLayout` and `AllAppsSearchInput` to recover cleanly if attached while a previous `Recomposer` is shutting down, without reintroducing 1-frame flicker on normal attaches.

## [16.4.7] - 2026-12-14
### Added
- **Slide-Up Background Blur Controls (`com.zzxxzzxxzx.zxlauncher.effects.*`)**:
  - Added **Background Blur** settings under **Appearance & Effects** (Material 3 Expressive UI, English & Thai localization, Settings Search, and backward-compatible DataStore + `.zxbackup` support) with an on/off toggle, a `0%–100%` blur intensity slider, and **Reset to Default**.
  - Connected directly to Launcher3's existing `DepthController` pipeline via a single-pass subclass (`BackgroundBlurDepthController`) with `Shader.TileMode.CLAMP` for Android 12+ workspace `RenderEffect`, automatic **Smart Battery Saver** pause, and defensive device/system window-blur availability detection.
- **App Drawer Custom Tabs New App Handling & Uninstall Auto-Cleanup (`com.zzxxzzxxzx.zxlauncher.tabs.*`)**:
  - Added **New App Handling** setting in App Drawer Tabs with backward-compatible DataStore & `.zxbackup` support: choose between **Uncategorized Queue** (default — collects newly installed/unassigned apps in an M3 Expressive card at the top of Custom Tabs settings with one-tap destination tab picker sheet and **Skip / Don't categorize**) or **Auto-Assign** (automatically assigns newly installed apps to a matching existing tab via `ApplicationInfo.category` without moving manually sorted apps).
  - Added **Uninstall Auto-Cleanup** backed by `LauncherApps.Callback` and throttled on-demand reconciliation (zero background `BroadcastReceiver` / zero idle drain) to automatically prune uninstalled ghost packages from all tabs and `.zxbackup` exports while safely preserving empty user tabs with a Material 3 empty-state placeholder in the App Drawer.
  - Integrated **Hidden Space** filtering (always excluding hidden apps from Auto-Assign and the Uncategorized Queue) and indexed **New App Handling** in English & Thai Settings Search.
### Improved
- **Dark/Light Mode Switching & Icon Cache Performance**:
  - **Preserve Non-Themed Icon Cache on Theme Switch (`LawnchairThemeManager`)**: Stopped including `launcherTheme` in the non-themed icon state hash and skipped redundant `verifyIconState()` / `IconCache` wipes on `CHANGE_NIGHT_MODE`, `launcherTheme`, and `ThemeProvider` events when Themed Icons are disabled, preventing full `icons.db` resets and `PackageManager` icon re-decoding.
  - **100ms Event Debouncing (`LawnchairThemeManager` & `ThemeProvider`)**: Coalesced rapid bursts of `CHANGE_NIGHT_MODE`, `ACTION_OVERLAY_CHANGED`, and `WallpaperColors` callbacks on the Main Looper to prevent back-to-back launcher reloads.
  - **Dual-Theme Compose Icon LRU Cache (`AppIconCache`)**: Upgraded `AppIconCache` and `rememberCachedAppIcon` to keep non-themed icons under a persistent theme-independent key (`:n`) and theme-sensitive icons under side-by-side Dual-Theme keys (`:l` / `:d`) in RAM without `evictAll()`.
  - **Eliminated Main-Thread Stalls on Activity Recreate & Widget Broadcasts (`LawnchairLauncher`, `WidgetUpdateScheduler`, `BaseZxWidgetProvider`)**: Moved `AppDatabase.checkpoint()` and one-time legacy themed-icon-pack checks off the Main Thread (`Dispatchers.IO`), skipped `reloadIconsIfNeeded()` during configuration recreations, deferred prediction container rebinding until after the first visible Workspace/Hotseat frame, deferred installed ZX widget theme refreshes by `250ms` on `Dispatchers.IO`, and removed `runBlocking` from widget `BroadcastReceiver` callbacks.

## [16.4.6] - 2026-12-11
### Added
- **Quick Settings Tiles & Caffeine (`com.zzxxzzxxzx.zxlauncher.tiles.*`)**:
  - Added 4 system Quick Settings Tiles accessible from any app: **Caffeine** (keep screen awake with configurable 5m / 10m / 15m / 30m / 60m / ∞ cycle, silent `specialUse` foreground service, live countdown subtitle, and auto-off on `ACTION_SCREEN_OFF`), **Focus Mode** (instant toggle synced with App Timer & Focus Mode), **Smart App Vault** (safe Android 14–16 `PendingIntent` collapse-and-launch), and **RAM Booster** (on-demand free RAM subtitle in `onStartListening()` with zero background polling).
  - Added **Quick Settings Tiles** settings screen under **Tools & Digital Wellbeing** with one-tap **Add** via `StatusBarManager.requestAddTileService()` (Android 13+), Caffeine duration `FilterChip` presets, and **Auto-off on screen off** switch backed by Jetpack DataStore.
### Improved
- **Unified Material 3 Expressive Motion, 90Hz/120Hz Zero-Jank Rendering & Stability Hardening**:
  - **Unified M3 Expressive Motion (`ZXMotionSpecs`)**: Centralized Spatial Springs (`FastSpatial`, `DefaultSpatial` 0.85/380, `SlowSpatial`) and critically damped Effects Springs (`FastEffects`, `DefaultEffects` 1.0/800) with reactive `Settings.Global.ANIMATOR_DURATION_SCALE` scaling; upgraded Settings `NavHost` to 12% Material Shared-Axis X + frame-synced Fade with Predictive Back support; added spring open/close & scrim fade to **RAM & Storage Booster** and subtle `0.97f` `graphicsLayer` press feedback across M3 preference rows and action buttons.
  - **90Hz/120Hz Zero-Jank Compose Rendering & Icon LRU Cache (`AppIconCache`)**: Eliminated per-frame recompositions and shader/Paint allocations in **Edge Glow Live Preview** (`drawWithCache`), **Edge Sidebar Quick Launch Pad** (`drawBehind` scrim + `graphicsLayer` offset), and **App Drawer Custom Tabs** (`drawBehind` sliding pill); added `@Immutable`/`@Stable` annotations, `derivedStateOf`, `key`, and `contentType` across `LazyColumn` lists (including virtualized Settings Search); added memory-bounded `AppIconCache` (`LruCache`) and moved all `PackageManager` icon/app loading off the Main Thread (`Dispatchers.IO`).
  - **Stability Hardening & Zero Idle Drain**: Added `CoroutineExceptionHandler` and proper `CancellationException` propagation across background `JobService` and `TileService` scopes; wrapped OEM-sensitive system API calls (`WindowInsets.getRoundedCorner()`, `TileService.updateTile()`, `AppOpsManager`, `SensorManager`, `PackageManager`) in `runCatching`; paused `ShakeActionController` accelerometer listening during **Smart Battery Saver**; updated R8/ProGuard keep rules for `ui.cache`.
- **Full Settings Polish & Material 3 Expressive Consistency Audit**:
  - **Unified Circular Back Button (`SettingsBackButton`)**: Added a single `40.dp` `CircleShape` `FilledTonalIconButton` (`surfaceContainerHigh`, `Icons.AutoMirrored.Rounded.ArrowBack`) and enforced it across 100% of settings screens — Lawnchair `TopBar` / `PreferenceScaffold` / `PreferenceSearchScaffold`, `M3SettingsScaffold`, `M3CapsuleSearchBar`, `HiddenSpaceActivity`, and `ZxWidgetConfigureActivity`.
  - **Settings Search, Deep Links & Category Cleanup**: Removed non-root-incompatible Quickstep Recents entries from Settings Search and Gestures on standard User App builds, deduplicated App Lock & Hidden Apps from App Drawer (consolidated under Privacy & Security), added `zxlauncher://settings` root deep-link matching, and indexed Advanced Icon Settings & Suggestions in Settings Search.
  - **M3 Expressive Dialogs, Sheets, Switches & Permission Banners**: Standardized every `AlertDialog` (`28.dp`, `surfaceContainerHigh`), `ModalBottomSheet` (`28.dp`, `surfaceContainerLow`, Drag Handle), and `Switch` (M3 checkmark thumb) across all sub-screens; added unified `M3PermissionBannerCard` (`24.dp`, `errorContainer`) for Usage Access and Notification Access screens.
  - **Dynamic Status Summaries & 100% Thai Localization (`values-th`)**: Added live status summaries for Edge Glow, Shake Action, App Lock, Hidden Space, Notification Vault, App Timer & Focus Mode, Edge Sidebar, and App Drawer Tabs; translated 436 remaining Lawnchair settings strings into concise, natural Thai.

## [16.4.5] - 2026-12-11
### Fixed
- **Home Screen Flicker & Overlay Transitions:**
  - Smoothed **Edge Sidebar Handle** state transitions with hardware-accelerated alpha fades and eliminated redundant `DragLayer` `bringToFront()` / `layoutParams` relayouts on state changes and resume.
  - Eliminated 1-frame blank flashes on **Home Screen & App Drawer Compose Search Bars** (`LawnQsbLayout` & `AllAppsSearchInput`) by avoiding composition disposal during `onViewAttachedToWindow`.
  - Guarded `LawnchairScrimView` against zero-opacity division spikes and switched `FullScreenOverlayView` to animation-scoped `LAYER_TYPE_HARDWARE` (restored to `LAYER_TYPE_NONE` on completion).
- **App Drawer Bottom Custom Tab Bar Non-Overlapping Bounds:**
  - Constrained `AllAppsRecyclerView`, `ViewPager`, search results list, and `RecyclerViewFastScroller` to end cleanly (`8.dp` gap) above the bottom Custom Tab Bar so app icons and labels never scroll behind the capsule tab bar, while properly respecting `WindowInsets.navigationBars` and preserving Top placement behavior.

## [16.4.4] - 2026-12-10
### Improved
- **Edge Sidebar Smooth Animations & System Integration (`com.zzxxzzxxzx.zxlauncher.sidebar.*`)**:
  - Upgraded Quick Launch Pad open/close transitions to velocity-aware spring physics (`DampingRatioLowBouncy`, `StiffnessMediumLow`) with smooth scrim fade and staggered icon/shortcut entrance (`Scale 0.85f -> 1f` + `Fade 0f -> 1f`, `30ms` step) with fast collapse on close.
  - Upgraded Edge Handle micro-interactions (proportional drag expansion/brightening, threshold Haptic Feedback honoring settings, gentle idle fade) and `WindowInsets`-aware vertical positioning to avoid conflicting with Android's System Back Gesture.
  - Fixed Z-Index ordering so **Edge Glow** always renders behind the **Edge Sidebar Handle**.
  - Added **Smart Battery Saver** & Zero-Idle-Drain integration: automatically simplifies staggered animations to a lightweight Simple Fade in low-power mode and immediately stops all animations on `ACTION_SCREEN_OFF` or `ON_PAUSE`.

### Removed
- **Home Screen Layout Deck (Beta)**: Removed Deck layout UI, experimental toggle, and Deck manager logic to restore standard Lawnchair 16 Home Screen behavior while keeping **Layout Lock** and **Auto-Pack** intact.
- **Dock Style (Floating Pill & Multi-Page Dock)**: Removed `com.zzxxzzxxzx.zxlauncher.dock.*`, Dock Style settings/search entries, ProGuard rules, and `.zxbackup` dock style fields to restore standard Lawnchair 16 Hotseat and Workspace bottom padding.
- **App Drawer Layout Caddy (Beta)**: Removed Caddy layout toggle and auto-categorized drawer mode to restore standard Lawnchair 16 App Drawer layout while preserving **Custom Tabs** and **Show Scroll Bar**.
- **Custom Hide Search Bar Toggle**: Removed the custom App Drawer Hide Search Bar toggle and dynamic hiding overrides (retaining Lawnchair 16's standard Search settings) and restored clean `paddingTop` / `WindowInsets` alignment between Search Bar, Custom Tabs, and app icons.

## [16.4.3] - 2026-12-10
### Improved
- **100% Unified M3 Tonal Icon Containers Across Every Settings Screen**:
  - Enforced `40.dp` circular Material 3 Tonal Icon Containers (`secondaryContainer` / `onSecondaryContainer`) with automatic fallback icons across all base preference components (`PreferenceTemplate`, `M3PreferenceItem`, `M3SwitchPreference`, `MainSwitchPreference`, `SwitchPreference`, `FlagSwitchPreference`, `TwoTargetSwitchPreference`, `SliderPreference`, `ClickablePreference`, `ListPreference`, `TextPreference`, `NavigationActionPreference`, `FontPreference`, `ColorPreference`, `GestureHandlerPreference`, `OverlayHandlerPreference`) so every settings row aligns cleanly at `72.dp` from the start edge.
  - Added semantic Material Rounded icons to every preference row across all main and sub-settings screens (**Appearance & Effects**, **Home Screen**, **Dock**, **App Drawer**, **Folders**, **Gestures**, **Search**, **Smartspace**, **Quickstep**, **Predictions**, **Icon Settings**, **Home Screen Grid**, **App Lock**, **App Drawer Folders & Tabs**, **Auto Backup**, **Media & Notification Vault**, **Hidden Space**, **Effects**, **Experimental Features**, and **Debug Menu**).
- **Streamlined Edge Glow (3 Core Styles + Safe Fallback)**:
  - Focused Edge Glow on its 3 signature styles: **Ambient Bloom** (default), **Aurora Sweep**, and **Ripple Pulse**, removing extra styles (*Dual Comet Trail*, *Top & Bottom Horizon Glow*, *Corner Prism Bloom*, and *Side Wave Breathe*) for lighter rendering and cleaner settings.
  - Added safe deserialization fallback (`EdgeGlowStyleSerializer` & `ShakeActionTypeSerializer`) so any previously saved removed style automatically falls back to **Ambient Bloom** without crashing.
- **Upstream Sync**: Merged latest `LawnchairLauncher:16-dev` Quickstep and compatibility updates.

### Removed
- **Adaptive Landscape Grid**: Removed custom landscape/large-screen grid overrides and the App Drawer Landscape Navigation Rail to restore standard Lawnchair 16 rotation and layout behavior cleanly.
- **Circle to Search / Digital Assistant**: Removed `VoiceInteractionService`, `ZxAssistActivity`, `BIND_VOICE_INTERACTION` declarations, Gesture/Shake actions, and related settings/strings.
- **Background Blur & Contrast**: Removed `UniversalBlurController`, `AdaptiveTextContrastEngine`, Night Dimming, Live Blur Preview, and related settings/strings so Home Screen, App Drawer, Folders, and Smart App Vault use standard Lawnchair 16 rendering and text contrast.

## [16.4.2] - 2026-12-10
### Added
- **Reusable Material Design 3 Design System (`com.zzxxzzxxzx.zxlauncher.ui.m3.*`)**:
  - Added `M3SettingsScaffold`, `M3SettingsColumnScreen`, and `M3SettingsLazyColumnScreen` with edge-to-edge `LargeTopAppBar`/`TopAppBar` (`exitUntilCollapsedScrollBehavior`), `WindowInsets.safeDrawing`, `surfaceContainerLowest` surface, and centered responsive layout (`widthIn(max = 840.dp)`) for landscape phones, foldables, and tablets.
  - Added `M3PreferenceGroup` (`24.dp` expressive tonal cards), `M3PreferenceItem` (`40.dp` Tonal Icon Containers), `M3Switch` (thumb checkmark icon + haptics), `M3SegmentedSelector` (`SingleChoiceSegmentedButtonRow`), `M3FilterChipSelector`, `M3SliderControl` (capsule value badge), and `M3CapsuleSearchBar`.

### Improved
- **100% Material Design 3 (Material You / M3 Expressive) UI/UX Overhaul**:
  - Upgraded the **Settings Dashboard** (8 categories with tonal icon containers and capsule search bar), **Settings Search** (M3 result cards with category Breadcrumb Badges), **About** (Material You Expressive `primaryContainer` Hero Card with `AssistChip` version badge and grouped links/licenses), and **Crash Catcher** (Material 3 `errorContainer`/`onErrorContainer` styling).
  - Standardized all feature sub-screens and floating tools (**Edge Glow**, **Universal Blur**, **Protected Apps** with 4-way status FilterChips & per-app `ModalBottomSheet`, **Hidden Space** PIN/Decoy `ModalBottomSheet`, **Notification Vault**, **App Drawer Custom Tabs** with Top/Bottom segmented selector & M3 cards, **Adaptive Landscape Grid**, **Layout Profiles**, **Backup & Restore**, **Widgets**, **RAM Booster**, **Smart App Vault**, **Edge Sidebar**, **Tools & Digital Wellbeing**, and **Circle to Search**) to M3 components and `MaterialTheme.colorScheme.*` tokens with zero hardcoded UI colors.
  - **Legacy Lawnchair Preference Components & Screens Upgraded to Material 3**:
    - Upgraded `PreferenceGroup`, `PreferenceGroupItem`, `PreferenceTemplate`, `PreferenceScaffold`, `TopBar`, `PreferenceLayout`, `PreferenceSearchScaffold`, `TwoTabPreferenceLayout`, and `DividerColumn` to M3 Expressive `24.dp` tonal cards (`surfaceContainerLow`), `16.dp` group spacing, edge-to-edge `LargeTopAppBar`/`TopAppBar`, centered `840.dp` adaptive width, and removed heavy legacy dividers.
    - Upgraded `SwitchPreference`, `TwoTargetSwitchPreference`, and `MainSwitchPreference` to standard M3 `Switch` (with `Icons.Rounded.Check` thumb icon when checked), `SliderPreference` to full-height M3 `Slider` with capsule value badge (`surfaceContainerHighest`) and optional reset button, `ListPreference`/`GestureHandlerPreference`/`OverlayHandlerPreference` to M3 `ModalBottomSheet` (`28.dp` top radius, drag handle, `surfaceContainerLow`, selectable highlight rows), `NavigationActionPreference`/`ClickablePreference`/`PreferenceCategory` with trailing chevrons, and all `AlertDialog`s to `28.dp` `surfaceContainerHigh`.
    - Harmonized **Theme Selection** (`SingleChoiceSegmentedButtonRow` with Light/Dark/System icons), **Accent Color & Swatch Picker** (segmented tabs & M3 `2.dp` `primary` selectable surfaces), **Icon Pack & Icon Shape Pickers**, **Font Selection**, **Gesture App Picker** (upgraded with M3 capsule `PreferenceSearchScaffold` live filtering), and **Settings Dashboard** warning banners.
  - Added R8/ProGuard keep rules for `com.zzxxzzxxzx.zxlauncher.ui.m3.**` in `proguard.pro` and `proguard.flags` and synced English/Thai localizations.

## [16.4.1] - 2026-12-10
### Added
- **2 New Edge Glow Styles (Now 7 Styles Total)**:
  - **Corner Prism Bloom (แสงมุมจอสี่ทิศ)**: Multi-layer radial prism blooms (`RadialGradient` + `BlurMaskFilter` + `BlendMode.SCREEN`/`PLUS`) radiating from all 4 hardware rounded corners (`WindowInsets.getRoundedCorner()`) with smooth Cubic Ease-In-Out clockwise expansion and color rotation, keeping edge midpoints clear.
  - **Side Wave Breathe (คลื่นแสงหายใจข้างจอ)**: Soft feathered light waves strictly along the left and right edges (leaving top and bottom clean) using Organic Sine Wave interpolation so left and right focal brightness glide in opposing vertical directions with silky fading tails.

### Improved
- **Edge Glow Settings & Live Preview**:
  - Synchronized both new styles in the Settings **Live Preview** across all color modes (System Dynamic, 6 Presets, Custom Solid, and Custom Gradient) with localized descriptions for every style in English and Thai (`res/values-th/strings.xml`).
  - Hardened R8/ProGuard enum keep rules for `com.zzxxzzxxzx.zxlauncher.effects.*` in `proguard.pro` and `proguard.flags`.

## [16.4.0] - 2026-12-10
### Added
- **Universal Background Blur & Adaptive Text Contrast Engine**:
  - New centralized `UniversalBlurController` under **Appearance & Effects → Background Blur & Contrast** using hardware-accelerated `RenderEffect.createBlurEffect(..., Shader.TileMode.CLAMP)` (Android 12+) with **Cubic Ease-In-Out** interpolation tied to App Drawer swipe progress, Folder transitions, and Smart App Vault Glassmorphism.
  - Per-context blur sliders for **Home Screen (0–100%)**, **App Drawer (0–100%)**, and **Folders & Smart App Vault (0–100%)**, plus **Smart Night Dimming (0–70%)** with an OLED anti-banding dithered scrim and **Auto-Dim in Dark Mode** toggle.
  - **Adaptive Text Contrast Engine** observing `WallpaperManager.OnColorsChangedListener` to compute net post-blur/post-dim luminance and automatically switch app labels, clock, and drawer/folder text between bright white and deep ink with a **Dynamic Soft Text Scrim**.
  - Interactive **Live Blur & Contrast Preview** card at the top of the settings page with user wallpaper preview (plus scenic palette fallback), simulated clock/app icons/folders, and **Home Screen / App Drawer / Folder / Night Mode** mode switcher.
  - Zero-Idle-Drain lifecycle: releases `RenderEffect`, window blur, animators, and wallpaper listeners immediately on `ON_PAUSE`, `ACTION_SCREEN_OFF`, or when **Smart Battery Saver** is active.
- **Upgraded In-App Updater & APK Signature Verification**:
  - Automatic update importance badges (*Recommended Update*, *Important Fix*, *Pre-release*), APK file size & localized release date metadata, and structured **Added / Improved / Fixed** release notes inside the About page.
  - Pre-install **APK Integrity & Signature Verification** via `PackageManager.getPackageArchiveInfo()` and SHA-256 `MessageDigest`—verifying package ID (`com.zzxxzzxxzx.zxlauncher`), version code, and signing certificate match before displaying a **"Verified"** badge and launching installation (automatically deleting corrupted or mismatched files).
- **Permission & Privacy Audit**:
  - New on-demand **Permission & Privacy Audit** tool under **Privacy & Security** that scans installed apps via `PackageManager` (with zero background drain) and groups apps granted sensitive permissions: **Location (GPS)**, **Camera**, **Microphone**, **Contacts**, and **Install Unknown Apps**.
  - Includes one-tap **Add to Protected Apps** (immediately locks & hides the app) and **Manage Permissions** (opens Android App Info directly) shortcuts for every listed app.
- **Adaptive Landscape & Large-Screen Mode**:
  - New **Adaptive Landscape Grid** settings under **Home Screen** allowing independent columns, rows, dock icon counts, and icon sizes for **Portrait** vs. **Landscape / Tablets / External Displays (`600dp+`)**, with automatic orientation switching that respects `WindowInsets` and Display Cutouts.
  - Automatic **Landscape Navigation Rail** in the App Drawer that moves Custom Tabs to a Material 3 side rail in landscape mode to maximize vertical app grid space without overlapping the status bar.
- **Web App Shortcuts & Quick Pinning**:
  - New **Web Apps** tab and **Pin as Web App** quick action on saved links inside **Smart App Vault** (and directly from **Tools & Digital Wellbeing**).
  - Customize shortcut label, URL, auto-fetched site Favicon or preset icon/background color, and opening mode (**Custom Tabs**, **System Default**, or a specific installed browser).
  - Pin directly to the Home Screen via `ShortcutManagerCompat.requestPinShortcut()` (with graceful fallback guidance) and organize Web Apps inside **App Drawer Custom Tabs** to launch alongside regular apps.

### Improved
- **Ultra-Smooth Edge Glow Upgrade (All 5 Styles)**:
  - Wrapped every Edge Glow style in a seamless **600ms Cubic Ease-In** fade-in and **800ms Cubic Ease-Out** fade-out lifecycle envelope.
  - **Aurora Sweep**: Upgraded to a C1-continuous periodic cosine-blended `SweepGradient` ring so the `360° → 0°` wrap is completely seamless with zero visible seam line.
  - **Dual Comet Trail**: Added 14-segment **Multi-Stop Gaussian Alpha Falloff** (`0.0 → 0.25 → 0.85 → 1.0 → 0.85 → 0.25 → 0.0`), constant arc-length velocity via `PathMeasure` across straight edges and physical 4-corner radii (`WindowInsets.getRoundedCorner()`), and a soft radial head flare.
  - **Ambient Bloom, Top & Bottom Horizon Glow & Ripple Pulse**: Upgraded to **Dual-Layer Bloom** (crisp luminous core + wide atmospheric aura) with organic harmonic sine & damped-spring wave modulation, synchronized with the Settings live preview.
- **Accessibility & TalkBack Polish**:
  - Audited and refined `contentDescription` and TalkBack semantics across all 9 Native Widgets and Settings screens (eliminating duplicate announcements and adding clear action labels).
  - Added system **High Contrast** border enhancement (`AccessibilityUtils`) and **FontScale** responsive layouts so action buttons stack cleanly at large text sizes.

### Removed
- **Expanded Folder Mode (2x2 / 3x3)**: Removed the expanded 2x2 and 3x3 Home Screen folder grid overlay and related storage/settings to keep the Home Screen clean, simple, and stable (standard Lawnchair 16 folders and **Auto-Group Apps to Folder** remain intact).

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
