<p align="center">
  <img src="ic_launcher_home-playstore.png" alt="ZX Launcher Logo" width="128" height="128" />
</p>

<h1 align="center">ZX Launcher</h1>

<p align="center">
  <strong>A modern, minimalist, and feature-rich Android launcher built on Lawnchair 16 (<code>16-dev</code>) &amp; AOSP Launcher3.</strong><br />
  <em>ลอนเชอร์ Android สไตล์มินิมอลที่ครบเครื่องทั้งความสวยงาม ประสิทธิภาพ ความเป็นส่วนตัว และสุขภาพดิจิทัล พัฒนาต่อยอดจาก Lawnchair 16</em>
</p>

<p align="center">
  <a href="https://zzxxzzxxzx.github.io/ZX-Launcher-Web/">
    <img src="https://img.shields.io/badge/Website-ZX%20Launcher-1E90FF?style=for-the-badge&logo=githubpages&logoColor=white" alt="ZX Launcher Website" />
  </a>
  <a href="https://github.com/zzxxzzxxzx/ZX-Launcher/releases">
    <img src="https://img.shields.io/badge/Version-v16.7.3%20Pre--release-F59E0B?style=for-the-badge" alt="Version v16.7.3 Pre-release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Base-Lawnchair%2016--dev-0B0F19?style=for-the-badge" alt="Lawnchair 16-dev" />
  <a href="LICENSE.txt">
    <img src="https://img.shields.io/badge/License-Apache%202.0-blue?style=for-the-badge" alt="Apache 2.0" />
  </a>
</p>

<p align="center">
  <a href="https://zzxxzzxxzx.github.io/ZX-Launcher-Web/">Website</a> •
  <a href="#whats-new-in-v1673--มีอะไรใหม่ใน-v1673">What's New</a> •
  <a href="#highlights--features--จุดเด่นและฟีเจอร์หลัก">Features</a> •
  <a href="#installation--permissions--การติดตั้งและการขอสิทธิ์">Installation &amp; Permissions</a> •
  <a href="#building-from-source--การคอมไพล์จากซอร์สโค้ด">Build</a> •
  <a href="CHANGELOG.md">Changelog</a>
</p>

---

## What's New in v16.7.3 / มีอะไรใหม่ใน v16.7.3

- **Backup & Restore Fixes:** Fixed portrait scrolling and keyboard overlap on **Create Backup** and **Restore Backup** (with encryption inputs & visible loading spinners), switched Backup/Nova navigation URIs to URL-safe Base64, refreshed wallpaper permission on resume, and hid blank 1×1 placeholder previews for Auto-Backups and Layout Profiles.
- **Safer Restore & Auto-Backup Reliability:** Validated staged `launcher.db` before replacing live databases, guaranteed decrypted cache cleanup on exit/failure, published new Auto-Backup files (`IS_PENDING = 0`) before removing prior same-day snapshots, kept manual **Back Up Now** running if you leave Settings, and displayed failed Auto-Backup error messages inline.
- **Layout Profiles Polish:** Prevented long profile names from clipping the **Active** badge, kept profile cards visible while actions run, hardened rename/delete/switch error handling, and added 5 synchronized EN/TH backup strings.

### Previously in v16.7.2 / ก่อนหน้านี้ใน v16.7.2

- **Launcher-Wide Glass & Blur (Upstream Lawnchair `#7809`):** Adopted Lawnchair's full frosted **Glass & blur** system (**Standard** & **Liquid glass**, blur radius, max opacity cap, optional fine grain texture, per-surface toggles, in-app wallpaper blur fallback, and optional **Shizuku** live wallpaper capture fallback), replacing ZX's duplicate Background Blur while staying synced with **Preset Modes**, **Onboarding**, **Command Palette**, `.zxbackup`, and `.zxpreset`.
- **Hide Private Space Apps in Search (`#7802`):** Added a Drawer Search setting to hide Private Space apps in search results, working alongside ZX Launcher's **Hidden Space** and **App Lock** filters.
- **Upstream Lawnchair `16-dev` Sync (43 commits):** Integrated stability, widget lifecycle, prediction, folder, popup, gesture, Gradle, and Crowdin fixes (`1ca9f981d8` → `b8504b85a5`), added 42 synchronized Thai (`values-th`) translations, mirrored upstream ProGuard rules into `proguard.flags`, and ensured `Glass & blur` updates from Presets/Backup run safely on `Dispatchers.Main`.

