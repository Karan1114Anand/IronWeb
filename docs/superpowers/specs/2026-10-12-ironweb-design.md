# Ironweb: Design Spec

A gamified personal schedule planner for Android (day, week and month planning), with home-screen widgets and reminder notifications, delivered as an installable APK.

## 1. Goal and success criteria

- Installable debug APK; release signing configured via git-ignored `keystore.properties`.
- Passing JVM unit tests for the `domain/` package: overlap, recurrence, streak, XP and weekly bonus, quests, YouTube URL parser.
- Instrumented tests written for Room DAOs and one Compose test for the day view (run on an emulator if the toolchain allows).
- README: setup, XP/streak/quest rules, widget and reminder scheduling, Android version limits, how to add a link type, signing steps.
- Final summary states what was built and what was left out.

## 2. Decisions and assumptions

| Area | Decision |
|---|---|
| Stack | Kotlin, Jetpack Compose, Material 3, Room, WorkManager, Glance, DataStore |
| SDK | minSdk 26; targetSdk/compileSdk = current stable release at build time |
| Architecture | Single module, MVVM, repository layer, manual DI (no Hilt), pure-Kotlin `domain/` |
| Video | `android-youtube-player` library (no arbitrary WebViews) |
| Reminders | `AlarmManager.setAndAllowWhileIdle` (inexact); no `SCHEDULE_EXACT_ALARM` |
| Theme | No THEME.md exists; Ironweb tokens created first (section 7) |
| Toolchain | Project-local, git-ignored `.toolchain/` (JDK 17, Gradle, Android SDK); no sudo, no system installs |

## 3. Structure

```
ui/       Compose: Home(Today), Day, Week, Month, BlockEditor, VideoPlayer, Progress/Badges, Settings
domain/   pure Kotlin: Overlap, Recurrence, Xp, Streak, Quests, Badges, YouTubeUrl
data/     Room (entities, DAOs), Repository, JSON backup (SAF), DataStore settings
work/     WorkManager workers, ReminderScheduler, boot receiver, notification channels
widget/   Glance: TodayWidget (2x2, 4x2), StreakWidget (2x1)
```

All data changes go through the repository, which calls a single `onDataChanged()` hook: refresh widgets and reschedule reminders.

## 4. Data model

- **Block**: id, title, startMinute, endMinute, category (study|work|health|personal), notes, reminderLeadMinutes (null = default), recurrence (none | daily | weekdays | weekly, with start date; one-off blocks keep their date here).
- **Completion**: (blockId, date), timestamp. Recurring blocks are expanded on read, not stored as copies; completing an instance affects that date only; editing a series changes future days.
- **Link**: blockId, url, type, title, progress note, last video position, finished flag.
- **DayXp**: date, xp awarded (frozen record). **WeekXp**: week start, bonus awarded (frozen).
- **Badge**: key, unlocked date.
- **DailyQuests**: date, three quests generated once per day; progress derived from completions.
- **Settings** (DataStore): week start, 12h/24h, category XP multipliers, default reminder lead, summary time, streak-check time, weekly bonus max, sound, haptics.

**Past-day rule:** today and future days always recompute; past days with completions stay frozen in `DayXp`/`WeekXp`, so later edits or deletions never rewrite history.

## 5. Gamification rules

- **Day progress:** `done% = completed tasks / scheduled tasks` for that date (count-based).
- **Daily XP:** each task = `100 / scheduled tasks x category multiplier`. Default multipliers 1.0, so a full day = 100 XP. Unchecking a task removes its XP.
- **Weekly:** average of daily done% over days that have at least one scheduled task (empty days excluded). Shown in week view and home.
- **Weekly bonus:** `70 XP x week average` (70 configurable), awarded once on the first app open after the week ends (per week-start setting), then frozen. No scheduled tasks all week = no bonus.
- **Videos:** playback progress is recorded (resume position, progress note). Finishing (>=80%) marks the link finished and counts toward the "10 videos" badge and the "Finish one video" quest. Videos grant **no XP**.
- **Levels:** XP for level n = `100 x n^1.5`; titles Initiate, Apprentice, Journeyman, Adept, Veteran, Master, Ironweaver (full list in README). Home shows level and progress bar.
- **Streak:** a day counts if at least one block is completed. Today never breaks the streak before the day ends. A missed day resets to 0 with no XP penalty.
- **Quests:** three per day, picked once from the day's blocks. Pool: Complete N blocks, Study X hours (duration-based), Finish one video, Complete a health block, Hit 100% of today. Only satisfiable quests are eligible; "Complete N blocks" is the fallback. All three done = +50 XP.
- **Badges:** first block, 7-day streak, 30 blocks in a week, 10 videos finished; checked after every completion, unlocked once.
- **Feedback:** 160ms completion animation, haptic tick; sound off by default; reduced-motion respected.

