<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Jain Panchang Logo" width="96" />
</p>

<h1 align="center">Jain Panchang</h1>

An Android application and home-screen widget built with Jetpack Compose, Material 3, and Glance AppWidget to compute daily Jain Panchang details, including Jain Tithi, Vikram Samvat year, sunrise/sunset times, Navkarshi/Porshi/Sadh Porshi, and day/night Choghadiya slots.

## Screenshots

| Home-Screen Widget | Monthly Calendar | Daily Details & Choghadiya |
| :---: | :---: | :---: |
| <img src="docs/screenshots/widget.png" alt="Jain Panchang Home-Screen Widget" width="240" /> | <img src="docs/screenshots/calendar.png" alt="Jain Panchang Monthly Calendar" width="240" /> | <img src="docs/screenshots/details.png" alt="Jain Panchang Daily Details and Choghadiya" width="240" /> |

*(Screenshots in `docs/screenshots/` are rendered deterministically for **9 June 2024, 2:30 PM IST (Mumbai)** via Roborazzi + Robolectric and only committed during releases when the UI changes.)*

### Month Tithi Graph

![Jain Panchang Month Tithi Graph](docs/screenshots/month_graph.png)

*(The month tithi graph screenshot is generated automatically for the current month in Mumbai (`Asia/Kolkata`, Geocentric) by [`.github/workflows/month-graph-screenshot.yml`](.github/workflows/month-graph-screenshot.yml).)*

#### How to Read the Month Tithi Graph

- **Y-Axis (30 Tithi Bands):** Ordered bottom-to-top from **Sud 1** to **Sud 15** (warm saffron/amber bands, elongation $0^\circ\text{–}180^\circ$) to **Vad 1** to **Vad 15** (cool slate/indigo-blue bands, elongation $180^\circ\text{–}360^\circ$), separated by a heavier boundary line at $y = 15$ ($180^\circ$).
- **X-Axis (Local Time):** Spans `00:00` on the 1st of the selected month through `23:59` on the last day in the selected location's timezone (major ticks every day at `00:00`, minor ticks at `06:00`, `12:00`, and `18:00`, with the timezone short label shown in the bottom-left corner).
- **Elongation Curve & Hourly Dots:** Plots continuous tithi value $y = E / 12^\circ \in [0, 30)$ sampled every 10 minutes, with circular dots on top-of-hour samples. At the $360^\circ \to 0^\circ$ New Moon wrap (when consecutive samples drop by more than 15 tithi units), the curve breaks cleanly instead of drawing a vertical connector.
- **Sunrise Lines:** Vertical dotted lines mark local sunrise on each calendar day.
- **Interactive Controls:** Supports horizontal scrolling with a pinned Y-axis column, 2-finger pinch-to-zoom plus compact `−` / `Fit` / `+` controls, a month/year picker, location selector, and lists of exact **Tithi Transitions** (formatted to the second in the location's timezone) and daily **Udaya Tithis**.

#### Astronomical Model & Conventions

- **Geocentric (Default) vs. Topocentric Mode:**
  - **Geocentric** (default) evaluates apparent lunar-solar elongation from Earth's center, matching standard published almanacs and Panjika tables independent of observer altitude/parallax.
  - **Topocentric** applies diurnal parallax using WGS84 equatorial radius and observer coordinates (`GeoLocation`), producing measurable shifts (typically > 1 minute in transition times compared to Geocentric).
- **Sunrise & Udaya Tithi (`sunriseTithi`):**
  - Sunrise is computed iteratively with the standard **`-0.833 deg`** solar center altitude convention (accounting for atmospheric refraction and solar semi-diameter; returning `null` during polar day/night with a local solar noon fallback).
  - `TithiAstronomy.sunriseTithi` evaluates the prevailing tithi at local sunrise (Udaya Tithi) for any calendar date and location.

#### Accuracy Verification & Known Unverified Scope

- **Verified Checks (Unit Tests):**
  - **Meeus Benchmarks:** `TithiAstronomyTest` verifies Julian Day round-trips, GMST/GAST (**Meeus Example 12.a**), IAU 1980 63-term nutation & obliquity (**Meeus Example 22.a**), and ELP2000-82 truncated lunar position (**Meeus Example 47.a**).
  - **NASA JPL Horizons DE441:** Verified against 6 reference epochs (2024-06-09 09:00 UT, 2026-06-01 00:00 UT, 2026-06-15 00:00 UT, 2026-06-30 00:00 UT, 2026-12-11 06:00 UT Geocentric, and 2026-12-11 06:00 UT Topocentric Mumbai) within `< 0.005°` Moon longitude/latitude and `< 0.008°` Sun longitude and spherical elongation (`S-O-T`).
  - **DrikPanchang Cross-Check (2026-12-11):** Mumbai and Bengaluru sunrise verified within 2 minutes in `TithiAstronomyTest`; Bengaluru sunrise/sunset (within 1 minute) and full 7-day day/night Choghadiya sequences (6–12 Dec 2026) verified in `PanchangCalculatorTest`.
- **Unverified Scope:**
  - High-elevation (`> 0 m`) topocentric observer sites (UI passes `elevationMeters = 0.0`).
  - Historical $\Delta T$ epochs outside 1987–2026.
  - Direct cross-checks against printed *Astronomical Almanac* tables.

## Download

Signed release APKs are built on demand via GitHub Actions and published to **GitHub Releases**:

- **Latest Release:** https://github.com/anyonsci/jain_panchang/releases/latest

Releases use date-based versioning (UTC):
- `versionName`: `YYYY.MM.DD` (e.g., `2026.12.11`)
- `versionCode`: `YYYYMMDDHH` (e.g., `2026121105`)

## Tech Stack & Requirements

- **Package / App ID:** `com.example.jainpanchang`
- **SDK:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`
- **Language / Build:** Kotlin `2.3.20`, Android Gradle Plugin `9.2.1`, Gradle `9.4.1`
- **Java:** JDK 17 (`jvmToolchain(17)`) for compilation; Gradle daemon toolchain configured for JetBrains JDK 21 in `gradle/gradle-daemon-jvm.properties`
- **Key Libraries:** Jetpack Compose (Material 3), Navigation 3, Jetpack Glance AppWidget, DataStore Preferences, `commons-suncalc`

## Local Development & Testing

### Debug Builds & Unit Tests (No Signing Secrets Needed)

Debug builds and tests use the standard local Android debug keystore and do not require any release secrets:

```bash
# Build debug APK
./gradlew assembleDebug

# Run local unit tests
./gradlew testDebugUnitTest

# Generate / update README screenshots via Roborazzi + Robolectric
./gradlew recordRoborazziDebug

# Run instrumented UI tests (requires connected device or emulator)
./gradlew connectedDebugAndroidTest
```

### Local Release Builds

Release signing is configured in `app/build.gradle.kts` without hardcoded passwords. It expects:
- Keystore file at `release.keystore` in the repository root (`../release.keystore` relative to `app/`)
- Signing credentials via environment variables (`RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) or Gradle properties (`releaseStorePassword`, `releaseKeyAlias`, `releaseKeyPassword`)

