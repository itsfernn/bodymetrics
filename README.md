# BodyMetrics

A modern, private, offline body-composition tracker for Android. Log weight,
body-fat percentage and muscle mass manually and watch weight, lean mass, FFMI,
BMI and weekly trends over time.

This is the **MVP**: everything works with manual entry, and RENPHO Bluetooth
scale support (ES-CS20M family) is now implemented — though it has not yet been
verified against physical hardware. Manual entry remains a first-class path.

---

## Feature overview (MVP)

- **Dashboard**
  - Headline numbers are **this week's averages**, not a single last reading:
    weight, lean mass, muscle mass, plus BMI / body-fat / FFMI in the ranges card
  - Weekly average weight and 7-day weight change
  - Weight trend chart with individual measurements **and** a 7-day rolling
    average, selectable ranges: 7D / 30D / 90D / 1Y / All
  - **Goal pace line**: when a goal date is set, a dashed line spans the
    selected interval, starting from that interval's first weight and rising or
    falling at the average daily pace needed to reach the target by the goal
    date. The target value is not forced into the Y-axis (so the data stays
    readable). With no goal date, no goal overlay or hint is shown.
  - **Reference-range scales** for BMI, body fat and FFMI, inspired by the
    Weighline web app: coloured interpretation bands, a marker at the current
    value, a category tag (e.g. "Healthy weight"), and a short explanation.
    Body-fat and FFMI bands use an optional reference sex.
  - Empty states and clearly labelled demo data
- **Manual measurement entry**
  - Date & time pickers, weight, optional body-fat %, optional muscle mass, notes
  - Create, edit and delete
  - Live calculation preview (fat mass, lean mass, BMI, FFMI)
  - Input validation with sensible bounds
- **Profile**
  - Height (required for BMI/FFMI), optional date of birth
  - Units: kg/cm or lb/ft
  - First day of week: Monday or Sunday
  - Theme: System / Light / Dark
  - **Material You toggle**: use the wallpaper-based adaptive palette (Android 12+)
    or the app's own custom palette
  - Optional reference sex (only selects body-fat / FFMI interpretation bands;
    "Not set" by default)
- **Bluetooth scale (RENPHO)**
  - Scan for and connect to RENPHO ES-CS20M / ES-26BB-family scales
  - Imports weight automatically, plus body fat/muscle via impedance when
    height, date of birth and reference sex are set
  - Reads are saved with source `RENPHO` and appear immediately in the app
  - Settings → Data → *Connect RENPHO scale*
- **History**
  - Chronological list with date, time, weight, body-fat %, FFMI, source badge
  - Date-range filters (7/30/90 days, this year, custom range)
  - Edit and delete
- **Analytics**
  - Weekly averages (weight, body-fat, lean mass) using calendar weeks that
    respect the configured first day of week
  - Weekly weight change vs. previous week
  - Month-to-date vs. last month
  - Monthly average chart and long-term trend summary
- **Goals**
  - Target weight, target body-fat %, target FFMI
  - Optional **target date** (enables the sloped pace line on the chart)
  - Progress from your first logged measurement toward the target, using the
    latest week's averages
  - Edit or remove goals
- **Data management**
  - Local Room database (no account, no cloud)
  - CSV export / import of measurements
  - Full JSON backup / restore (measurements + profile + goals)
  - Demo-data generation and clear-all

No advertising, no telemetry, no mandatory personal information beyond what a
calculation needs.

---

## Architecture

```
app/src/main/java/com/bodymetrics/app/
├── BodyMetricsApp.kt            Application + manual dependency container
├── AppContainer.kt              Room DB + repositories
├── MainActivity.kt              Compose host, applies persisted theme
├── data/
│   ├── local/                   Room entities, DAOs, database
│   ├── MeasurementRepository.kt Single read/write path for measurements
│   ├── SettingsRepository.kt    Profile + goals
│   └── backup/                  CSV codec, JSON backup codec, demo generator
├── domain/
│   ├── model/                   Measurement, UserProfile, Goals, enums
│   ├── calc/                    Pure math: BodyComposition, Analytics, InputValidation
│   └── source/                  MeasurementSourceProvider abstraction (for BLE later)
└── ui/
    ├── theme/                   Material 3 theme (light/dark/dynamic color)
    ├── navigation/              Bottom navigation + NavHost
    ├── components/              Cards, stat tiles, Vico weight chart, bar chart
    ├── dashboard/               Overview screen + ViewModel
    ├── entry/                   Add/edit measurement + ViewModel
    ├── history/                 History list + filters + ViewModel
    ├── analytics/               Weekly/monthly analytics + ViewModel
    ├── goals/                   Goal progress + ViewModel
    └── settings/                Profile, data export/import, ViewModel
```

- **MVVM** with Kotlin `Flow`/`StateFlow`, coroutines, and Room.
- Pure calculation/validation logic lives in `domain/calc` and is unit tested.
- All values are stored in metric (kg, cm, metres); conversion happens only at
  the UI boundary (`util/Units.kt`).
- **Measured vs. calculated** values are visually distinguished: the entry
  screen has a "Calculated estimates" section, and the dashboard labels derived
  metrics as calculated.

### Bluetooth (RENPHO)

BLE support is implemented for the **RENPHO ES-CS20M** family (same `0x55AA`
protocol as ES-26BB / Elis Solar), ported from openScale's reference handler:

