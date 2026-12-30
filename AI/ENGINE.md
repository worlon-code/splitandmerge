# Engine — FFmpeg & Transport Integration

> The heart of the app. Two distinct engines now coexist:
> **FFmpeg Structural** (default — keyframe-aware, re-mux with `-c copy`) and
> **Transport / Byte-exact** (opt-in — raw byte chop/concat, SHA-256 verified, no FFmpeg).
> The single most-likely-to-break component if we're not careful.

This file is the **operational** complement to
[`analysis/02-TECHNICAL-DEEP-DIVE.md`](../analysis/02-TECHNICAL-DEEP-DIVE.md),
[`analysis/03-SPLIT-ALGORITHM.md`](../analysis/03-SPLIT-ALGORITHM.md),
[`analysis/04-MERGE-ALGORITHM.md`](../analysis/04-MERGE-ALGORITHM.md), and
[`analysis/07-LIBRARIES-AND-DEPENDENCIES.md`](../analysis/07-LIBRARIES-AND-DEPENDENCIES.md).

Read those files for the *why*. This file is the *how*.

## 1. Choice of FFmpeg artefact

Picked at the start of Phase 4 of the roadmap. Per Q15 we use a **maintained
community fork** of FFmpegKit. The agent must:

1. Survey the latest publish dates on Maven Central / GitHub of the candidate
   forks.
2. Confirm 16 KB page-size support (Android 15 mandate).
3. Confirm `arm64-v8a` artefact is available.
4. Confirm LGPL build (no `-gpl` flag, no x264, no libfdk_aac). Checked for `ffmpeg-kit-video:2.3.0` on 27 Dec 2026: its libraries say "LGPL version 3 or later".
5. Pin the version in `gradle/libs.versions.toml`.
6. Smoke-test on emulator + real device with `-version` and a 5-second
   `-c copy` against `app/src/androidTest/assets/fixture.mkv`.

If no maintained fork is acceptable, fall back to vendoring pre-built
`.so` files under `app/src/main/jniLibs/arm64-v8a/`. We **never** enable
GPL flags.

The exact artefact is recorded once chosen in:

```
gradle/libs.versions.toml  → [libraries] ffmpeg = { module = "<group>:<artifact>", version.ref = "ffmpeg" }
                              [versions]  ffmpeg = "<exact version>"
```

## 2. Engine API

The Compose UI never calls FFmpeg directly. It goes through three thin
interfaces in `engine/`:

```kotlin
// engine/FfmpegEngine.kt
interface FfmpegEngine {
    suspend fun version(): String
    fun execute(args: List<String>): Flow<EngineEvent>
    suspend fun cancel(token: String)
}

sealed class EngineEvent {
    data class Started(val token: String) : EngineEvent()
    data class Progress(val timeSeconds: Double, val speed: Double) : EngineEvent()
    data class Completed(val exitCode: Int) : EngineEvent()
}

// engine/FfprobeEngine.kt
interface FfprobeEngine {
    suspend fun probe(uri: String): ProbeResult
    suspend fun keyframes(uri: String): List<Keyframe>
}

// engine/ProgressParser.kt — pure Kotlin, fully unit-tested
object ProgressParser {
    fun parseLine(line: String): EngineEvent.Progress?
}
```

`FfmpegEngine.execute(args)` returns a cold `Flow` that emits
`Started → many Progress → Completed`. Progress may be dropped when the collector is
slow, but `Completed` always arrives (K-056). Cancellation of the flow's
collector triggers `cancel(token)` which sends `SIGINT` to the child process.

Implementation lives in `engine/impl/`. There is one implementation today,
`ProcessFfmpegEngine`, which calls into the chosen library and parses
stderr. A `StubFfmpegEngine` exists for the JVM unit tests.

## 3. Split — exact FFmpeg command

Built by `SplitCommand.build`. One run per part:

