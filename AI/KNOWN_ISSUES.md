# Known Issues

> Living document. Every "we know it's broken / not yet implemented" goes
> here, with severity and a planned fix release. The agent appends rows
> here at the moment of discovery — never silently ignores.
> Each new one also gets a [GitHub issue](https://github.com/worlon-code/splitandmerge/issues).

Severity legend:

| Tag | Meaning |
|---|---|
| `BLOCK` | Blocks v1 release. Must be fixed before tagging. |
| `MAJOR` | Functional gap visible to many users; ship with caveat in changelog. |
| `MINOR` | Edge case or polish item; backlog. |
| `KNOWN` | Documented v1 limitation; will not fix in v1. |

Status legend: `OPEN`, `IN-PROGRESS`, `FIXED-IN-vX.Y.Z`.

---

## Open at v0.0.1 scaffold time (2026-06-12)

| ID | Severity | Status | Title |
|---|---|---|---|
| K-001 | KNOWN | OPEN | A normal split can be resumed after the last finished part. Byte-exact splits and merges still start over after a failure or Cancel. |
| K-002 | KNOWN | OPEN | Cloud-backed inputs (e.g. Drive content URIs) are refused. Workaround: copy to local storage. v0.0.2 adds an "Import to app cache" path. |
| K-003 | KNOWN | OPEN | No two-pane treatment yet for S4, S7, S8, S15. Phone-style layout is rendered on tablets. v0.0.5+. |
| K-004 | KNOWN | OPEN | Single-keyframe / static-GOP files cannot split. Error sheet directs the user to "Open with another app". A re-encode fallback lands in v1.1+. |
| K-005 | MINOR | OPEN | Subtitles spanning a cut boundary appear at the start of the next part instead of the end of the previous one. Documented in app help text. |
| K-006 | MINOR | OPEN | Filename cleanup may strip a noise token that's actually part of the title (e.g. "True" in "True Lies"). User can edit the cleaned title in S5 before continuing. v0.0.4 adds a per-job "disable cleanup" toggle. (Mitigated in v0.0.9 — TRUE/REAL removed from default pattern set; user-added patterns can still hit this.) |
| K-007 | MAJOR | OPEN | Stitch design pack: `mergeorder_light/` not yet generated. Re-prompt scheduled. |
| K-008 | KNOWN | OPEN | Settings → Reliability → "Improve reliability on this device" only displays the OEM helper text on Xiaomi/OnePlus/Huawei/Realme; works on all OEMs. |
| K-009 | KNOWN | OPEN | The app ships arm64 libraries only, so on an x86_64 emulator FFmpeg runs through the emulator's arm translation: Android 11 images crash, Android 13 images refuse to install the app, and Android 14 images run each command twice. Tests that use FFmpeg or MockK need a build with `-PtestAbi=x86_64`, which adds the x86_64 libraries to a debug build and nothing else. The two emulator jobs in `android-test.yml` do that. |
| K-021 | MINOR | OPEN | Merged output ~571 KB smaller than sum of parts. 3-part input totals 1,029,345,683 bytes; merged output is 1,028,760,434 bytes (~571 KB delta). Likely cause: MKV container header dedup during concat. Applies to FFmpeg structural merge only; Transport byte-exact merge is byte-identical. Planned investigation in v0.0.11+. |
| K-022 | MINOR | OPEN | Use du instead of df for verification cache sampling. df samples partition-wide bytes, contaminated by background app I/O during Step 3-v2. Action: replace `df` with `du` via run-as in the verification protocol. Planned process improvement in v0.0.11+. |
| K-025 | KNOWN | OPEN | Byte-split parts (`part_NN_TT.mkv`) carry an `.mkv` extension but are NOT individually playable — they are raw binary chunks with a 64-byte `MKVSLICE` frame header prefix. Players will attempt to open them and show garbage or errors. User is warned in the Split Config screen. No fix planned; this is an architectural consequence of byte-exact split. |
| K-027 | MINOR | OPEN | Parts made by version 0.0.16 or earlier don't carry their exact length. A merge works it out from the sound, which can be off by a picture or two at a join. New parts are exact. |
| K-028 | KNOWN | OPEN | On Android 15 and later the background work of all jobs together is limited to 6 hours in 24. A job that hits it stops, says so and can be retried. A normal split can be resumed, and other jobs start from the beginning (K-001). |
| K-029 | KNOWN | OPEN | Splitting and merging are built around MKV. Other formats can be split, but the parts are always MKV. Wider support is a far-future feature (T-139). |

## Resolved

| ID | Severity | Status | Title |
|---|---|---|---|
| K-030 | BLOCK | FIXED, not released | Set Default Tracks could overwrite video data when two or more tracks had no stored flag. (F1) |
| K-031 | BLOCK | FIXED, not released | A merge kept one track of each kind and dropped the rest. A byte-exact merge deleted a file with the original's name. (F2, F3) |
| K-032 | MAJOR | FIXED, not released | Parts overlapped or lost pictures at the cuts, and merges lost chapters, fonts, track flags and exact times. (F4, O1, O3) |
| K-033 | MAJOR | FIXED, not released | Everything else in the [app check of 2026-12-26](APP_CHECK_2026-12-26.md): F5 to F18, O2, O4 to O8, O10 to O18, O20 to O30 and N1 to N7. One GitHub issue each. |
| K-034 | MAJOR | FIXED, not released | A size limit above about 9.5 GB always failed. |
| K-035 | MAJOR | FIXED, not released | Parts could be far larger than the size limit in a video with calm and busy scenes. |
| K-036 | MINOR | FIXED, not released | The `.split.json` file could land next to the parts folder instead of in it. |
| K-037 | MINOR | FIXED, not released | Progress showed the part before the one being made, and FFmpeg's speed factor as MB/s. |
| K-038 | MINOR | FIXED, not released | Byte-exact parts were about 100 bytes over the size limit, and a failed byte-exact split left an empty folder. |
| K-039 | MAJOR | FIXED, not released | Merge: moving or removing several parts quickly lost some of the changes, because each one waited for all files to be read again. |
| K-040 | MINOR | FIXED, not released | Pressing Cancel in Android's install dialog showed "Installation failed (code 3)" and threw the downloaded update away. |
| K-041 | COSMETIC | FIXED, not released | The update text showed garbled symbols (the release script read the changelog with the wrong encoding), and File Details could show the size of a cover picture as the video's resolution. |
| K-042 | MINOR | FIXED, not released | Rename Videos: two files that would get the same name were both skipped, also after one of them was unticked. |
| K-043 | MAJOR | FIXED, not released | Set Default Tracks, Apply to all similar: a language that a file writes with two letters was unknown unless it was one of 29, so Telugu (`te`), Tamil (`ta`) and Malayalam (`ml`) all counted as the same one. A track with no language was unknown too, while Matroska says that it is English. |
| K-044 | MINOR | FIXED, not released | Set Default Tracks: a job whose files all had the right tracks already was shown as failed. |
| K-045 | MAJOR | FIXED, not released | Set Default Tracks remembered choices it should not: after Cancel, a file picked again still had them, and a file left out by a second "Apply to all similar" kept the track of the first one, without showing it. |
| K-046 | MINOR | FIXED, not released | On a phone set to a language with its own digits (Marathi, Bengali, Arabic), the part names had those digits, as in "Film.part००१.mkv". |
| K-047 | MINOR | FIXED, not released | Set Default Tracks left the checksum of the track list as it was, so it no longer fitted. FFmpeg writes one, also into the parts that this app makes. Players that were tried play such a file, but a checking tool can call it damaged. |
| K-048 | MINOR | FIXED, not released | Turning the phone threw away what was typed: the name of the merged video went back to the suggested one, a new name pattern was lost, and "Include subfolders" was cleared. |
| K-049 | MAJOR | FIXED, not released | Two quick presses on Start Merge, Start Lossless Split or Apply made two jobs, so the whole work was done twice. |
| K-050 | MINOR | FIXED, not released | The progress screen of a merge could name the wrong step, such as "Staging" while the parts were already being merged. A merge of byte-exact parts has no such steps, and showed them too. |
| K-051 | MAJOR | FIXED, not released | When the app was opened again while Set Default Tracks was at work, the Library took the running change for an interrupted one and offered to roll it back, which would have written into the video at the same time. A rollback that failed said nothing, and a deleted job was asked about every time the app opened. |
| K-052 | MODERATE | FIXED, not released | Two quick presses on the back arrow closed two screens, and from a page right above the Library they left an empty window. Two quick presses on a button opened the next screen twice. |
| K-053 | MAJOR | FIXED, not released | A split whose video was moved, deleted or no longer readable could stay at "Analyzing" forever instead of failing. FFmpegKit read a random open file of the app in place of the video. |
| K-054 | MAJOR | FIXED, not released | The app closed while it read a video of several hours, or several long videos one after the other. FFmpegKit kept a list of every picture of the video in memory. |
| K-055 | MODERATE | FIXED, not released | After a few hundred picked files, the app could lose its access to the output folder. Android remembers 512 files and folders for an app (128 before Android 11) and forgets the oldest. The app never gave any back. |
| K-056 | MAJOR | FIXED, not released | A split or merge that failed at its end could be taken for a good one, with a file that was cut short. When FFmpeg printed many lines at once, the message with its result could be dropped. |
| K-057 | MODERATE | FIXED, not released | A job that stopped with an unexpected error kept the state "waiting" or "running". A waiting one was started again and again, and the jobs behind it never ran. A byte-exact split whose video was gone failed without a reason. |
| K-058 | MAJOR | FIXED, not released | A video with a very long name could not be split. Android allows 255 bytes for a name, and one letter takes 3 of them in Telugu or Hindi, so about 80 letters were too many once ".part001.mkv" was added. A byte-exact split also failed when the name had a character that Android replaces, such as ":" in a name from a cloud app. |
| K-059 | MINOR | FIXED, not released | A split or merge could be started when the saved output folder was gone or full. The job failed later. Only a newly picked folder was checked. |
| K-060 | MODERATE | FIXED, not released | The title cleanup cut names that end with a hyphen and a word: "Spider-Man" became "Spider". This was the name for new parts, merged videos and Rename Videos. |
| K-061 | MINOR | FIXED, not released | Cancelling a byte-exact split left an empty folder with the name of the video in the output folder. |
| K-062 | MODERATE | FIXED, not released | Tapping Cancel twice quickly could also cancel the next job in the queue. Cancel tapped just as a job finished marked the finished job as cancelled. |
| K-063 | MODERATE | FIXED, not released | The results of Set Default Tracks left out files whose change stopped half-way and could not be undone, and gave no names or reasons for any file. Files that were not ticked were counted as "Unchanged". |
| K-064 | MODERATE | FIXED, not released | Set Default Tracks switched off the forced flag of every other subtitle, also with "Keep current". Subtitles for signs and foreign speech then no longer showed by themselves. |
| K-065 | MINOR | FIXED, not released | The track editor of Set Default Tracks did not show the titles of tracks, so a film and its commentary in the same language looked the same. |
| K-066 | MINOR | FIXED, not released | Set Default Tracks could not change the subtitles of a video without sound, kept a file ticked that it could not read, and named the first subtitle as the default where there was none. |
| K-067 | MODERATE | FIXED, not released | The slider for the number of parts could not be set to 7, 12, 19, 22, 25, 33, 36, 39, 42, 45 or 48. It showed, and made, one part less. |
| K-068 | MINOR | FIXED, not released | For a video smaller than the size limit, the split screen said "This will split the video into 1 parts" and did not say that nothing is split. Enter in a name box added an empty line. A number of parts typed for a byte-exact split, such as 500 or none, stayed when the byte-exact switch was turned off, where the slider goes from 2 to 50. |
| K-069 | MAJOR | FIXED, not released | A byte-exact split that failed or was cancelled removed files by their names. When no new folder could be made, those could be the parts of an earlier split. It also went through the folder twice for every planned part, which is slow with many parts. A split into more than 65535 parts could be started and then failed. |
| K-070 | MAJOR | FIXED, not released | The app could crash when a running job was cancelled, by the user or by the time limit of Android 15. It happened when the video engine ended at the same moment as the request to stop it. |
| K-071 | MINOR | FIXED, not released | On a tablet with a long list, a new job could stay hidden above the jobs that show. The list held on to the job that was on top before. |
| K-072 | MINOR | FIXED, not released | A split could get lost, or wait in the queue without being started, when its screen closed before the job was stored. Found by reading the code, not seen in a run. |
| K-073 | MAJOR | FIXED, not released | With the phone held sideways, "Cancel Job" was below the edge of the progress screen and couldn't be reached, and the result screens had no room for the details of a merge or the list of parts. |
| K-074 | MAJOR | FIXED, not released | A split only looked at whether the video engine reported an error. A part with nothing in it was saved, and the job said "Split Completed Successfully". Seen on a Galaxy S25+ with the smooth seeking trial build, where a setting left on by the trial emptied the middle parts. The split now stops with a message. The original video was never changed. |
| K-026 | MAJOR | FIXED, not released | Set Default Tracks skipped files written by FFmpeg, and so every file this app makes, because they have no spare space for a missing default flag. FFmpeg stores a "no lacing" hint in every track, which players don't need. "Not the default track" now takes its place, in the same three bytes, so nothing moves and no new copy is made. A file that already has spare space is changed as before. Making a subtitle forced still needs spare space in such a file. (O9 in the [app check](APP_CHECK_2026-12-26.md).) |
| K-075 | MODERATE | FIXED, not released | The panel with the details of a job opened half-way, with its Resume, Retry and Delete buttons under the phone's navigation bar. A tap on Resume went to the home screen. Seen on a Galaxy S25+. |
| K-076 | MINOR | FIXED, not released | With a size limit, the split screen promised a number of parts that could be too low: 13 for a split that made 14. It now uses the limit that the split uses, and says "about", because a video can only be cut at a keyframe. The number for a byte-exact split is exact. With a limit of only a few keyframe distances the number can be further off: a limit of 0.05 GB on a video with a keyframe every 8.8 MB said "about 21" and made 24, because only five such pieces fit in a part. |
| K-077 | MINOR | FIXED, not released | When Set Default Tracks could not change a file, its own summary gave the reason, but the job in the library only said "None of the files could be changed." The job now gives the same reason. |
| K-078 | MINOR | FIXED, not released | On a tablet, the heading "Recent Jobs" and the button "Rename Selected (0)" had so little room that their words stood below each other. Seen on a Xiaomi Pad 6. The heading has its own line now, and the button is wider. |
| K-079 | MINOR | FIXED, not released | On a tablet on its side, the form for a new cleanup pattern took most of the height and left a narrow strip for the list of patterns. Seen on a Xiaomi Pad 6. The form now scrolls with the list. |
| K-080 | MINOR | FIXED, not released | Splitting an MP4 left out the first bit of its sound, about 0.02 seconds. MP4 stores it a little before 0, and the split looked for 0. The first part now starts where the file does. |
| K-081 | MODERATE | FIXED, not released | In parts of an MP4 or TS video with B-frames (most phone videos), a picture that belongs after the cut could be in the part before it, so a merged video could show one picture out of place at each cut. The filter that leaves such pictures out read their time in the wrong unit. MKV files were cut right. No picture was lost. |
| K-082 | MODERATE | FIXED, not released | Most parts ended with the first picture of the next part, so after a merge that picture was there twice at each cut. Seen on a Xiaomi Pad 6 with an MP4: 9,002 pictures instead of 9,000. The split kept that picture in every part, because the last pictures of a part can need it. It now does so only where they do, and a merge leaves the second copy out, also for parts that were made before this fix. |
| K-083 | MODERATE | FIXED in 0.0.17 | Smooth seeking could not do AV1 videos. FFmpeg's own AV1 decoder in the app's package does nothing without a graphics chip, so no picture came out, and the app blamed the phone's encoder. The app's FFmpeg now holds dav1d (`ffmpeg-kit-video` in place of `ffmpeg-kit-min`, about 9 MB larger), and a chip's AV1 decoder is used only where a short trial shows that it is faster (`DecoderTrial`): on a Galaxy S21 FE it was the slower one. Version 2.3.0 of the package is needed, because dav1d in 2.1.0 was very slow. A chip decoder that fails in the job is replaced by dav1d. No phone where the chip is faster has been tried. |
| K-084 | MAJOR | FIXED, not released | Picking another video while a job ran made that job's progress stop, and Smooth seeking then ended a healthy job after two minutes with "The phone's encoder stopped answering". Reading a video ran ffprobe with `-v error`, FFmpegKit has one log level for the whole app, and the progress of a job comes from its log. ffprobe now runs without `-v`. In 0.0.18 and before. |
| K-085 | MINOR | FIXED, not released | A failed job showed the time of its last progress as the time when it failed. In 0.0.18 and before. |
| K-018 | MINOR | FIXED-IN-v0.0.12 | Round-trip drift — superseded by Transport byte-exact engine for SHA-256 identity use-cases. FFmpeg structural merge drift is a known limitation of the FFmpeg path (audio-snap deferred to v1+). |
| K-019 | MINOR | FIXED-IN-v0.0.11 | FileSystem-seam refactor (mockable Merger disk I/O) |
| K-024 | MAJOR | FIXED-IN-v0.0.11 | androidTest constructor compile break (SettingsRepository in Merger ctor) |
| K-023 | MAJOR | FIXED-IN-v0.0.10.1 | Release-build UnsatisfiedLinkError in SAF file picker due to R8 stripping FFmpegKit native binding classes. Fixed by adding ProGuard keep rules for com.arthenica.** and com.antonkarpenko.**. |
| K-020 | MAJOR | FIXED-IN-v0.0.10 | Fast-path crash on scoped-storage SAF inputs. added input-readability probe (1-byte read) and output-writability probe (create/delete) inside Merger's canFastPath gate. On any probe failure, Merger logs a Timber warning and falls back to staging. |
| K-017 | MINOR | FIXED-IN-v0.0.9 | Merge "Pick parts" flow showed no progress indicator while MergeOrderViewModel.addParts() ran ffprobe on each selected part. Fixed by adding `verifying: Boolean` to MergeOrderState and rendering LoadingArc + disabled action buttons in MergeOrderScreen. |
| K-016 | MAJOR | FIXED-IN-v0.0.8 | SplitResultScreen showed hardcoded "Bahubali (2025).part1.mkv / part2 / part3" on every split regardless of the actual source. Fixed by introducing SplitResultViewModel that loads real PartEntity rows from JobDao. Also removed dead JobsScreen/JobsScreenTablet/JobsViewModel/Routes.JOBS scaffolding from Phase 3 that was never wired into AppNav. |
| K-015 | MAJOR | FIXED-IN-v0.0.8 | Merger, Splitter, and MergeResultScreen folder naming collision (SAF rename suffix) crash. |
| K-014 | KNOWN | FIXED-IN-v0.0.7 | Merged output duration drifts by ≈3 s relative to the sum of input part durations. Fixed by positioning `-ss` before `-i` in the Splitter for fast seek and using identical cut timestamps verbatim. |
| K-013 | MAJOR | FIXED-IN-v0.0.5 | FFmpegKit concat demuxer native JNI saf_close crash on unattached pthread. Fixed structurally by implementing stage-then-concat to cache and merge via standard file system paths. |


## How to add a row

```
| K-NNN | <severity> | OPEN | <one-line description ending with a planned release> |
```

Then add the same K-NNN to `tasks.md` under the appropriate section.

## Closing a row

When fixed:

1. Mark status `FIXED-IN-v<x.y.z>`.
2. Move the row to "Resolved".
3. Add a 🔧 BUG FIXES line in `CHANGELOG.md` referencing K-NNN.
