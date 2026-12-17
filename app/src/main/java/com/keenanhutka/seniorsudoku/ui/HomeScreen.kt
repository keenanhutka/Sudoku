package com.keenanhutka.seniorsudoku.ui

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keenanhutka.seniorsudoku.data.PuzzleStore
import com.keenanhutka.seniorsudoku.data.SavedPuzzle
import com.keenanhutka.seniorsudoku.engine.Board
import com.keenanhutka.seniorsudoku.engine.HintResult
import com.keenanhutka.seniorsudoku.engine.Level
import com.keenanhutka.seniorsudoku.engine.dailyPuzzle
import com.keenanhutka.seniorsudoku.engine.findHint
import com.keenanhutka.seniorsudoku.engine.newPuzzle
import com.keenanhutka.seniorsudoku.engine.todayPuzzleDate
import com.keenanhutka.seniorsudoku.game.Game
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private val ToolHeight = 56.dp
private val ToolShape = RoundedCornerShape(8.dp)
internal const val BlockedNote = "That number is already in this row, column, or box."
private const val CouldNotMake = "Could not make a puzzle. Try again."
internal const val LeaveWarning = "This puzzle will be cleared."
/** Numbers just removed stay off until a different square is marked. */
internal fun heldOffDigit(
    number: Int,
    cell: Int,
    boardDigit: Int,
    heldCell: Int,
    heldNumbers: Set<Int>,
): Boolean {
    if (heldCell < 0 || cell != heldCell || number !in heldNumbers) return false
    return boardDigit != number
}

/** Remember every number removed from this square, not only the latest one. */
internal fun blockRemovedDigit(held: Pair<Int, Set<Int>>?, cell: Int, number: Int): Pair<Int, Set<Int>> {
    val numbers = if (held != null && held.first == cell) held.second + number else setOf(number)
    return cell to numbers
}

/** Unmarking this square keeps the block. Marking a different square clears it. */
internal fun releaseHeldOff(held: Pair<Int, Set<Int>>?, next: Int?): Pair<Int, Set<Int>>? {
    if (held == null) return null
    if (next == null || next == held.first) return held
    return null
}

/** Typing the number a hint names ends that block. Erase must not bring it back. */
internal fun dropHeldDigit(
    held: Pair<Int, Set<Int>>?,
    cell: Int,
    digit: Int,
): Pair<Int, Set<Int>>? {
    if (held == null || held.first != cell || digit !in held.second) return held
    val left = held.second - digit
    return if (left.isEmpty()) null else held.first to left
}

/** A hint that names a number for this square lets that key type it. */
internal fun activeHeldNumbers(
    held: Pair<Int, Set<Int>>?,
    cell: Int?,
    hintDigit: Int,
): Set<Int> {
    if (held == null || cell == null || cell != held.first) return emptySet()
    return if (hintDigit in 1..9) held.second - hintDigit else held.second
}

/** Undo clears a block only for the number that came back. */
internal fun heldOffAfterUndo(held: Pair<Int, Set<Int>>?, restoredDigit: Int): Pair<Int, Set<Int>>? {
    if (held == null || restoredDigit == 0 || restoredDigit !in held.second) return held
    val left = held.second - restoredDigit
    return if (left.isEmpty()) null else held.first to left
}

internal const val HintMistake = "A number is wrong. Fix it before a hint."
internal const val NoHint = "No simple hint right now."

/** True when the sentence is asking the player to fix a wrong number. */
internal fun askingToFix(message: String?): Boolean {
    if (message == null) return false
    return message == HintMistake || message.endsWith("wrong.")
}

/** A blocked note can cover the warning. The marked square still keeps its place. */
internal fun mistakeOnScreen(message: String?, covered: String? = null): Boolean =
    askingToFix(message) || (message == BlockedNote && askingToFix(covered))

/** Why Hint is dim. Null when a tap can show a hint. */
internal fun hintToolReason(
    hintShowing: Boolean,
    message: String?,
    savedNoHint: String? = null,
): String? = when {
    hintShowing -> "a hint is showing"
    askingToFix(message) -> "fix a wrong number first"
    message == NoHint || message == NoMistakesNoHint -> "no simple hint right now"
    message == BlockedNote && askingToFix(savedNoHint) -> "fix a wrong number first"
    message == BlockedNote && (savedNoHint == NoHint || savedNoHint == NoMistakesNoHint) ->
        "no simple hint right now"
    else -> null
}

/** Put the covered sentence back when a blocked note goes away, if it is still true. */
internal fun messageAfterBlockedNote(
    savedNoHint: String?,
    stuck: Boolean,
    wrongCount: Int = 0,
    unfinished: Boolean = true,
): String? = when {
    askingToFix(savedNoHint) && wrongCount > 0 ->
        if (savedNoHint == HintMistake) HintMistake else mistakeMessage(wrongCount, unfinished)
    (savedNoHint == NoHint || savedNoHint == NoMistakesNoHint) && stuck && wrongCount == 0 -> savedNoHint
    else -> null
}

/** A no-hint sentence stays up when the next board still has no simple step. */
internal fun stillNoSimpleHint(
    message: String?,
    complete: Boolean,
    wrongCount: Int,
    hint: HintResult?,
): Boolean {
    if (message != NoHint && message != NoMistakesNoHint) return false
    if (complete || wrongCount > 0) return false
    return hint == null
}

/** The sentence Hint shows. A wrong number blocks the hint. */
internal fun hintMessage(result: HintResult?): String = when (result) {
    is HintResult.MistakeFound -> HintMistake
    is HintResult.Single -> result.step.sentence
    null -> NoHint
}

/** The square the hint is talking about. A mistake marks the first wrong square. */
internal fun hintIndex(result: HintResult?): Int? = when (result) {
    is HintResult.Single -> (result.step.row - 1) * Board.SIZE + (result.step.column - 1)
    is HintResult.MistakeFound -> result.index
    null -> null
}

