# Changelog

All notable changes to KDownloader are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.0.0] - 2026-12-23

The first release.

### Added

- Paste or share a link, pick a video quality or audio only, and save the file to
  `Download/KDownloader`.
- Download progress in the app and in a notification, with a cancel button.
- A History tab with search, open, share and delete.
- Settings for default quality, audio format, parallel downloads, Wi-Fi only, proxy, theme, high
  contrast and reduced animations, with export and import.
- Plain explanations for the most common link errors.
- Unit tests, device tests and automatic checks for every pull request.

### Changed

- The app was moved from Kotlin and Compose to Java and Android Views.
- The license is now GPL-3.0 instead of MIT, because the bundled youtubedl-android and FFmpeg builds
  are GPL.
- Targets Android 16. The minimum is still Android 7.0.
- All downloads run from one queue, so the parallel limit holds and downloads keep running until the
  last one ends.
- Settings that never had an effect are gone.

### Fixed

- Widescreen, vertical and unusual video sizes were offered as audio only.
- Videos from sites that do not name the codec were offered as audio only.
- Saved files could not be opened after the app was reinstalled.
- Downloads that were interrupted stayed unfinished in History. They are now marked as failed and
  their leftovers are removed.
- Files that no longer exist could come back into History as completed downloads.
- A finished download could fail with a database error when a deleted file had the same name.
- The progress of high-quality videos jumped back when the sound started to download.
- `./gradlew` could not be run on macOS and Linux after a fresh clone.

### Security

- The proxy password is encrypted with a key from the Android Keystore and is left out of exports.
- Importing settings never sends saved proxy credentials to another server.
- Online thumbnails are not loaded while a proxy is on, because they would reveal the real address.

[1.0.0]: https://github.com/aliomar139/KDownloader/releases/tag/v1.0.0
