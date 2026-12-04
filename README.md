# ZX Launcher

A clean, customizable Android launcher built on **AOSP Launcher3** and **Lawnchair 16** (`16-dev`), featuring a minimalist **ZX** visual identity and a Sky Blue / Deep Navy theme.

## Features

- **Minimalist ZX Identity:** Custom adaptive & monochrome (Android 13+ Themed Icons) vector icon and blue-accented UI.
- **Material You & Blue Theme:** Full support for Android 12+ Dynamic Color, with Sky Blue (`#1E90FF`) and Deep Navy (`#0B0F19`) as the default palette.
- **Quickstep Integration:** Smooth recents, gesture navigation, and taskbar support.
- **Deep Customization:** Customizable home screen grid, dock, app drawer, folders, icon packs, and gestures.
- **Isolated Package:** Uses `com.zzxxzzxxzx.zxlauncher` and `zxlauncher://settings` deep links so it can be installed alongside Lawnchair.

## Installation

1. Download the latest APK (`ZXLauncher.16.apk`) from the [Releases](https://github.com/zzxxzzxxzx/ZX-Launcher/releases) page.
2. Install the APK on your Android device (Android 8.0 / API 26 or higher).
3. Set **ZX Launcher** as your default Home app in system settings.

## Building from Source

```bash
git submodule update --init --recursive
./gradlew assembleLawnWithQuickstepGithubRelease
```

## Credits & License

- Built upon **[Lawnchair 16](https://github.com/LawnchairLauncher/lawnchair)** and **AOSP Launcher3**.
- Licensed under the Apache License, Version 2.0. See [LICENSE.txt](LICENSE.txt) for details.
