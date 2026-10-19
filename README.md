# Brainwave

Notes, ideas and tasks in one native Android app: Kotlin, Jetpack Compose and Material 3,
in the monochrome look of Easy Total. Brainwave replaces JustNotes (Expo/React Native).

## Features

- **Notes**: full-screen editor with autosave, light Markdown (headings, lists, **bold**, _italic_)
  and tappable `- [ ]` checklists, pinning, sorting, sharing, duplicating.
- **Ideas**: an idea with a timeline of thoughts, added from a chat-style field; convert an idea into a note.
- **Tasks**: grouped into overdue, today, tomorrow, upcoming and no date; optional due date and time,
  daily/weekly/monthly repeat (the 31st stays the 31st), swipe to complete or delete, completed section.
- **Reminders**: on the due day at the due time or a default, optionally the day before, optional
  follow-ups every few hours; "Done" and "In 1 hour" right in the notification. Rescheduled after
  reboots, time zone changes and when notifications are allowed later.
- **Undo** for every delete and completion; deleted items stay in the **trash** for 30 days.
- **Search** across notes, ideas (including thoughts) and tasks.
- **Android integration**: share text from any app into Brainwave, launcher shortcuts, a home screen
  widget for today's tasks.
- **Backup**: export and import everything as JSON; imports JustNotes data.
- German and English, switchable per app; light, dark or system theme.

## Moving over from JustNotes

1. In JustNotes, open Settings and tap **Export data**, then share the text to Brainwave
   (or copy it and use Settings → **Paste JustNotes data** in Brainwave).
2. Brainwave shows what it found and merges it in. Recurring tasks, completed tasks and ideas with
   their thoughts come along; reminders are planned again by Brainwave.

## Build

Requires JDK 17+ and the Android SDK (compileSdk 37).

```bash
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug, installs as com.jakld.brainwave.dev
./gradlew :app:testDebugUnitTest      # unit and Robolectric tests
./gradlew :app:assembleRelease        # signed when keystore.properties exists
```

Release signing reads `keystore.properties` (gitignored): `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
CI builds and publishes a release for every `v*` tag (see `.github/workflows/build.yml`).

## Structure

```
app/src/main/java/com/jakld/brainwave/
  AppGraph.kt            manual dependency graph (as in Easy Total)
  data/db                Room entities, DAOs, database
  data/repo              notes, ideas, tasks, trash repositories
  data/settings          DataStore settings
  data/backup            JSON backup and JustNotes import
  domain                 recurrence, reminder planning, task grouping, Markdown
  reminders              AlarmManager scheduling, notifications, receivers
  widget                 Glance home screen widget
  share                  share target
  ui/theme, ui/components  design system
  ui/screens             notes, ideas, tasks, search, trash, settings
```
