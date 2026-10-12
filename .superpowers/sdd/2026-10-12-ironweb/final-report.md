# Ironweb final report (2026-10-12, ~11:33-11:47)

## Status per step
- Step 0, slider stale-value fix: DONE. `onValueChangeFinished` now commits the live `drag` state for the multiplier and weekly-bonus sliders. Main and androidTest code compile. The 3 new instrumented SettingsUiTest cases were NOT run.
- Task 17, notifications and reminders: DONE. Code in app/src/main/java/app/ironweb/work/: Channels, ReminderScheduler (fireTime, rescheduleAll/rescheduleNow, 48 h window, stale cancel via SharedPreferences key set, inexact setAndAllowWhileIdle), ReminderReceiver.kt (Notify helper, ReminderReceiver, ActionReceiver, BootReceiver), Workers (6 h sweep, self-rescheduling DailySummaryWorker and StreakAtRiskWorker), PermissionGate (explanation dialog, then system request, then a dismissible banner if denied). Wiring: AppContainer.installBackgroundWork() sets reminderRescheduler and onChanged; IronwebApp.onCreate creates channels, enqueues workers and reschedules; MainActivity opens day/{epochDay} from an intent extra. Manifest gains only POST_NOTIFICATIONS and RECEIVE_BOOT_COMPLETED. The daily jobs are re-armed when summaryMinute or streakCheckMinute changes.
- Task 18, Glance widgets: DONE (compiled; not placed on a home screen). widget/Widgets.kt has TodayWidget (Responsive 110x110 and 250x110, check button via CompleteNextAction), StreakWidget, receivers, WidgetUpdater.refreshAll (called on every Repository change) and a 15-min WidgetRefreshWorker. widget/WidgetMath.kt holds the pure text helpers. Provider XMLs, preview layouts and manifest receivers are added.
- Task 19, README and release: DONE. README.md and keystore.properties.example are written. The release build is signed with a throwaway keystore in the scratchpad, and `apksigner verify` passes (V2, CN=Throwaway). The temporary keystore.properties is deleted. R8 needed no keep rules.
- Step 4, emulator check: DONE, partly (see "Observed on the emulator").

## Commits (feature/ironweb-app)
- 4fe095d fix(settings): sliders commit the live value
- 1a45ce5 feat(reminders): inexact block reminders, boot/time receivers, summary and streak workers, permission gate
- 3629969 feat(widgets): Glance Today and Streak widgets ... ; re-arm daily jobs on settings change
- a5d609e docs: README and keystore.properties.example
- (this report commit)

## Tests and builds
- `./gradlew testDebugUnitTest assembleDebug`: 324 JVM unit tests across 27 suites, 0 failures, 0 errors, 0 skipped (parsed from the build/test-results XML). New tests: FireTimeTest (5) and WidgetMathTest (5).
- Debug APK: app/build/outputs/apk/debug/app-debug.apk, 16,584,371 bytes.
- Release APK: app/build/outputs/apk/release/app-release.apk, 3,132,277 bytes. R8 and resource shrinking are on, and it is signed with the throwaway key.
- Instrumented suite: NOT run in this session.

## Observed on the emulator (emulator-5554, API 36; the physical phone was not touched)
- The debug APK installed and launched with `--ez seed true`. Today showed the seeded data. Logcat had no FATAL exceptions.
- The in-app "Allow notifications?" dialog appeared first. Tapping Continue opened the system prompt, and Allow left the permission granted=true.
- `dumpsys alarm` showed app.ironweb REMINDER alarms as RTC_WAKEUP with an inexact window (for example origWhen 12:50 with window +50m).
- With `adb root`, sending the REMINDER broadcast posted a notification on the "reminders" channel (importance 4) with 2 actions, Start and Mark done.
- Tapping "Mark done" in the shade cancelled the notification. Today's count went from "1 of 5 done" to "2 of 5 done".
- The release APK (after uninstalling debug) launched without a crash. With no seed data it scheduled no alarms.
- `dumpsys appwidget` lists both widget providers.
- The emulator was shut down afterwards.

## Not observed or known gaps
- Widgets were never added to a launcher, so their rendering, check button and tap-to-open are unverified.
- A real alarm firing at its time, the Start action's navigation, boot/timezone rescheduling, and the summary and streak workers firing were not observed.
- The banner shown when the permission is denied was not exercised. It overlays the top of the screen (padding 32dp) and may overlap headers.
- The widget always uses 24 h time. Its check button can mark an upcoming, not-yet-started block done.
- The streak notice is skipped on days with no blocks. That is stricter than "no completion today".
- Reminder lead: null means the Settings default, and a negative value is treated as "off". This is an assumption about the Block model.
- Stale-alarm tracking relies on a SharedPreferences set. Request codes come from a hash of (blockId, epochDay), so collisions are theoretically possible.
- The SettingsUiTest changes from step 0 compile but were not run. No full connectedDebugAndroidTest run was done.
- There was a one-off System UI ANR dialog on the emulator during boot (system, not app).
