# Feature checklist: what must still work after the redesign

Listed on 2026-12-27 from the code and the tests on branch `wip/av1-smooth-seeking` (commit `2818afd`). **This is a list, not a
test report by itself: read the two right-hand columns.**

- **Before redesign** is version 0.0.18, from Android Tests run 52118458492 (2026-12-27): 555 unit tests, 88 device
  tests and 13 checks on Android 15 passed. The walkthrough on Android 14 had 108 checks passed and 1 failed: on a tablet
  with its data cleared, Android's question about notifications covered the first-run page, so the walk stopped there.
  "passed" means that the tests named in the row passed. "logic tests passed" means that only the logic was tested.
  "read in code, not run" means exactly that.
- **After redesign** is filled in at the end, from a run of the new app.

Design: A's layout, with B as a selectable look (`plans/2026-12-27-redesign/`). Built on branch `redesign/build`.

## How to read "Automated test"

- `walkthrough`: a named check in `scripts/ci/app_walkthrough.py`, which drives the real app on an emulator.
- `screen test`: a device test under `app/src/androidTest` that drives a screen. `EveryButtonTest` presses the buttons of every screen in both designs, with made-up data behind them.
- `pictures`: `LooksScreenshotTest` draws the screen in both designs, light and dark. The pictures were looked at, nothing was pressed.
- `unit` / `device`: tests of the logic behind the screen. Rows marked _logic only_ do not show that the screen still
  offers the feature, so **check those by hand after the redesign too**.
- **no automated test**: nothing runs it. The "after" column says so too.

A test named here covers the row at least in part, not necessarily every word of it. Both designs' looks, and light and
dark, need their own visual check: no test compares appearance. The walkthrough and screen tests find controls by their
words, so they need updating with each redesigned screen; an updated test must still check the same thing.

## Counts

**292 features.** The first list had 206. 73 small ones were added from the code of 0.0.18 on 2026-12-27, and what the owner asked for or approved that day: Jobs filters, Clear finished, Open folder,
progress of its own in each design, design and colour, the tour, guides for both designs.

What the "after" column says, per screen:

| Screen | IDs | Features | Passed on a screen | Logic passed | Pictures only | Not run, or failed |
|---|---|---|---|---|---|---|
| Start, permissions, opening from outside | APP | 14 | 5 | 3 | 0 | 6 |
| Home / Library | HOME | 28 | 17 | 6 | 2 | 3 |
| Job details sheet | JOB | 10 | 7 | 2 | 0 | 1 |
| File details | DET | 7 | 1 | 6 | 0 | 0 |
| Split setup (normal split) | SPL | 23 | 7 | 15 | 1 | 0 |
| Split setup (exact byte copy) | BYTE | 9 | 3 | 6 | 0 | 0 |
| Split confirm | CONF | 6 | 3 | 1 | 0 | 2 |
| Split several videos | MANY | 11 | 4 | 6 | 0 | 1 |
| Progress and job running | PROG | 20 | 16 | 1 | 0 | 3 |
| Split result | SRES | 10 | 6 | 3 | 0 | 1 |
| Merge: order parts | MRG | 12 | 6 | 6 | 0 | 0 |
| Merge: name and folder | MCFG | 6 | 2 | 3 | 0 | 1 |
| Merge: outcome and result screen | MRES | 12 | 6 | 3 | 2 | 1 |
| Smooth seeking | SMO | 26 | 15 | 6 | 3 | 2 |
| Set default tracks | DEF | 20 | 11 | 6 | 2 | 1 |
| Rename videos | REN | 24 | 11 | 10 | 1 | 2 |
| Settings | SET | 16 | 9 | 5 | 0 | 2 |
| Update checker | UPD | 8 | 2 | 6 | 0 | 0 |
| Title cleanup patterns | CLN | 14 | 3 | 9 | 0 | 2 |
| Diagnostic logs | LOG | 11 | 3 | 7 | 1 | 0 |
| Open source notices and Help | OSS | 5 | 5 | 0 | 0 | 0 |
| **All** | | **292** | **142** | **110** | **12** | **28** |

## Not features today, so not listed

- The old onboarding screen and the cleanup preview, folder collision and picture-subtitle sheets were in the code of 0.0.18 but never shown. They are deleted; the tour (APP-14) is new.
- There is no rename undo.

## Features

### Start, permissions, opening from outside

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| APP-01 | Open the app for the first time | A dialog asks for a save folder; the app can't be used until one is picked | walkthrough: "first run asks for a folder"<br>walkthrough: "library opens after the folder is chosen"<br>unit: FirstRunCheckerTest "isFirstRun returns true when defaultOutputFolderUri is blank" | both | passed | passed |
| APP-02 | Pick an unusable folder in the first-run dialog | A folder problem message; the first-run dialog stays | _logic only_ · unit: OutputFolderValidatorTest "test_insufficientSpace_returnsInsufficientSpaceWithCorrectBytes" | both | logic tests passed | logic tests passed |
| APP-03 | Open the app later | Goes straight to Home, no dialog | _logic only_ · unit: FirstRunCheckerTest "isFirstRun returns false when defaultOutputFolderUri is set" | both | logic tests passed | logic tests passed |
| APP-04 | Start the app on Android 13+ without the notification permission | Android asks whether to allow notifications | walkthrough: "first start: Android asks about notifications" | both | read in code, not run | passed |
| APP-05 | Open a video from a file manager or another app, app closed | The video's details open, with Home behind | walkthrough: "open from another app: its video shows, with this app closed" | both | passed | passed |
| APP-06 | Open a video from another app while the app is open | The video's details open | walkthrough: "open from another app: its video shows, with this app open" | both | passed | passed |
| APP-07 | Upgrade from an older version | Jobs, settings, cleanup rules and the saved folder are kept | _logic only_ · device: Migration_3_4Test "migrate_3_to_4_succeeds_andSeedsBuiltins"<br>device: Migration_6_7Test "migrate_6_to_7_keeps_jobs_and_adds_an_empty_output_address"<br>device: Migration_7_8Test "migrate_7_to_8_keeps_every_track_of_older_jobs"<br>device: Migration_8_9Test "migrate_8_to_9_keeps_older_jobs"<br>unit: FolderUriMigrationTest "migrates legacy folder URI to DataStore when DataStore is blank" | both | logic tests passed | logic tests passed |
| APP-08 | Press Back or a button twice quickly | Only one screen opens or closes | screen test: ScreenNavTest "aSecondPressOnBack_leavesTheScreenBehindIt"<br>screen test: ScreenNavTest "aSecondPressOnAButton_opensTheScreenOnce" | both | passed | passed |
| APP-09 | Start the app after it was closed during jobs | Start picture stays until the clean-up is done; waiting jobs go on | walkthrough: "closed during jobs: the waiting job goes on at the next start"<br>walkthrough: "closed during jobs: the job that was stopped says so" | both | read in code, not run | passed |
| APP-10 | First folder with under 1 GB free | Not accepted, with the reason | screen test: EveryButtonTest "aFolderWithoutRoomIsRefusedWithTheReason"<br>unit: OutputFolderValidatorTest "test_firstFolderWithUnderOneGigabyteFree_isNotAccepted" | both | read in code, not run | passed |
| APP-11 | Turn the device, or come back from recent apps, after opening a video from another app | The video does not open a second time | walkthrough: "opened from another app: the page stays when the phone is turned"<br>walkthrough: "opened from another app: one step back is Home, so it opened once"<br>walkthrough: "opened from another app: it doesn't come back when the phone is turned" | both | read in code, not run | passed |
| APP-12 | Switch light and dark | Status bar icons stay readable | walkthrough: "Light: the icons of the status bar fit"<br>walkthrough: "Dark: the icons of the status bar fit" | both | read in code, not run | passed |
| APP-13 | Everything the app says for a moment (play, share, put back, back up, stop) | Same messages, or clearer ones | unit: MomentMessagesTest "playing and sharing say when no app can do it"<br>unit: MomentMessagesTest "playing says when the video is gone or can't be opened"<br>unit: MomentMessagesTest "opening a folder says when it can't be done"<br>screen test: EveryButtonTest "rulesSayWhatWentWrongAndWhenNothingIsLeft"<br>screen test: EveryButtonTest "aJobThatWontStopIsToldAfterSomeSeconds" | both | read in code, not run | passed |
| APP-14 | Open the app for the first time | A tour of three pages, with Next, Back and Skip; the last page has design, colour, and light or dark; then the question for a folder (APP-01) | screen test: EveryButtonTest "theTourCanBeReadOrSkipped"<br>walkthrough: "tour: opens on the first start, and can be skipped"<br>walkthrough: "tour: asks for design, colour, and light or dark"<br>pictures: LooksScreenshotTest "tourOnATablet" | both | new, asked for on 2026-12-27 | passed |

