# AGENTS.md

Guidance for coding agents working in `jain_panchang`.

## Overview

- **App:** Jain Panchang (`com.example.jainpanchang`), a single-module Android app (`:app`).
- **UI & Architecture:** Jetpack Compose + Material 3, Navigation 3, ViewModels, DataStore Preferences, and a Jetpack Glance home-screen widget.
- **Core Calculation:** `PanchangCalculator` computes Jain Tithi, Vikram Samvat year, sunrise/sunset via `org.shredzone.commons:commons-suncalc`, Navkarshi/Porshi/Sadh Porshi, and day/night Choghadiya slots.

## Build & Toolchain

- **Gradle:** `./gradlew` (Gradle `9.4.1`, AGP `9.2.1`, Kotlin `2.3.20`, versions managed in `gradle/libs.versions.toml`).
- **Java / SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, `jvmToolchain(17)`.
- **Configuration Cache:** `org.gradle.configuration-cache=true` and `org.gradle.caching=true` are enabled in `gradle.properties`. Any changes to `build.gradle.kts` or `app/build.gradle.kts` must remain configuration-cache safe (use `providers.gradleProperty(...)`, `providers.environmentVariable(...)`, etc.).

### Common Commands

```bash
# Debug build
./gradlew assembleDebug

# Unit tests
./gradlew testDebugUnitTest

# Record / update screenshots in docs/screenshots/ (Roborazzi + Robolectric)
./gradlew recordRoborazziDebug

# Instrumented tests (requires emulator or device)
./gradlew connectedDebugAndroidTest

# Release build (requires release.keystore + signing env vars or Gradle properties)
./gradlew assembleRelease -PversionCode=2026121105 -PversionName=2026.12.11
```

## Key Directories & Files

- `app/build.gradle.kts` — App config, signing config (reads `RELEASE_*` env vars / `release*` Gradle properties), `versionCode`/`versionName` Gradle properties, R8 minification & resource shrinking for `release`.
- `app/proguard-rules.pro` — Keeps `@kotlinx.serialization.Serializable`, `com.example.jainpanchang.widget.**`, and `com.example.jainpanchang.data.**` for minified release builds. Preserve keep rules when adding serialized types or widget/data classes.
- `app/src/main/java/com/example/jainpanchang/`:
  - `MainActivity.kt`, `Navigation.kt`, `NavigationKeys.kt` — Entry point and Navigation 3 setup.
  - `data/` — `PanchangCalculator.kt`, `PanchangMonthCache.kt`, `PanchangCacheStore.kt`, `LocationStore.kt`, `DataRepository.kt`, `GridDates.kt`.
  - `ui/` & `ui/main/` — `MainScreen.kt`, `MainScreenViewModel.kt`, `PanchangViewModel.kt`.
  - `widget/` — `PanchangWidget.kt`, `PanchangWidgetReceiver.kt`, `PanchangWidgetRefreshReceiver.kt`, `PanchangWidgetScheduler.kt`.
  - `theme/` — `Color.kt`, `Theme.kt`, `Type.kt`.
- `app/src/test/java/com/example/jainpanchang/` — JUnit4 + `kotlinx-coroutines-test` unit tests, plus Roborazzi + Robolectric screenshot tests (`MainScreenScreenshotTest`, `PanchangWidgetScreenshotTest`) writing to `docs/screenshots/`.
- `app/src/androidTest/java/com/example/jainpanchang/` — Compose UI tests.
- `.github/workflows/release-apk.yml` — Manual (`workflow_dispatch`) workflow that builds the signed release APK and publishes it to GitHub Releases.

## Security & Secrets Rules

- This repository is **public**. Never hardcode or commit signing passwords, aliases, keystores, API keys, or tokens into tracked files or workflows.
- `release.keystore` and `local.properties` are local-only and gitignored (along with `*.jks`, `*.p12`, `*.pem`, `*.key`, `.env*`, `*signing*.properties`). Never `git add -f` them.
- In CI, signing credentials and keystore come exclusively from GitHub Actions Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`).

## Release & Versioning Rules

- `.github/workflows/release-apk.yml` runs only on manual `workflow_dispatch`, setting UTC date-based `versionName` (`YYYY.MM.DD`) and `versionCode` (`YYYYMMDDHH`), updating tag `v<YYYY.MM.DD>`, and publishing `jain-panchang-<YYYY.MM.DD>.apk` to GitHub Releases.
- Keep `versionCode` within Android's 32-bit signed integer limit (`2147483647`) if modifying the versioning scheme.

### Cutting a Release (When Asked by the User)

1. Verify `git status` is clean (no uncommitted/unpushed changes that belong in the release) and ensure `main` is pushed to `origin` (never staging `release.keystore`, `local.properties`, or any secret files).
2. Trigger the manual release workflow on `main`:
   ```bash
   gh workflow run release-apk.yml --ref main
   ```
3. Track the run to completion and verify the published asset:
   ```bash
   gh run list --workflow=release-apk.yml -L 1
   gh run watch <run-id> --exit-status
   gh release view --json tagName,url,assets
   ```
4. Report the release tag, run status, and direct `.apk` download URL from `gh release view`.
