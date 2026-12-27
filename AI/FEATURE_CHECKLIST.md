# Feature checklist: what must still work after the redesign

Listed on 2026-12-27 from the code and the tests on branch `wip/av1-smooth-seeking` (commit `2818afd`). **This is a list, not a
test report: nothing in it was run or passed for this document.** The two right-hand columns are to be filled in
before any redesign work starts and again after it.

Design: A's layout, with B as a selectable look (`plans/2026-12-27-redesign/`). Nothing is built before the release.

## How to read "Automated test"

- `walkthrough`: a named check in `scripts/ci/app_walkthrough.py`, which drives the real app on an emulator.
- `screen test`: a device test under `app/src/androidTest` that draws or drives a screen. The `ScreenshotTest` ones only draw it, so a row with nothing else counts as manual.
- `unit` / `device`: tests of the logic behind the screen. Rows marked _logic only_ do not show that the screen still
  offers the feature, so **check those by hand after the redesign too**.
- **MANUAL ONLY**: no automated test found.

A test named here covers the row at least in part, not necessarily every word of it. Both designs' looks, and light and
dark, need their own visual check: no test compares appearance. The walkthrough and screen tests find controls by their
words, so they need updating with each redesigned screen; an updated test must still check the same thing.

## Counts

**206 features.** 94 have a test that goes through a screen, 81 have logic tests only, **31 are manual only**.

| Screen | IDs | Features | Screen test | Logic only | Manual only |
|---|---|---|---|---|---|
| Start, permissions, opening from outside | APP | 8 | 4 | 3 | 1 |
| Home / Library | HOME | 20 | 12 | 6 | 2 |
| Job details sheet | JOB | 8 | 4 | 2 | 2 |
| File details | DET | 4 | 1 | 3 | 0 |
| Split setup (normal split) | SPL | 15 | 6 | 9 | 0 |
| Split setup (exact byte copy) | BYTE | 7 | 2 | 4 | 1 |
| Split confirm | CONF | 4 | 2 | 0 | 2 |
| Split several videos | MANY | 7 | 3 | 3 | 1 |
| Progress and job running | PROG | 14 | 10 | 0 | 4 |
| Split result | SRES | 8 | 5 | 2 | 1 |
| Merge: order parts | MRG | 9 | 3 | 4 | 2 |
| Merge: name and folder | MCFG | 5 | 2 | 3 | 0 |
| Merge: outcome and result screen | MRES | 10 | 5 | 3 | 2 |
| Smooth seeking | SMO | 16 | 11 | 4 | 1 |
| Set default tracks | DEF | 14 | 9 | 4 | 1 |
| Rename videos | REN | 17 | 5 | 8 | 4 |
| Settings | SET | 11 | 5 | 4 | 2 |
| Update checker | UPD | 7 | 0 | 6 | 1 |
| Title cleanup patterns | CLN | 11 | 2 | 8 | 1 |
| Diagnostic logs | LOG | 8 | 1 | 5 | 2 |
| Open source notices and Help | OSS | 3 | 2 | 0 | 1 |

## Not features today, so not listed

- The onboarding screen and the cleanup preview, folder collision and picture-subtitle sheets are in the code but never shown.
- There is no rename undo and no way to remove a finished split, merge or smooth job from the list.

## Features

### Start, permissions, opening from outside

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| APP-01 | Open the app for the first time | A dialog asks for a save folder; the app can't be used until one is picked | walkthrough: "first run asks for a folder"<br>walkthrough: "library opens after the folder is chosen"<br>unit: FirstRunCheckerTest "isFirstRun returns true when defaultOutputFolderUri is blank" | both | | |
| APP-02 | Pick an unusable folder in the first-run dialog | A folder problem message; the first-run dialog stays | _logic only_ · unit: OutputFolderValidatorTest "test_insufficientSpace_returnsInsufficientSpaceWithCorrectBytes" | both | | |
| APP-03 | Open the app later | Goes straight to Home, no dialog | _logic only_ · unit: FirstRunCheckerTest "isFirstRun returns false when defaultOutputFolderUri is set" | both | | |
| APP-04 | Start the app on Android 13+ without the notification permission | Android asks whether to allow notifications | **MANUAL ONLY** | both | | |
| APP-05 | Open a video from a file manager or another app, app closed | The video's details open, with Home behind | walkthrough: "open from another app: its video shows, with this app closed" | both | | |
| APP-06 | Open a video from another app while the app is open | The video's details open | walkthrough: "open from another app: its video shows, with this app open" | both | | |
| APP-07 | Upgrade from an older version | Jobs, settings, cleanup rules and the saved folder are kept | _logic only_ · device: Migration_3_4Test "migrate_3_to_4_succeeds_andSeedsBuiltins"<br>device: Migration_6_7Test "migrate_6_to_7_keeps_jobs_and_adds_an_empty_output_address"<br>device: Migration_7_8Test "migrate_7_to_8_keeps_every_track_of_older_jobs"<br>device: Migration_8_9Test "migrate_8_to_9_keeps_older_jobs"<br>unit: FolderUriMigrationTest "migrates legacy folder URI to DataStore when DataStore is blank" | both | | |
| APP-08 | Press Back or a button twice quickly | Only one screen opens or closes | screen test: ScreenNavTest "aSecondPressOnBack_leavesTheScreenBehindIt"<br>screen test: ScreenNavTest "aSecondPressOnAButton_opensTheScreenOnce" | both | | |