### Home / Library

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| HOME-01 | Tap Split and pick one video | File details of that video | walkthrough: "10_split: job finishes"<br>screen test: AppNavigationTest "fromHomeToMergeAndSettings" | phone | passed | passed |
| HOME-02 | Tap Split and pick several videos | The "Split Several Videos" screen | walkthrough: "several videos: one screen for all of them" | both | passed | passed |
| HOME-03 | Tap Merge | The merge list, empty | screen test: AppNavigationTest "fromHomeToMergeAndSettings"<br>walkthrough: "merge: has parts to merge" | phone | passed | passed |
| HOME-04 | Tap Set defaults | Set Default Tracks start page | screen test: DefaultTracksUiTest "testLibraryScreenThreeTiles" | phone | passed | passed |
| HOME-05 | Tap Smooth seeking | Smooth Seeking page | walkthrough: "smooth seeking: the page opens" | phone | passed | passed |
| HOME-06 | Tap the gear (phone) or Settings in the side bar (tablet) | Settings | screen test: AppNavigationTest "fromHomeToMergeAndSettings" | phone | passed | passed |
| HOME-07 | Use the four floating buttons on a tablet (the test tries Split only) | Each opens its flow | walkthrough: "tablet: the button 'New Split' opens a video" | tablet | passed | passed |
| HOME-08 | Use the icon row above the list on a tablet (the test tries Split only) | Each icon opens its flow | walkthrough: "tablet: the button 'Split' opens a video" | tablet | passed | passed |
| HOME-09 | Look at the job list | Newest first; each row has a type icon, name, date and time, and status (Queued, Running, Done, Failed, Cancelled) | unit: LibraryViewModelTest "testMockJobsAreLoadedOnInit"<br>screen test: LibraryScreenTest "aNewJobShowsOnTopOfALongListOnATablet" | both | passed | passed |
| HOME-10 | Watch a running job in the list | The row shows a progress bar that moves | pictures: LooksScreenshotTest "homeOnAPhone" | both | read in code, not run | seen in pictures |
| HOME-11 | Open Home with no jobs | Text "No recent jobs. Tap Split or Merge to start." | walkthrough: "tablet: an empty list says how to start"<br>unit: LibraryViewModelTest "test_emptyList_isInitialLoadFalse_emptyState" | both | passed | passed |
| HOME-12 | Open Home while jobs are still loading | A loading placeholder, not the empty text | _logic only_ · unit: LibraryViewModelTest "test_init_isInitialLoadTrue" | both | logic tests passed | logic tests passed |
| HOME-13 | Tap a waiting or running job | Its progress screen | _logic only_ · unit: LibraryRowTapTest "waitingJobOpensSoThatItCanBeCancelled" | both | logic tests passed | logic tests passed |
| HOME-14 | Tap a finished split, merge or smooth job | Its result screen | _logic only_ · unit: LibraryRowTapTest "finishedJobsOpenWhatBelongsToTheirType" | both | logic tests passed | logic tests passed |
| HOME-15 | Tap a finished Default Tracks job | Its details sheet | _logic only_ · unit: LibraryRowTapTest "finishedJobsOpenWhatBelongsToTheirType" | both | logic tests passed | logic tests passed |
| HOME-16 | Tap a failed or cancelled job | Its details sheet | walkthrough: "failed job: tapping it opens the details"<br>screen test: LibraryScreenTest "testFailedJobShowsDetailSheetOnTap"<br>unit: LibraryRowTapTest "failedAndCancelledJobsOpenTheirDetails" | both | passed | passed |
| HOME-17 | Click a row on a tablet | The right pane shows type, status, created time, error, and a button to open it | walkthrough: "tablet: a failed job opens its details" | tablet | passed | passed |
| HOME-18 | Open the app after a change to a video was cut off | "Interrupted Change Detected" asks Rollback or Dismiss | _logic only_ · unit: InterruptedChangeTest "aJobAtWork_isNotTakenForAnInterruptedOne"<br>unit: InterruptedChangeTest "theJournalOfADeletedJob_isRemoved" | both | logic tests passed | logic tests passed |
| HOME-19 | Choose Rollback | The file is put back; a message says so or says why not | _logic only_ · unit: InterruptedChangeTest "aRollbackThatFails_isTold"<br>unit: DefaultTracksEngineTest "testFlagJournalRollbackByteIdentical" | both | logic tests passed | logic tests passed |
| HOME-20 | Choose Dismiss | The question closes and the file is left as it is | screen test: EveryButtonTest "anInterruptedChangeCanBeLeftAsItIs"<br>unit: InterruptedChangeTest "severalChanges_areAskedAboutOneAtATime_andDismissLeavesTheVideoAlone" | both | read in code, not run | passed |
| HOME-21 | Side bar's Home on a tablet | Clears the chosen job | screen test: EveryButtonTest "homeInTheSideBarOfATabletClosesTheChosenJob" | both | read in code, not run | passed |
| HOME-22 | Nothing chosen on a tablet | "Select a job from the list to view details" | pictures: LooksScreenshotTest "homeOnATablet" | both | read in code, not run | seen in pictures |
| HOME-23 | Several cut-off changes | Asked one at a time, only while no job runs | screen test: EveryButtonTest "anInterruptedChangeCanBeLeftAsItIs"<br>unit: InterruptedChangeTest "severalChanges_areAskedAboutOneAtATime_andDismissLeavesTheVideoAlone"<br>unit: InterruptedChangeTest "aJobAtWork_isNotTakenForAnInterruptedOne" | both | read in code, not run | passed |
| HOME-24 | Jobs tab: All, Running, Done, Failed, Cancelled | Only those jobs show | screen test: EveryButtonTest "jobsAreFilteredAndCleared"<br>unit: JobTextTest "everyJobIsFoundUnderOneFilterBesidesAll" | both | new, approved on 2026-12-27 | passed |
| HOME-25 | Jobs tab: "Clear finished" | Asks first, then takes finished jobs off the list; the videos stay | screen test: EveryButtonTest "jobsAreFilteredAndCleared"<br>unit: LibraryViewModelTest "clearFinishedOnlyTakesFinishedJobsOffTheList" | both | new, approved on 2026-12-27 | passed |
| HOME-26 | Jobs tab: press and hold a job, or menu, "Select jobs" | Jobs get a tick box; a tap ticks or unticks; the title counts them; "Select all", "Select none" and Close; only shown jobs count | screen test: EveryButtonTest "severalJobsAreCancelledOrDeletedTogether"<br>pictures: LooksScreenshotTest "selectedJobsOnAPhone", "selectedJobsOnATablet" | both | new, asked for by the owner on 2026-12-28 | passed |
| HOME-27 | Jobs tab: "Cancel" for several jobs | Asks first; the ones that run or wait stop, with none of them starting in between, and stay in the list as Cancelled | screen test: EveryButtonTest "severalJobsAreCancelledOrDeletedTogether"<br>unit: LibraryViewModelTest "severalJobsAreCancelledWithOneRequest"<br>walkthrough: "several jobs: all three are cancelled, and none of them ran in between" | both | new, asked for by the owner on 2026-12-28 | FAILED: several jobs: all three are cancelled, and none of them ran in between |
| HOME-28 | Jobs tab: "Delete" for several jobs | Asks first; the ones that ended leave the list, videos and finished parts stay; a job that runs or waits stays until it is cancelled | screen test: EveryButtonTest "severalJobsAreCancelledOrDeletedTogether"<br>device: JobDaoTest "deletingSeveralJobsLeavesTheOnesAtWorkAndTheRest"<br>unit: LibraryViewModelTest "severalJobsAreDeletedInOneGoAndNoFileIsTouched"<br>walkthrough: "several jobs: every video and finished part is still there" | both | new, asked for by the owner on 2026-12-28 | passed |

### Job details sheet

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| JOB-01 | Open a failed job | Name, type, status, when it failed, and the reason in plain words | walkthrough: "failed job: tapping it opens the details"<br>unit: JobErrorMessageTest "a full disk is explained in plain words, also when another error wraps it" | both | passed | passed |
| JOB-02 | Tap Show details / Hide details | The technical text is shown or hidden | screen test: EveryButtonTest "aFailedSplitCanBeResumedStartedOverAndDeleted" | both | read in code, not run | passed |
| JOB-03 | Tap Retry | The same job runs again; finished files are left alone | walkthrough: "failed job: Retry makes the parts"<br>unit: LibraryViewModelTest "testRetryRunsTheSameJobAgain"<br>device: JobDaoTest "retryingAMergeKeepsTheSameJobAndItsParts" | both | passed | passed |
| JOB-04 | Open a split that has finished parts | "N of M parts are finished" with Resume and Start over | walkthrough: "resume: the job offers it and counts the finished parts"<br>unit: FinishedPartsTextTest "itSaysWhatIsLeftToDo"<br>unit: LibraryViewModelTest "testOnlySplitsWithAFolderOfTheirOwnCanBeResumed" | both | passed | passed |
| JOB-05 | Tap Resume | Only the missing parts are made | walkthrough: "resume: the finished parts are not made again"<br>device: SplitMergeRoundTripTest "anInterruptedSplitMakesOnlyTheMissingPart" | both | passed | passed |
| JOB-06 | Tap Start over | All parts are made again | _logic only_ · device: JobDaoTest "retryingASplitDropsThePartsOfTheLastRun" | both | logic tests passed | logic tests passed |
| JOB-07 | Tap Delete row | The job leaves the list; files stay | _logic only_ · unit: LibraryViewModelTest "testDeleteJobIntentDeletesRow" | both | logic tests passed | logic tests passed |
| JOB-08 | Open the sheet on a wide tablet | The sheet is at most 600 dp wide | walkthrough: "tablet: a sheet is at most 600 dp wide, in the middle" | tablet | read in code, not run | passed |
| JOB-09 | Time line on the sheet | "Finished at", "Failed at" or "Cancelled at" | screen test: EveryButtonTest "aFailedSplitCanBeResumedStartedOverAndDeleted"<br>pictures: LooksScreenshotTest "jobDetailsOnAPhone" | both | read in code, not run | passed |
| JOB-10 | Sheet of a finished job | Only the delete button; the sheet opens at full height | screen test: EveryButtonTest "otherJobsHaveTheirOwnButtons" | both | read in code, not run | passed |