### Previously in v16.7.1 / ก่อนหน้านี้ใน v16.7.1

- **Settings UI Reorganization & Cleanup:** Grouped the Settings Dashboard into 3 labeled Material 3 Expressive sections (**Personalization**, **Controls & Privacy**, **System**), moved **Setup Wizard** to the overflow menu, standardized chevron indicators (`showChevron`) and divider insets, clarified overlapping section headings (`General`, `Appearance`, `Notification Vault & Digest`, `Hidden apps in drawer`), and updated expanded-screen two-pane navigation to start on **Home Screen**.
- **Removed Dead, Phantom & Duplicate Entries:** Removed unused `DummyPreference` / `Dummy` route, dead upstream Live Information toggles and sync calls, no-op Debug Menu entry, stale descriptions (`Circle to Search`, `Scrolling style`), and duplicate shortcuts across Home Screen, Gestures, Privacy & Security, App Lock, Preset Modes, ZX Tools, and App Wellbeing while keeping all `zxlauncher://settings/...` deep links intact.
- **Cleaner Settings Search:** Merged 6 duplicate search entries while preserving all English & Thai keywords, fixed category badges, and gated **Quickstep / Recents** in both Gestures and Settings Search when recents integration is unavailable.
- **Local App Search Toggle (`searchResultApps`):** Wired `PreferenceManager.searchResultApps` into `LawnchairLocalSearchAlgorithm.doSearch` so disabling app results in Drawer Search settings takes effect properly.

### Previously in v16.7.0 / ก่อนหน้านี้ใน v16.7.0

- **Material 3 Expressive Widget Overhaul (All 13 Widgets):** Full Dynamic Color tokens, 5 selectable M3 surface styles (**Surface Tonal**, **Primary Tonal**, **Secondary Tonal**, **Tertiary Tonal**, **Outlined Glass**) globally and per widget, 12-lobe scalloped Analog Clock, semantic progress/chip/ripple drawables, and **ZX Smart Stack 8-in-1** (adding **Habit & Countdown** and **Focus Timer**, custom card enable/reorder, and Focus Timer priority).
- **Focus Session / Deep Work Timer:** Dedicated foreground timer (`15m` / `25m` / `45m` / `60m` / Custom), Quick Settings Tile, live Edge Sidebar tile, notification shielding counter, Weekly Usage Insights Focus Minutes card, and `.zxbackup` coverage.
- **ZX Smart Routines 2.0:** Added **Bluetooth Audio Connected** & **Manual** triggers, automatic **Home Layout Profile** switching, pre-routine state snapshot/restore, and **Smart Routine** Quick Settings Tile.
- **Quick Command Palette 2.0:** Inline EN/TH actions (`note`/`จด`, `todo`/`งาน`, `focus <m>`, `mode`, `profile`, `routine`, `habit`, `import`), Clipboard History search, async pinned App Shortcuts search, and Custom Aliases chips + editor.
- **Scheduled Notification Digest:** Opt-in batched notification delivery with time slots, searchable app picker, **Deliver Now**, and Digest Batch history in Notification Vault (zero idle drain when disabled).
- **Shareable Preset Recipes & Offline QR (`ZXP1_` / `.zxpreset`):** Expanded pure-Kotlin QR generator (ISO/IEC 18004 EC-L Versions 1–14), `zxlauncher://import-preset` deep links & `.zxpreset` import preview (**Apply** / **Save Only**), and QR Share / Import synced with the web Preset Studio.
- **Icon Swipe Actions Hub & 5 Extended Gestures:** Centralized per-icon Swipe Up/Down hub reusing Lawnchair's native gesture store plus `OpenHiddenSpace`, `ToggleFocusSession`, `TriggerPanicLock`, `ToggleFlashlight`, and `OpenSmartRoutines`.
- **Localization, Safety & CI Quality Gates:** 111 new synchronized EN/TH strings, synced `proguard.pro` / `proguard.flags`, automated `scripts/validate_zx_quality.py` CI checks, and 10 JVM unit test suites.

