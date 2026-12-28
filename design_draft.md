# Habital — Design Document

*   **Author:** Pradyumna Seethamraju
*   **Status:** Draft
*   **Date:** 2026-12-27

--------------------------------------------------------------------------------

## Overview

Habital is a single-player, offline, native Android (Jetpack Compose) habit tracker with zero network access (no `INTERNET` permission), zero monetization, zero social features, `POST_NOTIFICATIONS` as its sole runtime permission, and manual Storage Access Framework (SAF) JSON export/import for backups. It combines flexible Loop-style interval scheduling, Self-Report Habit Index (SRHI) / Self-Report Behavioral Automaticity Index (SRBAI) automaticity tracking, local analytics (year heatmap, time-of-day completion curve, opportunity-normalized day-of-week bar chart), and annual Fantasy Expedition story campaigns culminating on December 20th.

This project also serves as a focused stepping-stone Android app built before the author's larger primary project, so domain logic is separated into pure Kotlin modules that can be unit-tested independently of Compose and Room.

## The Problem

Existing habit trackers fail the author in two opposite ways:

1. **Monetized gamified trackers (Habitica):** Dropped after ~2 months because of payment prompts and hollow progression (random gear, gold, and pets with no clear tie to real habit formation or lasting story payoff).
2. **Minimalist trackers (Loop Habit Tracker):** Used for nearly a year, where flexible interval scheduling works well, but the experience becomes a dry checkbox chore with no narrative arc or milestone incentive to keep opening the app.

At the same time, most mainstream trackers rely on fragile streaks (where missing a single day resets progress to zero and causes abandonment) and ignore behavioral automaticity (SRHI). Many also collect analytics, require accounts, or lock features behind subscriptions.

Habital addresses both problems in one strictly local app:

* It keeps Loop-style interval scheduling while replacing fragile streaks with sublinear interval-scaled boss damage and a bounded soft miss penalty.
* It replaces hollow loot drops with annual Fantasy Expedition campaigns culminating on December 20th, plus a short Winter Prologue (`Dec 21–Dec 31`) for late-December starts.
* It measures habit formation directly with low-friction 4-item SRBAI check-ins and an optional 12-item SRHI questionnaire.
* It enforces strict honesty on habit logging: hard `00:00` midnight day cutoffs (no night-owl rollover) and no editing or backfilling past dates (today-only check-ins with same-day undo).

## Goals

*   **Offline & private by construction:** Zero `INTERNET` permission in `AndroidManifest.xml`, zero telemetry, zero accounts, zero external SDKs.
*   **Single runtime permission:** Only `POST_NOTIFICATIONS` for inexact local reminders via `WorkManager`; manual SAF document picker for JSON backups with no storage permissions.
*   **Flexible scheduling engine:** Support daily, every `N` days (`floating` from last completion or `fixed` from anchor date, selectable per habit), monthly (with day 29/30/31 clamping that retains the original anchor), and `X` times per week/month (`calendar week Mon–Sun` or `rolling 7 days`, selectable per habit).
*   **Honest logging:** Hard `00:00` local-midnight logical day cutoff. Past dates are strictly read-only; only today's due/active habits can be logged, with same-day undo for accidental taps.
*   **Meaningful solo gamification:** Annual Fantasy Expedition story campaigns bundled as declarative JSON (`assets/campaigns/`), culminating on December 20th, with a Winter Prologue covering `Dec 21–Dec 31`. Sublinear interval damage scaling (`base * interval^0.75`), bounded soft miss penalty (`>= 0.5x`) with recovery to `1.0x` on next completion, and dynamic Boss HP calibrated to expected scheduled damage.
*   **Habit-science tracking:** Low-friction 4-item SRBAI check-ins triggered at low cadence (biweekly/chapter milestones) plus optional full 12-item SRHI on demand inside each habit's detail screen, mapped to a `0–100%` automaticity score.
*   **Actionable local analytics:** Keizoku-style year contribution heatmap, smoothed time-of-day completion curve (using real `completedAtInstant` timestamps), and day-of-week bar chart normalized against scheduled opportunities.
*   **Clean, lively UI:** Material 3 light and dark themes (follow system + user toggle) using a structured Fantasy Expedition palette (warm off-white / deep slate surfaces, emerald/teal primary, warm amber/ochre accents, coral/ember boss and penalty tones).
*   **Stepping-stone code quality:** Pure-Kotlin domain modules (`scheduling`, `campaign`, `srhi`) with unit tests covering edge cases before wiring Room and Compose UI.

