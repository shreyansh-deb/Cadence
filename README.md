<p align="center">
  <img src="assets/cadence-icon.svg" alt="Cadence App Icon" width="88" height="88" />
</p>

<h1 align="center">Cadence</h1>

<p align="center">
  <strong>A tactile habit, hydration, and focus app you actually can't ignore.</strong>
</p>

<p align="center">
  <em>Built for routines that stick — combining escalating reminders, habit-gated app locks, real frosted glass, and soothing touch audio in a 100% offline Android app.</em>
</p>

<p align="center">
  <a href="https://github.com/shreyansh-deb/Cadence/releases/tag/v1.2.0">
    <img src="https://img.shields.io/badge/Release-v1.2.0-B4B8FF?style=for-the-badge&logo=android&logoColor=181A45" alt="Release v1.2.0" />
  </a>
  <img src="https://img.shields.io/badge/Android-8%E2%80%9315-3DDC84?style=for-the-badge&logo=android&logoColor=0B2616" alt="Android 8-15" />
  <img src="https://img.shields.io/badge/Kotlin%20%2B%20Compose-Material%203-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-246D48?style=for-the-badge" alt="MIT License" />
  </a>
</p>

<p align="center">
  <img src="assets/hero-banner.jpg" alt="Cadence Routines, Hydration and Focus Hero Banner" width="100%" />
</p>

---

## Why Cadence?

Most habit trackers fail for one simple reason: **it takes half a second to swipe a notification away and keep scrolling.**

**Cadence** fixes that with intentional friction that still feels calm to use. Start with a gentle nudge, escalate to a persistent alarm, or turn on **Lockdown** — a full-screen overlay you can't dismiss with Home or Back until you hold for 3 seconds. Pair your habits with **Focus Shields** to lock distracting apps during Quiet Hours, cap daily screen time, or make yourself *earn* access to an app by finishing a routine first.

Every interaction is designed to feel physical and unhurried — from real-time frosted glass and 5 expressive themes (OLED to Light) to distinct touch sound profiles, a Home screen hydration widget, streaks, and hidden easter eggs. No accounts, no cloud tracking, no subscriptions.

---

## Core Features

<p align="center">
  <img src="assets/feature-pillars.jpg" alt="Cadence Core Pillars: Rhythms, Strictness, Focus Shields, and Momentum" width="100%" />
</p>

* **What's New in `v1.2.0`** — Optical **Liquid Glass** lens refraction & chromatic dispersion paired with **Translucent** glass (`GlassStyle.TRANSLUCENT`) and the **`Iris`** palette, hardened un-bypassable **Lockdown** modal system overlay, pointer-locked **2-second hold-to-complete** habit cards with radial ink bloom, **Ringer Freeze Watcher** (`ReminderFreezeWatcherService`), and expanded **Developer Lab** 1-tap test modes.
* **Smart Routines & Hydration** — Set interval water windows (like `8 AM – 12 AM` with custom glass sizes), daily habits, and weekly routines that only appear on scheduled days. Automatic time-of-day grouping (`Morning`, `Afternoon`, `Evening`, `Night`) keeps `Today` focused, a scroll-safe **2-second pointer-locked hold** prevents accidental taps, and a live **Home Screen Hydration Widget** lets you log water right from your launcher.
* **3-Tier Strictness That Works** — Choose **Gentle** (quiet notification with `Mark Done`, `+1 Glass`, and `Snooze 15m` actions), **Alarm** (persistent escalating chime with rhythmic haptic pulses), or **Lockdown** (true system overlay that stays pinned above Home, Back, and Recents until you finish the 3-second hold-to-complete wavy pill).
* **Focus Shields (3 Simple Locks)**
  * **Quiet Hours:** Lock distracting apps automatically during sleep, morning, or study windows.
  * **Earn Unlock:** Keep apps paused after a set time until you finish a linked habit — complete the habit, and apps unlock right away.
  * **Daily Cap:** Set a daily screen-time budget for tempting apps; hit the cap, and apps stay paused until midnight.
  * *Emergency Valve:* Hold **3 seconds** on any blocked screen to claim a **5-minute Grace Pass** (up to 2 per day).
* **Material 3 Expressive Look, Feel & Audio** — Switch between 5 smooth animated themes (`OLED`, `Dark`, `Dusk`, `Light`, `System`), 5 tonal palettes (`Iris`, `Ocean`, `Forest`, `Sunset`, `Rose`) + Material You dynamic color, `Solid`, `Translucent`, and **Liquid Glass** floating surfaces, `Plus Jakarta Sans` / `Outfit` / `Space Grotesk` fonts with crisp tabular numerals, and 3 distinct touch sound profiles (`Droplet`, `Wood`, `Glass`) paired with precision micro-haptics.
* **Streaks, Milestones & Hidden Easter Eggs** — Schedule-aware habit streaks (weekly habits never break on off-days), unlockable scalloped M3E badges, and playful hidden easter eggs (like 200% hydration, early-bird finishes, midnight clutches, and clean daily sweeps).

