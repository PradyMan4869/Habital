# Habital

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/world_banner.jpg" alt="Habital expedition banner" width="100%" />
</p>

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/habital_emblem.jpg" alt="Habital emblem" width="96" />
</p>

Habital is an offline, single-player Android habit tracker built with Jetpack Compose and Room. It has no `INTERNET` permission, no accounts, no ads, and no telemetry.

## Features (v1.4.0)

- **Flexible Scheduling:** Daily, every `N` days (floating or fixed), monthly day (keeps day 29/30/31 anchors across short months), and weekly/monthly quotas (calendar Mon-Sun or rolling 7 days).
- **Upcoming & Early Completion:** Collapsible Upcoming list with countdown labels. `EVERY_N_DAYS` habits due tomorrow can be logged early for `0.85x` damage.
- **Honest Logging:** Hard `00:00` local-midnight cutoff with today-only check-ins and same-day undo.
- **Tasks, Sub-tasks & Boss Seals:**
  - Linked tasks cast a **Boss Seal** (`0 dmg`) if left incomplete on or past their due date. Completing the task lifts the seal.
  - Standalone tasks act as **Boss Minions** and deal bonus damage scaled by completed sub-tasks.
- **Annual Expeditions & Trophy Hall:** Spoiler-free story campaigns culminating on December 20, plus a late-December prologue. Earned boss trophies stay unlocked across years.
- **Cosmetic Hero Wardrobe:** Choose a class and unlock 12 cosmetic gear pieces via streaks. Equipment never skews habit damage.
- **Habit Science & Local Analytics:** 4-item SRBAI and 12-item SRHI automaticity scoring, 53-week contribution heatmap, smoothed 24-hour completion curve, opportunity-normalized day-of-week bars, and damage-by-habit totals.
- **Local Reminders:** Doze-friendly `AlarmManager.setAndAllowWhileIdle` alarms with `BOOT_COMPLETED` recovery and a built-in Test Notification button.
- **Offline Ambient Audio:** 8 real-time procedural PCM channels (`Rain`, `Wind`, `Campfire`, `Night Crickets`, `Soft Waves`, `Distant Thunder`, `Mountain Stream`, `Soft Chimes`) with 6 presets and 0 KB of bundled audio files.
- **Manual Backup & QR Sync:** SAF JSON export/import with atomic validation, smart merge, and animated offline QR sync (optional `CAMERA` permission).
- **Offline AI Agent Bridge:** Copy a local snapshot to any external AI tool and import validated `habital_agent_v1` command batches after human preview. See [docs/AGENT_BRIDGE.md](docs/AGENT_BRIDGE.md).

## Privacy & Permissions

- **Zero `INTERNET` permission.**
- `POST_NOTIFICATIONS` (optional, for local reminders).
- `RECEIVE_BOOT_COMPLETED` (reschedules local reminders after reboot).
- `CAMERA` (optional, `required="false"`, for offline QR sync only).

## Tech Stack

- Kotlin, Jetpack Compose, Material 3 (Light & Dark themes, adaptive phone/tablet layouts)
- Room (`schemaVersion = 3`, lossless migrations `1 -> 2 -> 3`)
- DataStore Preferences
- CameraX + pure-Java ZXing (`com.google.zxing:core`) for offline QR sync
- `minSdk = 21` (core library desugaring for `java.time`), `compileSdk = 35`, `targetSdk = 35`

## Demo Media

Drop screenshots or short video clips into `docs/media/` to display them here.

## Build & Test

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
