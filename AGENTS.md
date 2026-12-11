# AGENTS.md

## 1. What it is

BodyMetrics: a private, offline Android body-composition tracker built with Kotlin, Jetpack Compose (Material 3), and Room; minSdk 26, no accounts or cloud.

## 2. Verify before done

- Run `./gradlew test`.
- This runs the JVM unit tests in `app/src/test`: 10 test classes covering `calc`, `ble`, and `backup`. Passing this is what “working” means for this repo.
- `./gradlew test` was verified in this checkout; do not substitute a narrower command without also running the full task.

## 3. Non-negotiable invariants

- Pure calculation code in `domain/calc/` and the pure BLE files `ble/RenphoProtocol.kt` and `ble/RenphoBodyComposition.kt` must not import the Android framework; the JVM tests depend on this. `ble/RenphoScaleManager.kt` is the Android-only adapter.
- Private and offline is the product. No analytics, accounts, network calls, or cloud sync — ever — unless explicitly requested. `AndroidManifest.xml` currently has no `INTERNET` permission.
- Charts and accents use `MaterialTheme.colorScheme` roles with `copy(alpha = ...)`, never raw hex values in UI screens. Semantic reference-range colors live in `ui/theme/Color.kt`.
- One source of truth per calculation. Screens and ViewModels call domain functions; never duplicate a formula in a screen (for example, weight-goal progress lives in `domain/calc/GoalProgress.kt`).

## 4. Layout map

- `app/` — application entry, manual DI container, view-model factory.
- `data/` — repositories that expose Room data to the UI.
- `data/local/` — Room entities, DAOs, database and migrations.
- `data/backup/` — CSV/JSON codecs and the demo-data generator.
- `domain/model/` — measurement, profile, goals, body metrics, and enums.
- `domain/calc/` — pure BMI/FFMI, analytics, reference ranges, validation, goal pace/progress.
- `ble/` — RENPHO protocol parsing, impedance-derived composition, and the Android GATT manager.
- `ui/` — navigation, theme, shared components, and one package per feature screen with its ViewModel.
- `ui/components/` — reusable Compose cards, charts, badges, and the metric scale.
- `ui/theme/` — Material 3 color schemes, typography, and the theme wrapper.
- `util/` — display-unit conversion and number formatting.

## 5. Release procedure

- Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
- Update the README version/download badge to match.
- Build the debug-signed APK with `./gradlew :app:assembleDebug`; the artifact is `app/build/outputs/apk/debug/app-debug.apk`.
- Publish that APK as `bodymetrics-<versionName>.apk` in a `v<versionName>` GitHub release on `itsfernn/bodymetrics`. The APK is debug-signed and for direct sideload install, not Play.

## 6. Predecessor

`~/Projects/weighttracker` is the archived November 2025 JavaScript web version. Do not port code or structure from it.

## 7. Session hygiene

Before ending a session with unfinished work, append an entry to `NOTES.md` covering: the goal, what was done, what failed and why, the next step, and the exact verify command. `NOTES.md` contains the commented template.