```bash
ffmpeg -hide_banner -y \
  -seek_timestamp 1                  \   # -ss is a time as stored in the file
  -ss <keyframe where the part starts> \ # left out for the first part
  -i <inputUri or path>              \
  -t <length of the part>            \   # left out for the last part
  -map 0 -map -0:d?                  \   # every track but data tracks
  -map -0:<cover>                    \   # covers are attached as files instead
  -c copy                            \   # video and audio are never re-encoded
  -c:s:<n> srt                       \   # only for MP4 text subtitles (mov_text)
  -copypriorss 0                     \   # parts after the first: nothing before the cut
  -bsf:s:<n> noise=drop=<filter>     \   # converted subtitles from before the cut, which -copypriorss misses
  -bsf:v noise=drop=<filter>         \   # pictures that belong to the parts next to this one
  -avoid_negative_ts make_zero       \
  -map_metadata 0 -map_chapters 0    \
  -metadata MKVSLICE_PART_SECONDS=<exact length> \
  -f matroska \
  <outputDir>/<base>.partNNN.mkv
```

Notes:
- `-ss` before `-i` = fast seek. We pass a keyframe's time less 5 microseconds, and the same goes for
  the end. ffprobe rounds times to a millionth of a second, while MP4 and TS store finer ones. If the
  rounded time falls after its keyframe, `-copypriorss 0` drops everything up to the next one: about
  a second of picture in the test video (`SplitMergeRoundTripTest`, `SplitCommandTest`).
- The time window is a length (`-t`), not an end time, and starts exactly where the last part ended.
- A video is stored in decoding order, so pictures near a keyframe can belong to the other side of the
  cut. The `noise=drop` filter removes whole packets there and changes nothing in the ones it keeps.
  It works in thousandths of a second, the unit of Matroska. The filter's own `tb` is the unit of the
  source in this FFmpeg build, and is wrong for MP4 and TS (K-081).
- The first part has no `-ss`: sound in an MP4 can start a little before 0, and `-ss 0` skips it (K-080).
- The next part's keyframe is in both parts only where the last pictures of a part can need it, which is
  common in HEVC films. Reading the keyframes shows where: a picture is stored after the keyframe and
  shown before it (`Keyframe.isNeededBefore`). A merge leaves the second copy out with a `noise=drop`
  filter that remembers the time of the last keyframe (`MergePlan`, K-082).
- `MKVSLICE_PART_SECONDS` lets a merge start the next part at its exact place (O3 in the
  [app check](APP_CHECK_2026-12-26.md)).
- Subtitles that MKV can't hold and that aren't text stop the job with an explanation.
  See [SUBTITLES.md](SUBTITLES.md).

