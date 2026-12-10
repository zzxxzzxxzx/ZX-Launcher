<p align="center">
  <img src="ic_launcher_home-playstore.png" alt="ZX Launcher Logo" width="128" height="128" />
</p>

<h1 align="center">ZX Launcher</h1>

<p align="center">
  <strong>A modern, minimalist, and feature-rich Android launcher built on Lawnchair 16 (<code>16-dev</code>) &amp; AOSP Launcher3.</strong><br />
  <em>ลอนเชอร์ Android สไตล์มินิมอลที่ครบเครื่องทั้งความสวยงาม ประสิทธิภาพ และสุขภาพดิจิทัล พัฒนาต่อยอดจาก Lawnchair 16</em>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v16.4.0%20Stable-1E90FF?style=for-the-badge" alt="Version v16.4.0 Stable" />
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Base-Lawnchair%2016--dev-0B0F19?style=for-the-badge" alt="Lawnchair 16-dev" />
  <img src="https://img.shields.io/badge/License-Apache%202.0-blue?style=for-the-badge" alt="Apache 2.0" />
</p>

---

## Highlights & Features / จุดเด่นและฟีเจอร์หลัก

### 1. Minimalist Visual Identity & Dynamic Theme / เอกลักษณ์มินิมอลและธีมสีระบบ
- **Adaptive & Monochrome Icon:** Clean **ZX** vector icon with Android 13+ Themed Icons support.
- **Material You (`MaterialTheme.colorScheme`):** Seamlessly adapts to your wallpaper's Dynamic Color on Android 12+, with **Sky Blue (`#1E90FF`)** and **Deep Navy (`#0B0F19`)** as the signature default palette.
- **Isolated Package (`com.zzxxzzxxzx.zxlauncher`):** Uses `zxlauncher://settings` deep links so it can be installed safely alongside Lawnchair.
- **รองรับภาษาไทยเต็มรูปแบบ:** แปลเมนูการตั้งค่าและเครื่องมือทั้งหมดเป็นภาษาไทย (`res/values-th/strings.xml`).

### 2. Native Widget Suite (9 Widgets) / ชุดวิดเจ็ตในตัว 9 รูปแบบ
Built-in, lightweight widgets with configurable transparency and JobScheduler updates:
1. **Minimal Glance Widget** — นาฬิกา วันที่ และสถานะแบตเตอรี่สไตล์มินิมอล
2. **Vertical Clock** — นาฬิกาแนวตั้งขนาดใหญ่คมชัด
3. **Analog Clock** — นาฬิกาเข็มสไตล์โมเดิร์น
4. **Battery Gauge** — เกจวัดระดับแบตเตอรี่แบบเห็นชัดทันที
5. **Calendar Card** — การ์ดปฏิทินและวันที่ประจำวัน
6. **Quick Note** — วิดเจ็ตจดโน้ตด่วนบนหน้าจอหลัก
7. **Quick Toggles** — ปุ่มลัดสลับการตั้งค่าด่วน
8. **Search Pill** — แถบค้นหาทรงแคปซูลมินิมอล
9. **System Monitor** — แสดงสถานะทรัพยากรเครื่องบนหน้าโฮม

### 3. Privacy & Digital Wellbeing / ความเป็นส่วนตัวและสุขภาพดิจิทัล
- **Permission & Privacy Audit:** On-demand scanner (zero background drain) grouping installed apps granted sensitive permissions (**Location**, **Camera**, **Microphone**, **Contacts**, and **Install Unknown Apps**) with one-tap **Add to Protected Apps** and **Manage Permissions** shortcuts.
- **Unified Protected Apps Hub:** Biometric/PIN-gated LineageOS-inspired hub combining **Require Authentication (App Lock)**, **Hide from Drawer & Search (Hidden Space)**, and **Hide & Archive Notifications (Notification Vault)** per app in one screen, with direct access to **Secret Code & Decoy Mode** and **Notification Vault**.
- **Biometric App Lock:** Lock selected apps with fingerprint, face, or device PIN/pattern, with configurable re-lock timeout, search hiding, and notification suppression.
- **Hidden Space & Decoy Mode:** Hide sensitive apps from App Drawer, Custom Tabs, Predictions, and Search, unlock via Secret Code / Edge Sidebar / Biometrics, and set an optional Decoy PIN that opens a separate decoy app space.
- **Notification Vault & Quiet Mode:** Securely archive notifications from locked and Focus Mode apps (up to 100 latest) behind Biometric authentication with zero background wakeups when disabled.
- **App Usage Timer, Focus Mode & Weekly Usage Insights:** Track daily and 7-day screen time via `UsageStatsManager`, view an interactive weekly `Canvas` bar chart, top 5 most-used apps, and daily screen unlock counts, set per-app daily quotas, and toggle **Focus Mode** to pause distracting apps behind Biometric App Lock.
- **ล็อกแอป พื้นที่ลับ คลังแจ้งเตือน และสุขภาพดิจิทัล:** ปกป้องแอปส่วนตัวด้วยพื้นที่ลับพร้อมรหัสหลอก เก็บประวัติแจ้งเตือนแอปที่ล็อก และดูกราฟเวลาใช้งานย้อนหลัง 7 วันพร้อมตั้งโควต้ารายวันและโหมดโฟกัส

