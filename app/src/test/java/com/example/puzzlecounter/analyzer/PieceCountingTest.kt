package com.example.puzzlecounter.analyzer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of the count, each on masks built for it (rectangles stand for the masks the model reports): every object
 * of the model is a piece, unless most of it lies inside a larger object; objects far larger than a piece are marked
 * and still count as one; nothing is ever added from an area.
 */
class PieceCountingTest {

    private val Judgement.counted: Int get() = verdicts.count { it.isCounted }

    /** A [width] x [height] mask with its top left corner at ([left], [top]), every pixel set. */
    private fun rect(left: Int, top: Int, width: Int, height: Int = width, score: Float = 0.9f) =
        InstanceMask(left, top, width, height, BooleanArray(width * height) { true }, width * height, score)

    /** [n] pieces of 40 x 40 px (area 1600) in a row, 20 px apart. */
    private fun row(n: Int, top: Int = 0) = List(n) { rect(it * 60, top, 40) }

    private fun judge(vararg objects: InstanceMask) = PieceCounting.judge(objects.toList())

    // ------------------------------------------------------------------ every object of the model is a piece

    @Test
    fun piecesLyingApart_countOnceEach() {
        val judgement = PieceCounting.judge(row(20))
        assertEquals(20, judgement.counted)
        assertTrue(judgement.verdicts.all { it == Verdict.PIECE })
    }

    @Test
    fun touchingPieces_countOnceEach() {
        // two pieces whose masks share a strip of 2 px along their border
        val judgement = judge(rect(0, 0, 40), rect(38, 0, 40))
        assertEquals(listOf(Verdict.PIECE, Verdict.PIECE), judgement.verdicts)
    }

    @Test
    fun aPiecePartlyUnderAnother_isAPieceOfItsOwn() {
        // 40 % of the lower piece lies under the upper one: most of it is beside it, so it is a piece
        val judgement = judge(rect(0, 0, 40), rect(24, 0, 40, score = 0.6f))
        assertEquals(2, judgement.counted)
    }

    @Test
    fun aSmallPieceMostlyBesideALargeOne_isAPiece() {
        // a small visible part of a covered piece, 40 % of it on the large piece
        val judgement = judge(rect(0, 0, 40), rect(36, 10, 10, score = 0.5f))
        assertEquals(listOf(Verdict.PIECE, Verdict.PIECE), judgement.verdicts)
    }

    // ------------------------------------------------------------------ a part of a piece reported again is no piece

    @Test
    fun aFragmentInsideAPiece_isNotCounted() {
        // 20 pieces, one of them with an object of a fifth of its size inside it: 20 pieces, not 21
        val fragment = rect(10, 10, 18, score = 0.95f)
        val judgement = PieceCounting.judge(row(20) + fragment)
        assertEquals(20, judgement.counted)
        assertEquals(Verdict.DUPLICATE, judgement.verdicts.last())
    }

    @Test
    fun theBorderOfTheRule_isHalfOfTheSmallerObject() {
        // a 10 x 10 object: 5 of its 10 columns on the large piece is a duplicate, 4 of them is not
        assertEquals(Verdict.DUPLICATE, judge(rect(0, 0, 40), rect(35, 0, 10)).verdicts[1])
        assertEquals(Verdict.PIECE, judge(rect(0, 0, 40), rect(36, 0, 10)).verdicts[1])
    }

    @Test
    fun theLargerObjectStays_evenIfTheSmallerOneIsMoreConfident() {
        val judgement = judge(rect(0, 0, 40, score = 0.6f), rect(5, 5, 20, score = 0.95f))
        assertEquals(listOf(Verdict.PIECE, Verdict.DUPLICATE), judgement.verdicts)
    }

    @Test
    fun ofTwoIdenticalObjects_oneStays() {
        assertEquals(listOf(Verdict.DUPLICATE, Verdict.PIECE), judge(rect(0, 0, 40, score = 0.7f), rect(0, 0, 40, score = 0.9f)).verdicts)
        // all equal: the first one stays
        assertEquals(listOf(Verdict.PIECE, Verdict.DUPLICATE), judge(rect(0, 0, 40), rect(0, 0, 40)).verdicts)
    }

