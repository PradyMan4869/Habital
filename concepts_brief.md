# Habital — Concept Brief

* **Author:** Pradyumna Seethamraju
* **Date:** 2026-12-27

## Overview

**Habital** is a single-player, offline, native Android (Jetpack Compose) habit tracker with zero network access (no `INTERNET` permission), zero monetization, zero social features, `POST_NOTIFICATIONS` as its sole runtime permission, and manual SAF (Storage Access Framework) file export/import for backups. It combines:

1. **Loop-style flexible interval scheduling** (daily, every `N` days including 5-day, 20-day, and monthly intervals, and `X` times per week/month).
2. **SRHI-informed automaticity tracking** (Self-Report Habit Index).
3. **Local analytics** (Keizoku-style contribution heatmaps, HabitHook-style time-of-day completion curves, and day-of-week bar charts).
4. **Annual story campaigns** culminating around **December 20th**, with distinct bosses and lore milestones, interval-scaled XP/boss damage, and reduced-damage-on-miss recovery (no streak death or player death).
5. **Visual direction:** Clean, lively colors (non-monotone), all included in v1 as a stepping-stone app before the author's main project.

## Analysis

### Core Tensions & Contradictions

1. **Stepping-Stone Scope vs. Full v1 Feature List:** Every requested feature is individually tractable, but shipping all of them to high craft in v1 multiplies UI surface area, math contracts, edge cases, and test scope.
2. **Anticipation vs. Content Burden:** Distinct annual bosses and lore give a reason to open the app, but authoring a bespoke campaign every year forever is an ongoing maintenance chore for a zero-monetization, offline app—competing directly with the author's main project.
3. **Consequence vs. Forgiveness:** Missing a scheduled day must lower boss progress enough to matter; if it hits too hard, it recreates the dread/abandonment spiral of streak apps.
4. **Scientific Rigor (SRHI) vs. Daily Friction:** The full 12-item SRHI Likert survey measures automaticity better than raw streaks, but prompting it frequently turns habit check-ins into paperwork—recreating Loop's chore feeling.
5. **Interval Fairness vs. Single-Tap Skew:** Longer-interval habits deserve higher per-completion damage, yet naive linear scaling (`damage = intervalDays`) lets one 20-day or 30-day habit dominate daily effort and makes interval edits game the boss.
6. **Fixed Dec 20 Finale vs. Arbitrary Start Dates:** Today is **2026-12-27** (7 days *after* Dec 20). A hard-coded annual calendar makes late-December and mid-year starts feel either dead on arrival, impossibly short, or trivially unbalanced.

### Key Failure Modes & Risks

* **Hollow Campaign Reskin (High Risk):** If the story campaign is just a boss HP bar and static text above checkboxes, novelty wears off by month 3—repeating Habitica's failure mode without monetization.
* **Three Competing Progress Metrics (High Risk):** Putting automaticity (%), miss-penalty damage (%), and boss HP remaining on every home card creates clutter where no single number answers "How am I doing today?"
* **Unbounded Boss HP Drift (High Risk):** Fixed boss HP breaks when a user adds 4 new habits (boss dies in July) or archives 3 habits (boss becomes unkillable before Dec 20).
* **Sparse/Noisy Analytics (Medium Risk):** Time-of-day curves look jagged in the first few weeks. Day-of-week bar charts mislead for non-daily habits unless normalized against *scheduled* opportunities rather than raw completion counts.
* **Android Notification Drift (Medium Risk):** With **only** `POST_NOTIFICATIONS` (no `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`), reminders must use `WorkManager` or inexact `AlarmManager`. Doze mode and OEM battery killers will delay reminders.
* **Schedule-Edit History Corruption (Medium Risk):** Changing a habit from daily to every 5 days mid-year retroactively corrupts heatmaps, scheduled-vs-missed ratios, and damage calculations unless schedule rules are effective-dated or snapshotted on completion events.
* **Backup Neglect & Schema Lock-In (Medium Risk):** Zero network plus manual SAF export means phone loss destroys data without reminders to export. Unversioned JSON exports break silently after app updates.
* **Color-Noise Regression (Low-Medium Risk):** Lively colors applied simultaneously to categories, heatmaps, multi-series curves, and boss themes hurt legibility without a strict color-token hierarchy.

### Critical Edge Cases