### Previously in v16.6.0 / ก่อนหน้านี้ใน v16.6.0

- **Mindful Launch:** Optional breathing pause (`3s` / `5s` / `8s` / `10s`) before opening selected distracting apps, with a daily open counter, usage summary, and **5 min** / **15 min** temporary passes.
- **ZX Smart Routines:** Zero-idle-drain automation by time window (including overnight schedules), charging state, or low battery to switch **Preset Modes**, **Focus Mode**, and **Mindful Launch** automatically.
- **Upgraded Quick Command Palette & Triggers:** Percentage & bill-split math, offline reference currency conversion, EN/TH quick actions (`timer`, `alarm`, `wifi`, `bt`, `dnd`, `battery`, `display`, `routine`, `mindful`, `setup`), Pinned & Recent chips, `OpenCommandPalette` gesture, and a **Search Pill opens Command Palette** toggle.
- **ZX Smart Stack Widget (Now 13 Widgets):** All-in-one card cycling through Glance, Now Playing, Battery, Screen Time, Calendar, and Quick Note with optional **Smart Context** auto-switching.
- **First-Run Setup Wizard & Unit Tests:** 4-step Material 3 Expressive onboarding wizard plus 6 JVM JUnit 4 test suites running automatically on CI.
- **Performance, Power & Motion Polish:** Draw-phase `expressivePressMorph`, lifecycle/battery-aware `expressiveBreathe`, cached blur/Edge Glow pipelines, smoother Popup open springs, background cold-start init, adaptive `AppIconCache.trimToHalf()`, and debounced screen-on widget refreshes.
- **Upstream Lawnchair `16-dev` Sync:** Merged 16 upstream commits (search icon tap fix, stale drawer folder key recovery, folder redraw fix, unreadable wallpaper cleanup, `BlendModeCompat` submodule, and DB cleanup hardening).

### Previously in v16.5.2 / ก่อนหน้านี้ใน v16.5.2

- **Upstream Lawnchair `16-dev` Sync:** Synced 16 upstream commits while prioritizing ZX Launcher features, branding, and optimizations, plus updated `androidx-core-ktx`, `androidx-activity-compose`, `protobuf`, `error_prone_annotations`, and `platform_frameworks_libs_systemui`.
- **Themed Icons Priority Control:** Reorderable source priority (**Icons from supported apps** vs. **Themed icon pack**) with backported monochrome/calendar/clock themed icons for Android 12L and below, preserving ZX Launcher's M3 Expressive icons and theme-switch cache optimization.
- **Folder Cover Mode Dialog & Animations:** Dedicated Customize Folder dialog with an inline Cover Mode toggle and smoother counter-scaled cover icon open/close animations.
- **Folder, Drawer & Backup Fixes:** Fixed empty folder preview crashes, restored notification dots inside opened App Drawer folders, cleaned up Tilt to Switch Pages, added Room `AppDatabase.checkpoint()` before backup zip creation, and synced Thai (`values-th`) translations.

### Previously in v16.5.1 / ก่อนหน้านี้ใน v16.5.1

- **Security Hardening:** Fail-closed APK verification, HTTPS GitHub allowlist & redirect checks, encrypted Notification Vault (AES-256-GCM), `.zxbackup` v2 streaming crypto with full-header AAD, unified `ZxSecurityGate` (`FLAG_SECURE` + auto relock on stop / screen off / Panic Lock), stricter WebApp URL/IP validation, and non-exported internal widget/activity receivers.
- **Stability & Bug Fixes:** Fixed DST loop in Weekly Usage Insights, main-thread wallpaper `runBlocking`, Home Auto-Pack/Group synchronization, Caffeine service lifecycle, Now Playing hardware-bitmap art & click bindings, Quick Launch Pad torch camera filtering & bounds, and AOSP/Quickstep null-safety + App Lock checks.
- **Performance, UI & Accessibility:** Singleton motion & high-contrast observers, proper `AppIconCache` invalidation, lazy Protected Apps list, 44–48dp touch targets & TalkBack labels across M3 controls/widgets, and removed legacy nightly updater code.
- **Complete Thai Localization (`values-th`):** Consolidated & removed legacy `values-th-rTH`, fixed typos, added 40 missing Thai translations + 7 plurals, and localized widget preview layouts.

