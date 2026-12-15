# Jooje

A private, open-source baby tracker for Android. Log feeds, sleep, diapers and more,
see daily statistics, and follow growth on WHO or CDC percentile charts. There is no internet
access, no ads, no analytics and no Google Play Services.

*Jooje* (جوجه) is Persian for "chick".

## Screenshots

<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" alt="Today: running sleep timer, time since the last feed and diaper, and log buttons">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" alt="History grouped by day">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="200" alt="Stats: 7-day bar charts with the average of the previous 6 days">
</p>
<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="200" alt="WHO weight-for-age chart from birth to 9 years with the measurements">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="200" alt="The same chart zoomed in around 5 years">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="200" alt="CDC height-for-age chart">
</p>
<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="200" alt="Measurement list with coloured W, H and HC values, percentiles and a note">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="200" alt="Measurement list with dates in the Persian (Khorshidi) calendar">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/9.png" width="200" alt="Settings: babies, reminders and the calendar choice">
</p>

## Features

- **Today**: running timers (breastfeeding, sleep) with a live clock and a Stop button;
  time since the last feed and diaper, and how long the baby has been awake or asleep;
  a one-tap grid to log any entry; today's totals; share a plain-text summary of the day.
- **Entries**: breastfeed (left/right/both, timed), bottle (ml), solids, pump (ml),
  diaper (wet/dirty/both), sleep (timed), temperature (°C), medicine and notes. Date,
  time, duration, amount, side, contents and note can all be edited. Decimal input
  accepts `3.5`, `3,5` and `۳٫۵`.
- **History**: a timeline grouped by day, with filters by type. Tap an entry to edit
  or delete it.
- **Stats**: 7-day bar charts (feeds, bottle ml, sleep hours, diapers) comparing today
  with the average of the previous 6 days, and a 24-hour rhythm chart (one row per day:
  sleep blocks, feed dots, diaper ticks). Sleep that crosses midnight is split between
  the two days.
- **Growth**: percentile charts for weight-for-age, length/height-for-age, head
  circumference-for-age and weight-for-length, from one of two references:
  - **WHO**: the Child Growth Standards from birth to 5 years, continued by the WHO
    Reference 2007 (weight to 10 years, height to 19 years);
  - **CDC (US)**: the CDC 2000 charts, infant charts to 2 years, then 2–20 years
    (head circumference to 3 years).

  They show the 3rd, 15th, 50th, 85th and 97th percentile curves, shade the area beyond
  ±2 SD, and give the percentile of every measurement. A dashed line marks where one
  table hands over to the next. Charts zoom with a pinch, a double-tap or the buttons
  below them. Each measurement can have a name or note; in the list, weight (W),
  length/height (H), head circumference (HC) and age have their own colours. Corrected
  age is available for babies born early (up to 24 months).
- **Settings**: several babies with a switcher in the top bar, feeding reminders
  (2–4 h after the start of the last feed), the calendar (Gregorian, or Persian (Khorshidi,
  the Solar Hijri calendar), chosen automatically on a phone set to Persian), JSON backup export and import
  through the system file picker, and an About section.
