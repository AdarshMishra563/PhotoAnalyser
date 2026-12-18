package com.datepe.photoanalyzer.ui.result

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.Tip
import com.datepe.photoanalyzer.ui.components.oneDecimal

/**
 * What the person has switched on while reading one report: the photo guides, and the tip being previewed.
 * Kept in one place because they affect each other (previewing a framing tip turns the framing guide on).
 */
@Stable
class ReportViewState(report: PhotoReport) {
    private val tips = report.tips
    private val rating = report.rating

    /** The face brackets. On by default when there is a face to show. */
    var showFace by mutableStateOf(report.face != null)
        private set

    /** Rule of thirds and the eye band. */
    var showFraming by mutableStateOf(false)
        private set

    /**
     * The tip being tried out: the rating shows its ratingAfter and its factor row lights up.
     * Tips are steps that build on each other, so trying step 3 shows the rating after steps 1 to 3.
     */
    var previewTip by mutableStateOf<Tip?>(null)
        private set

    /** The guides as they were before a preview switched one on, to put back when the preview ends. */
    private var guidesBeforePreview: Pair<Boolean, Boolean>? = null

    fun setFace(on: Boolean) {
        showFace = on
        guidesBeforePreview = null // the person chose; keep their choice after the preview
    }

    fun setFraming(on: Boolean) {
        showFraming = on
        guidesBeforePreview = null
    }

    /** Double tap on the photo: all guides on, or all off if any is on. */
    fun toggleAllGuides() {
        val turnOn = !(showFace || showFraming)
        showFace = turnOn
        showFraming = turnOn
        guidesBeforePreview = null
    }

    /** What replaces the verdict while a step is tried: "If you fix this: +0.7" or "With steps 1–3: +2.1". */
    val previewNote: String?
        get() = previewTip?.let { tip ->
            val step = tips.indexOf(tip) + 1
            if (step <= 1) {
                "If you fix this: +${tip.gain.oneDecimal()}"
            } else {
                "With steps 1–$step: +${(tip.ratingAfter - rating).oneDecimal()}"
            }
        }

    /** Tap a tip to try it; tap it again to undo; tap another to switch. */
    fun togglePreview(tip: Tip) {
        val wasThisTip = previewTip == tip
        endPreview()
        if (wasThisTip) return

        guidesBeforePreview = showFace to showFraming
        when (tip.factor) {
            FactorId.FACE -> showFace = true
            FactorId.FRAMING -> showFraming = true
            else -> Unit
        }
        previewTip = tip
    }

    private fun endPreview() {
        guidesBeforePreview?.let { (face, framing) ->
            showFace = face
            showFraming = framing
        }
        guidesBeforePreview = null
        previewTip = null
    }
}
