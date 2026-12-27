# Speed test for Smooth seeking

A small app of its own (`com.splitandmerge.speedtest`). It is not part of Video Splitter and never goes into a release.
It times today's way of re-encoding against ways that keep the picture on the phone's video chip, first with the app
in front, then behind Android's Settings. It uses its own made-up clips and opens no other files.

- `make_clips.sh` makes the clips. The workflow `speed-test.yml` runs it and builds the app.
- Start: `adb shell am start -n com.splitandmerge.speedtest/.MainActivity --ez go true`
- Results: `adb shell cat /sdcard/Android/data/com.splitandmerge.speedtest/files/results.txt`, or logcat tag `SPEEDTEST`.
- `--ei seconds 3` shortens every clip, `--es only 1080p` picks one, for a quick try.
- `--ei long 1800` is another test: first which speed to ask the chip for, then 30 minutes of 1080p AV1 behind Settings,
  today's way and the fastest way, with a line about speed, heat and battery every minute. It needs 3 GB of free space.