<p align="center">
  <img src="assets/m3e-design-system.jpg" alt="Five Expressive Themes, Scalloped Palettes, and Frosted Glass Dock" width="100%" />
</p>

<p align="center">
  <img src="assets/sound-and-rewards.jpg" alt="Procedural Droplet, Wood, and Glass Acoustics with Streaks and Milestone Badges" width="100%" />
</p>

<!--
## Screenshots

| Today | Lockdown | Focus Shields | Look & Feel |
| :---: | :---: | :---: | :---: |
| <img src="assets/screenshots/today.png" width="200" alt="Today Screen" /> | <img src="assets/screenshots/lockdown.png" width="200" alt="Lockdown Overlay" /> | <img src="assets/screenshots/shields.png" width="200" alt="Focus Shields" /> | <img src="assets/screenshots/appearance.png" width="200" alt="Look and Feel Sheet" /> |
-->

---

## Download & Install (`v1.2.0`)

Download the signed, R8-optimized release APK directly from [**GitHub Releases (`Cadence-v1.2.0.apk`)**](https://github.com/shreyansh-deb/Cadence/releases/tag/v1.2.0) and install on any phone running **Android 8.0 – 15** (`API 26–35`). Future releases notify and install right inside **Cadence → Settings → Updates**.

### Sideloading on Android 13–15? ("Allow Restricted Settings")
Android restricts **Display Over Apps** and **Usage Access** for newly sideloaded APKs by default. Cadence includes an interactive guide inside onboarding and Settings, or you can unlock them in 10 seconds:
1. Open **Settings → Apps → Cadence** (*App Info*).
2. Tap the **three-dot menu (`⋮`)** in the top-right corner and select **Allow restricted settings** (confirm with fingerprint or PIN).
3. Return to **Cadence → Permissions**, then grant **Display Over Apps** and **Usage Access**.

---

## Under the Hood

For Android engineers curious how Cadence stays responsive and 100% offline:

* **Stack:** Kotlin `2.0.21` · Jetpack Compose (Material 3 Expressive) · Edge-to-Edge · Min SDK 26 / Target SDK 35 · Manual `AppContainer` DI.
* **Local Storage:** Room Database + KSP (schema migrations `v1 -> v2`) for habits, daily logs, and focus shields; Jetpack DataStore Preferences for appearance, audio, streaks, and reward flags.
* **Glass & Solid Modal System:** Real-time backdrop effects scoped exclusively to in-window floating surfaces (`FloatingAdaptiveDock`, detached `+` FAB, `ExpressiveSnackbar`, top pills) across `Solid`, `Translucent` (2-stage GPU blur + AGSL refraction and vibrancy on Android 13+, with `dev.chrisbanes.haze` fallback), and **Liquid Glass** (1-stage optical AGSL lens refraction, chromatic aberration, and specular rim alignment), paired with `1.0f` opaque modal bottom sheets and animated `14.dp` Android 12+ root blur behind active sheets.
* **Zero-Asset Procedural Audio:** Synthesizes 44.1 kHz 16-bit mono RIFF `.wav` banks at startup for **Droplet**, **Wood**, and **Glass** timbres (`SoundPool` `USAGE_MEDIA`) synchronized with `VibrationEffect` haptics.
* **Enforcement, Monitoring & Auto-Updates:** `AlarmManager` (`setAlarmClock` + `setExactAndAllowWhileIdle`), `mediaPlayback` foreground alarm service, hardened `TYPE_APPLICATION_OVERLAY` + `setFullScreenIntent` Lockdown controller + `ReminderFreezeWatcherService`, screen-interactive `specialUse` app-usage monitor (`UsageStatsManager.queryEvents`), battery exemption helper, an interactive **Jetpack Glance** home widget, and a WorkManager + `FileProvider` **GitHub Releases** auto-updater.
* **Performance & Verification:** Resolution-matched peak `preferredDisplayModeId` (`120–144 Hz`), `graphicsLayer` motion transforms, zero-allocation draggable dock physics (`DockPhysics`), leaf-isolated `WavyProgressIndicator` drawing, R8 full minification & resource shrinking, and `39` automated unit tests across dock physics, glass/palette migration, SemVer comparison, scheduling, rollover, shield evaluation, and streaks (`./gradlew testDebugUnitTest`).

See [`docs/SPEC.md`](docs/SPEC.md) and [`docs/QA_CHECKLIST.md`](docs/QA_CHECKLIST.md) for the full technical architecture and device verification script.

---

## Build From Source

```bash
git clone https://github.com/shreyansh-deb/Cadence.git
cd Cadence

# Run automated unit tests
./gradlew testDebugUnitTest

# Build R8-optimized Release APK
./gradlew assembleRelease
```

---

## License

Licensed under the [**MIT License**](LICENSE).
