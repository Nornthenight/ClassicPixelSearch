# Classic Pixel Search (`ClassicPixelSearch`)

A minimalist native Android search dock widget for Google Pixel devices (**Pixel Launcher**) featuring the classic concentric double-frame search bar, real-time **Material You / Monet** dynamic color synchronization, a **Material 3 Expressive** settings UI, dual **Android 17 QPR2+** dock replacement (`selected_search_engine` + `search_global_search_activity`), and **Lock Screen (`keyguard`)** widget support.

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%2012%E2%80%9317%2B%20(SDK%2037.2)-green.svg)](https://developer.android.com)
[![Android CI](https://github.com/Nornthenight/ClassicPixelSearch/actions/workflows/ci.yml/badge.svg)](https://github.com/Nornthenight/ClassicPixelSearch/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Nornthenight/ClassicPixelSearch?include_prereleases&label=release)](https://github.com/Nornthenight/ClassicPixelSearch/releases)

---

## Key Features (v2.1.0)

- **Dual Android 17 QPR2+ Dock Integration (Zero Flicker)**:
  - **Primary — Default Search Engine Role**: Safely checks and requests `RoleManager.ROLE_SEARCH_ENGINE` (`android.app.role.SEARCH_ENGINE`) where available.
  - **Android 17 QPR2+ Fallback — Dual Secure Settings + Launcher Restart**: Because `ROLE_SEARCH_ENGINE` is whitelisted to Choice Screen partners on Android 17 QPR2+, the Shizuku / ADB fallback writes **both** `selected_search_engine` (`com.pixel.classicsearch`) and `search_global_search_activity` (`com.pixel.classicsearch/com.pixel.classicsearch.SearchTapActivity`) and restarts Pixel Launcher (`com.google.android.apps.nexuslauncher`) without shell interpolation.
  - **Shizuku & Android 17 Fork Support**: Detects official Shizuku (`moe.shizuku.privileged.api`) as well as **Shizuku+** (`af.shizuku.plus.api`), **Shizuku-Next** (`moe.shizuku.privileged.api.next`), and compatible drop-in variants (`com.rushiranpise.shizuku`). Executes commands via direct arg arrays (`Shizuku.newProcess(args)`) with concurrent stdout/stderr draining.
  - **Reliable Passive Sync**: `LauncherStateService` verifies both keys on a 2000 ms throttle window via `LauncherEnginePolicy.computeSyncPlan(...)`, never switches back to Google Search (zero dock flickering), and immediately refreshes widget colors on wallpaper, palette, night mode, density, or locale changes. `BootReceiver` restores sync asynchronously via `goAsync()`.
- **Material 3 Expressive Settings UI**:
  - Built on `Theme.Material3Expressive.DynamicColors.DayNight.NoActionBar` (`material:1.14.0`) with dynamic surface containers, `TextAppearance.M3.Sys.Typescale.*.Emphasized` typography, concentric `28dp` cards, `Slider` controls, `MaterialAlertDialogBuilder`, night-aware semantic status colors, and full EN/RU localization.
  - Real-time dock status readout (`ServiceHelper.getDockReplacementStatus`) distinguishing Role, Dual Keys, Partial, Disabled, and Missing Permission states.
  - One-tap clipboard buttons to copy the **Enable** and **Restore** ADB commands.
- **Adaptive Home & Lock Screen Widget**:
  - Dynamically adapts outer height (`48–62 dp`) from launcher `OPTION_APPWIDGET_MIN_HEIGHT` and `OPTION_APPWIDGET_SIZES` so the concentric pill never clips inside compact Pixel Launcher docks (`52–56 dp`).
  - Supports **Home Screen**, **Searchbox**, and **Lock Screen (`keyguard`)** widget placement (`classic_search_widget_info.xml`).
  - Strictly preserves the **24 dp** optical bounding box standard across all icons (`WidgetGeometryHelper`).
- **Customization & Recursion-Safe Action Dispatch**:
  - Surface styles: **Deep Ring**, **Pastel**, **Bold Accent**, and **AMOLED Black**.
  - Icon styles: **Adaptive Emerald**, **Dynamic Monet**, and **Classic Color**.
  - Independent Material 3 Expressive sliders for **Opacity (`30–100%`)**, **Outer Ring Alpha (`0–100%`)**, **Ring Gap (`2–12 dp`)**, and **Corner Radius (`12–31 dp`, including `28 dp` after one-time migration)**, saved atomically via `WidgetPrefs.saveAll(...)`.
  - Pixel-style haptics using `VibrationAttributes.USAGE_TOUCH` on Android 13+ (`CLOCK_TICK` / `CONTEXT_CLICK`).
  - Remappable Microphone, Middle, and AI Circle buttons: Voice Search, Google Gemini, Google Lens, Google AI Mode (`udm=50`), ChatGPT, Perplexity, QR Scanner, Brave, Firefox, Cromite, or **any installed application**.
  - `SearchTapActivity` strictly excludes its own package when resolving `ACTION_WEB_SEARCH` and catches launch exceptions per candidate to prevent self-recursion loops.

---

## Tech Stack

- **Language**: Kotlin `2.5.0`
- **Build System**: Gradle `9.9.4` (Kotlin DSL), AGP `9.5.3` (built-in Kotlin)
- **JDK**: Java 17 bytecode target, built with JDK 21 in CI
- **SDK Levels**: `minSdk = 31` (Android 12+), `compileSdk = 37.2`, `targetSdk = 37` (Android 17 QPR2+)
- **Core Dependencies**:
  - `androidx.core:core-ktx:1.20.0`
  - `androidx.appcompat:appcompat:1.8.0`
  - `androidx.activity:activity-ktx:1.13.1`
  - `com.google.android.material:material:1.14.0`
  - `dev.rikka.shizuku:api:13.1.5`, `dev.rikka.shizuku:provider:13.1.5`
  - `junit:junit:4.13.2` (27 unit tests across 4 test classes)
- **Security**: `network_security_config.xml` (cleartext traffic disabled), `enableOnBackInvokedCallback="true"`, R8 full-mode ProGuard rules for Shizuku reflection.

---

## Installation & Setup

### 1. Download & Install
Download the latest APK from [GitHub Releases](https://github.com/Nornthenight/ClassicPixelSearch/releases) (or grab a build artifact from [GitHub Actions](https://github.com/Nornthenight/ClassicPixelSearch/actions)) and install it:

```bash
adb install -r ClassicPixelSearch.apk
```

### 2. Configure Dock Integration
1. Open **Classic Pixel Search** from your app drawer.
2. Under **Default Search Engine**, tap **Set as Default Search Engine** if your device/region exposes the system search role picker.
3. **Android 17 QPR2+ Fallback (Shizuku / Shizuku+ / Shizuku-Next)**: Scroll to the **Shizuku / ADB Fallback** card to grant `WRITE_SECURE_SETTINGS`, apply both dock keys, enable the passive `LauncherStateService` sync helper, and restart Pixel Launcher.
4. **Standalone / Lock Screen Widget**: Tap **Pin as Standalone Widget** (or add via Home screen / Lock screen → *Widgets* → *Classic Pixel Search*).

### 3. Manual ADB Fallback Commands
Enable dual dock replacement and restart Pixel Launcher (matches the in-app **Copy ADB command** button):

```bash
adb shell pm grant com.pixel.classicsearch android.permission.WRITE_SECURE_SETTINGS && \
adb shell settings put secure selected_search_engine com.pixel.classicsearch && \
adb shell settings put secure search_global_search_activity com.pixel.classicsearch/com.pixel.classicsearch.SearchTapActivity && \
adb shell am force-stop com.google.android.apps.nexuslauncher
```

Restore stock Pixel Launcher search dock (matches the in-app **Copy restore command** button):

```bash
adb shell settings delete secure selected_search_engine && \
adb shell settings delete secure search_global_search_activity && \
adb shell am force-stop com.google.android.apps.nexuslauncher
```

---

## Branches, CI & Signed Releases

- **`main`**: Stable releases and tagged builds (`v*`).
- **`dev`**: Active development branch.
- **GitHub Actions CI (`.github/workflows/ci.yml`)**: Runs on JDK 21 with Android SDK `37.2` and Build-Tools `37.0.0`, executing `./gradlew testDebugUnitTest`, `./gradlew assembleDebug`, and `./gradlew assembleRelease`.
- **Signed Release Workflow (`.github/workflows/release.yml`)**: Reads optional `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` repository secrets (removing the temp keystore on `EXIT`) and falls back to debug signing when unset. Release lint (`checkReleaseBuilds = true`) is enabled in `app/build.gradle.kts`.

---

## Building from Source

```bash
git clone https://github.com/Nornthenight/ClassicPixelSearch.git
cd ClassicPixelSearch

# Run unit tests (27 tests)
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug / release APKs
./gradlew assembleDebug
./gradlew assembleRelease
```

To produce a signed release APK locally, export `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` (or pass them as Gradle properties) before running `./gradlew assembleRelease`.

---

## License

Distributed under the Apache License, Version 2.0. See [LICENSE](LICENSE) for details.
