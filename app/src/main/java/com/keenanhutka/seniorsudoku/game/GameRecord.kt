package com.keenanhutka.seniorsudoku.game

import com.keenanhutka.seniorsudoku.engine.Level

/**
 * One puzzle written down so it can be kept on the phone.
 * The history is every earlier board, oldest first, so undo still works.
 */
internal data class GameRecord(
    val level: Level,
    val clues: String,
    val solution: String,
    val board: String,
    val notes: List<String>,
    val history: List<Pair<String, List<String>>>,
)