### Home / Library

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| HOME-01 | Tap Split and pick one video | File details of that video | walkthrough: "10_split: job finishes"<br>screen test: AppNavigationTest "testOnboardingToLibraryMergeAndSettings" | phone | | |
| HOME-02 | Tap Split and pick several videos | The "Split Several Videos" screen | walkthrough: "several videos: one screen for all of them" | both | | |
| HOME-03 | Tap Merge | The merge list, empty | screen test: AppNavigationTest "testOnboardingToLibraryMergeAndSettings"<br>walkthrough: "merge: has parts to merge" | phone | | |
| HOME-04 | Tap Set defaults | Set Default Tracks start page | screen test: DefaultTracksUiTest "testLibraryScreenThreeTiles" | phone | | |
| HOME-05 | Tap Smooth seeking | Smooth Seeking page | walkthrough: "smooth seeking: the page opens" | phone | | |
| HOME-06 | Tap the gear (phone) or Settings in the side bar (tablet) | Settings | screen test: AppNavigationTest "testOnboardingToLibraryMergeAndSettings" | phone | | |
| HOME-07 | Use the four floating buttons on a tablet (the test tries Split only) | Each opens its flow | walkthrough: "tablet: the button 'New Split' opens a video" | tablet | | |
| HOME-08 | Use the icon row above the list on a tablet (the test tries Split only) | Each icon opens its flow | walkthrough: "tablet: the button 'Split' opens a video" | tablet | | |
| HOME-09 | Look at the job list | Newest first; each row has a type icon, name, date and time, and status (Queued, Running, Done, Failed, Cancelled) | unit: LibraryViewModelTest "testMockJobsAreLoadedOnInit"<br>screen test: LibraryScreenTest "aNewJobShowsOnTopOfALongListOnATablet" | both | | |
| HOME-10 | Watch a running job in the list | The row shows a progress bar that moves | **MANUAL ONLY** | both | | |
| HOME-11 | Open Home with no jobs | Text "No recent jobs. Tap Split or Merge to start." | walkthrough: "tablet: an empty list says how to start"<br>unit: LibraryViewModelTest "test_emptyList_isInitialLoadFalse_emptyState" | both | | |
| HOME-12 | Open Home while jobs are still loading | A loading placeholder, not the empty text | _logic only_ · unit: LibraryViewModelTest "test_init_isInitialLoadTrue" | both | | |
| HOME-13 | Tap a waiting or running job | Its progress screen | _logic only_ · unit: LibraryRowTapTest "waitingJobOpensSoThatItCanBeCancelled" | both | | |
| HOME-14 | Tap a finished split, merge or smooth job | Its result screen | _logic only_ · unit: LibraryRowTapTest "finishedJobsOpenWhatBelongsToTheirType" | both | | |
| HOME-15 | Tap a finished Default Tracks job | Its details sheet | _logic only_ · unit: LibraryRowTapTest "finishedJobsOpenWhatBelongsToTheirType" | both | | |
| HOME-16 | Tap a failed or cancelled job | Its details sheet | walkthrough: "failed job: tapping it opens the details"<br>screen test: LibraryScreenTest "testFailedJobShowsDetailSheetOnTap"<br>unit: LibraryRowTapTest "failedAndCancelledJobsOpenTheirDetails" | both | | |
| HOME-17 | Click a row on a tablet | The right pane shows type, status, created time, error, and a button to open it | walkthrough: "tablet: a failed job opens its details" | tablet | | |
| HOME-18 | Open the app after a change to a video was cut off | "Interrupted Change Detected" asks Rollback or Dismiss | _logic only_ · unit: InterruptedChangeTest "aJobAtWork_isNotTakenForAnInterruptedOne"<br>unit: InterruptedChangeTest "theJournalOfADeletedJob_isRemoved" | both | | |
| HOME-19 | Choose Rollback | The file is put back; a message says so or says why not | _logic only_ · unit: InterruptedChangeTest "aRollbackThatFails_isTold"<br>unit: DefaultTracksEngineTest "testFlagJournalRollbackByteIdentical" | both | | |
| HOME-20 | Choose Dismiss | The question closes and the file is left as it is | **MANUAL ONLY** | both | | |

### Job details sheet

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| JOB-01 | Open a failed job | Name, type, status, when it failed, and the reason in plain words | walkthrough: "failed job: tapping it opens the details"<br>unit: JobErrorMessageTest "a full disk is explained in plain words, also when another error wraps it" | both | | |
| JOB-02 | Tap Show details / Hide details | The technical text is shown or hidden | **MANUAL ONLY** | both | | |
| JOB-03 | Tap Retry | The same job runs again; finished files are left alone | walkthrough: "failed job: Retry makes the parts"<br>unit: LibraryViewModelTest "testRetryRunsTheSameJobAgain"<br>device: JobDaoTest "retryingAMergeKeepsTheSameJobAndItsParts" | both | | |
| JOB-04 | Open a split that has finished parts | "N of M parts are finished" with Resume and Start over | walkthrough: "resume: the job offers it and counts the finished parts"<br>unit: FinishedPartsTextTest "itSaysWhatIsLeftToDo"<br>unit: LibraryViewModelTest "testOnlySplitsWithAFolderOfTheirOwnCanBeResumed" | both | | |
| JOB-05 | Tap Resume | Only the missing parts are made | walkthrough: "resume: the finished parts are not made again"<br>device: SplitMergeRoundTripTest "anInterruptedSplitMakesOnlyTheMissingPart" | both | | |
| JOB-06 | Tap Start over | All parts are made again | _logic only_ · device: JobDaoTest "retryingASplitDropsThePartsOfTheLastRun" | both | | |
| JOB-07 | Tap Delete row | The job leaves the list; files stay | _logic only_ · unit: LibraryViewModelTest "testDeleteJobIntentDeletesRow" | both | | |
| JOB-08 | Open the sheet on a wide tablet | The sheet is at most 600 dp wide | **MANUAL ONLY** | tablet | | |

### File details

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| DET-01 | Pick a video | A loading sign, then container, size, length, resolution | _logic only_ · unit: FileDetailsViewModelTest "test_probeSuccess_setsLoadingFalse_setsDetails"<br>device: EngineSmokeTest "probeReportsExpectedStreams" | both | | |
| DET-02 | Read the track list | Each video, sound and subtitle track with codec, index and language; a cover picture is not the video | _logic only_ · unit: FileDetailsViewModelTest "test_aCoverPictureIsNotTheVideo" | both | | |
| DET-03 | Pick a file that can't be read | "Failed to analyze video" with the reason and Retry | _logic only_ · unit: FileDetailsViewModelTest "test_probeFailure_setsLoadingFalse_setsError" | both | | |
| DET-04 | Tap Configure Split | Split setup for this video, with its real size and length | unit: FileDetailsViewModelTest "test_probeSuccess_sizeAndLengthCanBeReadWithoutASubscriber"<br>walkthrough: "10_split: job finishes" | both | | |

