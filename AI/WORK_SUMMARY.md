# Work Summary

> Reverse-chronological log of completed work. The agent appends one row
> per meaningful unit of work as it finishes. Released items also appear
> in `CHANGELOG.md`.

Format: `YYYY-MM-DD · phase · short title · ref(s)`.

---

## 2026-12-31 — Release v0.0.20

- 2026-12-31 · post-v1 · Smooth seeking on the video chip alone, with a small window over other apps, on `feature/smooth-fast-window`. ref: AI/plans/2026-12-28-smooth-video-chip.md.
- 2026-12-31 · post-v1 · New app icon in two drawings that follows the design and colour, on `feature/app-icon`. ref: AI/plans/2026-12-31-app-icon.md.

## 2026-12-30 — Release v0.0.19

- 2026-12-30 · post-v1 · The redesign (Classic and Blocks, colours, tour, Jobs tab, percent in the notification), K-084 and K-085, on `redesign/build`. ref: AI/plans/2026-12-27-redesign/PROGRESS.md.

## 2026-12-27 — Release v0.0.18

- 2026-12-27 · post-v1 · AV1 reader picked by a short trial on each phone, a Details card and a fuller log for Smooth seeking, database version 10, on `feature/av1-reader-trial`. ref: #114.

## 2026-12-27 — Release v0.0.17

- 2026-12-26 · post-v1 · Resume of a split, choice of tracks and splitting several videos (pull requests 102 and 103); check for empty parts (108) and fixes from the phone tests (109). In `main`.
- 2026-12-26 · post-v1 · Smooth seeking section, and fixes for pictures and sound at the cuts (K-080 to K-082), on `feature/smooth-seeking`. ref: #43, #110, #111.
- 2026-12-26 · post-v1 · AV1 in Smooth seeking with dav1d, `ffmpeg-kit-video` 2.3.0 (K-083), on `wip/av1-smooth-seeking`. ref: #112.

## 2026-06-25 — Release v0.0.12 (Transport Byte-Exact Split + Merge)

- 2026-06-25 · Phase 1 · Transport byte-exact split engine: `FrameCodec` (64-byte binary header), `TransportSplitter` (512 KB streaming, single-pass SHA-256, `MKVSLICE` magic, per-part naming `part_NN_TT.mkv`, cancel cleanup, Room DB v5 `splitFormat`). · ref: AI/plans/2026-06-24-byte-merge-implementation.md
- 2026-06-25 · Phase 2 · Transport byte-exact merge engine: `PartModeDetector` (8-byte magic sniff), `PreFlightEvaluator` (session/contiguity/duplicate/truncation/version checks), `TransportMerger` (streaming SAF concat + SHA-256 verify, fail-closed / verify-keep policy). `Merger.kt` routed to `TransportMerger` when MKVSLICE detected. `MergeOrderViewModel`/`MergeOrderScreen` skip ffprobe, show "Byte Merge Mode" chip. Room DB v5 `payloadOffset` + `partSha256` on PartEntity. · ref: same plan
- 2026-06-25 · UX · Pre-release UX fixes (from on-device smoke): `MergeOrderScreen` "Byte Merge Mode" chip, per-part pre-flight warning rows, `MergeOrderViewModel.isByteMerge` state. · ref: UX-fix step
- 2026-06-25 · UX · MB / GB unit selector for byte-exact size cap: `SizeUnit` enum, `byteSplitSizeUnit` state, segmented toggle on `SplitConfigScreen` + `SplitConfigScreenTablet`. · ref: MB/GB step
- 2026-06-25 · UX · Decimal input for byte-exact size cap: `byteSizeCapInput: String` state, `parseTargetCapBytes()` / `getByteSizeCapError()` / `isConfigValid()` using `BigDecimal` + `FLOOR` rounding + Long overflow guard; `KeyboardType.Decimal` keyboard. · ref: decimal-input step

## 2026-06-16 — Release v0.0.9 (Loading primitives, Cleanup Patterns DB, OSS Notices, Adaptive Icon)

- 2026-06-16 · Step 1 · Created LoadingArc, PulseDot, ShimmerSkeleton Compose primitives in `ui/components/`. · ref: AI/plans/2026-06-15-v0-0-9.md
- 2026-06-16 · Step 2 · Added adaptive launcher icon (foreground/background layers) + splash screen with `setKeepOnScreenCondition` held on first-run deferred. · ref: Step 2 plan approval
- 2026-06-16 · Step 2b · Fixed first-run dialog flash regression surfaced during Step 2 verification. MainActivity now pre-reads DataStore via `lifecycleScope.launch` before the splash dismisses, and `setKeepOnScreenCondition` holds the splash until both `startupReadyDeferred.isCompleted` AND `preReadFirstRun != null`. Returning users see no first-run flash; fresh installs see the dialog correctly on the first post-splash frame. · ref: Step 2b diagnostic + fix approval
- 2026-06-16 · Step 3 · OSS Notices screen wired to packaged `oss_notices.json` asset; shimmer while loading; tap-to-open licence URL. · ref: Step 3 plan approval
- 2026-06-16 · Step 4 · Room schema v3 to v4: `cleanup_patterns` table seeded with 12 default rules. Migration_3_4 + MigrationTestHelper test. CleanupPatternsViewModel + CRUD + unit tests. Fixed Pattern #7 (removed TRUE/REAL) and Pattern #8 (restricted to dash-prefixed group tags). · ref: Steps 4/4a diagnostic approvals
- 2026-06-16 · Step 4b · Wired LoadingArc into MergeOrderScreen: `verifying` state in MergeOrderViewModel with try/finally guard; closes K-017. · ref: Step 4b approval
- 2026-06-16 · Step 5 · Wired loading primitives into LibraryScreen (shimmer + PulseDot) and FileDetailsScreen (LoadingArc + error card). LibraryViewModel isInitialLoad flag. FileDetailsViewModel UiState refactor. Unit tests for both. · ref: Step 5 approval; verified on M51 (RZ8N90X627R)