- Service `0x1A10`, notify `0x2A10`, write `0x2A11`
- Frame `55 AA [cmd] [len u16be] [payload] [checksum]`; live weight frame `0x14`
  (weight = uint32 BE / 100 kg, impedance = uint16 BE), offline frame `0x15`
- A standard Weight Measurement (`0x2A9D`) fallback is also parsed
- Body composition uses the documented ES-CS20M impedance regressions, only when
  height + date of birth + reference sex are available; weight is saved regardless

The BLE code is isolated in `ble/` (pure `RenphoProtocol` + `RenphoBodyComposition`,
and `RenphoScaleManager`), separate from UI and calculations. It has **not been
verified against physical hardware yet** — the protocol and math are unit-tested.
Measurements carry a generic `MeasurementSource` (`MANUAL`, `RENPHO`,
`OTHER_BLE_SCALE`, `CSV_IMPORT`, `DEMO`), and all writes still go through
`MeasurementRepository`, so additional manufacturers can be added the same way.
A future BLE provider can also implement `domain/source/MeasurementSourceProvider`.

---

## Requirements

- JDK 17 or newer (this machine uses a Temurin JDK 21)
- Android SDK with:
  - Platform `android-35`
  - Build-tools `35.0.0` (or a compatible version)
- Gradle 8.11.1 via the included wrapper (no system Gradle required)
- Android device/emulator with **API 26+** (Android 8.0+)

Dependencies: Kotlin 2.0.21, Jetpack Compose (Material 3), Room 2.6.1,
Navigation Compose, Kotlinx Serialization, Vico 2.0.1, AGP 8.7.3.

---

## Build

```bash
# Point the build at your Android SDK (create local.properties)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# Build the debug APK
./gradlew :app:assembleDebug

# Run the unit tests
./gradlew :app:testDebugUnitTest
```

The APK is produced at:

```
app/build/outputs/apk/debug/app-debug.apk
```

A copy for convenient sideloading is placed at:

```
dist/bodymetrics-0.1.0-debug.apk
```

## Install on a phone

### Option A — USB / wireless ADB (used to verify this build)

```bash
adb devices                 # confirm the device is listed
adb install -r dist/bodymetrics-0.1.0-debug.apk
adb shell am start -n com.bodymetrics.app/.MainActivity
```

For wireless debugging: enable *Developer options → Wireless debugging* on the
phone, pair, then `adb connect <phone-ip>:<port>` (Android 11+).

### Option B — manual sideload

Copy `dist/bodymetrics-0.1.0-debug.apk` to the phone and open it. You may need
to allow "Install unknown apps" for the file manager/browser you use.

You can also open the project directly in Android Studio and press *Run*.

---

## Testing

There are 76 JVM unit tests covering:

- BMI, fat mass, lean body mass, FFMI, adjusted FFMI, missing/invalid inputs
- Weekly averages (Monday and Sunday weeks), latest-week snapshots, weekly
  change, 7-day change, trailing 7-day rolling averages, monthly averages, gaps
- Goal pace-line interpolation (including clamping and invalid ranges)
- Reference-range interpretation bands for BMI, body fat and FFMI (incl. sex-specific bands)
- RENPHO BLE frame parsing (checksums, live/offline, standard + legacy weight)
- RENPHO impedance body-composition regressions (bounds and clamping)
- Input validation (weights, body fat bounds, muscle-mass sanity, unit conversion)
- CSV encode/parse round-trips (including quotes/commas), skipped invalid rows
- JSON backup encode/decode round-trips and invalid-file handling

Run them with:

```bash
./gradlew :app:testDebugUnitTest
```

Reports: `app/build/reports/tests/testDebugUnitTest/index.html`

Manual verification performed on a physical device (Samsung, Android 14):
app installs, launches, loads demo data, renders the trend chart with both raw
measurements and the 7-day average, and displays derived stats without crashing.

---

## Data formats

### CSV (measurements)

```
timestamp,weight_kg,body_fat_percent,muscle_mass_kg,notes,source
2026-12-10T07:30:00Z,79.1,22.2,34.5,"Morning weigh-in",MANUAL
```

- Timestamps are ISO-8601 (UTC). Empty optional cells are allowed.
- Imported rows are marked with source `CSV_IMPORT`.

### JSON backup

A single file containing `format`, `version`, `exportedAt`, `profile`, `goals`
and `measurements`. Restore merges new measurements and applies profile/goals.

Exports/imports use the Android Storage Access Framework, so no storage
permissions are required — you pick the destination/source in the system file
picker.

---

## Notes / limitations

- Bluetooth support targets the RENPHO ES-CS20M family and has **not been
  verified on physical hardware yet**; protocol/parsing is unit-tested.
- Reference ranges are general guidance, not medical advice.
- The database schema is at version 4; upgrades apply Room migrations that add
  the optional reference-sex, goal-date and Material You columns without losing data.
- Charts and analytics are local calculations only; no predictions are shown.
- The debug APK is signed with the standard Android debug key, suitable for
  sideloading and testing, not for Play Store distribution.

## Roadmap (after device testing)

- RENPHO BLE integration via the `MeasurementSourceProvider` abstraction
- Additional scale manufacturers
- More body-composition metrics
- Health Connect integration (optional)
