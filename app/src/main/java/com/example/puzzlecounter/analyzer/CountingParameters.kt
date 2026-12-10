package com.example.puzzlecounter.analyzer

/**
 * The four values that decide most about the count. They can be changed in the settings for testing (see
 * `CountingSettingsScreen`); a photo is analysed with the values that are set when its analysis starts. The defaults
 * are the recommended values (their reasons are written next to the constants they come from).
 */
data class CountingParameters(
    /** Confidence of the model from which a detection takes part at all (see [TFLitePieceDetector]). */
    val confidenceThreshold: Float = TFLitePieceDetector.CONFIDENCE_THRESHOLD,
    /** Overlap of two boxes (intersection over union) above which the weaker one is the same detection (NMS). */
    val nmsIouThreshold: Float = TFLitePieceDetector.NMS_IOU_THRESHOLD,
    /** Share of a mask inside a larger object from which it is a part of that object, not a piece (see [PieceCounting]). */
    val duplicateShare: Float = PieceCounting.DUPLICATE_SHARE,
    /** Times the typical piece area from which an object is marked as probably several pieces (see [PieceCounting]). */
    val oversizedRatio: Float = PieceCounting.OVERSIZED_RATIO,
) {
    /** The same values, each held inside the range in which it makes sense. */
    fun limited() = CountingParameters(
        confidenceThreshold = confidenceThreshold.coerceIn(CONFIDENCE_RANGE),
        nmsIouThreshold = nmsIouThreshold.coerceIn(NMS_IOU_RANGE),
        duplicateShare = duplicateShare.coerceIn(DUPLICATE_SHARE_RANGE),
        oversizedRatio = oversizedRatio.coerceIn(OVERSIZED_RATIO_RANGE),
    )

    companion object {
        /** The recommended values. */
        val DEFAULT = CountingParameters()

        /** Below 0.2 visible parts of covered pieces and noise get through, above 0.8 real pieces are lost. */
        val CONFIDENCE_RANGE = 0.20f..0.80f

        /** Below 0.3 neighbours that lie close are lost, above 0.7 the same piece is reported several times. */
        val NMS_IOU_RANGE = 0.30f..0.70f

        /** Below 0.3 pieces that lie partly under others are taken for parts, above 0.9 parts of pieces are counted. */
        val DUPLICATE_SHARE_RANGE = 0.30f..0.90f

        /** Below 1.2 normal large pieces get marked, above 3 the mark hardly ever shows. */
        val OVERSIZED_RATIO_RANGE = 1.20f..3.00f
    }
}
