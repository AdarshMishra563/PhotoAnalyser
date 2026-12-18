package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.AiObservations
import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.Check
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.FaceSignals
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.Measurements

/**
 * What the phone measured and what the AI saw, side by side, with the face and the people count
 * reconciled. Where the phone can measure something it checks the AI; each reconciliation becomes
 * a [Check] for the "How we checked the AI" section.
 */
internal class Evidence(val m: Measurements, val aiResult: AiResult) {
    /** The AI's observations, or null when it was unavailable or refused the photo. */
    val ai: AiObservations? = (aiResult as? AiResult.Seen)?.observations

    /** The biggest face the phone found (ML Kit detection: where a face is, never who). */
    val face: FaceSignals? = m.mainFace

    /** Faces big enough to be someone in the photo with you; much smaller ones are bystanders. */
    val phonePeople: Int = face?.let { main ->
        m.faces.count { it.box.area >= main.box.area * Thresholds.BYSTANDER_SHARE }
    } ?: 0

    val bystanders: Int = m.faces.size - phonePeople

    val aiSawFace: Boolean = ai != null && ai.faceVisibility != FaceVisibility.NO_FACE

    /** Nobody found a face: the phone found none and the AI agreed, or wasn't there to look. */
    val noFace: Boolean = face == null && !aiSawFace

    /**
     * How many people are in the photo.
     * - No AI: the phone's count.
     * - The AI counted no one but the phone measured a face: the measurement stands.
     * - Otherwise the AI's count. If the phone found more, the extra faces are usually on posters,
     *   screens or photos (the AI is told not to count those); if it found fewer, the others were
     *   too small or turned for the phone's detector.
     */
    val people: Int = when {
        ai == null -> phonePeople
        ai.peopleCount == 0 && phonePeople > 0 -> phonePeople
        else -> ai.peopleCount
    }

    /** Why BACKGROUND and AUTHENTICITY couldn't be checked, in words. */
    val aiMissing: String = when (aiResult) {
        is AiResult.Blocked -> "the AI's safety filter refused this photo"
        else -> "the AI wasn't available"
    }

    /** The people-count and face checks (the lighting and eye-contact checks come from their factors). */
    fun checks(): List<Check> {
        val ai = ai ?: return emptyList()
        return listOf(peopleCheck(ai), faceCheck(ai))
    }

    private fun peopleCheck(ai: AiObservations): Check {
        val title = "People in the photo"
        val extra = if (bystanders > 0) " (and ${faces(bystanders)} too small to count, in the background)" else ""
        val phoneSays = "the phone found ${faces(phonePeople)}$extra"
        val aiSays = "the AI counted ${people(ai.peopleCount)}"
        return when {
            phonePeople == ai.peopleCount ->
                Check(title, "${capFirst(phoneSays)} and $aiSays.", CheckOutcome.AGREED)
            ai.peopleCount == 0 ->
                Check(title, "The AI counted no one, but $phoneSays, so the measurement stands.", CheckOutcome.PHONE_OVERRODE_AI)
            phonePeople > ai.peopleCount ->
                Check(
                    title,
                    "${capFirst(phoneSays)} but $aiSays. The phone also picks up faces on posters, screens and photos, so the AI's count was used.",
                    CheckOutcome.AI_FILLED_GAP,
                )
            else ->
                Check(
                    title,
                    "${capFirst(phoneSays)} but $aiSays: some faces were too small or turned for the phone's detector, so the AI's count was used.",
                    CheckOutcome.AI_FILLED_GAP,
                )
        }
    }

    private fun faceCheck(ai: AiObservations): Check {
        val title = "Face"
        val v = ai.faceVisibility
        return when {
            face != null && v == FaceVisibility.NO_FACE -> Check(
                title,
                "The AI said it saw no face, but the phone measured one covering ${pct(face.box.area)} of the photo, so the face was scored from the measurement.",
                CheckOutcome.PHONE_OVERRODE_AI,
            )
            face != null -> Check(
                title,
                "The phone found your face (${pct(face.box.area)} of the photo) and the AI saw it ${visibilityWords(v)}.",
                CheckOutcome.AGREED,
            )
            v != FaceVisibility.NO_FACE -> Check(
                title,
                "The phone's detector found no face (it can miss small or turned faces), but the AI saw one ${visibilityWords(v)}, so the AI's view was used.",
                CheckOutcome.AI_FILLED_GAP,
            )
            else -> Check(title, "Neither the phone nor the AI found a face.", CheckOutcome.AGREED)
        }
    }
}

internal fun visibilityWords(v: FaceVisibility): String = when (v) {
    FaceVisibility.CLEAR -> "clearly"
    FaceVisibility.PARTLY_HIDDEN -> "partly hidden"
    FaceVisibility.HIDDEN -> "mostly hidden"
    FaceVisibility.NO_FACE -> "nowhere"
}
