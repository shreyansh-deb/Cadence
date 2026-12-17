<p align="center">
  <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/assets/icon.png" width="96" height="96" alt="Cadence" />
</p>

<h1 align="center">Cadence</h1>

<p align="center">
  An offline Android habit, hydration, and focus app with full-screen Lockdown reminders, app shields, and sleep/class Quiet Windows.
</p>

<p align="center">
  <a href="https://github.com/shreyansh-deb/Cadence/releases/latest">Release v1.3.0</a> · Android 8.0+ · <a href="LICENSE">MIT License</a>
</p>

---

Most reminders fail because you can swipe a notification away in half a second and keep scrolling. Cadence adds just enough intentional friction so routines stick: choose between quiet notifications, persistent alarms, or a full-screen Lockdown overlay, lock distracting apps until a linked habit is finished, and pause everything automatically during sleep or class.

Everything stays on your device with no accounts, analytics, or subscriptions.

## Screenshots

| Today & Hydration | Lockdown | Focus Shields |
| :---: | :---: | :---: |
| <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="230" alt="Today and Hydration" /> | <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="230" alt="Lockdown Reminder" /> | <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="230" alt="Focus Shields" /> |

| Quiet Schedules | Look & Feel | Settings & Audio |
| :---: | :---: | :---: |
| <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="230" alt="Quiet Schedules" /> | <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="230" alt="Look and Feel" /> | <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="230" alt="Settings and Audio" /> |

## Features

* **Hydration & Daily/Weekly Routines**: Track interval water windows (such as 09:00 to 23:00 with configurable glass sizes), daily routines, and weekday-specific habits grouped automatically by Morning, Afternoon, Evening, and Night. Hold cards for 2 seconds to avoid accidental check-offs, or log water straight from the home screen Glance widget.
* **Three Reminder Tiers**: Set each habit to **Gentle** (notification with Done and Snooze actions), **Alarm** (looping chime on the alarm stream), or **Lockdown** (full-screen overlay that stays pinned until you hold for 3 seconds to complete or hold 1 second to snooze for 10 minutes).
* **Focus Shields**: Lock distracting apps with three rule types: **Quiet Hours** (scheduled time windows), **Daily Cap** (per-day usage budget across selected apps), and **Earn Unlock** (keep apps blocked after a start time until a linked habit is done). Need brief access? Hold 3 seconds on the block screen for a 5-minute Grace Pass (up to 2 per day).
* **Quiet Schedules & Ringer Freeze**: Enable built-in **Sleep** (`Drop`) or **College** (`Hold & Resume`) schedules, toggle a quick manual **Pause Reminders** switch with optional timer, and let Cadence automatically freeze and re-deliver reminders if your phone is in Silent or Vibrate.
* **Themes, Glass & Sound**: Switch between five theme modes (`OLED`, `Dark`, `Dusk`, `Light`, `System`), five accent palettes (`Iris`, `Ocean`, `Forest`, `Sunset`, `Rose`) plus Material You dynamic colors, three surface styles (`Solid`, `Translucent`, `Liquid Glass`), and four font options (`Plus Jakarta Sans`, `Outfit`, `Space Grotesk`, system sans) with tabular numbers. Includes three synthesized sound banks (`Droplet`, `Wood`, `Glass`), paired haptics, schedule-aware streaks, and hidden milestone trophies.
* **Offline Storage & In-App Updates**: Habits, logs, shields, and schedules are saved locally using Room and DataStore. Check and install newer releases directly inside **Settings -> Updates** via GitHub Releases.

## Install

Download the signed `Cadence-v1.3.0.apk` from [GitHub Releases](https://github.com/shreyansh-deb/Cadence/releases/latest) on devices running Android 8.0 through Android 15 (API 26 to 35).

### Sideloading on Android 13+: Allow Restricted Settings

Android blocks **Display Over Apps** and **Usage Access** by default on manually installed APKs. Cadence includes an in-app walkthrough under **Settings -> Permissions**, or you can enable it manually:

1. Open **Settings -> Apps -> Cadence** (*App Info*).
2. Open the three-dot menu in the top-right corner and tap **Allow restricted settings**.
3. Return to Cadence and grant **Display Over Apps** and **Usage Access**.

## Tech Stack

* Kotlin 2, Jetpack Compose, Material 3
* Room (with KSP and schema exports), Jetpack DataStore, WorkManager, Jetpack Glance
* Custom AGSL RuntimeShaders (Android 13+) and Haze backdrop blur
* Synthesized 44.1 kHz PCM WAV audio via SoundPool and AudioTrack (`USAGE_ALARM`)

## Build From Source

```bash
git clone https://github.com/shreyansh-deb/Cadence.git
cd Cadence
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Release builds use `keystore.properties` if present in the project root, or fall back to the local Android debug keystore for personal testing.

## License

Licensed under the [MIT License](LICENSE).