### Split setup (normal split)

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SPL-01 | Choose Parts | A slider for 2 to 50 parts | screen test: PartsSliderTest "everyNumberOfPartsCanBePicked"<br>unit: CutPlannerTest "exactParts_producesPartCountMinusOneCuts" | both | | |
| SPL-02 | Choose Size Cap | A size field in GB (decimals allowed); parts stay under it | _logic only_ · unit: CutPlannerTest "sizeCap_partsStayUnderTheCapAfterSnapping"<br>unit: SizeInputTest "readsWhatPeopleType" | both | | |
| SPL-03 | Choose Both | Parts and a size limit together; the larger number of parts counts | _logic only_ · unit: CutPlannerTest "both_givesAtLeastTheNumberOfPartsThatWasAskedFor"<br>unit: PartEstimateTest "with both, the larger number counts" | both | | |
| SPL-04 | Open setup | The size field starts with the default from Settings | _logic only_ · unit: SplitConfigViewModelTest "parts estimate uses the size limit from Settings" | both | | |
| SPL-05 | Change any setting | The summary updates: parts ("about" with a size limit) and average size | _logic only_ · unit: SplitSummaryTest "with a size limit the number is a guess, and is called one"<br>unit: SplitSummaryTest "several parts are counted with their size" | both | | |
| SPL-06 | Choose settings that give one part | The summary says the video is not split | _logic only_ · unit: SplitSummaryTest "a video that fits in one part is not said to be split" | both | | |
| SPL-07 | See the output name | Filled with the cleaned title; can be edited | unit: TitleCleanerPatternTest "cleans_kantara_url_prefix"<br>walkthrough: "long name: the parts keep the title" | both | | |
| SPL-08 | Type a name with characters Android can't use, or very long | The name is made safe | _logic only_ · unit: SafeNameTest "characters that Android replaces are replaced before the job starts"<br>unit: SafeNameTest "a long name is cut between two letters" | both | | |
| SPL-09 | Tap Choose under Audio and Subtitles | A list with a tick for each sound and subtitle track, by language and format | unit: TrackChoiceTest "sound and subtitles can be chosen, by names that people know"<br>walkthrough: "tracks: only the subtitle that was left out is missing" | both | | |
| SPL-10 | Untick a track | "Kept: ..." says what goes into the parts; the parts lack it | walkthrough: "tracks: only the subtitle that was left out is missing"<br>unit: KeptTracksTextTest "says which tracks go into the parts"<br>device: SplitMergeRoundTripTest "tracksThatWereLeftOutAreNotInTheParts" | both | | |
| SPL-11 | Untick every track of an audio-only file | At least one track stays | _logic only_ · unit: SplitConfigViewModelTest "an audio file keeps at least one track" | both | | |
| SPL-12 | Pick another output folder | The folder name (not an address) is shown and remembered | _logic only_ · unit: SplitConfigViewModelTest "onFolderPicked_validUri_callsValidator_persistsToDataStore_andClearsDialog"<br>unit: FolderNameTest "showsTheFolderAndNotItsAddress" | both | | |
| SPL-13 | Use a folder that is gone, read-only or full | A dialog says why, with "pick again" or Cancel | walkthrough: "tablet: a missing output folder gets a message"<br>unit: SplitConfigViewModelTest "aSavedFolderThatIsGone_isSaidBeforeTheSplitGoesOn"<br>unit: OutputFolderValidatorTest "test_readOnlyPermission_returnsPermissionRevoked" | both | | |
| SPL-14 | Leave folder or name empty, or clear the size | Continue stays off | _logic only_ · unit: SplitConfigViewModelTest "split needs a folder and a name"<br>unit: SplitConfigViewModelTest "an emptied size field gives no estimate and can't be started" | both | | |
| SPL-15 | Use a tablet | Two panes: settings left, summary and Continue right | walkthrough: "tablet: the split goes on when the folder is back" | tablet | | |

### Split setup (exact byte copy)

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| BYTE-01 | Turn on Transport (byte-exact) split | A warning that parts don't play alone; "Both" is not offered (it becomes Size Cap) | walkthrough: "30_byte_split: job finishes" | both | | |
| BYTE-02 | Choose Size Cap, type a size, choose MB or GB | Parts of at most that size, headers included; decimals allowed | walkthrough: "byte split: parts written"<br>unit: SplitConfigViewModelTest "testDecimalByteSizeCapValidationAndConversion"<br>unit: ByteSplitEngineTest "a whole part file stays within the size limit" | both | | |
| BYTE-03 | Switch between MB and GB | The value becomes the same 9 GB default in that unit (9 or 9216) | **MANUAL ONLY** | both | | |
| BYTE-04 | Type a wrong size (empty, signs, 1e5, two dots) | An error under the field; Continue stays off | _logic only_ · unit: SizeInputTest "refusesWhatIsNoSize"<br>unit: SplitConfigViewModelTest "testDecimalByteSizeCapValidationAndConversion" | both | | |
| BYTE-05 | Choose Parts and type a number | Exactly that many parts, not limited to 50 | _logic only_ · unit: ByteSplitEngineTest "testChunkingByParts"<br>unit: ByteSplitEngineTest "testChunkingByPartsGuards" | both | | |
| BYTE-06 | Ask for more than 65535 parts | The summary says so; it can't start | _logic only_ · unit: SplitConfigViewModelTest "moreBytePartsThanAPartFileCanCount_cantBeStarted" | both | | |
| BYTE-07 | Look for the track choice | Not offered; every track is in the parts | _logic only_ · unit: SplitConfigViewModelTest "tracks that were left out are saved with the job, and a byte-exact split keeps them all" | both | | |