/**
 * Keep a hint when only the marked square changed, and it is empty or wrong.
 * A wrong number stays under the hint so Notes cannot hide the number keys.
 */
internal fun keepTeachingHint(
    hintShowing: Boolean,
    before: Board,
    after: Board,
    selected: Int?,
    selectedWrong: Boolean,
): Boolean {
    if (!hintShowing || selected == null || selected !in 0 until Board.CELL_COUNT) return false
    for (index in 0 until Board.CELL_COUNT) {
        if (index == selected) continue
        if (before[index] != after[index]) return false
    }
    return after[selected] == 0 || selectedWrong
}

/** Leaving a hint on a wrong number keeps a warning, so Notes stay off. */
internal fun warningAfterLeavingHint(clearHint: Boolean, leftCellWrong: Boolean): Boolean =
    clearHint && leftCellWrong

internal fun notesLocked(
    message: String?,
    hintShowing: Boolean,
    covered: String? = null,
): Boolean = hintShowing || mistakeOnScreen(message, covered)

/**
 * The teaching hint did not stay, and a wrong number is on the board.
 * Show the warning instead of leaving that number with no message.
 */
internal fun showMistakeAfterHint(wasHint: Boolean, wrongCount: Int): Boolean =
    wasHint && wrongCount > 0

internal fun keepNotesOn(notesOn: Boolean, result: HintResult?): Boolean =
    notesOn && result == null

/**
 * Tapping the marked square keeps a hint or a wrong-number warning.
 * Moving to another square clears a hint. A wrong number stays wrong, so that warning stays.
 * The second value is true when the hint sentence should go away.
 */
internal fun selectionAfterTap(
    selected: Int?,
    tapped: Int,
    hintShowing: Boolean,
    mistakeShowing: Boolean = false,
): Pair<Int?, Boolean> {
    if ((hintShowing || mistakeShowing) && selected == tapped) return selected to false
    val next = if (selected == tapped) null else tapped
    return next to (hintShowing && next != selected)
}

/**
 * After a number changes, keep a wrong-number warning only while one remains.
 * A check count is updated. A hint about the next step goes away.
 */
internal data class NoticeUpdate(val message: String?, val mark: Int?)

internal fun noticeAfterChange(
    message: String?,
    wrongCells: List<Int>,
    unfinished: Boolean,
    selected: Int? = null,
    selectedDigit: Int = -1,
): NoticeUpdate {
    if (message != HintMistake && !askingToFix(message)) return NoticeUpdate(null, null)
    if (wrongCells.isEmpty()) return NoticeUpdate(null, null)
    val stay = selected != null && (selected in wrongCells || selectedDigit == 0)
    val mark = if (stay) selected else wrongCells.first()
    val text = if (message == HintMistake) HintMistake else mistakeMessage(wrongCells.size, unfinished)
    return NoticeUpdate(text, mark)
}

/** How tall the hint box is, in pixels. Never slices a line in half. */
internal fun noticeHeight(linePx: Float, capPx: Float): Float {
    if (linePx <= 0f || capPx <= 0f) return capPx.coerceAtLeast(0f)
    val ratio = capPx / linePx
    val whole = ratio.toInt()
    // A cap of three line heights can divide as 2.999. Count that line.
    val lines = if (ratio - whole >= 0.99f) whole + 1 else whole
    return linePx * lines.coerceAtLeast(1)
}

/**
 * How many lines the selection and the notice may use.
 * The grid keeps room to tap. Extra words scroll inside the box.
 * [otherPx] is everything else stacked with them: tools, the key floor, and the gaps.
 */
internal fun headerLineBudget(
    screenPx: Int,
    homePx: Int,
    linePx: Int,
    otherPx: Int,
    boardMinPx: Int,
    noticeShowing: Boolean,
): Pair<Int, Int> {
    if (linePx <= 0) return 1 to if (noticeShowing) 1 else 0
    fun fits(selectionLines: Int, noticeLines: Int): Boolean {
        val header = homePx + linePx * selectionLines + linePx * noticeLines
        return header + otherPx + boardMinPx <= screenPx
    }
    var selection = 3
    var notice = if (noticeShowing) 4 else 0
    while (!fits(selection, notice) && (selection > 1 || notice > 1)) {
        if (notice > selection && notice > 1) {
            notice--
        } else if (selection > 1) {
            selection--
        } else {
            notice--
        }
    }
    return selection to notice
}

/** The screen scrolls when the grid would otherwise be squeezed below a tap. */
internal fun gridNeedsScroll(screenPx: Int, usedPx: Int): Boolean = usedPx > screenPx

/**
 * Hint, Check, and a blocked note are written at the top.
 * After one of those, show that sentence again if the grid was scrolled.
 */
internal fun noticeScrollAfterRequest(request: Int, scrolled: Int): Int =
    if (request > 0) 0 else scrolled

/** Sideways, the number keys scroll instead of shrinking below a tap. */
internal fun keysNeedScroll(roomPx: Int, floorPx: Int): Boolean = roomPx < floorPx

/**
 * How tall one tool row is.
 * The row shrinks a little before the number keys are pushed off the screen.
 */
internal fun fittedToolRowPx(preferredPx: Int, minPx: Int, rows: Int, gapPx: Int, roomPx: Int): Int {
    if (rows <= 0 || preferredPx <= 0) return 0
    val floor = minPx.coerceAtLeast(1).coerceAtMost(preferredPx)
    val gaps = gapPx.coerceAtLeast(0) * (rows - 1)
    val fitted = (roomPx - gaps) / rows
    if (fitted >= preferredPx) return preferredPx
    if (fitted <= floor) return floor
    return fitted
}

