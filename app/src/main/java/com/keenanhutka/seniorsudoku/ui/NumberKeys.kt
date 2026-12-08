package com.keenanhutka.seniorsudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

private val KeyShape = RoundedCornerShape(8.dp)
private val DigitText = 32.sp
private val WordText = 22.sp

/** A number key works only on a marked square that is not a clue. Notes need an empty square. */
internal fun keysAcceptDigit(
    hasSelection: Boolean,
    given: Boolean,
    notesOn: Boolean = false,
    cellEmpty: Boolean = true,
): Boolean {
    if (!hasSelection || given) return false
    return !notesOn || cellEmpty
}

/** Erase works only when the marked square has a number or a note the player added. */
internal fun canEraseCell(hasSelection: Boolean, given: Boolean, hasDigit: Boolean, hasNotes: Boolean): Boolean {
    return hasSelection && !given && (hasDigit || hasNotes)
}

/** A correct number already in the square is not offered again. A wrong one stays on so the tap can remove it. */
internal fun digitKeyEnabled(
    padEnabled: Boolean,
    notesOn: Boolean,
    alreadyEntered: Boolean,
    wrong: Boolean = false,
    heldOff: Boolean = false,
    blockedNote: Boolean = false,
    needsErase: Boolean = false,
): Boolean {
    if (!padEnabled) return false
    if (notesOn && blockedNote) return false
    if (notesOn) return true
    if (alreadyEntered && wrong) return true
    if (heldOff) return false
    if (needsErase) return false
    return !alreadyEntered
}

/** Another number cannot replace a correct one. Erase has to clear it first. */
internal fun eraseFirstKey(
    notesOn: Boolean,
    given: Boolean,
    cellDigit: Int,
    cellWrong: Boolean,
    digit: Int,
): Boolean = !notesOn && !given && cellDigit != 0 && !cellWrong && cellDigit != digit

/** The removed numbers stay off, except while Notes is writing pencil marks. */
internal fun heldOffKey(notesOn: Boolean, digit: Int, heldDigits: Set<Int>): Boolean {
    return !notesOn && digit in heldDigits
}
internal fun quietHeldKey(held: Boolean, enabled: Boolean): Boolean = held && !enabled

/** A key that will not take a tap should look quiet, including the number already in the square. */
internal fun quietKey(enabled: Boolean): Boolean = !enabled

/** A solid key looks ready to tap. A dim key stays outlined. */
internal fun keyIsSolid(entered: Boolean, wrong: Boolean, quiet: Boolean): Boolean =
    entered && !wrong && !quiet
internal fun wrongKeyOutlined(wrong: Boolean): Boolean = wrong

/** What TalkBack reads for one number key. */
internal fun numberKeyLabel(
    digit: Int,
    entered: Boolean,
    wrong: Boolean = false,
    noted: Boolean = false,
    given: Boolean = false,
    heldOff: Boolean = false,
    pencil: Boolean = false,
    needsErase: Boolean = false,
): String {
    require(digit in 1..9) { "A digit is 1 to 9." }
    return when {
        entered && given -> "$digit, given"
        entered && wrong -> "$digit, wrong"
        entered && noted -> "$digit, noted"
        entered -> "$digit, erase to change it."
        heldOff && pencil -> "$digit, key stays off"
        heldOff -> "$digit, not for this square"
        needsErase -> "$digit, erase first"
        else -> digit.toString()
    }
}

/** TalkBack for one key. With Notes on, a filled square still explains itself. */
internal fun digitKeyDescription(
    digit: Int,
    notesOn: Boolean,
    cellDigit: Int,
    cellGiven: Boolean,
    cellWrong: Boolean,
    pencil: Boolean,
    heldOff: Boolean,
    padEnabled: Boolean = true,
    blockedNote: Boolean = false,
): String {
    require(digit in 1..9) { "A digit is 1 to 9." }
    val inCell = cellDigit == digit && cellDigit != 0
    if (cellGiven && inCell) return "$digit, given"
    if (cellGiven) return "$digit, given square"
    if (!padEnabled && cellDigit == 0) return "$digit, tap a square"
    if (notesOn && cellWrong && inCell) return "$digit, wrong"
    if (notesOn && !cellGiven && cellDigit != 0 && inCell) return "$digit, erase to change it."
    if (notesOn && !cellGiven && cellDigit != 0) return "$digit, erase first"
    if (notesOn && blockedNote) return "$digit, key stays off. That number is already in this row, column, or box."
    return numberKeyLabel(
        digit,
        entered = if (notesOn) pencil else inCell,
        wrong = cellWrong && inCell,
        noted = notesOn && pencil,
        given = cellGiven && inCell,
        heldOff = heldOff,
        pencil = pencil,
        needsErase = eraseFirstKey(notesOn, cellGiven, cellDigit, cellWrong, digit),
    )
}
internal fun numberKeyAction(notesOn: Boolean, noted: Boolean, wrong: Boolean = false): String = when {
    wrong -> "Remove"
    notesOn && noted -> "Remove note"
    notesOn -> "Add note"
    else -> "Enter"
}

