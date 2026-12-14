<p align="center">
  <img src="assets/hero-banner.jpg" alt="Cadence Hero Banner" width="100%" />
</p>

<p align="center">
  <img src="assets/cadence-icon.svg" alt="Cadence App Icon" width="84" height="84" />
</p>

<h1 align="center">Cadence</h1>

<p align="center">
  <strong>A native Android routine, hydration, and focus companion engineered with Material 3 Expressive, 3-tier strictness enforcement, distraction-blocking shields, and procedural acoustics.</strong>
</p>

<p align="center">
  <a href="https://github.com/shreyansh-deb/Cadence/releases/tag/v1.0.0">
    <img src="https://img.shields.io/badge/Release-v1.0.0%20Signed%20APK-B4B8FF?style=for-the-badge&logo=android&logoColor=181A45" alt="Release v1.0.0 Signed APK" />
  </a>
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose Material 3" />
  <img src="https://img.shields.io/badge/Android-API%2026%E2%80%9335-3DDC84?style=for-the-badge&logo=android&logoColor=0B2616" alt="Android API 26-35" />
  <img src="https://img.shields.io/badge/Unit%20Tests-25%2F25%20Passing-246D48?style=for-the-badge" alt="Unit Tests 25/25 Passing" />
  <img src="https://img.shields.io/badge/License-MIT-5E1B75?style=for-the-badge" alt="MIT License" />
</p>

---

**Cadence** replaces fragile notification reminders and cluttered habit spreadsheets with a calm, high-contrast **OLED-first Jetpack Compose** architecture (`com.cadence.routine`). Everything persists locally via **Room + DataStore** with zero cloud accounts, zero bundled `.mp3`/`.ogg` audio files, 120–144 Hz display targeting, and an un-bypassable enforcement pipeline that adapts from a gentle heads-up notification to a full-screen hold-to-complete system overlay.

