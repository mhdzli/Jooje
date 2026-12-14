# Jooje

A private, open-source baby tracker for Android. Log feeds, sleep, diapers and more,
see daily statistics, and follow growth on WHO percentile charts. There is no internet
access, no ads, no analytics and no Google Play Services.

*Jooje* (جوجه) is Persian for "chick".

## Features

- **Today**: running timers (breastfeeding, sleep) with a live clock and a Stop button;
  time since the last feed and diaper, and how long the baby has been awake or asleep;
  a one-tap grid to log any entry; today's totals; share a plain-text summary of the day.
- **Entries**: breastfeed (left/right/both, timed), bottle (ml), solids, pump (ml),
  diaper (wet/dirty/both), sleep (timed), temperature (°C), medicine and notes. Date,
  time, duration, amount, side, contents and note can all be edited. Decimal input
  accepts both `3.5` and `3,5`.
- **History**: a timeline grouped by day, with filters by type. Tap an entry to edit
  or delete it.
- **Stats**: 7-day bar charts (feeds, bottle ml, sleep hours, diapers) comparing today
  with the average of the previous 6 days, and a 24-hour rhythm chart (one row per day:
  sleep blocks, feed dots, diaper ticks). Sleep that crosses midnight is split between
  the two days.
- **Growth**: WHO Child Growth Standards charts for weight-for-age,
  length/height-for-age, head circumference-for-age and weight-for-length. They show the
  3rd, 15th, 50th, 85th and 97th percentile curves, shade the area beyond ±2 SD, and
  give the percentile of every measurement. Corrected age is available for babies born
  early (up to 24 months).
- **Settings**: several babies with a switcher in the top bar, feeding reminders
  (2–4 h after the start of the last feed), JSON backup export and import through the
  system file picker, and an About section.
- Material 3 with dynamic colour on Android 12+, light and dark theme, all strings in
  `strings.xml` ready for translation.

## Privacy

- The app has no `INTERNET` permission, so it cannot send anything anywhere.
- No ads, analytics, crash reporting or Google Play Services.
- Data is kept in a local database on the phone. Android cloud backup is turned off.
  A direct phone-to-phone transfer, when setting up a new phone, keeps the data.
- A JSON backup is written only when you export one, to a place you choose.
- The only permissions are notifications (for reminders, requested when you turn
  them on) and starting at boot (to set reminder alarms again after a restart).

## Building

Requirements: JDK 17 or newer (21 recommended) and the Android SDK with platform
**37.2** (`platforms;android-37.2`).

```sh
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug              # Android lint
```

Set `sdk.dir` in `local.properties`, or `ANDROID_HOME`, to your SDK location.

