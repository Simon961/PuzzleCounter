package com.example.puzzlecounter.analyzer

import android.graphics.Path
import android.graphics.Rect

/** A counted piece: its outline in the pixel coordinates of the analysed photo, and where its number is written. */
class DetectedPiece(
    val path: Path,
    val rect: Rect,
    /** Pixels covered by the piece (the largest connected part of its mask). */
    val area: Int,
    /** A point well inside the piece (the pixel farthest from its border): the number of the piece is written there. */
    val labelX: Float,
    val labelY: Float,
    /** Larger than a single piece can be: probably pieces on top of each other, counted as one (see [PieceCounting]). */
    val marked: Boolean = false,
)

/** The pieces of a photo: every counted piece is one entry of [pieces] and one outline on the analysed photo. */
class DetectionResult(
    val pieces: List<DetectedPiece>,
    imageArea: Int,
    /** The area of a typical piece in pixels of the photo; null if there were too few pieces to tell. */
    val typicalPieceArea: Float? = null,
    /**
     * How big a typical piece is in the photo: the edge of a square of the typical piece's area, as a share of the
     * model input (the size at which the model sees the piece); null if there were too few pieces to tell.
     */
    val typicalPieceEdgeShare: Float? = null,
) {
    /** The number of pieces in the photo. */
    val pieceCount: Int get() = pieces.size

    /** The places where pieces probably lie on top of each other (each counted as one piece, so there may be more). */
    val markedCount: Int = pieces.count { it.marked }

    /** A heap instead of pieces laid out: the count of this photo cannot be relied on. */
    val looksStacked: Boolean = PieceCounting.looksStacked(markedCount, pieces.map { it.area }, imageArea)
}
