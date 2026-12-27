package com.splitandmerge.mkvslice.ui.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JobSelectionTest {

    @Test
    fun theButtonsSayHowManyJobsTheyAreFor() {
        assertEquals(listOf("Select jobs", "1 selected"), listOf(selectionTitle(0), selectionTitle(1)))
        assertEquals(listOf("Cancel jobs", "Cancel 1 job", "Cancel 2 jobs"), listOf(0, 1, 2).map(::cancelButtonText))
        assertEquals(listOf("Delete jobs", "Delete 1 job", "Delete 2 jobs"), listOf(0, 1, 2).map(::deleteButtonText))
    }

    @Test
    fun theQuestionSaysThatVideosStayAndNamesTheJobsThatCannotGoYet() {
        assertTrue(deleteQuestion(0).contains("Your videos and finished parts stay where they are"))
        assertFalse(deleteQuestion(0).contains("selected"))
        assertTrue(deleteQuestion(1).contains("1 selected job still runs or waits"))
        assertTrue(deleteQuestion(2).contains("2 selected jobs still run or wait"))
    }
}
