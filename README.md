<div align="center">

<img src="docs/logo/android-playstore-512x512.png" alt="KDownloader app icon" width="112" height="112">

# KDownloader

**A private, on-device media downloader for Android, powered by yt-dlp and FFmpeg.**

[![Build](https://github.com/aliomar139/KDownloader/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/aliomar139/KDownloader/actions/workflows/android.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/about/versions/nougat)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square)](LICENSE)

[![Download the latest APK](https://img.shields.io/badge/Download-latest_APK-E11D2E?style=for-the-badge&logo=android&logoColor=white)](https://github.com/aliomar139/KDownloader/releases/latest)

[Install](#install) · [How it works](#how-it-works) · [Build](#build) · [Privacy](#privacy-and-responsible-use)

<img src="docs/demo.gif" alt="Demo: a YouTube link is pasted, 720p is chosen, the download finishes and the saved film plays" width="720">

<img src="docs/screenshots/downloading.png" alt="Home screen with 1080p, 720p and 480p choices for the film Tears of Steel, and an audio download at 19%" width="24%">
<img src="docs/screenshots/history.png" alt="History tab listing saved films with their thumbnail, status and format" width="24%">
<img src="docs/screenshots/settings.png" alt="Downloads and quality settings: default video quality, audio format and parallel downloads" width="24%">
<img src="docs/screenshots/light.png" alt="The home screen in the light theme" width="24%">

</div>

## About

Paste a link, or share one from another app, and KDownloader shows which video qualities and audio it
can save. Reading the link, downloading and converting all happen on the phone. There is no account,
no tracking and no server of ours in between.

It is made for YouTube, TikTok, Instagram and Facebook links. Many other sites that yt-dlp supports
also work, but they are not tested regularly.

- Video in the qualities the site offers, or audio as MP3, M4A, Opus or the original file
- Several downloads at once, with progress and a cancel button in the app and in the notification
- A searchable History, where you can open, share or delete what you saved
- Wi-Fi only downloads, and an HTTP or SOCKS proxy
- Light and dark themes, high contrast and reduced animations

## Install

1. On your phone, open the [latest release](https://github.com/aliomar139/KDownloader/releases/latest)
   and download the `arm64-v8a` APK. It fits almost every phone; older 32-bit ones need `armeabi-v7a`.
2. Open the file and allow the install when Android asks.

It needs Android 7.0 or newer. Some countries have extra steps for apps from developers who are not
[verified with Google](https://developer.android.com/developer-verification). You can also
[build it yourself](#build).

## Use the app

1. Paste a link, or choose **Share > KDownloader** in another app.
2. Tap **Get formats** and pick a quality or **Audio**.
3. Find the file in **History**, or in `Download/KDownloader` on the phone.

## Good to know

- Sites change often, and a link can stop working until yt-dlp catches up. The app looks for a newer
  yt-dlp by itself and installs it from the project's GitHub releases.
- Private, age-restricted or login-only posts do not work, because the app has no sign-in.
- TikTok, Instagram and Facebook links offer one video quality instead of a list.

## How it works

<img src="docs/architecture.svg" alt="Diagram: the Home screen asks the yt-dlp engine for formats and starts a download in one queue, which reports progress, saves the finished file and records its status for the History screen" width="100%">

The parts that took the most thought:

- **Choosing formats.** Sites describe their files in very different ways: some leave out the codec,
  and wide or vertical films do not have the usual heights. [FormatSelector](app/src/main/java/com/kira/kdownloader/engine/FormatSelector.java)
  turns all of that into a short list a person can choose from.
- **Downloads that survive.** One [queue](app/src/main/java/com/kira/kdownloader/service/DownloadQueue.java)
  in a foreground service runs every download. If Android stops the app halfway, the next start marks
  those downloads as failed and removes the leftovers.
- **Files that stay readable.** Android lets an app read only its own entries in the Downloads
  collection, and forgets who owns them when the app is removed. [MediaUris](app/src/main/java/com/kira/kdownloader/media/MediaUris.java)
  finds the same files through the audio and video collections instead.
- **Updating the engine safely.** The build stops if the bundled yt-dlp file does not match its
  checksum, and the app never swaps the engine while a download is using it.

## Technology

| Area | Implementation |
| --- | --- |
| Language | Java 17 |
| UI | Android Views, Material 3, AppCompat, Fragments |
| Media engine | yt-dlp through `youtubedl-android` 0.18.1 |
| Processing | Bundled FFmpeg |
| Persistence | Room 2.8.5 |
| Images | Glide 5.0.10 |
| Minimum Android | API 24 (Android 7.0) |
| Target Android | API 36 (Android 16) |

Supported native ABIs: `armeabi-v7a`, `arm64-v8a`, and `x86_64`.

## Project layout

```text
app/src/main/java/com/kira/kdownloader/
├── data/       Room database, DAO, and history entities
├── engine/     yt-dlp setup, extraction, and format selection
├── media/      Saved files: MediaStore, folder scan, MIME types, and thumbnails
├── service/    Foreground download execution and progress events
├── settings/   Preferences, secure storage, and settings UI
├── ui/         Home, History, adapters, and reusable views
└── util/       Executors, observable state, text formats, and URL extraction
```

The app was first written in Kotlin and Compose. [The migration notes](docs/kotlin-to-java-migration.md) describe how it was moved to Java step by step.

## Build

You need JDK 17 and the Android SDK. [Android Studio](https://developer.android.com/studio) brings
both: open the project in it and press **Run**.

On the command line, set `ANDROID_HOME` to your SDK folder first. Gradle downloads the missing SDK
parts if you have accepted the SDK licenses.

```bash
# macOS and Linux
./gradlew testDebugUnitTest assembleDebug
```

```powershell
# Windows
.\gradlew.bat testDebugUnitTest assembleDebug
```

The APK is then at `app/build/outputs/apk/debug/app-debug.apk`. To put it on a connected phone with
USB debugging turned on, run the `installDebug` task the same way. No signing key is needed.

For a release, copy `keystore.properties.example` to `keystore.properties`, fill in your own key and run
`assembleRelease -PsplitApks`. That makes one smaller APK for each processor type.

## Permissions

| Permission | Purpose |
| --- | --- |
| `INTERNET` | Fetch metadata and download media |
| `POST_NOTIFICATIONS` | Show download progress on Android 13+ |
| `FOREGROUND_SERVICE` | Keep downloads active when the app is backgrounded |
| `FOREGROUND_SERVICE_DATA_SYNC` | Declare download work on recent Android versions |
| `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO` | Access completed media on Android 13+ |
| `ACCESS_NETWORK_STATE` | Keep downloads on Wi-Fi when that setting is on |
| Legacy storage permissions | Support Android versions before scoped storage |

## Privacy and responsible use

Your phone talks to the sites directly, so they see your address as they would in a browser. The
only other connection is to GitHub, to look for yt-dlp updates. History and settings stay on the phone.

Only download what you own or are allowed to save, and follow the site's terms and the law where you
live. The app does not get around paywalls or logins.

## Contributing

Bug reports and focused pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) before
submitting a change. Please report security problems [in private](SECURITY.md). What changed is in the
[changelog](CHANGELOG.md).

## Acknowledgements

- [yt-dlp](https://github.com/yt-dlp/yt-dlp)
- [youtubedl-android](https://github.com/JunkFood02/youtubedl-android)
- [FFmpeg](https://ffmpeg.org)
- The films in the screenshots and the demo are open movies by the [Blender Foundation](https://studio.blender.org/films/),
  shared under Creative Commons Attribution.

## License

Copyright (C) 2026 Ali Omar.

KDownloader is free software under the [GNU General Public License v3.0](LICENSE). It bundles
[youtubedl-android](https://github.com/JunkFood02/youtubedl-android) (GPL-3.0) and an FFmpeg build
with GPL components, so anyone who distributes the app must also offer its source code under the
same license. Inter is included under the [SIL Open Font License](app/src/main/assets/fonts/OFL.txt).
