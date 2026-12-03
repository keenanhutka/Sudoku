package com.keenanhutka.seniorsudoku.ui

import com.keenanhutka.seniorsudoku.engine.Board

/** Words TalkBack reads for one square. Rows and columns start at 1. */
fun cellLabel(
    index: Int,
    digit: Int,
    given: Boolean,
    wrong: Boolean,
    notes: Set<Int>,
    selected: Boolean,
): String {
    require(index in 0 until Board.CELL_COUNT) { "Cell is out of range." }
    val row = index / Board.SIZE + 1
    val column = index % Board.SIZE + 1
    val body = when {
        given && digit != 0 -> "given $digit"
        digit == 0 && notes.isEmpty() -> "empty"
        digit == 0 -> "notes ${notes.sorted().joinToString(", ")}"
        wrong -> "$digit, wrong"
        else -> digit.toString()
    }
    val selectedWord = if (selected) ", selected" else ""
    return "Row $row, column $column, $body$selectedWord"
}

/** Pencil marks stay in the game. A hint is the only claim about that square. */
internal fun notesWhileHint(hintOnThisSquare: Boolean, notes: Set<Int>): Set<Int> =
    if (hintOnThisSquare) emptySet() else notes

/** The line under the title. Null means nothing is selected. */
fun selectionLine(
    index: Int?,
    digit: Int,
    given: Boolean,
    wrong: Boolean,
    notes: Set<Int> = emptySet(),
    heldOff: Set<Int> = emptySet(),
    blockedNotes: Set<Int> = emptySet(),
): String {
    if (index == null) return "Tap a square."
    require(index in 0 until Board.CELL_COUNT) { "Cell is out of range." }
    val row = index / Board.SIZE + 1
    val column = index % Board.SIZE + 1
    val where = "Row $row, column $column."
    val notesLine = if (digit == 0 && notes.isNotEmpty()) {
        "Notes ${notes.sorted().joinToString(", ")}."
    } else {
        null
    }
    val state = when {
        digit == 0 -> null
        given -> "Given $digit."
        wrong -> "$digit is wrong."
        else -> "$digit is entered. Erase to change it."
    }
    val off = (heldOff - digit).filter { it in 1..9 }.toSet()
    val parts = listOfNotNull(
        where,
        state,
        staysOffSentence(off.intersect(notes)),
        heldOffSentence(off - notes),
        blockedNoteSentence(blockedNotes - notes),
        notesLine,
    )
    return parts.joinToString(" ")
}

/** Names the number keys that will not type in this square. */
internal fun heldOffSentence(numbers: Set<Int>): String? {
    val sorted = numbers.filter { it in 1..9 }.sorted()
    if (sorted.isEmpty()) return null
    val names = when (sorted.size) {
        1 -> sorted[0].toString()
        2 -> "${sorted[0]} and ${sorted[1]}"
        else -> sorted.dropLast(1).joinToString(", ") + ", and " + sorted.last()
    }
    val verb = if (sorted.size == 1) "is" else "are"
    return "$names $verb not for this square."
}

/** A pencil mark can stay. The number key still will not type it. */
internal fun staysOffSentence(numbers: Set<Int>): String? {
    val sorted = numbers.filter { it in 1..9 }.sorted()
    if (sorted.isEmpty()) return null
    val names = when (sorted.size) {
        1 -> sorted[0].toString()
        2 -> "${sorted[0]} and ${sorted[1]}"
        else -> sorted.dropLast(1).joinToString(", ") + ", and " + sorted.last()
    }
    val verb = if (sorted.size == 1) "key stays" else "keys stay"
    return "The $names $verb off."
}

/** Names a note key that will not add, because that digit is already placed nearby. */
internal fun blockedNoteSentence(numbers: Set<Int>): String? {
    val sorted = numbers.filter { it in 1..9 }.sorted()
    if (sorted.isEmpty()) return null
    val names = when (sorted.size) {
        1 -> sorted[0].toString()
        2 -> "${sorted[0]} and ${sorted[1]}"
        else -> sorted.dropLast(1).joinToString(", ") + ", and " + sorted.last()
    }
    val stay = if (sorted.size == 1) "Key stays off" else "Keys stay off"
    // One number can take the full sentence. A long list needs a shorter one, so it
    // cannot stop on "in this row" and hide the column and the box.
    val where = if (sorted.size == 1) {
        "That number is already in this row, column, or box."
    } else {
        // "Each" alone can mean each key. "The" is the row just named, not any row.
        "Each number is in the row, column, or box."
    }
    return "$stay: $names. $where"
}

/** What TalkBack calls the tap. A second tap removes the mark. It does not erase the number. */
fun selectionAction(selected: Boolean): String = if (selected) "Deselect" else "Select"

/** TalkBack on a marked square. A second tap keeps a hint or a wrong-number warning. */
fun cellTapAction(marked: Boolean, hintShowing: Boolean, mistakeShowing: Boolean = false): String = when {
    marked && hintShowing -> "Keep the hint"
    marked && mistakeShowing -> "Keep this square"
    else -> selectionAction(marked)
}

/** What TalkBack calls the tap on the Notes button. The label shows the current state. */
fun notesButtonAction(notesOn: Boolean): String = if (notesOn) "Turn notes off" else "Turn notes on"

/** A dim tool keeps its name and adds why it will not take a tap. */
internal fun toolDescription(text: String, enabled: Boolean, reason: String?): String {
    if (enabled || reason.isNullOrEmpty()) return text
    return "$text, $reason"
}

/** The sentence under the title after Check my numbers. */
fun mistakeMessage(count: Int, unfinished: Boolean = false): String {
    require(count >= 0) { "A mistake count cannot be negative." }
    return when {
        count == 1 -> "1 number looks wrong."
        count > 1 -> "$count numbers look wrong."
        unfinished -> "No mistakes. The puzzle is not finished."
        else -> "No mistakes."
    }
}

/** Check on a stuck board keeps the no-hint fact, so Hint does not light up again. */
internal const val NoMistakesNoHint =
    "No mistakes. The puzzle is not finished. No simple hint right now."

internal fun checkNotice(count: Int, unfinished: Boolean, noSimpleHint: Boolean): String {
    if (count == 0 && unfinished && noSimpleHint) return NoMistakesNoHint
    return mistakeMessage(count, unfinished)
}
