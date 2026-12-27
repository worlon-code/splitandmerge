# Samsung lab over Remote Debug: commands for the PC

> The rounds described here were done on 26 Dec 2026 with older test apps. To repeat one, take the newest test app, named in `2026-12-26-handover.md`, section 6.

For a Claude Code session on the user's Windows PC. The commands are written from the source of the test app (branch `feature/smooth-seeking`, app built from `67e062f`). The app and the small trial have run on GitHub's emulators, but not yet on a Samsung phone. Tell the user when adb works, so that they start the lab phone only then.

## Before the lab phone is started (costs no lab time)

- `adb version` must work. If adb is missing, ask the user before installing anything.
- The app: **test-app-branch** under Artifacts on https://github.com/worlon-code/splitandmerge/actions/runs/51912067824 (the user downloads it, signed in to GitHub), unzipped. It works on arm64 phones.
- Theirs to do: sign in to the lab, start the phone, download and run the Remote Debug Bridge program, press **Connect** in the lab page, press **Allow** on the phone.
- Don't book, extend or end a lab session. That uses their credits.

In Git Bash, put `export MSYS_NO_PATHCONV=1` first, or `/sdcard` is turned into a Windows path. If `adb devices` shows more than one device, use `adb -s <the lab one>` everywhere, so nothing is installed on another phone.

## 1. Connect and install

    adb devices -l
    adb shell "getprop ro.product.model; getprop ro.build.version.release; df -h /sdcard"
    adb install -r <the .apk>

If the lab page shows a port, first `adb connect localhost:<port>`.

## 2. Smooth seeking trial, first because it matters most

    adb logcat -c
    adb shell am start -n com.splitandmerge.mkvslice.debug/com.splitandmerge.mkvslice.smooth.SmoothTrialActivity --ez small true
    adb logcat -d -v brief -s SMOOTH:I

The small run took about 1 minute on an emulator. When it says `FINISHED`, stop the app and do the real one (1080p for 60 seconds, then 4K for 20 seconds, each in several ways):

    adb shell am force-stop com.splitandmerge.mkvslice.debug
    adb shell am start -n com.splitandmerge.mkvslice.debug/com.splitandmerge.mkvslice.smooth.SmoothTrialActivity --ez small false

Read the log every 20 seconds or so until `FINISHED` or `STOPPED`. Keep the phone's screen on and the app in front. Save the whole report:

    adb pull /sdcard/Android/data/com.splitandmerge.mkvslice.debug/files/smooth-trial.txt

What to look for: `hardware` encoders for H264 and HEVC, the speed ("x real time"), `longest gap` near 1 second, `packets all kept`, the likeness, the jump times against the source's, and the heat level. A way that says FAILED is a result too: keep its whole line. "HEVC x1.0, phone decoder" fails on the emulator.

## 3. Test video, split and merge

Tap **Make a test video** in the same screen (about 1 GB; the log says `Test video: ... MB, in Download/Splitter test`). Then start the main app:

    adb shell am start -n com.splitandmerge.mkvslice.debug/com.splitandmerge.mkvslice.MainActivity

To press things, read the screen with `adb shell uiautomator dump /sdcard/w.xml` and `adb shell cat /sdcard/w.xml`, and tap the middle of a button's bounds with `adb shell input tap x y`. For pictures: `adb exec-out screencap -p > name.png` in Git Bash or cmd (PowerShell 5 damages the file).

1. Folder: pick Download/"Splitter test", because Android doesn't allow Download itself.
2. Split into 4 parts. Split again with a limit of 300 MB: no part may be larger.
3. Merge the 4 parts.
4. Byte-exact split and merge. The result must be identical: `adb shell "sha256sum '/sdcard/Download/Splitter test/'*.mkv"`.
5. On one split part, never the first video, make English the default sound. The file must still open.
6. Resume: start a split, `adb shell am force-stop com.splitandmerge.mkvslice.debug` while it runs, open the app, open the job, press **Resume**. Only the missing parts may be made (compare `ls -l` times).

If `ffprobe` is on the PC, pull small parts and check the tracks. Don't pull the 1 GB files, because the link to the lab is slow.

After each step look for a crash: `adb logcat -d -b crash`.

## 4. Left for the user

Whether a join can be heard, and whether playback looks smooth to the eye.

## 5. Before the time ends

Pull the report and `adb logcat -d > lab-logcat.txt`, then:

    adb uninstall com.splitandmerge.mkvslice.debug
    adb shell "rm -r '/sdcard/Download/Splitter test'"

## What to send back

The device and Android version, the whole `smooth-trial.txt`, one line for each step in part 3 (what was seen, never "passed" for something that wasn't run), crashes, and the names of the pictures.
