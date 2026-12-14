# Cadence — Device QA & Verification Checklist (5-Minute Script)

Use this checklist on a physical Android 12–15 device to verify every user flow, visual token, audio cue, persistence guarantee, and background alarm path after installing `app-debug.apk`.

---

## 1. Fresh Install & Guided Onboarding (5 Pages)
1. **Page 1 (Welcome & Canvas):**
   - Tap `OLED`, `Dark`, `Dusk`, and `Light` cards.
   - Verify smooth ~220ms color transitions with legible text, icons, and zero harsh flicker.
2. **Page 2 (Three Rhythms):**
   - Confirm `Interval`, `Daily`, and `Weekly` Bento cards render with clean `Plus Jakarta Sans` + `tnum` numerals and zero clipped text.
3. **Page 3 (Strictness Hold Demo):**
   - Press and release the `Press & Hold 3s to Dismiss` wavy pill early; verify it springs smoothly back to `0%`.
   - Hold continuously for 3 seconds; verify haptic + audio ticks every ~500ms and green completion state at `100%`.
4. **Page 4 (Hydration Setup):**
   - Adjust Active Window (`08:00` → `24:00`), choose a Glass Size (`250 ml`, `300 ml`, or `500 ml`), adjust Daily Glasses stepper (confirm live total ml readout updates cleanly), select Cadence (`60m` / `90m` / `2h`), and pick Strictness (`Gentle` / `Alarm` / `Lockdown`).
   - Tap **Save Hydration & Continue** → confirm completion chime plays and pager advances to Page 5.
5. **Page 5 (Permissions Hub) & Spotlight Arrival:**
   - Verify permission rows (`Notifications`, `Exact Alarms`, `Full-Screen Takeovers`, `Display Over Apps`, `Usage Access`, `Unrestricted Battery`) render clean 1–2 line explanations and aligned `Grant` buttons with zero overlap or `"Suggested"` badges.
   - Tap the inline `"Restricted on Android 13+? Quick 10s unlock guide"` link on `Display Over Apps` or `Usage Access` to confirm the 3-step `RestrictedSettingsGuideSheet` opens solidly over a blurred background.
   - Grant desired permissions, then return and verify status badges turn green (`Granted`).
   - Tap **Start Using Cadence** → confirm landing on `Today` with your configured **Hydration** hero card (`+1 Glass (<unit> ml)`) and the dismissible spotlight tip banner below it.
   - Tap `+1 Glass` (or the banner `X`) → verify spotlight dismisses permanently and droplet SFX + `ExpressiveSnackbar` (`Undo`) fire cleanly.

---

## 2. Skip Flow & Replay De-Duplication
1. Open **Settings → Permissions / Replay Tutorial**, tap the top-right **Skip** pill immediately.
   - Confirm instant navigation to `Today` with **no** onboarding spotlight shown.
2. Open **Settings → Replay Tutorial**, navigate to Page 4, change daily target (e.g., to `10`), and tap **Save Hydration & Continue**.
   - Open **Routines** tab and confirm only **one** `Hydration` habit exists with the updated target (zero duplicate rows).

---

## 3. Material 3 Expressive UI, Glass, Audio & Sheets
- **Light Mode & Theme Switch:** Cycle `System`, `Light`, `Dusk`, `Dark`, and `OLED` from `Today` top-right pill and **Settings → Look & Feel**. Confirm high-contrast ink in `Light` mode, soft tonal Bento cards, and adaptive dock active pill colors across all 5 palettes (`Orion`, `Ocean`, `Forest`, `Sunset`, `Rose`).
- **In-Window Glass Modes:** Switch between `Solid`, `Frosted`, and `Transparent` while scrolling `Today`. Confirm live Haze blur applies behind the Floating Dock, `+` FAB, snackbar, and top header pills with a crisp vertical specular rim.
- **100% Solid Bottom Sheets:** Open **New Habit**, **Look & Feel**, **Performance & Motion**, and **Permissions**. Verify zero background text/icons bleed through any sheet surface and background content blurs/dims softly behind the sheet.
- **Audio & Haptics:** On launch, tap buttons immediately and in **Settings → Sound & Haptics** switch `Droplet | Wood | Glass` and tap `Droplet`, `Toggle`, `Tab`, `Chime`. Verify warm non-harsh playback paired with haptics.

---

## 4. Persistence & Midnight / Time Checks
1. Log hydration glasses, create one `Daily` habit and one `Weekly` habit (today + another weekday), and toggle one item complete.
2. Verify non-matching `Weekly` habits stay hidden on `Today` while remaining editable in `Routines`.
3. Force-close the app (`Settings → Apps → Cadence → Force stop`) and relaunch. Confirm all habits, theme/font settings, and today's completed counts persist intact.

---

## 5. Live 3-Tier Reminders (`Test Reminder (5s)`)
In **Routines**, tap a habit to edit and use the **Test Reminder (5s)** button across each strictness tier:
1. **Gentle:** Switch apps or lock within 5s → verify notification on `cadence_gentle` with `+1 Glass` / `Mark Done` and `Snooze 15m` actions; tap action and verify Room updates and notification clears.
2. **Alarm:** Set tier to `Alarm`, tap **Test Reminder (5s)**, switch apps → verify looping soothing chime (`USAGE_ALARM`), rhythmic haptic pulse, and ongoing notification until tapping `Mark Done`, `Snooze 15m`, or 3-minute safety timeout.
3. **Lockdown (Screen Unlocked):** With `Display Over Apps` granted, tap **Test Reminder (5s)** and switch to another app → after 5s, verify pitch-black OLED `LockdownActivity` takes over immediately.
4. **Lockdown (Screen Locked):** With `Full-Screen Takeovers` granted, tap **Test Reminder (5s)** and lock the phone immediately → after 5s, verify screen wakes into `LockdownActivity`. Confirm system back gesture is blocked, releasing hold `< 3s` springs the wavy bar back, holding `3s` completes & closes cleanly, and holding `1s` on the snooze pill schedules a 10m snooze and closes.
5. **Permission Denial Safety:** Revoke `Notifications`, `Exact Alarms`, or `Full-Screen Takeovers` in Android Settings and trigger `Test Reminder (5s)` → verify graceful fallback and zero crashes.