### Previously in v16.5.0 / ก่อนหน้านี้ใน v16.5.0

- **Quick Command Palette:** Instant calculator & unit converter (English/Thai) plus unified search across apps, Web Apps, notes, snippets, and launcher commands — open it from the Edge Sidebar, a Quick Settings Tile, or Tools.
- **Snippets & Offline QR Share:** Pinned Snippets in Smart App Vault (optional biometric lock) and pure-Kotlin offline QR Codes for text, links, notes, and Web Apps.
- **3 New Widgets:** Screen Time & Focus, Habit & Countdown, and Now Playing (now 12 native widgets).
- **Encrypted `.zxbackup`, Security Log & Panic Lock:** AES-256-GCM password-protected backups, a local log of failed unlock attempts, and one-tap Panic Lock from a Quick Settings Tile, Edge Sidebar, Shake, or Command Palette.
- **One-Tap Preset Modes & Smarter Edge Glow:** Balanced / Minimalist / Expressive Neon / Ultra Battery presets (plus your own), battery-reactive charging glow, and a one-shot glow on incoming notifications.

### Previously in v16.4.9 / ก่อนหน้านี้ใน v16.4.9

- **Complete Material 3 Expressive UI & Animation Overhaul:** Upgraded the entire app to full **Material 3 Expressive** with organic spring physics (`ZXMotionSpecs`), spring + depth-scale Settings navigation, `28.dp` expressive card clusters, shape-morphing tonal icons & chips, rolling value pills on Sliders & RAM Booster, morphing `MainSwitchPreference` banners, modal bottom-sheet depth scaling, rotating About Hero aura, spring-growing Weekly Usage bar chart, animated Hidden Space PIN dots, spring-filtered Settings Search, elastic App Drawer tab pill, and AndroidX `SpringAnimation` physics on Home Screen popups & Edge Sidebar handle.
- **Hardened Privacy, Complete `.zxbackup` & Smart Vault Widget Sync:** Upgraded Hidden Space PIN hashing to salted **PBKDF2-HMAC-SHA256** (with seamless migration & failed-attempt cooldown), completed `.zxbackup` coverage across all ZX Launcher stores (including Web Apps, Motion/Haptics, Smart Battery Saver, Auto-Backup & Quick Settings Tiles), eliminated main-thread `runBlocking` in Quick Note widgets, and added two-way syncing between **Quick Note Widget** and **Smart App Vault** notes & to-dos.
- **Slide-Up Background Blur Controls:** Adjust App Drawer / slide-up workspace blur (`0%–100%` intensity slider, toggle, and Reset to Default) under **Appearance & Effects** via a single-pass `DepthController` pipeline with automatic **Smart Battery Saver** pause, English/Thai localization, Settings Search, and `.zxbackup` support.
- **Faster Dark/Light Mode Switching & Dual-Theme Icon Cache:** Preserves non-themed icon caches across Light/Dark switches, coalesces rapid theme/overlay/wallpaper callbacks (`100ms` debounce), keeps side-by-side Light/Dark Compose icon cache keys (`:n` / `:l` / `:d`), and prevents search bar disappearing on theme recreation.
- **Custom Tabs New App Handling & Uninstall Auto-Cleanup:** Choose between **Uncategorized Queue** and **Auto-Assign** for newly installed apps, paired with zero-idle-drain uninstall cleanup via `LauncherApps.Callback`, Hidden Space exclusion, and non-overlapping bottom tab bar bounds.
- **Quick Settings Tiles & Caffeine:** Access **Caffeine** (keep screen awake with configurable durations & auto-off on screen lock), **Focus Mode**, **Smart App Vault**, and **RAM Booster** directly from Android's Quick Settings panel from any app.

> See [CHANGELOG.md](CHANGELOG.md) for the complete version history.

---

## Highlights & Features / จุดเด่นและฟีเจอร์หลัก

