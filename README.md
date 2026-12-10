<p align="center">
  <img src="ic_launcher_home-playstore.png" alt="ZX Launcher Logo" width="128" height="128" />
</p>

<h1 align="center">ZX Launcher</h1>

<p align="center">
  <strong>A modern, minimalist, and feature-rich Android launcher built on Lawnchair 16 (<code>16-dev</code>) &amp; AOSP Launcher3.</strong><br />
  <em>ลอนเชอร์ Android สไตล์มินิมอลที่ครบเครื่องทั้งความสวยงาม ประสิทธิภาพ ความเป็นส่วนตัว และสุขภาพดิจิทัล พัฒนาต่อยอดจาก Lawnchair 16</em>
</p>

<p align="center">
  <a href="https://github.com/zzxxzzxxzx/ZX-Launcher/releases">
    <img src="https://img.shields.io/badge/Version-v16.4.3%20Pre--release-F59E0B?style=for-the-badge" alt="Version v16.4.3 Pre-release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Base-Lawnchair%2016--dev-0B0F19?style=for-the-badge" alt="Lawnchair 16-dev" />
  <a href="LICENSE.txt">
    <img src="https://img.shields.io/badge/License-Apache%202.0-blue?style=for-the-badge" alt="Apache 2.0" />
  </a>
</p>

<p align="center">
  <a href="#whats-new-in-v1643--มีอะไรใหม่ใน-v1643">What's New</a> •
  <a href="#highlights--features--จุดเด่นและฟีเจอร์หลัก">Features</a> •
  <a href="#installation--permissions--การติดตั้งและการขอสิทธิ์">Installation &amp; Permissions</a> •
  <a href="#building-from-source--การคอมไพล์จากซอร์สโค้ด">Build</a> •
  <a href="CHANGELOG.md">Changelog</a>
</p>

---

## What's New in v16.4.3 / มีอะไรใหม่ใน v16.4.3

- **100% Unified M3 Tonal Icons Across All Settings:** Enforced `40.dp` circular Material 3 Tonal Icon Containers with automatic fallback icons and semantic Material Rounded icons across **every** main and sub-settings screen (both ZX Launcher features and legacy Lawnchair preferences) for consistent `72.dp` text alignment throughout the app, plus latest upstream `LawnchairLauncher:16-dev` sync.
- **100% Material Design 3 (Material You / M3 Expressive) UI/UX Overhaul:** Unified M3 design system across **both custom features and all legacy Lawnchair Settings screens & base preference components** (`PreferenceGroup` `24.dp` expressive tonal cards without heavy dividers, 40dp Tonal Icon Containers, M3 Switches with thumb checkmarks, M3 Sliders with capsule value badges, `SingleChoiceSegmentedButtonRow` for Theme & Color tabs, M3 Selectable Surfaces for Accent Swatches / Icon Packs / Fonts / Icon Shapes, capsule Search Bar with live filtering in Gesture App Picker & Settings Search, `28.dp` `ModalBottomSheet`/`AlertDialog` styling, Hero Card About page, and responsive `840dp` tablet/landscape centering).
- **Universal Background Blur & Adaptive Text Contrast:** Hardware-accelerated `RenderEffect` blur across Home Screen, App Drawer, Folders, and Smart App Vault, plus **Smart Night Dimming**, **Auto-Dim in Dark Mode**, automatic **Adaptive Text Contrast**, and a real-time **Live Preview**.
- **Ultra-Smooth Edge Glow (7 Styles):** 600ms/800ms Cubic Ease-In-Out lifecycle, new **Corner Prism Bloom** & **Side Wave Breathe** styles, seamless periodic cosine-blended **Aurora Sweep**, Gaussian-falloff **Dual Comet Trail**, and **Dual-Layer Bloom** synced to physical screen corners.
- **Permission & Privacy Audit:** On-demand scanner grouping apps with **Location**, **Camera**, **Microphone**, **Contacts**, and **Install Unknown Apps** permissions, with one-tap **Add to Protected Apps** and **Manage Permissions**.
- **Adaptive Landscape & Large-Screen Mode:** Independent Portrait vs. Landscape/Tablet grid, dock, and icon size settings, plus an automatic **Landscape Navigation Rail** for App Drawer Custom Tabs.
- **Web App Shortcuts & Quick Pinning:** Pin saved links as Web Apps to the Home Screen or App Drawer Custom Tabs with auto-fetched Favicons, custom icons/colors, and Custom Tabs or browser selection.
- **Upgraded In-App Updater & APK Verification:** Categorized release notes, importance badges, file size/date metadata, and automatic **SHA-256 APK signature & integrity verification** before installing.

