<p align="center">
  <img src="https://raw.githubusercontent.com/shreyansh-deb/Cadence/main/assets/icon.png" width="96" height="96" alt="Cadence" />
</p>

<h1 align="center">Cadence (Moved to Inhabit)</h1>

> **Notice:** Cadence has moved to **[Inhabit](https://github.com/shreyansh-deb/Inhabit)** (`com.inhabit.app`). All new features, bug fixes, and future updates live there going forward.
>
> This final **Cadence v1.4.1** release includes a built-in one-tap installer to download and install the latest signed Inhabit APK directly, plus a reminder pause switch so you do not get duplicate alarms.

<p align="center">
  <a href="https://github.com/shreyansh-deb/Inhabit">Go to Inhabit</a> · <a href="https://github.com/shreyansh-deb/Cadence/releases/latest">Final Cadence v1.4.1</a> · Android 8.0+ · <a href="LICENSE">MIT License</a>
</p>

---

## Moving to Inhabit

1. Update to **Cadence v1.4.1** (from GitHub Releases or Orion Store).
2. Open Cadence to read the note from the developer and tap **Download & Install Inhabit**.
3. Because the app ID changed (`com.cadence.routine` to `com.inhabit.app`), Inhabit installs as a separate app alongside Cadence.
4. Once your routines are set up in Inhabit, tap **Open Inhabit** and **Uninstall Cadence** (Cadence also pauses its future reminders once Inhabit is detected).

What is waiting in [Inhabit](https://github.com/shreyansh-deb/Inhabit): Daily, Weekly, and Monthly rhythm reports with 9:16 Story posters, the living presence mark, linked habits, improved rolling hydration timers, Quiet Windows, Silent and Vibrate Freeze, and offline JSON backup.

## Legacy Features in Cadence

* Hydration, daily, and weekly routines with 2-second hold-to-complete cards and a home screen widget.
* Three reminder tiers: Gentle notifications, looping Alarms, and full-screen Lockdown overlays.
* Focus Shields with Quiet Hours, Daily Cap budgets, and Earn Unlock rules.
* Quiet Schedules (Sleep and College) and automatic Silent or Vibrate Freeze.
* Five themes, five color palettes plus Material You, Solid/Translucent/Liquid Glass surfaces, and synthesized sound banks.

## Final Release APK

Download the signed `Cadence-v1.4.1-migrate-to-Inhabit.apk` from [GitHub Releases](https://github.com/shreyansh-deb/Cadence/releases/latest) on Android 8.0 through Android 15 (API 26 to 35).

### Sideloading on Android 13+: Allow Restricted Settings

If Android blocks **Install unknown apps**, **Display Over Apps**, or **Usage Access** on a manually installed APK:

1. Open **Settings -> Apps -> Cadence**.
2. Tap the three-dot menu in the top-right corner and select **Allow restricted settings**.
3. Return to Cadence and grant the permission you need.

## Build From Source

```bash
git clone https://github.com/shreyansh-deb/Cadence.git
cd Cadence
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

## License

Licensed under the [MIT License](LICENSE).
