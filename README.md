# Ironweb

An offline Android day planner that turns time blocks into XP, levels, streaks, daily quests and
badges. Kotlin + Jetpack Compose (Material 3), Room, DataStore, WorkManager, Glance widgets.
No account, no network use except opening links / the embedded YouTube player.

## Setup

Everything (JDK, Gradle, Android SDK, emulator image) lives in a project-local, git-ignored
`.toolchain/` directory, so nothing is installed system-wide:

- `.toolchain/jdk17` - a Temurin JDK 17 archive unpacked in place
- `.toolchain/gradle` - a Gradle distribution unpacked in place (the wrapper `./gradlew` is what builds use)
- `.toolchain/android` - Android `cmdline-tools` unpacked to `cmdline-tools/latest`, then
  `sdkmanager` installed `platform-tools`, `platforms;android-37.2`, `build-tools;37.0.0`
  (and 36.0.0), `emulator` and an x86_64 system image; licenses accepted with `sdkmanager --licenses`
- `.toolchain/avd` - the emulator AVD

```bash
source env.sh                      # sets JAVA_HOME, ANDROID_HOME, PATH for this shell
./gradlew testDebugUnitTest        # JVM unit tests
./gradlew assembleDebug            # app/build/outputs/apk/debug/app-debug.apk
./gradlew connectedDebugAndroidTest  # instrumented tests (needs a device/emulator)
bash scripts/start-emulator.sh     # boots the local AVD (slow: ~2 min)
```

With several devices attached, set `ANDROID_SERIAL` (e.g. `emulator-5554`) before adb/gradle.
Debug builds accept `adb shell am start -n app.ironweb/.MainActivity --ez seed true` to seed demo data.

### SDK choice

`compileSdk` 37 minor 2 (android-37.2, the only installed platform), `targetSdk` 37, `minSdk` 26.
minSdk 26 gives notification channels, adaptive icons and java.time without desugaring; Glance needs 23+.

## Architecture

```
app/src/main/java/app/ironweb/
  IronwebApp, AppContainer   manual DI root; creates channels, schedules workers, wires Repository.onChanged
  MainActivity               Compose host; opens day/{epochDay} when started from a notification/widget
  domain/                    pure Kotlin rules (Xp, Levels, Streak, Quests, Badges, Occurrences, Overlap, ...)
  data/                      Room entities/DAOs (db/), Repository (single write path), SettingsStore, Backup
  ui/                        Compose screens: home, day, week, month, editor, links, progress, settings, nav, theme
  work/                      reminders: ReminderScheduler, receivers, workers, Channels, PermissionGate
  widget/                    Glance TodayWidget, StreakWidget, WidgetUpdater, WidgetMath
```

Every mutation goes through `Repository`, which ends with `onChanged()`; `AppContainer` points that
hook at `ReminderScheduler.rescheduleAll()` and `WidgetUpdater.refreshAll()`. Past days are frozen
in `DayRecord`s; today and later are computed live.

## Game rules (exact formulas)

- **Day XP**: a day is worth 100 XP. With `n` scheduled blocks each completed block gives
  `100 / n * multiplier(category)`, summed and rounded (`Xp.dayXp`). Multipliers are set per category
  in Settings (default 1.0).
- **Day percent**: `completed / scheduled`, clamped to 0..1; days with no blocks are ignored.
- **Weekly bonus**: `round(weeklyBonusMax * average(day percent over active days of the week))`,
  `weeklyBonusMax` defaults to 70 (Settings). Awarded once per ended week (week start from Settings).
- **Levels**: advancing from level `L` costs `round(100 * L^1.5)` XP. Titles: Initiate, Apprentice,
  Journeyman, Adept, Veteran, Master, Ironweaver (Ironweaver for level 7+).
- **Streak**: consecutive days with at least one completion, ending today, or yesterday if today has
  no completion yet (an unfinished today never breaks the streak). Best streak is the longest run ever.
