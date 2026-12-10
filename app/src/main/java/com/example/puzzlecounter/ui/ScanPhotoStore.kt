package com.example.puzzlecounter.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import com.example.puzzlecounter.analyzer.DetectionResult
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

/**
 * The photos of a check that are on the device, and only as long as they are needed.
 *
 * A photo is analysed in memory; the only thing written to storage is its preview, the photo with every counted
 * piece outlined and numbered (see [save]), which the user looks at while deciding whether to keep the photo. The
 * preview is deleted as soon as the photo is confirmed or replaced, and everything that is left is deleted when the
 * check ends - on the result screen, when another check starts, when the app is closed and, for what a process that was
 * ended in the middle of a check left behind, at the next start. What a check keeps are its counts (see
 * [HistoryManager]), never its photos.
 *
 * The previews are in the cache of the app: that is where the system may also delete them when storage runs low.
 */
open class ScanPhotoStore(context: Context) {
    private val dir = File(context.cacheDir, DIR_NAME)

    /**
     * Writes the preview of [photo] and returns the path of the file: every counted piece outlined once and numbered
     * once (see [annotatedCopy]), so that the count can be checked by eye.
     */
    open fun save(photo: Bitmap, result: DetectionResult): String {
        // The picture comes first: if there is not enough memory for it, no empty file is left behind.
        val annotated = annotatedCopy(photo, result)
        try {
            dir.mkdirs()
            val file = File.createTempFile("preview_", ".jpg", dir)
            try {
                // compress() reports a failed write (a full disk) by returning false, not by throwing
                val written = file.outputStream().use { annotated.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                if (!written) throw IOException("The preview could not be written: ${file.name}")
            } catch (e: Exception) {
                file.delete()
                throw e
            }
            return file.absolutePath
        } finally {
            annotated.recycle()
        }
    }

    /** Deletes the preview at [path] (nothing happens for another file, or if the path is null). */
    open fun delete(path: String?) {
        if (path == null) return
        val file = File(path)
        if (file.parentFile?.canonicalFile == dir.canonicalFile && !file.delete() && file.exists()) {
            Log.w(TAG, "Vorschau konnte nicht gelöscht werden: $path")
        }
    }

    /** Deletes every preview. */
    open fun clear() {
        dir.listFiles()?.forEach { if (!it.delete() && it.exists()) Log.w(TAG, "Vorschau konnte nicht gelöscht werden: ${it.name}") }
    }

    /**
     * The photo with every counted piece outlined and numbered: one outline and one number for each piece, nothing for
     * what is not counted. The numbers run in reading order (rows as tall as a typical piece, each from left to right),
     * so the last one is the total; each stands at the point of its piece that lies farthest from the border, in a size
     * that follows the size of the pieces. Marked pieces (probably several on top of each other, counted as one, see
     * `PieceCounting`) are outlined in amber.
     */
    private fun annotatedCopy(original: Bitmap, result: DetectionResult): Bitmap {
        val bmp = original.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bmp)

        val typicalArea = result.typicalPieceArea ?: result.pieces.map { it.area }.sorted().let { it.getOrElse(it.size / 2) { 0 } }.toFloat()
        val typicalEdge = sqrt(typicalArea).coerceAtLeast(1f)

        val shadow = strokePaint(Color.BLACK, 5f)
        val pieceFill = fillPaint(PIECE_COLOR, 28)
        val pieceStroke = strokePaint(PIECE_COLOR, 2.5f)
        val markedFill = fillPaint(MARKED_COLOR, 60)
        val markedStroke = strokePaint(MARKED_COLOR, 4f)
        val numberText = textPaint((typicalEdge * NUMBER_SIZE_PER_EDGE).coerceIn(MIN_NUMBER_SIZE, MAX_NUMBER_SIZE)).apply {
            typeface = Typeface.DEFAULT_BOLD
        }

        val inReadingOrder = result.pieces.sortedWith(compareBy({ (it.labelY / typicalEdge).toInt() }, { it.labelX }))
        // All outlines first, then all numbers: an outline must not cover the number of a neighbour.
        for (piece in inReadingOrder) {
            canvas.drawPath(piece.path, if (piece.marked) markedFill else pieceFill)
            canvas.drawPath(piece.path, shadow)
            canvas.drawPath(piece.path, if (piece.marked) markedStroke else pieceStroke)
        }
        val metrics = numberText.fontMetrics
        val baselineShift = -(metrics.ascent + metrics.descent) / 2f
        inReadingOrder.forEachIndexed { index, piece ->
            val number = (index + 1).toString()
            canvas.drawText(number, piece.labelX - numberText.measureText(number) / 2f, piece.labelY + baselineShift, numberText)
        }
        return bmp
    }

    private fun strokePaint(argb: Int, width: Float) =
        Paint().apply { color = argb; style = Paint.Style.STROKE; strokeWidth = width; isAntiAlias = true }

    private fun fillPaint(argb: Int, alphaValue: Int) =
        Paint().apply { color = argb; alpha = alphaValue; style = Paint.Style.FILL }

    private fun textPaint(size: Float) =
        Paint().apply { color = Color.WHITE; textSize = size; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.BLACK) }

    internal companion object {
        private const val TAG = "ScanPhotoStore"
        const val DIR_NAME = "scan_photos"
        private const val JPEG_QUALITY = 92

        private const val PIECE_COLOR = 0xFF00FF66.toInt()
        private const val MARKED_COLOR = 0xFFFFB300.toInt()

        /** The numbers are this share of a typical piece's edge high (about 15 px on a pile of 200 pieces at 1024 px). */
        private const val NUMBER_SIZE_PER_EDGE = 0.4f
        private const val MIN_NUMBER_SIZE = 12f
        private const val MAX_NUMBER_SIZE = 40f
    }
}
