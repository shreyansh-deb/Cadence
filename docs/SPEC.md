# Cadence — Architecture & Design Specification

## 1. Overview
**Cadence** is a Native Android routine, hydration, and focus app built with Kotlin and Jetpack Compose using Material 3 Expressive (M3E) design principles.

---

## 2. Tech Stack & Architecture
* **Platform:** Native Android (Min SDK 26, Target SDK 35, Compile SDK 35).
* **Language & UI:** Kotlin 2.0+, Jetpack Compose (Material 3), Edge-to-Edge enabled (`enableEdgeToEdge()`).
* **Architecture:** Clean Feature-First MVVM + Unidirectional Data Flow (`StateFlow` / `Flow`).
* **Dependency Injection:** Lightweight manual `AppContainer` initialized in `CadenceApplication` (without Hilt/Dagger).
* **Persistence:**
  * Jetpack DataStore Preferences (appearance, typography family, glass style, dock styling, sound profile/volume, haptics, motion, onboarding state).
  * Room Database with KSP (`HabitEntity`, `HabitLogEntity`, `ShieldRuleEntity`, database v2 with `MIGRATION_1_2`).
* **Icons:** `androidx.compose.material:material-icons-extended` (Rounded & AutoMirrored variants). Zero Unicode emojis in UI copy.
* **Typography:** Curated Google Fonts (`androidx.compose.ui:ui-text-google-fonts`) + bundled local TTF fallbacks across 4 user-selectable families (`Plus Jakarta Sans` default, `Outfit`, `Space Grotesk`, `System`), with `tnum` tabular numerals on numeric counters/percentages/timers (zero `FontFamily.Monospace`).
* **Glass Surfaces & Solid Sheets:** Real-time backdrop effects applied strictly to in-window floating elements (`FloatingAdaptiveDock`, `+` FAB, `ExpressiveSnackbar`, and header utility pills) across 3 modes (`SOLID`, `CLEAR` default via 2-stage GPU blur + `CLEAR_BLURRED_GLASS_AGSL` refraction/vibrancy with `dev.chrisbanes.haze` API `< 33` fallback, and `LIQUID_GLASS` via 1-stage crystal-clear `CRYSTAL_LIQUID_GLASS_AGSL` with zero blur, zero milky wash, curved-edge refraction, edge chromatic split, and directional specular rim), with coordinate-locked `LiquidBackdropHost` sampling and automatic live-blur bypass in `LITE` mode. Modal bottom sheets and dialogs use 100% opaque elevated tokens (`sheetContainer`: `#16161F` OLED, `#1E1E26` Dark, `#242436` Dusk, `#F2F2F8` Light; `sheetField`: `#20202C`–`#E4E4EE`) with zero translucency, a `0.62f` black scrim, and an animated `14.dp` root-screen background blur (`Modifier.blur`) on Android 12+ (`!LITE`).
* **Audio & Haptics:** Zero external `.mp3`/`.ogg` assets. `CadenceSoundEngine` procedurally synthesizes distinct 44.1 kHz 16-bit mono RIFF/WAVE `.wav` sound banks per profile (`Droplet` liquid sweeps, `Wood` mallet transient + marimba harmonics, `Glass` frosted harmonic partials) into `cacheDir/cadence_sfx_v4/`, and plays via `SoundPool` (`USAGE_MEDIA`, `pow(1.25f)` curve, `0.70f` default) synced in lockstep with `HapticsEngine` (`EFFECT_TICK`, `EFFECT_CLICK`, `EFFECT_DOUBLE_CLICK`).

---

## 3. Material 3 Expressive Design System (Orion Store)

### 3.1 Theme Modes (5 Modes)
1. `SYSTEM` — Follows OS light/dark state.
2. `LIGHT` — Canvas `#F8F8FC`, Surface `#ECECF4`, Primary `#4347C7`, OnPrimary `#FFFFFF`, high-contrast `#141526` ink, and soft pastel tonal Bento fills.
3. `DUSK` — Canvas `#191926`, Surface `#242436`, Elevated `#2E2E44`.
4. `DARK` — Canvas `#121216`, Surface `#1E1E26`, Elevated `#282834`.
5. `OLED` *(Default)* — Canvas `#000000`, Primary Card `#14141C`, Nested Pill `#1E1E28`, soft borderless tonal depth.

