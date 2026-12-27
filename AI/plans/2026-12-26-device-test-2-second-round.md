# Second Samsung lab session over Remote Debug: commands for the PC

> The rounds described here were done on 26 Dec 2026 with older test apps. To repeat one, take the newest test app, named in `2026-12-26-handover.md`, section 6.

For a Claude Code session on the user's Windows PC. Everything in the first list (`2026-12-26-device-test-1-first-round.md`) about connecting, Git Bash, reading the screen and what is the user's to do still holds. The app is a new one: branch `feature/smooth-seeking` at `e4a54f5`.

This is one round for everything that still needs a real device.

**Phone:** a Galaxy S25 or S26, 1 hour. Parts 1 to 7 take about 45 minutes if the app is on the PC before the lab starts. If time gets short, parts 1 to 4 matter most.
**Tablet:** a Galaxy Tab, 30 minutes, for part 8.

## On the user's own device instead of a lab phone

- About 8 GB must be free: `adb shell df -h /sdcard`. The app needs a 64-bit ARM device (`adb shell getprop ro.product.cpu.abi` says `arm64-v8a`) with Android 8 or newer.
- Work only in the folder "Splitter test", with videos that the test app makes. Set Default Tracks changes a file in place, so never use it on one of the user's own videos.
- Part 6 can lock the screen. Unlocking is the user's to do; no PIN is typed for them.
- At the end remove only `com.splitandmerge.mkvslice.debug` and the folder "Splitter test". A normal copy of the app stays untouched.
- Write down the model and the Android version, since the video chip decides the smooth seeking result.

## Before the lab phone is started (costs no lab time)

- The app: **test-app-branch** under Artifacts on https://github.com/worlon-code/splitandmerge/actions/runs/51928683277 (the user downloads it, signed in to GitHub), unzipped.
- `adb version` works.

## 1. 4K smooth seeking (#107), about 10 minutes

    adb install -r <the .apk>
    adb logcat -c
    adb shell am start -n com.splitandmerge.mkvslice.debug/com.splitandmerge.mkvslice.smooth.SmoothTrialActivity --ez small false
    adb logcat -d -v brief -s SMOOTH:I

Good: every result says `longest gap` of about 1 second, the 3840x2160 ones too. Keep the whole `smooth-trial.txt`. The source line now shows the rate in the file and the measured one.

## 2. Split right after the trial (#104), about 8 minutes

**Don't stop or restart the app** between part 1 and this one, that is the point. Tap **Make a test video**, go back, open the app from its normal icon, and split the video into 4 parts.

Good: 4 parts of about 330 MB each (`ls -l`). Then merge them: 4:00 long.

## 3. Resume button and number of parts (#105, #106), about 6 minutes

Split with a limit of 0.1 GB. The screen says "about" before the number of parts. While it runs: `adb shell am force-stop com.splitandmerge.mkvslice.debug`, open the app, tap the job.

Good: the whole panel is open and the middle of **Resume** is above the phone's own bar (on 1080 x 2340: above y = 2214). Tap it without dragging anything. Only the missing parts are made.

## 4. Set Default Tracks on a part (#20), about 4 minutes

On one split part, never the first video, make English the default sound.

Good: it says that the file was changed, its size is the same to the byte (`ls -l` before and after), and it still opens and plays.

## 5. The new features (#46, #47), about 8 minutes

- **Choose tracks:** split the test video into 2 parts and leave one sound track out. Good: the parts have one sound track, the original still has two.
- **Several videos:** make a copy of a small part in the same folder (`adb shell cp`), pick both, split both into 2. Good: two jobs run one after the other and both finish.

## 6. In the background, about 3 minutes

Start a split, turn the screen off (`adb shell input keyevent 26`), wait a minute, turn it on again. Good: the job went on, and its notification is there.

## 7. For the user: watch and listen, about 5 minutes

- Play the merged video around 1:00, 2:00 and 3:00. The beep comes every second, so a gap can be heard.
- Play the part from part 4. English must start by itself.
- Drag the seek bar in a re-encoded video and in its original, and compare.

## 8. Tablet, on its own booking, about 20 minutes

Install the same app and make the test video. With the tablet on its side and then upright, open the library, the split settings, Rename and the cleanup patterns. Every button must be reachable. Then split the video into 4 parts and open the details of that job. Take a picture of each screen.

## Before the time ends

    adb shell am force-stop com.splitandmerge.mkvslice.debug
    adb pull /sdcard/Android/data/com.splitandmerge.mkvslice.debug/files/smooth-trial.txt
    adb logcat -d -b crash

Then uninstall the app and remove the folder `Splitter test`, as in the first list. Send back the whole `smooth-trial.txt` and one line for each part: what was seen, never "passed" for something that wasn't run.