---

## 6. Focus Shields Verification (`Usage Access`, Overlay & Grace Pass)
1. **Permissions & Auto-Hide Banner:** Open **Shields**. If `Usage Access` or `Display Over Apps` is missing, grant both via the inline `Grant` pills and verify the banner automatically disappears on return.
2. **Starter Shields & App Picker:** Tap **Add Starter Shields** (if empty) or `+ New Rule`, open **Select Apps**, verify instant search + cached app icons scroll smoothly, and pick 1–2 test apps (e.g., Chrome or YouTube).
3. **Preview Shield Overlay:** Edit any rule and tap **Preview Shield Screen** → confirm pitch-black OLED `ShieldBlockActivity` renders the app/shield icon halo and primary CTA. Verify back gesture routes to the Home launcher.
4. **3-Second Hold 5-Minute Grace Pass:** In the shield screen, hold **Hold 3s for 5-min Grace Pass** until 100% (`~3s`) → confirm remaining count drops (`2 left today` → `1 left today`), `ShieldBlockActivity` closes, and the protected app opens freely for 5 minutes before re-locking (and becomes disabled once `0 left today` is reached).
5. **Habit-Gated Unlock Flow:** Enable a `Habit-Gated` rule linked to an uncompleted Today habit (with activation time `<=` current time). Open a shielded app → confirm `ShieldBlockActivity` blocks it with **Open Cadence & Complete Habit**. Tap it to jump straight to `Today` (habit highlighted), check off the habit, then re-open the app → confirm it unlocks immediately.
6. **Daily Limit Trigger:** Set a `Daily Limit` rule (`10m` or lower than today's accumulated usage on a test app) → open the app and verify blocking triggers cleanly without blocking Cadence, Launcher, SystemUI, or Settings.
7. **Service Lifecycle:** Toggle all Shield rules `OFF` → confirm the silent `Focus Shields active` monitor notification stops immediately. Toggle one `ON` → verify it starts cleanly and sleeps whenever the screen locks.

---

## 7. Final Release & Reliability Verification

1. **Un-Bypassable Lockdown Overlay (Home / Back / Recents):**
   - Grant `Display Over Apps`, set a test habit to `Lockdown`, and trigger **Test Reminder (5s)** while unlocked (or unlock from lockscreen).
   - Once the pitch-black OLED overlay appears, attempt **Back gesture**, **Home swipe/button**, and **Recents** → confirm the `TYPE_APPLICATION_OVERLAY` view stays pinned over all apps and the launcher until you complete the **3-second Hold-to-Complete** (or **1-second Hold-to-Snooze**).
   - Revoke `Display Over Apps`, trigger Lockdown again, and swipe Home → confirm the `500ms` watchdog in `CadenceAlarmService` re-brings `LockdownActivity` back cleanly until completed/snoozed.
2. **Battery Optimization Exemption:**
   - Open **Settings → Permissions & Reliability** (or **Shields** permission banner / Onboarding Page 5), tap **Unrestricted Battery**, allow *Don't optimize / Unrestricted*, and return → confirm status flips to **Granted** on `ON_RESUME` and the Shields permission banner hides once `Usage Access`, `Display Over Apps`, and `Unrestricted Battery` are all granted.
3. **First-Time Shields Guide:**
   - Open **Shields** on a fresh install → confirm the **How Focus Shields Work** explainer card appears with **Quiet Hours**, **Earn Unlock**, and **Daily Cap** rows plus the 5-minute Grace Pass note.
   - Tap **Got it** to dismiss it (`shieldsIntroDismissed = true`), tap the top-right **`?`** icon button to re-open it anytime, and tap **Create Your First Shield** to launch the guided 3-step `AddEditShieldSheet`.
4. **Adaptive Icon, Splash Screen & Home Screen Hydration Widget:**
   - Verify the custom scalloped M3E launcher icon (and Android 13+ monochrome themed icon if enabled) and pitch-black `#000000` cold-start splash screen with zero white flash.
   - Long-press the Android home screen → **Widgets** → add **Cadence Hydration** (resizable `2x1` / `4x1`).
   - Tap **`+1 Glass`** directly on the widget → confirm count and `ml` update immediately, and open **Cadence → Today** to verify the Hydration card matches identically (and vice versa when logging/undoing inside the app).
5. **R8-Optimized Release APK Installation:**
   - Install `app/build/outputs/apk/release/app-release.apk` (for example `adb install -r app/build/outputs/apk/release/app-release.apk`), open **Today**, **Routines**, **Shields**, **Settings**, and add the **Cadence Hydration** widget to verify zero R8 class-stripping crashes.

---

## 8. Helpful ADB Verification Commands

Inspect scheduled Cadence alarms registered with `AlarmManager`:
```bash
adb shell dumpsys alarm | grep com.cadence.routine
```

Simulate device reboot to verify `BootRescheduleReceiver` re-arms all active habits:
```bash
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -n com.cadence.routine/.core.alarm.BootRescheduleReceiver
```

Watch live runtime logs / verify zero crashes during tests:
```bash
adb logcat -s AndroidRuntime:E Cadence:*
```
