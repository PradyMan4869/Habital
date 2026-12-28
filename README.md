# Habital

[![Latest Release](https://img.shields.io/github/v/release/PradyMan4869/Habital?include_prereleases&label=Latest%20Release)](https://github.com/PradyMan4869/Habital/releases/latest)

Habital is a private, offline, single-player Android habit tracker built with Kotlin and Jetpack Compose.

It has no internet permission, no accounts, no ads, no payments, and no leaderboards. All data stays on your device.

**[Download the latest APK](https://github.com/PradyMan4869/Habital/releases/latest)**

## Features

- **Flexible scheduling:** Daily, every `N` days (floating from last completion or fixed from an anchor date), monthly day (clamped for short months and leap years), `X` times per week (calendar Mon–Sun or rolling 7 days), and `X` times per month.
- **Honest logging:** Strict `00:00` local midnight cutoff. Past dates are read-only. You can only check off today's habits, with same-day undo.
- **Campaign progression:** Annual Fantasy Expedition story campaigns culminating on December 20, plus a short prologue for late-December starts. Boss HP calibrates dynamically to your schedule.
- **Balanced damage & recovery:** Longer-interval habits deal more damage per completion using sublinear scaling (`10 * interval^0.75`). Missing a day lowers the next completion's damage to a bounded floor (`0.50x`) and resets back to `1.0x` on completion.
- **Habit-science tracking:** Low-friction 4-item SRBAI check-ins and an optional full 12-item SRHI questionnaire normalized to `0–100%`.
- **Local analytics:** 53-week contribution heatmap, smoothed 24-hour time-of-day completion curve, and opportunity-normalized day-of-week bar chart.
- **Offline QR sync + Smart Merge:** Move or sync data between phone and tablet using high-density QR codes (with automatic multi-frame fallback for large histories). Smart Merge combines both devices, keeps the higher damage on same-day conflicts, and upgrades false miss penalties upward.
- **Manual JSON backups:** Export and import versioned `schemaVersion: 1` backups via Android's Storage Access Framework. Imports validate in memory and commit atomically.
- **Adaptive layouts:** Bottom navigation on phones (`< 600dp`), navigation rail on medium screens (`600–839dp`), and two-pane layouts on tablets (`>= 840dp`).
- **Light and dark themes:** Material 3 Fantasy Expedition palette following system theme or manual toggle.
- **Older Android support:** Runs on Android 5.0+ (`minSdk = 21`) via core library desugaring.

## Permissions

- **`POST_NOTIFICATIONS` (optional):** Inexact local reminders via `WorkManager`.
- **`CAMERA` (optional, `required="false"`):** Scanning QR codes for offline device-to-device sync. Displaying QR codes requires no permission.
- **No `INTERNET` permission.** **No storage permissions.**

## Build & Test

Requires JDK 17 and Android SDK API 35 (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 21`).

```powershell
# Run unit tests
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug
```

The debug APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

## Install on a Device

Download the APK from the [latest GitHub Release](https://github.com/PradyMan4869/Habital/releases/latest) onto your Android phone or tablet and open it to install (allow installing from unknown sources if prompted), or install over USB:

```powershell
android run --apks="app\build\outputs\apk\debug\app-debug.apk"
```

## Documentation

- [concepts_brief.md](concepts_brief.md) — brainstorm summary and scope decisions
- [design_draft.md](design_draft.md) — architecture, formulas, and data model