> See [CHANGELOG.md](CHANGELOG.md) for the complete version history.

---

## Highlights & Features / จุดเด่นและฟีเจอร์หลัก

### 1. Minimalist Visual Identity & Dynamic Theme / เอกลักษณ์มินิมอลและธีมสีระบบ
- **Adaptive & Monochrome Icon:** Clean **ZX** vector icon with Android 13+ Themed Icons support.
- **Material You (`MaterialTheme.colorScheme`):** Seamlessly adapts to your wallpaper's Dynamic Color on Android 12+, with **Sky Blue (`#1E90FF`)** and **Deep Navy (`#0B0F19`)** as the signature default palette.
- **Isolated Package (`com.zzxxzzxxzx.zxlauncher`):** Uses `zxlauncher://settings` deep links so it can be installed safely alongside Lawnchair.
- **Streamlined 8-Category Settings:** Organized into **Home Screen**, **App Drawer**, **Appearance & Effects**, **Privacy & Security**, **Tools & Digital Wellbeing**, **Gestures & Actions**, **Backup & Restore**, and **About** with built-in English & Thai search.
- **รองรับภาษาไทยเต็มรูปแบบ:** แปลเมนูการตั้งค่า วิดเจ็ต และเครื่องมือทั้งหมดเป็นภาษาไทย (`res/values-th/strings.xml`).

### 2. Native Widget Suite (9 Widgets) / ชุดวิดเจ็ตในตัว 9 รูปแบบ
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

### 3. Privacy, Security & Digital Wellbeing / ความเป็นส่วนตัวและสุขภาพดิจิทัล
- **Permission & Privacy Audit:** On-demand scanner (zero background drain) listing installed apps granted sensitive permissions (**Location**, **Camera**, **Microphone**, **Contacts**, **Install Unknown Apps**) with one-tap **Add to Protected Apps** and **Manage Permissions** shortcuts.
- **Unified Protected Apps Hub:** Biometric/PIN-gated screen combining **Require Authentication (App Lock)**, **Hide from Drawer & Search (Hidden Space)**, and **Hide & Archive Notifications (Notification Vault)** per app in one place.
- **Biometric App Lock:** Lock apps with fingerprint, face, or device PIN/pattern with configurable re-lock timeout, search hiding, and notification suppression.
- **Hidden Space & Decoy Mode:** Hide sensitive apps from App Drawer, Custom Tabs, Predictions, and Search; unlock via Secret Code, Edge Sidebar, or Biometrics, with an optional **Decoy PIN** opening a separate decoy space.
- **Notification Vault & Quiet Mode:** Securely archive notifications from locked and Focus Mode apps (up to 100 latest) behind Biometric authentication—disabled by default with zero background wakeups when off.
- **App Usage Timer, Focus Mode & Weekly Insights:** Track daily and 7-day screen time via `UsageStatsManager` with an interactive weekly `Canvas` bar chart, top 5 most-used apps, daily screen unlocks, per-app daily quotas, and **Focus Mode**.
- **สรุปภาษาไทย:** ตรวจสอบสิทธิ์แอปที่อ่อนไหว ปกป้องแอปส่วนตัวด้วยพื้นที่ลับพร้อมรหัสหลอก เก็บประวัติแจ้งเตือนแอปที่ล็อก และดูกราฟเวลาใช้งานย้อนหลัง 7 วันพร้อมตั้งโควต้ารายวันและโหมดโฟกัส

