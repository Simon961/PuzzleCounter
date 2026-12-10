package com.example.puzzlecounter.analyzer

/**
 * The mask of one object the model found: [pixels] is a [width] x [height] raster whose top left pixel lies at
 * ([left], [top]) of the photo. [area] is the size of the object (its largest connected part, the part that is drawn),
 * [score] the confidence of the model.
 */
internal class InstanceMask(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val pixels: BooleanArray,
    val area: Int,
    val score: Float,
) {
    val pixelCount: Int = pixels.count { it }
}

/** What an object of the model is for the count. */
internal enum class Verdict {
    /** One piece. */
    PIECE,

    /**
     * One piece by the model, but larger than any single piece can be: most likely pieces that lie on top of each other
     * and that the model sees as one object. It counts as one piece and is marked, so the user can lay them out.
     */
    OVERSIZED,

    /** The same object as a larger one (a part of it that the model reported again): not a piece of its own. */
    DUPLICATE,

    /** The model reported a box but no pixel of a mask: there is nothing to see, and nothing to count. */
    EMPTY,
}

/** The [verdicts] for the objects, in their order, and the [typicalArea] of a piece (null if there are too few pieces). */
internal class Judgement(val verdicts: List<Verdict>, val typicalArea: Float?)

internal val Verdict.isCounted: Boolean get() = this == Verdict.PIECE || this == Verdict.OVERSIZED

/**
 * How the pieces of a photo are counted from the objects the model found.
 *
 * The model is an instance segmentation model: it reports every piece it sees as an object of its own, with a mask of
 * the piece. The count is therefore the number of these objects, and every counted piece is one outline on the
 * analysed photo. Nothing is added or estimated from areas: a piece's area says little about how many pieces it is
 * (the knobs and holes of a cut make single pieces differ in size by half of a piece), and an estimate the user cannot
 * see on the photo cannot be checked. Two things are judged:
 *
 *  - Duplicates. The model sometimes reports a part of a piece once more (a knob, a printed detail) as a small object
 *    that lies inside the piece. Two different pieces cannot cover the same place of the photo with most of their
 *    visible area: pieces that lie apart or touch share no pixels, and a piece that lies partly under another one shows
 *    only the part beside it. So an object of which at least [DUPLICATE_SHARE] of the mask lies inside a larger object is
 *    that object again.
 *  - Oversized objects. A piece is a cell of the cut with a knob or a hole on each side; a knob adds about an eighth of a
 *    cell and a hole takes the same away, so the typical piece (as many knobs as holes) has the area of a cell, and a
 *    piece with four knobs comes to about one and a half cells at most - [OVERSIZED_RATIO] times the typical piece. A
 *    larger object is most likely several pieces on top of each other that the model could not tell apart. How many cannot be known from the photo: it counts as one and
 *    is marked, and the user is told that there may be more.
 *
 * Measured afterwards on scenes of real pieces with a known number (10 to 160 pieces, apart, touching or up to 45 %
 * covered): no single piece lay to more than 42 % inside another object, and none was larger than 1.4 times the median.
 */
internal object PieceCounting {

    /** At least this share of an object's mask inside a larger object makes it a duplicate of that object. */
    const val DUPLICATE_SHARE = 0.5f

    /** An object at least this many times the typical piece area is marked as possibly several pieces. */
    const val OVERSIZED_RATIO = 1.5f

    /** Fewer pieces than this tell nothing about the typical size of a piece (no object is marked then). */
    const val MIN_PIECES_FOR_TYPICAL_SIZE = 8

    /** A single object covering this share of the photo is a heap, not a piece. */
    const val MAX_OBJECT_IMAGE_SHARE = 0.40f

    /**
     * More marked places than this make the photo one of a heap: every marked place hides at least one piece, and more
     * than three are more than the counting accuracy of a photo (about three pieces, see `countingTolerance`).
     */
    const val MAX_MARKED_PLACES = 3

    /** The verdict for each of the [objects], with the thresholds of [parameters]. */
    fun judge(objects: List<InstanceMask>, parameters: CountingParameters = CountingParameters.DEFAULT): Judgement {
        val verdicts = Array(objects.size) { i ->
            when {
                objects[i].pixelCount == 0 -> Verdict.EMPTY
                isDuplicate(i, objects, parameters.duplicateShare) -> Verdict.DUPLICATE
                else -> Verdict.PIECE
            }
        }
        val typicalArea = typicalPieceArea(objects.indices.filter { verdicts[it] == Verdict.PIECE }.map { objects[it].area })
        if (typicalArea != null) {
            for (i in objects.indices) {
                if (verdicts[i] == Verdict.PIECE && objects[i].area >= parameters.oversizedRatio * typicalArea) verdicts[i] = Verdict.OVERSIZED
            }
        }
        return Judgement(verdicts.toList(), typicalArea)
    }

    /** The area of a typical piece: the median of the pieces' [areas], or null if there are too few of them. */
    fun typicalPieceArea(areas: List<Int>): Float? {
        if (areas.size < MIN_PIECES_FOR_TYPICAL_SIZE) return null
        val sorted = areas.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle].toFloat() else (sorted[middle - 1] + sorted[middle]) / 2f
    }

    /** Whether the photo shows a heap rather than pieces laid out: an object far too large, or too many marked places. */
    fun looksStacked(markedPlaces: Int, areas: List<Int>, imageArea: Int): Boolean =
        markedPlaces > MAX_MARKED_PLACES || areas.any { it > imageArea * MAX_OBJECT_IMAGE_SHARE }

    /**
     * Whether at least [share] (normally [DUPLICATE_SHARE]) of the mask of object [i] lies inside an object that ranks above it: a larger one
     * or, as large, a more confident one (and, all equal, the earlier one, so that of two identical objects one stays).
     */
    private fun isDuplicate(i: Int, objects: List<InstanceMask>, share: Float): Boolean {
        val small = objects[i]
        for (j in objects.indices) {
            if (j == i) continue
            val other = objects[j]
            val ranksAbove = other.pixelCount > small.pixelCount ||
                (other.pixelCount == small.pixelCount && (other.score > small.score || (other.score == small.score && j < i)))
            if (ranksAbove && overlappingPixels(small, other) >= share * small.pixelCount) return true
        }
        return false
    }

    /** The pixels that the masks of [a] and [b] both cover. */
    private fun overlappingPixels(a: InstanceMask, b: InstanceMask): Int {
        val left = maxOf(a.left, b.left)
        val top = maxOf(a.top, b.top)
        val right = minOf(a.left + a.width, b.left + b.width)
        val bottom = minOf(a.top + a.height, b.top + b.height)
        var count = 0
        for (y in top until bottom) {
            val rowA = (y - a.top) * a.width - a.left
            val rowB = (y - b.top) * b.width - b.left
            for (x in left until right) {
                if (a.pixels[rowA + x] && b.pixels[rowB + x]) count++
            }
        }
        return count
    }
}