    @Test
    fun theCount_doesNotDependOnTheOrderOfTheObjects() {
        val objects = row(10) + rect(5, 5, 15) + rect(70, 0, 40) + rect(130, 10, 30, 10)
        val counts = (0 until 20).map { seed -> PieceCounting.judge(objects.shuffled(kotlin.random.Random(seed))).counted }
        assertEquals(setOf(counts.first()), counts.toSet())
    }

    @Test
    fun anObjectWithoutMask_isNotCounted() {
        val empty = InstanceMask(0, 0, 10, 10, BooleanArray(100), area = 100, score = 0.9f)
        assertEquals(listOf(Verdict.EMPTY), judge(empty).verdicts)
        assertEquals(0, judge(empty).counted)
    }

    // ------------------------------------------------------------------ objects larger than a piece are marked, not multiplied

    @Test
    fun anObjectLargerThanAnyPiece_isMarked_andCountsAsOne() {
        // nine pieces of 1600 px and one object of 2 500 px (1.56 times a piece)
        val big = rect(600, 0, 50)
        val judgement = PieceCounting.judge(row(9) + big)
        assertEquals(Verdict.OVERSIZED, judgement.verdicts.last())
        assertEquals("counted as one piece, never as two", 10, judgement.counted)
    }

    @Test
    fun aLargeSinglePiece_isNotMarked() {
        // a piece with many knobs: 1.4 times the typical one
        val judgement = PieceCounting.judge(row(9) + rect(600, 0, 2240 / 40, 40))
        assertEquals(Verdict.PIECE, judgement.verdicts.last())
    }

    @Test
    fun theMarkStartsAtOneAndAHalfPieces() {
        val typical = 1600
        fun verdictOf(area: Int) = PieceCounting.judge(row(9) + rect(600, 0, area, 1)).verdicts.last()
        assertEquals(Verdict.PIECE, verdictOf((typical * 1.5f).toInt() - 1))
        assertEquals(Verdict.OVERSIZED, verdictOf((typical * 1.5f).toInt()))
    }

    @Test
    fun withFewPieces_nothingIsMarked() {
        // with fewer than eight pieces there is no typical size to compare with
        val judgement = PieceCounting.judge(row(PieceCounting.MIN_PIECES_FOR_TYPICAL_SIZE - 2) + rect(600, 0, 100))
        assertNull(judgement.typicalArea)
        assertTrue(judgement.verdicts.none { it == Verdict.OVERSIZED })
    }

    @Test
    fun theTypicalSize_comesFromThePiecesOnly() {
        // eight pieces and eight fragments inside them: the fragments neither count nor shrink the typical piece
        val fragments = List(8) { rect(it * 60 + 5, 5, 10) }
        val judgement = PieceCounting.judge(row(8) + fragments)
        assertEquals(8, judgement.counted)
        assertEquals(1600f, judgement.typicalArea!!, 0f)
    }

    // ------------------------------------------------------------------ the median and the heap

    @Test
    fun typicalPieceArea_isTheMedian() {
        assertEquals(30f, PieceCounting.typicalPieceArea(listOf(10, 50, 20, 40, 30, 35, 25, 60, 15))!!, 0f)
        assertEquals(32.5f, PieceCounting.typicalPieceArea(listOf(10, 50, 20, 40, 30, 35, 25, 60))!!, 0f)
        assertNull(PieceCounting.typicalPieceArea(List(PieceCounting.MIN_PIECES_FOR_TYPICAL_SIZE - 1) { 2000 }))
    }

    @Test
    fun aHeap_isTooManyMarkedPlaces_orOneObjectCoveringMuchOfThePhoto() {
        val imageArea = 1024 * 1024
        assertFalse(PieceCounting.looksStacked(PieceCounting.MAX_MARKED_PLACES, List(200) { 1600 }, imageArea))
        assertTrue(PieceCounting.looksStacked(PieceCounting.MAX_MARKED_PLACES + 1, List(200) { 1600 }, imageArea))
        assertTrue(PieceCounting.looksStacked(0, listOf(1600, (imageArea * 0.5).toInt()), imageArea))
        assertFalse(PieceCounting.looksStacked(0, listOf(1600, (imageArea * 0.2).toInt()), imageArea))
    }
}
