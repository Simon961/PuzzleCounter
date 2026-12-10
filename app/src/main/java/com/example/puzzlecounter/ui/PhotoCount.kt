package com.example.puzzlecounter.ui

/** What one confirmed photo added to a check: the numbers the check keeps of it (the photo itself is deleted). */
data class PhotoCount(
    val pieces: Int,
    /**
     * Places of the photo where pieces probably lay on top of each other: each was counted as one piece, so there may
     * be more. (Checks saved before 2026-12 kept the places where the number was estimated here, which are the same kind
     * of place.)
     */
    val markedPlaces: Int = 0,
    /** The photo was kept although the analysis advised against it (too dark, blurry, pieces on top of each other ...). */
    val warned: Boolean = false,
)

/** The photos as text, `pieces:markedPlaces` (with `:w` after a warned photo) for each, joined by `|`. */
internal fun List<PhotoCount>.encode(): String =
    joinToString("|") { "${it.pieces}:${it.markedPlaces}" + if (it.warned) ":w" else "" }

/** The photos of [text] (see [encode]); an empty list for no text, null if the text is malformed. */
internal fun decodePhotoCounts(text: String?): List<PhotoCount>? {
    if (text.isNullOrEmpty()) return emptyList()
    return text.split("|").map { token ->
        val parts = token.split(":")
        if (parts.size !in 2..3 || (parts.size == 3 && parts[2] != "w")) return null
        val pieces = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val markedPlaces = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        PhotoCount(pieces, markedPlaces, warned = parts.size == 3)
    }
}
