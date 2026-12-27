package com.splitandmerge.mkvslice.ui.defaulttracks

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.splitandmerge.mkvslice.domain.defaulttracks.model.EditSpec
import com.splitandmerge.mkvslice.domain.defaulttracks.model.TrackInfo
import com.splitandmerge.mkvslice.domain.defaulttracks.AudioChoice
import com.splitandmerge.mkvslice.domain.defaulttracks.SubChoice
import com.splitandmerge.mkvslice.ui.library.LibraryScreen
import com.splitandmerge.mkvslice.ui.library.LibraryViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*
import com.splitandmerge.mkvslice.domain.defaulttracks.RowState
import com.splitandmerge.mkvslice.domain.progress.JobProgressTracker

@RunWith(AndroidJUnit4::class)
class DefaultTracksUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testLibraryScreenThreeTiles() {
        val mockLibraryViewModel = mockk<LibraryViewModel>(relaxed = true)
        val stateFlow = MutableStateFlow(com.splitandmerge.mkvslice.ui.library.LibraryState(jobs = emptyList(), isInitialLoad = false))
        every { mockLibraryViewModel.state } returns stateFlow
        every { mockLibraryViewModel.jobs } returns MutableStateFlow(emptyList())
        every { mockLibraryViewModel.orphanJournals } returns MutableStateFlow(emptyList())

        var tileTapped = false

        composeTestRule.setContent {
            LibraryScreen(
                viewModel = mockLibraryViewModel,
                onNavigateToSettings = {},
                onStartSplitFlow = { _, _ -> },
                onStartMergeFlow = {},
                onStartDefaultTracksFlow = { tileTapped = true },
                onNavigateToJobDetail = {},
                onNavigateToSplitResult = {},
                onNavigateToMergeResult = {}
            )
        }

        // Assert the "Default tracks" button is present
        composeTestRule.onNodeWithText("Default tracks").assertExists()
        
