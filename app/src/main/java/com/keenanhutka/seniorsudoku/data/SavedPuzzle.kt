package com.keenanhutka.seniorsudoku.data

import com.keenanhutka.seniorsudoku.engine.Level
import com.keenanhutka.seniorsudoku.game.GameRecord

/**
 * What is kept when the app is closed.
 * A hint sentence and a check sentence are not kept. The numbers are.
 */
internal data class SavedPuzzle(
    val today: Boolean,
    val selected: Int?,
    val notesOn: Boolean,
    val held: Pair<Int, Set<Int>>?,
    val record: GameRecord,
)

private const val FORMAT = "v1"
private const val MAX_HISTORY = 400

/** One block of text. A bad block is rejected rather than half-read. */
internal fun encodeSaved(saved: SavedPuzzle): String = buildString {
    appendLine(FORMAT)
    appendLine("today ${if (saved.today) 1 else 0}")
    appendLine("level ${saved.record.level.name}")
    appendLine("selected ${saved.selected ?: "-"}")
    appendLine("notes ${if (saved.notesOn) 1 else 0}")
    val held = saved.held
    if (held == null || held.second.isEmpty()) {
        appendLine("held -")
    } else {
        appendLine("held ${held.first} ${held.second.filter { it in 1..9 }.sorted().joinToString(",")}")
    }
    appendLine("clues ${saved.record.clues}")
    appendLine("solution ${saved.record.solution}")
    appendLine("board ${saved.record.board}")
    appendLine("pencil ${saved.record.notes.joinToString(",")}")
    // A very long undo list used to make the file unreadable, and the next open deleted it.
    val history = saved.record.history.takeLast(MAX_HISTORY)
    appendLine("past ${history.size}")
    for ((board, notes) in history) {
        appendLine(board)
        appendLine(notes.joinToString(","))
    }
}

/** Null when the text is not a puzzle this app wrote. */
internal fun decodeSaved(text: String): SavedPuzzle? {
    val lines = text.lines().filter { it.isNotEmpty() }
    var index = 0
    fun take(): String? = if (index < lines.size) lines[index++] else null
    fun word(prefix: String): String? {
        val line = take() ?: return null
        if (!line.startsWith(prefix)) return null
        return line.substring(prefix.length)
    }
    if (take() != FORMAT) return null
    val today = when (word("today ")) {
        "1" -> true
        "0" -> false
        else -> return null
    }
    val levelName = word("level ") ?: return null
    val level = Level.entries.firstOrNull { it.name == levelName } ?: return null
    val selectedText = word("selected ") ?: return null
    val selected = if (selectedText == "-") {
        null
    } else {
        val cell = selectedText.toIntOrNull() ?: return null
        if (cell !in 0 until 81) return null
        cell
    }
    val notesOn = when (word("notes ")) {
        "1" -> true
        "0" -> false
        else -> return null
    }
    val heldText = word("held ") ?: return null
    val held = if (heldText == "-") {
        null
    } else {
        val parts = heldText.split(" ")
        if (parts.size != 2) return null
        val cell = parts[0].toIntOrNull() ?: return null
        if (cell !in 0 until 81) return null
        val digits = linkedSetOf<Int>()
        for (token in parts[1].split(",")) {
            if (token.isEmpty()) return null
            val digit = token.toIntOrNull() ?: return null
            if (digit !in 1..9 || !digits.add(digit)) return null
        }
        if (digits.isEmpty()) return null
        cell to digits
    }
    val clues = word("clues ") ?: return null
    val solution = word("solution ") ?: return null
    val board = word("board ") ?: return null
    val pencil = word("pencil ") ?: return null
    val pastText = word("past ") ?: return null
    val past = pastText.toIntOrNull() ?: return null
    if (past !in 0..MAX_HISTORY) return null
    val notes = splitCells(pencil) ?: return null
    val history = ArrayList<Pair<String, List<String>>>(past)
    repeat(past) {
        val pastBoard = take() ?: return null
        val pastNotes = splitCells(take() ?: return null) ?: return null
        history.add(pastBoard to pastNotes)
    }
    if (index != lines.size) return null
    return SavedPuzzle(
        today = today,
        selected = selected,
        notesOn = notesOn,
        held = held,
        record = GameRecord(
            level = level,
            clues = clues,
            solution = solution,
            board = board,
            notes = notes,
            history = history,
        ),
    )
}

/** 81 cells. Empty cells are empty strings between the commas. */
private fun splitCells(text: String): List<String>? {
    val cells = text.split(",")
    if (cells.size != 81) return null
    return cells
}