## 6. Features

### Planning views
- **Day:** timeline 5:00-24:00 with blocks (title, start/end, category, notes, links). Create, edit, duplicate, delete; tap-to-reschedule and drag. Overlaps are flagged with a warning, never blocked.
- **Week:** seven columns of that week's blocks, total planned hours per day, weekly average.
- **Month:** calendar grid; per-day completion indicator (empty, partial, filled; distinguishable by shape as well as color).
- Week start day and 12h/24h time are settings.

### Links
- Multiple links per block.
- YouTube (`youtube.com/watch`, `youtu.be`, `youtube.com/shorts`) parsed to a video ID, with start times (`&t=120`, `?t=2m5s`), played in the embedded player; progress reported.
- Other links open via browser intent; card shows domain and title. No WebView embedding.
- Per-link progress note. Broken/private/removed videos show a clear placeholder with an "Open in YouTube" action.

### Notifications and reminders
- Channels created on first launch: Reminders, Daily summary, Streak.
- POST_NOTIFICATIONS (Android 13+): explanation screen first; denial keeps the app working and shows a settings banner.
- **Block reminders:** `setAndAllowWhileIdle` N minutes before each block (default 10, per-block override); actions "Start" (opens day view at that block) and "Mark done" (broadcast receiver, no UI). A periodic worker (6h) schedules the next 48h of blocks; rescheduling also runs on data change and BOOT_COMPLETED. May fire a few minutes late in Doze (documented).
- **Morning summary:** self-rescheduling one-time WorkManager job at the user's time, listing today's blocks and quests.
- **Streak-at-risk:** same mechanism, default 20:00, skipped if a block was completed that day.

### Widgets (Glance)
- **Today** (2x2, 4x2 via responsive sizing): next block, time remaining, quest progress; check button marks the next block done via an action callback; other taps open the day view.
- **Streak/XP** (2x1): streak, level, XP bar.
- Refresh: `updateAll()` from `onDataChanged()` plus a 15-minute periodic worker (WorkManager minimum), so countdowns may lag up to 15 minutes.

### Data and settings
- Room + repository. Full JSON export/import through the Storage Access Framework (versioned format; import validates before replacing).
- Settings: week start, 12h/24h, category multipliers, reminder lead, summary time, sound, haptics (plus streak-check time and weekly bonus max).

## 7. Theme and UI

Concept: steel tempering. Heated steel passes through straw, bronze, violet and blue as it hardens; that sequence is the progress language.

- **Palette:** Iron `#12161B`, Mill Steel `#1E252D`, Frost Steel `#EEF1F4`; primary Temper Blue `#3F6FB5` (lightened in dark); temper scale Straw `#D8B65A`, Bronze `#B7793B`, Violet `#7E5BA8`, Blue `#3F6FB5`. Categories: study violet, work blue, health verdigris `#2E9A8C`, personal straw. Dynamic color off; light and dark schemes follow system.
- **Progress:** XP bar and day completion run straw to blue; levels map to temper stages; month states also differ by shape.
- **Type:** Archivo (variable width) bundled for offline use; condensed bold for headings/numerals, normal width for body, tabular numerals for times; sentence case, no all-caps labels.
- **Shape:** timeline blocks are plates with one chamfered corner and a left edge that takes the temper color when done; other surfaces use 8-12dp rounding. The plates and temper bar are the one memorable element.
- **Icons:** custom vector line icons, 24dp grid, 1.75dp stroke; badges in temper colors.
- **Motion:** only in response to action; completion fills the edge and draws the check in 160ms.
- **Layout:** phones use a bottom bar (Today, Week, Month, Progress, Settings), 360dp baseline; tablets use a navigation rail and two-pane Day view (timeline + editor). Today screen: level and temper bar, three quests, next block, timeline.

## 8. Testing and delivery

- JVM unit tests (`domain/`): overlap detection, recurrence expansion, streak, XP and weekly bonus, quest generation/completion, YouTube parser (all URL forms and start times).
- Instrumented: Room DAOs; Compose day-view test.
- Verification before any success claim: run tests and build, report real output.
- Build: `assembleDebug` APK path reported; release config reads git-ignored `keystore.properties`; signing steps in README, no keystores committed.
- Android limits to document: Glance/widget behavior by API level, 15-minute minimum periodic work, Doze delay on inexact alarms, `SCHEDULE_EXACT_ALARM` not requested (and what it would require on Android 12-14), POST_NOTIFICATIONS on 13+, Android 15 foreground-start and boot-receiver restrictions where relevant.

## 9. Out of scope (v1)

Cloud sync and accounts, multi-device, calendar-provider integration, sound packs, exact-alarm mode, localization beyond English, iOS.