### 4. Smart Organization & Adaptive Workspace / จัดระเบียบหน้าจอและลิ้นชักแอปอัจฉริยะ
- **Adaptive Landscape & Large-Screen Mode:** Independent Home Screen grid columns, rows, dock icons, and icon sizes for **Portrait** vs. **Landscape / Tablets / External Displays (`600dp+`)**, plus an automatic **Landscape Navigation Rail** for App Drawer Custom Tabs respecting `WindowInsets` and Display Cutouts.
- **App Drawer Custom Tabs & Auto-Categorize:** Organize apps into top or bottom custom tabs with an Expressive Spring sliding pill indicator, freely reorder tabs (keeping **All** pinned first), hide the top App Drawer Search Bar with automatic `WindowInsets` adjustment, or auto-categorize all installed apps in one tap via `ApplicationInfo.category`.
- **Auto-Group Apps to Folder:** Automatically group standalone Home Screen apps into categorized folders without duplicates while keeping standard Lawnchair 16 folders clean and stable.
- **Desktop Layout Lock & Auto-Pack Icons:** Prevent accidental icon dragging or widget removal with toast feedback, and auto-pack Home Screen icons to remove empty gaps while preserving widgets.
- **สรุปภาษาไทย:** รองรับผังหน้าจอแนวนอน/แท็บเล็ตแยกอิสระ จัดหมวดหมู่แอปและรวมกลุ่มลงโฟลเดอร์อัตโนมัติ ซ่อนแถบค้นหาในลิ้นชักแอป พร้อมสวิตช์ล็อกผังหน้าจอและปุ่มจัดเรียงไอคอนชิดขอบ

### 5. Productivity & Performance Tools / เครื่องมือเพิ่มประสิทธิภาพและการทำงานด่วน
- **Edge Sidebar & Quick Launch Pad:** Translucent edge handle on the Home Screen (with Android back-gesture exclusion) opening a spring-animated Quick Launch Pad for favorite apps, Flashlight, Smart App Vault, RAM Booster, and Notification Vault.
- **Smart App Vault & Web App Shortcuts:** Floating Material 3 bottom sheet for recent clipboard items (skipping sensitive passwords/OTPs on Android 13+), **Web Apps** (auto Favicon, custom icon/color, Custom Tabs or browser choice, Home Screen pinning via `ShortcutManagerCompat`, and App Drawer Custom Tab integration), quick notes/to-dos, and Notification Vault.
- **RAM & Storage Booster:** Compact on-demand pop-up dashboard displaying RAM usage, free internal storage, and battery temperature (`ActivityManager.MemoryInfo` & `BatteryManager`) with one-tap background process cleanup and zero polling drain.
- **สรุปภาษาไทย:** แถบขอบหน้าจอสำหรับเรียกแอปและเครื่องมือด่วน กล่องรวมคลิปบอร์ด/โน้ต/เว็บแอปที่ปักหมุดขึ้นหน้าโฮมได้ และเครื่องมือเช็ก RAM/พื้นที่จัดเก็บแบบไม่รันเบื้องหลัง