### 3.2 Tonal Bento Surface Palette
* **Dark Modes:** Deep Royal Blue (`#1E3A7A`), Deep Plum (`#5E1B75` -> `#48145C`), Deep Teal (`#1A5C52`), Warm Bronze (`#5C4317`), Crimson Rose (`#6B1F35`) with subtle `8%` organic watermarks bleeding off the bottom-right corner.
* **Light Mode:** Soft adaptive pastel counterparts (`#DDE2FF`, `#F0DCFA`, `#D0EFE8`, `#F8E7CA`, `#FADBE5`) with high-contrast deep ink.

### 3.3 Curated Accent Palettes (+ Dynamic Material You on Android 12+)
* `ORION` *(Default)*: Primary `#B4B8FF`, OnPrimary `#181A45`, PrimaryContainer `#4347C7`, Promo `#5E1B75`
* `OCEAN`: Primary `#7CC6FE`, OnPrimary `#0B2239`, PrimaryContainer `#1A365D`
* `FOREST`: Primary `#78D696`, OnPrimary `#0B2616`, PrimaryContainer `#183D2B`
* `SUNSET`: Primary `#F4A582`, OnPrimary `#33150C`, PrimaryContainer `#4A2525`
* `ROSE`: Primary `#F7B8CC`, OnPrimary `#360E1D`, PrimaryContainer `#4A1C2E`

### 3.4 Expressive Shapes, Glass & Motion
* **Cards:** Borderless `24.dp`–`28.dp` radius with `20.dp`–`24.dp` padding and double-layered concentric `ScallopedHaloBadge` icon halos (`10%` outer + `20%` inner).
* **Buttons / Chips / Docks:** `CircleShape` (`64.dp` detached floating glass dock with `DockPhysics` thumb-draggable active indicator, `1.08f` touch lift, `VelocityTracker` squash-and-stretch, `refractionBoost` in `LIQUID_GLASS`, `0f..1f` proximity icon interpolation, magnetic detent ticks, plus glass `+` FAB, `ExpressiveSnackbar`, and top header pills).
* **Custom Organic Shapes:** `ScallopedCookieShape` (8-lobe), `FourLeafCloverShape`, `RoundedPentagonShape`.
* **Motion & 120fps Engine:** Requests maximum resolution-matched display refresh rate (`120 Hz` / `144 Hz` via `preferredDisplayModeId`), `220ms FastOutSlowInEasing` animated `ColorScheme` + Bento tonal gradients, fast direction-aware `AnimatedContent` tab transitions, hoisted per-tab `LazyListState`s with `key` / `contentType` / `animateItem`, `graphicsLayer`-deferred press/FAB transforms, leaf-isolated `WavyProgressIndicator` `Canvas` rendering, and `@Immutable` models.

---