> [!TIP]
> **Ready to try on Android?** Download the R8-minified, APK-v2-signed release binary (`4.3 MB`) directly from [**Cadence v1.0.0 Releases**](https://github.com/shreyansh-deb/Cadence/releases/tag/v1.0.0).

---

## Core Architecture & Feature Pillars

<p align="center">
  <img src="assets/feature-pillars.jpg" alt="Cadence Core Pillars: Rhythms, Strictness, Focus Shields, and Momentum" width="100%" />
</p>

### 1. Three Clutter-Free Habit Rhythms (`Today` & `Routines`)
- **Interval Hydration Windows:** Track recurring intake inside a configurable daily window (e.g., `08:00 – 24:00`, every `60m / 90m / 2h`, `250 / 300 / 500 ml` glasses) with a morphing hero card, `-1` / `+1 Glass` / `Reset` controls, animated `WavyProgressIndicator`, and synced home screen widget.
- **Daily Habits & Automatic Buckets:** Pick one time and `TimeOfDayBucket.fromMinutes()` automatically groups routines cleanly into **Morning** (`04:00–11:59`), **Afternoon** (`12:00–16:59`), **Evening** (`17:00–20:59`), or **Night** (`21:00–03:59`).
- **Weekly Habits:** Interactive scalloped `M T W T F S S` weekday selectors that show weekly routines on `Today` strictly on their scheduled days while keeping them editable in `Routines`.
- **Intentional Completion Gestures:** Daily and weekly cards require a scroll-safe **3-second press-and-hold** with `500ms` haptic + audio detents (`Undo` snackbar support) so accidental scrolling never marks a habit done.

### 2. Three-Tier Strictness & Scheduling Engine (`core/alarm` + `LockdownActivity`)
| Tier | Delivery Mechanism | Interaction & Resilience |
| :--- | :--- | :--- |
| **Gentle** | `setExactAndAllowWhileIdle` -> High-priority notification | Inline **Mark Done / +1 Glass** and **Snooze 15m** notification actions |
| **Alarm** | `setAlarmClock` -> `CadenceAlarmService` (`mediaPlayback` FGS) | Loops a soothing synthesized harmonic chime on `USAGE_ALARM` with rhythmic haptics & 3m safety timeout |
| **Lockdown** | `setAlarmClock` + `TYPE_APPLICATION_OVERLAY` & `setFullScreenIntent` | Pinned pitch-black `#000000` takeover via `LockdownOverlayManager` (+ `LockdownActivity` fallback), blocking back/home/recents until completing a **3s Hold-to-Complete** wavy pill or **1s Hold-to-Snooze** |

Includes built-in **Test Reminder (5s)** triggers per habit, `BootRescheduleReceiver` across device reboots/timezone changes, and an interactive onboarding Permissions Hub with an Android 13+ **Restricted Settings Guide** (`RestrictedSettingsGuideSheet`).

### 3. Distraction-Blocking Focus Shields (`core/shield` + `ShieldBlockActivity`)
- **Quiet Hours (`SCHEDULED`):** Automatically pause distracting apps during focused blocks or overnight sleep windows (including wrap-around like `23:30 -> 07:00`).
- **Earn Unlock (`HABIT_GATED`):** Keep selected apps locked after a set hour until a linked habit is checked off in Cadence—unlocking automatically the moment you finish it.
- **Daily Cap (`DAILY_LIMIT`):** Track exact foreground event pairs via `UsageStatsManager.queryEvents()` from local midnight and lock apps once their daily budget expires.
- **Battery-Smart Monitor & Grace Passes:** `FocusShieldService` (`specialUse`) suspends polling completely when the screen turns off (`ACTION_SCREEN_OFF` / `USER_PRESENT`), protects launchers/SystemUI/Settings/IMEs, and offers a **3-second hold 5-minute emergency Grace Pass** (`2` per day).

### 4. Interactive Glance Home Widget (`feature/widget`)
- Resizable **Cadence Hydration** home screen widget built with **Jetpack Glance Material 3** featuring live glass progress and an interactive **`+1 Glass`** action that writes straight to Room and syncs both widget and alarms instantaneously.

---

## Material 3 Expressive Design System

<p align="center">
  <img src="assets/m3e-design-system.jpg" alt="Cadence Material 3 Expressive Themes, Accent Palettes, and Haze Frosted Glass" width="100%" />
</p>

- **5 Animated Theme Modes:** `OLED` (`#000000` default), `Dark` (`#121216`), `Dusk` (`#191926`), `Light` (`#F8F8FC` with adaptive pastel Bento fills & `#141526` ink), and `System` — cross-fading across tokens in `220ms FastOutSlowInEasing`.
- **5 Curated Palettes + Dynamic Color:** `Orion` (`#B4B8FF`), `Ocean` (`#7CC6FE`), `Forest` (`#78D696`), `Sunset` (`#F4A582`), and `Rose` (`#F7B8CC`), plus Android 12+ Material You toggling that preserves dark/OLED surfaces.
- **Borderless Tonal Bento & Organic Shapes:** Custom Bezier `ScallopedCookieShape` (8-lobe), `FourLeafCloverShape`, and `RoundedPentagonShape` layered into concentric icon halos and `8%` card corner watermarks.
- **Window-Aware Haze Glass vs. 100% Solid Sheets:** Live `dev.chrisbanes.haze` backdrop blur (`Solid`, `Frosted` `22.dp`, `Transparent` `14.dp` with top-edge specular rims) runs strictly on in-window floating surfaces (`FloatingAdaptiveDock`, `+` FAB, `ExpressiveSnackbar`, header pills), while modal bottom sheets use `1.0f` opaque elevated containers paired with a `62%` black scrim and animated `14.dp` root-screen background blur on Android 12+.
- **Editorial Google Fonts & 120fps Tuning:** Runtime switchable `Plus Jakarta Sans` (default), `Outfit`, `Space Grotesk`, and `System` with bundled TTF fallbacks and tabular numerals (`fontFeatureSettings = "tnum"`), peak refresh-rate negotiation (`preferredDisplayModeId`), `graphicsLayer` motion transforms, and hoisted `LazyListState`s.

---

## Multi-Timbral Procedural Audio, Streaks & Easter Eggs

<p align="center">
  <img src="assets/sound-and-rewards.jpg" alt="Procedural Droplet, Wood, and Glass Acoustics alongside Streaks and Scalloped Milestone Badges" width="100%" />
</p>

### Zero-Asset Sound Synthesis (`CadenceSoundEngine` — `cadence_sfx_v4`)
Generates 44.1 kHz 16-bit mono RIFF/WAVE effects into app cache at startup and routes them through `SoundPool` (`USAGE_MEDIA`) synchronized with `VibrationEffect` haptics:
- **Droplet:** Pure liquid exponential upward sine pitch glides (`2,200 Hz` low-pass) and a bubbling `440 Hz -> 660 Hz -> 880 Hz` completion arpeggio.
- **Wood:** `4ms` band-passed mallet noise transient (`900–1,400 Hz`) + damped hollow fundamental + `2.76x` marimba bar overtone (`1,800 Hz` low-pass, dry decay).
- **Glass:** Frosted harmonic stacks (`1.0x`, `2.42x`, `3.85x`) with delicate `3ms` attack and `110–220ms` crystal decay (`2,900 Hz` low-pass).

### Deterministic Streaks, Milestones & Secret Trophies
- **Streak Engine (`StreakAndRewardsEngine`):** Calculates per-habit streaks (skipping unscheduled `WEEKLY` weekdays without breaking chains), daily Momentum streaks, Hydration goal streaks, and Perfect Days across your full Room log history.
- **8 Vector Milestones & 8 Secret Easter Eggs (`EasterEggDetector`):** Discover hidden achievements like *Aquaman Mode*, *Ocean Certified*, *Early Bird*, *Midnight Clutch*, *Brain Fuel Connoisseur*, *Clean Sweep*, *Iron Will*, and *Speed Runner* displayed in a dedicated **Rewards & Milestones** sheet (locked trophies stay hidden behind `"???"` frosted silhouettes until unlocked).

---

## Project Structure

```text
Cadence/
├── SPEC.md                                     # Architecture & design specification
├── QA_CHECKLIST.md                             # Device verification & ADB alarm test guide
├── LICENSE                                     # MIT License
├── assets/                                     # Hero banner, architecture & M3E illustrations
│   ├── cadence-icon.svg
│   ├── hero-banner.jpg
│   ├── feature-pillars.jpg
│   ├── m3e-design-system.jpg
│   └── sound-and-rewards.jpg
└── app/
    ├── schemas/                                # Room schema exports (v1, v2)
    └── src/
        ├── main/java/com/cadence/routine/
        │   ├── CadenceApplication.kt & MainActivity.kt
        │   ├── di/AppContainer.kt              # Manual lightweight dependency graph
        │   ├── data/                           # Room entities, DAOs, migrations & DataStore prefs
        │   ├── core/
        │   │   ├── alarm/                      # Scheduler, FGS audio alarm & TYPE_APPLICATION_OVERLAY lockdown
        │   │   ├── audio/ & haptics/           # SoundPool PCM synthesizer & VibrationEffect sync
        │   │   ├── designsystem/               # Themes, palettes, shapes, typography, glass & wavy progress
        │   │   ├── permissions/                # Permissions hub + Android 13+ restricted settings helper
        │   │   ├── rewards/                    # Streak calculator & hidden Easter Egg detector
        │   │   └── shield/                     # UsageStats tracker, FocusShieldService & rule evaluator
        │   └── feature/                        # Onboarding, Today, Routines, Shields, Rewards, Settings, Widget, Lockdown
        └── test/java/com/cadence/routine/      # JUnit suite (HabitAlarmScheduler, Rollover, Shields, Rewards)
```

---

## Build, Test & Install

### Requirements
* Android Gradle Plugin `8.7.3` · Kotlin `2.0.21` · KSP `2.0.21-1.0.28`
* Compile / Target SDK `35` · Min SDK `26` (`Java 17` target)

### Commands
```bash
# Run the complete unit test suite (25 tests across 4 suites)
./gradlew testDebugUnitTest

# Build Debug APK
./gradlew assembleDebug

# Build R8-minified & resource-shrunk Release APK
./gradlew assembleRelease
```

### Quick Install on Device
Grab `Cadence-v1.0.0-release.apk` from [**Releases**](https://github.com/shreyansh-deb/Cadence/releases/tag/v1.0.0), install on Android 8.0+ (API 26–35), and use the interactive **Onboarding** to set up your Hydration tracker, preview themes/sounds, and follow the built-in **Quick 10s Unlock Guide** if Android 13+ restricts `Display Over Apps` or `Usage Access` for sideloaded APKs.

---

## License

MIT — see [`LICENSE`](LICENSE).
