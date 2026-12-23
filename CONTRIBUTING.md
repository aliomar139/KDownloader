# Contributing to KDownloader

Thanks for helping improve KDownloader.

## Before opening an issue

- Confirm the problem still occurs on the latest `main` branch.
- For extractor failures, include the source website, a public example URL when safe to share, the
  Android version, and the complete error shown by KDownloader.
- Remove cookies, tokens, private URLs, usernames, and other personal information from logs.
- Check whether the same URL currently works with upstream
  [yt-dlp](https://github.com/yt-dlp/yt-dlp).

## Development setup

KDownloader requires JDK 17 and Android SDK 37. Open the repository in Android Studio or configure
`local.properties`, then use the Gradle wrapper.

Before submitting a pull request, run:

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew verifyBundledYtDlp
```

Use `gradlew.bat` on Windows.

## Where things are

Code lives in `app/src/main/java/com/kira/kdownloader/`; the README lists what each package holds.
A download passes through them in this order:

1. `ui/HomeFragment` takes the link, and `ui/HomeViewModel` asks `engine/DownloaderRepository` for
   the available formats. `engine/FormatSelector` turns them into the choices on screen.
2. `service/DownloadService` queues the choice, runs yt-dlp through `engine/`, and reports progress
   through `service/DownloadEvents`, which the screens observe.
3. `media/MediaStoreWriter` publishes the finished file, and `data/` records it for the History tab.

| When you change | Also check |
| --- | --- |
| A table column in `data/` | Raise the version in `AppDatabase`, add a migration, and run `DownloadDaoTest` |
| A setting | Its key in `SettingsKeys`, reading and writing in `SettingsRepository`, its row in `SettingsFragment`. A renamed or removed key needs a step in `SettingsMigration` |
| Which file types are supported | Both `MediaExtensions` and `MediaMimeTypes` |
| The bundled yt-dlp file | Its version and checksum in `app/build.gradle` |
| Colors | Both `values/colors.xml` and `values-night/colors.xml` |

Unit tests are in `app/src/test` and need no device. Tests in `app/src/androidTest` need one; run them
with `./gradlew connectedDebugAndroidTest`. That command uninstalls the app from the device
afterwards, including its history and settings.

## Pull requests

- Create a focused branch from `main`.
- Keep changes scoped to one problem.
- Add or update tests for behavior changes where practical.
- Explain user-visible changes and any compatibility tradeoffs.
- Do not commit build output, IDE state, local SDK paths, cookies, credentials, or downloaded media.
- Keep `main` protected; changes should be merged through a pull request.

## Coding conventions

- Application source is Java 17 and Android Views; do not reintroduce Kotlin or Compose without an
  explicit project-level decision.
- Reuse the existing Material theme tokens and 4/8dp spacing rhythm.
- Preserve 48dp Android touch targets and content descriptions for icon-only controls.
- Keep network and media processing off the main thread.
- Prefer explicit error messages over silent fallbacks.

## Legal

By contributing, you agree that your contribution may be distributed under the repository's
GPL-3.0 license. Do not submit code or media you do not have permission to redistribute.
