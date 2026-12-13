# Brainwave

Notes, ideas and tasks in one Android app. No account, no ads, no tracking, and no internet permission.

[**Download the latest APK**](https://github.com/jakld/brainwave/releases/latest) · Android 8.0 or newer · English and German

<p>
  <img src="docs/screenshots/notes.png" width="24%" alt="Notes list with a pinned note, text previews and checklist progress">
  <img src="docs/screenshots/note.png" width="24%" alt="A note with headings, a checklist and formatted text">
  <img src="docs/screenshots/idea.png" width="24%" alt="An idea with open, done and discarded thoughts">
  <img src="docs/screenshots/tasks-dark.png" width="24%" alt="Tasks grouped by due date in the dark theme">
</p>

## Features

- **Notes**: a full-screen editor that saves as you type, with headings, lists, bold and italic in light
  Markdown, and checklists you can tick off.
- **Ideas**: collect thoughts on an idea over time. Mark them as done or discarded, turn the idea into a note,
  or copy it all as Markdown.
- **Tasks**: grouped by overdue, today, tomorrow and later, with optional due time and daily, weekly or
  monthly repeat.
- **Reminders**: on the due day, optionally the day before and again every few hours. Complete or snooze a task
  right from the notification.
- **Search** across everything, including thoughts and task details.
- **Undo** for deleting and completing. Deleted notes, ideas and tasks stay in the trash for 30 days.
- **Widget** with today's and overdue tasks, **launcher shortcuts**, and a **share target** for text from other apps.
- **Backup** to a JSON file, and back.
- Light and dark theme.

## Install

Download `Brainwave-<version>-release.apk` from the [latest release](https://github.com/jakld/brainwave/releases/latest)
and open it on your phone. Android asks once for permission to install apps from your browser. Later versions
install over the old one and keep your data.

The `-debug.apk` is a development build that installs as a separate app. You don't need it.

To check that an APK is genuine, compare its signing certificate with `apksigner verify --print-certs`:

```
SHA-256: 39a0d886dacf46f62bf11921a3c624592dff8c70544be252c45858d92bd31ded
```

## Privacy

Brainwave stores everything in a local database and doesn't request the internet permission, so it can't send
your data anywhere itself. Data leaves the app in two ways:

- **Android's own backup.** If backup is turned on in your system settings, Android includes Brainwave's
  database and settings in your device backup, usually in your Google account.
- **What you share or export.** Backup files are plain, unencrypted JSON.

## Build

You need JDK 17 or newer (CI uses 21) and the Android SDK with platform 37.

```bash
./gradlew :app:assembleDebug                        # app/build/outputs/apk/debug
./gradlew :app:testDebugUnitTest :app:lintDebug     # what CI runs
```

The debug build installs as `com.jakld.brainwave.dev`, next to the release version.

For a signed release build, create `keystore.properties` in the project root (it is gitignored) with
`storeFile`, `storePassword`, `keyAlias` and `keyPassword`, then run `./gradlew :app:assembleRelease`.
Without that file the release APK is unsigned.

## Code

Kotlin, Jetpack Compose with Material 3, Room, DataStore, WorkManager and Glance. Dependencies are wired by hand
in `AppGraph.kt`.

| Package | Contents |
|---|---|
| `data` | Room database, repositories, settings, JSON backup |
| `domain` | Recurrence, reminder planning, task grouping, Markdown; plain Kotlin |
| `reminders` | Alarms, notifications and their actions |
| `ui` | Theme, components, navigation and screens |
| `widget`, `share` | Home screen widget and share target |

## Contributing

Bug reports and ideas are welcome as [issues](https://github.com/jakld/brainwave/issues). For anything larger than
a small fix, please open an issue before you start on a pull request. Two things to know:

- Every text exists in English (`values/strings.xml`) and German (`values-de/strings.xml`); a test checks that
  none is missing.
- A change to the database needs a new schema version and a migration, so that existing notes survive the update.

## License

[MIT](LICENSE). The icons come from Google's [Material Symbols](https://github.com/google/material-design-icons),
licensed under the [Apache License 2.0](licenses/Apache-2.0.txt) and converted to Android vector drawables.