### 1. Minimalist Visual Identity & Dynamic Theme / เอกลักษณ์มินิมอลและธีมสีระบบ
- **Adaptive & Monochrome Icon:** Clean **ZX** vector icon with Android 13+ Themed Icons support.
- **Material You (`MaterialTheme.colorScheme`):** Seamlessly adapts to your wallpaper's Dynamic Color on Android 12+, with **Sky Blue (`#1E90FF`)** and **Deep Navy (`#0B0F19`)** as the signature default palette.
- **Isolated Package (`com.zzxxzzxxzx.zxlauncher`):** Uses `zxlauncher://settings` deep links so it can be installed safely alongside Lawnchair.
- **Streamlined 8-Category Settings:** Organized into **Home Screen**, **App Drawer**, **Appearance & Effects**, **Privacy & Security**, **Tools & Digital Wellbeing**, **Gestures & Actions**, **Backup & Restore**, and **About** with built-in English & Thai search.
- **รองรับภาษาไทยเต็มรูปแบบ:** แปลเมนูการตั้งค่า วิดเจ็ต และเครื่องมือทั้งหมดเป็นภาษาไทย (`res/values-th/strings.xml`).

### 2. Native Widget Suite (13 Widgets) / ชุดวิดเจ็ตในตัว 13 รูปแบบ
Lightweight, Material You-themed widgets with configurable transparency, TalkBack labels, and battery-aware updates:

| # | Widget | คำอธิบาย |
| :-: | :--- | :--- |
| 1 | **Minimal Glance** | นาฬิกา วันที่ และสถานะแบตเตอรี่สไตล์มินิมอล |
| 2 | **Vertical Clock** | นาฬิกาแนวตั้งขนาดใหญ่คมชัด |
| 3 | **Analog Clock** | นาฬิกาเข็มสไตล์โมเดิร์น |
| 4 | **Battery Gauge** | เกจวัดระดับแบตเตอรี่แบบเห็นชัดทันที |
| 5 | **Calendar Card** | การ์ดปฏิทินและวันที่ประจำวัน |
| 6 | **Quick Note** | วิดเจ็ตจดโน้ตด่วนบนหน้าจอหลัก |
| 7 | **Quick Toggles** | ปุ่มลัดสลับการตั้งค่าด่วนพร้อมแรงสั่นตอบสนอง |
| 8 | **Search Pill** | แถบค้นหาทรงแคปซูลมินิมอล |
| 9 | **System Monitor** | แสดงสถานะทรัพยากรเครื่องบนหน้าโฮม |
| 10 | **Screen Time & Focus** | เวลาหน้าจอวันนี้ แอปยอดนิยม และสวิตช์โหมดโฟกัส |
| 11 | **Habit & Countdown** | เช็กอินนิสัยประจำวันหรือนับถอยหลังวันสำคัญ |
| 12 | **Now Playing** | ควบคุมเพลงพร้อมปกอัลบั้ม |
| 13 | **ZX Smart Stack** | รวม 8 การ์ด (Glance, เพลง, แบตเตอรี่, เวลาหน้าจอ, ปฏิทิน, โน้ต, นิสัย และโฟกัส) เลือกเปิด/เรียงลำดับได้ พร้อม 5 สไตล์พื้นผิว Material 3 |

