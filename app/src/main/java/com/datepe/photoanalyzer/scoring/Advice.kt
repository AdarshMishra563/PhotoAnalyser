package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.FactorResult
import com.datepe.photoanalyzer.model.Tip
import kotlin.math.max

/** One concrete fix: an imperative title and one or two sentences on how. */
internal data class Fix(val title: String, val detail: String)

/** Every fix the app can suggest. Each factor picks the one that matches what is actually wrong. */
internal object Fixes {
    // Face
    val SHOW_FACE = Fix("Show your face clearly", "Use a photo where your whole face is visible and nothing covers it: no mask, hand, hat brim or deep shadow.")
    val GET_CLOSER = Fix("Get closer: head and shoulders", "Step closer or crop in so your face fills roughly a tenth to a third of the photo.")
    val STEP_BACK = Fix("Step back a little", "Hold the camera at arm's length or further and include your shoulders; very close shots feel cramped.")
    val WHOLE_FACE = Fix("Keep your whole face in the frame", "Re-crop or retake so there's a little space around your face on every side.")
    val CLEAR_FACE = Fix("Clear your face", "Move hair, hands, a phone or a cap brim away so all of your face shows.")

    // Lighting
    val OUT_OF_SUN = Fix("Move out of direct sun", "Stand in open shade or by a window so no part of your face turns pure white.")
    val LIGHT_IN_FRONT = Fix("Turn so the light is in front of you", "Keep the window or the sun in front of you, not behind, so your face isn't in shadow.")
    val FACE_WINDOW = Fix("Face a window", "Soft daylight from in front of you lights your face evenly and gives it shape.")
    val SOFTEN_LIGHT = Fix("Soften the light", "Direct light makes hard shadows; try open shade, an overcast day or a window with a thin curtain.")
    val MORE_LIGHT = Fix("Find more light", "Shoot near a window in daytime or under a bright, soft light instead of in a dim room.")

    // Sharpness
    val HOLD_STILL = Fix("Hold still and tap to focus on your face", "Tap your face on the screen before shooting and keep your elbows in, or use the back camera, which is sharper.")
    val ORIGINAL_FILE = Fix("Upload the original photo", "Use the full-size photo from your camera roll, not a screenshot or a copy sent through a chat app.")

    // Expression
    val LOOK_AT_LENS = Fix("Look straight at the lens", "Face the camera and look into the lens, not at the screen; that's what reads as eye contact.")
    val EYES_OPEN = Fix("Retake with your eyes open", "Take a burst of shots and pick one where your eyes are open.")
    val RELAXED = Fix("Try a relaxed expression", "An easy, natural expression (a smile or not) reads as approachable. Think of something that makes you laugh just before the shot.")

    // Framing
    val PORTRAIT = Fix("Shoot or crop to portrait 4:5", "Profile cards are portrait: crop to 4:5 or 3:4 with your face in the upper half.")
    val FACE_HIGHER = Fix("Put your face in the upper half", "Crop or tilt the camera so your eyes sit about a third of the way down the photo.")
    val CENTRE = Fix("Centre yourself", "Keep yourself near the middle so the profile card's crop doesn't cut you off.")
    val HEADROOM = Fix("Leave a little room above your head", "Step back or hold the camera a bit higher so the top of your head is in the shot.")
    val LEVEL = Fix("Hold the camera level", "A straight horizon and an upright head look more natural; a slight tilt is fine.")
    val HEAD_AND_SHOULDERS = Fix("Lead with a head-and-shoulders shot", "Keep full-body photos for later in your profile; your main photo should show your face clearly.")

    // Background
    val PLAIN_BACKGROUND = Fix("Stand in front of a plain wall or open space", "A simple background keeps attention on you: move away from clutter, crowds and mess.")