## Non-Goals

*   Cloud sync, cross-device auto-backup, or background Drive integration.
*   Exact alarm-clock precision reminders (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`).
*   Social features, friends, guilds, leaderboards, accounts, or monetization of any kind.
*   Night-owl logical-day rollover past `00:00` or retroactive editing/backfilling of past dates.
*   Gear drops, currencies, avatars, pets, HP-death mechanics, or streak-reset-to-zero penalties.
*   Procedurally generated infinite lore or in-app campaign editor.
*   Retroactively rewriting past scheduled history when editing a habit's frequency.
*   Home screen widgets, Wear OS companion, or desktop client in v1.

## Open Questions

All initial open questions from drafting have been resolved in the Technical Plan below:

*   **Exact Boss HP recalibration policy:** Resolved — lock `damageDealtTotal` and recompute remaining expected damage over `[tomorrow .. campaignEndDate]` at an `0.85` realistic completion factor.
*   **Notification digest vs. per-habit reminders:** Resolved — start with a single configurable daily expedition digest plus optional per-habit preferred reminder hour using inexact `WorkManager` jobs (`POST_NOTIFICATIONS` only).
*   **Exact SRBAI/SRHI Likert scale:** Resolved — `1–5` agreement scale mapped cleanly to `0–100%` for compact mobile touch targets.

## Critical User Journeys (CUJs)

### CUJ 1: First Launch on December 27th (Winter Prologue Onboarding)

*   **Given**: A fresh install of Habital with no existing local data on `2026-12-27`.
*   **When**: The user opens the app, skips or grants `POST_NOTIFICATIONS`, creates two habits (one daily, one floating every 5 days), and taps complete on today's due habits.
*   **Then**: The app enrolls the user in the **Winter Prologue** (`Dec 27–Dec 31`) instead of an already-ended 2026 campaign. Boss HP is calibrated for the remaining prologue window, damage reflects sublinear interval scaling, and the user transitions cleanly into the 2027 Fantasy Expedition campaign on `2027-01-01`.

### CUJ 2: Daily Check-In, Soft Miss Penalty, and Recovery

*   **Given**: A daily habit and a fixed 20-day habit exist; the user missed the daily habit yesterday (`2026-12-26`).
*   **When**: Today (`2026-12-27`), the user views the Today screen and taps complete on both habits; then accidentally taps undo and re-completes the daily habit.
*   **Then**: The UI shows the daily habit is in a softened recovery state (e.g., `0.85x` or `0.6x`, never `0x`) while the 20-day habit deals higher sublinear damage than the daily habit. Undoing cleanly restores pre-tap Boss HP and event state; re-completing restores the daily habit's next multiplier back to `1.0x`. Past dates remain non-editable.

### CUJ 3: Mid-Year Schedule Edit Without History Corruption

*   **Given**: A habit has 40 days of history as a daily habit.
*   **When**: The user edits the habit's schedule to "3 times per week (rolling 7 days)".
*   **Then**: A new effective-dated schedule rule takes effect starting today (`effectiveFromDate`). Historical heatmap cells, missed/scheduled ratios, and past damage dealt remain computed against the old daily rule.

### CUJ 4: Periodic Automaticity Check-In (SRBAI / SRHI)

*   **Given**: A habit reaches its scheduled check-in cadence (e.g., 14 days active or a campaign chapter milestone).
*   **When**: The user opens the non-blocking SRBAI Mastery Check prompt (4 Likert items) or opens the optional full 12-item SRHI inside the habit detail screen.
*   **Then**: The response is stored with the date, mapped to a `0–100%` automaticity score, and displayed over time in the habit detail view alongside its schedule analytics.

### CUJ 5: Reviewing Analytics (Heatmap, Time-of-Day, Day-of-Week)

*   **Given**: Several weeks of completion events exist across morning and evening hours and across daily and interval habits.
*   **When**: The user opens the Analytics tab or a specific habit's detail view.
*   **Then**: The app renders a Keizoku-style year contribution heatmap, a smoothed time-of-day completion curve based on actual completion timestamps, and a day-of-week bar chart normalized against scheduled opportunities (with clean empty states when data is sparse).

### CUJ 6: Manual Local Backup Export & Atomic Import

*   **Given**: The user wants to migrate phones or safeguard local data.
*   **When**: The user exports a `schemaVersion: 1` JSON file via SAF, then imports it on a fresh install (or imports a malformed file).
*   **Then**: Valid imports show a pre-import summary (habit count, event count, campaign year) and replace the local database atomically inside a transaction. Malformed or incompatible files are rejected with a clear message before any existing data is modified.

## Technical Plan (Architecture)

### High-Level Layered Architecture

Habital is a single-module Gradle Android project (`app`) structured into strict package layers so that all business logic under `domain/` is pure Kotlin (no Android, Room, or Compose imports) and runs directly on the JVM with fast unit tests.

```text
+----------------------------------------------------------------------+
|                          ui/ (Jetpack Compose)                       |
|  TodayScreen | CampaignScreen | AnalyticsScreen | HabitDetailScreen  |
|  HabitEditorSheet | SrhiCheckInSheet | SettingsBackupScreen          |
|  Material 3 Fantasy Expedition Theme (Light & Dark color tokens)     |
+----------------------------------+-----------------------------------+
                                   | StateFlow / UiEvent
+----------------------------------v-----------------------------------+
|                        domain/ (Pure Kotlin)                         |
|  scheduling/   ScheduleEvaluator, IntervalModes, LogicalClock        |
|  campaign/     DamageCalculator, BossHpCalibrator, CampaignEngine    |
|  srhi/         SrhiScorer, SrbaiCadenceChecker                       |
|  analytics/    HeatmapBuilder, TimeOfDayCurve, DayOfWeekNormalizer   |
+----------------------------------+-----------------------------------+
                                   | Repository Interfaces
+----------------------------------v-----------------------------------+
|                      data/ (Android / Local Only)                    |
|  local/        Room DB (HabitalDatabase, DAOs, Entities)             |
|  campaigns/    AssetCampaignRepository (JSON packs in assets/)       |
|  backup/       SafBackupManager (kotlinx.serialization v1 envelope)  |
|  notifications/ ReminderScheduler (WorkManager, POST_NOTIFICATIONS)  |
|  preferences/  DataStore Preferences (theme, digest hour, active ID) |
+----------------------------------------------------------------------+
```

No `INTERNET` permission is declared in `AndroidManifest.xml`. Only `POST_NOTIFICATIONS` is requested at runtime (optional; the app works completely without it).

### Data Model & Event-Sourced Storage (Room)

Past history is never mutated when a habit's schedule changes. Instead, completion events and schedule rules are append-only:

*   **`habits` (`HabitEntity`):** `id` (UUID), `title`, `description`, `categoryColorHex`, `iconKey`, `isArchived`, `createdAtDate` (ISO-8601 `LocalDate`), `reminderHour` (nullable Int `0..23`), `reminderMinute` (nullable Int `0..59`), `sortOrder`.
*   **`schedule_rules` (`ScheduleRuleEntity`):** `id`, `habitId` (FK), `version` (Int), `effectiveFromDate` (`LocalDate`), `type` (`DAILY`, `EVERY_N_DAYS`, `MONTHLY_DAY`, `WEEKLY_QUOTA`, `MONTHLY_QUOTA`), `intervalDays` (nullable Int), `intervalAnchorMode` (`FLOATING` | `FIXED`), `anchorDate` (`LocalDate`), `monthlyAnchorDay` (nullable Int `1..31`), `quotaTarget` (nullable Int), `quotaWindowMode` (`CALENDAR` | `ROLLING`).
*   **`completion_events` (`CompletionEventEntity`):** `id`, `habitId` (FK), `logicalDate` (`LocalDate`, strict `00:00` local cutoff), `completedAtEpochMs` (Long), `utcOffsetMinutes` (Int), `scheduleRuleId` (FK snapshot), `baseDamage` (Double), `penaltyMultiplier` (Double), `damageDealt` (Int), `missedCountBeforeTap` (Int). Unique constraint on `(habitId, logicalDate)` for single-check habits; indexed by `logicalDate` and `habitId`.
*   **`pause_periods` (`PausePeriodEntity`):** `id`, `habitId` (nullable FK — `null` pauses all habits for vacation), `startDate`, `endDate` (nullable while active). Days inside a pause period never increment `missedCount` or reduce Day-of-Week denominators.
*   **`srhi_responses` (`SrhiResponseEntity`):** `id`, `habitId` (FK), `instrument` (`SRBAI_4` | `SRHI_12`), `logicalDate` (`LocalDate`), `itemScoresJson` (list of Int `1..5`), `normalizedPercent` (Double `0.0..100.0`).
*   **`campaign_states` (`CampaignStateEntity`):** `campaignId` (PK), `year` (Int), `isPrologue` (Boolean), `startDate`, `endDate`, `bossMaxHp` (Int), `damageDealtTotal` (Int), `isCompleted` (Boolean), `lastCalibratedDate` (`LocalDate`).

### Domain Algorithms & Exact Formulas

#### 1. Flexible Scheduling Engine (`domain/scheduling/`)
*   **Hard midnight cutoff:** `logicalDate` is always derived from `LocalDate.now(zoneId)` at the moment of the tap. Past dates are strictly read-only (`canToggle(date, today) == (date == today)`).
*   **`DAILY`:** Due every day unless paused.
*   **`EVERY_N_DAYS` (`FLOATING`):** Next due date is `lastCompletionDate + N days`. If never completed, due on `effectiveFromDate`. Overdue days after due date increment `missedCount` by 1 per day.
*   **`EVERY_N_DAYS` (`FIXED`):** Due when `(date - anchorDate) % N == 0`. Missing a scheduled slot increments `missedCount` by 1 per missed slot.
*   **`MONTHLY_DAY`:** Keeps `monthlyAnchorDay` (`1..31`). For shorter months (e.g., anchor `31` in February), clamps to `min(monthlyAnchorDay, yearMonth.lengthOfMonth())` without overwriting the stored anchor day (so March restores to `31`, leap-year Feb uses `29`).
*   **`WEEKLY_QUOTA` (`CALENDAR`):** Mon–Sun window; target is `X` completions in the current ISO week. Missed deficit at week rollover increments `missedCount`.
*   **`WEEKLY_QUOTA` (`ROLLING`):** Rolling trailing 7 days `[today - 6 .. today]`; due whenever completions in window `< X`.
*   **`MONTHLY_QUOTA`:** Calendar month window with target `X` completions.

#### 2. Damage Scaling & Soft Miss Penalty (`domain/campaign/`)
*   **Effective interval (`effectiveIntervalDays`):**
    *   `DAILY`: `1.0`
    *   `EVERY_N_DAYS`: `intervalDays.toDouble()`
    *   `MONTHLY_DAY`: `30.0`
    *   `WEEKLY_QUOTA`: `7.0 / quotaTarget.toDouble()`
    *   `MONTHLY_QUOTA`: `30.0 / quotaTarget.toDouble()`
*   **Sublinear interval damage:**
    *   `BASE_DAMAGE = 10.0`, `EXPONENT = 0.75`
    *   `rawDamage = BASE_DAMAGE * effectiveIntervalDays.pow(EXPONENT)`
    *   Reference values per tap: Daily = `10`, 3x/wk = `18.9`, 5-day = `33.4`, 20-day = `94.6`, 30-day = `128.2`.
*   **Soft miss penalty:**
    *   `penaltyMultiplier = max(0.50, 1.0 - 0.15 * missedCount)`
    *   On-time (`0` misses): `1.00x` | 1 miss: `0.85x` | 2 misses: `0.70x` | 3 misses: `0.55x` | 4+ misses: `0.50x` (floor).
    *   `damageDealt = max(1, (rawDamage * penaltyMultiplier).roundToInt())`
    *   Completing today resets `missedCount` to `0` for the next cycle. Same-day undo deletes today's `CompletionEvent` and restores `damageDealtTotal` and prior penalty state deterministically from the remaining events.

#### 3. Dynamic Boss HP & Annual Campaign Calendar
*   **Calendar rule:**
    *   `Dec 21 – Dec 31`: Enrolls user into **Winter Prologue** (`winter_prologue_2026.json`, culminating Dec 31). On `Jan 1`, transitions smoothly into the full **2027 Fantasy Expedition** (`expedition_2027.json`, culminating **Dec 20, 2027**).
    *   `Jan 1 – Dec 20`: Enrolls into the active year's campaign (culminating Dec 20).
*   **Dynamic Boss HP calibration:**
    *   Locks `damageDealtTotal` already inflicted on the boss.
    *   Sums expected full-damage (`rawDamage`) of all active, non-paused scheduled occurrences from `tomorrow` through `campaign.endDate`, multiplied by a `0.85` target completion factor (so consistent ~85% effort defeats the boss by Dec 20).
    *   `bossMaxHp = max(damageDealtTotal + 50, damageDealtTotal + expectedRemainingDamage.roundToInt())`.
*   **Data-driven campaign packs (`assets/campaigns/*.json`):** Each JSON pack defines `campaignId`, `title`, `accentHex`, `prologue` flag, `startDate`, `endDate`, `boss` (`name`, `archetype`, `introLore`, `defeatLore`), and `chapters` (HP-threshold milestones with expedition landmark titles and concise story beats).

#### 4. SRHI / SRBAI Automaticity (`domain/srhi/`)
*   **Default check-in:** Validated 4-item **SRBAI** (Self-Report Behavioral Automaticity Index), scored on a `1–5` Likert scale.
*   **Optional deep check-in:** Full 12-item **SRHI** available inside each habit's detail screen.
*   **Normalization:** `normalizedPercent = ((meanScore - 1.0) / 4.0) * 100.0` (displayed as `0–100%` alongside the trend sparkline).
*   **Cadence:** Prompts a non-blocking "Mastery Check" banner every 14 days (for the first 60 days of a habit) and every 30 days thereafter, or when a campaign chapter milestone is unlocked. Never blocks daily check-ins.

#### 5. Local Analytics (`domain/analytics/`)
*   **Year Contribution Heatmap (Keizoku-style):** 53-week x 7-day grid ending today. Cell intensity (0–4) = `completed / max(1, scheduled)` quantized to 0%, <35%, <70%, <100%, 100%. Non-scheduled days render neutral background cells.
*   **Time-of-Day Completion Curve (HabitHook-style):** 24 hourly buckets computed using `completedAtEpochMs` adjusted by its stored `utcOffsetMinutes`, smoothed with a 3-point weighted moving average (`[0.25, 0.5, 0.25]`) for smooth cubic Bezier rendering in Compose `Canvas`. Highlights strongest 3-hour window and weakest active window.
*   **Day-of-Week Bar Chart:** For each weekday `Mon..Sun`, displays `completedCount / scheduledCount` (0–100% normalized rate, guarded against zero scheduled days) so non-daily habits do not skew the chart. Highlights strongest and weakest day.

### Notifications & Manual Backup

*   **Local Reminders (`ReminderScheduler`):** Uses `WorkManager` `OneTimeWorkRequest` chained daily (inexact, battery-friendly, requires only `POST_NOTIFICATIONS` on Android 13+). Supports a configurable daily expedition digest (e.g., `20:00`) and optional per-habit reminder windows. Shows a clear note in Settings that timing may shift slightly under Android Doze mode.
*   **SAF JSON Backup (`SafBackupManager`):** Uses `ActivityResultContracts.CreateDocument` / `OpenDocument` with MIME type `application/json` (no storage permissions). Envelope format: `schemaVersion: 1`, `exportedAtEpochMs`, `appVersion`, `habits`, `scheduleRules`, `completionEvents`, `pausePeriods`, `srhiResponses`, `campaignStates`, `preferences`.
*   **Atomic import:** Parse and validate schema version, required fields, unique keys, and foreign keys completely in memory -> present confirmation sheet summarizing counts -> replace Room tables inside a single `database.withTransaction {}` block. Any error aborts cleanly without touching existing data.

### Material 3 Color System (Fantasy Expedition)

Clean, lively palette with strict role separation (follow system + light/dark toggle):

*   **Light Surfaces:** Warm parchment off-white background `#F7F6F1`, crisp card surface `#FFFFFF`, subtle border `#E4E1D6`.
*   **Dark Surfaces:** Deep twilight slate background `#12161C`, elevated card `#1B212A`, subtle border `#2B3442`.
*   **Primary (Expedition Emerald/Teal):** `#1A7F64` (light) / `#4AC6A4` (dark) — completions, heatmap ramp, primary buttons.
*   **Secondary (Lantern Amber/Ochre):** `#C87D1A` (light) / `#F0B357` (dark) — milestones, high-interval bonus badges, SRHI mastery accents.
*   **Boss / Soft Penalty (Coral/Ember):** `#C94B43` (light) / `#F07C74` (dark) — boss HP bar, softened multiplier badge (`0.85x`), weakest day/hour indicator.
*   **Card Hierarchy:** One primary metric per card: Today = due/done + damage hit preview; Campaign = boss HP + current chapter lore; Habit Detail = automaticity % + charts.

### Navigation Structure

Bottom navigation bar with **3 primary destinations**:
1.  **Today:** Compact campaign banner (boss HP sliver + current chapter name), due habits grouped cleanly (Recovery/Due Today, Upcoming/Optional Quota, Completed Today), fast tap-to-complete with damage feedback & inline Undo snackbar, FAB to add habit.
2.  **Campaign:** Full Fantasy Expedition boss card, remaining days to Dec 20 (or Winter Prologue Dec 31), chapter milestone timeline with unlocked lore fragments, and Mastery Check (SRBAI) queue.
3.  **Analytics:** Year contribution heatmap, smoothed time-of-day curve, opportunity-normalized day-of-week bar chart, and habit filter chips. Plus top-bar **Settings** icon for Theme, Reminders, Vacation/Pause Mode, and SAF Export/Import.

--------------------------------------------------------------------------------

## Alternatives Considered

### Alternative A: Full 12-Item SRHI Prompted Weekly

*   **Pros**: Directly matches the full laboratory questionnaire across all habit-strength dimensions (identity, routine integration, history, automaticity).
*   **Cons**: Twelve Likert items per habit on a weekly cadence adds heavy friction and turns habit tracking back into paperwork.
*   **Reason for Rejection**: Rejected by author: Use the validated 4-item SRBAI for low-friction periodic/milestone check-ins while keeping the full 12-item SRHI available on demand inside each habit's detail screen.

### Alternative B: Hard-Coded Bespoke Screens per Annual Boss

*   **Pros**: Allows custom animated mini-games or bespoke layouts for each yearly boss.
*   **Cons**: Requires writing and maintaining new UI code every year forever for a zero-monetization personal app, pulling effort away from the author's main project.
*   **Reason for Rejection**: Rejected by author: Define campaigns as declarative JSON files in `assets/campaigns/` rendered by one reusable Campaign screen.

### Alternative C: Enrolling Late-December Installs Into an Ended 2026 Boss

*   **Pros**: Avoids defining a separate prologue JSON file.
*   **Cons**: A brand-new install on `2026-12-27` (past the Dec 20 culmination) would open onto an already finished or expired campaign.
*   **Reason for Rejection**: Rejected by author: Run a compact Winter Prologue (`Dec 21–Dec 31`) that transitions cleanly into the main annual campaign on `Jan 1`.

### Alternative D: Linear Interval Damage Scaling (`damage = intervalDays`)

*   **Pros**: Simple mental math (`20-day habit = 20x daily habit`).
*   **Cons**: Lets a single monthly tap dwarf daily effort and incentivizes editing intervals solely to farm boss damage.
*   **Reason for Rejection**: Rejected by author: Use sublinear scaling (`10.0 * intervalDays^0.75`) so longer intervals hit harder per tap without overpowering daily consistency.

### Alternative E: Streak Resets, Player Death, or Past-Date Backfilling

*   **Pros**: Familiar Habitica/streak-app pattern.
*   **Cons**: Missing one day destroys progress and triggers avoidance; backfilling past dates and night-owl cutoffs weaken honesty when trying to break late-night habits.
*   **Reason for Rejection**: Rejected by author: Use a bounded soft miss penalty (`0.50x` floor) that recovers on completion, enforce a strict `00:00` midnight cutoff, and allow today-only check-ins with same-day undo.

### Alternative F: Exact Alarm Scheduling (`SCHEDULE_EXACT_ALARM`)

*   **Pros**: Minute-accurate reminder delivery even in Doze mode.
*   **Cons**: Violates the single-permission (`POST_NOTIFICATIONS` only) requirement and requires extra Android 14+ special-access flows.
*   **Reason for Rejection**: Rejected by author: Use inexact daily/window scheduling via `WorkManager`.

### Alternative G: Raw SQLite `.db` File Export/Import

*   **Pros**: Minimal serialization code.
*   **Cons**: Brittle across Room schema migrations, opaque to inspect, and easy to corrupt on partial reads.
*   **Reason for Rejection**: Rejected by author: Export a versioned `schemaVersion: 1` JSON envelope via SAF with full in-memory validation before atomic Room replacement.

## Non-Functional Requirements

*   **Privacy & Security:** Zero `INTERNET` permission verified via `AndroidManifest.xml` and merged manifest checks. Zero analytics SDKs, zero network dependencies in Gradle. No external storage permissions; all file access goes through user-initiated SAF pickers.
*   **Data Integrity:** Atomic import inside a single Room transaction; foreign-key integrity verified before replacing tables. Append-only completion events and effective-dated schedule rules guarantee historical analytics never drift.
*   **Performance & Footprint:** Pure local SQLite reads; analytics queries aggregate in memory on `Dispatchers.Default` for typical personal histories (<50 habits, <20k events/year) in <15 ms. No background foreground-services or wake locks.
*   **Accessibility:** Maintain WCAG AA contrast ratios (`>= 4.5:1` body text, `>= 3:1` large/UI graphics) across both light and dark Fantasy Expedition themes; non-color labels accompany heatmap intensity, penalty badges, and weakest/strongest indicators.
*   **Copy & Writing Standard (`ste80-humanizer`):** All in-app text (UI labels, onboarding, empty states, notifications, SRBAI/SRHI prompts, and Fantasy Expedition campaign lore) follows `Dodaios/ste80-humanizer` — strip AI filler phrases, buzzwords, forced triads, and excessive dashes; write short active-voice sentences with one idea per sentence and plain concrete words.

## Detailed Implementation Plan

### Project Directory Layout (`d:\Projects\Habital`)

*   `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml` — Gradle Kotlin DSL with version catalog (Kotlin, Compose BOM, Material 3, Room + KSP, DataStore, WorkManager, `kotlinx-serialization-json`, ZXing core, CameraX, core library desugaring, JUnit4). Zero network libraries.
*   `app/build.gradle.kts` — Single `app` module targeting `minSdk = 21` (with `coreLibraryDesugaring` for `java.time.*`), `compileSdk = 35`, `targetSdk = 35`.
*   `app/src/main/AndroidManifest.xml` — Declares `android.permission.POST_NOTIFICATIONS` and optional `android.permission.CAMERA` (`android:required="false"`) for offline QR sync. Explicitly no `INTERNET` permission and `android:allowBackup="false"`.

### Target Files to Create

1. **Domain Layer (Pure Kotlin, Zero Android Imports)**
   * `domain/model/HabitModels.kt` — Immutable models: `Habit`, `ScheduleRule`, `ScheduleType`, `IntervalAnchorMode`, `QuotaWindowMode`, `CompletionEvent`, `PausePeriod`, `SrhiResponse`, `CampaignDefinition`, `CampaignState`.
   * `domain/scheduling/ScheduleEvaluator.kt` — Due-date calculation, `missedCount` evaluation, monthly anchor day clamping (29/30/31), leap-year handling, hard `00:00` midnight cutoff, today-only edit guard (`canToggle`).
   * `domain/campaign/DamageCalculator.kt` — Effective interval days, sublinear scaling (`10.0 * intervalDays^0.75`), soft miss penalty (`max(0.50, 1.0 - 0.15 * missedCount)`), deterministic recovery.
   * `domain/campaign/BossHpCalibrator.kt` — Dynamic HP calibration locking `damageDealtTotal` and projecting remaining occurrences to `endDate` at `0.85` completion factor.
   * `domain/campaign/CampaignSelector.kt` — Selects `winter_prologue_2026` on `Dec 21–31` and the main annual campaign on `Jan 1–Dec 20`.
   * `domain/srhi/SrhiScorer.kt` — `1–5` Likert mean to `0–100%` normalization, 4-item SRBAI and 12-item SRHI definitions, periodic cadence checker (14d first 60 days, 30d thereafter, or chapter transition).
   * `domain/analytics/AnalyticsEngine.kt` — 53-week Keizoku-style heatmap grid, 24-bucket Gaussian-smoothed time-of-day completion curve (`utcOffsetMinutes` aware), opportunity-normalized Mon–Sun bar chart with strongest/weakest detection.

2. **Data & Local Platform Layer**
   * `data/local/HabitalDatabase.kt`, `Entities.kt`, `Daos.kt`, `Converters.kt` — Room database with append-only `schedule_rules` and `completion_events`, `withTransaction` atomic import replacement.
   * `data/repository/HabitRepository.kt` — Single source of truth coordinating Room, `domain/` calculators, undo, schedule edits, pause periods, and boss HP recalibration.
   * `data/campaigns/AssetCampaignRepository.kt` — Parses `assets/campaigns/*.json` via `kotlinx.serialization`.
   * `app/src/main/assets/campaigns/winter_prologue_2026.json` — Short Dec 21–Dec 31 prologue campaign (*The Frostgate Watch*), written in plain `ste80-humanizer` style.
   * `app/src/main/assets/campaigns/expedition_2027.json` — Full Jan 1–Dec 20 Fantasy Expedition (*The Ashpeak Crossing*, 6 chapters culminating Dec 20), written in plain `ste80-humanizer` style.
   * `data/backup/SafBackupManager.kt` — `schemaVersion: 1` JSON envelope export, full in-memory schema + foreign-key validation, summary preview, atomic Room replace.
   * `data/sync/QrSyncCodec.kt` & `QrBitmapGenerator.kt` — Pure-Kotlin offline chunked QR sync codec (`HBT1` framing, GZIP + Base64URL + 8-char SHA-256) and ZXing bitmap renderer. No Play Services, no ML Kit, no network.
   * `data/notifications/ReminderScheduler.kt` & `HabitReminderWorker.kt` — Inexact daily `WorkManager` digest and optional per-habit reminder windows (`POST_NOTIFICATIONS` only).
   * `data/preferences/UserPreferences.kt` — DataStore for theme mode (System/Light/Dark), daily digest time, notifications toggle, and active campaign ID.

3. **UI Layer (Jetpack Compose + Material 3)**
   * `ui/theme/Color.kt`, `Theme.kt`, `Type.kt` — Fantasy Expedition light (`#F7F6F1`, `#FFFFFF`, `#1A7F64`, `#C87D1A`, `#C94B43`) and dark (`#12161C`, `#1B212A`, `#4AC6A4`, `#F0B357`, `#F07C74`) tokens.
   * `ui/HabitalApp.kt` — Responsive navigation (`NavigationBar` `< 600dp`, `NavigationRail` `>= 600dp`, two-pane tablet layouts `>= 840dp`) across `Today`, `Campaign`, `Analytics`, plus top-bar Settings route and snackbar host.
   * `ui/sync/QrSyncSheet.kt` — Offline QR sync sheet with looping animated Send frames and optional CameraX + ZXing Scan tab feeding `SafBackupManager` validation.
   * `ui/today/TodayScreen.kt` & `TodayViewModel.kt` — Compact campaign HP banner, grouped due habits, recovery/interval badges, one-tap completion with damage toast & inline Undo snackbar, empty state.
   * `ui/campaign/CampaignScreen.kt` & `CampaignViewModel.kt` — Boss HP card, days-to-Dec-20 countdown, chapter timeline with unlocked lore fragments, SRBAI Mastery Check queue.
   * `ui/analytics/AnalyticsScreen.kt` & `AnalyticsViewModel.kt` — Compose `Canvas` Keizoku-style 53-week heatmap, smoothed Bezier time-of-day curve, opportunity-normalized day-of-week bar chart, habit filter chips, empty states.
   * `ui/habitdetail/HabitDetailScreen.kt` & `HabitEditorSheet.kt` — Habit creation/editing (all schedule modes), read-only past history calendar, automaticity trend chart, on-demand full 12-item SRHI sheet.
   * `ui/srhi/SrhiCheckInSheet.kt` — Compact `1–5` Likert modal for 4-item SRBAI and 12-item SRHI.
   * `ui/settings/SettingsBackupScreen.kt` — Theme toggle, digest notification settings (`POST_NOTIFICATIONS` prompt), vacation/pause mode toggle, SAF export/import with confirmation summary dialog, privacy verification note ("0 internet permissions").

4. **Unit Tests (`app/src/test/`)**
   * `ScheduleEvaluatorTest.kt` — Floating vs. fixed every-N-days, Mon–Sun vs. rolling 7-day quota, Jan 31 -> Feb 28/29 -> Mar 31 clamping, pause periods, midnight hard cutoff.
   * `DamageCalculatorTest.kt` — Sublinear scaling values, penalty step-down to `0.50x` floor, recovery reset to `1.0x`, undo restoration.
   * `BossHpCalibratorTest.kt` — `Dec 27` Winter Prologue calibration, Jan 1 transition, adding/archiving habits mid-year without resetting dealt damage.
   * `SrhiScorerTest.kt` — 4-item SRBAI & 12-item SRHI scoring (`0–100%`), cadence trigger boundaries.
   * `AnalyticsEngineTest.kt` — Heatmap intensity quantization, timezone-offset hour bucketing, opportunity-normalized day-of-week percentages (including zero-scheduled guard).
   * `SafBackupValidationTest.kt` — Valid round-trip, wrong `schemaVersion`, broken foreign key, malformed JSON rejection.

### Verification Plan

*   **Domain Unit Tests:** Run `./gradlew testDebugUnitTest` — all pure-Kotlin domain and backup validation tests pass.
*   **Build & Manifest Audit:** Run `./gradlew assembleDebug` and verify merged `AndroidManifest.xml` contains **no** `INTERNET` permission and **only** `POST_NOTIFICATIONS`.
*   **Visual Verification:** Inspect Compose `@Preview` renders across Light and Dark themes for `TodayScreen`, `CampaignScreen`, `AnalyticsScreen`, and `HabitDetailScreen`.

--------------------------------------------------------------------------------

*Drafted with EGM*