### 3. Privacy, Security & Digital Wellbeing / ความเป็นส่วนตัวและสุขภาพดิจิทัล
- **Permission & Privacy Audit:** On-demand scanner (zero background drain) listing installed apps granted sensitive permissions (**Location**, **Camera**, **Microphone**, **Contacts**, **Install Unknown Apps**) with one-tap **Add to Protected Apps** and **Manage Permissions** shortcuts.
- **Unified Protected Apps Hub:** Biometric/PIN-gated screen combining **Require Authentication (App Lock)**, **Hide from Drawer & Search (Hidden Space)**, and **Hide & Archive Notifications (Notification Vault)** per app in one place.
- **Biometric App Lock:** Lock apps with fingerprint, face, or device PIN/pattern with configurable re-lock timeout, search hiding, and notification suppression.
- **Hidden Space & Decoy Mode:** Hide sensitive apps from App Drawer, Custom Tabs, Predictions, and Search; unlock via Secret Code, Edge Sidebar, or Biometrics, with an optional **Decoy PIN** opening a separate decoy space.
- **Notification Vault & Quiet Mode:** Securely archive notifications from locked and Focus Mode apps (up to 100 latest) behind Biometric authentication—disabled by default with zero background wakeups when off.
- **Mindful Launch, App Usage Timer, Focus Mode & Weekly Insights:** Breathing pause before opening distracting apps, daily and 7-day screen time via `UsageStatsManager` with an interactive weekly `Canvas` bar chart, top 5 most-used apps, daily screen unlocks, per-app daily quotas, and **Focus Mode**.
- **ZX Smart Routines & First-Run Setup Wizard:** Automatic schedule/charging/low-battery switching for Preset Modes, Focus Mode, and Mindful Launch with zero idle drain, plus a 30-second M3 Expressive setup wizard.
- **สรุปภาษาไทย:** ตรวจสอบสิทธิ์แอปที่อ่อนไหว ปกป้องแอปส่วนตัวด้วยพื้นที่ลับพร้อมรหัสหลอก เก็บประวัติแจ้งเตือนแอปที่ล็อก และดูกราฟเวลาใช้งานย้อนหลัง 7 วันพร้อมตั้งโควต้ารายวันและโหมดโฟกัส

### 4. Smart Organization & Workspace / จัดระเบียบหน้าจอและลิ้นชักแอปอัจฉริยะ
- **App Drawer Custom Tabs, Auto-Categorize & Lifecycle Sync:** Organize apps into top or bottom custom tabs with an Expressive Spring sliding pill indicator, freely reorder tabs (keeping **All** pinned first), auto-categorize installed apps via `ApplicationInfo.category`, handle newly installed apps via **Uncategorized Queue** or **Auto-Assign**, and automatically prune uninstalled apps while keeping empty tabs intact.
- **Auto-Group Apps to Folder:** Automatically group standalone Home Screen apps into categorized folders without duplicates while keeping standard Lawnchair 16 folders clean and stable.
- **Desktop Layout Lock & Auto-Pack Icons:** Prevent accidental icon dragging or widget removal with toast feedback, and auto-pack Home Screen icons to remove empty gaps while preserving widgets.
- **สรุปภาษาไทย:** จัดหมวดหมู่แอปและรวมกลุ่มลงโฟลเดอร์อัตโนมัติ พร้อมสวิตช์ล็อกผังหน้าจอและปุ่มจัดเรียงไอคอนชิดขอบ

### 5. Productivity & Performance Tools / เครื่องมือเพิ่มประสิทธิภาพและการทำงานด่วน
- **Edge Sidebar & Quick Launch Pad:** Translucent edge handle on the Home Screen (with Android back-gesture exclusion) opening a spring-animated Quick Launch Pad for favorite apps, Flashlight, Smart App Vault, RAM Booster, and Notification Vault.
- **Smart App Vault & Web App Shortcuts:** Floating Material 3 bottom sheet for recent clipboard items (skipping sensitive passwords/OTPs on Android 13+), **Web Apps** (auto Favicon, custom icon/color, Custom Tabs or browser choice, Home Screen pinning via `ShortcutManagerCompat`, and App Drawer Custom Tab integration), quick notes/to-dos, and Notification Vault.
- **RAM & Storage Booster:** Compact on-demand pop-up dashboard displaying RAM usage, free internal storage, and battery temperature (`ActivityManager.MemoryInfo` & `BatteryManager`) with one-tap background process cleanup and zero polling drain.
- **Quick Settings Tiles & Caffeine:** System Quick Settings tiles for **Caffeine** (customizable duration cycle with silent `specialUse` foreground service and auto-off on screen lock), **Focus Mode**, **Smart App Vault**, and **RAM Booster** (on-demand free RAM readout) with one-tap Android 13+ tile addition under **Tools & Digital Wellbeing**.
- **สรุปภาษาไทย:** แถบขอบหน้าจอสำหรับเรียกแอปและเครื่องมือด่วน กล่องรวมคลิปบอร์ด/โน้ต/เว็บแอปที่ปักหมุดขึ้นหน้าโฮมได้ เครื่องมือเช็ก RAM/พื้นที่จัดเก็บแบบไม่รันเบื้องหลัง และชุดปุ่มลัดแถบแจ้งเตือน (เปิดจอค้างไว้ โหมดโฟกัส แผงเก็บข้อความ และเร่งความเร็วเครื่อง)