/** While the screen scrolls, the whole grid stays on it. It is not taller than the screen. */
internal fun scrollBoardPx(minPx: Int, screenPx: Int): Int {
    val screen = screenPx.coerceAtLeast(0)
    if (minPx <= 0) return screen
    return minOf(minPx, screen)
}

/** The width the title shares with Home. Sideways, that is only the left half. */
internal fun titleSpanPx(screenPx: Int, sideways: Boolean, keysPx: Int, columnGapPx: Int): Int {
    if (!sideways) return screenPx.coerceAtLeast(0)
    return (screenPx - keysPx - columnGapPx).coerceAtLeast(0)
}

/** How wide a title is, in pixels. A little wide, so a wrap is not missed. */
internal fun titleWidthPx(characters: Int, fontPx: Int): Int {
    if (characters <= 0 || fontPx <= 0) return 0
    return characters * fontPx * 11 / 20
}

/** Home is four letters, and never narrower than its smallest tap size. */
internal fun homeButtonWidthPx(fontPx: Int, minPx: Int, paddingPx: Int): Int {
    val text = if (fontPx > 0) 4 * fontPx * 3 / 5 else 0
    return maxOf(minPx, text + paddingPx)
}

/** A title that does not fit beside Home uses the second line it is allowed. */
internal fun titleLineCount(titleWidthPx: Int, roomPx: Int): Int {
    if (roomPx <= 0) return 2
    return if (titleWidthPx > roomPx) 2 else 1
}

/** The top row is as tall as Home, or as tall as the title when that wraps. */
internal fun homeRowHeight(buttonPx: Int, titleLinePx: Int, titleLines: Int): Int {
    val lines = titleLines.coerceIn(1, 2)
    val text = if (titleLinePx > 0) titleLinePx * lines else 0
    return maxOf(buttonPx, text)
}

private enum class Page { Home, Loading, Play }

/** The parts that are written on the phone after each change. */
private data class SavePicture(
    val page: Page,
    val game: Game?,
    val today: Boolean,
    val selected: Int?,
    val notesOn: Boolean,
    val held: Pair<Int, Set<Int>>?,
)

/** A choice on the home screen. Today's puzzle is the same puzzle all day. */
internal enum class HomeChoice(val label: String, val action: String, val level: Level, val daily: Boolean) {
    Today("Today's puzzle", "Play today's puzzle", Level.Medium, true),
    Easy("Easy", "Play an easy puzzle", Level.Easy, false),
    Medium("Medium", "Play a medium puzzle", Level.Medium, false),
    Hard("Hard", "Play a hard puzzle", Level.Hard, false),
}

/** The name on the play screen. Today's puzzle is not just called Medium. */
internal fun playTitle(level: Level, today: Boolean): String =
    if (today) HomeChoice.Today.label else level.name

/** What the phone's Back button does. An unfinished puzzle is not thrown away. */
internal enum class SystemBack { LeaveTheApp, AskToLeave, Stay, GoHome, StopMaking }

/** Back while a puzzle is being made. Only a cancelled Next returns to Well done. */
internal fun stopMakingReturnsHome(fromWellDone: Boolean, finishedGame: Boolean): Boolean =
    !(fromWellDone && finishedGame)

internal fun systemBack(
    making: Boolean,
    askingToLeave: Boolean,
    puzzleOnScreen: Boolean,
    finished: Boolean,
): SystemBack = when {
    askingToLeave -> SystemBack.Stay
    making -> SystemBack.StopMaking
    finished -> SystemBack.GoHome
    puzzleOnScreen -> SystemBack.AskToLeave
    else -> SystemBack.LeaveTheApp
}

