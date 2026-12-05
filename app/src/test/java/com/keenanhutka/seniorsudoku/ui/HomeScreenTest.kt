package com.keenanhutka.seniorsudoku.ui

import com.keenanhutka.seniorsudoku.engine.Board
import com.keenanhutka.seniorsudoku.engine.HintResult
import com.keenanhutka.seniorsudoku.engine.HintStep
import com.keenanhutka.seniorsudoku.engine.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenTest {
    @Test
    fun theHomeScreenNamesEachPuzzleAndWhatTheTapDoes() {
        assertEquals("Today's puzzle", HomeChoice.Today.label)
        assertEquals("Play today's puzzle", HomeChoice.Today.action)
        assertEquals("Easy", HomeChoice.Easy.label)
        assertEquals("Play an easy puzzle", HomeChoice.Easy.action)
        assertEquals("Medium", HomeChoice.Medium.label)
        assertEquals("Play a medium puzzle", HomeChoice.Medium.action)
        assertEquals("Hard", HomeChoice.Hard.label)
        assertEquals("Play a hard puzzle", HomeChoice.Hard.action)
        assertEquals("Today's puzzle", playTitle(Level.Medium, today = true))
        assertEquals("Easy", playTitle(Level.Easy, today = false))
        assertEquals("Medium", playTitle(Level.Medium, today = false))
        assertEquals("Hard", playTitle(Level.Hard, today = false))
        assertEquals("This puzzle is not saved yet.", LeaveWarning)
        assertEquals(SystemBack.LeaveTheApp, systemBack(making = false, askingToLeave = false, puzzleOnScreen = false, finished = false))
        assertEquals(SystemBack.AskToLeave, systemBack(making = false, askingToLeave = false, puzzleOnScreen = true, finished = false))
        assertEquals(SystemBack.Stay, systemBack(making = false, askingToLeave = true, puzzleOnScreen = true, finished = false))
        assertEquals(SystemBack.GoHome, systemBack(making = false, askingToLeave = false, puzzleOnScreen = true, finished = true))
        assertEquals(SystemBack.StopMaking, systemBack(making = true, askingToLeave = false, puzzleOnScreen = true, finished = true))
        assertTrue(stopMakingReturnsHome(fromWellDone = false, finishedGame = true))
        assertTrue(stopMakingReturnsHome(fromWellDone = false, finishedGame = false))
        assertFalse(stopMakingReturnsHome(fromWellDone = true, finishedGame = true))
        assertTrue(stopMakingReturnsHome(fromWellDone = true, finishedGame = false))
        assertEquals("Undo", toolDescription("Undo", enabled = true, reason = "nothing to undo"))
        assertEquals("Undo, nothing to undo", toolDescription("Undo", enabled = false, reason = "nothing to undo"))
        assertEquals("Hint, a hint is showing", toolDescription("Hint", enabled = false, reason = "a hint is showing"))
        assertEquals("Notes off", toolDescription("Notes off", enabled = false, reason = null))
        assertEquals(12f, toolTextFloor(fontScale = 1f, maxSp = 18f), 0.01f)
        assertEquals(6f, toolTextFloor(fontScale = 2f, maxSp = 18f), 0.01f)
        assertEquals(12f, toolTextFloor(fontScale = 0.5f, maxSp = 18f), 0.01f)
        assertEquals("a hint is showing", hintToolReason(hintShowing = true, message = null))
        assertEquals("fix a wrong number first", hintToolReason(hintShowing = false, message = HintMistake))
        assertEquals("no simple hint right now", hintToolReason(hintShowing = false, message = NoHint))
        assertEquals("no simple hint right now", hintToolReason(hintShowing = false, message = NoMistakesNoHint))
        assertEquals(
            "no simple hint right now",
            hintToolReason(hintShowing = false, message = BlockedNote, savedNoHint = NoHint),
        )
        assertEquals(
            "fix a wrong number first",
            hintToolReason(hintShowing = false, message = BlockedNote, savedNoHint = HintMistake),
        )
        assertEquals(
            "fix a wrong number first",
            hintToolReason(hintShowing = false, message = BlockedNote, savedNoHint = "1 number looks wrong."),
        )
        assertNull(hintToolReason(hintShowing = false, message = BlockedNote))
        assertEquals(NoMistakesNoHint, messageAfterBlockedNote(NoMistakesNoHint, stuck = true))
        assertEquals(NoHint, messageAfterBlockedNote(NoHint, stuck = true))
        assertNull(messageAfterBlockedNote(NoHint, stuck = false))
        assertNull(messageAfterBlockedNote(null, stuck = true))
        assertEquals(HintMistake, messageAfterBlockedNote(HintMistake, stuck = false, wrongCount = 1))
        assertTrue(mistakeOnScreen(HintMistake))
        assertTrue(mistakeOnScreen(BlockedNote, covered = HintMistake))
        assertTrue(mistakeOnScreen(BlockedNote, covered = "1 number looks wrong."))
        assertFalse(mistakeOnScreen(BlockedNote, covered = NoHint))
        assertFalse(mistakeOnScreen(NoHint))
        assertEquals(
            "1 number looks wrong.",
            messageAfterBlockedNote("2 numbers look wrong.", stuck = false, wrongCount = 1),
        )
        assertNull(messageAfterBlockedNote(HintMistake, stuck = true, wrongCount = 0))
        assertTrue(stillNoSimpleHint(NoHint, complete = false, wrongCount = 0, hint = null))
        assertTrue(stillNoSimpleHint(NoMistakesNoHint, complete = false, wrongCount = 0, hint = null))
        assertFalse(stillNoSimpleHint(NoHint, complete = false, wrongCount = 0, hint = HintResult.MistakeFound(0)))
        assertFalse(stillNoSimpleHint(NoHint, complete = true, wrongCount = 0, hint = null))
        assertFalse(stillNoSimpleHint(NoHint, complete = false, wrongCount = 1, hint = null))
        assertFalse(stillNoSimpleHint("No mistakes.", complete = false, wrongCount = 0, hint = null))
        assertNull(hintToolReason(hintShowing = false, message = "No mistakes."))
    }

    @Test
    fun aHintNamesTheStepAndAWrongNumberBlocksIt() {
        val step = HintStep("Naked single", 4, 8, 2, "In row 4, the digit 2 has only one place to go: column 8.")
        val hint = HintResult.Single(step)
        assertEquals(step.sentence, hintMessage(hint))
        assertEquals(34, hintIndex(hint))
        assertEquals(HintMistake, hintMessage(HintResult.MistakeFound(40)))
        assertEquals(NoHint, hintMessage(null))
        assertEquals(null, hintIndex(null))
        assertEquals(40, hintIndex(HintResult.MistakeFound(40)))
        assertFalse(keepNotesOn(notesOn = true, hint))
        assertFalse(keepNotesOn(notesOn = true, HintResult.MistakeFound(40)))
        assertTrue(keepNotesOn(notesOn = true, null))
        assertFalse(keepNotesOn(notesOn = false, hint))
        assertEquals(34 to false, selectionAfterTap(selected = 34, tapped = 34, hintShowing = true))
        assertEquals(0 to true, selectionAfterTap(selected = 34, tapped = 0, hintShowing = true))
        assertEquals(null to false, selectionAfterTap(selected = 34, tapped = 34, hintShowing = false))
        assertEquals(34 to false, selectionAfterTap(selected = 34, tapped = 34, hintShowing = false, mistakeShowing = true))
        assertEquals(0 to false, selectionAfterTap(selected = 34, tapped = 0, hintShowing = false, mistakeShowing = true))
        val kept = noticeAfterChange(HintMistake, listOf(12, 20), unfinished = true)
        assertEquals(HintMistake, kept.message)
        assertEquals(12, kept.mark)
        assertEquals(null, noticeAfterChange(HintMistake, emptyList(), unfinished = true).message)
        val counted = noticeAfterChange("1 number looks wrong.", listOf(4, 9), unfinished = true)
        assertEquals("2 numbers look wrong.", counted.message)
        assertEquals(4, counted.mark)
        assertEquals(9, noticeAfterChange("1 number looks wrong.", listOf(4, 9), unfinished = true, selected = 9).mark)
        assertEquals(4, noticeAfterChange("1 number looks wrong.", listOf(4, 9), unfinished = true, selected = 3).mark)
        assertEquals(9, noticeAfterChange("1 number looks wrong.", listOf(4), unfinished = true, selected = 9, selectedDigit = 0).mark)
        assertEquals(4, noticeAfterChange("1 number looks wrong.", listOf(4), unfinished = true, selected = 9, selectedDigit = 8).mark)
        assertEquals(null, noticeAfterChange(HintMistake, emptyList(), unfinished = true, selected = 9, selectedDigit = 0).message)
        assertEquals(null, noticeAfterChange("1 number looks wrong.", emptyList(), unfinished = true, selected = 9, selectedDigit = 0).message)
        assertEquals(null, noticeAfterChange("1 number looks wrong.", emptyList(), unfinished = true).message)
        assertEquals(null, noticeAfterChange("Row 4 can only be a 2.", listOf(4), unfinished = true).message)
        assertTrue(askingToFix(HintMistake))
        assertTrue(askingToFix("1 number looks wrong."))
        assertTrue(askingToFix(mistakeMessage(3)))
        assertFalse(askingToFix("No mistakes."))
        assertFalse(askingToFix(null))
        assertTrue(notesLocked(HintMistake, hintShowing = false))
        assertTrue(notesLocked("1 number looks wrong.", hintShowing = false))
        assertTrue(notesLocked("Row 4, column 8 can only be a 2.", hintShowing = true))
        assertFalse(notesLocked("Row 4, column 8 can only be a 2.", hintShowing = false))
        assertFalse(notesLocked(null, hintShowing = false))
        assertTrue(notesLocked(BlockedNote, hintShowing = false, covered = HintMistake))
        assertTrue(notesLocked(BlockedNote, hintShowing = false, covered = "1 number looks wrong."))
        assertFalse(notesLocked(BlockedNote, hintShowing = false, covered = NoHint))
        assertFalse(notesLocked(BlockedNote, hintShowing = false))
        val empty = Board.fromText("0".repeat(Board.CELL_COUNT))
        val wrong = empty.withDigit(4, 5)
        assertTrue(keepTeachingHint(hintShowing = true, empty, wrong, selected = 4, selectedWrong = true))
        assertFalse(keepTeachingHint(hintShowing = true, empty, wrong, selected = 4, selectedWrong = false))
        assertTrue(keepTeachingHint(hintShowing = true, empty, empty, selected = 4, selectedWrong = false))
        assertFalse(keepTeachingHint(hintShowing = true, empty, empty.withDigit(0, 1), selected = 4, selectedWrong = false))
        assertFalse(keepTeachingHint(hintShowing = false, empty, wrong, selected = 4, selectedWrong = true))
        assertTrue(warningAfterLeavingHint(clearHint = true, leftCellWrong = true))
        assertFalse(warningAfterLeavingHint(clearHint = true, leftCellWrong = false))
        assertFalse(warningAfterLeavingHint(clearHint = false, leftCellWrong = true))
        val blocked = setOf(5, 3)
        assertTrue(heldOffDigit(5, 10, boardDigit = 0, heldCell = 10, heldNumbers = blocked))
        assertTrue(heldOffDigit(3, 10, boardDigit = 7, heldCell = 10, heldNumbers = blocked))
        assertFalse(heldOffDigit(2, 10, boardDigit = 0, heldCell = 10, heldNumbers = blocked))
        assertFalse(heldOffDigit(5, 11, boardDigit = 0, heldCell = 10, heldNumbers = blocked))
        assertFalse(heldOffDigit(5, 10, boardDigit = 5, heldCell = 10, heldNumbers = blocked))
        assertFalse(heldOffDigit(5, 10, boardDigit = 0, heldCell = -1, heldNumbers = emptySet()))
        val held = 10 to blocked
        assertEquals(held, releaseHeldOff(held, next = null))
        assertEquals(held, releaseHeldOff(held, next = 10))
        assertEquals(null, releaseHeldOff(held, next = 11))
        assertEquals(setOf(3), activeHeldNumbers(held, cell = 10, hintDigit = 5))
        assertEquals(emptySet<Int>(), activeHeldNumbers(10 to setOf(5), cell = 10, hintDigit = 5))
        assertEquals(setOf(5, 3), activeHeldNumbers(held, cell = 10, hintDigit = 0))
        assertEquals(emptySet<Int>(), activeHeldNumbers(held, cell = 11, hintDigit = 5))
        assertEquals(emptySet<Int>(), activeHeldNumbers(null, cell = 10, hintDigit = 5))
        assertEquals(10 to setOf(3), dropHeldDigit(held, cell = 10, digit = 5))
        assertEquals(null, dropHeldDigit(10 to setOf(5), cell = 10, digit = 5))
        assertEquals(held, dropHeldDigit(held, cell = 11, digit = 5))
        assertEquals(held, dropHeldDigit(held, cell = 10, digit = 9))
        assertEquals(10 to setOf(5), heldOffAfterUndo(held, restoredDigit = 3))
        assertEquals(null, heldOffAfterUndo(10 to setOf(5), restoredDigit = 5))
        assertEquals(held, heldOffAfterUndo(held, restoredDigit = 0))
        assertEquals(held, blockRemovedDigit(10 to setOf(5), 10, 3))
        assertTrue(showMistakeAfterHint(wasHint = true, wrongCount = 1))
        assertFalse(showMistakeAfterHint(wasHint = true, wrongCount = 0))
        assertFalse(showMistakeAfterHint(wasHint = false, wrongCount = 2))
        assertEquals(56f, noticeHeight(linePx = 28f, capPx = 56f), 0f)
        assertEquals(36f, noticeHeight(linePx = 36f, capPx = 56f), 0f)
        assertEquals(70f, noticeHeight(linePx = 70f, capPx = 56f), 0f)
        val large = 28f * 1.3f * 1.5f
        assertEquals(large * 3f, noticeHeight(large, large * 3f), 0.1f)
    }
}
