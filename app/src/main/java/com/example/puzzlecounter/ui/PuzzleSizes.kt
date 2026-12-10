package com.example.puzzlecounter.ui

import kotlin.math.abs

/**
 * A size in which a puzzle is sold: [boxCount] is the number on the box, [exactCount] the number of pieces that are
 * really in it.
 */
internal class PuzzleSize(val boxCount: Int, val exactCount: Int)

/**
 * What the number on the box of a puzzle means in reality. The number on the box is often rounded, because the
 * pieces are cut in a regular grid of columns x rows whose product is rarely round: a puzzle sold as 100 pieces has
 * 104, one sold as 1000 has 1000 or 1008, one sold as 3000 has 3168. The scan of the app (see [analyseResult]) looks
 * the number it counted up here to tell whether it fits such a puzzle.
 *
 * Only rectangular standard puzzles are listed: no round, shaped, 3D or panorama puzzles, no triptychs, and no wooden
 * puzzles with irregular pieces - their numbers follow other rules (a panorama puzzle sold as 200 pieces has exactly
 * 200, for example). The numbers are those that the manufacturers state themselves; no maker is named, the app does
 * not need to know who made a puzzle, only how many pieces a puzzle of this size has.
 */
internal object PuzzleSizes {

    val all: List<PuzzleSize> = listOf(
        PuzzleSize(100, 104),
        PuzzleSize(200, 204),
        PuzzleSize(300, 300),
        PuzzleSize(500, 500),
        PuzzleSize(750, 750),
        PuzzleSize(1000, 1000),
        PuzzleSize(1000, 1008),
        PuzzleSize(1500, 1530),
        PuzzleSize(2000, 2000),
        PuzzleSize(3000, 3168),
        PuzzleSize(4000, 4000),
        PuzzleSize(5000, 5040),
        PuzzleSize(6000, 6000),
        PuzzleSize(9000, 9120),
        PuzzleSize(12000, 12096),
        PuzzleSize(13200, 13224),
        PuzzleSize(18000, 18240),
        PuzzleSize(24000, 24000),
        PuzzleSize(32000, 32256),
        PuzzleSize(33600, 33600),
        PuzzleSize(40320, 40320),
        PuzzleSize(42000, 42000),
        PuzzleSize(54000, 54000),
        PuzzleSize(60000, 60000),
    )

    /** The sizes sold with [boxCount] on the box that really have another number of pieces (200 -> 204). */
    fun variantsOf(boxCount: Int): List<PuzzleSize> = all.filter { it.boxCount == boxCount && it.exactCount != boxCount }

    /** The size that really has [count] pieces, if one is known. */
    fun withExactCount(count: Int): PuzzleSize? = all.firstOrNull { it.exactCount == count }

    /** The size whose exact count is nearest to [count] and at most [tolerance] away from it (the smaller one if two are equally near). */
    fun nearest(count: Int, tolerance: Int): PuzzleSize? =
        all.filter { abs(it.exactCount - count) <= tolerance }
            .minWithOrNull(compareBy({ abs(it.exactCount - count) }, { it.exactCount }))
}
