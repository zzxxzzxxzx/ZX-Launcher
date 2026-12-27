# ZX Launcher Project Rules

## 1. Architecture & Modification Scope
- **Full Codebase Access:** All parts of the application may be modified as needed to implement features, customizations, or fixes — including original/upstream AOSP Launcher3 and Lawnchair base code (`src/`, `quickstep/`, `src_no_quickstep/`, `lawnchair/`, `compose/`, `res/`, `Android.bp`, `com.android.launcher3.*`, and `app.lawnchair.*`).
- **Package Organization:** Prefer placing standalone new ZX Launcher modules under `com.zzxxzzxxzx.zxlauncher.*` (e.g., `.widgets`, `.updater`, `.effects`, `.backup`, `.tools`) for maintainability, while modifying existing and original base classes directly whenever needed.
- **Database & Storage:** Room `AppDatabase` schemas (`schemas/app.lawnchair.data.AppDatabase`) and migrations may be modified when required; ensure proper non-destructive migrations and updated schema files where applicable. Use Jetpack `DataStore` or `SharedPreferences` for lightweight settings when a schema change is unnecessary.
- **Keep Upstream Credits Intact:** Keep `LICENSE.txt` and open-source attributions for Lawnchair and AOSP intact.

## 2. Build System & Dependencies (`build.gradle`)
- **Build Configurations Allowed:** `build.gradle`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, and related build/plugin configurations may be modified whenever needed (ensure compatibility across KSP, Kotlin, AGP, and CI workflows).
- **Dependencies:** Prefer existing project libraries (`Jetpack Compose`, `WorkManager`, `DataStore`) and standard Android SDK APIs where sufficient, and add or update dependencies when needed for the task.

## 3. R8 / ProGuard Release Safety
- **Mandatory `@Keep` & ProGuard Rules:** All release builds run with R8/ProGuard enabled. Whenever creating or modifying:
  - JSON/DataStore serialization data models
  - `AppWidgetProvider` classes
  - `WorkManager` `Worker` / `CoroutineWorker` classes
  - `BroadcastReceiver` or custom `Activity` classes
  You **MUST** annotate them with `@androidx.annotation.Keep` and add corresponding `-keep` rules in both `proguard.pro` and `proguard.flags`.

## 4. UI/UX, Dynamic Theme & WindowInsets
- **100% System Theme Adherence:** Never hardcode colors or custom font families. Always bind UI colors to `MaterialTheme.colorScheme` (Compose) and `@android:color/system_accent1_*` / `@android:color/system_neutral1_*` (XML/RemoteViews) so features automatically adapt to Material You Dynamic Color and Day/Night themes.
- **Reuse Existing Systems:** For AppWidgets, hook into the existing background transparency/opacity system rather than duplicating settings.
- **WindowInsets & Edge-to-Edge:**
  - Any overlay or bar added to the App Drawer must dynamically account for its height plus `WindowInsets` (Status/Navigation bars) in `paddingTop`/`paddingBottom` with `clipToPadding = false` to prevent overlapping app icons.
  - Full-screen visual effects (such as Edge Glow) must render true edge-to-edge behind system bars and conform to physical screen corner radii (`WindowInsets.getRoundedCorner()`).

## 5. Localization Protocol (English & Thai)
- **Dual-Language Updates Required:** Every user-facing string (menus, summaries, widget names/descriptions, notifications, dialogs) added to `res/values/strings.xml` **MUST** have a natural, accurate Thai translation added simultaneously to `res/values-th/strings.xml`.
- **XML & Format Safety:** Properly escape apostrophes/quotes (`\'`, `\"`, `&amp;`) and verify that all format specifiers (`%1$s`, `%d`, `%s`) match identically between `values` and `values-th`.