* **Late-Year / Dec 27 Start (Today):** First launch on `2026-12-27` cannot drop a new user into an ended 2026 boss screen. Needs a compact Winter Prologue (Dec 27–Dec 31) transitioning into the 2027 campaign.
* **Monthly & Leap-Year Intervals:** Anchored monthly habits created on Jan 31 (clamp to Feb 28/29, restore 31 in March instead of drifting to 28 forever). Leap day `2028-02-29`.
* **Fixed vs. Floating Interval Semantics:** Distinguish "every 5 days from last completion" (rolling/floating) from "every 5th calendar day from start date" (fixed grid). Distinguish calendar week (Mon–Sun) from rolling 7-day window.
* **Midnight Boundary & Timezones:** Late-night completion (e.g. 12:20 AM) crediting the previous logical day without distorting the real `completedAt` timestamp used by the time-of-day curve. DST transitions (23h/25h days) must not create phantom missed days or duplicate slots.
* **Same-Day Undo Only (No Past-Date Editing):** Backfilling or editing older dates is intentionally disabled. Only today's scheduled habits can be checked off (with same-day undo for accidental taps). This prevents history rewriting and keeps event logs honest.
* **SAF Import Conflicts:** Older schema versions, corrupted JSON (must validate completely before replacing DB), and replace-vs-merge semantics.
* **Empty/First-Day State:** Clean empty states for heatmaps, curves, and bar charts—no blank boxes or zero-division errors.

### Inventive Transforms & Ideal Final Result

* **Data-Driven Campaign Packs:** Define campaigns as versioned JSON files under `assets/campaigns/` (metadata, theme accent, chapters, boss HP curve, milestone lore). Ship v1 with a **Winter Prologue** (for Dec 21–31 starts) plus **one complete 2027 campaign**—no bespoke screen per boss.
* **Dynamic Boss HP Calibration:** Calibrate boss HP from the user's *expected scheduled damage* over the remaining window until Dec 20 (with safe recalculation rules when habits are added, paused, or archived).
* **SRBAI Micro-Pulses:** Default to the validated 4-item **SRBAI** (Self-Report Behavioral Automaticity Index) on a low cadence (e.g. every 14–30 days or at campaign chapter milestones as a "Mastery Check"). Keep the full 12-item **SRHI** available on-demand in a habit's detail screen.
* **Soft Penalty Floor:** On-time completion deals `1.0x` damage; missing a scheduled day drops the *next* completion to a bounded floor (e.g., `0.6x`–`0.5x`) and restores `1.0x` on that recovery tap. Never `0` damage, never streak reset to zero.
* **Sublinear Interval Damage Scaling:** Scale per-completion damage sublinearly (e.g., `base * interval^0.75`) so a 20-day habit hits noticeably harder than a daily habit without dwarfing daily discipline.
* **Event-Sourced Local Core:** Store immutable completion and schedule events (`logicalDate`, `completedAtInstant`, `utcOffsetMinutes`, `scheduleRuleVersion`, `damageDealt`, `wasPenaltyApplied`). Derive heatmaps, curves, bar charts, and boss HP from events.
* **One Primary Metric Per Surface:** Today tab = due/done + hit preview; Habit detail = SRHI/SRBAI + analytics; Campaign tab = boss HP + chapter lore.

## Goals vs. Non-Goals

### In-Scope Goals (v1)
* Private and offline: zero `INTERNET` permission, zero telemetry, zero accounts.
* Minimal permissions: `POST_NOTIFICATIONS` only; SAF document picker for manual JSON export/import.
* Flexible Loop-style scheduling: daily, every `N` days (floating or fixed), monthly, and `X` times per week/month.
* SRHI-informed automaticity: 4-item SRBAI periodic check-ins + optional 12-item SRHI on demand, mapped to 0–100%.
* Local analytics: Keizoku-style year heatmap, smoothed time-of-day completion curve, and opportunity-normalized day-of-week bar chart.
* Annual story campaign culminating Dec 20 with data-driven chapters/boss lore, interval-scaled damage, soft miss penalty, and Winter Prologue for late-December starts.
* Clean, lively Material 3 color system (non-monotone).
* Pure-Kotlin domain modules (`scheduling`, `srhi`, `campaign`) decoupled from Compose/Room and unit-tested first.

### Out-of-Scope Non-Goals (v1)
* Cloud sync, auto-backup, or Drive integration.
* Exact alarm-clock precision reminders (requires extra permissions beyond `POST_NOTIFICATIONS`).
* Social features, accountability partners, leaderboards, or monetization.
* Procedurally generated infinite lore or in-app campaign editor.
* Gear drops, currencies, avatars, pets, or player-death mechanics.
* Retroactively rewriting past scheduled history when editing a habit's frequency.
* Home screen widgets, Wear OS companion, or desktop app.