### 6. Signature Effects, Expressive Motion & Smart Power / ลูกเล่นแสง แอนิเมชัน และประหยัดพลังงาน
- **Ultra-Smooth Edge Glow (3 Core Styles):** True edge-to-edge Dual-Layer Bloom matching physical 4-corner screen radii (`WindowInsets.getRoundedCorner()`) with 600ms/800ms Cubic Ease-In-Out transitions across **Ambient Bloom** (default), **Aurora Sweep**, and **Ripple Pulse**, plus 6 presets, System Dynamic color, Custom Solid / 2–3 Stop Gradient picker, and Live Preview.
- **Material 3 Expressive Motion & Haptics:** Fluid spring physics (`ZXMotionSpecs`) and Android 14–17 standard tactile haptics (`ZXHaptics`) across Custom Tabs, Edge Sidebar, Smart App Vault, Notification Vault, Hidden Space, and Quick Toggles Widget—respecting system vibration settings and toggleable in **Appearance & Effects**.
- **Zero-Idle-Drain & Smart Battery Saver Mode:** Dynamically detaches visual layers and sensors when idle or screen-off; below 20% battery or during system Battery Saver, automatically pauses Edge Glow and switches all 13 widgets to **Screen-On Only** refresh until charging or ≥ 20%.
- **Shake to Action:** Battery-safe Home Screen shake detection (Flashlight, Camera, Lock Screen, or Jump to First Page).
- **สรุปภาษาไทย:** แสงขอบจอ 3 สไตล์หลัก (**แสงฟุ้งนุ่มรอบจอ**, **คลื่นแสงหมุนวน**, **แสงกะพริบตามจังหวะ**) แอนิเมชันสปริงพร้อมแรงสั่นแบบ Material 3 Expressive โหมดประหยัดแบตอัตโนมัติ และเขย่าเครื่องสั่งงานด่วน

### 7. Backup, Reliability, Accessibility & Updates / ระบบสำรองข้อมูล ความเสถียร และการอัปเดต
- **`.zxbackup`, Layout Profiles & Auto-Backup Scheduler:** Export and restore Home layout, Dock, Preferences, App Drawer Custom Tabs, Biometric App Lock, and ZX feature configs with a preview summary; switch between saved **Home Layout Profiles**; and schedule daily or weekly auto-backups to `Downloads` (`ZXLauncher_AutoBackup_YYYYMMDD.zxbackup`), retaining the 3 latest snapshots.
- **In-App GitHub Updater & SHA-256 Verification:** View categorized release notes, importance badges, release date, and APK size inside **About**, with automatic pre-install package ID, version, and signing certificate (SHA-256) verification.
- **Accessibility & TalkBack Polish:** Meaningful TalkBack labels across all 13 widgets and Settings screens, High Contrast outline adaptation, and responsive `FontScale` layouts.
- **Crash Catcher:** Built-in `CrashActivity` that captures stack traces for easy copying and one-tap launcher recovery.
- **สรุปภาษาไทย:** สำรองและกู้คืนข้อมูลครบชุดพร้อมตารางสำรองอัตโนมัติ สลับโปรไฟล์หน้าโฮมได้ อัปเดตแอปจาก GitHub พร้อมตรวจลายเซ็น APK อัตโนมัติ รองรับ TalkBack และมีหน้าจอกู้คืนเมื่อแอปขัดข้อง

---

## Installation & Permissions / การติดตั้งและการขอสิทธิ์