### File details

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| DET-01 | Pick a video | A loading sign, then container, size, length, resolution | _logic only_ · unit: FileDetailsViewModelTest "test_probeSuccess_setsLoadingFalse_setsDetails"<br>device: EngineSmokeTest "probeReportsExpectedStreams" | both | logic tests passed | logic tests passed |
| DET-02 | Read the track list | Each video, sound and subtitle track with codec, index and language; a cover picture is not the video | _logic only_ · unit: FileDetailsViewModelTest "test_aCoverPictureIsNotTheVideo" | both | logic tests passed | logic tests passed |
| DET-03 | Pick a file that can't be read | "Failed to analyze video" with the reason and Retry | _logic only_ · unit: FileDetailsViewModelTest "test_probeFailure_setsLoadingFalse_setsError" | both | logic tests passed | logic tests passed |
| DET-04 | Tap Configure Split | Split setup for this video, with its real size and length | unit: VideoTextTest "the line about a video has its size, length, picture and tracks"<br>walkthrough: "10_split: job finishes" | both | passed | passed |
| DET-05 | Covers, attachments and other streams | Listed too, with number, channels and profile | unit: VideoTextTest "every track keeps its number, codec, channels, profile and flags"<br>pictures: LooksScreenshotTest "videoDetailsOnAPhone" | both | read in code, not run | logic tests passed, seen in pictures |
| DET-06 | Unknown size or picture size | "Unknown" | unit: FileSizeTest "each size is shown in a unit that says something" | both | read in code, not run | logic tests passed |
| DET-07 | While reading | The split button waits | unit: SplitConfigViewModelTest "nothing starts while the video is still being read" | both | read in code, not run | logic tests passed |

### Split setup (normal split)

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SPL-01 | Choose Parts | A slider for 2 to 50 parts | screen test: EveryButtonTest "everyChoiceOfASplit"<br>unit: CutPlannerTest "exactParts_producesPartCountMinusOneCuts" | both | passed | passed |
| SPL-02 | Choose Size Cap | A size field in GB (decimals allowed); parts stay under it | _logic only_ · unit: CutPlannerTest "sizeCap_partsStayUnderTheCapAfterSnapping"<br>unit: SizeInputTest "readsWhatPeopleType" | both | logic tests passed | logic tests passed |
| SPL-03 | Choose Both | Parts and a size limit together; the larger number of parts counts | _logic only_ · unit: CutPlannerTest "both_givesAtLeastTheNumberOfPartsThatWasAskedFor"<br>unit: PartEstimateTest "with both, the larger number counts" | both | logic tests passed | logic tests passed |
| SPL-04 | Open setup | The size field starts with the default from Settings | _logic only_ · unit: SplitConfigViewModelTest "parts estimate uses the size limit from Settings" | both | logic tests passed | logic tests passed |
| SPL-05 | Change any setting | The summary updates: parts ("about" with a size limit) and average size | _logic only_ · unit: SplitSummaryTest "with a size limit the number is a guess, and is called one"<br>unit: SplitSummaryTest "several parts are counted with their size" | both | logic tests passed | logic tests passed |
| SPL-06 | Choose settings that give one part | The summary says the video is not split | _logic only_ · unit: SplitSummaryTest "a video that fits in one part is not said to be split" | both | logic tests passed | logic tests passed |
| SPL-07 | See the output name | Filled with the cleaned title; can be edited | unit: TitleCleanerPatternTest "cleans_kantara_url_prefix"<br>walkthrough: "long name: the parts keep the title" | both | passed | passed |
| SPL-08 | Type a name with characters Android can't use, or very long | The name is made safe | _logic only_ · unit: SafeNameTest "characters that Android replaces are replaced before the job starts"<br>unit: SafeNameTest "a long name is cut between two letters" | both | logic tests passed | logic tests passed |
| SPL-09 | Tap Choose under Audio and Subtitles | A list with a tick for each sound and subtitle track, by language and format | unit: TrackChoiceTest "sound and subtitles can be chosen, by names that people know"<br>walkthrough: "tracks: only the subtitle that was left out is missing" | both | passed | passed |
| SPL-10 | Untick a track | "Kept: ..." says what goes into the parts; the parts lack it | walkthrough: "tracks: only the subtitle that was left out is missing"<br>unit: KeptTracksTextTest "says which tracks go into the parts"<br>device: SplitMergeRoundTripTest "tracksThatWereLeftOutAreNotInTheParts" | both | passed | passed |
| SPL-11 | Untick every track of an audio-only file | At least one track stays | _logic only_ · unit: SplitConfigViewModelTest "an audio file keeps at least one track" | both | logic tests passed | logic tests passed |
| SPL-12 | Pick another output folder | The folder name (not an address) is shown and remembered | _logic only_ · unit: SplitConfigViewModelTest "onFolderPicked_validUri_callsValidator_persistsToDataStore_andClearsDialog"<br>unit: FolderNameTest "showsTheFolderAndNotItsAddress" | both | logic tests passed | logic tests passed |
| SPL-13 | Use a folder that is gone, read-only or full | A dialog says why, with "pick again" or Cancel | walkthrough: "tablet: a missing output folder gets a message"<br>unit: SplitConfigViewModelTest "aSavedFolderThatIsGone_isSaidBeforeTheSplitGoesOn"<br>unit: OutputFolderValidatorTest "test_readOnlyPermission_returnsPermissionRevoked" | both | passed | passed |
| SPL-14 | Leave folder or name empty, or clear the size | Continue stays off | _logic only_ · unit: SplitConfigViewModelTest "split needs a folder and a name"<br>unit: SplitConfigViewModelTest "an emptied size field gives no estimate and can't be started" | both | logic tests passed | logic tests passed |
| SPL-15 | Use a tablet | Two panes: settings left, summary and Continue right | walkthrough: "tablet: the split goes on when the folder is back" | tablet | passed | passed |
| SPL-16 | Open setup | Starts as "Both": 3 parts and the size limit from Settings (9 GB) | unit: SplitConfigViewModelTest "parts estimate uses the size limit from Settings" | both | read in code, not run | logic tests passed |
| SPL-17 | Type a comma in a size | Works as a decimal point | unit: SizeInputTest "readsWhatPeopleType" | both | read in code, not run | logic tests passed |
| SPL-18 | Untick the last track | "Keep at least one track." | unit: SplitConfigViewModelTest "an audio file keeps at least one track" | both | read in code, not run | logic tests passed |
| SPL-19 | Closed track row | "All tracks are kept" or "Kept: 1 of 2 audio, ..." | pictures: LooksScreenshotTest "splitOnAPhone"<br>unit: KeptTracksTextTest "says which tracks go into the parts" | both | read in code, not run | logic tests passed, seen in pictures |
| SPL-20 | Note under the track list | A track without a tick is left out of the parts; the original keeps it | pictures: LooksScreenshotTest "tracksOnAPhone" | both | read in code, not run | seen in pictures |
| SPL-21 | Video whose tracks can't be read | No track row, the split still works | screen test: EveryButtonTest "aVideoThatCantBeReadCanBeTriedAgain"<br>unit: SplitConfigViewModelTest "a video that can't be read says why, and can be read again" | both | read in code, not run | passed |
| SPL-22 | Change the folder in Settings | Setup follows | unit: SplitConfigViewModelTest "init loads defaultOutputFolderUri from SettingsRepository" | both | read in code, not run | logic tests passed |
| SPL-23 | Folder fails between choosing and starting | Checked again on Continue | unit: SplitConfigViewModelTest "aSavedFolderThatIsGone_isSaidBeforeTheSplitGoesOn" | both | read in code, not run | logic tests passed |

### Split setup (exact byte copy)

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| BYTE-01 | Turn on Transport (byte-exact) split | A warning that parts don't play alone; "Both" is not offered (it becomes Size Cap) | walkthrough: "30_byte_split: job finishes" | both | passed | passed |
| BYTE-02 | Choose Size Cap, type a size, choose MB or GB | Parts of at most that size, headers included; decimals allowed | walkthrough: "byte split: parts written"<br>unit: SplitConfigViewModelTest "testDecimalByteSizeCapValidationAndConversion"<br>unit: ByteSplitEngineTest "a whole part file stays within the size limit" | both | passed | passed |
| BYTE-03 | Switch between MB and GB | The value becomes the same 9 GB default in that unit (9 or 9216) | screen test: EveryButtonTest "everyChoiceOfAnExactByteCopy" | both | read in code, not run | passed |
| BYTE-04 | Type a wrong size (empty, signs, 1e5, two dots) | An error under the field; Continue stays off | _logic only_ · unit: SizeInputTest "refusesWhatIsNoSize"<br>unit: SplitConfigViewModelTest "testDecimalByteSizeCapValidationAndConversion" | both | logic tests passed | logic tests passed |
| BYTE-05 | Choose Parts and type a number | Exactly that many parts, not limited to 50 | _logic only_ · unit: ByteSplitEngineTest "testChunkingByParts"<br>unit: ByteSplitEngineTest "testChunkingByPartsGuards" | both | logic tests passed | logic tests passed |
| BYTE-06 | Ask for more than 65535 parts | The summary says so; it can't start | _logic only_ · unit: SplitConfigViewModelTest "moreBytePartsThanAPartFileCanCount_cantBeStarted" | both | logic tests passed | logic tests passed |
| BYTE-07 | Look for the track choice | Not offered; every track is in the parts | _logic only_ · unit: SplitConfigViewModelTest "tracks that were left out are saved with the job, and a byte-exact split keeps them all" | both | logic tests passed | logic tests passed |
| BYTE-08 | Wrong size, each kind | Its own message: empty, sign, 1e5, not a number, zero, too large | unit: SizeInputTest "refusesWhatIsNoSize"<br>unit: SplitConfigViewModelTest "testDecimalByteSizeCapValidationAndConversion" | both | read in code, not run | logic tests passed |
| BYTE-09 | Turn exact copy off again | Parts go back into 2 to 50; "Both" is offered again | unit: SplitConfigViewModelTest "aTypedNumberOfPartsThatTheSliderDoesNotHave_isBroughtIntoItsRange" | both | read in code, not run | logic tests passed |