## 2026-06-15 — Release v0.0.8 (Settings, Logs, Update check, Folder collision fix)

- 2026-06-15 · 10 steps shipped · Migrated Settings to DataStore, added OutputFolderValidator + unified picker validation, first-run dialog, legacy folder migration, split "Analyzing" UI, fixed SAF folder collision in merger/splitter, added rotating file logger with redaction + log viewer + safe clear, added secure update check (Retrofit + SHA-256 + PackageInstaller). Refs: AI/plans/2026-06-14-v0-0-8.md and step 5/5b/5c/5d/7/8 prompts. Step 5e fixed SplitResultScreen mock data with real PartEntity wiring and removed dead Jobs* scaffolding.

## 2026-06-14 — Release v0.0.7

- 2026-06-14 · 7 · Implemented precise split boundaries, Library retry duplication with new IDs/same URIs verbatim, tablet cap on JobDetailSheet, merge path resolution and disk optimization, and dynamic phase labels. · ref: `AI/plans/2026-06-14-v0-0-7.md`.

## 2026-06-13 — Phase 6 Follow-ups

- 2026-06-13 · 6 · Fixed native JNI saf_close SIGSEGV crash in libffmpegkit.so by staging merge inputs to cache before concat; implemented pre-flight storage check and staged file lifecycle cleanup. · ref: `AI/plans/2026-06-13-merge-stage-then-concat.md`.

## 2026-06-12 — Pre-scaffold (specs)

- 2026-06-12 · 4 · Implemented FFmpeg/FFprobe engine wrappers with LGPL ffmpeg-kit-min, and pure Kotlin CutPlanner. Verified with smoke tests. · ref: `app/src/main/kotlin/com/splitandmerge/mkvslice/engine/`, `AI/ENGINE.md`.
- 2026-06-12 · 3 · Release build v0.0.3 successfully compiled, signed, and GitHub release package prepared. · ref: `app/build.gradle.kts`, `AI/CHANGELOG.md`, `logs/release_20260612_194100.log`.
- 2026-06-12 · 2 · Existing lint blockers fixed; `run-tests.ps1` hardened for local execution; debug APK built, tested, and installed on device. · ref: `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `run-tests.ps1`, `logs/`.
- 2026-06-12 · 2 · Phase 2 Stitch audit completed; canonical screen mapping published in `AI/DESIGN_INDEX.md` and S10 light export reconciled. · ref: `AI/DESIGN_INDEX.md`, `AI/SCREENS.md`, `AI/tasks.md`.

- 2026-12-26 · post-v1 · Full check of the app, 18 one-file fixes and the larger fixes of groups A to D, on branch `fix/app-check-verified`, not released. · ref: T-134 to T-137, `AI/APP_CHECK_2026-12-26.md`.
- 2026-06-12 · 0 · Documentation pack complete (analysis 00–13). · ref: `analysis/`.
- 2026-06-12 · 0 · `ANSWERS.md` finalised (24 Q + 4 clarifications). · ref: `ANSWERS.md`.
- 2026-06-12 · 0 · `STITCH-BRIEF.md` produced (single-file design brief). · ref: `STITCH-BRIEF.md`.
- 2026-06-12 · 0 · Stitch Round 1 generated 17 design files. · ref: `Design/` and the two attached Stitch folders.
- 2026-06-12 · 0 · `STITCH-PROMPT-ROUND2.md` produced for the missing 8 screens. · ref: `STITCH-PROMPT-ROUND2.md`.
- 2026-06-12 · 0 · Stitch Round 2 delivered 19 of 20 variants (mergeorder_light pending). · ref: K-007.
- 2026-06-12 · 0 · `AGENTS.md` written (Android-adapted house rules). · ref: `AGENTS.md`.
- 2026-06-12 · 0 · `TESTING-AGENT.md` + `run-tests.ps1` + `.github/workflows/android-test.yml` written. · ref: `TESTING-AGENT.md`.
- 2026-06-12 · 0 · `MASTER-PROMPT.md` written. · ref: `MASTER-PROMPT.md`.
- 2026-06-12 · 0 · `AI/` skeleton populated (16 docs + plans/). · ref: `AI/`.

---

## How to add a row

```
- YYYY-MM-DD · <phase number> · <one-line title> · ref: <T-IDs / file paths / commit shas>
```

Group rows by date (descending). Newest at the top. Don't fold rows; one
event per line.

## What does NOT go here

- Trivial CI fixes.
- Routine `./gradlew --refresh-dependencies` runs.
- Lint/test green confirmations (those live in `logs/test-reports/`).
- Anything not visible to a future reader trying to understand the
  project's state.