/** The opening screen. Pick a puzzle, then tap a square and a number. */
@Composable
fun HomeScreen() {
    // Kept when the phone turns or dark mode changes, so the numbers you typed are not wiped.
    var game by remember { mutableStateOf<Game?>(null) }
    var page by remember { mutableStateOf(Page.Home) }
    var today by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var notesOn by remember { mutableStateOf(false) }
    var checkMessage by remember { mutableStateOf<String?>(null) }
    var noHintAside by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }
    var hintShowing by remember { mutableStateOf(false) }
    var hintedDigit by remember { mutableStateOf(0) }
    var homeNotice by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var loadId by remember { mutableStateOf(0) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var makingFromWellDone by remember { mutableStateOf(false) }
    var heldOff by remember { mutableStateOf<Pair<Int, Set<Int>>?>(null) }
    var noticeToken by remember { mutableStateOf(0) }
    var restored by remember { mutableStateOf(false) }
    var saveReady by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val store = remember { PuzzleStore(context) }
    val scope = rememberCoroutineScope()
    val debuggable = isDebuggable()
    val digit = selected?.let { game?.board?.get(it) } ?: 0
    val given = selected?.let { game?.isGiven(it) } == true
    val wrong = selected?.let { game?.isWrong(it) } == true
    val notes = selected?.let { game?.notesAt(it) } ?: emptySet()
    val cellEmpty = digit == 0
    val accept = keysAcceptDigit(selected != null, given, notesOn, cellEmpty)
    val canErase = canEraseCell(
        selected != null,
        given,
        digit != 0,
        notesWhileHint(hintShowing, notes).isNotEmpty(),
    )
    val teachingDigit = if (hintShowing) hintedDigit else 0
    val heldDigits = activeHeldNumbers(heldOff, selected, teachingDigit)

    fun clearNotice() {
        checkMessage = null
        noHintAside = null
        hintShowing = false
    }

    fun dismissBlockedNote() {
        if (checkMessage != BlockedNote) return
        val playing = game
        val saved = noHintAside
        val wrongs = playing?.wrongCells().orEmpty()
        val unfinished = playing?.isComplete() == false
        val stuck = playing != null && !askingToFix(saved) && stillNoSimpleHint(
            saved,
            playing.isComplete(),
            wrongs.size,
            findHint(playing.board, playing.solution),
        )
        val restored = messageAfterBlockedNote(saved, stuck, wrongs.size, unfinished)
        checkMessage = restored
        noticeIsError = askingToFix(restored)
        noHintAside = null
    }

    fun openPuzzle(level: Level, daily: Boolean) {
        if (loading) return
        val fromWellDone = page != Page.Home && game?.isComplete() == true
        val id = loadId + 1
        loadId = id
        makingFromWellDone = fromWellDone
        loading = true
        page = Page.Loading
        homeNotice = null
        loadJob = scope.launch {
            val puzzle = try {
                withContext(Dispatchers.Default) {
                    if (daily) dailyPuzzle(todayPuzzleDate()) else newPuzzle(level)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalStateException) {
                if (loadId != id) return@launch
                makingFromWellDone = false
                homeNotice = CouldNotMake
                loading = false
                page = Page.Home
                return@launch
            }
            if (loadId != id) return@launch
            makingFromWellDone = false
            game = Game.start(puzzle)
            today = daily
            selected = null
            notesOn = false
            heldOff = null
            checkMessage = null
            noHintAside = null
            hintShowing = false
            loading = false
            page = Page.Play
        }
    }

    fun stopMaking() {
        loadId += 1
        loadJob?.cancel()
        loadJob = null
        loading = false
        confirmLeave = false
        val restoreWellDone = !stopMakingReturnsHome(makingFromWellDone, game?.isComplete() == true)
        makingFromWellDone = false
        page = if (restoreWellDone) Page.Play else Page.Home
    }

    fun returnHome() {
        confirmLeave = false
        page = Page.Home
        game = null
        today = false
        selected = null
        notesOn = false
        heldOff = null
        checkMessage = null
        noHintAside = null
        hintShowing = false
    }

    fun afterNumberChange(next: Game) {
        val wasHint = hintShowing
        val index = selected
        val before = game
        game = next
        val selectedWrong = index != null && next.isWrong(index)
        if (before != null && keepTeachingHint(wasHint, before.board, next.board, index, selectedWrong)) {
            notesOn = false
            return
        }
        val wrongs = next.wrongCells()
        if (showMistakeAfterHint(wasHint, wrongs.size)) {
            checkMessage = HintMistake
            noHintAside = null
            noticeIsError = true
            hintShowing = false
            notesOn = false
            selected = wrongs.first()
            heldOff = releaseHeldOff(heldOff, selected)
            return
        }
        val covered = if (checkMessage == BlockedNote) noHintAside else null
        val active = covered ?: checkMessage
        val digitNow = if (index != null) next.board[index] else -1
        val update = noticeAfterChange(
            active,
            next.wrongCells(),
            unfinished = !next.isComplete(),
            selected = index,
            selectedDigit = digitNow,
        )
        if (update.message != null) {
            checkMessage = update.message
            noHintAside = null
            noticeIsError = true
            hintShowing = false
            if (update.mark != null) {
                selected = update.mark
                heldOff = releaseHeldOff(heldOff, update.mark)
            }
        } else {
            val hintNow = findHint(next.board, next.solution)
            if (stillNoSimpleHint(active, next.isComplete(), wrongs.size, hintNow)) {
                checkMessage = active
                noticeIsError = false
                hintShowing = false
                noHintAside = null
            } else {
                clearNotice()
            }
        }
    }

    val onDigit: (Int) -> Unit = onDigit@{ number ->
        val playing = game ?: return@onDigit
        val index = selected ?: return@onDigit
        if (playing.isGiven(index)) return@onDigit
        if (!notesOn && playing.isWrong(index) && playing.board[index] == number) {
            val next = playing.clearCell(index)
            if (next === playing) return@onDigit
            heldOff = blockRemovedDigit(heldOff, index, number)
            afterNumberChange(next)
            return@onDigit
        }
        if (notesOn && !hintShowing) {
            if (playing.board[index] != 0) return@onDigit
            val next = playing.toggleNote(index, number)
            if (next === playing && number !in playing.notesAt(index)) {
                if (checkMessage == NoHint || checkMessage == NoMistakesNoHint || askingToFix(checkMessage)) {
                    noHintAside = checkMessage
                }
                checkMessage = BlockedNote
                noticeIsError = true
                hintShowing = false
                noticeToken++
                return@onDigit
            }
            game = next
            dismissBlockedNote()
        } else {
            val teaching = if (hintShowing) hintedDigit else 0
            val blocked = activeHeldNumbers(heldOff, index, teaching)
            if (heldOffDigit(number, index, playing.board[index], index, blocked)) {
                return@onDigit
            }
            val next = playing.enterDigit(index, number)
            if (next === playing) return@onDigit
            if (number == teaching) heldOff = dropHeldDigit(heldOff, index, number)
            afterNumberChange(next)
        }
    }
    val onErase: () -> Unit = onErase@{
        val playing = game ?: return@onErase
        val index = selected ?: return@onErase
        if (playing.isGiven(index)) return@onErase
        val next = playing.clearCell(index)
        if (next === playing) return@onErase
        afterNumberChange(next)
    }
    val onUndo: () -> Unit = onUndo@{
        val playing = game ?: return@onUndo
        val next = playing.undo()
        if (next === playing) return@onUndo
        val held = heldOff
        val restored = if (held != null && held.first in 0 until Board.CELL_COUNT) next.board[held.first] else 0
        heldOff = heldOffAfterUndo(held, restored)
        afterNumberChange(next)
    }
    val onCheck: () -> Unit = onCheck@{
        val playing = game ?: return@onCheck
        if (hintShowing) return@onCheck
        val wrongs = playing.wrongCells()
        val stuck = wrongs.isEmpty() &&
            !playing.isComplete() &&
            findHint(playing.board, playing.solution) == null
        val message = checkNotice(wrongs.size, unfinished = !playing.isComplete(), noSimpleHint = stuck)
        checkMessage = message
        noHintAside = null
        noticeIsError = !message.startsWith("No mistakes")
        hintShowing = false
        if (wrongs.isNotEmpty()) {
            val mark = wrongs.first()
            heldOff = releaseHeldOff(heldOff, mark)
            selected = mark
            notesOn = false
        }
        noticeToken++
    }
    val onHint: () -> Unit = onHint@{
        if (hintShowing) return@onHint
        val playing = game ?: return@onHint
        val result = findHint(playing.board, playing.solution)
        checkMessage = hintMessage(result)
        noHintAside = null
        noticeIsError = result is HintResult.MistakeFound
        hintShowing = result is HintResult.Single
        hintedDigit = if (result is HintResult.Single) result.step.digit else hintedDigit
        val index = hintIndex(result)
        if (index != null) {
            heldOff = releaseHeldOff(heldOff, index)
            selected = index
        }
        notesOn = keepNotesOn(notesOn, result)
        noticeToken++
    }
    val onFill: () -> Unit = onFill@{
        val playing = game ?: return@onFill
        val next = playing.revealSolution()
        if (next !== playing) {
            game = next
            clearNotice()
        }
    }

    // Closing the app must not wipe the numbers. Leave and Done still clear them.
    LaunchedEffect(Unit) {
        try {
            val saved = store.read()
            if (saved != null && game == null && page == Page.Home && !loading) {
                val playing = Game.restore(saved.record)
                if (playing != null) {
                    game = playing
                    today = saved.today
                    selected = saved.selected
                    notesOn = saved.notesOn
                    heldOff = saved.held
                    checkMessage = null
                    noHintAside = null
                    hintShowing = false
                    page = Page.Play
                }
            }
            saveReady = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // A failed read must not clear the file.
        } finally {
            restored = true
        }
    }
    LaunchedEffect(saveReady) {
        if (!saveReady) return@LaunchedEffect
        snapshotFlow {
            SavePicture(page, game, today, selected, notesOn, heldOff)
        }.collect { picture ->
            val playing = picture.game
            try {
                if (playing == null) {
                    store.clear()
                } else {
                    store.write(
                        SavedPuzzle(
                            today = picture.today,
                            selected = picture.selected,
                            notesOn = picture.notesOn,
                            held = picture.held,
                            record = playing.toRecord(),
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // The puzzle stays on screen. The next change tries the write again.
            }
        }
    }

    val back = systemBack(
        making = loading || page == Page.Loading,
        askingToLeave = confirmLeave,
        puzzleOnScreen = page != Page.Home && game != null,
        finished = page != Page.Home && game?.isComplete() == true,
    )
    BackHandler(enabled = back != SystemBack.LeaveTheApp) {
        when (back) {
            SystemBack.LeaveTheApp -> Unit
            SystemBack.AskToLeave -> confirmLeave = true
            SystemBack.Stay -> confirmLeave = false
            SystemBack.GoHome -> returnHome()
            SystemBack.StopMaking -> stopMaking()
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val current = game
        when {
            !restored -> CenteredMessage("Opening...")
            page == Page.Loading || loading -> CenteredMessage("Making a puzzle...")
            page == Page.Home || current == null -> HomeMenu(
                notice = homeNotice,
                onChoice = { choice -> openPuzzle(choice.level, choice.daily) },
            )
            current.isComplete() -> WellDone(
                onNext = { openPuzzle(current.level, daily = false) },
                onDone = {
                    // Step 17 may show an ad after Done. Next puzzle never shows one.
                    returnHome()
                },
            )
            else -> Box(Modifier.fillMaxSize()) {
                // Stay must not build the grid again. A new grid would jump back to the top.
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (confirmLeave) Modifier.clearAndSetSemantics {} else Modifier),
                ) {
                    PlayScreen(
                game = current,
                title = playTitle(current.level, today),
                selected = selected,
                digit = digit,
                given = given,
                wrong = wrong,
                notes = notes,
                notesOn = notesOn,
                checkMessage = checkMessage,
                noticeIsError = noticeIsError,
                accept = accept,
                canErase = canErase,
                canUndo = current.canUndo(),
                debuggable = debuggable,
                hintShowing = hintShowing,
                heldDigits = heldDigits,
                savedNoHint = noHintAside,
                noticeToken = noticeToken,
                onSelect = { index ->
                    val previous = selected
                    val (next, clearHint) = selectionAfterTap(
                        previous,
                        index,
                        hintShowing,
                        mistakeShowing = mistakeOnScreen(checkMessage, noHintAside),
                    )
                    selected = next
                    heldOff = releaseHeldOff(heldOff, next)
                    if (clearHint || (checkMessage == BlockedNote && next != previous)) {
                        val leftWrong = current?.let { playing ->
                            previous != null && playing.isWrong(previous)
                        } == true
                        if (warningAfterLeavingHint(clearHint, leftWrong)) {
                            checkMessage = HintMistake
                            noHintAside = null
                            noticeIsError = true
                            hintShowing = false
                            notesOn = false
                        } else if (checkMessage == BlockedNote) {
                            dismissBlockedNote()
                            hintShowing = false
                        } else {
                            checkMessage = null
                            noHintAside = null
                            hintShowing = false
                        }
                    }
                },
                onNotes = {
                    if (!notesLocked(checkMessage, hintShowing, noHintAside)) {
                        notesOn = !notesOn
                        dismissBlockedNote()
                    }
                },
                onUndo = onUndo,
                onCheck = onCheck,
                onHint = onHint,
                onFill = onFill,
                onDigit = onDigit,
                onErase = onErase,
                onHome = { confirmLeave = true },
                    )
                }
                if (confirmLeave) {
                    LeaveCover(
                        onStay = { confirmLeave = false },
                        onLeave = { returnHome() },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayScreen(
    game: Game,
    title: String,
    selected: Int?,
    digit: Int,
    given: Boolean,
    wrong: Boolean,
    notes: Set<Int>,
    notesOn: Boolean,
    checkMessage: String?,
    noticeIsError: Boolean,
    accept: Boolean,
    canErase: Boolean,
    canUndo: Boolean,
    debuggable: Boolean,
    hintShowing: Boolean,
    savedNoHint: String?,
    heldDigits: Set<Int>,
    noticeToken: Int,
    onSelect: (Int) -> Unit,
    onNotes: () -> Unit,
    onUndo: () -> Unit,
    onCheck: () -> Unit,
    onHint: () -> Unit,
    onFill: () -> Unit,
    onDigit: (Int) -> Unit,
    onErase: () -> Unit,
    onHome: () -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(8.dp),
    ) {
        val sideways = maxWidth > maxHeight
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val toolRows = if (debuggable) 3 else 2
        val toolHeight = ToolHeight * toolRows + 8.dp * (toolRows - 1)
        val blockedNotes = if (notesOn && selected != null && digit == 0 && !given) {
            (1..9).filter { game.noteIsBlocked(selected, it) }.toSet()
        } else {
            emptySet()
        }
        val noticeShowing = checkMessage != null
        val density = LocalDensity.current
        val linePx = with(density) {
            val line = MaterialTheme.typography.titleLarge.lineHeight
            if (line == TextUnit.Unspecified) 28.sp.toPx() else line.toPx()
        }.toInt().coerceAtLeast(1)
        val homeButtonPx = with(density) { homeButtonHeight().roundToPx() }
        val titleFontPx = with(density) {
            val size = MaterialTheme.typography.headlineMedium.fontSize
            if (size == TextUnit.Unspecified) 28.sp.toPx() else size.toPx()
        }.toInt().coerceAtLeast(1)
        val homeFontPx = with(density) { 20.sp.toPx() }.toInt()
        val homeButtonWidth = with(density) {
            homeButtonWidthPx(homeFontPx, 96.dp.roundToPx(), 8.dp.roundToPx())
        }
        val keysColumnPx = with(density) { minOf(screenWidth * 0.42f, 340.dp).roundToPx() }
        val columnGapPx = with(density) { 8.dp.roundToPx() }
        val titleSpan = titleSpanPx(
            with(density) { screenWidth.roundToPx() },
            sideways,
            keysColumnPx,
            columnGapPx,
        )
        val titleRoom = titleSpan - columnGapPx - homeButtonWidth
        val titleLinePx = with(density) {
            val line = MaterialTheme.typography.headlineMedium.lineHeight
            if (line == TextUnit.Unspecified) 36.sp.toPx() else line.toPx()
        }.toInt().coerceAtLeast(1)
        val homePx = homeRowHeight(
            homeButtonPx,
            titleLinePx,
            titleLineCount(titleWidthPx(title.length, titleFontPx), titleRoom),
        )
        val gapPx = with(density) { 8.dp.roundToPx() }
        val toolPx = with(density) { toolHeight.roundToPx() }
        val keyFloorPx = keyStackPx(minimumKeyPx(), rows = 4, gapPx = gapPx)
        val screenPx = with(density) { screenHeight.roundToPx() }
        val portraitGaps = gapPx * (if (noticeShowing) 5 else 4)
        val boardMinPx = with(density) { 240.dp.roundToPx() }
        val (portraitSelection, portraitNotice) = headerLineBudget(
            screenPx = screenPx,
            homePx = homePx,
            linePx = linePx,
            otherPx = toolPx + keyFloorPx + portraitGaps,
            boardMinPx = boardMinPx,
            noticeShowing = noticeShowing,
        )
        val portraitHeader = homePx + linePx * portraitSelection + linePx * portraitNotice
        val keyCap = with(density) {
            (screenPx - portraitHeader - toolPx - portraitGaps - boardMinPx)
                .coerceAtLeast(keyFloorPx)
                .toDp()
        }
        val sideBoardMinPx = with(density) { 200.dp.roundToPx() }
        val sideGaps = gapPx * (if (noticeShowing) 3 else 2)
        val (sideSelection, sideNotice) = headerLineBudget(
            screenPx = screenPx,
            homePx = homePx,
            linePx = linePx,
            otherPx = sideGaps,
            boardMinPx = sideBoardMinPx,
            noticeShowing = noticeShowing,
        )
        val sideHeader = homePx + linePx * sideSelection + linePx * sideNotice
        val scrollSide = gridNeedsScroll(screenPx, sideHeader + sideGaps + sideBoardMinPx)
        val sideToolRowPx = fittedToolRowPx(
            preferredPx = with(density) { ToolHeight.roundToPx() },
            minPx = with(density) { 48.dp.roundToPx() },
            rows = toolRows,
            gapPx = gapPx,
            roomPx = screenPx - gapPx - keyFloorPx,
        )
        val sideToolPx = keyStackPx(sideToolRowPx, rows = toolRows, gapPx = gapPx)
        val scrollKeys = keysNeedScroll(screenPx - sideToolPx - gapPx, keyFloorPx)
        val scrollPlay = gridNeedsScroll(
            screenPx,
            portraitHeader + toolPx + portraitGaps + boardMinPx + keyFloorPx,
        )
        val portraitScroll = rememberScrollState()
        val sideScroll = rememberScrollState()
        val keyScroll = rememberScrollState()
        LaunchedEffect(noticeToken) {
            val portrait = noticeScrollAfterRequest(noticeToken, portraitScroll.value)
            if (portrait != portraitScroll.value) portraitScroll.scrollTo(portrait)
            val side = noticeScrollAfterRequest(noticeToken, sideScroll.value)
            if (side != sideScroll.value) sideScroll.scrollTo(side)
        }
        if (sideways) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (scrollSide) Modifier.verticalScroll(sideScroll) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScreenHeader(title, selected, digit, given, wrong, notesWhileHint(hintShowing, notes), if (notesOn) emptySet() else heldDigits, blockedNotes, checkMessage, noticeIsError, onHome, sideSelection, sideNotice, noticeToken)
                    SudokuBoard(
                        game = game,
                        selected = selected,
                        onSelect = onSelect,
                        hintShowing = hintShowing,
                        mistakeShowing = mistakeOnScreen(checkMessage, savedNoHint),
                        modifier = if (scrollSide) {
                            Modifier.fillMaxWidth().height(with(density) { scrollBoardPx(sideBoardMinPx, screenPx).toDp() })
                        } else {
                            Modifier.weight(1f).fillMaxWidth()
                        },
                    )
                }
                Column(
                    Modifier
                        .width(minOf(screenWidth * 0.42f, 340.dp))
                        .fillMaxHeight()
                        .then(if (scrollKeys) Modifier.verticalScroll(keyScroll) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlayTools(
                        notesOn = notesOn,
                        notesEnabled = !notesLocked(checkMessage, hintShowing, savedNoHint),
                        reviewEnabled = !hintShowing,
                        canUndo = canUndo,
                        debuggable = debuggable,
                        hintShowing = hintShowing,
                        checkMessage = checkMessage,
                        savedNoHint = savedNoHint,
                        onNotes = onNotes,
                        onUndo = onUndo,
                        onCheck = onCheck,
                        onHint = onHint,
                        onFill = onFill,
                        rowHeight = with(density) { sideToolRowPx.toDp() },
                    )
                    NumberKeys(
                        enabled = accept,
                        eraseEnabled = canErase,
                        enteredDigit = if (selected == null) 0 else digit,
                        enteredIsWrong = wrong,
                        notesOn = notesOn,
                        notedDigits = notesWhileHint(hintShowing, notes),
                        given = given,
                        heldOffDigits = heldDigits,
                        blockedNotes = blockedNotes,
                        onDigit = onDigit,
                        onErase = onErase,
                        modifier = if (scrollKeys) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f),
                        maxHeight = if (scrollKeys) {
                            with(density) { keyFloorPx.toDp() }
                        } else {
                            with(density) { (screenPx - sideToolPx - gapPx).coerceAtLeast(keyFloorPx).toDp() }
                        },
                    )
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (scrollPlay) Modifier.verticalScroll(portraitScroll) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScreenHeader(title, selected, digit, given, wrong, notesWhileHint(hintShowing, notes), if (notesOn) emptySet() else heldDigits, blockedNotes, checkMessage, noticeIsError, onHome, portraitSelection, portraitNotice, noticeToken)
                SudokuBoard(
                    game = game,
                    selected = selected,
                    onSelect = onSelect,
                    hintShowing = hintShowing,
                    mistakeShowing = mistakeOnScreen(checkMessage, savedNoHint),
                    modifier = if (scrollPlay) {
                        Modifier.fillMaxWidth().height(with(density) { scrollBoardPx(boardMinPx, screenPx).toDp() })
                    } else {
                        Modifier.weight(1f).fillMaxWidth()
                    },
                )
                PlayTools(
                    notesOn = notesOn,
                    notesEnabled = !notesLocked(checkMessage, hintShowing, savedNoHint),
                    reviewEnabled = !hintShowing,
                    canUndo = canUndo,
                    debuggable = debuggable,
                    hintShowing = hintShowing,
                    checkMessage = checkMessage,
                    savedNoHint = savedNoHint,
                    onNotes = onNotes,
                    onUndo = onUndo,
                    onCheck = onCheck,
                    onHint = onHint,
                    onFill = onFill,
                )
                NumberKeys(
                    enabled = accept,
                    eraseEnabled = canErase,
                    enteredDigit = if (selected == null) 0 else digit,
                    enteredIsWrong = wrong,
                    notesOn = notesOn,
                    notedDigits = notesWhileHint(hintShowing, notes),
                    given = given,
                    heldOffDigits = heldDigits,
                    blockedNotes = blockedNotes,
                    onDigit = onDigit,
                    onErase = onErase,
                    modifier = Modifier.fillMaxWidth(),
                    maxHeight = keyCap,
                )
            }
        }
    }
}

@Composable
private fun PlayTools(
    notesOn: Boolean,
    notesEnabled: Boolean,
    reviewEnabled: Boolean,
    canUndo: Boolean,
    debuggable: Boolean,
    hintShowing: Boolean,
    checkMessage: String?,
    savedNoHint: String?,
    onNotes: () -> Unit,
    onUndo: () -> Unit,
    onCheck: () -> Unit,
    onHint: () -> Unit,
    onFill: () -> Unit,
    rowHeight: Dp = ToolHeight,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val notesReason = when {
            hintShowing -> "a hint is showing"
            mistakeOnScreen(checkMessage, savedNoHint) -> "fix a wrong number first"
            else -> null
        }
        val hintReason = hintToolReason(hintShowing, checkMessage, savedNoHint)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton(
                text = if (notesOn) "Notes on" else "Notes off",
                action = notesButtonAction(notesOn),
                filled = notesOn,
                enabled = notesEnabled,
                reason = notesReason,
                onClick = onNotes,
                modifier = Modifier.weight(1f).height(rowHeight),
            )
            ToolButton(
                text = "Undo",
                enabled = canUndo,
                reason = "nothing to undo",
                onClick = onUndo,
                modifier = Modifier.weight(1f).height(rowHeight),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton(
                text = "Hint",
                action = "Show a hint",
                enabled = hintReason == null,
                reason = hintReason,
                onClick = onHint,
                modifier = Modifier.widthIn(min = 88.dp).height(rowHeight),
            )
            ToolButton(
                text = "Check my numbers",
                enabled = reviewEnabled,
                reason = "a hint is showing",
                onClick = onCheck,
                modifier = Modifier.weight(1f).height(rowHeight),
                fontSize = 18.sp,
            )
        }
        if (debuggable) {
            ToolButton(
                text = "Fill solution",
                onClick = onFill,
                modifier = Modifier.fillMaxWidth().height(rowHeight),
            )
        }
    }
}

/** How small a tool label may get, in sp, so large system text can still fit. */
internal fun toolTextFloor(fontScale: Float, maxSp: Float): Float {
    val scale = if (fontScale < 1f) 1f else fontScale
    val floor = 12f / scale
    return if (floor < maxSp) floor else maxSp
}

@Composable
private fun ToolButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
    action: String = text,
    reason: String? = null,
    fontSize: TextUnit = 20.sp,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val paper = MaterialTheme.colorScheme.background
    val fill = MaterialTheme.colorScheme.primary
    val onFill = MaterialTheme.colorScheme.onPrimary
    val floor = toolTextFloor(LocalDensity.current.fontScale, fontSize.value)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.72f)
            .clip(ToolShape)
            .background(if (filled) fill else paper)
            .border(2.dp, if (filled) fill else ink, ToolShape)
            .clickable(enabled = enabled, onClickLabel = keyClickLabel(enabled, action), onClick = onClick)
            .semantics { contentDescription = toolDescription(text, enabled, reason) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp).clearAndSetSemantics {},
            color = if (filled) onFill else ink,
            fontSize = fontSize,
            lineHeight = TextUnit.Unspecified,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize = if (floor < fontSize.value) {
                TextAutoSize.StepBased(minFontSize = floor.sp, maxFontSize = fontSize)
            } else {
                null
            },
        )
    }
}

@Composable
private fun ScreenHeader(
    title: String,
    selected: Int?,
    digit: Int,
    given: Boolean,
    wrong: Boolean,
    notes: Set<Int>,
    heldOff: Set<Int>,
    blockedNotes: Set<Int>,
    checkMessage: String?,
    noticeIsError: Boolean,
    onHome: () -> Unit,
    selectionLines: Int,
    noticeLines: Int,
    noticeToken: Int,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
        )
        ToolButton(
            text = "Home",
            action = "Ask to leave",
            onClick = onHome,
            modifier = Modifier.widthIn(min = 96.dp).height(homeButtonHeight()),
        )
    }
    val selection = selectionLine(
        index = selected,
        digit = digit,
        given = given,
        wrong = wrong,
        notes = notes,
        heldOff = heldOff,
        blockedNotes = blockedNotes,
    )
    val selectionScroll = remember(selection) { ScrollState(0) }
    val selectionMax = with(LocalDensity.current) {
        val line = MaterialTheme.typography.titleLarge.lineHeight
        val linePx = if (line == TextUnit.Unspecified) 0f else line.toPx()
        val capPx = if (linePx <= 0f) 96.dp.toPx() else linePx * selectionLines
        noticeHeight(linePx, capPx).toDp()
    }
    Text(
        text = selection,
        modifier = Modifier
            .heightIn(max = selectionMax)
            .verticalScroll(selectionScroll),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    if (checkMessage != null) {
        val noticeScroll = remember(checkMessage, noticeToken) { ScrollState(0) }
        val noticeMax = with(LocalDensity.current) {
            val line = MaterialTheme.typography.titleLarge.lineHeight
            val linePx = if (line == TextUnit.Unspecified) 0f else line.toPx()
            val capPx = if (linePx <= 0f) 96.dp.toPx() else linePx * noticeLines.coerceAtLeast(1)
            noticeHeight(linePx, capPx).toDp()
        }
        Text(
            text = checkMessage,
            modifier = Modifier
                .heightIn(max = noticeMax)
                .verticalScroll(noticeScroll)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (noticeIsError) {
                WrongInk
            } else {
                MaterialTheme.colorScheme.onBackground
            },
        )
    }
}