- Material 3 with dynamic colour on Android 12+, light and dark theme.
- **Languages**: English and Persian (فارسی), following the phone's language. On Android
  13+ a language can also be chosen for Jooje alone, from Settings. See
  [Adding a language](#adding-a-language).

## Privacy

- The app has no `INTERNET` permission, so it cannot send anything anywhere.
- No ads, analytics, crash reporting or Google Play Services.
- Data is kept in a local database on the phone. Android cloud backup is turned off.
  A direct phone-to-phone transfer, when setting up a new phone, keeps the data.
- A JSON backup is written only when you export one, to a place you choose.
  It is plain JSON with readable dates ("2026-12-14") and UTC times
  ("2026-12-14T08:30:00Z"), format version 2; version 1 files from Jooje 0.1 still import.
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
app/src/main/java/io/github/mhdzli/jooje/
  data/        Room entities, DAOs, database, preferences
  domain/      Pure Kotlin logic: daily statistics, backup format, decimal input,
               reminder timing
  domain/growth/  LMS maths, references and table loader, corrected age, chart model
               and zoom
  reminders/   AlarmManager scheduling, notification and boot receivers
  ui/          Compose screens, charts, dialogs, theme and formatting
app/src/main/assets/who/   WHO LMS tables (CSV), see the README there
app/src/main/assets/cdc/   CDC 2000 LMS tables (CSV), see the README there
app/schemas/               Exported Room schemas, for future migrations
tools/growth_tables.py     Regenerates all the CSV tables from their sources
```

### Notes for contributors

- Values are stored in metric units. All unit formatting goes through `ui/format/Fmt.kt`
  so that imperial units can be added in one place.
- Event types are stored by name: add new types, but never rename existing ones.
- Change the database schema only with a version bump and a migration. The exported
  schemas in `app/schemas` make migration tests possible.

## Growth chart maths

For each age (or length), the WHO and CDC tables give L (Box-Cox power), M (median)
and S (coefficient of variation). Every table is stored with ages in days; monthly
ages are converted with 30.4375 days per month, as WHO and CDC count them.

- Value at z-score Z: `X = M·(1 + L·S·Z)^(1/L)`, or `X = M·exp(S·Z)` when L = 0.
- z-score of a measurement: `z = ((X/M)^L − 1) / (L·S)`; percentile = Φ(z).
- With the WHO reference, for weight-for-age and weight-for-length, WHO's restricted
  method is used beyond
  ±3 SD: `z* = 3 + (X − SD3)/(SD3 − SD2)` above, and
  `z* = −3 + (X − SD3neg)/(SD2neg − SD3neg)` below. Such values are marked
  "beyond 3 SD – please check". The CDC reference uses the plain LMS z-score.
- A chart may join tables: WHO's 0–5 standards end at day 1826 and the 2007
  reference starts at 60 months (day 1826.25); CDC's infant charts are used below
  24 months and its 2–20 year charts from 24 months.
- Ages between table rows, and lengths between rows, are linearly interpolated.
  Nothing is extrapolated: measurements outside a chart's range (for example WHO
  weight after 10 years) are listed as outside it. Weight-for-length is used for
  measurements taken before 2 years (WHO) or 3 years (CDC).
- Corrected age = actual age − (due date − birth date). It is used up to an actual
  age of 24 months.

The unit tests check the formulas (including the spec's example L = −0.1600954,
M = 9.4765003, S = 0.11218624 → 5th percentile 7.90 kg; those particular parameters
are CDC 2000 values for boys at 9.5 months). They also check the round trip
value → z → value, compare computed curves with the SD columns that WHO publishes
in its "expanded tables" on who.int, and check the joins between tables.

**The charts are for information only and do not replace advice from a doctor,
midwife or health visitor.**

## Data sources

- **WHO Child Growth Standards** (World Health Organization, 2006). The LMS tables for
  weight-for-age, length/height-for-age, head circumference-for-age (by day, 0–1826)
  and weight-for-length (45–110 cm) come from WHO's own R package
  [`anthro`](https://github.com/WorldHealthOrganization/anthro), files
  `data-raw/growthstandards/*.txt` at commit `b776d8a12b1c97369c748b561159fd2ec4f4db58`.
  WHO is the copyright holder and publishes the package under **GPL-3.0**.
- **WHO Reference 2007** for 5–19 years. Weight-for-age (61–120 months) and
  height-for-age (61–228 months) come from WHO's R package
  [`anthroplus`](https://github.com/WorldHealthOrganization/anthroplus), files
  `data-raw/growthstandards/wfawho2007.txt` and `hfawho2007.txt` at commit
  `7cfcdb39026e9a55de55732bc3cf14c82261bcf7`, © WHO, **GPL-3.0 or later**.
- **CDC 2000 growth charts** (US Centers for Disease Control and Prevention): the LMS
  files `wtageinf.csv`, `lenageinf.csv`, `hcageinf.csv`, `wtleninf.csv`, `wtage.csv` and
  `statage.csv` from <https://www.cdc.gov/growthcharts/data/zscore/>. A work of the US
  government, in the **public domain**.

  `tools/growth_tables.py` converts all of these to the CSV files in
  `app/src/main/assets/`. Only the data tables are used, not the packages' code or
  the WHO Anthro desktop software.

  The tables were checked against the "expanded tables" that WHO publishes as Excel
  files on <https://www.who.int/tools/child-growth-standards/standards>: all 12,264
  rows that both cover are identical. (The Excel files run on to day 1856; `anthro`
  stops at day 1826, exactly 5 years.)

  The CDC files downloaded from cdc.gov were compared with the Internet Archive's
  copies of the same URLs: every L, M and S value is identical.

  Jooje is not affiliated with or endorsed by WHO or the CDC.
- **Persian calendar**: conversion with Kazimierz M. Borkowski's published algorithm
  (the one used by the common "jalaali" libraries), checked in the unit tests against
  ICU for every day from 1900 to 2100.
- **Icons**: navigation and action icons are paths from Google's
  [Material Icons](https://github.com/google/material-design-icons) (Apache License 2.0).
  The launcher icon is original.

## Adding a language

Adding a language means adding one file; no Kotlin code changes. German (`de`) is the
example here.

1. **Copy the English texts.** Copy `app/src/main/res/values/strings.xml` to
   `app/src/main/res/values-de/strings.xml`. The folder is `values-` plus the
   [two-letter language code](https://en.wikipedia.org/wiki/List_of_ISO_639_language_codes).
   For a regional variant add `-r` and the country: `values-pt-rBR`.
2. **Translate the text between the tags.** Leave every `name="..."` as it is.
   - Keep placeholders such as `%1$s` and `%2$d` exactly. You may change their order:
     `%2$s – %1$s` is fine.
   - Write an apostrophe as `\'`, `&` as `&amp;` and `<` as `&lt;`.
   - `<plurals>`: give the forms your language needs (`one`, `few`, `many`, `other`, ...);
     `other` is always required. See the
     [CLDR plural rules](https://www.unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html).
   - `ordinal_st`, `ordinal_nd`, `ordinal_rd` and `ordinal_th` are the English endings in
     "62nd percentile". Use your language's form in all four: `%1$s.` in German, or just
     `%1$s` if it needs no ending.
   - `abbr_weight`, `abbr_height`, `abbr_head` are the short labels in the measurement list.
   - Right-to-left languages: start each text with a word in your own script. A Latin
     first word (such as "CDC") turns the whole line left-to-right.
   - Not finished? Delete the lines you haven't translated. Android shows the English
     text for them.
3. **Check it.** `./gradlew testDebugUnitTest lintDebug` fails if a placeholder is wrong
   or a text name doesn't exist, and lists missing texts as warnings in
   `app/build/reports/lint-results-debug.html`.
4. **Look at it on a phone.** Install the debug build and switch the language. Check that
   long words fit in the bottom bar, the chips and the chart labels.
5. **Optional: translate the store listing.** Copy `fastlane/metadata/android/en-US/` to
   `fastlane/metadata/android/de-DE/` (without `images/`, unless you have screenshots in
   your language) and translate `title.txt` (up to 30 characters), `short_description.txt`
   (up to 80) and `full_description.txt`.

The rest is automatic: the language appears in Android's per-app language list, and
numbers, dates, times and layout direction follow it. New English texts go into
`values/strings.xml` first; never put user-visible text directly in Kotlin code.

## Naming

*Jooje* (جوجه) is Persian for "chick". Checked in December 2026: no app named Jooje on
Google Play, the Apple App Store or F-Droid (Iranian app stores not checked). The
application ID is `io.github.mhdzli.jooje`; the source is at <https://github.com/mhdzli/Jooje>.

## Releases

See [fdroid/README.md](fdroid/README.md) for F-Droid and IzzyOnDroid. In short: create
the signing key once with `bash tools/create-release-key.sh` (it stays outside the
repository; `keystore.properties` is ignored by git), then `./gradlew assembleRelease`.
Without a key the release APK is built unsigned, as F-Droid expects.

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
licensed under GPL-3.0 (`anthro`) and GPL-3.0-or-later (`anthroplus`); the CDC tables
in `app/src/main/assets/cdc/` are in the public domain. See [Data sources](#data-sources).
Because the `anthro` tables are GPL-3.0 only, a built app that includes them is
distributed under GPL-3.0.
