package com.keenanhutka.seniorsudoku.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class GridMetricsTest {
    @Test
    fun theBorderDoesNotSplitEvenlyOnThisPhone() {
        val density = 2.8125f
        val inset = (2f * density).roundToInt()
        val thick = (4f * density).roundToInt()
        assertNotEquals(inset * 2, thick)
    }

    @Test
    fun theLinesAndTheSquaresShareEveryEdge() {
        val density = 2.8125f
        val board = (368f * density).roundToInt()
        val inset = (2f * density).roundToInt()
        val spans = cellSpans(board, inset)
        val edges = cellEdges(inset, spans)
        assertEquals(inset, edges.first())
        assertEquals(board - inset, edges.last())
        val boxes = intArrayOf(
            spans[0] + spans[1] + spans[2],
            spans[3] + spans[4] + spans[5],
            spans[6] + spans[7] + spans[8],
        )
        assertEquals(boxes[0], boxes[1])
        assertEquals(boxes[1], boxes[2])
        for (index in spans.indices) {
            assertEquals(spans[index], edges[index + 1] - edges[index])
        }
    }

    @Test
    fun leftoverPixelsNeverOpenAGapOrAOverlap() {
        for (board in intArrayOf(0, 1, 8, 17, 100, 365, 1035)) {
            for (inset in intArrayOf(0, 1, 5, 6)) {
                val spans = cellSpans(board, inset)
                val edges = cellEdges(inset, spans)
                assertEquals(10, edges.size)
                assertEquals((board - inset * 2).coerceAtLeast(0), spans.sum())
                assertTrue(spans.all { it >= 0 })
                assertTrue(spans.max() - spans.min() <= 1)
                val boxes = intArrayOf(
                    spans[0] + spans[1] + spans[2],
                    spans[3] + spans[4] + spans[5],
                    spans[6] + spans[7] + spans[8],
                )
                assertTrue(boxes.max() - boxes.min() <= 1)
                for (index in 0 until edges.lastIndex) {
                    assertTrue(edges[index + 1] >= edges[index])
                }
            }
        }
    }

    @Test
    fun theSelectionFrameMeetsBothTheThickLineAndTheThinLine() {
        val density = 2.8125f
        val board = (368f * density).roundToInt()
        val inset = (2f * density).roundToInt()
        val thin = sharpStroke((1.5f * density).roundToInt())
        val stroke = sharpStroke((2f * density).roundToInt())
        val edges = cellEdges(inset, cellSpans(board, inset))
        // Square 0 is on the outer border and a thin line.
        val left = frameCenter(edges[0], 1, lineHalfPx(0, inset, thin), stroke)
        val right = frameCenter(edges[1], -1, lineHalfPx(1, inset, thin), stroke)
        assertEquals(edges[0] + inset, left - stroke / 2)
        assertEquals(edges[1] - (thin + 1) / 2, right + stroke / 2)
        val span = edges[1] - edges[0]
        val digit = (368f - 4f) * density / 9f * 0.62f
        val line = digit * 1.2f
        val clearance = (span - line) / 2f
        assertTrue(clearance > inset + stroke)
    }

    @Test
    fun aRelatedSquareFrameMeetsTheLineAndStaysThinner() {
        val density = 2.8125f
        val inset = (2f * density).roundToInt()
        val thin = sharpStroke((1.5f * density).roundToInt())
        val peer = sharpStroke((1f * density).roundToInt())
        val marked = sharpStroke((2f * density).roundToInt())
        assertEquals(0, peer % 2)
        assertEquals(0, marked % 2)
        assertTrue(peer < marked)
        val edge = 40
        val center = frameCenter(edge, 1, lineHalfPx(1, inset, thin), peer)
        assertEquals(edge + (thin + 1) / 2, center - peer / 2)
    }

    @Test
    fun aThinLineIsAnEvenNumberOfPixelsOnThisPhone() {
        val density = 3f
        val thin = sharpStroke((1.5f * density).roundToInt())
        assertEquals(6, thin)
        assertEquals(0, thin % 2)
        val inset = (2f * density).roundToInt()
        val peer = sharpStroke((1f * density).roundToInt())
        val edge = 40
        val center = frameCenter(edge, 1, lineHalfPx(1, inset, thin), peer)
        assertEquals(edge + thin / 2, center - peer / 2)
    }

    @Test
    fun aMarkedSquareIsSolidAndItsDigitStaysReadable() {
        val paper = Color(0xFFF4EFE4)
        val ink = Color(0xFF1C1812)
        val fill = squareFill(marked = true, wrong = false, peer = false, peerWash = Color.Transparent)
        val digit = squareDigitColor(marked = true, wrong = false, given = true, paper = paper, ink = ink)
        assertEquals(paper, digit)
        assertNotEquals(fill, digit)
        assertNotEquals(Color.Transparent, fill)
        val wrongFill = squareFill(marked = true, wrong = true, peer = false, peerWash = Color.Transparent)
        val wrongDigit = squareDigitColor(marked = true, wrong = true, given = false, paper = paper, ink = ink)
        assertEquals(paper, wrongDigit)
        assertNotEquals(wrongFill, fill)
        assertNotEquals(wrongFill, wrongDigit)
    }

    @Test
    fun aBoldDigitHasRoomAboveAndBelowTheLetters() {
        val style = digitStyle(20.sp, FontWeight.Bold)
        assertEquals(24f, style.lineHeight.value, 0.01f)
        assertEquals(LineHeightStyle.Trim.None, style.lineHeightStyle?.trim)
    }

    @Test
    fun aShortBoardDoesNotLetTheLineRunIntoTheFrame() {
        // 200dp is the shortest sideways grid. Density 2.75 makes the shortest
        // square a pixel under the size the digit is measured from.
        val density = 2.75f
        val boardDp = 200f
        val board = (boardDp * density).roundToInt()
        val inset = (2f * density).roundToInt()
        val stroke = sharpStroke((1f * density).roundToInt())
        val span = shortestCellPx(board, inset)
        val framePad = peerFramePadPx(inset, stroke)
        val font = (boardDp - 4f) * density / 9f * 0.62f
        val room = span - framePad * 2
        val line = digitLinePx(font, room.toFloat())
        assertTrue(line <= room)
        assertTrue(line > font)
        assertTrue(line < font * 1.2f)
        // The nominal square is taller than the placed one. Using it would miss.
        val nominal = ((boardDp - 4f) * density / 9f - framePad * 2)
        assertTrue(nominal > room)
        // A full-size board still gets the taller line.
        val bigDp = 368f
        val big = (bigDp * density).roundToInt()
        val bigSpan = shortestCellPx(big, inset)
        val bigFont = (bigDp - 4f) * density / 9f * 0.62f
        val bigRoom = bigSpan - framePad * 2
        assertEquals(bigFont * 1.2f, digitLinePx(bigFont, bigRoom.toFloat()), 0.01f)
    }
}
