package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.FactorResult
import com.datepe.photoanalyzer.model.Shot
import com.datepe.photoanalyzer.model.Verdict
import kotlin.math.min
import kotlin.math.pow

/**
 * Caps: problems that limit the rating whatever the other factors say. Each belongs to the factor
 * whose fix lifts it. Group photos and sunglasses are capped because matches can't see who you
 * are, not as a judgement of the person.
 *
 * [reason] is written to read on its own ("Sunglasses hide your eyes") and after "because".
 */
internal enum class CapRule(val factor: FactorId, val maxRating: Float, val reason: String) {
    GROUP(FactorId.SOLO, Caps.GROUP, "There's more than one person, so matches can't tell which one is you"),
    SUNGLASSES(FactorId.SOLO, Caps.SUNGLASSES, "Sunglasses hide your eyes"),
    FACE_COVERED(FactorId.SOLO, Caps.FACE_COVERED, "Something covers part of your face"),
    FACE_HIDDEN(FactorId.FACE, Caps.FACE_HIDDEN, "Your face is mostly hidden or turned away"),
    SMALL_FACE(FactorId.FACE, Caps.SMALL_FACE, "Your face is too small to see who you are"),
    VERY_BLURRY(FactorId.SHARPNESS, Caps.VERY_BLURRY, "Your face is very blurry"),
    POOR_LIGHT(FactorId.LIGHTING, Caps.POOR_LIGHT, "The light is too poor to see your face well"),
    SCREENSHOT(FactorId.AUTHENTICITY, Caps.SCREENSHOT, "It looks like a screenshot or a photo of a screen"),
}

/** A reason the photo must not be used, and the most it can be rated. */
internal data class Blocker(val reason: String, val maxRating: Float)

internal object Rules {

    fun caps(e: Evidence, factors: List<FactorResult>): List<CapRule> {
        val ai = e.ai
        val f = e.face
        val lighting = factors.first { it.id == FactorId.LIGHTING }
        return buildList {
            if (e.people >= 2) add(CapRule.GROUP)
            if (ai?.sunglasses == true) add(CapRule.SUNGLASSES)
            if (ai?.faceCovered == true) add(CapRule.FACE_COVERED)
            if (ai?.faceVisibility == FaceVisibility.HIDDEN) add(CapRule.FACE_HIDDEN)
            val smallFace = if (f != null) f.box.area < Thresholds.FACE_SMALL else e.aiSawFace && ai?.shot == Shot.FAR_AWAY
            if (smallFace) add(CapRule.SMALL_FACE)
            if (!e.noFace && Factors.focus(e).veryBlurry) add(CapRule.VERY_BLURRY)
            if (!lighting.notChecked && lighting.score < Caps.POOR_LIGHT_BELOW) add(CapRule.POOR_LIGHT)
            if (ai?.screenshotOrReshot == true) add(CapRule.SCREENSHOT)
        }
    }

    fun blockers(e: Evidence): List<Blocker> = buildList {
        if (e.aiResult is AiResult.Blocked) {
            add(Blocker("The AI's safety filter refused this photo, so it can't go on a dating profile.", Caps.BLOCKED))
        }
        e.ai?.safetyFlags?.sortedBy { it.ordinal }?.forEach { flag ->
            add(Blocker("Not allowed on a dating profile: ${lowerFirst(flag.label)}.", Caps.BLOCKED))
        }
        if (e.noFace) {
            val why = if (e.aiResult is AiResult.Unavailable) " (the phone found none, and the AI check wasn't available)" else ""
            add(Blocker("No face found$why: your main photo needs to show your face.", Caps.BLOCKED))
        }
        if (e.ai?.looksAiGenerated == true) {
            add(Blocker("It looks AI-generated: your profile has to show the real you.", Caps.AI_GENERATED))
        }
    }
}

internal object Rating {
    /**
     * The rating before caps: the share of points earned (unchecked factors are left out, so the rest
     * scale up), bent by [Reporting.RATING_CURVE] so a photo must be good on everything to score high.
     */
    fun points(factors: List<FactorResult>): Float {
        val checked = factors.filter { !it.notChecked }
        val possible = checked.sumOf { it.weight }
        if (possible == 0) return 0f
        val earned = checked.map { it.weight * it.score }.sum()
        val share = (earned / possible).coerceIn(0f, 1f)
        return 10f * share.toDouble().pow(Reporting.RATING_CURVE.toDouble()).toFloat()
    }

    /** The points limited by every cap and blocker, rounded to one decimal. */
    fun limit(points: Float, maxRatings: List<Float>): Float =
        round1(min(points, maxRatings.minOrNull() ?: 10f).coerceIn(0f, 10f))

    fun verdict(rating: Float, blocked: Boolean): Verdict = when {
        blocked -> Verdict.DONT_USE
        rating >= Reporting.USE_IT_FROM -> Verdict.USE_IT
        rating >= Reporting.COULD_BE_BETTER_FROM -> Verdict.COULD_BE_BETTER
        else -> Verdict.DONT_USE
    }
}