- **Quests**: generated per day, **up to three** (decision: three keeps the list glanceable; earlier
  candidates win). Candidate order: complete `min(3, n)` blocks (if `n >= 2`); study `min(120, floor(studyMin/30)*30)`
  minutes (if >= 30 study minutes scheduled); finish one video (if the day has a video link); complete
  a health block; finish every block (100 %); keep the streak. Completing all of a day's quests gives
  +50 XP.
- **Badges**: first block; 7-day streak; 30 blocks in one week; 10 videos finished.

## Reminders and widgets

- **Block reminders**: `ReminderScheduler.rescheduleAll()` arms one inexact
  `AlarmManager.setAndAllowWhileIdle` alarm per not-completed, not-past occurrence in the next 48 h,
  at `fireTime = (date at 00:00 + startMinute - leadMinutes)` in local time, converted with the current
  zone (a DST gap shifts forward, an overlap fires once at the earlier offset). Lead = block lead or the
  default lead from Settings. Stale alarms are cancelled. It runs on every data change, on app start,
  on boot / time / timezone change / package update (`BootReceiver`) and from a 6-hour periodic
  `ReminderSweepWorker`. The notification has **Start** (opens that day) and **Mark done**.
- **Daily summary / streak at risk**: self-rescheduling one-time WorkManager jobs at
  `summaryMinute` / `streakCheckMinute`; the streak notice is only posted when today has no completion.
- **Widgets**: `TodayWidget` (2x2 and 4x2 responsive: next block, time remaining, quest progress, check
  button, next three blocks when wide) and `StreakWidget` (2x1: streak, level title, XP bar). Refreshed
  on every data change and by a 15-minute periodic worker.

### Android version limits

- Doze and app standby can delay inexact alarms by several minutes (more in deep idle/restricted buckets).
- `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` are **not** requested: Ironweb is not an alarm clock or
  calendar, `USE_EXACT_ALARM` is policy-restricted on Play, and `SCHEDULE_EXACT_ALARM` is denied by
  default for new installs on Android 14+. A few minutes of slack is fine for a "starts soon" reminder.
- Android 13+ needs the runtime `POST_NOTIFICATIONS` permission: Ironweb explains first, then asks; if
  denied, a dismissible banner links to the system settings and the app works without notifications.
- Boot receivers only run after the user has opened the app once (stopped state); some OEMs block them.
- WorkManager's periodic minimum is 15 minutes, so the widget "time remaining" can be up to ~15 min stale
  when nothing else changes. Glance renders through RemoteViews; corner radius and sizes differ per
  launcher, and corner radius is ignored below Android 12.

## Adding a link type

1. Add a case to `LinkKind` in `ui/links/LinkResolver.kt`.
2. Recognise it in `LinkResolver.resolve(raw)` (return the new kind plus normalised URL/id).
3. Render it in `LinkCard` (`ui/links/LinkCard.kt`) and open it in `LinkOpener`.
4. Add JVM tests for `resolve` next to the existing `LinkResolver` tests.

## Release signing

```bash
keytool -genkeypair -v -keystore ~/keys/ironweb.jks -alias ironweb -keyalg RSA -keysize 4096 -validity 10000
cp keystore.properties.example keystore.properties   # git-ignored; fill in path and passwords
./gradlew assembleRelease
$ANDROID_HOME/build-tools/37.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Never commit keystores or `keystore.properties` (`*.jks`, `*.keystore`, `keystore.properties` are in
`.gitignore`). Without `keystore.properties` the release build is produced unsigned.

## What was left out

- Exact-time reminders (by design, see above); no snooze action.
- Reminder delivery, notification actions, boot rescheduling and widgets are compiled and unit-tested
  only in their pure parts; see the final report for what was observed on a device.
- The Today widget's check button marks the *next* block done, including one that has not started yet.
- 24-hour time is used in the widget regardless of the 12/24 h setting.
- No cloud sync, no accounts, no localisation beyond English, no tablet-specific widget layouts.
