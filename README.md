# Video Splitter

**Split and merge big videos on your Android phone, without losing quality.** MKV, MP4, AVI, WebM, MOV and TS. No ads, no
account, and your videos never leave the phone.

<p align="center">
<img src="docs/screenshots/demo.gif" width="300" alt="Smooth seeking: pick videos, watch the progress, and get the new video">
</p>

## Install

1. On your phone, open the [latest release](https://github.com/worlon-code/splitandmerge/releases/latest) and tap
   **app-release.apk**.
2. Open the downloaded file. If Android asks, allow your browser to install apps.
3. Tap **Install**, then open **Video Splitter** and choose the folder to save in.

It needs Android 8.0 or later and a 64-bit (arm64) phone or tablet, which most are. The app tells you
when there is a new version.

## Features
- **Split**: cut a video into a number of parts, or into parts under a size limit. Nothing is encoded again. Pick several videos to split them one after the other, and leave out the audio or subtitles you don't need.
- **Exact byte copy**: cut a file at a size you type, and merge it back byte for byte.
- **Merge**: join the parts of one video again.
- **Smooth seeking**: a copy with a jump point every second, for videos that are slow to jump in. Only the picture is encoded again, on your phone's video chip where it can. A small window keeps it fast while you use another app.
- **Default tracks**: choose which audio and subtitles start by themselves in MKV files.
- **Rename**: clean up file names with rules that you can try out first.
- **Jobs**: everything that runs, waits or is done. Resume a split that stopped, and cancel or delete several jobs at once.
- **Two designs**: Classic and Blocks, in light and in dark, with eight ready colours or your own. The app icon follows them.
- **Phones and tablets**: a layout of its own on a tablet.
- **Private**: works offline, sends no usage data, and reaches files only through Android's file picker.
- **Updates**: the app looks for new versions and checks the file before it installs it.

## Screenshots

The names in the pictures are made up.

| Home | Split | Progress |
| --- | --- | --- |
| ![Home](docs/screenshots/home.png) | ![Split](docs/screenshots/split.png) | ![Progress](docs/screenshots/progress.png) |

| Merge | Smooth seeking | Default tracks |
| --- | --- | --- |
| ![Merge](docs/screenshots/merge.png) | ![Smooth seeking](docs/screenshots/smooth.png) | ![Default tracks](docs/screenshots/default_tracks.png) |

| Rename | Cleanup rules | Several jobs at once |
| --- | --- | --- |
| ![Rename](docs/screenshots/rename.png) | ![Cleanup rules](docs/screenshots/cleanup_rules.png) | ![Selecting jobs](docs/screenshots/jobs_select.png) |

### Designs and colours

| Blocks | Blue, in dark | Blocks progress, in dark |
| --- | --- | --- |
| ![Blocks](docs/screenshots/home_blocks.png) | ![Blue in dark](docs/screenshots/home_blue_dark.png) | ![Blocks progress](docs/screenshots/progress_dark.png) |

| First start | Settings |
| --- | --- |
| ![First start](docs/screenshots/tour.png) | ![Settings](docs/screenshots/settings.png) |

### Tablet

![Jobs on a tablet](docs/screenshots/tablet.png)

![Split on a tablet](docs/screenshots/tablet_split.png)

The [usage guide](docs/USAGE.md) shows how each part works.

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

### Installing a debug build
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
