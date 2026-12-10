package com.example.puzzlecounter.analyzer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The number of a piece is written at the point of its mask that lies farthest from the border: inside the piece
 * whatever its shape, also where the middle of its box is not part of it.
 */
class NumberPositionTest {

    /** A [width] x [height] map with a background border of 1 px, the pixels for which [inside] is true set. */
    private fun map(width: Int, height: Int, inside: (x: Int, y: Int) -> Boolean) =
        BooleanArray(width * height) { i ->
            val x = i % width
            val y = i / width
            x in 1 until width - 1 && y in 1 until height - 1 && inside(x, y)
        }

    @Test
    fun aSquare_getsItsNumberInTheMiddle() {
        val size = 23 // 21 x 21 pixels of the piece and the border
        val point = PieceContourTracer.innermostPixel(map(size, size) { _, _ -> true }, size, size)
        assertEquals(11, point % size)
        assertEquals(11, point / size)
    }

    @Test
    fun aUShapedPiece_getsItsNumberInsideIt_notInTheMiddleOfItsBox() {
        // a U of 40 x 40 with a gap of 20 x 30 from the top: the middle of the box (20, 20) is in the gap
        val size = 42
        val shape = map(size, size) { x, y -> !(x in 11..30 && y <= 30) }
        assertFalse("the middle of the box is not part of the piece", shape[21 * size + 21])
        val point = PieceContourTracer.innermostPixel(shape, size, size)
        assertTrue("the number stands on the piece", shape[point])
        // and well inside it: at least 4 px from every border (the bottom bar of the U is 10 px thick)
        val x = point % size
        val y = point / size
        for (dy in -4..4) for (dx in -4..4) assertTrue("($x, $y) is too close to the border", shape[(y + dy) * size + x + dx])
    }
}