### Split confirm

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| CONF-01 | Tap Continue | Name, mode, parts or size, left-out track counts, estimated size and number of files, destination | walkthrough: "10_split: job finishes" | both | passed | passed |
| CONF-02 | Read the note | Normal split: cuts at keyframes. Byte split: parts don't play until merged | screen test: EveryButtonTest "everyChoiceOfAnExactByteCopy"<br>pictures: LooksScreenshotTest "splitReviewOnAPhone" | both | read in code, not run | passed |
| CONF-03 | Tap Start Lossless Split | One job is queued and its progress shows | walkthrough: "10_split: job finishes"<br>unit: SplitConfigViewModelTest "aSplitStartsAlsoWhenItsScreenIsGoneBeforeTheJobIsStored" | both | passed | passed |
| CONF-04 | Go back | Setup with the same choices | walkthrough: "split: going back from the last look keeps the choices" | both | read in code, not run | passed |
| CONF-05 | Estimates before starting | Size per part and "About N files" | unit: SplitSummaryTest "with a size limit the number is a guess, and is called one"<br>pictures: LooksScreenshotTest "splitReviewOnAPhone" | both | read in code, not run | logic tests passed, seen in pictures |
| CONF-06 | Start twice quickly | One job | walkthrough: "split: Start tapped twice makes one job" | both | read in code, not run | passed |

### Split several videos

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MANY-01 | Open with several videos | Each is read; name (cleaned), size and number of parts shown | walkthrough: "several videos: the button counts them"<br>unit: SplitManyViewModelTest "the texts say what will happen" | both | passed | passed |
| MANY-02 | Set mode, parts, size cap and folder | They apply to all videos (no byte split, no track choice) | walkthrough: "several videos: each one has its parts in its own folder" | both | passed | passed |
| MANY-03 | Edit one video's name | Used for that video only | screen test: EveryButtonTest "severalVideosAreNamedAndRemovedOneByOne" | both | read in code, not run | passed |
| MANY-04 | Take a video off the list | It is not split | _logic only_ · unit: SplitManyViewModelTest "a video that was taken off the list is not split" | both | logic tests passed | logic tests passed |
| MANY-05 | Include a file that can't be read | It is marked and skipped | _logic only_ · unit: SplitManyViewModelTest "a file that can't be read is skipped" | both | logic tests passed | logic tests passed |
| MANY-06 | Start with too little space | "Not enough space" with Start anyway or Cancel | _logic only_ · unit: SplitManyViewModelTest "too little space for all of them asks first" | both | logic tests passed | logic tests passed |
| MANY-07 | Tap Split N videos | One job per video in list order; back to Home with the queue | walkthrough: "several videos: the library shows the queue"<br>unit: SplitManyViewModelTest "each video becomes a job, in the order of the list"<br>unit: SplitManyViewModelTest "pressing the button twice adds the videos once" | both | passed | passed |
| MANY-08 | Empty name | An error under that name | unit: SplitManyViewModelTest "it can't start without a name, a size, a folder, or while files are being read"<br>pictures: LooksScreenshotTest "splitSeveralOnAPhone" | both | read in code, not run | logic tests passed, seen in pictures |
| MANY-09 | While reading | "Reading the video..." per row and on the button | unit: SplitManyViewModelTest "the texts say what will happen" | both | read in code, not run | logic tests passed |
| MANY-10 | Video that fits in one part | "stays in 1 part" | unit: SplitSummaryTest "a video that fits in one part is not said to be split" | both | read in code, not run | logic tests passed |
| MANY-11 | Mode at the start | "Both", as for one video | walkthrough: "several videos: they start by number and under a size" | both | read in code, not run | passed |

### Progress and job running

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| PROG-01 | Watch a running job | Name, step ("Splitting part 2 of 3"), percent, speed, time left | walkthrough: "resume: the app is killed half-way"<br>unit: JobProgressViewModelTest "the label names the part that is being made"<br>unit: ProgressParserTest "parseLine_extractsTimeAndSpeed" | both | passed | passed |
| PROG-02 | Watch the first stage of a split | "Analyzing" with an explanation, no percent | walkthrough: "cancel while reading: the app is reading the video"<br>unit: JobProgressViewModelTest "when phaseHint is Analyzing and jobType is SPLIT and status is RUNNING, state phaseHint is Analyzing and statusMessage matches" | both | passed | passed |
| PROG-03 | Watch a merge or smooth seeking job | Its own step text | unit: JobProgressViewModelTest "the label of a merge goes with its percentage"<br>unit: JobProgressViewModelTest "a smooth seeking job says which of its steps it is at"<br>walkthrough: "smooth seeking: the page tells what it is doing" | both | passed | passed |
| PROG-04 | Cancel a running job | It stops; unfinished files are removed | walkthrough: "cancel: a running job can be cancelled"<br>screen test: SidewaysPhoneTest "aRunningJobCanBeCancelled" | both | passed | passed |
| PROG-05 | Cancel while the video is being read | Stops within 10 seconds; the next job runs | walkthrough: "cancel while reading: the job stops within 10 seconds"<br>walkthrough: "cancel while reading: the next job runs" | both | passed | passed |
| PROG-06 | Cancel a waiting job | Removed from the queue; the running job goes on | walkthrough: "cancel: a waiting job can be cancelled"<br>walkthrough: "cancel: the job in front of it goes on" | both | passed | passed |
| PROG-07 | Start a second job while one runs | It waits, then runs (one at a time) | walkthrough: "cancel: the job after a cancelled one still runs to its end" | both | passed | passed |
| PROG-08 | Close the progress screen (X) | The job goes on in the background | screen test: EveryButtonTest "aRunningAndAWaitingJobCanBeStopped" | both | read in code, not run | passed |
| PROG-09 | Turn the screen off during a long job | The job finishes | walkthrough: "screen off: a long split finishes" | both | passed | passed |
| PROG-10 | Kill the app during a job, open it again | The job is Failed with "The app was closed before this job was done"; a split can resume | walkthrough: "resume: the split finishes" | both | passed | passed |
| PROG-11 | Let Android's 6-hour background limit end the work (Android 15) | The job stops and says why; waiting jobs run when the app is opened | walkthrough: "time limit: the job says why it stopped"<br>walkthrough: "time limit: the waiting job runs once the app is open again" | both | passed | passed |
| PROG-12 | Look at the notification | Title by job type with the percent done, file or step, progress bar, Cancel action; tapping opens the app | walkthrough: "notification: Smooth seeking shows its percent"<br>walkthrough: "notification: the bar has the same percent"<br>walkthrough: "notification: it says which video, and has Cancel"<br>walkthrough: "notification: the percent goes up while the app is in the background"<br>walkthrough: "notification: a tap opens the app"<br>unit: PiecesTest "the notification says how much is done, for every kind of job" | both | read in code, not run | passed |
| PROG-13 | Tap Cancel in the notification | The current job is cancelled | walkthrough: "notification: Cancel stops the job"<br>walkthrough: "notification: it goes away with the job" | both | read in code, not run | passed |
| PROG-14 | A job fails or is cancelled while on this screen | "Execution Failed" or "Job Cancelled" and Go Back | screen test: EveryButtonTest "aStoppedJobSaysWhyAndGoesBack" | both | read in code, not run | passed |
| PROG-15 | Speed | MB/s, or "1.5x" for Smooth seeking | screen test: EveryButtonTest "aRunningAndAWaitingJobCanBeStopped"<br>unit: SplitterTest "the speed of a split is given in MB per second" | both | read in code, not run | passed |
| PROG-16 | Every step text | Waiting, analyzing, splitting part x of y, finalizing; merge steps 1 to 3 (staging, merging, copying) and "part x of y" for exact parts; four Smooth seeking steps | unit: JobProgressViewModelTest "the label names the part that is being made"<br>unit: JobProgressViewModelTest "the label of a merge goes with its percentage"<br>unit: JobProgressViewModelTest "a smooth seeking job says which of its steps it is at" | both | read in code, not run | logic tests passed |
| PROG-17 | Job that won't stop within 5 seconds | A message that it is being forced to stop | screen test: EveryButtonTest "aJobThatWontStopIsToldAfterSomeSeconds" | both | read in code, not run | passed |
| PROG-18 | Job finishes while open | The result opens by itself | walkthrough: "10_split: job finishes" | both | read in code, not run | passed |
| PROG-19 | Phone held sideways | Everything can be reached | screen test: SidewaysPhoneTest "aRunningJobCanBeCancelled" | both | read in code, not run | passed |
| PROG-20 | Progress while a job runs, in each look | The first look shows a ring, the second a row of numbered part blocks that fill up. Both show the same facts | pictures: LooksScreenshotTest "progressOnAPhone"<br>pictures: LooksScreenshotTest "progressOnATablet"<br>screen test: EveryButtonTest "aRunningAndAWaitingJobCanBeStopped" | both | new, asked for on 2026-12-27 | passed |

