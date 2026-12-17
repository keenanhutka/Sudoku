package com.keenanhutka.seniorsudoku.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.keenanhutka.seniorsudoku.game.Game
import kotlinx.coroutines.flow.first

private val Context.puzzleMemory by preferencesDataStore(name = "saved_puzzle")
private val puzzleKey = stringPreferencesKey("puzzle")

/** The one saved puzzle on this phone. A bad copy is thrown away. */
internal class PuzzleStore(private val context: Context) {
    suspend fun read(): SavedPuzzle? {
        val text = context.puzzleMemory.data.first()[puzzleKey] ?: return null
        val saved = decodeSaved(text)
        if (saved == null || Game.restore(saved.record) == null) {
            clear()
            return null
        }
        return saved
    }

    suspend fun write(saved: SavedPuzzle) {
        val text = encodeSaved(saved)
        context.puzzleMemory.edit { it[puzzleKey] = text }
    }

    suspend fun clear() {
        context.puzzleMemory.edit { it.remove(puzzleKey) }
    }
}