### 4. Smart Organization & Workspace / จัดระเบียบหน้าจอและลิ้นชักแอปอัจฉริยะ
- **Adaptive Landscape & Large-Screen Mode:** Configure independent Home Screen grid columns, rows, dock icons, and icon sizes for **Portrait** vs. **Landscape / Tablets / External Displays**, plus an automatic **Landscape Navigation Rail** for App Drawer Custom Tabs that respects `WindowInsets` and Display Cutouts.
- **Auto-Group Apps to Folder:** Automatically group standalone Home Screen apps into categorized folders without duplicates, while keeping standard Lawnchair 16 folders clean and stable.
- **App Drawer Custom Tabs, Reordering, Hide Search Bar & Smart Auto-Categorize:** Organize apps into custom top/bottom tabs with an Expressive Spring sliding pill indicator, optionally hide the top App Drawer Search Bar with automatic `WindowInsets` adjustment, reorder custom tabs freely while keeping **All** pinned first, or auto-categorize all installed apps in one tap using Android's `ApplicationInfo.category` (Games, Social, Video/Audio, Productivity, etc.).
- **Desktop Layout Lock & Auto-Pack Icons:** Prevent accidental icon dragging or widget removal with toast feedback, and auto-pack Home Screen icons to remove empty gaps while preserving widgets.
- **จัดหมวดหมู่แอปอัตโนมัติ รวมกลุ่มลงโฟลเดอร์ & ล็อกผังหน้าจอ:** รวมกลุ่มไอคอนแอปบนหน้าโฮมลงโฟลเดอร์ตามหมวดหมู่อัตโนมัติ แยกแท็บแอปอัตโนมัติในคลิกเดียว พร้อมสวิตช์ล็อกผังหน้าโฮมและปุ่มจัดเรียงไอคอนชิดขอบ

### 5. Productivity & Performance Tools / เครื่องมือเพิ่มประสิทธิภาพและการทำงานด่วน
- **Edge Sidebar & Quick Launch Pad:** Translucent edge handle on the Home Screen (with Android back-gesture exclusion handling) opening a floating Quick Launch Pad for favorite apps, Flashlight, Smart Vault, RAM Booster, and Notification Vault.
- **RAM & Storage Booster:** Compact pop-up dashboard showing on-demand RAM usage, free internal storage, and battery temperature (`ActivityManager.MemoryInfo` & `BatteryManager`) with one-tap background process cleanup and zero polling drain.
- **Smart App Vault & Web App Shortcuts (Clipboard History, Web Apps, Quick Notes & Notification Vault):** Floating Material 3 bottom sheet for recent clipboard items (skipping sensitive passwords/OTPs on Android 13+), one-tap **Pin as Web App** with auto Favicon fetching, custom icon/color, Custom Tabs or browser selection, Home Screen pinning (`ShortcutManagerCompat`), App Drawer Custom Tab integration, quick notes/to-dos, and Notification Vault.

### 6. Signature Effects, Expressive Motion & Smart Power / ลูกเล่นแสง แอนิเมชัน และประหยัดพลังงานอัจฉริยะ
- **Universal Background Blur & Adaptive Text Contrast:** Hardware-accelerated `RenderEffect` (`TileMode.CLAMP`) blur with Cubic Ease-In-Out swipe interpolation across **Home Screen**, **App Drawer**, **Folders**, and **Smart App Vault**, OLED anti-banding **Smart Night Dimming** with **Auto-Dim in Dark Mode**, automatic **Adaptive Text Contrast + Dynamic Soft Text Scrim** via `WallpaperManager.OnColorsChangedListener`, and a real-time **Live Blur & Contrast Preview** in **Appearance & Effects**.
- **Material 3 Expressive Motion & Haptics:** Fluid spring physics (`ZXMotionSpecs`) and Android 14–17 standard tactile haptics (`ZXHaptics`) across App Drawer Custom Tabs, Edge Sidebar & Quick Launch Pad, Smart App Vault, Notification Vault, Hidden Space / App Lock, and Quick Toggles Widget—respecting system vibration settings and toggleable in **Appearance & Effects**.
- **Smart Battery Saver Mode:** Automatically pauses Edge Glow, Universal Blur, and shifts all 9 Native Widgets to **Screen-On Only** refresh below 20% battery or when system Battery Saver is active, restoring normal schedules automatically when charging or ≥ 20%.
- **Ultra-Smooth Edge Glow (5 Styles):** True edge-to-edge Dual-Layer Bloom matching physical 4-corner screen radii with a 600ms Cubic Ease-In / 800ms Cubic Ease-Out envelope, seamless periodic cosine-blended **Aurora Sweep** (zero `360°→0°` seam), constant-velocity multi-stop Gaussian **Dual Comet Trail**, organic sine/spring **Ambient Bloom**, **Top & Bottom Horizon Glow**, and **Ripple Pulse**, plus 6 presets, System Dynamic color, Custom Solid / 2–3 Stop Gradient picker, and synchronized Live Preview.
- **Shake to Action:** Battery-safe accelerometer shake detection active strictly while on the Home Screen (`onResume`/`onPause`/`ACTION_SCREEN_OFF`) to trigger **Flashlight (`CameraManager.setTorchMode`)**, **Camera**, **Lock Screen**, **Jump to First Home Page**, or **Circle to Search**, with adjustable sensitivity.
- **Circle to Search & Digital Assistant:** Trigger Circle to Search (with automatic fallback to Google Lens / Google Search) from Home button tap, Launcher Gestures, Shake to Action, or long-press Home from any screen when ZX Launcher is set as Android's Default Digital Assistant.