### Split result

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SRES-01 | Open a finished split | Number of parts and each part's name and size | walkthrough: "10_split: job finishes"<br>unit: SplitResultViewModelTest "test_loadResult_jobExistsWithParts_emitsOutputsList" | both | passed | passed |
| SRES-02 | Play the parts / check them | Parts hold every frame once and keep every track | walkthrough: "split: parts hold every frame once"<br>walkthrough: "split: parts keep every track" | both | passed | FAILED: split: parts hold every frame once, split: parts keep every track |
| SRES-03 | Tap Share on a part | Android's share list; a message if the file is gone | walkthrough: "split result: Share opens something" | both | passed | passed |
| SRES-04 | Tap Merge these parts back | The merge list with these parts | walkthrough: "split result: Merge back lists the parts"<br>unit: MergeOrderViewModelTest "test_openedFromASplit_startsWithItsParts" | both | passed | passed |
| SRES-05 | Do the same for a split made by an old version | A message says how to add the parts by hand | _logic only_ · unit: MergeOrderViewModelTest "test_openedFromAnOldSplit_saysHowToAddThem" | both | logic tests passed | logic tests passed |
| SRES-06 | Tap Home or Back to Library | Home | walkthrough: "split result: its way back leads to Home" | both | read in code, not run | passed |
| SRES-07 | Open a result whose job is gone | "Error Loading Result" | _logic only_ · unit: SplitResultViewModelTest "test_loadResult_jobNotFound_emitsError" | both | logic tests passed | logic tests passed |
| SRES-08 | Open on a phone held sideways | Parts and buttons are reachable | screen test: SidewaysPhoneTest "aSplitResultShowsItsPartsAndButtons" | phone | passed | passed |
| SRES-09 | Part without a known size or address | "Size: —", no share button | unit: SplitResultViewModelTest "test_loadResult_partsWithNullSize_fallsBackToZero" | both | read in code, not run | logic tests passed |
| SRES-10 | Tap Open folder on a finished split | Android opens the folder of the parts | walkthrough: "split result: Open folder shows the parts' folder" | both | new, approved on 2026-12-27 | FAILED: split result: Open folder shows the parts' folder |

### Merge: order parts

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MRG-01 | Tap Add Part and pick several files | They are added in number order (part 2 before part 10), no repeats | walkthrough: "merge: has parts to merge"<br>unit: MergeOrderViewModelTest "test_addParts_sortsByNumberAndLeavesOutRepeats"<br>unit: NaturalOrderTest "part2ComesBeforePart10" | both | passed | passed |
| MRG-02 | Read each row | Position, name, size, length | screen test: EveryButtonTest "partsAreMovedSortedAndRemoved"<br>pictures: LooksScreenshotTest "mergePartsOnAPhone" | both | read in code, not run | passed |
| MRG-03 | Move a part up or down | The order changes and is used for the merge | _logic only_ · unit: MergeOrderViewModelTest "test_quickChanges_areAllKept" | both | logic tests passed | logic tests passed |
| MRG-04 | Delete a part | It leaves the list | screen test: EveryButtonTest "partsAreMovedSortedAndRemoved" | both | read in code, not run | passed |
| MRG-05 | Add parts that don't match | A warning; wrong items in red; Continue off | _logic only_ · unit: MergeValidatorTest "validate fails for different video resolution"<br>unit: MergeValidatorTest "validate fails for different stream count" | both | logic tests passed | logic tests passed |
| MRG-06 | Wait while parts are checked | "Verifying parts..." / "Checking the parts..." | _logic only_ · unit: MergeOrderViewModelTest "test_addParts_emitsVerifyingTrue_thenFalse_onSuccess" | both | logic tests passed | logic tests passed |
| MRG-07 | Add a full set of byte parts | "Byte Merge Mode, completeness check passed"; order by part number | walkthrough: "31_byte_merge: job finishes"<br>unit: PartModeDetectorTest "testRow1_ValidFullSet" | both | passed | passed |
| MRG-08 | Add an incomplete, doubled or mixed set of byte parts | It says what is missing or wrong | _logic only_ · unit: PartModeDetectorTest "testRow2_MissingInteriorPart"<br>unit: PartModeDetectorTest "testRow4_DuplicatePartIndex"<br>unit: PartModeDetectorTest "testRow7_MixedByteAndNormalSelection" | both | logic tests passed | logic tests passed |
| MRG-09 | Open with no parts | Text asking to add parts; Continue off | screen test: AppNavigationTest "fromHomeToMergeAndSettings" | both | passed | passed |
| MRG-10 | Add a part twice | Left out, with a note | unit: MergeOrderViewModelTest "test_addParts_sortsByNumberAndLeavesOutRepeats" | both | read in code, not run | logic tests passed |
| MRG-11 | Add part while parts are being checked | Off until done | unit: MergeOrderViewModelTest "test_addParts_emitsVerifyingTrue_thenFalse_onSuccess" | both | read in code, not run | logic tests passed |
| MRG-12 | Row text | Number, name, size, length | screen test: EveryButtonTest "partsAreMovedSortedAndRemoved"<br>pictures: LooksScreenshotTest "mergePartsOnAPhone" | both | read in code, not run | passed |

### Merge: name and folder

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MCFG-01 | Open | A name from the first part and the default folder | unit: MergeConfigViewModelTest "init loads defaultOutputFolderUri from SettingsRepository"<br>walkthrough: "20_merge: config hides raw storage links" | both | passed | passed |
| MCFG-02 | Type a name, then turn the phone | The typed name is kept | _logic only_ · unit: MergeConfigViewModelTest "turningThePhone_keepsTheTypedName" | both | logic tests passed | logic tests passed |
| MCFG-03 | Pick a folder | Checked, shown by name, remembered | _logic only_ · unit: MergeConfigViewModelTest "onFolderPicked_validUri_callsValidator_persistsToDataStore_andClearsDialog" | both | logic tests passed | logic tests passed |
| MCFG-04 | Start with a folder that is gone | Told before a job is made | _logic only_ · unit: MergeConfigViewModelTest "aFolderThatIsGone_isSaidBeforeAJobIsMade" | both | logic tests passed | logic tests passed |
| MCFG-05 | Tap Start Merge (also twice) | One job | walkthrough: "20_merge: job finishes"<br>unit: MergeConfigViewModelTest "startPressedTwice_makesOneJob" | both | passed | passed |
| MCFG-06 | Merge folder too small for all parts | Told before the job is made | unit: MergeConfigViewModelTest "aFolderTooSmallForAllParts_isToldBeforeAJobIsMade" | both | read in code, not run | logic tests passed |

### Merge: outcome and result screen

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| MRES-01 | Merge normal parts | Every track, frame and second of the original | walkthrough: "merge: every track is kept"<br>walkthrough: "merge: frame count matches"<br>walkthrough: "merge: length matches"<br>device: SplitMergeRoundTripTest "nothingIsLostWhenPartsAreReadInPlace" | both | passed | passed |
| MRES-02 | Merge parts that had chapters, fonts, covers, default and forced tracks | They are carried over | _logic only_ · unit: MergePlanTest "chapters move to their place in the merged video and a cut chapter is joined again"<br>unit: MergePlanTest "the command keeps default and forced tracks and leaves covers out"<br>unit: AttachedFilesTest "attached files are numbered after the ones that are already there" | both | logic tests passed | logic tests passed |
| MRES-03 | Merge byte parts | A file identical to the original, with the typed name | walkthrough: "byte merge: identical to the source"<br>unit: TransportMergerTest "the merged file has the chosen name and the original's ending" | both | passed | passed |
| MRES-04 | Merge when a file of that name exists | A new name is used; the old file stays | _logic only_ · unit: TransportMergerTest "testMergeKeepsExistingFileWithTheOriginalName" | both | logic tests passed | logic tests passed |
| MRES-05 | Open the result | Name, size, length, container, audio and subtitle track counts, chapters, attachments, time taken | walkthrough: "20_merge: job finishes"<br>unit: MergeResultViewModelTest "the saved address is used first, without searching the folder" | both | passed | passed |
| MRES-06 | Tap Play Video | The usual player opens; a message if none or the file is gone | walkthrough: "merge result: Play Video opens something" | both | passed | passed |
| MRES-07 | Tap Share File | Android's share list | screen test: SidewaysPhoneTest "aMergeResultShowsItsDetailsAndButtons" | both | read in code, not run | passed |
| MRES-08 | Tap Home or Back to Library | Home | walkthrough: "merge result: its way back leads to Home" | both | read in code, not run | passed |
| MRES-09 | Open after the file was moved | An explanation, not a crash | _logic only_ · unit: MergeResultViewModelTest "a merged file that was moved is explained" | both | logic tests passed | logic tests passed |
| MRES-10 | Open on a short screen or sideways | Details and buttons are reachable | walkthrough: "merge result: a short screen shows the details and the buttons"<br>screen test: SidewaysPhoneTest "aMergeResultShowsItsDetailsAndButtons" | phone | passed | passed |
| MRES-11 | Merged several | "Chapters" and "Attachments" rows when there are any | pictures: LooksScreenshotTest "mergeResultOnAPhone" | both | read in code, not run | seen in pictures |
| MRES-12 | Tap Open folder on a finished merge or smooth copy | Android opens its folder | pictures: LooksScreenshotTest "mergeResultOnAPhone" | both | new, approved on 2026-12-27 | seen in pictures |