@Composable
private fun HomeMenu(notice: String?, onChoice: (HomeChoice) -> Unit) {
    val buttonHeight = homeButtonHeight()
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Senior Sudoku",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Pick a puzzle.",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (notice != null) {
            Text(
                text = notice,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = WrongInk,
                textAlign = TextAlign.Center,
            )
        }
        for (choice in HomeChoice.entries) {
            ToolButton(
                text = choice.label,
                action = choice.action,
                onClick = { onChoice(choice) },
                modifier = Modifier.fillMaxWidth().height(buttonHeight),
            )
        }
    }
}

@Composable
private fun homeButtonHeight(): Dp {
    val density = LocalDensity.current
    return with(density) {
        max(56.dp.toPx(), 20.sp.toPx() + 28.dp.toPx()).toDp()
    }
}

@Composable
private fun LeaveCover(onStay: () -> Unit, onLeave: () -> Unit) {
    // Solid paper, and taps do not fall through to the puzzle underneath.
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        event.changes.forEach { if (!it.isConsumed) it.consume() }
                    }
                }
            },
    ) {
        LeavePuzzle(onStay, onLeave)
    }
}

@Composable
private fun LeavePuzzle(onStay: () -> Unit, onLeave: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Leave this puzzle?",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = LeaveWarning,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        ToolButton(
            text = "Stay",
            action = "Keep playing",
            onClick = onStay,
            modifier = Modifier.fillMaxWidth().height(homeButtonHeight()),
        )
        ToolButton(
            text = "Leave",
            action = "Leave this puzzle",
            onClick = onLeave,
            modifier = Modifier.fillMaxWidth().height(homeButtonHeight()),
        )
    }
}

@Composable
private fun WellDone(onNext: () -> Unit, onDone: () -> Unit) {
    val buttonHeight = homeButtonHeight()
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Well done",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "The puzzle is finished.",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        ToolButton(
            text = "Next puzzle",
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(buttonHeight),
        )
        ToolButton(
            text = "Done",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(buttonHeight),
        )
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun isDebuggable(): Boolean {
    val context = LocalContext.current
    return (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
}