### 7. Backup, Reliability & Updates / ระบบสำรองข้อมูล ความเสถียร และการอัปเดต
- **`.zxbackup` Backup, Layout Profiles & Auto-Backup Scheduler:** Export and restore Home layout, Dock, Preferences, App Drawer Custom Tabs, Biometric App Lock, and ZX feature configs, switch between saved **Home Layout Profiles**, and schedule automatic daily or weekly backups to `Downloads` (`ZXLauncher_AutoBackup_YYYYMMDD.zxbackup`) retaining the 3 latest snapshots.
- **In-App Settings Search, GitHub Updater & APK Verification:** Search all launcher settings in English or Thai, view categorized release notes with importance badges, release date, and APK size, and automatically verify downloaded APK integrity & signing certificates (SHA-256) before installation.
- **Accessibility & TalkBack Support:** Meaningful TalkBack labels across all 9 Native Widgets and Settings screens, plus responsive `FontScale` layouts and High Contrast outline adaptation.
- **Crash Catcher:** Built-in `CrashActivity` that captures stack traces for easy copying and one-tap launcher recovery.

---

## Installation & Permissions / การติดตั้งและการขอสิทธิ์

### Installation / ขั้นตอนการติดตั้ง
1. Download the latest **`ZXLauncher.16.apk`** from the [GitHub Releases](https://github.com/zzxxzzxxzx/ZX-Launcher/releases) page.
2. Install the APK on your device (**Android 8.0 / API 26 or higher**).
3. Open **Settings → Apps → Default apps → Home app** and select **ZX Launcher**.
4. *(Optional)* Grant the permissions below for specific advanced features.

### Permissions Overview / ตารางสิทธิ์ที่ใช้งานและเหตุผล

| Permission / Feature | Purpose (EN) | วัตถุประสงค์ (TH) | Required? |
| :--- | :--- | :--- | :--- |
| **Usage Access (`PACKAGE_USAGE_STATS`)** | Measure daily app usage for **App Usage Timer & Focus Mode** | นับเวลาใช้งานแอปรายวันสำหรับฟีเจอร์จำกัดเวลาและโหมดโฟกัส | Optional / เฉพาะเมื่อใช้งาน |
| **Install Unknown Apps (`REQUEST_INSTALL_PACKAGES`)** | Install updates downloaded via **In-App GitHub Updater** | ติดตั้งอัปเดตแอปจาก GitHub Releases ภายในแอป | Optional / เฉพาะเมื่อใช้งาน |
| **Background Processes (`KILL_BACKGROUND_PROCESSES`)** | Clear background app processes in **RAM & Storage Booster** | เคลียร์แอปเบื้องหลังเมื่อกด Boost RAM | Automatic / อัตโนมัติ |
| **Flashlight (`FLASHLIGHT`)** | Toggle camera torch via **Shake to Action** | เปิด/ปิดไฟฉายเมื่อเขย่าเครื่องบนหน้าโฮม | Automatic / อัตโนมัติ |
| **Biometrics / Device Credential** | Authenticate **Biometric App Lock** & Wellbeing unlock | ยืนยันตัวตนด้วยลายนิ้วมือ/ใบหน้า/รหัสเครื่องเพื่อปลดล็อกแอป | Optional / เฉพาะเมื่อใช้งาน |
| **Accessibility / Device Admin** | Lock screen via gestures or **Shake to Action** | สั่งล็อกหน้าจอผ่านท่าทางหรือการเขย่าเครื่อง | Optional / เฉพาะเมื่อใช้งาน |

---

## Building from Source / การคอมไพล์จากซอร์สโค้ด

```bash
git clone --recursive https://github.com/zzxxzzxxzx/ZX-Launcher.git
cd ZX-Launcher
./gradlew assembleLawnWithQuickstepGithubRelease
```

The signed/unsigned release APK is generated as `ZXLauncher.16.apk` under `build/outputs/apk/lawnWithQuickstepGithub/release/`.

---

## Credits & License / เครดิตและสัญญาอนุญาต

- Developed upon **[Lawnchair 16 (`16-dev`)](https://github.com/LawnchairLauncher/lawnchair)** and **AOSP Launcher3**.
- Maintained by **[zzxxzzxxzx](https://github.com/zzxxzzxxzx/ZX-Launcher)**.
- Licensed under the **Apache License, Version 2.0**. See [LICENSE.txt](LICENSE.txt) for full license terms.
