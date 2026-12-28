<p align="center">
  <img src="app/src/main/res/drawable-nodpi/habital_emblem.jpg" width="128" alt="Habital emblem" />
</p>

<h1 align="center">Habital</h1>

<p align="center">
  A private, offline, single-player Android habit tracker with flexible scheduling, habit-science analytics, and story-driven progression.
</p>

<p align="center">
  <a href="https://github.com/PradyMan4869/Habital/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK-1A7F64?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-5.0%2B%20(API%2021)-2B9E8F?style=for-the-badge&logo=android&logoColor=white" alt="Android 5.0+" />
  <img src="https://img.shields.io/badge/Internet-None-455A64?style=for-the-badge" alt="No Internet Permission" />
</p>

---

Habital keeps habit tracking honest, quiet, and yours alone. No internet permission, no accounts, no subscriptions, and no social leaderboards. Every check-in stays on your phone and tablet.

**[Download the latest APK →](https://github.com/PradyMan4869/Habital/releases/latest)**

## Highlights

- **Flexible scheduling:** Daily, every `N` days (floating or fixed), monthly day (clamped for short months and leap years), `X` times per week (calendar Mon–Sun or rolling 7 days), and `X` times per month.
- **Three habit types:** Standard **Yes / No** habits, **Numeric** targets (proportional damage — e.g. `6,000 / 8,000` steps scores `75%`), and **Bad habits** with escalating clean-streak damage (caps at `10`) and reset on slip.
- **Categories & personalization:** Choose from 16 icons, 12 colors, and weighted categories (`Study`, `Exercise`, `Health`, `Mindfulness`, `Finance`, `Creative`, `General`).
- **RPG progression without bloat:** Create your traveler (`Scout`, `Scholar`, or `Warden`), unlock equipment over time (days `7`, `21`, `45`, `90`), earn local achievements, and progress through annual campaigns culminating on December 20.
- **Balanced damage & recovery:** Sublinear interval scaling rewards longer-gap habits fairly. Missing a day softens the next hit to a bounded floor (`0.50x`) instead of wiping progress to zero.
- **Honest logging:** Strict `00:00` local midnight cutoff. Past dates are read-only, with same-day undo for accidental taps.
- **Habit-science tracking:** Low-friction 4-item SRBAI check-ins and an optional 12-item SRHI questionnaire scored `0–100%`.
- **Local analytics:** 53-week contribution heatmap, smoothed 24-hour time-of-day curve, opportunity-normalized day-of-week bar chart, and damage-by-habit totals.
- **Offline QR sync + Smart Merge:** Sync phone and tablet using high-density QR codes (with looping multi-frame fallback). Smart Merge combines both devices, keeps the higher damage on same-day conflicts, and upgrades false miss penalties upward.
- **Manual JSON backups:** Export and import `schemaVersion: 1/2` backups via Android's Storage Access Framework. Imports validate in memory and commit atomically.
- **Phone & tablet layouts:** Bottom bar on phones (`< 600dp`), navigation rail on medium screens (`600–839dp`), and two-pane layouts on tablets (`>= 840dp`).
- **Light & dark themes:** Material 3 palette following system theme or manual toggle.

## Permissions

| Permission | Required | Purpose |
| --- | --- | --- |
| `POST_NOTIFICATIONS` | Optional | Inexact local reminders via `WorkManager` |
| `CAMERA` | Optional (`required="false"`) | Scanning QR codes for offline sync (sending needs no permission) |
| `INTERNET` | **Not declared** | Habital is 100% offline |

## Install on a Device

1. Open the [latest GitHub Release](https://github.com/PradyMan4869/Habital/releases/latest) on your Android phone or tablet (sign in to GitHub if the repo is private).
2. Download `app-debug.apk` and open it to install (allow "Install unknown apps" if prompted).
3. Updating over an older version preserves all existing progress automatically via Room migration (`MIGRATION_1_2`).

Or install over USB:

```powershell
android run --apks="app\build\outputs\apk\debug\app-debug.apk"
```

## Build & Test

Requires JDK 17 and Android SDK API 35 (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 21`).

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

## Docs

- [concepts_brief.md](concepts_brief.md) — brainstorm summary and scope decisions
- [design_draft.md](design_draft.md) — architecture, formulas, and data model