/** TalkBack for Erase. A dim Erase key says why it will not clear. */
internal fun eraseKeyDescription(eraseEnabled: Boolean, given: Boolean, padEnabled: Boolean): String {
    if (eraseEnabled) return "Erase"
    if (given) return "Erase, given square"
    if (!padEnabled) return "Erase, tap a square"
    return "Erase, nothing to clear"
}
internal fun keyClickLabel(enabled: Boolean, action: String): String? = if (enabled) action else null

private const val KEY_ROWS = 4

/**
 * How tall one key is, in pixels.
 * Tall enough for the digit. A shorter key would cut the number off.
 */
internal fun keySizePx(digitPx: Int, paddingPx: Int, floorPx: Int): Int {
    val digit = digitPx.coerceAtLeast(0)
    val line = digit + digit * 3 / 10
    val needed = digit + paddingPx.coerceAtLeast(0)
    return maxOf(needed, line, floorPx).coerceAtLeast(1)
}

/**
 * The shortest key that still shows the whole digit.
 * Taller than the bare letters, so a bold digit is not cut off.
 */
internal fun minKeyPx(digitPx: Int, slackPx: Int, tapPx: Int): Int {
    val digit = digitPx.coerceAtLeast(0)
    val line = digit + digit * 3 / 10
    val padded = digit + slackPx.coerceAtLeast(0)
    return maxOf(line, padded, tapPx).coerceAtLeast(1)
}

/** How tall the stack of keys is, including the gaps between them. */
internal fun keyStackPx(keyPx: Int, rows: Int, gapPx: Int): Int {
    if (rows <= 0 || keyPx <= 0) return 0
    return keyPx * rows + gapPx.coerceAtLeast(0) * (rows - 1)
}

/**
 * How tall one key is, in pixels.
 * A short screen shrinks the keys so they cannot push the grid off.
 */
internal fun fittedKeyHeight(preferredPx: Int, spacePx: Int, gapPx: Int): Int {
    require(preferredPx > 0) { "A key must be taller than nothing." }
    require(gapPx >= 0) { "A gap cannot be negative." }
    if (spacePx <= 0) return preferredPx
    val gaps = gapPx * (KEY_ROWS - 1)
    val fitted = (spacePx - gaps) / KEY_ROWS
    if (fitted <= 0) return 1
    return min(preferredPx, fitted)
}

/**
 * The 1 to 9 keys, plus Erase.
 * Three across, so the keys stay large and the same size. Erase has its own row
 * so the word is not cut off.
 */
@Composable
fun NumberKeys(
    enabled: Boolean,
    enteredDigit: Int,
    enteredIsWrong: Boolean,
    onDigit: (Int) -> Unit,
    onErase: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Dp? = null,
    eraseEnabled: Boolean = enabled,
    notesOn: Boolean = false,
    notedDigits: Set<Int> = emptySet(),
    given: Boolean = false,
    heldOffDigits: Set<Int> = emptySet(),
    blockedNotes: Set<Int> = emptySet(),
) {
    val height = fittedHeight(maxHeight)
    // 1 stays on the left even when the phone language is right to left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            DigitRow(intArrayOf(1, 2, 3), enabled, enteredDigit, enteredIsWrong, notesOn, notedDigits, given, heldOffDigits, blockedNotes, onDigit, height)
            DigitRow(intArrayOf(4, 5, 6), enabled, enteredDigit, enteredIsWrong, notesOn, notedDigits, given, heldOffDigits, blockedNotes, onDigit, height)
            DigitRow(intArrayOf(7, 8, 9), enabled, enteredDigit, enteredIsWrong, notesOn, notedDigits, given, heldOffDigits, blockedNotes, onDigit, height)
            WordKey(
                text = "Erase",
                description = eraseKeyDescription(eraseEnabled, given, enabled),
                enabled = eraseEnabled,
                onClick = onErase,
                modifier = Modifier.fillMaxWidth().height(height),
            )
        }
    }
}

