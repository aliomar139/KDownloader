<div align="center">

<img src="docs/logo/android-playstore-512x512.png" alt="KDownloader app icon" width="112" height="112">

# KDownloader

**A private, on-device media downloader for Android, powered by yt-dlp and FFmpeg.**

[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/about/versions/nougat)
[![Java](https://img.shields.io/badge/Java-17-E76F00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/17/)
[![yt-dlp](https://img.shields.io/badge/engine-yt--dlp-FF0000?style=flat-square)](https://github.com/yt-dlp/yt-dlp)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square)](LICENSE)

<img src="app/src/main/res/drawable-nodpi/kdownloader_banner.png" alt="KDownloader — save it, keep it" width="420">

</div>

## About

KDownloader turns a shared or pasted media link into a downloadable video or audio file. Extraction,
format selection, conversion, and storage happen on the Android device; the app has no KDownloader
account system, telemetry service, or media-processing backend.

The current integration targets are:

- YouTube
- TikTok
- Instagram
- Facebook

Website behavior changes frequently, so extraction depends on the bundled yt-dlp version and on the
source being publicly accessible.

## Use the app

1. Paste a link or share one from another Android app.
2. Tap **Get formats**, then choose a video quality or **Audio**.
3. Follow the download in the app or from its notification. Open and share finished files from History, or find them under `Download/KDownloader`.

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

## Build and run on Android

Install Android Studio with SDK 37 and a JDK that supports Java 17. Open the repository in Android Studio so it can create `local.properties` for your SDK. For command-line builds, set `ANDROID_HOME` to the SDK directory or add `sdk.dir=/absolute/path/to/Android/sdk` to `local.properties`.

Run these commands from the repository root in PowerShell. On macOS or Linux, substitute `./gradlew` for `.\gradlew.bat`.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

Gradle verifies the bundled yt-dlp checksum before building. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. Start an emulator or connect a device with USB debugging, then run:

```powershell
.\gradlew.bat installDebug
```

For a signed APK or app bundle, use **Build > Generate Signed Bundle / APK** in Android Studio with your own signing key.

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

KDownloader processes URLs and media on the device. It does not provide a hosted proxy, bypass
access controls, or grant rights to download third-party content. Only download content you own or
have permission to save, and follow the source website's terms and applicable law.

## Contributing

Bug reports and focused pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) before
submitting a change.

## Acknowledgements

- [yt-dlp](https://github.com/yt-dlp/yt-dlp)
- [youtubedl-android](https://github.com/JunkFood02/youtubedl-android)
- [FFmpeg](https://ffmpeg.org)

## License

Copyright (C) 2026 Ali Omar.

KDownloader is free software under the [GNU General Public License v3.0](LICENSE). It bundles
[youtubedl-android](https://github.com/JunkFood02/youtubedl-android) (GPL-3.0) and an FFmpeg build
with GPL components, so anyone who distributes the app must also offer its source code under the
same license. Inter is included under the [SIL Open Font License](app/src/main/assets/fonts/OFL.txt).