### Split confirm

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| CONF-01 | Tap Continue | Name, mode, parts or size, left-out track counts, estimated size and number of files, destination | walkthrough: "10_split: job finishes" | both | | |
| CONF-02 | Read the note | Normal split: cuts at keyframes. Byte split: parts don't play until merged | **MANUAL ONLY** | both | | |
| CONF-03 | Tap Start Lossless Split | One job is queued and its progress shows | walkthrough: "10_split: job finishes"<br>unit: SplitConfigViewModelTest "aSplitStartsAlsoWhenItsScreenIsGoneBeforeTheJobIsStored" | both | | |
| CONF-04 | Go back | Setup with the same choices | **MANUAL ONLY** | both | | |

### Split several videos

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MANY-01 | Open with several videos | Each is read; name (cleaned), size and number of parts shown | walkthrough: "several videos: the button counts them"<br>unit: SplitManyViewModelTest "the texts say what will happen" | both | | |
| MANY-02 | Set mode, parts, size cap and folder | They apply to all videos (no byte split, no track choice) | walkthrough: "several videos: each one has its parts in its own folder" | both | | |
| MANY-03 | Edit one video's name | Used for that video only | **MANUAL ONLY** | both | | |
| MANY-04 | Take a video off the list | It is not split | _logic only_ · unit: SplitManyViewModelTest "a video that was taken off the list is not split" | both | | |
| MANY-05 | Include a file that can't be read | It is marked and skipped | _logic only_ · unit: SplitManyViewModelTest "a file that can't be read is skipped" | both | | |
| MANY-06 | Start with too little space | "Not enough space" with Start anyway or Cancel | _logic only_ · unit: SplitManyViewModelTest "too little space for all of them asks first" | both | | |
| MANY-07 | Tap Split N videos | One job per video in list order; back to Home with the queue | walkthrough: "several videos: the library shows the queue"<br>unit: SplitManyViewModelTest "each video becomes a job, in the order of the list"<br>unit: SplitManyViewModelTest "pressing the button twice adds the videos once" | both | | |

### Progress and job running

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| PROG-01 | Watch a running job | Name, step ("Splitting part 2 of 3"), percent, speed, time left | walkthrough: "resume: the app is killed half-way"<br>unit: JobProgressViewModelTest "the label names the part that is being made"<br>unit: ProgressParserTest "parseLine_extractsTimeAndSpeed" | both | | |
| PROG-02 | Watch the first stage of a split | "Analyzing" with an explanation, no percent | walkthrough: "cancel while reading: the app is reading the video"<br>unit: JobProgressViewModelTest "when phaseHint is Analyzing and jobType is SPLIT and status is RUNNING, state phaseHint is Analyzing and statusMessage matches" | both | | |
| PROG-03 | Watch a merge or smooth seeking job | Its own step text | unit: JobProgressViewModelTest "the label of a merge goes with its percentage"<br>unit: JobProgressViewModelTest "a smooth seeking job says which of its steps it is at"<br>walkthrough: "smooth seeking: the page tells what it is doing" | both | | |
| PROG-04 | Cancel a running job | It stops; unfinished files are removed | walkthrough: "cancel: a running job can be cancelled"<br>screen test: SidewaysPhoneTest "aRunningJobCanBeCancelled" | both | | |
| PROG-05 | Cancel while the video is being read | Stops within 10 seconds; the next job runs | walkthrough: "cancel while reading: the job stops within 10 seconds"<br>walkthrough: "cancel while reading: the next job runs" | both | | |
| PROG-06 | Cancel a waiting job | Removed from the queue; the running job goes on | walkthrough: "cancel: a waiting job can be cancelled"<br>walkthrough: "cancel: the job in front of it goes on" | both | | |
| PROG-07 | Start a second job while one runs | It waits, then runs (one at a time) | walkthrough: "cancel: the job after a cancelled one still runs to its end" | both | | |
| PROG-08 | Close the progress screen (X) | The job goes on in the background | **MANUAL ONLY** | both | | |
| PROG-09 | Turn the screen off during a long job | The job finishes | walkthrough: "screen off: a long split finishes" | both | | |
| PROG-10 | Kill the app during a job, open it again | The job is Failed with "The app was closed before this job was done"; a split can resume | walkthrough: "resume: the split finishes" | both | | |
| PROG-11 | Let Android's 6-hour background limit end the work (Android 15) | The job stops and says why; waiting jobs run when the app is opened | walkthrough: "time limit: the job says why it stopped"<br>walkthrough: "time limit: the waiting job runs once the app is open again" | both | | |
| PROG-12 | Look at the notification | Title by job type, file or step, progress bar, Cancel action; tapping opens the app | **MANUAL ONLY** | both | | |
| PROG-13 | Tap Cancel in the notification | The current job is cancelled | **MANUAL ONLY** | both | | |
| PROG-14 | A job fails or is cancelled while on this screen | "Execution Failed" or "Job Cancelled" and Go Back | **MANUAL ONLY** | both | | |

### Split result

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SRES-01 | Open a finished split | Number of parts and each part's name and size | walkthrough: "10_split: job finishes"<br>unit: SplitResultViewModelTest "test_loadResult_jobExistsWithParts_emitsOutputsList" | both | | |
| SRES-02 | Play the parts / check them | Parts hold every frame once and keep every track | walkthrough: "split: parts hold every frame once"<br>walkthrough: "split: parts keep every track" | both | | |
| SRES-03 | Tap Share on a part | Android's share list; a message if the file is gone | walkthrough: "split result: Share opens something" | both | | |
| SRES-04 | Tap Merge these parts back | The merge list with these parts | walkthrough: "split result: Merge these parts back lists the parts"<br>unit: MergeOrderViewModelTest "test_openedFromASplit_startsWithItsParts" | both | | |
| SRES-05 | Do the same for a split made by an old version | A message says how to add the parts by hand | _logic only_ · unit: MergeOrderViewModelTest "test_openedFromAnOldSplit_saysHowToAddThem" | both | | |
| SRES-06 | Tap Home or Back to Library | Home | **MANUAL ONLY** | both | | |
| SRES-07 | Open a result whose job is gone | "Error Loading Result" | _logic only_ · unit: SplitResultViewModelTest "test_loadResult_jobNotFound_emitsError" | both | | |
| SRES-08 | Open on a phone held sideways | Parts and buttons are reachable | screen test: SidewaysPhoneTest "aSplitResultShowsItsPartsAndButtons" | phone | | |