## 4. Core Functional Modules
* **Onboarding (`OnboardingScreen` + `OnboardingViewModel`):** 5-page `HorizontalPager` with top-right `Skip` pill across every page: (1) Welcome & 5-mode theme preview, (2) Rhythm previews (`Interval`, `Daily`, `Weekly`), (3) Strictness ladder & 3s Lockdown hold demo, (4) Interactive Hydration Tracker setup (window, `250`/`300`/`500 ml` glass size, daily goal stepper, `60m`/`90m`/`2h` cadence, strictness tier, duplicate-safe Room upsert + `HabitAlarmScheduler.scheduleHabit`), and (5) Clean Permissions Hub (`PermissionsHubContent` + Android 13+ `RestrictedSettingsGuideSheet`).
* **Rewards & Milestones (`StreakAndRewardsEngine`, `EasterEggDetector`, `RewardsSheet`):** Deterministic per-habit streaks (respecting `WEEKLY` days), daily Momentum streak, Perfect Days, 8 scalloped/clover milestone badges, and 8 hidden task Easter Eggs surfaced via chime + `ExpressiveSnackbar`.
* **Today (`TodayScreen`):** Morphing Hydration/Interval hero card with `ScallopedHaloBadge`, `-1` / `+1 Glass (<unit> ml)` / `Reset` controls, animated sine-wave `WavyProgressIndicator`, dismissible post-onboarding Hydration spotlight banner, `Undo` snackbars, midnight `LocalDate` rollover refresh, smart weekday filtering for `WEEKLY` habits, time-bucketed Daily/Weekly cards, collapsible `Completed (X)` section, and floating glass Theme pill.
* **Routines (`RoutinesScreen` + `AddEditHabitSheet`):** Full Room-persisted list of `INTERVAL`, `DAILY`, and `WEEKLY` habits with `ScallopedHaloBadge`, active toggles, tap-to-edit progressive-disclosure sheet (`Interval` window/cadence/target, `Daily` time/buckets, `Weekly` `M T W T F S S` scalloped day pills, 3-tier strictness), delete with `Undo`, and 1-tap `Add Starter Routine` when empty.
* **Shields (`ShieldsScreen` + `FocusShieldService` + `ShieldBlockActivity`):** Room-persisted Focus Rules (`SCHEDULED`, `DAILY_LIMIT`, `HABIT_GATED`) with active toggles, progressive-disclosure `AddEditShieldSheet`, searchable multi-select `AppPickerSheet` with `LruCache` thumbnails, live daily `UsageStatsManager` usage tracking, battery-smart screen-aware `specialUse` foreground monitor, pitch-black OLED `ShieldBlockActivity`, 3-second hold 5-minute Grace Pass (`MAX_DAILY_GRACE_PASSES = 2`), and auto-hiding permission status banner (`Usage Access`, `Display Over Apps`).
* **Settings (`SettingsScreen` + `AppearanceSheet`):** 2x3 Quick Toggles grid (including `Solid`/`Clear`/`Liquid Glass` cycle), vibrant `Look & Feel` hero card opening the wireframe/swatch/font-preview/glass/dock-style `AppearanceSheet`, full-width `Sound & Haptics` card with `Droplet | Wood | Glass` timbre selector and 4 interactive SFX test pills (`Droplet`, `Toggle`, `Tab`, `Chime`), `Performance & Motion` card/sheet, **Updates** card (`UpdateAvailableSheet`), and grouped general actions (`Permissions`, `Replay Tutorial`, `Reset Preferences`).
* **In-App GitHub Auto-Updater (`core/update` + `UpdateAvailableSheet`):** `GitHubReleaseClient` queries `/repos/${GITHUB_OWNER}/${GITHUB_REPO}/releases/latest` (dynamically resolved from git origin / `gradle.properties`), `UpdateVersionComparator` evaluates SemVer orderings, `UpdateCheckWorker` runs throttled WorkManager checks with zero-spam deduplication, and `AppUpdateManager` streams `.apk.part` downloads with atomic verification and `FileProvider` in-place installation.
* **3-Tier Strictness & Scheduling Engine (`core/alarm` + `LockdownActivity`):**
  * `NotificationChannels`: `cadence_gentle`, `cadence_alarm` (silent channel; audio played on `USAGE_ALARM`), and `cadence_lockdown` (`VISIBILITY_PUBLIC`, FSI-enabled).
  * `HabitAlarmScheduler`: Computes next trigger slot across `INTERVAL`, `DAILY`, and `WEEKLY` habits, dispatching `setAlarmClock` (`ALARM`/`LOCKDOWN`) and `setExactAndAllowWhileIdle` (`GENTLE`) guarded by `canScheduleExactAlarms()` with `setAndAllowWhileIdle` fallback, plus snooze, 5s test triggers, and `BootRescheduleReceiver` (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`).
  * `CadenceAlarmService`: Foreground service (`mediaPlayback`, `FOREGROUND_SERVICE_IMMEDIATE`) synthesizing and ramping a warm harmonic chime loop WAV on `USAGE_ALARM` (with `RingtoneManager.TYPE_ALARM` fallback), rhythmic alarm haptics, inline `Mark Done` / `+1 Glass` / `Snooze 15m` actions via `NotificationActionReceiver`, and 3-minute safety timeout.
  * `LockdownActivity`: Pitch-black OLED screen (`showWhenLocked`, `turnScreenOn`, `FLAG_KEEP_SCREEN_ON`, `BackHandler` lock) with `WavyProgressIndicator` 3-second hold-to-complete pill and 1-second hold-to-snooze pill, plus live `AddEditHabitSheet` `Test Reminder (5s)` trigger.
* **App Limits, Habit-Gated Shields & Pitch-Black Overlay (`core/shield` + `ShieldBlockActivity`):** Live `UsageStatsManager` monitoring (`AppUsageTracker` + screen-interactive `FocusShieldService`), deterministic `ShieldRuleEvaluator` (protecting Cadence, launchers, IMEs, SystemUI, Settings), `ShieldServiceController`, pitch-black M3E `ShieldBlockActivity` with linked habit completion flow, and 3-second hold 5-minute emergency grace passes.
