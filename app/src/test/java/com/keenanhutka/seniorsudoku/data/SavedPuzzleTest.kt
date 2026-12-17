package com.keenanhutka.seniorsudoku.data

import com.keenanhutka.seniorsudoku.engine.Level
import com.keenanhutka.seniorsudoku.engine.newPuzzle
import com.keenanhutka.seniorsudoku.game.Game
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SavedPuzzleTest {
    private val puzzle = newPuzzle(Level.Easy, Random(1))

    @Test
    fun aSavedPuzzleComesBackWithUndo() {
        val hole = (0 until 81).first { puzzle.board[it] == 0 }
        val started = Game.start(puzzle)
        val free = (1..9).first { !started.noteIsBlocked(hole, it) }
        val game = started.toggleNote(hole, free).enterDigit(hole, 2)
        val saved = SavedPuzzle(
            today = true,
            selected = hole,
            notesOn = false,
            held = hole to setOf(5, 2),
            record = game.toRecord(),
        )
        val back = decodeSaved(encodeSaved(saved))
        val restored = Game.restore(back!!.record)
        assertEquals(true, back.today)
        assertEquals(hole, back.selected)
        assertEquals(false, back.notesOn)
        assertEquals(hole to setOf(2, 5), back.held)
        assertEquals(game.board.toText(), restored!!.board.toText())
        assertTrue(restored.notesAt(hole).isEmpty())
        assertTrue(restored.canUndo())
        val undone = restored.undo()
        assertEquals(0, undone.board[hole])
        assertEquals(setOf(free), undone.notesAt(hole))
        assertEquals(puzzle.board.toText(), undone.undo().board.toText())
    }

    @Test
    fun aBadCopyIsRejected() {
        val game = Game.start(puzzle)
        val text = encodeSaved(
            SavedPuzzle(false, null, false, null, game.toRecord()),
        )
        assertNull(decodeSaved("nope"))
        assertNull(decodeSaved(text.replace("v1", "v2")))
        assertNull(decodeSaved(text.replace("selected -", "selected 99")))
        val filled = (0 until 81).first { puzzle.board[it] != 0 }
        val notes = game.toRecord().notes.toMutableList()
        notes[filled] = "1"
        assertNull(Game.restore(game.toRecord().copy(notes = notes)))
    }

    @Test
    fun aVeryLongUndoListKeepsTheNewestSteps() {
        val game = Game.start(puzzle)
        val start = game.toRecord()
        val hole = (0 until 81).first { puzzle.board[it] == 0 }
        fun withDigit(digit: Char): String {
            val chars = start.board.toCharArray()
            chars[hole] = digit
            return String(chars)
        }
        val history = List(401) { index ->
            val digit = when (index) {
                0 -> '1'
                400 -> '2'
                else -> '0'
            }
            withDigit(digit) to start.notes
        }
        val back = decodeSaved(
            encodeSaved(SavedPuzzle(false, null, false, null, start.copy(history = history))),
        )
        assertEquals(400, back!!.record.history.size)
        assertEquals('0', back.record.history.first().first[hole])
        assertEquals('2', back.record.history.last().first[hole])
        assertTrue(Game.restore(back.record) != null)
    }
}