### Merge: order parts

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MRG-01 | Tap Add Part and pick several files | They are added in number order (part 2 before part 10), no repeats | walkthrough: "merge: has parts to merge"<br>unit: MergeOrderViewModelTest "test_addParts_sortsByNumberAndLeavesOutRepeats"<br>unit: NaturalOrderTest "part2ComesBeforePart10" | both | | |
| MRG-02 | Read each row | Position, name, size, length | **MANUAL ONLY** | both | | |
| MRG-03 | Move a part up or down | The order changes and is used for the merge | _logic only_ · unit: MergeOrderViewModelTest "test_quickChanges_areAllKept" | both | | |
| MRG-04 | Delete a part | It leaves the list | **MANUAL ONLY** | both | | |
| MRG-05 | Add parts that don't match | A warning; wrong items in red; Continue off | _logic only_ · unit: MergeValidatorTest "validate fails for different video resolution"<br>unit: MergeValidatorTest "validate fails for different stream count" | both | | |
| MRG-06 | Wait while parts are checked | "Verifying parts..." / "Checking the parts..." | _logic only_ · unit: MergeOrderViewModelTest "test_addParts_emitsVerifyingTrue_thenFalse_onSuccess" | both | | |
| MRG-07 | Add a full set of byte parts | "Byte Merge Mode, completeness check passed"; order by part number | walkthrough: "31_byte_merge: job finishes"<br>unit: PartModeDetectorTest "testRow1_ValidFullSet" | both | | |
| MRG-08 | Add an incomplete, doubled or mixed set of byte parts | It says what is missing or wrong | _logic only_ · unit: PartModeDetectorTest "testRow2_MissingInteriorPart"<br>unit: PartModeDetectorTest "testRow4_DuplicatePartIndex"<br>unit: PartModeDetectorTest "testRow7_MixedByteAndNormalSelection" | both | | |
| MRG-09 | Open with no parts | Text asking to add parts; Continue off | screen test: AppNavigationTest "testOnboardingToLibraryMergeAndSettings" | both | | |

### Merge: name and folder

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MCFG-01 | Open | A name from the first part and the default folder | unit: MergeConfigViewModelTest "init loads defaultOutputFolderUri from SettingsRepository"<br>walkthrough: "merge: config hides raw storage links" | both | | |
| MCFG-02 | Type a name, then turn the phone | The typed name is kept | _logic only_ · unit: MergeConfigViewModelTest "turningThePhone_keepsTheTypedName" | both | | |
| MCFG-03 | Pick a folder | Checked, shown by name, remembered | _logic only_ · unit: MergeConfigViewModelTest "onFolderPicked_validUri_callsValidator_persistsToDataStore_andClearsDialog" | both | | |
| MCFG-04 | Start with a folder that is gone | Told before a job is made | _logic only_ · unit: MergeConfigViewModelTest "aFolderThatIsGone_isSaidBeforeAJobIsMade" | both | | |
| MCFG-05 | Tap Start Merge (also twice) | One job | walkthrough: "20_merge: job finishes"<br>unit: MergeConfigViewModelTest "startPressedTwice_makesOneJob" | both | | |

### Merge: outcome and result screen

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MRES-01 | Merge normal parts | Every track, frame and second of the original | walkthrough: "merge: every track is kept"<br>walkthrough: "merge: frame count matches"<br>walkthrough: "merge: length matches"<br>device: SplitMergeRoundTripTest "nothingIsLostWhenPartsAreReadInPlace" | both | | |
| MRES-02 | Merge parts that had chapters, fonts, covers, default and forced tracks | They are carried over | _logic only_ · unit: MergePlanTest "chapters move to their place in the merged video and a cut chapter is joined again"<br>unit: MergePlanTest "the command keeps default and forced tracks and leaves covers out"<br>unit: AttachedFilesTest "attached files are numbered after the ones that are already there" | both | | |
| MRES-03 | Merge byte parts | A file identical to the original, with the typed name | walkthrough: "byte merge: identical to the source"<br>unit: TransportMergerTest "the merged file has the chosen name and the original's ending" | both | | |
| MRES-04 | Merge when a file of that name exists | A new name is used; the old file stays | _logic only_ · unit: TransportMergerTest "testMergeKeepsExistingFileWithTheOriginalName" | both | | |
| MRES-05 | Open the result | Name, size, length, container, audio and subtitle track counts, chapters, attachments, time taken | walkthrough: "20_merge: job finishes"<br>unit: MergeResultViewModelTest "the saved address is used first, without searching the folder" | both | | |
| MRES-06 | Tap Play Video | The usual player opens; a message if none or the file is gone | walkthrough: "merge result: Play Video opens something" | both | | |
| MRES-07 | Tap Share File | Android's share list | **MANUAL ONLY** | both | | |
| MRES-08 | Tap Home or Back to Library | Home | **MANUAL ONLY** | both | | |
| MRES-09 | Open after the file was moved | An explanation, not a crash | _logic only_ · unit: MergeResultViewModelTest "a merged file that was moved is explained" | both | | |
| MRES-10 | Open on a short screen or sideways | Details and buttons are reachable | walkthrough: "merge result: a short screen shows the details and the buttons"<br>screen test: SidewaysPhoneTest "aMergeResultShowsItsDetailsAndButtons" | phone | | |