### Smooth seeking

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SMO-01 | Open the page | Explanation, Pick videos, Pick a folder, Start off | walkthrough: "smooth seeking: the page opens" | both | passed | passed |
| SMO-02 | Pick videos | Each is looked at and marked Needs it (ticked), Already smooth, or Left out with the reason | walkthrough: "smooth seeking: a slow video is seen as slow"<br>walkthrough: "smooth seeking: a quick video is seen as smooth"<br>walkthrough: "smooth seeking: a file that is no video is left out"<br>unit: SmoothViewModelTest "only videos that need it are chosen at first" | both | passed | passed |
| SMO-03 | Pick a folder | All videos in it and its subfolders; a note if none or if some were left out | walkthrough: "smooth seeking: only the slow videos of a folder are chosen" | both | passed | passed |
| SMO-04 | Pick the same video twice | Listed once | _logic only_ · unit: SmoothViewModelTest "the same video is not added twice" | both | logic tests passed | logic tests passed |
| SMO-05 | Tick, untick or remove a video | The button counts the chosen ones | screen test: SmoothScreenTest "videosAndTheSizeAreChosenWithATap" | both | passed | passed |
| SMO-06 | Choose Smaller, Same size or Better | The note and estimate change; the output follows | screen test: SmoothScreenTest "videosAndTheSizeAreChosenWithATap"<br>unit: EncoderChoiceTest "theUsersChoiceChangesTheSize" | both | passed | passed |
| SMO-07 | Read the time estimate | A guess, better after this device has done one | _logic only_ · unit: SmoothResultTest "theTimeGoesWithTheNumberOfPixels" | both | logic tests passed | logic tests passed |
| SMO-08 | Pick an output folder | Shown by name, checked and remembered | walkthrough: "smooth seeking: the folder 'other' is shown by its name"<br>walkthrough: "smooth seeking: the folder 'other' is remembered" | both | read in code, not run | passed |
| SMO-09 | Start with low battery or little space | "Before you start" with Start anyway or Cancel | screen test: SmoothScreenTest "aWarningCanBeOverruledAndTheScreenClosesAfterTheStart"<br>unit: SmoothViewModelTest "too little space asks first" | both | passed | passed |
| SMO-10 | Start with a folder that is gone | Told, no job | _logic only_ · unit: SmoothViewModelTest "a folder that is gone stops the start" | both | logic tests passed | logic tests passed |
| SMO-11 | Tap Start | One job per chosen video, in order; back to Home | walkthrough: "smooth seeking, a folder: three new videos"<br>unit: SmoothViewModelTest "each chosen video becomes a job, in the order of the list" | both | passed | passed |
| SMO-12 | Play the new copy | A jump point every second; every track, language and name kept; original unchanged | walkthrough: "smooth seeking, one video: job finishes"<br>device: SmoothEncoderTest "theNewVideoHasEveryTrackAndAJumpPointEverySecond"<br>unit: SmoothCommandTest "everyTrackKeepsItsLanguageAndName" | both | passed | passed |
| SMO-13 | Use an AV1, phone-upright, HDR or odd-rate video | It is read and keeps its shape and colours, or says why not | _logic only_ · device: SmoothEncoderTest "anAv1VideoIsRead"<br>device: SmoothEncoderTest "aVideoOfAPhoneHeldUprightStaysUpright"<br>unit: EncoderChoiceTest "aFormatThatTheAppCannotReadSaysSo" | both | logic tests passed | logic tests passed |
| SMO-14 | Cancel a smooth seeking job | Nothing is left behind | walkthrough: "smooth seeking: cancel leaves nothing behind"<br>device: SmoothEncoderTest "aCancelledJobLeavesNothingBehind" | both | passed | passed |
| SMO-15 | Open its result | "New Video Ready" with the longest jump, Play, Share | walkthrough: "smooth seeking: the result tells the longest jump" | both | passed | passed |
| SMO-16 | Use on a phone held sideways | Everything is reachable | screen test: SmoothScreenTest "everythingIsWithinReachOnAPhoneHeldSideways" | phone | passed | passed |
| SMO-17 | Details card of a Smooth seeking job | Rows Video, Read with, Why, Written with, Time taken | unit: SmoothDetailsTest "aTrialShowsBothTimes"<br>pictures: LooksScreenshotTest "smoothResultOnAPhone" | both | read in code, not run | logic tests passed, seen in pictures |
| SMO-18 | Where the Details card shows | Progress screen, result screen and job sheet (and the tablet's right pane) | pictures: LooksScreenshotTest "smoothResultOnAPhone"<br>pictures: LooksScreenshotTest "progressSmoothOnAPhone" | both | read in code, not run | seen in pictures |
| SMO-19 | Start of a Smooth seeking job | "Checking the fastest way on this phone" | pictures: LooksScreenshotTest "progressSmoothOnAPhone" | both | read in code, not run | seen in pictures |
| SMO-20 | Longest jump on the result | "At most x seconds apart", may arrive a little later | pictures: LooksScreenshotTest "smoothResultOnAPhone" | both | read in code, not run | seen in pictures |
| SMO-21 | Tick a video that is already smooth | Allowed; one that can't be done has no tick | unit: SmoothViewModelTest "a video that can't be done says why and can't be chosen"<br>screen test: EveryButtonTest "smoothSeekingHasEveryChoice" | both | read in code, not run | passed |
| SMO-22 | Folder without videos | "There are no videos in this folder." | walkthrough: "smooth seeking: a folder without videos says so" | both | read in code, not run | passed |
| SMO-23 | Each row | Seconds between jump points, and size | screen test: EveryButtonTest "smoothSeekingHasEveryChoice"<br>pictures: LooksScreenshotTest "smoothSeekingOnAPhone" | both | read in code, not run | passed |
| SMO-24 | Start button while looking | "Looking at the videos... x of y", "No video chosen", "Start N videos" | unit: SmoothViewModelTest "the texts say what is going on"<br>screen test: EveryButtonTest "smoothSeekingHasEveryChoice" | both | read in code, not run | passed |
| SMO-25 | "Before you start" | Three separate warnings: output folder, the phone's own storage, battery under 20% | unit: SmoothViewModelTest "too little space asks first"<br>screen test: SmoothScreenTest "aWarningCanBeOverruledAndTheScreenClosesAfterTheStart" | both | read in code, not run | passed |
| SMO-26 | Name of the copy | "<name> (smooth).mkv" | unit: SmoothViewModelTest "each chosen video becomes a job, in the order of the list" | both | read in code, not run | logic tests passed |

### Set default tracks

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| DEF-01 | Tap Select MKV File | The file is read and listed | walkthrough: "defaults.mkv: the change is written" | both | passed | passed |
| DEF-02 | Tap Select Folder / Tree | All videos in the folder are scanned (count shown, Cancel) | _logic only_ · unit: DefaultTracksViewModelTest "testStateMachineTransitionsAndCancel" | both | logic tests passed | logic tests passed |
| DEF-03 | Include a file that is not MKV or can't be read | Marked and left out | _logic only_ · unit: DefaultTracksViewModelTest "aFileThatCouldNotBeReadStaysOutOfTheBatch" | both | logic tests passed | logic tests passed |
| DEF-04 | Read the list | Each file shows its audio and subtitle choice and a status pill | screen test: DefaultTracksUiTest "chipShowsCurrentDefaultWhenNoChosenSpec"<br>screen test: DefaultTracksUiTest "chipShowsResolvedAudioAndSub" | both | passed | passed |
| DEF-05 | Tick files, Select All, Select None | Only ticked files are changed | screen test: DefaultTracksUiTest "testFileListBatchScreenToggles" | both | passed | passed |
| DEF-06 | Open a file | Editor with audio and subtitle tracks, titles, default and forced badges, Keep current, None | screen test: DefaultTracksUiTest "theEditorShowsTheTitleOfATrack"<br>unit: LanguageNormaliserTest "testDoublets" | both | passed | passed |
| DEF-07 | Turn on Forced Subtitle | The chosen subtitle is marked forced | screen test: DefaultTracksUiTest "testTrackEditorSubtitleForced"<br>unit: DefaultTracksEngineTest "testEngineForcedSubtitleInsertRepro" | both | passed | passed |
| DEF-08 | Confirm or Cancel in the editor; go Back | Confirm keeps the choice; Back keeps a draft | _logic only_ · unit: DefaultTracksViewModelTest "testPerFileEditSpecCapture"<br>unit: DefaultTracksViewModelTest "editorBackKeepsDraftAndReturnsToList" | both | logic tests passed | logic tests passed |
| DEF-09 | Tap Apply to all similar files | Matched by language, then track position; unclear ones need review | screen test: DefaultTracksUiTest "testFileListBatchScreenApplyToSimilarButton"<br>screen test: DefaultTracksUiTest "testOnDeviceMatchScenarios"<br>unit: BatchMatcherTest "testBatchMatcherRegionStrictness" | both | passed | passed |
| DEF-10 | Tap Apply changes | Files are changed in place; per-file progress | walkthrough: "defaults.mkv: the change is written"<br>walkthrough: "defaults.mkv: same size, and the video still opens" | both | passed | passed |
| DEF-11 | Change a file without spare room (made by this app) | It can still be changed | walkthrough: "no_room.mkv: the change is written"<br>unit: DefaultTracksEngineTest "a file without spare room, such as one that this app made, can be changed" | both | passed | passed |
| DEF-12 | Cancel while applying | Stops; a half-done file is restored | _logic only_ · unit: DefaultTracksViewModelTest "testCancelMidApply" | both | logic tests passed | logic tests passed |
| DEF-13 | Read the results | Updated, Already right, Skipped, Failed, Need a look, Not MKV, and the files not changed | screen test: DefaultTracksUiTest "theResultsNameAFileThatNeedsALook"<br>unit: DefaultTracksSummaryTest "every ticked file is counted once" | both | passed | passed |
| DEF-14 | Use a tablet | List left, editor right | pictures: LooksScreenshotTest "defaultTracksListOnATablet" | tablet | read in code, not run | seen in pictures |
| DEF-15 | Status words | Needs Review, Scanning, Ready, No Change, Will Modify, Done, Skipped, Failed | pictures: LooksScreenshotTest "defaultTracksListOnAPhone"<br>pictures: LooksScreenshotTest "defaultTracksResultOnAPhone" | both | read in code, not run | seen in pictures |
| DEF-16 | "Apply to all similar files" | Off until a choice is made, with a hint why | screen test: EveryButtonTest "defaultTracksAreChosenForManyFiles"<br>screen test: DefaultTracksUiTest "testFileListBatchScreenApplyToSimilarButton" | both | read in code, not run | passed |
| DEF-17 | Folder limits reached | A note says what was left out | unit: FolderScanNoticeTest "saysWhatWasLeftOut" | both | read in code, not run | logic tests passed |
| DEF-18 | Forced switch | Only with a chosen subtitle | screen test: EveryButtonTest "theTracksOfOneFileAreChosen"<br>screen test: DefaultTracksUiTest "testTrackEditorSubtitleForced" | both | read in code, not run | passed |
| DEF-19 | Cancel while files are read | Works; Back is off while scanning or changing | unit: DefaultTracksViewModelTest "testStateMachineTransitionsAndCancel" | both | read in code, not run | logic tests passed |
| DEF-20 | No permission to change a file | A message | unit: MomentMessagesTest "a place that the app may not change is not taken" | both | read in code, not run | logic tests passed |

### Rename videos

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| REN-01 | Open from Settings > Rename Videos | Select Video Files, Select Directory, Include Subfolders | walkthrough: "Rename videos opens"<br>screen test: ScreenshotTest "captureRenameSourcePicker" | both | passed | passed |
| REN-02 | Pick video files | Preview of old and new names | _logic only_ · unit: RenameRepositoryTest "testScanPickedFiles" | both | logic tests passed | logic tests passed |
| REN-03 | Pick a folder | Its videos are listed with a count while scanning | walkthrough: "rename: the file list and its buttons are on the screen" | both | passed | passed |
| REN-04 | Turn on Include Subfolders | Subfolders are scanned too | walkthrough: "rename: without subfolders the video in one isn't found"<br>walkthrough: "rename: with subfolders it is found" | both | read in code, not run | passed |
| REN-05 | Scan a very big or deep folder | Stops at 1000 files or 5 levels and says what was left out | _logic only_ · unit: FolderScanNoticeTest "saysWhatWasLeftOut"<br>unit: RenameVideosViewModelApplyTest "test_folderScanSaysWhatItLeftOut" | both | logic tests passed | logic tests passed |
| REN-06 | Open, fold and unfold Cleanup Rules; tick or untick rules, Select All | The new names follow | unit: RenameVideosViewModelApplyTest "test9_secondBatchKeepsCleanupPatternsSelected"<br>walkthrough: "rename: a second folder in one visit is cleaned too" | both | passed | passed |
| REN-07 | Add a rule from the preview (regex, label, replacement) | Saved and applied; unticked rules stay unticked | _logic only_ · unit: RenameVideosViewModelApplyTest "test10_newPatternDoesNotTickTheOnesTheUserUnticked" | both | logic tests passed | logic tests passed |
| REN-08 | Tick or untick files, Select All, Select None | The Rename button counts them | _logic only_ · unit: RenameVideosViewModelApplyTest "test_untickingOneOfTwoClashingFiles_letsTheOtherOneThrough" | both | logic tests passed | logic tests passed |
| REN-09 | See a file whose name doesn't change, clashes, is invalid or can't be renamed | A status pill says which | _logic only_ · unit: RenamePlannerTest "test_planner_validation_failures"<br>unit: RenamePlannerTest "test_planner_existing_file_collision_and_case_insensitive" | both | logic tests passed | logic tests passed |
| REN-10 | Turn on Auto-suffix for a clash | A number is added, e.g. (1) | _logic only_ · unit: RenamePlannerTest "test_planner_existing_file_collision_opt_in"<br>unit: RenameVideosViewModelApplyTest "test3_pickedRowCollisionRetriesToSuffix" | both | logic tests passed | logic tests passed |
| REN-11 | Edit one name by hand | Dialog with original and final name; the typed name is used | screen test: EveryButtonTest "namesAreEditedChosenAndCleaned" | both | read in code, not run | passed |
| REN-12 | Tap Cancel on the preview | Back to the start; nothing renamed | screen test: EveryButtonTest "namesAreEditedChosenAndCleaned" | both | read in code, not run | passed |
| REN-13 | Tap Rename | Files are renamed; "Renaming files: N of M" | walkthrough: "rename: the files get their clean names"<br>unit: RenameVideosViewModelApplyTest "test7_countsMixedBatch" | both | passed | passed |
| REN-14 | Tap Abort while renaming | It stops; done files stay renamed | _logic only_ · unit: RenameVideosViewModelApplyTest "test6_cancelMidBatch"<br>unit: RenameVideosViewModelApplyTest "test_cancelledRenameStaysCancelled" | both | logic tests passed | logic tests passed |
| REN-15 | Read the results | Succeeded, Failed, Excluded counts and old to new list | pictures: LooksScreenshotTest "renameDoneOnAPhone"<br>screen test: ScreenshotTest "captureRenameResults" | both | passed | passed |
| REN-16 | Rename something the storage refuses | Failed with the reason | _logic only_ · unit: RenameVideosViewModelApplyTest "test8_pickedRowPermissionErrorFailFast" | both | logic tests passed | logic tests passed |
| REN-17 | Use a tablet | Its own two-pane layout | walkthrough: "tablet on its side: rename keeps its page" | tablet | passed | passed |
| REN-18 | Ticks on rules | Only for this batch; they don't change the saved rules | unit: RenameVideosViewModelApplyTest "test10_newPatternDoesNotTickTheOnesTheUserUnticked" | both | read in code, not run | logic tests passed |
| REN-19 | Row | Old name struck through, new name, status, pencil | screen test: EveryButtonTest "namesAreEditedChosenAndCleaned"<br>pictures: LooksScreenshotTest "renameNamesOnAPhone" | both | read in code, not run | passed |
| REN-20 | Edit name | Its own "add a number" tick and the final name | screen test: EveryButtonTest "namesAreEditedChosenAndCleaned" | both | read in code, not run | passed |
| REN-21 | Picked single files (not a folder) with a clash | A note about "(1)" | unit: RenamePlannerTest "test_planner_existing_file_collision_opt_in" | both | read in code, not run | logic tests passed |
| REN-22 | Rule list | Shows "x / y active", pattern and replacement | pictures: LooksScreenshotTest "renameSheetsOnAPhone" | both | read in code, not run | seen in pictures |
| REN-23 | Tablet | Step by step view of how a name was cleaned | screen test: EveryButtonTest "namesAreEditedChosenAndCleaned"<br>pictures: LooksScreenshotTest "renameNamesOnATablet" | both | read in code, not run | passed |
| REN-24 | Keep Screen On | Works while renaming too | screen test: EveryButtonTest "theScreenStaysOnOnlyWhileVideosAreRenamed" | both | read in code, not run | passed |

### Settings

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| SET-01 | Open Settings | All sections show; folders by name | walkthrough: "settings hides raw storage links"<br>screen test: AppNavigationTest "fromHomeToMergeAndSettings" | both | passed | passed |
| SET-02 | Choose Follow System, Light or Dark (AMOLED) | The whole app changes at once and stays after a restart | _logic only_ · unit: SettingsRepositoryTest "testDataStorePersistence" | both | logic tests passed | logic tests passed |
| SET-03 | Change the default size threshold (GB) | Used by new splits | _logic only_ · unit: SplitConfigViewModelTest "parts estimate uses the size limit from Settings" | both | logic tests passed | logic tests passed |
| SET-04 | Change the default output folder | Checked and saved; used by split, merge, smooth | _logic only_ · unit: SettingsViewModelTest "onFolderPicked_validUri_callsValidator_persistsAndClearsDialog"<br>unit: SettingsViewModelTest "onFolderPicked_notReachable_setsValidationResult_doesNotPersist" | both | logic tests passed | logic tests passed |
| SET-05 | Switch Safe Mode Copying off or on | Merge copies through temporary files (on) or reads in place (off) | _logic only_ · unit: MergerFastPathTest "test_default_improveReliabilityON_stagesEverything"<br>device: MergerNoStagingTest "testMergeSkipsStagingAndCopyingWhenPathsAreReal" | both | logic tests passed | logic tests passed |
| SET-06 | Switch Keep Screen On during Jobs | The screen stays on while a job runs and the app is shown | walkthrough: "keep screen on: while a job runs"<br>walkthrough: "keep screen on: no longer after the job"<br>walkthrough: "keep screen on: a job alone doesn't do it when the switch is off" | both | read in code, not run | passed |
| SET-07 | Tap Ignore Battery Optimizations | Android's setting opens; the row shows when already exempt | walkthrough: "battery limits: Android's own question opens" | both | read in code, not run | passed |
| SET-08 | Tap Title Cleanup Patterns | That page | walkthrough: "Cleanup rules opens" | both | passed | passed |
| SET-09 | Tap View diagnostic logs | That page | walkthrough: "Diagnostic logs opens" | both | passed | passed |
| SET-10 | Tap Open Source Notices | That page | walkthrough: "Open source licences opens" | both | passed | passed |
| SET-11 | Tap How to Use / Help | That page | walkthrough: "How to use opens" | both | passed | passed |
| SET-12 | Defaults | Safe Mode on, Keep Screen On off, 9 GB | unit: SettingsRepositoryTest "testDataStorePersistence" | both | read in code, not run | logic tests passed |
| SET-13 | Folder not set | "Not Set" | screen test: EveryButtonTest "everySettingAndLink" | both | read in code, not run | passed |
| SET-14 | Tap Classic or Blocks | The whole app changes to that design at once and keeps it | screen test: EveryButtonTest "everySettingAndLink"<br>unit: SettingsRepositoryTest "testDataStorePersistence"<br>walkthrough: "Blocks: the design and the colour are kept after a restart" | both | new, asked for on 2026-12-27 | passed |
| SET-15 | Tap one of the eight colours | Every screen takes it, in both designs, light and dark; words stay easy to read, errors and warnings keep their own colours | screen test: EveryButtonTest "everySettingAndLink"<br>device: AppColorTest "wordsCanBeReadInEveryColour"<br>device: AppColorTest "anErrorNeverLooksLikeTheChosenColour"<br>pictures: LooksScreenshotTest "blueSettings"<br>pictures: LooksScreenshotTest "blueHomeOnATablet" | both | new, asked for on 2026-12-27 | passed |
| SET-16 | Mix your own colour | Sliders and a code; a wrong code can't be used; very light, dark or red picks stay readable | screen test: EveryButtonTest "everySettingAndLink"<br>unit: ColorCodeTest "a code is read with and without its sign, in capitals or not"<br>pictures: LooksScreenshotTest "mixingAColour"<br>pictures: LooksScreenshotTest "brightYellow"<br>pictures: LooksScreenshotTest "redLikeAnError" | both | new, asked for on 2026-12-27 | passed |

### Update checker

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| UPD-01 | Read the current version | "Current Version: v..." | screen test: EveryButtonTest "everySettingAndLink"<br>screen test: ScreenshotTest "captureSettingsScreen" | both | passed | passed |
| UPD-02 | Tap Check for updates with nothing new | It says the app is up to date | _logic only_ · unit: UpdateRepositoryTest "test_T1_versionCompare" | both | logic tests passed | logic tests passed |
| UPD-03 | Tap Check for updates with a new version | Version, size in MB, changelog, Download | _logic only_ · screen test: ScreenshotTest "captureSettingsUpdateAvailable"<br>unit: UpdateRepositoryTest "test_T2_manifestParse" | both | passed | passed |
| UPD-04 | Tap Download | Progress, then the file is checked (size, SHA-256, signer) | _logic only_ · unit: UpdateRepositoryTest "test_T3_shaVerify"<br>unit: UpdateRepositoryTest "test_T5_signerMismatch" | both | logic tests passed | logic tests passed |
| UPD-05 | Install without permission | Grant Install Permission opens Android's page | _logic only_ · unit: UpdateRepositoryTest "test_T9_needsPermission" | both | logic tests passed | logic tests passed |
| UPD-06 | Tap Install Now; cancel Android's question | Installs; after Cancel it can be pressed again | _logic only_ · unit: UpdateRepositoryTest "test_cancelledInstall_canBePressedAgain" | both | logic tests passed | logic tests passed |
| UPD-07 | Check or download with no network or a bad file | An error message; nothing is installed | _logic only_ · unit: UpdateRepositoryTest "test_T7_errorPaths"<br>unit: UpdateRepositoryTest "test_T6_httpsOnly" | both | logic tests passed | logic tests passed |
| UPD-08 | After allowing installs in Android | Noticed on return | unit: UpdateRepositoryTest "test_T9_needsPermission" | both | read in code, not run | logic tests passed |

### Title cleanup patterns

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| CLN-01 | Open | Built-in and own rules, a sample name and its cleaned result | walkthrough: "Cleanup rules opens"<br>unit: CleanupPatternsViewModelTest "test_init_observesRepository" | both | passed | passed |
| CLN-02 | Type a sample name | The cleaned name updates | _logic only_ · unit: TitleCleanerPatternTest "cleans_baahubali_example" | both | logic tests passed | logic tests passed |
| CLN-03 | Switch a rule off or on | Saved; affects names from then on | _logic only_ · unit: CleanupPatternsViewModelTest "test_togglePattern_callsRepository" | both | logic tests passed | logic tests passed |
| CLN-04 | Add a rule (label, regex, replacement) | Saved; a wrong regex shows an error | _logic only_ · unit: CleanupPatternsViewModelTest "test_addPattern_callsRepository"<br>unit: CleanupPatternsViewModelTest "test_createPattern_replacement_persists" | both | logic tests passed | logic tests passed |
| CLN-05 | Edit a rule, built-in or own | Saved | _logic only_ · unit: CleanupPatternsViewModelTest "test_updatePattern_replacement_persists" | both | logic tests passed | logic tests passed |
| CLN-06 | Delete an own rule (built-in ones have no delete) | Removed | _logic only_ · unit: CleanupPatternsViewModelTest "test_deletePattern_callsRepository"<br>unit: CleanupPatternsViewModelTest "test_deletePattern_builtIn_doesNotCallRepository" | both | logic tests passed | logic tests passed |
| CLN-07 | Menu > Backup Patterns | A JSON file is saved where chosen | _logic only_ · unit: CleanupPatternsViewModelTest "test_backup_roundtrip" | both | logic tests passed | logic tests passed |
| CLN-08 | Menu > Restore Patterns | New rules added, repeats ignored, a summary | _logic only_ · unit: CleanupPatternsViewModelTest "test_restore_deduplication" | both | logic tests passed | logic tests passed |
| CLN-09 | Back up or restore fails | A message at the bottom | screen test: EveryButtonTest "rulesSayWhatWentWrongAndWhenNothingIsLeft"<br>unit: CleanupPatternsViewModelTest "test_backupAndRestoreThatFail_sayWhy" | both | read in code, not run | passed |
| CLN-10 | Menu > Reset Built-in Patterns, confirm | Built-in rules as shipped; own rules stay | _logic only_ · unit: CleanupPatternsViewModelTest "test_resetToDefaults_callsRepository" | both | logic tests passed | logic tests passed |
| CLN-11 | Use a tablet | Rules left; sandbox with step-by-step trace right; add form inline | walkthrough: "tablet on its side: cleanup keeps its page" | tablet | passed | passed |
| CLN-12 | Name that becomes empty | "[Empty filename]" | screen test: EveryButtonTest "rulesSayWhatWentWrongAndWhenNothingIsLeft" | both | read in code, not run | passed |
| CLN-13 | Restore summary | Added, and a table of repeats | unit: CleanupPatternsViewModelTest "test_restore_deduplication" | both | read in code, not run | logic tests passed |
| CLN-14 | Wrong pattern while typing | Error at once | screen test: EveryButtonTest "rulesAreSwitchedEditedAndDeleted" | both | read in code, not run | passed |

### Diagnostic logs

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| LOG-01 | Open | Log files newest first with size and age | walkthrough: "Diagnostic logs opens"<br>unit: LogViewerViewModelTest "loadingFiles_emitsListSortedNewestFirst" | both | passed | passed |
| LOG-02 | Select a file | Numbered lines | _logic only_ · unit: LogViewerViewModelTest "selectFile_underOneMB_loadsFullContent" | both | logic tests passed | logic tests passed |
| LOG-03 | Open a file over 1 MB; tap Load Full | Last 500 KB first, then all | _logic only_ · unit: LogViewerViewModelTest "selectFile_overOneMB_loadsLast500KB_setsTruncatedTrue"<br>unit: LogViewerViewModelTest "loadFull_clearsTruncated_loadsFullContent" | both | logic tests passed | logic tests passed |
| LOG-04 | Tap Share | The log is offered to other apps | screen test: EveryButtonTest "logsAreOpenedSharedAndCleared" | both | read in code, not run | passed |
| LOG-05 | Menu > Clear all logs, confirm | Old logs deleted, today's emptied | _logic only_ · unit: LogViewerViewModelTest "clearAllLogs_deletesOnlyAppLogsNotOtherFiles" | both | logic tests passed | logic tests passed |
| LOG-06 | Open with no logs | A text saying when logs are written | pictures: LooksScreenshotTest "noLogsOnAPhone" | both | read in code, not run | seen in pictures |
| LOG-07 | Wait 7 days | Older logs are removed | _logic only_ · unit: LogPurgerTest "purges old log files and preserves new log files" | both | logic tests passed | logic tests passed |
| LOG-08 | Read a log | No file addresses in it | _logic only_ · unit: UriRedactorTest "redacts different URI schemes" | both | logic tests passed | logic tests passed |
| LOG-09 | Open Logs | Newest file is open already; the view starts at the end; text can be selected | unit: LogViewerViewModelTest "selectFile_underOneMB_loadsFullContent" | both | read in code, not run | logic tests passed |
| LOG-10 | Age of a log | today, yesterday, N days ago | unit: LogWordsTest "filesAreNamedByDay" | both | read in code, not run | logic tests passed |
| LOG-11 | Share | Only with a file open | screen test: EveryButtonTest "logsAreOpenedSharedAndCleared" | both | read in code, not run | passed |

### Open source notices and Help

| ID | What the user does | Expected result | Automated test | Phone/tablet | Before redesign | After redesign |
|---|---|---|---|---|---|---|
| OSS-01 | Open notices | Each library with publisher and licence | walkthrough: "Open source licences opens"<br>unit: OssNoticesViewModelTest "test_init_loadsFromAsset_emitsNotices" | both | passed | passed |
| OSS-02 | Tap a library | Its licence opens in the browser | screen test: EveryButtonTest "aLicenceOpensAndAFailedListCanBeTriedAgain" | both | read in code, not run | passed |
| OSS-03 | Open Help | Guides with pictures for the main tasks; scrolls | walkthrough: "How to use opens"<br>screen test: ScreenshotTest "captureHelpScreen" | both | passed | passed |
| OSS-04 | Notices while loading or failed | Placeholder; Retry | screen test: EveryButtonTest "aLicenceOpensAndAFailedListCanBeTriedAgain" | both | read in code, not run | passed |
| OSS-05 | Read the guides in each design | The pictures and names are those of the design that is chosen | pictures: LooksScreenshotTest "helpOnAPhone"<br>walkthrough: "Blocks: How to use opens" | both | new, asked for on 2026-12-27 | passed |