/** Tall enough for the digit, and never taller than the space it was given. */
@Composable
private fun fittedHeight(maxHeight: Dp?): Dp {
    val preferred = keyHeight()
    val cap = maxHeight ?: return preferred
    val density = LocalDensity.current
    val px = with(density) {
        fittedKeyHeight(preferred.roundToPx(), cap.roundToPx(), 8.dp.roundToPx())
    }
    return with(density) { px.toDp() }
}

/** Tall enough for the digit at the current text size. */
@Composable
internal fun preferredKeyPx(): Int {
    val density = LocalDensity.current
    return with(density) {
        keySizePx(DigitText.roundToPx(), 24.dp.roundToPx(), 56.dp.roundToPx())
    }
}

/** The shortest key that still shows the digit and can be tapped. */
@Composable
internal fun minimumKeyPx(): Int {
    val density = LocalDensity.current
    return with(density) {
        minKeyPx(DigitText.roundToPx(), 12.dp.roundToPx(), 48.dp.roundToPx())
    }
}

/** Tall enough for the digit, and taller when the system text size is turned up. */
@Composable
private fun keyHeight(): Dp {
    return with(LocalDensity.current) { preferredKeyPx().toDp() }
}

@Composable
private fun DigitRow(
    digits: IntArray,
    enabled: Boolean,
    enteredDigit: Int,
    enteredIsWrong: Boolean,
    notesOn: Boolean,
    notedDigits: Set<Int>,
    given: Boolean,
    heldOffDigits: Set<Int>,
    blockedNotes: Set<Int>,
    onDigit: (Int) -> Unit,
    height: Dp,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (digit in digits) {
            val pencil = digit in notedDigits
            val entered = if (notesOn) pencil else enteredDigit == digit
            val wrong = entered && enteredIsWrong && !notesOn
            val held = heldOffKey(notesOn, digit, heldOffDigits)
            val blocked = notesOn && digit in blockedNotes
            val eraseFirst = eraseFirstKey(notesOn, given, enteredDigit, enteredIsWrong, digit)
            val keyOn = digitKeyEnabled(
                enabled,
                notesOn,
                entered && !notesOn,
                wrong,
                heldOff = held,
                blockedNote = blocked,
                needsErase = eraseFirst,
            )
            val description = digitKeyDescription(
                digit,
                notesOn,
                cellDigit = enteredDigit,
                cellGiven = given,
                cellWrong = enteredIsWrong,
                pencil = pencil,
                heldOff = held && !entered,
                padEnabled = enabled,
                blockedNote = blocked,
            )
            DigitKey(
                digit = digit,
                enabled = keyOn,
                quiet = quietKey(keyOn),
                description = description,
                action = numberKeyAction(notesOn, notesOn && entered, wrong),
                entered = entered,
                wrong = wrong,
                onClick = { onDigit(digit) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun DigitKey(
    digit: Int,
    enabled: Boolean,
    quiet: Boolean,
    description: String,
    action: String,
    entered: Boolean,
    wrong: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    KeyFace(
        text = digit.toString(),
        description = description,
        action = action,
        enabled = enabled,
        entered = entered,
        wrong = wrong,
        quiet = quiet,
        onClick = onClick,
        modifier = modifier,
        fontSize = DigitText,
    )
}

@Composable
private fun WordKey(
    text: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    KeyFace(
        text = text,
        description = description,
        action = text,
        enabled = enabled,
        entered = false,
        wrong = false,
        quiet = quietKey(enabled),
        onClick = onClick,
        modifier = modifier,
        fontSize = WordText,
    )
}

@Composable
private fun KeyFace(
    text: String,
    description: String,
    action: String,
    enabled: Boolean,
    entered: Boolean,
    wrong: Boolean,
    quiet: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    fontSize: TextUnit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val paper = MaterialTheme.colorScheme.background
    val fill = MaterialTheme.colorScheme.primary
    val onFill = MaterialTheme.colorScheme.onPrimary
    val outlined = wrongKeyOutlined(wrong)
    val solid = keyIsSolid(entered, wrong, quiet)
    val borderColor = when {
        outlined -> WrongInk
        solid -> fill
        else -> ink
    }
    val textColor = when {
        outlined -> WrongInk
        solid -> onFill
        else -> ink
    }
    Box(
        modifier
            .alpha(if (quiet) 0.72f else 1f)
            .clip(KeyShape)
            .background(if (solid) fill else paper)
            .border(2.dp, borderColor, KeyShape)
            .clickable(enabled = enabled, onClickLabel = keyClickLabel(enabled, action), onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            modifier = Modifier.clearAndSetSemantics {},
            color = textColor,
            fontSize = fontSize,
            lineHeight = TextUnit.Unspecified,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}
