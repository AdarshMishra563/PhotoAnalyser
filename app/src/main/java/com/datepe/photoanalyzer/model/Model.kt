package com.datepe.photoanalyzer.model

/*
 * The shared shapes of the app. Three parts meet here:
 *   analysis/  measures the photo on the phone            -> Measurements
 *   network/   asks the backend's AI what it sees          -> AiResult
 *   scoring/   turns both into the rating and the advice   -> PhotoReport (and Comparison for 3 photos)
 * The UI only reads PhotoReport / Comparison.
 */

// ---------------------------------------------------------------------------------------------
// On-device measurements (analysis/)
// ---------------------------------------------------------------------------------------------

/** A rectangle as fractions of the photo's width and height (0..1), origin top-left. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val area: Float get() = width * height
}

/** One face found by ML Kit face *detection* (where a face is and how it is held, never who it is). */
data class FaceSignals(
    val box: Box,
    /** Head turned left/right, degrees (ML Kit Euler Y). 0 = facing the camera. */
    val yaw: Float,
    /** Head tilted up/down, degrees (Euler X). */
    val pitch: Float,
    /** Head tilted sideways, degrees (Euler Z). */
    val roll: Float,
    /** 0..1, null when ML Kit could not tell. */
    val smiling: Float?,
    val leftEyeOpen: Float?,
    val rightEyeOpen: Float?,
    /** Sharpness inside the face box: variance of the Laplacian on a grey copy, 0..~3000+. */
    val sharpness: Float,
    /** Share of the face box's pixels that are blown out (luma >= 250 of 255). */
    val clippedHighlights: Float,
    /** Share of the face box's pixels that are crushed to black (luma <= 5 of 255). */
    val clippedShadows: Float,
    /** Standard deviation of luma inside the face box, 0..1: flat (very low) vs. defined light. */
    val contrast: Float,
)

data class Measurements(
    /** The photo's real size in pixels, after rotating it upright. */
    val width: Int,
    val height: Int,
    /** Whole-photo sharpness, same scale as FaceSignals.sharpness. */
    val sharpness: Float,
    /** Mean luma of the whole photo, 0..1. Used only for whole-photo exposure, never per face. */
    val meanLuma: Float,
    /** Standard deviation of luma of the whole photo, 0..1. */
    val contrast: Float,
    /** Whole-photo share of blown-out pixels (luma >= 250). */
    val clippedHighlights: Float,
    /** Whole-photo share of crushed pixels (luma <= 5). */
    val clippedShadows: Float,
    /** Faces ML Kit found, biggest first. Faces smaller than 0.2% of the photo are dropped (a far face still counts; scoring marks it as small). */
    val faces: List<FaceSignals>,
) {
    val aspect: Float get() = if (height == 0) 1f else width.toFloat() / height
    val mainFace: FaceSignals? get() = faces.firstOrNull()
}

// ---------------------------------------------------------------------------------------------
// What the AI saw (network/) — mirrors the analysis server's response
// ---------------------------------------------------------------------------------------------

enum class FaceVisibility { CLEAR, PARTLY_HIDDEN, HIDDEN, NO_FACE }
enum class Lighting { GOOD, OK, POOR }
enum class Background { CLEAN, SOME_CLUTTER, BUSY }
enum class Expression { WARM, NEUTRAL, SERIOUS, NOT_VISIBLE }
enum class EyeContact { YES, PARTLY, NO, NOT_VISIBLE }
enum class Shot { CLOSE_UP, HEAD_AND_SHOULDERS, HALF_BODY, FULL_BODY, FAR_AWAY }
enum class Recent { YES, UNSURE, DATED }
enum class SafetyFlag(val label: String) {
    NUDITY_OR_SEXUAL("Nudity or sexual content"),
    WEAPON("A weapon"),
    DRUGS("Drugs"),
    VIOLENCE_OR_GORE("Violence or gore"),
    HATE_SYMBOL("A hate symbol"),
    CHILD_ONLY("A child on their own"),
    CONTACT_INFO("Readable contact details"),
    OFFENSIVE_GESTURE("An offensive gesture"),
}

