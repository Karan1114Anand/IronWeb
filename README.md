<p align="center">
  <img src="docs/branding/logo.png" width="120" alt="Ironweb logo">
</p>

<h1 align="center">Ironweb</h1>

<p align="center">An offline day planner for Android that turns time blocks into XP, levels, streaks and daily quests.</p>

<p align="center">
  <a href="https://github.com/Karan1114Anand/IronWeb/releases/latest"><img src="https://img.shields.io/github/v/release/Karan1114Anand/IronWeb?color=3F6FB5" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/license-MIT-2E9A8C" alt="MIT license">
  <img src="https://img.shields.io/badge/platform-Android-B7793B" alt="Android">
  <img src="https://img.shields.io/badge/min%20Android-8.0%20(API%2026)-7E5BA8" alt="Min Android 8.0">
</p>

<p align="center">
  <a href="https://github.com/Karan1114Anand/IronWeb/releases/latest"><b>Download the APK</b></a>
</p>

## What it is

Ironweb is a planner built around time blocks. You lay out your day, tick blocks off as you finish them, and the app scores the day. Finished days feed a level, a streak and a short list of quests. There is no account and no sync. Your data stays on the phone.

## Screens

![Ironweb screens](docs/screenshots/ui-mockup.png)

These images are UI mockups drawn from the app's palette and screen text, not captures from a device.

## Features

- Day timeline with drag to move, overlap handling and recurring blocks
- Week and month views
- XP per day (100 XP split across the day's blocks, weighted by category), a weekly bonus, and levels from Initiate to Ironweaver
- Streaks that are not broken by a day that has not finished yet
- Up to three generated quests per day and four badges
- Links on blocks, including an embedded YouTube player that remembers where you stopped
- Block reminders, a daily summary and a streak-at-risk notice
- Home screen widgets: Today (next block, time left, quest progress) and Streak
- JSON backup export and import with validation

## Download and install

1. Open the [latest release](https://github.com/Karan1114Anand/IronWeb/releases/latest) and download `IronWeb-v1.0.1.apk`.
2. Check the file. In a terminal: `sha256sum IronWeb-v1.0.1.apk`. The hash must match the one in the release notes.
3. On the phone, allow installs from your browser or file manager (Settings, Apps, Special access, Install unknown apps).
4. Open the APK and tap Install. Android 8.0 or newer is required.

## How to use

1. Tap Add block on the Today screen, pick a title, category, start and end time, and optionally a repeat rule, a reminder lead time and a link.
2. As the day goes, mark blocks done from the timeline, the notification or the Today widget.
3. Check Progress for your level, best streak and badges.
4. Use Settings to change category weights, the week start, reminder timing and to export a backup.

Notifications need the permission on Android 13 and newer. The app works without it.

## Build from source

You need JDK 17 and the Android SDK (platform 37, build-tools 37.0.0). `env.sh` shows how the author keeps a project-local toolchain in `.toolchain/`.

```bash
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # debug APK
./gradlew assembleRelease     # release APK, signed if keystore.properties exists
```

For a signed release, copy `keystore.properties.example` to `keystore.properties` and fill in your own keystore. The file and `*.jks` are git-ignored.

## Tech stack

Kotlin, Jetpack Compose with Material 3, Room, DataStore, WorkManager, Glance widgets, kotlinx.serialization, android-youtube-player.

## Project structure

```
app/src/main/java/app/ironweb/
  domain/    pure rules: XP, levels, streaks, quests, badges, recurrence, overlap
  data/      Room entities and DAOs, Repository, settings, backup
  ui/        Compose screens: home, day, week, month, editor, links, progress, settings
  work/      reminders, receivers, workers
  widget/    Today and Streak widgets
```

All writes go through `Repository`, which refreshes reminders and widgets afterwards. Past days are stored as frozen records and today is computed live.

## Scoring rules

- A day is worth 100 XP, shared between its scheduled blocks and scaled by each category's multiplier.
- Advancing from level L costs `round(100 * L^1.5)` XP.
- The weekly bonus is up to 70 XP (configurable) times the week's average completion.
- Completing every quest of a day adds 50 XP.

## Security notes

- No accounts, no analytics, no backend. Cloud backup is off and cleartext traffic is disabled.
- Reminders use inexact alarms, so no exact-alarm permission is requested.
- Web links open in your browser. The only WebView is inside the YouTube player library.
- Releases are signed with a private key kept off the repository. See [SECURITY.md](SECURITY.md) to report a problem.

## License

MIT. See [LICENSE](LICENSE).