    // Solo
    val RETAKE_SOLO = Fix("Retake it on your own", "Matches can't tell which one is you. Use a solo shot as your main photo, or crop the others out if your face stays sharp.")
    val NO_SUNGLASSES = Fix("Take off the sunglasses", "Your eyes are the first thing people look at; regular glasses are fine.")
    val UNCOVER_FACE = Fix("Uncover your face", "Move the mask, scarf, hand or phone away from your face.")

    // Authenticity
    val UNEDITED = Fix("Upload the unedited photo", "Heavy filters and smoothing make you look different in person; a light touch-up is fine.")
    val NOT_A_SCREENSHOT = Fix("Use the original, not a screenshot", "Screenshots and photos of a screen or a print lose detail and look second-hand.")
    val NO_TEXT = Fix("Remove the text or watermark", "Crop it out or use the original photo without captions or app overlays.")
    val RECENT_PHOTO = Fix("Use a recent photo", "Matches expect you to look like your photos when you meet.")
    val REAL_PHOTO = Fix("Use a real photo of you", "AI-generated or heavily synthesised images aren't you; use an actual photo.")
}

/**
 * "How to improve": the fixes as steps, in the order that raises the rating most, each step
 * building on the ones before it (how a 5/10 photo becomes an 8/10).
 *
 * A fix raises one checked factor scoring below [Reporting.TIP_BELOW] to [Reporting.TIP_TARGET]
 * and lifts the caps that factor causes (e.g. "Take off the sunglasses" lifts the sunglasses cap).
 * Step 1 is the fix that gains most on its own; step 2 the one that gains most on top of step 1,
 * and so on. A tip's ratingAfter is the rating after steps 1..k; its gain is what step k adds.
 * At most [Reporting.MAX_TIPS] steps, none adding less than [Reporting.TIP_MIN_GAIN].
 *
 * Steps, not separate tips, because caps hide problems: while sunglasses cap a photo at 6.5, a
 * busy background costs nothing on its own, yet it matters as soon as the sunglasses come off.
 */
internal object Advice {

    fun tips(scored: List<Scored>, caps: List<CapRule>, blocked: Boolean, rating: Float): List<Tip> {
        // A blocked photo needs replacing, not polishing: its blockers already say why.
        if (blocked) return emptyList()
        var factors = scored.map { it.result }
        var capsLeft = caps
        var current = rating
        val left = scored
            .filter { !it.result.notChecked && it.result.score < Reporting.TIP_BELOW && it.fix != null }
            .toMutableList()
        val steps = mutableListOf<Tip>()
        while (steps.size < Reporting.MAX_TIPS && left.isNotEmpty()) {
            // The fix that adds most on top of the steps so far.
            val next = left.maxBy { ratingWithFix(factors, capsLeft, it.id) }
            val after = ratingWithFix(factors, capsLeft, next.id)
            val gain = round1(after - current)
            val fix = next.fix ?: break
            if (gain < Reporting.TIP_MIN_GAIN) break
            steps += Tip(next.id, fix.title, fix.detail, after, gain)
            factors = raise(factors, next.id)
            capsLeft = capsLeft.filter { it.factor != next.id }
            current = after
            left.remove(next)
        }
        return steps
    }

    /** What fixing each factor alone would add to the rating: orders the weaknesses by what is really at stake. */
    fun stakes(scored: List<Scored>, caps: List<CapRule>, rating: Float): Map<FactorId, Float> {
        val factors = scored.map { it.result }
        return scored.filter { !it.result.notChecked }.associate { it.id to ratingWithFix(factors, caps, it.id) - rating }
    }

    /** The rating with factor [id] raised to the tip target and the caps it causes lifted. */
    private fun ratingWithFix(factors: List<FactorResult>, caps: List<CapRule>, id: FactorId): Float {
        val left = caps.filter { it.factor != id }
        return Rating.limit(Rating.points(raise(factors, id)), left.map { it.maxRating })
    }

    private fun raise(factors: List<FactorResult>, id: FactorId): List<FactorResult> =
        factors.map { if (it.id == id) it.copy(score = max(it.score, Reporting.TIP_TARGET)) else it }
}