**Settings that stay on:** FFmpegKit runs FFmpeg inside the app and never sets `-copyts` back, so the next
command on the same thread runs with it too, and a split then gets empty parts (#104). `ProcessFfmpegEngine`
puts `-nocopyts` in front of every command. `LeftOverSettingTest` checks it.

## 4. Merge — exact FFmpeg command & Disk Optimization

To bypass JNI crash/segmentation faults (K-013) that occur when FFmpeg's background concat demuxer thread (`dmx0:concat`) internally closes SAF descriptors, a **Stage-then-concat** workflow is used with the following disk optimizations:

1. **Fast-path Staging & Move Skip:** If the input part SAF URIs and/or output directory tree URI resolve to physical file system paths (e.g. on `/storage/emulated/0/...`), staging copies and temporary output caching are bypassed. FFmpeg reads/writes directly on these physical paths.
2. **Staging:** For input URIs that do not resolve to physical paths, they are copied to standard local files in the app's cache directory (e.g. `staged_part_0.mkv`, `staged_part_1.mkv`).
3. **Sequential Cache Cleanup:** To minimize peak cache size, during the `CONCAT` phase, when the linear progress reaches beyond a part's boundary plus a 5-second safety margin, its local staged cache file is deleted immediately. The last staged part is deleted in the `finally` block.
4. **Concat:** Perform the merge using standard file paths and write the output to a temporary cache file (`merge_tmp.mkv`) if output staging is needed.
5. **Move:** Copy the output file from cache to the final SAF destination directory if output staging was used.
6. **Cleanup:** Always delete any remaining staged files and temporary output file in a `finally` block.

The FFmpeg command is built by `MergePlan.command` and runs using the `file` protocol:

```bash
ffmpeg -hide_banner -y \
  -f concat -safe 0 -i concat.txt    \   # the parts
  -f ffmetadata -i metadata.txt      \   # title, tags and the chapters of all parts
  -map 0:<n> …                       \   # every video, audio and subtitle track
  -map_metadata 1 -map_chapters 1    \
  -c copy                            \
  -disposition:<n> <flags of part 1> \   # FFmpeg would pick the default tracks itself
  -attach <font or cover> …          \   # taken from part 1
  <cache>/merge_tmp.mkv
```

`concat.txt` content (one block per part). Real paths are quoted. `duration` is how long after this
part the next one starts, and is left out where that isn't known:
```
file '/data/user/0/com.splitandmerge.mkvslice.debug/cache/staged_part_0.mkv'
duration 20.020000
file '/data/user/0/com.splitandmerge.mkvslice.debug/cache/staged_part_1.mkv'
…
```

Pre-merge validation runs `ffprobe` over every part and refuses on
mismatched codec / resolution / pixel format / track count. Same-source
parts always match.

## 5. Probe — what we extract

`FfprobeEngine.probe(uri)` returns the `ProbeResult` defined in
[DATA_MODELS.md §1.1](DATA_MODELS.md). Implementation calls:

```bash
ffprobe -v error -hide_banner \
  -show_format -show_streams -show_chapters -show_entries side_data \
  -of json <input>
```

Then parses the JSON via `kotlinx.serialization`.

`FfprobeEngine.keyframes(uri)` runs:

```bash
ffprobe -v error -hide_banner \
  -select_streams v:0 \
  -show_packets -show_entries packet=pts_time,pos,flags \
  -of csv=p=0 -o <pipe> <input>
```

This reads packet headers and decodes nothing. The output is one line per packet, and `KeyframeReader`
keeps those whose flags start with `K`, with their time and place in the file.

The output must not go through FFmpegKit's session log. FFmpegKit makes several log entries of each
line and keeps them for its last ten sessions, so a video of a few hours used up the app's memory
(K-054). `FfprobePipe` gives ffprobe a named pipe in the cache folder as its output file and reads it
while ffprobe works. That needs no free space either.

Every ffprobe run gets a thread of its own. FFmpegKit remembers the name after `-o` for as long as the
thread lives, so on its shared threads the next run with `-o` stopped with an error, and a plain
`probe()` had no output (`LongVideoTest.manyVideosCanBeReadOneAfterAnother`).

## 6. Cut planner

`domain/splitter/CutPlanner.kt` (pure Kotlin, JVM-only, fully unit-tested):

```kotlin
class CutPlanner @Inject constructor() {
    fun plan(
        mode: SplitMode,
        requestedParts: Int?,        // required for EXACT_PARTS / BOTH
        targetCapBytes: Long,        // the size limit the user picked; any size
        durationSeconds: Double,
        totalSizeBytes: Long,
        keyframes: List<Keyframe>,   // time, and the place in the file where ffprobe knows it
    ): CutPlan                       // cuts in seconds, and the planned bytes of each part
}
```

A size limit is planned with the real bytes between keyframes, from the packet
positions that ffprobe gives (`packet=pts_time,pos,flags`), and not with the average
bitrate: a busy scene can hold ten times the data of a calm one. Parts are planned to
97 % of the limit, or 95 % when the positions are unknown and the sizes are estimated
from the length.

Key invariants tested in `CutPlannerTest`:

- `plan(EXACT_PARTS, n=N).cuts.size == N - 1`.
- `plan(SIZE_CAP_ONLY).partBytes.all { it <= targetCapBytes }`, for calm and busy scenes too.
- `plan(BOTH)`: the limit wins when equal parts would exceed it, and there are never fewer
  parts than asked for.
- All cuts are members of the keyframe list.

One group of pictures larger than the limit can't be cut without re-encoding, so such a
part stays larger.

## 7. Verification

We always verify with `ffprobe -v error -show_format <uri>` to confirm a
valid file before marking the part DONE. There is no re-split after the fact: the
size limit is kept by the plan (section 6).

## 8. Manifest

After every successful split job, we emit `<base>.split.json` next to the
parts. Schema in [DATA_MODELS.md §1.5](DATA_MODELS.md). The manifest
enables one-tap merge from S9 even after a phone reboot.

```kotlin
class Manifest @Inject constructor(private val json: Json) {
    fun write(job: SplitJob, parts: List<PartResult>, dest: ParcelFileDescriptor)
    fun read(src: ParcelFileDescriptor): Manifest
}
```

## 9. Cancellation

```kotlin
override fun execute(args: List<String>): Flow<EngineEvent> = callbackFlow {
    val token = UUID.randomUUID().toString()
    trySend(EngineEvent.Started(token))
    val process = startNative(token, args)              // implementation-specific
    val collector = launch { process.stderr.lineFlow().collect { line ->
        ProgressParser.parseLine(line)?.let { trySend(it) }
    }}
    val exit = process.awaitExit()
    collector.cancel()
    trySendBlocking(EngineEvent.Completed(exit))
    awaitClose { runCatching { process.signalInt() } } // SIGINT on flow cancel
}
```

A flow collector cancellation = `SIGINT` to FFmpeg. FFmpeg writes a clean
trailer when it can; otherwise the part `.tmp` file stays and is deleted on
next launch.

## 10. Error classification

```kotlin
sealed class EngineError {
    data class InsufficientStorage(val needed: Long, val have: Long) : EngineError()
    data class InputUnreadable(val uri: String, val reason: String) : EngineError()
    data class OutputWritePermission(val uri: String) : EngineError()
    data class CodecMismatch(val partIdx: Int, val detail: String) : EngineError()
    data object Cancelled : EngineError()
    data class Other(val exitCode: Int, val stderrTail: String) : EngineError()
}
```

We classify by parsing the last 200 stderr lines. The classifier is a pure
function; tests in `EngineErrorClassifierTest` against captured stderr
samples for each category.

## 11. Storage check

Before any job:

- **Split jobs:**
  ```kotlin
  val needed = (job.streams.sizeBytes * 1.05).toLong()
  val have   = StatFs(job.outputDirRealPath).availableBytes
  if (have < needed) throw EngineError.InsufficientStorage(needed, have)
  ```
- **Merge jobs:**
  ```kotlin
  val needed = totalSizeRequired * 2
  val available = context.cacheDir.usableSpace
  if (available < needed * 1.05) throw EngineError.InsufficientStorage(needed, available)
  ```

The padding/multiplier accounts for staging requirements and container overhead. We refuse early rather than letting FFmpeg or staging fail mid-write.

## 12. SAF integration

FFmpeg cannot natively read Android `content://` URIs. We use FFmpegKit's SAF protocol integration to bridge this **for split operations only**:

```kotlin
// 1. Get a saf: protocol descriptor. Always through FfmpegInput, never from FFmpegKitConfig directly
val safPath = FfmpegInput.pathOf(context, uri) // throws EngineError.InputUnreadable

// 2. Use it in arguments (must enable saf in protocol_whitelist)
val args = listOf("-protocol_whitelist", "file,crypto,data,saf", "-i", safPath, ...)

// 3. DO NOT manually close the descriptor. 
// The native layer manages the lifecycle and automatically calls saf_close 
// internally when FFmpeg finishes tearing down the context.
```

Merge operations **do not** use SAF protocol directly in FFmpeg to avoid native thread JNI crashes (K-013). Instead, they stage files to standard files first and merge using the `file` protocol.

Caveats:
- The `saf:` protocol requires the array-form `FFmpegKit.executeWithArgumentsAsync` to bypass tokenization issues.
- **CRITICAL**: a file that can't be opened has to be refused before FFmpeg starts, which `FfmpegInput`
  does. When FFmpegKit's `safOpen` fails, its native side takes the number in `saf:<number>` for an open
  file. FFmpeg then reads whatever the app has open under that number, and can wait forever (K-053).
- **CRITICAL**: Do NOT call `closeFFmpegPipe` on `saf:` paths. That is for named pipes only. Calling it on SAF paths will cause a double-close SIGSEGV.

## 13. Output staging

We write FFmpeg's output to **app-private cache** first
(`getExternalFilesDir(null)`), then move the file to the SAF output URI on
success. This avoids `pipe:` write quirks and gives us atomic-ish renames.

```kotlin
val tmp = File(cacheDir, "$jobId.partNNN.mkv.tmp")
runEngine(args, output = tmp)
saf.copyAndDelete(tmp, outDir.createDocument("video/x-matroska", finalName))
```

## 14. Concurrency

One job at a time (Q17). The service mutex serialises `execute()` calls.
Two simultaneous reads of the same input are fine; two writes to the same
output path are not — guarded by a per-output `Mutex`.

## 15. Logging

Every FFmpeg invocation logs:

```
ENGINE start  job=<id> part=<n>  args=<argv>
ENGINE stderr <line>
ENGINE prog   t=<seconds> speed=<x.x>
ENGINE done   job=<id> part=<n>  exit=<code>
```

Lines are prefixed `ENGINE` for easy `logcat -s` filtering. We never log
content bytes, only metadata.

## 16. Update path

`engine/` is the single most-likely-to-replace package as the FFmpeg
ecosystem evolves. Plan for:

- v1.1: migrate from chosen fork to in-house FFmpeg build (Gradle task).
- v1.2: add hardware-decoder path for thumbnails (MediaCodec, NOT for split).
- Files with too few keyframes: done as a section of its own, Smooth seeking (section 19).

## 17. What an agent must NOT do here

- ❌ Add a new flag to the split / merge command without updating this file.
- ❌ Replace `-c copy` with anything that re-encodes. Only Smooth seeking encodes (section 19).
- ❌ Use the `concat` filter (re-encodes). Demuxer only.
- ❌ Use the `concat:` protocol (broken for MKV).
- ❌ Skip pre-merge validation.
- ❌ Skip post-write verification.
- ❌ Drop the manifest.
- ❌ Pass arbitrary user-supplied strings into the FFmpeg command without
  argv-quoting them. Use `ProcessBuilder.command(List<String>)` form, never
  string interpolation.
- ❌ Call `FFmpegKitConfig.closeFFmpegPipe` on `saf:<id>.<ext>` paths. The SAF descriptor lifecycle is native-managed.
- ❌ Manually close SAF descriptors. Let FFmpegKit handle teardown automatically.

---

## 18. Transport Engine (Byte-exact Split / Merge) — v0.0.12+

A pure-Kotlin, FFmpeg-free byte-chop/concat engine for users who need
**true SHA-256 byte identity** between source and merged output. The FFmpeg
engine remains the default; Transport mode is a **per-job opt-in toggle**
on `SplitConfigScreen`.

### 18.1 Why it exists

FFmpeg concat re-muxes — it regenerates a random Matroska `SegmentUID`,
`WritingApp`, and timestamps. The merged output is NOT byte-identical to the
source even though media streams match. Transport mode chops raw bytes and
binary-concats them back; the output literally IS the original bytes (exact
SHA-256 match). Parts are **not individually playable**.

### 18.2 Key source files

| File | Role |
|---|---|
| `domain/transport/FrameCodec.kt` | 64-byte binary frame header encoder/decoder |
| `domain/transport/TransportSplitter.kt` | Byte-exact splitter: reads SAF → writes N framed parts |
| `domain/merger/PartModeDetector.kt` | Sniffs first 8 bytes (`MKVSLICE` magic) to detect byte parts |
| `domain/merger/PreFlightEvaluator.kt` | Validates session compatibility, contiguity, duplicates |
| `domain/merger/TransportMerger.kt` | Byte-exact merger: streams parts → SAF output with SHA-256 verification |
| `domain/merger/Merger.kt` | Routes to `TransportMerger` when `PartModeDetector` returns `MKVSLICE` |

### 18.3 Frame header (64 bytes, FrameCodec)

Every byte-split part is prefixed with a 64-byte binary header:

```
Bytes  0..7   Magic: 'MKVSLICE' (ASCII, 0x4D4B56534C494345)
Bytes  8..9   Version: 1 (UShort, big-endian)
Bytes 10..11  partIndex (0-based, UShort, big-endian)
Bytes 12..13  totalParts (UShort, big-endian)
Bytes 14..21  payloadOffset (ULong, big-endian) — byte offset of this chunk in original
Bytes 22..29  payloadSize (ULong, big-endian) — bytes in this chunk's payload
Bytes 30..37  originalTotalSize (ULong, big-endian)
Bytes 38..70  padding / reserved (zero-filled)
```

The LAST part also carries a 32-byte per-whole-file SHA-256 trailer written
after the payload (appended, not in the header). Each part's payload SHA-256
is computed per-part and stored in `PartEntity.partSha256`.

### 18.4 Split algorithm (TransportSplitter)

- Buffer size: **512 KB** (no full-file load; streams SAF → SAF).
- Chunking: equal-sized chunks for `EXACT_PARTS`; `ceil(fileSize / cap)` chunks
  for `SIZE_CAP_ONLY`. Last chunk gets the remainder (may be smaller).
- SHA-256 computed **single-pass** during the read loop (both per-part
  `MessageDigest` and whole-file `MessageDigest` update on the same buffer read).
- Part naming: `<base>.part_<NN>_<TT>.mkv` (1-based, zero-padded, e.g. `part_01_03`).
- On cancellation: all written parts are deleted via SAF (`DocumentFile.delete()`).
- `splitFormat = "BYTE"` stored on `JobEntity`.

### 18.5 Merge algorithm (TransportMerger)

- `PartModeDetector` sniffs magic on first selected file. MKVSLICE → `TransportMerger`.
- `PreFlightEvaluator` validates: session identity (`originalTotalSize` + `totalParts`
  identical across all parts), contiguity (`payloadOffset` chain), no duplicates,
  no missing parts, no truncation, no unknown version.
- Output filename restored from the last part's session metadata (original source name).
- Storage check: `OutputFolderValidator` against `originalTotalSize` before creating output.
- Streams all payloads in `partIndex` order to a single SAF output stream; running
  SHA-256 updated on every chunk.
- **Fail-closed**: if any part is missing or pre-flight fails → FAILED, no output file created.
- **Verify-keep**: if the file is fully written but SHA-256 / size mismatches → FAILED,
  output file **KEPT** (never deleted); error message includes the output file path so
  the user can locate it.
- Cancellation mid-merge → output file deleted.

### 18.6 Size cap input (SplitConfigScreen)

The byte-exact size-cap field accepts **decimal input** (e.g. `0.3`, `1.5`):
- Unit selector: **MB / GB** segmented toggle (default MB). `1 MB = 1 048 576 bytes`;
  `1 GB = 1 073 741 824 bytes` (binary, 1024-based throughout).
- Conversion: `BigDecimal(input) × factor`, `FLOOR` rounding, `longValueExact()`.
- Validation: rejects empty, `.`, `abc`, `1.2.3`, `1e3`, `+N`, `-N`, floor-to-zero,
  and Long overflow — Start/Continue disabled with inline error message.
- Keyboard type: `KeyboardType.Decimal` (decimal point permitted).

### 18.7 Detection decision summary

| Signal | Route |
|---|---|
| All selected files have `MKVSLICE` magic + same session | `TransportMerger` |
| Any file lacks magic OR sessions differ | BLOCK — user-facing error |
| Mixed byte + normal parts | BLOCK — must pick one type |
| Missing/extra/duplicate parts | BLOCK — exact error per case |
| Unknown version byte | BLOCK — version not supported |
| All files are valid EBML MKV (structural parts) | FFmpeg structural merge |
| No MKVSLICE magic, no valid EBML | BLOCK — unrecognised format |

### 18.8 What an agent must NOT do in the Transport engine

- ❌ Re-encode, remux, or call FFmpeg in the Transport path — byte copy only.
- ❌ Load an entire part into memory — stream in 512 KB chunks.
- ❌ Delete the output file when the merge completes but verification fails.
- ❌ Accept missing parts — fail closed.
- ❌ Mix MB (binary) and MB (decimal) — stick to binary (1024-based) throughout.

---

## 19. Smooth seeking (the only place that re-encodes)

`domain/smooth/`. Everything but the picture is copied. One `SMOOTH` job is one video:

1. **Look** (`SmoothCheck`, `SeekCheck`): HDR, 10 bit, Dolby Vision, 3D, interlaced and odd sizes are refused with
   the reason. A second of the other tracks is copied to an MKV file first, so that a track that MKV can't hold
   stops the job at once and not after hours.
- **On the video chip alone** (`ChipEncoder`, `TsWriter`): the first choice wherever it can carry everything over.
  The phone's decoder writes each picture straight into the encoder's input surface, so the processor never copies
  one. FFmpeg can't do this in our package, so Android's own classes do it, and `TsWriter` makes the same kind of
  file as step 2. It takes 8 bit 4:2:0 AV1, HEVC, H.264 and VP9 with a chip decoder, a known start and frame rate,
  and no rotation (`canTake`). If it fails, or loses more than 5 pictures, the job goes on in the way below. Android
  may count a file's times from another zero than FFmpeg, so the first picture's time is compared and moved.
  Behind another app, Android takes two of eight cores away (`/moderate`), which slows only what the processor does.
  A test app on a Galaxy S21 FE (`tools/speedtest` on `test/video-chip-speed`), behind Settings: 30 s of 1080p AV1
  took 6.4 s against 13.3 s with FFmpeg, 60 s of 1080p H.264 14.9 s against 24.4 s, 18 s of 4K 8.5 s against 15.2 s.
  `KEY_OPERATING_RATE` halved the time for H.264, in front. More than 240 gave no more. The encoder is asked for a
  steady bit rate (CBR) where it can, because its files were 20% larger than asked for without it.
- **Long jobs behind another app** slow down without a window. After about 2 to 5 minutes of much processor work, Samsung moves
  a hidden app to `/abnormal`, the four slow cores. On that phone the chip way then fell from 7.1 to about 2.4 times
  playing speed, and FFmpeg's from 2.5 to 0.54. A foreground service, a wake lock or a priority don't prevent such a
  move (termux/termux-app#5086). An app that is still visible keeps the best group, so while a smooth seeking job runs, `MainActivity`
  goes into Android's picture-in-picture window when the user opens another app (`SmoothWindow`). It doesn't when the
  app itself opens a screen, such as the file picker or a player. A test app on the same phone, 30 minutes of 1080p
  AV1 with Samsung's Processing speed at Maximum, behind another app: 3 min 40 s with the window and 7 min 17 s
  without. The FFmpeg way took 9 min 34 s and 30 min 12 s. In front: 3 min 0 s and 8 min 35 s. Every picture was
  there each time. The app itself has not been timed on a phone yet.
- **AV1 sources that go through FFmpeg** (`Av1Decoder`, `DecoderTrial`): FFmpeg's own `av1` decoder gives no picture without a graphics
  chip. So a decoder goes before the input, with the track's own number: `libdav1d`, which is part of the app's
  FFmpeg, or `av1_mediacodec`, the phone's chip. Where the phone has a chip for AV1 and the video is 2 minutes or
  longer, 10 seconds from its middle are encoded once with each, and the chip is used only if it takes at most 90%
  of dav1d's time. The choice is remembered for that width, height, frame rate, pixel format, encoder and app
  version. If the chosen chip fails in the job, the job starts again with dav1d. On a Galaxy S21 FE, 30 minutes of
  1080p took 9 min 37 s with dav1d and 14 min 50 s with the chip.
  It must be `ffmpeg-kit-video` 2.3.0 or later: in 2.1.0, dav1d was more than 3 times slower. On a Xiaomi Pad 6,
  60 s of 1080p took 15 s to re-encode with `libdav1d` 2.3.0, 23 s with Android's decoder and 40 s with 2.1.0.
- **Speed** (same tablet, 60 s of 1080p): H.264 sources take 14 s, and the encoder is the limit. Two jobs side by
  side took 18 s together, three took 28 s. Passing pictures from decoder to encoder on the video chip
  (`-hwaccel_output_format mediacodec`) fails in this FFmpeg package, hence `ChipEncoder`.
2. **Encode the picture** (`SmoothCommand.encodePicture`) with `h264_mediacodec` or `hevc_mediacodec` into
   `cache/smooth_picture.ts`. Straight into an MKV file, Android's encoder can hang. When an encoder refuses the
   video at the start, the next one of `EncoderChoice.ways` is tried. No progress for 2 minutes counts as stuck.
3. **Join** (`SmoothCommand.join`) the picture and the copied tracks into `cache/smooth_result.mkv`.
4. **Check** (`SmoothResult`): every track is there, the picture goes on to the end, and jumps are quicker than
   before. Only then it is moved to the output folder as `Name (smooth).mkv`. The original is never touched.

- **Keyframes:** `-g` counts pictures, and FFmpeg turns it into seconds with the rate it tells the encoder. That
  is the rate it measured, never the one in the file's header, which can be wrong (#107).
- **Size:** the picture's own bits per second times the user's choice (0.7, 1 or 1.5), and 1.5 times as many
  from HEVC to H.264. The encoder's own limit is kept.
- **Details** (`SmoothDetails`): the job keeps how it was done in `jobs.jobDetails` (video, reader, why, encoder,
  time). The progress page, the result page and the sheet of a failed job show it. The log has, for each job, the
  source's format, the chip decoder's name, the trial's times, each attempt and why it failed, and the time, speed,
  size and heat level at the end. No file paths.
- **Not allowed:** encoders under the GPL such as x264, encoding sound, or using this from another feature.