## 6. Agent Execution & Verification Workflow
- **Always Execute Immediately (Zero Unnecessary Stops):** On every request, inspect relevant files and implement/modify code right away in a single pass. **Do NOT** stop to present a plan for approval, **do NOT** ask "should I proceed?", and **do NOT** pause between steps unless strictly blocked.
- **Ask Only When Strictly Necessary:** Make reasonable, idiomatic technical decisions on your own instead of asking minor preference questions. Only stop to ask the user when:
  - A requirement is genuinely ambiguous with multiple conflicting interpretations that cannot be safely inferred.
  - A destructive or irreversible operation is involved (e.g., destructive git/file operations, force-pushing, or dropping user data without a safe migration).
  - External input/credentials are missing, or choosing Release vs. Pre-release during a release (see Section 7).
- **Concise Completion Summary:** When finished, provide a short summary listing created/modified files and key points to test.
- **Skip Heavy Local Release Builds:** Do not run full release APK builds locally. Verify Kotlin/XML syntax and ProGuard rules cleanly so the user can push changes to trigger GitHub Actions CI/CD builds.

## 7. Release & Version Updates
Whenever creating a new version or preparing a release:

1. **Always ask Release vs. Pre-release first**:
   - Before preparing a release, updating version badges/labels, or creating a GitHub Release/tag, **ALWAYS ask the user first** whether it will be a **Release (Stable)** or a **Pre-release**.
2. **Keep `CHANGELOG.md` up to date**:
   - Add or update the top `## [<version>] - YYYY-MM-DD` section matching `versionDisplayName` in `build.gradle`.
   - Keep entries concise, clear, and user-friendly (Added / Improved / Fixed), as this section is used directly for release notes.
3. **Keep `README.md` up to date**:
   - Update the version badge to match the new version.
   - Update the feature list / highlights to reflect newly added or changed features.
4. **Include a concise changelog in every GitHub Release**:
   - `.github/workflows/release-zx-apk.yml` automatically extracts the matching `## [<version>]` section from `CHANGELOG.md` into every GitHub Release (both tagged releases and branch pre-releases).
   - Ensure `versionDisplayName` in `build.gradle` matches the `## [<version>]` heading in `CHANGELOG.md` so the workflow always attaches the right summary, and include the same concise changelog if creating a release manually.
5. **Keep the companion website (`ZX-Launcher-Web`) in sync**:
   - Follow Section 8 whenever releasing a new version, updating `CHANGELOG.md`, or shipping user-facing changes.

## 8. Companion Website Sync (`ZX-Launcher-Web`)
- **Repository & Live URL:** `https://github.com/zzxxzzxxzx/ZX-Launcher-Web.git` (`https://zzxxzzxxzx.github.io/ZX-Launcher-Web/`, branch `main`).
- **When to Update:** Whenever updating ZX Launcher with user-facing feature additions/changes, UI/Settings changes, widget/theme changes, Preset Studio / `.zxpreset` / `ZXP1_` schema changes, or new versions/changelogs, update the website repository in the same task so the site stays 1:1 with the app.
- **Local Workspace Convention:** Use the sibling checkout `../ZX-Launcher-Web` (clone from `https://github.com/zzxxzzxxzx/ZX-Launcher-Web.git` if not yet present locally, and run `git pull --ff-only origin main` before editing).
- **What to Keep Synchronized:**
  - `index.html` & `app.js`: Version labels, meta/OG descriptions, download/release CTAs, feature cards, widget gallery items, changelog modal entries, and bilingual **Thai & English** (`data-i18n` / i18n dictionary) copy.
  - `app.js`, `qr.js`, `styles.css`: Preset Studio parameters and `ZXP1_` / `.zxpreset` encoding keys (e.g., `WidgetRefreshInterval`, surface styles, Edge Glow / blur presets) so QR and preset imports remain 1:1 compatible with the Android app.
  - `README.md`: Website version reference and feature highlights.
- **Zero-Dependency Static Site:** Keep `ZX-Launcher-Web` pure static HTML5, Vanilla CSS, and Vanilla ES modules ready for GitHub Pages (no build step unless explicitly requested). Report changes made in both repositories clearly in the completion summary.
