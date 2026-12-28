# Habital Backlog

## Visual / Art Polish

- **Upgrade player avatar sprites (`hero_knight`, `hero_scholar`, `hero_mage`):** Replace the current code-drawn `VectorDrawable` placeholders under `app/src/main/res/drawable/hero_*.xml` with illustrated 2D RPG sprites matching the detail, shading, and `#F7F6F1` cream background style of the boss sprites (previous generation failed with HTTP 503 capacity error on `gemini-nano-banana-3`).
- **Habitica visual/boss inspiration (zero monetization):** Study [`HabitRPG/habitica`](https://github.com/HabitRPG/habitica) strictly for personal avatar customization ideas (distinct layered silhouettes, hair/skin/cloak color options, expressive idle poses) and boss design variety. No currencies, gems, subscriptions, pets/mounts grind, or social/guild features.

## Onboarding & Story Intro

- **Richer story & world setup:** Expand the onboarding and campaign intro beyond 2 lines of text. Add proper setting, background lore, why the traveler is on the journey, and illustrated scene images.
- **First-time welcome guide (tasks & mechanics):** Add a first-run walkthrough explaining how to add habits and what each habit type means (`Yes / No`, `Numeric` targets, `Bad habit` clean streaks, intervals, categories, and soft miss recovery). Show automatically only on first launch.

## Habit Management & Data Controls

- **Long-press habit actions (`Edit` / `Delete`):**
  - **Tap habit:** Open habit-specific metrics (`HabitDetailScreen`).
  - **Long-press habit:** Show menu with **Edit** and **Delete**.
  - **Delete confirmation warning:** Show a warning dialog before deleting a habit. Once deleted, recalculate Boss HP and damage dealt cleanly from the remaining habits/events.
- **Delete all data / Reset streak:** Add options in Settings to reset streaks/progress or delete all local data (with clear confirmation warnings).

## Offline QR Sync

- **Default speed & remove Fast:** Default animated QR playback to **Normal** (or **Slow**). Remove the **Fast** speed option.

## Ambient Audio (A Soft Murmur Inspired)

- **Compact, offline ambient soundscape mixer:** Let users pick and mix calming background sounds (e.g., rain, wind, campfire, night crickets, soft waves) while using the app, with per-channel volume sliders, quick presets, and a mute toggle.
- **Keep APK size small:** Generate soundscapes **procedurally in real time** via `AudioTrack` PCM synthesis (filtered noise + gentle oscillators — ~0 KB added to APK instead of bundling large MP3/OGG files).

