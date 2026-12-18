package com.datepe.photoanalyzer.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.model.PhotoReport

/** The real steps of one analysis, in order. The analyzing screen shows them as they happen. */
enum class Step(val label: String) {
    READ("Reading the photo"),
    FACE("Finding the face"),
    LIGHT("Checking light and focus"),
    AI("Asking the AI about background and safety"),
    SCORE("Weighing it up"),
}

sealed interface UiState {
    data object Home : UiState

    /** [photos] are all picked photos; [current] is the one being analysed (0-based). */
    data class Analyzing(
        val photos: List<ImageBitmap>,
        val current: Int,
        val step: Step,
    ) : UiState

    data class Single(val photo: ImageBitmap, val report: PhotoReport) : UiState

    /** [photos] in the order picked; RankedPhoto.index points into it. */
    data class Compare(val photos: List<ImageBitmap>, val comparison: Comparison) : UiState

    data class Failed(val message: String) : UiState
}