### 6. Signature Effects, Expressive Motion & Smart Power / ลูกเล่นแสง แอนิเมชัน และประหยัดพลังงาน
- **Universal Background Blur & Adaptive Text Contrast:** Hardware-accelerated `RenderEffect` (`TileMode.CLAMP`) blur with Cubic Ease-In-Out swipe interpolation across **Home Screen**, **App Drawer**, **Folders**, and **Smart App Vault**, OLED anti-banding **Smart Night Dimming** with **Auto-Dim in Dark Mode**, automatic **Adaptive Text Contrast + Dynamic Soft Text Scrim**, and a real-time **Live Preview**.
- **Ultra-Smooth Edge Glow (7 Styles):** True edge-to-edge Dual-Layer Bloom matching physical 4-corner screen radii (`WindowInsets.getRoundedCorner()`) with 600ms/800ms Cubic Ease-In-Out transitions across **Ambient Bloom**, **Aurora Sweep**, **Dual Comet Trail**, **Top & Bottom Horizon Glow**, **Ripple Pulse**, **Corner Prism Bloom**, and **Side Wave Breathe**, plus 6 presets, System Dynamic color, Custom Solid / 2–3 Stop Gradient picker, and Live Preview.
- **Material 3 Expressive Motion & Haptics:** Fluid spring physics (`ZXMotionSpecs`) and Android 14–17 standard tactile haptics (`ZXHaptics`) across Custom Tabs, Edge Sidebar, Smart App Vault, Notification Vault, Hidden Space, and Quick Toggles Widget—respecting system vibration settings and toggleable in **Appearance & Effects**.
- **Zero-Idle-Drain & Smart Battery Saver Mode:** Dynamically detaches visual layers and sensors when idle or screen-off; below 20% battery or during system Battery Saver, automatically pauses Edge Glow & Universal Blur and switches all 9 widgets to **Screen-On Only** refresh until charging or ≥ 20%.
- **Shake to Action & Circle to Search:** Battery-safe Home Screen shake detection (Flashlight, Camera, Lock Screen, Jump to First Page, or Circle to Search) plus **Circle to Search** with Google Lens / Google Search fallback via Home tap, Gestures, Shake, or long-press Home when set as Android's Default Digital Assistant.
- **สรุปภาษาไทย:** เบลอพื้นหลังอัจฉริยะพร้อมปรับสีตัวอักษรอัตโนมัติ แสงขอบจอ 7 สไตล์ (รวมแสงมุมจอสี่ทิศและคลื่นแสงหายใจข้างจอ) แอนิเมชันสปริงพร้อมแรงสั่นแบบ Material 3 Expressive โหมดประหยัดแบตอัตโนมัติ เขย่าเครื่องสั่งงาน และ Circle to Search

### 7. Backup, Reliability, Accessibility & Updates / ระบบสำรองข้อมูล ความเสถียร และการอัปเดต
- **`.zxbackup`, Layout Profiles & Auto-Backup Scheduler:** Export and restore Home layout, Dock, Preferences, App Drawer Custom Tabs, Biometric App Lock, and ZX feature configs with a preview summary; switch between saved **Home Layout Profiles**; and schedule daily or weekly auto-backups to `Downloads` (`ZXLauncher_AutoBackup_YYYYMMDD.zxbackup`), retaining the 3 latest snapshots.
- **In-App GitHub Updater & SHA-256 Verification:** View categorized release notes, importance badges, release date, and APK size inside **About**, with automatic pre-install package ID, version, and signing certificate (SHA-256) verification.
- **Accessibility & TalkBack Polish:** Meaningful TalkBack labels across all 9 widgets and Settings screens, High Contrast outline adaptation, and responsive `FontScale` layouts.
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
| **Default Digital Assistant (`VoiceInteractionService`)** | Trigger **Circle to Search** via long-press Home from any screen | เรียกใช้ **Circle to Search** ด้วยการกดปุ่มโฮมค้างจากทุกหน้าจอ | Optional / เฉพาะเมื่อใช้งาน |
| **Install Unknown Apps (`REQUEST_INSTALL_PACKAGES`)** | Install verified updates downloaded via **In-App GitHub Updater** | ติดตั้งไฟล์อัปเดตที่ตรวจสอบแล้วจาก GitHub Releases ภายในแอป | Optional / เฉพาะเมื่อใช้งาน |
| **Biometrics / Device Credential** | Authenticate **Protected Apps, App Lock, Hidden Space & Notification Vault** | ยืนยันตัวตนด้วยลายนิ้วมือ/ใบหน้า/รหัสเครื่องเพื่อปลดล็อกแอปและพื้นที่ลับ | Optional / เฉพาะเมื่อใช้งาน |
| **Accessibility / Device Admin** | Lock screen via gestures or **Shake to Action** | สั่งล็อกหน้าจอผ่านท่าทางหรือการเขย่าเครื่อง | Optional / เฉพาะเมื่อใช้งาน |
| **Background Processes (`KILL_BACKGROUND_PROCESSES`)** | Clear background processes on demand in **RAM & Storage Booster** | เคลียร์แอปเบื้องหลังเมื่อกด Boost RAM | Automatic / อัตโนมัติ |
| **Flashlight (`FLASHLIGHT`)** | Toggle camera torch via **Shake to Action** or **Edge Sidebar** | เปิด/ปิดไฟฉายเมื่อเขย่าเครื่องหรือกดจากแถบขอบหน้าจอ | Automatic / อัตโนมัติ |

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
