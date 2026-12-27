# Video Splitter (MKV Slice)

An Android application (applicationId `com.splitandmerge.mkvslice`) for lossless splitting and merging of large video files (MKV, MP4, AVI, WebM, MOV, TS) at keyframe boundaries.

## Features
- **Lossless Cut / Merge**: Links to LGPL FFmpeg, using stream-copy without re-encoding to preserve 4K/HDR quality.
- **Choose Tracks**: Leave out the audio and subtitle tracks you don't need when you split.
- **Split Several Videos**: Pick many videos at once. They are split one after the other with the same settings.
- **Smooth Seeking**: A section of its own that makes a copy with a jump point every second, for videos of any format that are slow to jump in. One video, several or a whole folder. Only the picture is encoded again, with the phone's own encoder.
- **Resume**: A split that was interrupted carries on from the last finished part.
- **Set Default Tracks**: Reconfigure default/forced stream flags inside Matroska headers in batch.
- **Batch Rename Videos (Title-Clean)**: Batch clean media filenames matching custom cleanup patterns.
- **Multi-Stream & Track Preservation**: Keeps all audio, subtitle (SRT, ASS, PGS, VobSub), chapters, and attachment (font) tracks.
- **Two Designs**: Classic or Blocks, on phones and tablets.
- **Your Colour**: Eight ready colours or one you mix yourself, in both designs, light and dark.
- **Smart Splitting**: Intelligent time-based planning with custom size limits or part quantities.
- **Foreground Service Processing**: Reliable processing using low-priority background execution to bypass OS restrictions.
- **Privacy & Security**: Operates completely offline with zero telemetry (no tracking), and handles all file operations securely through Storage Access Framework (SAF).
- **In-App Updater**: Automatically checks for updates and verifies SHA-256 signatures before updating.

## Screenshots & How to Use

A step-by-step [Usage Guide](docs/USAGE.md) is available. Here are visual previews of the key screens in the application:

| Home | Split | Progress |
| --- | --- | --- |
| ![Home](docs/screenshots/home.png) | ![Split](docs/screenshots/split.png) | ![Progress](docs/screenshots/progress.png) |

The second design, Blocks, can be picked in Settings. Colour, and light or dark, are choices of their own:

| Home | Split | Progress |
| --- | --- | --- |
| ![Home](docs/screenshots/home_blocks.png) | ![Split](docs/screenshots/split_blocks.png) | ![Progress](docs/screenshots/progress_blocks.png) |

## Development Setup

### Toolchain Requirements
- **JDK**: Version 17
- **Kotlin**: 2.0.x
- **Android Gradle Plugin (AGP)**: 8.x
- **Build Environment**: Windows + PowerShell + Physical device / emulator on ADB

### Building from Source
Run the following tasks to lint, test, and build:

```powershell
# Run Android Lint
.\gradlew.bat lint

# Run Unit Tests
.\gradlew.bat test

# Build Debug APK
.\gradlew.bat :app:assembleDebug
```

### Installation
Deploy the debug build to a connected ADB device:
```powershell
$adb = "D:\idm\platform-tools-latest-windows\platform-tools\adb.exe"
& $adb devices
& $adb install -r "app/build/outputs/apk/debug/app-debug.apk"
```

### Verification
Run the instrumented test suite using the helper script:
```powershell
.\run-tests.ps1
```

## License
Licensed under the Apache License, Version 2.0.
