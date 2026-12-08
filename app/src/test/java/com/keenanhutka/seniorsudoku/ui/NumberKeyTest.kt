package com.keenanhutka.seniorsudoku.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberKeyTest {
    @Test
    fun aKeyWorksOnlyOnAMarkedSquareThatIsNotAClue() {
        assertFalse(keysAcceptDigit(hasSelection = false, given = false))
        assertFalse(keysAcceptDigit(hasSelection = true, given = true))
        assertTrue(keysAcceptDigit(hasSelection = true, given = false))
        assertFalse(keysAcceptDigit(hasSelection = true, given = false, notesOn = true, cellEmpty = false))
        assertTrue(keysAcceptDigit(hasSelection = true, given = false, notesOn = true, cellEmpty = true))
    }

    @Test
    fun eraseWorksOnlyWhenTheSquareHasANumberOrANote() {
        assertFalse(canEraseCell(hasSelection = false, given = false, hasDigit = false, hasNotes = false))
        assertFalse(canEraseCell(hasSelection = true, given = true, hasDigit = true, hasNotes = false))
        assertFalse(canEraseCell(hasSelection = true, given = false, hasDigit = false, hasNotes = false))
        assertTrue(canEraseCell(hasSelection = true, given = false, hasDigit = true, hasNotes = false))
        assertTrue(canEraseCell(hasSelection = true, given = false, hasDigit = false, hasNotes = true))
        assertFalse(
            canEraseCell(
                hasSelection = true,
                given = false,
                hasDigit = false,
                hasNotes = notesWhileHint(true, setOf(1, 4)).isNotEmpty(),
            ),
        )
    }

    @Test
    fun theNumberAlreadyInTheSquareIsNotOfferedAgain() {
        assertFalse(digitKeyEnabled(padEnabled = false, notesOn = false, alreadyEntered = false))
        assertFalse(digitKeyEnabled(padEnabled = true, notesOn = false, alreadyEntered = true))
        assertTrue(digitKeyEnabled(padEnabled = true, notesOn = false, alreadyEntered = true, wrong = true))
        assertFalse(digitKeyEnabled(padEnabled = true, notesOn = false, alreadyEntered = false, heldOff = true))
        assertFalse(digitKeyEnabled(padEnabled = true, notesOn = false, alreadyEntered = false, needsErase = true))
        assertTrue(eraseFirstKey(notesOn = false, given = false, cellDigit = 3, cellWrong = false, digit = 4))
        assertFalse(eraseFirstKey(notesOn = false, given = false, cellDigit = 3, cellWrong = false, digit = 3))
        assertFalse(eraseFirstKey(notesOn = false, given = false, cellDigit = 3, cellWrong = true, digit = 4))
        assertFalse(eraseFirstKey(notesOn = true, given = false, cellDigit = 3, cellWrong = false, digit = 4))
        assertTrue(digitKeyEnabled(padEnabled = true, notesOn = true, alreadyEntered = false, heldOff = true))
        assertTrue(digitKeyEnabled(padEnabled = true, notesOn = false, alreadyEntered = false))
        assertTrue(digitKeyEnabled(padEnabled = true, notesOn = true, alreadyEntered = false))
        assertFalse(digitKeyEnabled(padEnabled = true, notesOn = true, alreadyEntered = false, blockedNote = true))
        assertTrue(digitKeyEnabled(padEnabled = true, notesOn = true, alreadyEntered = true))
        assertTrue(wrongKeyOutlined(wrong = true))
        assertFalse(wrongKeyOutlined(wrong = false))
    }

    @Test
    fun theEnteredNumberIsNamed() {
        assertEquals("5", numberKeyLabel(5, entered = false))
        assertEquals("5, erase to change it.", numberKeyLabel(5, entered = true))
        assertEquals("5, given", numberKeyLabel(5, entered = true, given = true))
        assertEquals("5, wrong", numberKeyLabel(5, entered = true, wrong = true))
        assertEquals("5, not for this square", numberKeyLabel(5, entered = false, heldOff = true))
        assertEquals("5, key stays off", numberKeyLabel(5, entered = false, heldOff = true, pencil = true))
        assertEquals(
            "5, not for this square",
            numberKeyLabel(5, entered = false, heldOff = true, pencil = 5 in notesWhileHint(true, setOf(5))),
        )
        assertEquals("4, erase first", numberKeyLabel(4, entered = false, needsErase = true))
        assertEquals("5, not for this square", numberKeyLabel(5, entered = false, heldOff = true, needsErase = true))
        assertFalse(quietHeldKey(held = true, enabled = true))
        assertTrue(quietHeldKey(held = true, enabled = false))
        assertFalse(quietKey(enabled = true))
        assertTrue(quietKey(enabled = false))
        assertTrue(keyIsSolid(entered = true, wrong = false, quiet = false))
        assertFalse(keyIsSolid(entered = true, wrong = false, quiet = true))
        assertFalse(keyIsSolid(entered = true, wrong = true, quiet = false))
        assertTrue(heldOffKey(notesOn = false, digit = 5, heldDigits = setOf(5, 3)))
        assertTrue(heldOffKey(notesOn = false, digit = 3, heldDigits = setOf(5, 3)))
        assertFalse(heldOffKey(notesOn = true, digit = 5, heldDigits = setOf(5)))
        assertEquals("5, noted", numberKeyLabel(5, entered = true, noted = true))
        assertEquals("8, given", digitKeyDescription(8, notesOn = true, cellDigit = 8, cellGiven = true, cellWrong = false, pencil = false, heldOff = false))
        assertEquals("4, given square", digitKeyDescription(4, notesOn = false, cellDigit = 8, cellGiven = true, cellWrong = false, pencil = false, heldOff = false, padEnabled = false))
        assertEquals("5, tap a square", digitKeyDescription(5, notesOn = false, cellDigit = 0, cellGiven = false, cellWrong = false, pencil = false, heldOff = false, padEnabled = false))
        assertEquals("Erase", eraseKeyDescription(eraseEnabled = true, given = false, padEnabled = true))
        assertEquals("Erase, given square", eraseKeyDescription(eraseEnabled = false, given = true, padEnabled = false))
        assertEquals("Erase, tap a square", eraseKeyDescription(eraseEnabled = false, given = false, padEnabled = false))
        assertEquals("Erase, nothing to clear", eraseKeyDescription(eraseEnabled = false, given = false, padEnabled = true))
        assertEquals("3, erase to change it.", digitKeyDescription(3, notesOn = true, cellDigit = 3, cellGiven = false, cellWrong = false, pencil = false, heldOff = false))
        assertEquals("4, erase first", digitKeyDescription(4, notesOn = true, cellDigit = 3, cellGiven = false, cellWrong = false, pencil = false, heldOff = false))
        assertEquals("5, wrong", digitKeyDescription(5, notesOn = true, cellDigit = 5, cellGiven = false, cellWrong = true, pencil = false, heldOff = false))
        assertEquals("4, erase first", digitKeyDescription(4, notesOn = true, cellDigit = 5, cellGiven = false, cellWrong = true, pencil = false, heldOff = false))
        assertEquals(
            "6, key stays off. That number is already in this row, column, or box.",
            digitKeyDescription(6, notesOn = true, cellDigit = 0, cellGiven = false, cellWrong = false, pencil = false, heldOff = false, blockedNote = true),
        )
        assertEquals("Enter", numberKeyAction(notesOn = false, noted = false))
        assertEquals("Remove", numberKeyAction(notesOn = false, noted = false, wrong = true))
        assertEquals("Add note", numberKeyAction(notesOn = true, noted = false))
        assertEquals("Remove note", numberKeyAction(notesOn = true, noted = true))
        assertEquals("Enter", keyClickLabel(enabled = true, action = "Enter"))
        assertNull(keyClickLabel(enabled = false, action = "Erase first"))
    }

    @Test
    fun aKeyRejectsANumberOutsideOneToNine() {
        assertThrows(IllegalArgumentException::class.java) { numberKeyLabel(0, entered = false) }
    }

    @Test
    fun aShortScreenShrinksTheKeysInsteadOfCoveringTheGrid() {
        assertEquals(56, fittedKeyHeight(preferredPx = 56, spacePx = 800, gapPx = 8))
        assertEquals(40, fittedKeyHeight(preferredPx = 56, spacePx = 184, gapPx = 8))
        assertEquals(1, fittedKeyHeight(preferredPx = 56, spacePx = 10, gapPx = 8))
        assertEquals(56, keySizePx(digitPx = 32, paddingPx = 24, floorPx = 56))
        assertEquals(88, keySizePx(digitPx = 64, paddingPx = 24, floorPx = 56))
        assertEquals(130, keySizePx(digitPx = 100, paddingPx = 24, floorPx = 56))
        assertEquals(48, minKeyPx(digitPx = 32, slackPx = 12, tapPx = 48))
        assertEquals(83, minKeyPx(digitPx = 64, slackPx = 12, tapPx = 48))
        assertEquals(248, keyStackPx(keyPx = 56, rows = 4, gapPx = 8))
    }
}