> **Important:** GitHub Actions Secrets are **write-only**—you cannot view or download them back from GitHub after saving. Keep an offline backup (such as in a password manager or encrypted drive) of `release.keystore` and `local.properties` so you can still sign updates or migrate machines.

If your gitignored `local.properties` contains `releaseStorePassword`, `releaseKeyAlias`, and `releaseKeyPassword`, you can build a signed release APK locally with:

```bash
set -a; source local.properties; set +a
./gradlew assembleRelease \
  -PreleaseStorePassword="$releaseStorePassword" \
  -PreleaseKeyAlias="$releaseKeyAlias" \
  -PreleaseKeyPassword="$releaseKeyPassword"
```

Alternatively, place `releaseStorePassword`, `releaseKeyAlias`, and `releaseKeyPassword` in `~/.gradle/gradle.properties` on your development machine.

To override the version locally (defaults are `versionCode = 1`, `versionName = "1.0"`):

```bash
./gradlew assembleRelease \
  -PversionCode="$(date -u +%Y%m%d%H)" \
  -PversionName="$(date -u +%Y.%m.%d)" \
  ...
```

## Automated Releases (GitHub Actions)

### Month Tithi Graph Screenshot Workflow

`.github/workflows/month-graph-screenshot.yml` runs automatically on every `push` to `main` (and via manual `workflow_dispatch`) to keep `docs/screenshots/month_graph.png` up to date for the current month:

1. Checks out the repository and sets up JDK 17 and Gradle.
2. Runs `./gradlew recordRoborazziDebug --tests "com.example.jainpanchang.ui.graph.MonthGraphScreenshotTest" --no-daemon`.
3. Commits and pushes `docs/screenshots/month_graph.png` back to `main` with `[skip ci]` (guarded against bot/commit loops).

### Release APK Workflow

`.github/workflows/release-apk.yml` is triggered manually via **Actions → Build and Release APK → Run workflow** (`workflow_dispatch`) whenever you are ready to cut a release:

1. Sets up JDK 17 and Gradle.
2. Runs `./gradlew recordRoborazziDebug` (Roborazzi + Robolectric) to refresh `docs/screenshots/*.png` and commits any changes back to `main`.
3. Computes `VERSION_NAME` (`YYYY.MM.DD` UTC) and `VERSION_CODE` (`YYYYMMDDHH` UTC).
4. Decodes `RELEASE_KEYSTORE_BASE64` into `release.keystore`.
5. Runs `./gradlew assembleRelease` using `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`.
6. Force-updates tag `v<YYYY.MM.DD>` and publishes `jain-panchang-<YYYY.MM.DD>.apk` as the **Latest** GitHub Release.

### Required GitHub Actions Secrets

Set these under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded contents of `release.keystore` (`base64 -w 0 release.keystore`) |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias inside `release.keystore` |
| `RELEASE_KEY_PASSWORD` | Key password |

Never commit `release.keystore`, `local.properties`, `*.jks`, `*.p12`, `*.pem`, `*.key`, or `.env*` files—all of these are ignored by `.gitignore`.

## Migrating Off GitHub

`app/build.gradle.kts` relies only on standard environment variables/Gradle properties and a local keystore path—nothing in the build depends on GitHub. To move to another CI provider (GitLab CI, Bitbucket Pipelines, Jenkins, or a self-hosted runner):

1. Store your backed-up `release.keystore` (or its base64 string) and the three credential values from `local.properties` (`releaseStorePassword`, `releaseKeyAlias`, `releaseKeyPassword`) in the new provider's masked/protected CI variables.
2. In your CI job, decode `release.keystore` into the repository root, export `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`, and run:
   ```bash
   chmod +x gradlew
   ./gradlew assembleRelease \
     -PversionCode="$(date -u +%Y%m%d%H)" \
     -PversionName="$(date -u +%Y.%m.%d)" \
     --no-daemon
   ```
3. Publish `app/build/outputs/apk/release/app-release.apk` using that platform's release/artifact mechanism.

## Credits

- The Jain Prateek Chihna emblem inside the app launcher icon is adapted from Wikimedia Commons [`File:Jaini_Prateek_Chihna_Colored.svg`](https://commons.wikimedia.org/wiki/File:Jaini_Prateek_Chihna_Colored.svg) (Chainwit. & वीरा, licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)).
