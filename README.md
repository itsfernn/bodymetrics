<p align="center">
  <img src="docs/logo.svg" width="112" alt="BodyMetrics logo" />
</p>

<h1 align="center">BodyMetrics</h1>

<p align="center">
  <em>A private, offline body-composition tracker for Android — manual entry, weekly &amp; monthly analytics, reference ranges, goals, and RENPHO Bluetooth.</em>
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" />
  <img alt="Room" src="https://img.shields.io/badge/Room-SQLite-0B6E4F" />
  <img alt="minSdk" src="https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white" />
</p>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-overview.png" width="230"/><br/><sub><b>Overview</b> — trend, goal pace, ranges</sub></td>
    <td align="center"><img src="docs/screenshots/02-analytics.png" width="230"/><br/><sub><b>Analytics</b> — weekly / monthly</sub></td>
    <td align="center"><img src="docs/screenshots/03-goals.png" width="230"/><br/><sub><b>Goals</b> — progress &amp; target date</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/04-history.png" width="230"/><br/><sub><b>History</b> — filter &amp; edit</sub></td>
    <td align="center"><img src="docs/screenshots/05-settings.png" width="230"/><br/><sub><b>Settings</b> — profile &amp; Material You</sub></td>
    <td align="center"><img src="docs/screenshots/06-ranges.png" width="230"/><br/><sub><b>Reference ranges</b> — BMI / fat / FFMI</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/07-entry.png" width="230"/><br/><sub><b>Manual entry</b></sub></td>
    <td align="center"><img src="docs/screenshots/08-ble.png" width="230"/><br/><sub><b>RENPHO scale</b></sub></td>
    <td></td>
  </tr>
</table>

---

## Features

- **Dashboard / Overview**
  - Weight trend with individual measurements **and** a 7-day rolling average
  - Ranges: 7D · 30D · 90D · 1Y · All
  - **Goal pace line** across the selected interval (average daily pace needed to hit the goal by its date)
  - **Reference-range scales** for BMI, body fat and FFMI — coloured bands, a marker at your value, a category tag and a short explanation
- **Manual measurements** — date/time, weight, optional body-fat %, optional muscle mass, notes; create / edit / delete; live derived preview; input validation
- **Analytics** — Weekly/Monthly toggle with summary cards, an interactive-free composition chart (weight + lean + muscle with printed values), body-fat trend, and long-term summary
- **History** — chronological list, date-range filters, edit & delete
- **Goals** — target weight / body fat / FFMI, optional target date, progress from your first log
- **Profile** — height, optional date of birth, kg/lb units, first day of week, theme, optional reference sex, **Material You** (adaptive) colour toggle
- **Bluetooth scale** — RENPHO ES-CS20M / ES-26BB family over the 0x55AA protocol (weight + impedance-derived body composition)
- **Data** — local Room DB, CSV export/import, full JSON backup/restore, demo data, clear-all

No accounts, no cloud, no ads, no telemetry.

## Architecture

```
app/src/main/java/com/bodymetrics/app/
├── data/      Room entities, DAOs, repositories, CSV/JSON codecs, demo data
├── domain/    Models, pure calculations (BMI, FFMI, analytics, ranges), input validation
├── ble/       RENPHO protocol parser, body-composition math, GATT manager
└── ui/        Compose theme, navigation, screens + ViewModels
```

- **MVVM** with Kotlin `Flow`/`StateFlow`, coroutines, and Room.
- All values are stored in metric; conversion happens only at the UI boundary.
- Business logic in `domain/` is pure and unit-tested.
- BLE is isolated in `ble/` and feeds the normal `MeasurementRepository` with source `RENPHO`.

## Build & install

Requirements: JDK 17+, Android SDK `android-35`, build-tools, and a device on Android 8.0+ (API 26).

```bash
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew :app:assembleDebug       # APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest   # unit tests
```

Install over ADB (USB or wireless debugging):

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the project in Android Studio and press **Run**.

## Testing

76 JVM unit tests cover BMI/fat-mass/lean-mass/FFMI math, weekly &amp; monthly averages, latest-week snapshots, rolling averages, goal pace interpolation, reference-range bands, input validation, CSV round-trips, JSON backup round-trips, and RENPHO frame parsing + impedance composition.

Report: `app/build/reports/tests/testDebugUnitTest/index.html`

## RENPHO Bluetooth

Targets the **ES-CS20M / ES-26BB** family (service `0x1A10`, notify `0x2A10`, write `0x2A11`; live frame `0x14`, offline `0x15`; standard `0x2A9D` fallback). Body-fat / muscle are derived from impedance **only** when height, date of birth and reference sex are set; weight is always saved. The protocol/math are unit-tested but **not yet verified on physical hardware**.

## Data formats

CSV (canonical, used by export/import):

```csv
timestamp,weight_kg,body_fat_percent,muscle_mass_kg,notes,source
2026-12-10T07:30:00Z,79.1,22.2,34.5,"Morning weigh-in",MANUAL
```

JSON backup contains profile, goals and all measurements; restore merges new records.

## Notes

- Reference ranges are general guidance, not medical advice.
- DB migrations (v1→v4) preserve existing data.
- Debug APK is signed with the standard debug key (sideload only, not for Play).
