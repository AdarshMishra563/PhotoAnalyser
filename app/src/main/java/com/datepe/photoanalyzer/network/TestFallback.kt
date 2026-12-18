package com.datepe.photoanalyzer.network

import com.datepe.photoanalyzer.model.AiObservations
import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.Check
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.Expression
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.Measurements
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.Recent
import com.datepe.photoanalyzer.model.Shot

/**
 * FOR TESTING ONLY, while the AI service is out of credit: when the AI can't answer and
 * `aiTestFallback=true` is set in local.properties, a fixed, middle-of-the-road answer stands in
 * so the whole flow can be tried. It copies the face count from the phone's own detection, and
 * every report made with it says so at the top of "How we checked the AI".
 * Turn it off (or remove this file and its two call sites) for a real run.
 */
object TestFallback {
    const val MODEL = "test sample"

    fun answer(measurements: Measurements, reason: String): AiResult.Seen {
        val faces = measurements.faces.size
        val note = "Test sample: the AI was unavailable ($reason)."
        return AiResult.Seen(
            AiObservations(
                peopleCount = maxOf(faces, 1),
                faceVisibility = if (faces > 0) FaceVisibility.CLEAR else FaceVisibility.NO_FACE,
                sunglasses = false,
                faceCovered = false,
                lighting = Lighting.OK,
                lightingNote = note,
                background = Background.SOME_CLUTTER,
                backgroundNote = note,
                expression = Expression.NEUTRAL,
                eyeContact = EyeContact.PARTLY,
                shot = Shot.HEAD_AND_SHOULDERS,
                poseNote = note,
                heavyFilter = false,
                looksAiGenerated = false,
                screenshotOrReshot = false,
                textOrWatermark = false,
                looksRecent = Recent.UNSURE,
                safetyFlags = emptySet(),
                strengths = emptyList(),
                problems = emptyList(),
            ),
            MODEL,
        )
    }

    /** Puts the test-sample warning first in the report's checks, so it is never mistaken for a real AI answer. */
    fun mark(report: PhotoReport, reason: String): PhotoReport = report.copy(
        checks = listOf(
            Check(
                title = "Test sample used instead of the AI",
                detail = "The AI was unavailable ($reason), so a fixed test answer filled in background, " +
                    "sunglasses, filters and safety. Those parts of this result are not a real check.",
                outcome = CheckOutcome.AI_UNAVAILABLE,
            ),
        ) + report.checks,
    )
}