data class AiObservations(
    val peopleCount: Int,
    val faceVisibility: FaceVisibility,
    val sunglasses: Boolean,
    val faceCovered: Boolean,
    val lighting: Lighting,
    val lightingNote: String,
    val background: Background,
    val backgroundNote: String,
    val expression: Expression,
    val eyeContact: EyeContact,
    val shot: Shot,
    val poseNote: String,
    val heavyFilter: Boolean,
    val looksAiGenerated: Boolean,
    val screenshotOrReshot: Boolean,
    val textOrWatermark: Boolean,
    val looksRecent: Recent,
    val safetyFlags: Set<SafetyFlag>,
    val strengths: List<String>,
    val problems: List<String>,
)

sealed interface AiResult {
    data class Seen(val observations: AiObservations, val model: String) : AiResult
    /** The AI's safety filter refused the photo: treated as "don't use this photo". */
    data class Blocked(val message: String) : AiResult
    /** No AI answer (offline, no key, out of credit, timeout). Scoring falls back to the phone's checks. */
    data class Unavailable(val reason: String) : AiResult
}

// ---------------------------------------------------------------------------------------------
// The result (scoring/) — everything the UI shows
// ---------------------------------------------------------------------------------------------

/** The eight things a profile photo is judged on. Weights live in scoring/Weights.kt. */
enum class FactorId { FACE, LIGHTING, SHARPNESS, EXPRESSION, FRAMING, BACKGROUND, SOLO, AUTHENTICITY }

/** Where a factor's score came from. */
enum class Source { PHONE, AI, PHONE_AND_AI }

data class FactorResult(
    val id: FactorId,
    /** Short name for the UI, e.g. "Lighting". */
    val label: String,
    /** Points this factor is worth out of 100. */
    val weight: Int,
    /** 0..1: how well the photo does on this factor. */
    val score: Float,
    val source: Source,
    /** One plain sentence on why, e.g. "Soft window light, no blown-out patches on the face." */
    val finding: String,
    /** True when it could not be checked (AI unavailable): left out and the other weights scaled up. */
    val notChecked: Boolean = false,
)

enum class Verdict(val title: String) {
    USE_IT("Use this photo"),
    COULD_BE_BETTER("Usable, but it could do better"),
    DONT_USE("Don't use this photo"),
}

/** A rule that limits the rating whatever the other factors say, e.g. "Sunglasses hide your eyes: at most 6/10". */
data class Cap(val reason: String, val maxRating: Float)

/** One concrete fix and what it would do to the rating, computed by re-scoring with that factor fixed. */
data class Tip(
    val factor: FactorId,
    /** Imperative and specific: "Face a window" */
    val title: String,
    /** How to do it in one or two sentences. */
    val detail: String,
    val ratingAfter: Float,
    val gain: Float,
)

enum class CheckOutcome { AGREED, PHONE_OVERRODE_AI, AI_FILLED_GAP, AI_UNAVAILABLE }

/** One line of "how we checked the AI": where the phone's measurement and the AI agreed or disagreed. */
data class Check(val title: String, val detail: String, val outcome: CheckOutcome)

data class PhotoReport(
    /** 0..10, one decimal place (e.g. 6.8). */
    val rating: Float,
    val verdict: Verdict,
    /** One sentence summary under the verdict, e.g. "Clear and warm, but the busy background pulls focus." */
    val headline: String,
    /** Always all eight factors, in FactorId order. */
    val factors: List<FactorResult>,
    /** Caps that actually lowered the rating. */
    val caps: List<Cap>,
    /** Reasons the photo must not be used (safety flags, no face at all). Non-empty means DONT_USE. */
    val blockers: List<String>,
    /** "Why this rating": what works and what holds it back, as short specific points. */
    val strengths: List<String>,
    val weaknesses: List<String>,
    /** Best first (biggest gain); at most 4. */
    val tips: List<Tip>,
    val checks: List<Check>,
    /** The main face, to draw on the photo; null when none was found. */
    val face: Box?,
    /** All detected faces (for the overlay when there are several). */
    val faces: List<Box>,
    val aiUsed: Boolean,
) {
    /** What the big number shows: one decimal, e.g. "6.8". */
    val ratingText: String get() = String.format(java.util.Locale.US, "%.1f", rating)
}

/** The bonus: up to three photos of the same person, rated separately and ordered. */
data class RankedPhoto(
    /** Position of this photo in the list the user picked (0-based). */
    val index: Int,
    val report: PhotoReport,
    /** Why it sits where it does, e.g. "Best light and the clearest eye contact of the three." */
    val reason: String,
)

data class Comparison(
    /** Most likeable first. */
    val ranked: List<RankedPhoto>,
    /** One or two sentences on what separates the best from the rest. */
    val summary: String,
)