### Smooth seeking

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SMO-01 | Open the page | Explanation, Pick videos, Pick a folder, Start off | walkthrough: "smooth seeking: the page opens" | both | | |
| SMO-02 | Pick videos | Each is looked at and marked Needs it (ticked), Already smooth, or Left out with the reason | walkthrough: "smooth seeking: a slow video is seen as slow"<br>walkthrough: "smooth seeking: a quick video is seen as smooth"<br>walkthrough: "smooth seeking: a file that is no video is left out"<br>unit: SmoothViewModelTest "only videos that need it are chosen at first" | both | | |
| SMO-03 | Pick a folder | All videos in it and its subfolders; a note if none or if some were left out | walkthrough: "smooth seeking: only the slow videos of a folder are chosen" | both | | |
| SMO-04 | Pick the same video twice | Listed once | _logic only_ · unit: SmoothViewModelTest "the same video is not added twice" | both | | |
| SMO-05 | Tick, untick or remove a video | The button counts the chosen ones | screen test: SmoothScreenTest "videosAndTheSizeAreChosenWithATap" | both | | |
| SMO-06 | Choose Smaller, Same size or Better | The note and estimate change; the output follows | screen test: SmoothScreenTest "videosAndTheSizeAreChosenWithATap"<br>unit: EncoderChoiceTest "theUsersChoiceChangesTheSize" | both | | |
| SMO-07 | Read the time estimate | A guess, better after this device has done one | _logic only_ · unit: SmoothResultTest "theTimeGoesWithTheNumberOfPixels" | both | | |
| SMO-08 | Pick an output folder | Shown by name, checked and remembered | **MANUAL ONLY** | both | | |
| SMO-09 | Start with low battery or little space | "Before you start" with Start anyway or Cancel | screen test: SmoothScreenTest "aWarningCanBeOverruledAndTheScreenClosesAfterTheStart"<br>unit: SmoothViewModelTest "too little space asks first" | both | | |
| SMO-10 | Start with a folder that is gone | Told, no job | _logic only_ · unit: SmoothViewModelTest "a folder that is gone stops the start" | both | | |
| SMO-11 | Tap Start | One job per chosen video, in order; back to Home | walkthrough: "smooth seeking, a folder: three new videos"<br>unit: SmoothViewModelTest "each chosen video becomes a job, in the order of the list" | both | | |
| SMO-12 | Play the new copy | A jump point every second; every track, language and name kept; original unchanged | walkthrough: "smooth seeking, one video: job finishes"<br>device: SmoothEncoderTest "theNewVideoHasEveryTrackAndAJumpPointEverySecond"<br>unit: SmoothCommandTest "everyTrackKeepsItsLanguageAndName" | both | | |
| SMO-13 | Use an AV1, phone-upright, HDR or odd-rate video | It is read and keeps its shape and colours, or says why not | _logic only_ · device: SmoothEncoderTest "anAv1VideoIsRead"<br>device: SmoothEncoderTest "aVideoOfAPhoneHeldUprightStaysUpright"<br>unit: EncoderChoiceTest "aFormatThatTheAppCannotReadSaysSo" | both | | |
| SMO-14 | Cancel a smooth seeking job | Nothing is left behind | walkthrough: "smooth seeking: cancel leaves nothing behind"<br>device: SmoothEncoderTest "aCancelledJobLeavesNothingBehind" | both | | |
| SMO-15 | Open its result | "New Video Ready" with the longest jump, Play, Share | walkthrough: "smooth seeking: the result tells the longest jump" | both | | |
| SMO-16 | Use on a phone held sideways | Everything is reachable | screen test: SmoothScreenTest "everythingIsWithinReachOnAPhoneHeldSideways" | phone | | |

### Set default tracks

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| DEF-01 | Tap Select MKV File | The file is read and listed | walkthrough: "defaults.mkv: the change is written" | both | | |
| DEF-02 | Tap Select Folder / Tree | All videos in the folder are scanned (count shown, Cancel) | _logic only_ · unit: DefaultTracksViewModelTest "testStateMachineTransitionsAndCancel" | both | | |
| DEF-03 | Include a file that is not MKV or can't be read | Marked and left out | _logic only_ · unit: DefaultTracksViewModelTest "aFileThatCouldNotBeReadStaysOutOfTheBatch" | both | | |
| DEF-04 | Read the list | Each file shows its audio and subtitle choice and a status pill | screen test: DefaultTracksUiTest "chipShowsCurrentDefaultWhenNoChosenSpec"<br>screen test: DefaultTracksUiTest "chipShowsResolvedAudioAndSub" | both | | |
| DEF-05 | Tick files, Select All, Select None | Only ticked files are changed | screen test: DefaultTracksUiTest "testFileListBatchScreenToggles" | both | | |
| DEF-06 | Open a file | Editor with audio and subtitle tracks, titles, default and forced badges, Keep current, None | screen test: DefaultTracksUiTest "theEditorShowsTheTitleOfATrack"<br>unit: LanguageNormaliserTest "testDoublets" | both | | |
| DEF-07 | Turn on Forced Subtitle | The chosen subtitle is marked forced | screen test: DefaultTracksUiTest "testTrackEditorSubtitleForced"<br>unit: DefaultTracksEngineTest "testEngineForcedSubtitleInsertRepro" | both | | |
| DEF-08 | Confirm or Cancel in the editor; go Back | Confirm keeps the choice; Back keeps a draft | _logic only_ · unit: DefaultTracksViewModelTest "testPerFileEditSpecCapture"<br>unit: DefaultTracksViewModelTest "editorBackKeepsDraftAndReturnsToList" | both | | |
| DEF-09 | Tap Apply to all similar files | Matched by language, then track position; unclear ones need review | screen test: DefaultTracksUiTest "testFileListBatchScreenApplyToSimilarButton"<br>screen test: DefaultTracksUiTest "testOnDeviceMatchScenarios"<br>unit: BatchMatcherTest "testBatchMatcherRegionStrictness" | both | | |
| DEF-10 | Tap Apply changes | Files are changed in place; per-file progress | walkthrough: "defaults.mkv: the change is written"<br>walkthrough: "defaults.mkv: same size, and the video still opens" | both | | |
| DEF-11 | Change a file without spare room (made by this app) | It can still be changed | walkthrough: "no_room.mkv: the change is written"<br>unit: DefaultTracksEngineTest "a file without spare room, such as one that this app made, can be changed" | both | | |
| DEF-12 | Cancel while applying | Stops; a half-done file is restored | _logic only_ · unit: DefaultTracksViewModelTest "testCancelMidApply" | both | | |
| DEF-13 | Read the results | Updated, Already right, Skipped, Failed, Need a look, Not MKV, and the files not changed | screen test: DefaultTracksUiTest "theResultsNameAFileThatNeedsALook"<br>unit: DefaultTracksSummaryTest "every ticked file is counted once" | both | | |
| DEF-14 | Use a tablet | List left, editor right | **MANUAL ONLY** | tablet | | |