The toolchain is AGP 9.5, Kotlin 2.5 (through AGP's built-in Kotlin support), KSP 2.3,
Compose BOM 2026.12, Room 2.8 and Gradle 9.9. All versions are in
`gradle/libs.versions.toml`. The GitHub Actions workflow in `.github/workflows/build.yml`
runs the tests and lint, and uploads the debug APK as an artifact.

### Project layout

```
app/src/main/java/io/github/jooje/
  data/        Room entities, DAOs, database, preferences
  domain/      Pure Kotlin logic: daily statistics, backup format, decimal input,
               reminder timing
  domain/growth/  LMS maths, WHO table loader, corrected age, chart model
  reminders/   AlarmManager scheduling, notification and boot receivers
  ui/          Compose screens, charts, dialogs, theme and formatting
app/src/main/assets/who/   WHO LMS tables (CSV), see the README there
app/schemas/               Exported Room schemas, for future migrations
tools/anthro_to_csv.py     Regenerates the CSV tables from WHO's anthro package
```

### Notes for contributors

- Values are stored in metric units. All unit formatting goes through `ui/format/Fmt.kt`
  so that imperial units can be added in one place.
- Event types are stored by name: add new types, but never rename existing ones.
- Change the database schema only with a version bump and a migration. The exported
  schemas in `app/schemas` make migration tests possible.

## Growth chart maths

For each age (or length), the WHO tables give L (Box-Cox power), M (median) and
S (coefficient of variation).

- Value at z-score Z: `X = M·(1 + L·S·Z)^(1/L)`, or `X = M·exp(S·Z)` when L = 0.
- z-score of a measurement: `z = ((X/M)^L − 1) / (L·S)`; percentile = Φ(z).
- For weight-for-age and weight-for-length, WHO's restricted method is used beyond
  ±3 SD: `z* = 3 + (X − SD3)/(SD3 − SD2)` above, and
  `z* = −3 + (X − SD3neg)/(SD2neg − SD3neg)` below. Such values are marked
  "beyond 3 SD – please check".
- Ages between table rows, and lengths between the 0.1 cm rows, are linearly
  interpolated. Nothing is extrapolated: measurements after 5 years (day 1826), or
  outside 45–110 cm for weight-for-length, are listed as outside the WHO range.
  Weight-for-length is used only for measurements taken before 2 years.
- Corrected age = actual age − (due date − birth date). It is used up to an actual
  age of 24 months.

The unit tests check the formulas (including the spec's example L = −0.1600954,
M = 9.4765003, S = 0.11218624 → 5th percentile 7.90 kg; those particular parameters
are CDC 2000 values for boys at 9.5 months). They also check the round trip
value → z → value, and compare computed curves with the SD columns that WHO publishes
in its "expanded tables" on who.int.

**The charts are for information only and do not replace advice from a doctor,
midwife or health visitor.**

## Data sources

- **WHO Child Growth Standards** (World Health Organization, 2006). The LMS tables for
  weight-for-age, length/height-for-age, head circumference-for-age (by day, 0–1826)
  and weight-for-length (45–110 cm) come from WHO's own R package
  [`anthro`](https://github.com/WorldHealthOrganization/anthro), files
  `data-raw/growthstandards/*.txt` at commit `b776d8a12b1c97369c748b561159fd2ec4f4db58`.
  WHO is the copyright holder and publishes the package under **GPL-3.0**.
  `tools/anthro_to_csv.py` converts them to the CSV files in `app/src/main/assets/who/`.
  Only these data tables are used, not the package's code or the WHO Anthro desktop
  software.

  The tables were checked against the "expanded tables" that WHO publishes as Excel
  files on <https://www.who.int/tools/child-growth-standards/standards>: all 12,264
  rows that both cover are identical. (The Excel files run on to day 1856; `anthro`
  stops at day 1826, exactly 5 years.)

  Jooje is not affiliated with or endorsed by WHO.
- **Icons**: navigation and action icons are paths from Google's
  [Material Icons](https://github.com/google/material-design-icons) (Apache License 2.0).
  The launcher icon is original.

## Naming

Checked in December 2026:

- **Google Play, Apple App Store, F-Droid**: no app named Jooje.
- **GitHub**: no project named Jooje, and the account name `jooje` is free. Register
  it so that the application ID `io.github.jooje` belongs to you.
- Use the spelling "Jooje": the account `joojeh` is taken, and that spelling is used
  by unrelated security-tool repositories.
- Not checked: Iranian app stores (Cafe Bazaar, Myket).

## Planned

A home-screen widget per baby, a diary with photos, a vaccination schedule, a teeth
chart, imperial units, and optional encrypted sync between parents' phones.

## Licence

Copyright © 2026 Jooje contributors.

The source code is free software: you can redistribute it and/or modify it under the
terms of the GNU General Public License as published by the Free Software Foundation,
either version 3 of the License, or (at your option) any later version
(GPL-3.0-or-later). See [LICENSE](LICENSE).

The WHO tables in `app/src/main/assets/who/` are © World Health Organization and
licensed under GPL-3.0 (from WHO's `anthro` package); see [Data sources](#data-sources).
Because they are GPL-3.0 only, a built app that includes them is distributed under
GPL-3.0.