        // Tap "Default tracks" and assert callback triggered
        composeTestRule.onNodeWithText("Default tracks").performClick()
        assertTrue(tileTapped)
    }

    @Test
    fun testTrackEditorSubtitleForced() {
        val testFileState = FileRowState(
            uri = "content://test/file1.mkv",
            displayName = "file1.mkv",
            sizeBytes = 1000L,
            isMkv = true,
            audioTracks = listOf(
                TrackInfo(1L, 2, "jp", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())
            ),
            subtitleTracks = listOf(
                TrackInfo(2L, 17, "en", 0, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList())
            ),
            currentSpec = EditSpec(1L, null, false),
            chosenSpec = EditSpec(1L, null, false)
        )

        var confirmedAudio: AudioChoice? = null
        var confirmedSub: SubChoice? = null
        var confirmedForced: Boolean? = null

        composeTestRule.setContent {
            TrackEditorScreen(
                fileState = testFileState,
                initialAudioChoice = AudioChoice.KeepCurrent,
                initialSubChoice = SubChoice.KeepCurrent,
                initialForcedSubtitle = false,
                onConfirm = { aud, sub, forced ->
                    confirmedAudio = aud
                    confirmedSub = sub
                    confirmedForced = forced
                },
                onCancel = {},
                onSaveDraft = { _, _, _ -> }
            )
        }

        // Without a subtitle track there is nothing to show always
        composeTestRule.onNodeWithText("Always show (forced)").performScrollTo().assertIsNotEnabled()

        composeTestRule.onNodeWithText("English · SRT").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Always show (forced)").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.onNodeWithText("Save choice").performClick()

        // Assert confirmed choices are updated
        assertTrue(confirmedAudio is AudioChoice.KeepCurrent)
        assertTrue(confirmedSub is SubChoice.Track)
        assertEquals(2L, (confirmedSub as SubChoice.Track).trackNumber)
        assertEquals(true, confirmedForced)
    }

    @Test
    fun theResultsNameAFileThatNeedsALook() {
        val files = listOf(
            FileRowState("uri1", "good.mkv", 100L, true, status = "DONE"),
            FileRowState("uri2", "half changed.mkv", 100L, true, status = "NEEDS_MANUAL_REVIEW", reason = "earlier-change-not-undone")
        )
        val mockViewModel = mockk<DefaultTracksViewModel>(relaxed = true)
        every { mockViewModel.filesList } returns MutableStateFlow(files)
        every { mockViewModel.scanNotice } returns null
        composeTestRule.setContent { ResultsContent(jobId = "job", viewModel = mockViewModel, onDone = {}) }

        composeTestRule.onNodeWithText("1 file changed").assertExists()
        composeTestRule.onNodeWithText("1 needs a look").assertExists()
        composeTestRule.onNodeWithText("half changed.mkv").assertExists()
        composeTestRule.onNodeWithText("still plays", substring = true).assertExists()
        composeTestRule.onNodeWithText("good.mkv").assertExists()
    }

    @Test
    fun theEditorShowsTheTitleOfATrack() {
        val file = FileRowState(
            "uri1", "film.mkv", 100L, true,
            audioTracks = listOf(
                TrackInfo(1L, 2, "eng", 1, 0, "Surround", "A_AC3", 0L, null, null, 0L, emptyList()),
                TrackInfo(2L, 2, "eng", 0, 0, "Director's commentary", "A_AC3", 0L, null, null, 0L, emptyList())
            )
        )
        composeTestRule.setContent {
            TrackEditorScreen(file, AudioChoice.KeepCurrent, SubChoice.KeepCurrent, false, { _, _, _ -> }, {}, { _, _, _ -> })
        }
        composeTestRule.onNodeWithText("Director's commentary", substring = true).assertExists()
        composeTestRule.onNodeWithText("Surround", substring = true).assertExists()
    }

    @Test
    fun testFileListBatchScreenToggles() {
        val files = listOf(
            FileRowState("uri1", "file1.mkv", 100L, true, isChecked = true, status = "WILL_CHANGE"),
            FileRowState("uri2", "file2.mkv", 200L, true, isChecked = false, status = "UNCHANGED"),
            FileRowState("uri3", "file3.txt", 50L, false, isChecked = false, status = "SKIPPED", reason = "not-mkv")
        )

        val mockViewModel = mockk<DefaultTracksViewModel>(relaxed = true)
        every { mockViewModel.filesList } returns MutableStateFlow(files)
        every { mockViewModel.uiState } returns MutableStateFlow(DefaultTracksUiState.ReadyList())
        every { mockViewModel.lastEditedUri } returns MutableStateFlow<String?>(null)
        every { mockViewModel.applyHint } returns MutableStateFlow<String?>(null)

        composeTestRule.setContent {
            FileListBatchScreen(
                viewModel = mockViewModel,
                filesList = files
            )
        }

        // Assert rows and status pills exist
        composeTestRule.onNodeWithText("file1.mkv").assertExists()
        composeTestRule.onNodeWithText("Will change").assertExists()

        composeTestRule.onNodeWithText("file2.mkv").assertExists()
        composeTestRule.onNodeWithText("No change").assertExists()

        composeTestRule.onNodeWithText("file3.txt").assertExists()
        composeTestRule.onNodeWithText("Not MKV").assertExists()

        // Assert select all/none buttons
        composeTestRule.onNodeWithText("Select all").assertExists()
        composeTestRule.onNodeWithText("Select none").assertExists()

        // Only file1 is ticked
        composeTestRule.onNodeWithText("Apply to 1 file").assertExists()

        // "Use for similar files" is disabled
        composeTestRule.onNodeWithText("Use for similar files").assertExists()
        composeTestRule.onNodeWithText("Use for similar files").assertIsNotEnabled()
    }

    @Test
    fun testFileListBatchScreenApplyToSimilarButton() {
        val files = listOf(
            FileRowState("uri1", "file1.mkv", 100L, true, isChecked = true, status = "WILL_CHANGE"),
            FileRowState("uri2", "file2.mkv", 200L, true, isChecked = false, status = "UNCHANGED")
        )

        val mockViewModel = mockk<DefaultTracksViewModel>(relaxed = true)
        every { mockViewModel.filesList } returns MutableStateFlow(files)
        every { mockViewModel.uiState } returns MutableStateFlow(DefaultTracksUiState.ReadyList())
        every { mockViewModel.lastEditedUri } returns MutableStateFlow<String?>("uri1")
        every { mockViewModel.applyHint } returns MutableStateFlow<String?>(null)

        composeTestRule.setContent {
            FileListBatchScreen(
                viewModel = mockViewModel,
                filesList = files
            )
        }

        // Assert button is enabled
        composeTestRule.onNodeWithText("Use for similar files").assertIsEnabled()

        // Tap the button
        composeTestRule.onNodeWithText("Use for similar files").performClick()

        // Verify viewModel.applyToSimilar("uri1") was called
        io.mockk.verify(exactly = 1) { mockViewModel.applyToSimilar("uri1") }
    }

    @Test
    fun testOnDeviceMatchScenarios() {
        val mockJobDao = mockk<com.splitandmerge.mkvslice.data.db.JobDao>(relaxed = true)
        val mockResultsDao = mockk<com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao>(relaxed = true)
        val mockFileSystem = mockk<com.splitandmerge.mkvslice.platform.io.FileSystem>(relaxed = true)
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val savedStateHandle = SavedStateHandle()
        val realViewModel = DefaultTracksViewModel(
            mockJobDao,
            mockResultsDao,
            JobProgressTracker(),
            mockFileSystem,
            savedStateHandle,
            context
        )

        // Scenario 1: Untagged single audio applies
        val seedUri = "content://test/seed.mkv"
        val candidateUri = "content://test/candidate.mkv"

        val seedAudio = TrackInfo(1L, 2, "und", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())
        val candidateAudio = TrackInfo(1L, 2, "und", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())

        val files = listOf(
            FileRowState(
                uri = seedUri, displayName = "seed.mkv", sizeBytes = 100L, isMkv = true, isChecked = true,
                audioTracks = listOf(seedAudio), currentSpec = EditSpec(1L, null, false), chosenSpec = EditSpec(1L, null, false),
                audioChoice = AudioChoice.Track(1L), subChoice = SubChoice.KeepCurrent
            ),
            FileRowState(
                uri = candidateUri, displayName = "candidate.mkv", sizeBytes = 200L, isMkv = true, isChecked = false,
                audioTracks = listOf(candidateAudio)
            )
        )

        // Set the files list in the real VM using reflection
        val filesField = realViewModel.javaClass.getDeclaredField("_filesList")
        filesField.isAccessible = true
        (filesField.get(realViewModel) as MutableStateFlow<List<FileRowState>>).value = files

        // Call applyToSimilar
        realViewModel.applyToSimilar(seedUri)

        // Verify matches
        val candidates = realViewModel.filesList.value
        val candidate = candidates.find { it.uri == candidateUri }!!
        
        // Assert: apply-to-similar works for untagged audio, candidate matched, no refusal
        assertTrue(candidate.isChecked)
        assertEquals(1L, candidate.chosenSpec?.defaultAudioTrackNumber)
        assertNull(realViewModel.applyHint.value)

        // Scenario 2: Audio-only (audio=a track, subtitle=Keep current) -> matched files' subtitles UNCHANGED
        val candidateAudio2 = TrackInfo(1L, 2, "und", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())
        val candidateSub2 = TrackInfo(2L, 17, "eng", 1, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList())
        val files2 = listOf(
            FileRowState(
                uri = seedUri, displayName = "seed.mkv", sizeBytes = 100L, isMkv = true, isChecked = true,
                audioTracks = listOf(seedAudio), currentSpec = EditSpec(1L, 2L, false), chosenSpec = EditSpec(1L, 2L, false),
                audioChoice = AudioChoice.Track(1L), subChoice = SubChoice.KeepCurrent // subtitle Keep current
            ),
            FileRowState(
                uri = candidateUri, displayName = "candidate.mkv", sizeBytes = 200L, isMkv = true, isChecked = false,
                audioTracks = listOf(candidateAudio2), subtitleTracks = listOf(candidateSub2),
                currentSpec = EditSpec(1L, 2L, false)
            )
        )
        (filesField.get(realViewModel) as MutableStateFlow<List<FileRowState>>).value = files2
        realViewModel.applyToSimilar(seedUri)
        val candidate2 = realViewModel.filesList.value.find { it.uri == candidateUri }!!
        assertTrue(candidate2.isChecked)
        assertEquals(1L, candidate2.chosenSpec?.defaultAudioTrackNumber)
        // Subtitle default track should be preserved from currentSpec (2L)
        assertEquals(2L, candidate2.chosenSpec?.defaultSubtitleTrackNumber)

        // Scenario 3: Subtitle-only (audio=Keep current, subtitle=a track) -> matched files' audio UNCHANGED
        val seedSub3 = TrackInfo(2L, 17, "eng", 1, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList())
        val files3 = listOf(
            FileRowState(
                uri = seedUri, displayName = "seed.mkv", sizeBytes = 100L, isMkv = true, isChecked = true,
                audioTracks = listOf(seedAudio), subtitleTracks = listOf(seedSub3),
                currentSpec = EditSpec(1L, 2L, false), chosenSpec = EditSpec(1L, 2L, false),
                audioChoice = AudioChoice.KeepCurrent, subChoice = SubChoice.Track(2L) // audio Keep current
            ),
            FileRowState(
                uri = candidateUri, displayName = "candidate.mkv", sizeBytes = 200L, isMkv = true, isChecked = false,
                audioTracks = listOf(candidateAudio2), subtitleTracks = listOf(candidateSub2),
                currentSpec = EditSpec(1L, 2L, false)
            )
        )
        (filesField.get(realViewModel) as MutableStateFlow<List<FileRowState>>).value = files3
        realViewModel.applyToSimilar(seedUri)
        val candidate3 = realViewModel.filesList.value.find { it.uri == candidateUri }!!
        assertTrue(candidate3.isChecked)
        // Audio default track should be preserved from currentSpec (1L)
        assertEquals(1L, candidate3.chosenSpec?.defaultAudioTrackNumber)
        assertEquals(2L, candidate3.chosenSpec?.defaultSubtitleTrackNumber)

        // Scenario 4: Both audio=a track, subtitle=a track -> both changed
        val seedAudio4 = TrackInfo(1L, 2, "eng", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())
        val seedSub4 = TrackInfo(2L, 17, "eng", 1, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList())
        val candidateAudio4 = TrackInfo(2L, 2, "eng", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList()) // audio is track 2
        val candidateSub4 = TrackInfo(3L, 17, "eng", 1, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList()) // sub is track 3
        val files4 = listOf(
            FileRowState(
                uri = seedUri, displayName = "seed.mkv", sizeBytes = 100L, isMkv = true, isChecked = true,
                audioTracks = listOf(seedAudio4), subtitleTracks = listOf(seedSub4),
                currentSpec = EditSpec(1L, 2L, false), chosenSpec = EditSpec(1L, 2L, false),
                audioChoice = AudioChoice.Track(1L), subChoice = SubChoice.Track(2L)
            ),
            FileRowState(
                uri = candidateUri, displayName = "candidate.mkv", sizeBytes = 200L, isMkv = true, isChecked = false,
                audioTracks = listOf(candidateAudio4), subtitleTracks = listOf(candidateSub4),
                currentSpec = EditSpec(1L, 2L, false)
            )
        )
        (filesField.get(realViewModel) as MutableStateFlow<List<FileRowState>>).value = files4
        realViewModel.applyToSimilar(seedUri)
        val candidate4 = realViewModel.filesList.value.find { it.uri == candidateUri }!!
        assertTrue(candidate4.isChecked)
        // Both resolved to candidate's own track numbers
        assertEquals(2L, candidate4.chosenSpec?.defaultAudioTrackNumber)
        assertEquals(3L, candidate4.chosenSpec?.defaultSubtitleTrackNumber)
    }

    @Test
    fun chipShowsResolvedAudioAndSub() {
        val file1 = FileRowState(
            uri = "content://test/file1.mkv",
            displayName = "file1.mkv",
            sizeBytes = 1000L,
            isMkv = true,
            audioTracks = listOf(TrackInfo(1L, 2, "eng", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())),
            subtitleTracks = listOf(TrackInfo(2L, 17, "fra", 0, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList())),
            currentSpec = EditSpec(1L, null, false),
            chosenSpec = EditSpec(1L, 2L, true),
            matchState = RowState.MATCHED
        )
        val file2 = FileRowState(
            uri = "content://test/file2.mkv",
            displayName = "file2.mkv",
            sizeBytes = 1000L,
            isMkv = true,
            audioTracks = listOf(TrackInfo(3L, 2, "spa", 1, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList())),
            subtitleTracks = listOf(TrackInfo(2L, 17, "fra", 0, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList())),
            currentSpec = EditSpec(3L, 2L, false),
            chosenSpec = EditSpec(3L, null, false),
            matchState = RowState.MATCHED
        )

        composeTestRule.setContent {
            androidx.compose.foundation.layout.Column {
                FileRowItem(file = file1, onToggle = {}, onClick = {})
                FileRowItem(file = file2, onToggle = {}, onClick = {})
            }
        }

        // Assert file1 chips: what will play first
        composeTestRule.onNodeWithText("Audio: English").assertExists()
        composeTestRule.onNodeWithText("Subs: French, forced").assertExists()

        // Assert file2 chips: the same
        composeTestRule.onNodeWithText("Audio: Spanish").assertExists()
        composeTestRule.onNodeWithText("Subs: Off").assertExists()

        // Assert old target line "→" does NOT exist
        composeTestRule.onNodeWithText("→", substring = true).assertDoesNotExist()
    }

    @Test
    fun chipShowsCurrentDefaultWhenNoChosenSpec() {
        val file1 = FileRowState(
            uri = "content://test/file1.mkv",
            displayName = "file1.mkv",
            sizeBytes = 1000L,
            isMkv = true,
            audioTracks = listOf(
                TrackInfo(1L, 2, "eng", 0, 0, "Audio 1", "E-AC3", 0L, null, null, 0L, emptyList()),
                TrackInfo(2L, 2, "eng", 1, 0, "Audio 2", "E-AC3", 0L, null, null, 0L, emptyList()) // flagDefault=1
            ),
            subtitleTracks = listOf(
                TrackInfo(3L, 17, "fra", 0, 0, "Sub 1", "SRT", 0L, null, null, 0L, emptyList()) // implied first in doc order
            ),
            currentSpec = EditSpec(2L, 3L, false),
            chosenSpec = null,
            matchState = RowState.UNCHECKED,
            status = "UNCHANGED",
            reason = "no kor subtitle"
        )

        composeTestRule.setContent {
            FileRowItem(
                file = file1,
                onToggle = {},
                onClick = {}
            )
        }

        // Should show current default audio (Track 2) and implied default subtitle (Track 3)
        composeTestRule.onNodeWithText("Audio: English, track 2").assertExists()
        composeTestRule.onNodeWithText("Subs: French").assertExists()

        // Assert reason text is preserved
        composeTestRule.onNodeWithText("no kor subtitle").assertExists()
    }

    @Test
    fun theEditorCanUseItsChoiceForSimilarFiles() {
        var used: AudioChoice? = null
        val file = FileRowState(
            "uri1", "film.mkv", 100L, true,
            audioTracks = listOf(TrackInfo(1L, 2, "eng", 1, 0, null, "A_AC3", 0L, null, null, 0L, emptyList()))
        )
        composeTestRule.setContent {
            TrackEditorScreen(file, AudioChoice.KeepCurrent, SubChoice.KeepCurrent, false, { _, _, _ -> }, {}, { _, _, _ -> }, { audio, _, _ -> used = audio })
        }
        composeTestRule.onAllNodesWithText("English · AC3").onLast().performClick()
        composeTestRule.onNodeWithText("Use for similar files").performScrollTo().performClick()
        assertEquals(AudioChoice.Track(1L), used)
    }

    @Test
    fun aFolderWithoutMkvFilesOffersAnotherPick() {
        val files = listOf(FileRowState("uri1", "notes.txt", 100L, false, isChecked = false, status = "SKIPPED", reason = "not-mkv"))
        val mockViewModel = mockk<DefaultTracksViewModel>(relaxed = true)
        every { mockViewModel.uiState } returns MutableStateFlow(DefaultTracksUiState.ReadyList())
        every { mockViewModel.filesList } returns MutableStateFlow(files)
        every { mockViewModel.drafts } returns MutableStateFlow(emptyMap())
        every { mockViewModel.scanNotice } returns null
        composeTestRule.setContent { DefaultTracksFlowScreen(mockViewModel, onBack = {}) }
        composeTestRule.onNodeWithText("No MKV files here").assertExists()
        composeTestRule.onNodeWithText("Pick something else").performClick()
        io.mockk.verify(exactly = 1) { mockViewModel.cancelToPicker() }
    }

    @Test
    fun aWaitingBatchSaysSo() {
        val files = listOf(FileRowState("uri1", "film.mkv", 100L, true, status = "WILL_CHANGE"))
        composeTestRule.setContent { ApplyingPage(DefaultTracksUiState.Applying("job", 0f, isWaiting = true), files, onCancel = {}) }
        composeTestRule.onNodeWithText("Waiting for its turn").assertExists()
        composeTestRule.onNodeWithText("0 of 1 · 0%").assertExists()
    }
}