### Rename videos

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| REN-01 | Open from Settings > Rename Videos | Select Video Files, Select Directory, Include Subfolders | walkthrough: "Rename Videos opens"<br>screen test: ScreenshotTest "captureRenameSourcePicker" | both | | |
| REN-02 | Pick video files | Preview of old and new names | _logic only_ · unit: RenameRepositoryTest "testScanPickedFiles" | both | | |
| REN-03 | Pick a folder | Its videos are listed with a count while scanning | walkthrough: "rename: the file list and its buttons are on the screen" | both | | |
| REN-04 | Turn on Include Subfolders | Subfolders are scanned too | **MANUAL ONLY** | both | | |
| REN-05 | Scan a very big or deep folder | Stops at 1000 files or 5 levels and says what was left out | _logic only_ · unit: FolderScanNoticeTest "saysWhatWasLeftOut"<br>unit: RenameVideosViewModelApplyTest "test_folderScanSaysWhatItLeftOut" | both | | |
| REN-06 | Open, fold and unfold Cleanup Rules; tick or untick rules, Select All | The new names follow | unit: RenameVideosViewModelApplyTest "test9_secondBatchKeepsCleanupPatternsSelected"<br>walkthrough: "rename: a second folder in one visit is cleaned too" | both | | |
| REN-07 | Add a rule from the preview (regex, label, replacement) | Saved and applied; unticked rules stay unticked | _logic only_ · unit: RenameVideosViewModelApplyTest "test10_newPatternDoesNotTickTheOnesTheUserUnticked" | both | | |
| REN-08 | Tick or untick files, Select All, Select None | The Rename button counts them | _logic only_ · unit: RenameVideosViewModelApplyTest "test_untickingOneOfTwoClashingFiles_letsTheOtherOneThrough" | both | | |
| REN-09 | See a file whose name doesn't change, clashes, is invalid or can't be renamed | A status pill says which | _logic only_ · unit: RenamePlannerTest "test_planner_validation_failures"<br>unit: RenamePlannerTest "test_planner_existing_file_collision_and_case_insensitive" | both | | |
| REN-10 | Turn on Auto-suffix for a clash | A number is added, e.g. (1) | _logic only_ · unit: RenamePlannerTest "test_planner_existing_file_collision_opt_in"<br>unit: RenameVideosViewModelApplyTest "test3_pickedRowCollisionRetriesToSuffix" | both | | |
| REN-11 | Edit one name by hand | Dialog with original and final name; the typed name is used | **MANUAL ONLY** | both | | |
| REN-12 | Tap Cancel on the preview | Back to the start; nothing renamed | **MANUAL ONLY** | both | | |
| REN-13 | Tap Rename | Files are renamed; "Renaming files: N of M" | walkthrough: "rename: the files get their clean names"<br>unit: RenameVideosViewModelApplyTest "test7_countsMixedBatch" | both | | |
| REN-14 | Tap Abort while renaming | It stops; done files stay renamed | _logic only_ · unit: RenameVideosViewModelApplyTest "test6_cancelMidBatch"<br>unit: RenameVideosViewModelApplyTest "test_cancelledRenameStaysCancelled" | both | | |
| REN-15 | Read the results | Succeeded, Failed, Excluded counts and old to new list | **MANUAL ONLY** (the screen is only drawn) · screen test: ScreenshotTest "captureRenameResults" | both | | |
| REN-16 | Rename something the storage refuses | Failed with the reason | _logic only_ · unit: RenameVideosViewModelApplyTest "test8_pickedRowPermissionErrorFailFast" | both | | |
| REN-17 | Use a tablet | Its own two-pane layout | walkthrough: "tablet on its side: rename keeps its page" | tablet | | |

### Settings

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SET-01 | Open Settings | All sections show; folders by name | walkthrough: "settings hides raw storage links"<br>screen test: AppNavigationTest "testOnboardingToLibraryMergeAndSettings" | both | | |
| SET-02 | Choose Follow System, Light or Dark (AMOLED) | The whole app changes at once and stays after a restart | _logic only_ · unit: SettingsRepositoryTest "testDataStorePersistence" | both | | |
| SET-03 | Change the default size threshold (GB) | Used by new splits | _logic only_ · unit: SplitConfigViewModelTest "parts estimate uses the size limit from Settings" | both | | |
| SET-04 | Change the default output folder | Checked and saved; used by split, merge, smooth | _logic only_ · unit: SettingsViewModelTest "onFolderPicked_validUri_callsValidator_persistsAndClearsDialog"<br>unit: SettingsViewModelTest "onFolderPicked_notReachable_setsValidationResult_doesNotPersist" | both | | |
| SET-05 | Switch Safe Mode Copying off or on | Merge copies through temporary files (on) or reads in place (off) | _logic only_ · unit: MergerFastPathTest "test_default_improveReliabilityON_stagesEverything"<br>device: MergerNoStagingTest "testMergeSkipsStagingAndCopyingWhenPathsAreReal" | both | | |
| SET-06 | Switch Keep Screen On during Jobs | The screen stays on while a job runs and the app is shown | **MANUAL ONLY** | both | | |
| SET-07 | Tap Ignore Battery Optimizations | Android's setting opens; the row shows when already exempt | **MANUAL ONLY** | both | | |
| SET-08 | Tap Title Cleanup Patterns | That page | walkthrough: "Title Cleanup Patterns opens" | both | | |
| SET-09 | Tap View diagnostic logs | That page | walkthrough: "View diagnostic logs opens" | both | | |
| SET-10 | Tap Open Source Notices | That page | walkthrough: "Open Source Notices opens" | both | | |
| SET-11 | Tap How to Use / Help | That page | walkthrough: "How to Use / Help opens" | both | | |