## Alternatives Weighed

| Decision Area | Chosen Direction | Alternative Considered | Why Rejected |
| --- | --- | --- | --- |
| **Automaticity Measure** | 4-item SRBAI at low cadence + optional 12-item SRHI on demand | Full 12-item SRHI prompted weekly | High survey friction; recreates chore fatigue. |
| **Campaign Authoring** | Bundled declarative JSON campaign pack (`assets/campaigns/`) | Hard-coded bespoke UI/screens per boss | High maintenance cost; blocks stepping-stone goal. |
| **Late-Year Start (Dec 27)** | Compact Winter Prologue (Dec 27–31) transitioning into 2027 campaign | Immediate enrollment into a finished/failed 2026 boss | Broken first-run experience for new installs. |
| **Damage Scaling** | Sublinear interval scaling (`base * interval^p`) | Strictly linear (`damage = intervalDays`) | Lets one monthly tap dwarf daily effort and incentivizes gaming intervals. |
| **Miss Penalty** | Bounded soft penalty with floor (`>= 0.5x`) and recovery on next tap | Streak reset to 0 / player HP death | Recreates the dread/abandonment spiral after one missed day. |
| **Reminders** | Inexact scheduling via `WorkManager` (`POST_NOTIFICATIONS` only) | Exact alarms (`SCHEDULE_EXACT_ALARM`) | Violates single-permission constraint and hits Android 14+ limits. |
| **Analytics Storage** | Derived from immutable completion/schedule event log | Mutable pre-aggregated counters | Prone to drift on undo, backfill, DST shifts, and schedule edits. |
| **Backup Format** | Versioned JSON envelope via SAF with full-validate-before-replace atomic import | Raw SQLite `.db` copy | Fragile across Room schema migrations and harder to inspect manually. |

## Key Decisions & Staging for Next Steps

### Locked Decisions (Ready for `/egm-draft`)
1. **Scheduling semantics:** Per-habit selectable mode for both interval (`floating` N days after last completion vs. `fixed` N days from anchor) and weekly quota (`calendar week Mon–Sun` vs. `rolling 7 days`). Hard `00:00` midnight logical-day cutoff (no night-owl rollover). Monthly anchor clamping for days 29/30/31. **No retroactive editing or backfilling of past dates**—today-only check-ins with same-day undo.
2. **Damage & Boss HP formulas:** Sublinear interval scaling (`base * interval^p`, e.g. `p = 0.75`) so long-interval habits deal higher damage without dwarfing daily habits. Missed scheduled days soften the next completion's damage to a bounded floor (`>= 0.5x`), recovering to `1.0x` on completion. Dynamic Boss HP calibrated from expected scheduled damage until Dec 20.
3. **SRHI/SRBAI cadence & scale:** 4-item SRBAI as low-friction periodic/milestone check-in + optional full 12-item SRHI on demand inside each habit's detail screen.
4. **Campaign calendar rule & lore theme:** **Fantasy Expedition** theme bundled as declarative JSON (`assets/campaigns/`). `Dec 21–Dec 31` runs a compact **Winter Prologue** that transitions into the main annual campaign on `Jan 1`, culminating on **Dec 20**.
5. **Backup JSON schema (`schemaVersion: 1`):** Manual SAF export/import with atomic validate-before-replace semantics and a pre-import summary.
6. **Color palette:** Clean, lively Material 3 palette supporting both light and dark modes (follow system + toggle): crisp off-white / deep slate surfaces with expedition emerald/teal primary, warm amber/ochre accent, and coral/ember boss/penalty tones.

### Staged v1 Build Plan
1. **Phase 1 — Pure Domain Core:** `domain/scheduling`, `domain/campaign`, `domain/srhi` with unit tests.
2. **Phase 2 — Data & Backups:** Room DB (event-sourced log + effective-dated schedule rules), SAF versioned JSON export/import, `WorkManager` notifications (`POST_NOTIFICATIONS` only).
3. **Phase 3 — Core Habit Loop & Home UI:** Fast check-in flow, flexible habit creator/editor, undo/backfill, lively Material 3 theme.
4. **Phase 4 — Campaign Experience:** Bundled JSON campaign pack (Winter Prologue + 2027 campaign), boss HP progress view, chapter/lore milestones, damage-hit feedback.
5. **Phase 5 — Analytics & SRHI Polish:** Keizoku-style heatmap, smoothed time-of-day curve, opportunity-normalized day-of-week bar chart, SRBAI check-in sheet, and empty states.