### Installation / ขั้นตอนการติดตั้ง
1. Download the latest **`ZXLauncher.16.apk`** from the [GitHub Releases](https://github.com/zzxxzzxxzx/ZX-Launcher/releases) page.
2. Install the APK on your device (**Android 8.0 / API 26 or higher**).
3. Open **Settings → Apps → Default apps → Home app** and select **ZX Launcher**.
4. *(Optional)* Grant only the permissions needed for the advanced features you choose to enable.

### Permissions Overview / ตารางสิทธิ์ที่ใช้งานและเหตุผล

| Permission / Feature | Purpose (EN) | วัตถุประสงค์ (TH) | Required? |
| :--- | :--- | :--- | :--- |
| **Usage Access (`PACKAGE_USAGE_STATS`)** | Measure daily & 7-day app usage for **App Usage Timer, Insights & Focus Mode** | นับเวลาใช้งานแอปรายวัน/รายสัปดาห์สำหรับตัวจับเวลาและโหมดโฟกัส | Optional / เฉพาะเมื่อใช้งาน |
| **Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`)** | Archive & hide notifications for **Notification Vault & Quiet Mode** (disabled by default) | ซ่อนและเก็บประวัติแจ้งเตือนของแอปที่ล็อกหรืออยู่ในโหมดโฟกัส (ปิดไว้เป็นค่าเริ่มต้น) | Optional / เฉพาะเมื่อใช้งาน |
| **Install Unknown Apps (`REQUEST_INSTALL_PACKAGES`)** | Install verified updates downloaded via **In-App GitHub Updater** | ติดตั้งไฟล์อัปเดตที่ตรวจสอบแล้วจาก GitHub Releases ภายในแอป | Optional / เฉพาะเมื่อใช้งาน |
| **Biometrics / Device Credential** | Authenticate **Protected Apps, App Lock, Hidden Space & Notification Vault** | ยืนยันตัวตนด้วยลายนิ้วมือ/ใบหน้า/รหัสเครื่องเพื่อปลดล็อกแอปและพื้นที่ลับ | Optional / เฉพาะเมื่อใช้งาน |
| **Accessibility / Device Admin** | Lock screen via gestures or **Shake to Action** | สั่งล็อกหน้าจอผ่านท่าทางหรือการเขย่าเครื่อง | Optional / เฉพาะเมื่อใช้งาน |
| **Background Processes (`KILL_BACKGROUND_PROCESSES`)** | Clear background processes on demand in **RAM & Storage Booster** | เคลียร์แอปเบื้องหลังเมื่อกด Boost RAM | Automatic / อัตโนมัติ |
| **Flashlight (`FLASHLIGHT`)** | Toggle camera torch via **Shake to Action** or **Edge Sidebar** | เปิด/ปิดไฟฉายเมื่อเขย่าเครื่องหรือกดจากแถบขอบหน้าจอ | Automatic / อัตโนมัติ |
| **Special Use Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`)** | Keep the screen awake while the **Caffeine Quick Settings Tile** is active | เปิดหน้าจอค้างไว้ระหว่างที่ใช้งานไทล์ Caffeine บนแถบตั้งค่าด่วน | Optional / เฉพาะเมื่อใช้งาน |
| **Notifications (`POST_NOTIFICATIONS`)** | Optional status notifications for **Caffeine**, **Updater**, and **Bug Reports** | การแจ้งเตือนเสริมสำหรับ Caffeine ตัวอัปเดต และรายงานข้อผิดพลาด | Optional / เฉพาะเมื่อใช้งาน |

---

## Building from Source / การคอมไพล์จากซอร์สโค้ด

```bash
git clone --recursive https://github.com/zzxxzzxxzx/ZX-Launcher.git
cd ZX-Launcher
./gradlew assembleLawnWithQuickstepGithubRelease
```

The release APK is generated as `ZXLauncher.16.apk` under `build/outputs/apk/lawnWithQuickstepGithub/release/`.

---

## Credits & License / เครดิตและสัญญาอนุญาต

- Developed upon **[Lawnchair 16 (`16-dev`)](https://github.com/LawnchairLauncher/lawnchair)** and **AOSP Launcher3**.
- Maintained by **[zzxxzzxxzx](https://github.com/zzxxzzxxzx/ZX-Launcher)**.
- Licensed under the **Apache License, Version 2.0**. See [LICENSE.txt](LICENSE.txt) for full license terms.