### Update checker

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| UPD-01 | Read the current version | "Current Version: v..." | **MANUAL ONLY** (the screen is only drawn) · screen test: ScreenshotTest "captureSettingsScreen" | both | | |
| UPD-02 | Tap Check for updates with nothing new | It says the app is up to date | _logic only_ · unit: UpdateRepositoryTest "test_T1_versionCompare" | both | | |
| UPD-03 | Tap Check for updates with a new version | Version, size in MB, changelog, Download | _logic only_ · screen test: ScreenshotTest "captureSettingsUpdateAvailable"<br>unit: UpdateRepositoryTest "test_T2_manifestParse" | both | | |
| UPD-04 | Tap Download | Progress, then the file is checked (size, SHA-256, signer) | _logic only_ · unit: UpdateRepositoryTest "test_T3_shaVerify"<br>unit: UpdateRepositoryTest "test_T5_signerMismatch" | both | | |
| UPD-05 | Install without permission | Grant Install Permission opens Android's page | _logic only_ · unit: UpdateRepositoryTest "test_T9_needsPermission" | both | | |
| UPD-06 | Tap Install Now; cancel Android's question | Installs; after Cancel it can be pressed again | _logic only_ · unit: UpdateRepositoryTest "test_cancelledInstall_canBePressedAgain" | both | | |
| UPD-07 | Check or download with no network or a bad file | An error message; nothing is installed | _logic only_ · unit: UpdateRepositoryTest "test_T7_errorPaths"<br>unit: UpdateRepositoryTest "test_T6_httpsOnly" | both | | |

### Title cleanup patterns

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| CLN-01 | Open | Built-in and own rules, a sample name and its cleaned result | walkthrough: "Title Cleanup Patterns opens"<br>unit: CleanupPatternsViewModelTest "test_init_observesRepository" | both | | |
| CLN-02 | Type a sample name | The cleaned name updates | _logic only_ · unit: TitleCleanerPatternTest "cleans_baahubali_example" | both | | |
| CLN-03 | Switch a rule off or on | Saved; affects names from then on | _logic only_ · unit: CleanupPatternsViewModelTest "test_togglePattern_callsRepository" | both | | |
| CLN-04 | Add a rule (label, regex, replacement) | Saved; a wrong regex shows an error | _logic only_ · unit: CleanupPatternsViewModelTest "test_addPattern_callsRepository"<br>unit: CleanupPatternsViewModelTest "test_createPattern_replacement_persists" | both | | |
| CLN-05 | Edit a rule, built-in or own | Saved | _logic only_ · unit: CleanupPatternsViewModelTest "test_updatePattern_replacement_persists" | both | | |
| CLN-06 | Delete an own rule (built-in ones have no delete) | Removed | _logic only_ · unit: CleanupPatternsViewModelTest "test_deletePattern_callsRepository"<br>unit: CleanupPatternsViewModelTest "test_deletePattern_builtIn_doesNotCallRepository" | both | | |
| CLN-07 | Menu > Backup Patterns | A JSON file is saved where chosen | _logic only_ · unit: CleanupPatternsViewModelTest "test_backup_roundtrip" | both | | |
| CLN-08 | Menu > Restore Patterns | New rules added, repeats ignored, a summary | _logic only_ · unit: CleanupPatternsViewModelTest "test_restore_deduplication" | both | | |
| CLN-09 | Back up or restore fails | A message at the bottom | **MANUAL ONLY** | both | | |
| CLN-10 | Menu > Reset Built-in Patterns, confirm | Built-in rules as shipped; own rules stay | _logic only_ · unit: CleanupPatternsViewModelTest "test_resetToDefaults_callsRepository" | both | | |
| CLN-11 | Use a tablet | Rules left; sandbox with step-by-step trace right; add form inline | walkthrough: "tablet on its side: cleanup keeps its page" | tablet | | |

### Diagnostic logs

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| LOG-01 | Open | Log files newest first with size and age | walkthrough: "View diagnostic logs opens"<br>unit: LogViewerViewModelTest "loadingFiles_emitsListSortedNewestFirst" | both | | |
| LOG-02 | Select a file | Numbered lines | _logic only_ · unit: LogViewerViewModelTest "selectFile_underOneMB_loadsFullContent" | both | | |
| LOG-03 | Open a file over 1 MB; tap Load Full | Last 500 KB first, then all | _logic only_ · unit: LogViewerViewModelTest "selectFile_overOneMB_loadsLast500KB_setsTruncatedTrue"<br>unit: LogViewerViewModelTest "loadFull_clearsTruncated_loadsFullContent" | both | | |
| LOG-04 | Tap Share | The log is offered to other apps | **MANUAL ONLY** | both | | |
| LOG-05 | Menu > Clear all logs, confirm | Old logs deleted, today's emptied | _logic only_ · unit: LogViewerViewModelTest "clearAllLogs_deletesOnlyAppLogsNotOtherFiles" | both | | |
| LOG-06 | Open with no logs | A text saying when logs are written | **MANUAL ONLY** | both | | |
| LOG-07 | Wait 7 days | Older logs are removed | _logic only_ · unit: LogPurgerTest "purges old log files and preserves new log files" | both | | |
| LOG-08 | Read a log | No file addresses in it | _logic only_ · unit: UriRedactorTest "redacts different URI schemes" | both | | |

### Open source notices and Help

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| OSS-01 | Open notices | Each library with publisher and licence | walkthrough: "Open Source Notices opens"<br>unit: OssNoticesViewModelTest "test_init_loadsFromAsset_emitsNotices" | both | | |
| OSS-02 | Tap a library | Its licence opens in the browser | **MANUAL ONLY** | both | | |
| OSS-03 | Open Help | Guides with pictures for the main tasks; scrolls | walkthrough: "How to Use / Help opens"<br>screen test: ScreenshotTest "captureHelpScreen" | both | | |
