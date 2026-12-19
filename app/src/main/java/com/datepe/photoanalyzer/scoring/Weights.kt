package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.Expression
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.Shot

/**
 * EVERY NUMBER THE RATING USES IS IN THIS FILE. Change one here and the rating, the tips, the
 * comparison and the shared report all follow; no other file needs editing.
 *
 * WHY THESE FACTORS AND WEIGHTS
 * Advice from dating apps and research on photo feedback points the same way: a first photo works
 * when people can see who you are and feel they could talk to you. That means a face that is
 * clearly visible with the eyes showing (no sunglasses), eye contact and a genuine, relaxed
 * expression, good light, sharp focus, just you in the shot (a group photo first leaves people
 * guessing which one is you) and a background that doesn't compete with you.
 * The weights follow that order: seeing your face matters most (20); light, expression and framing
 * next (15 each); focus, background and being solo (10 each); looking natural and current gets a
 * small share (5) because its serious cases (AI-generated, screenshots) are caps and blockers instead.
 * No statistics are quoted on purpose: the order of what matters is well supported, the exact
 * numbers are our judgement and are meant to be tuned.
 *
 * FAIRNESS
 * "Likeable" here means the photo's quality and presentation, never the person. Nothing reads
 * gender, age, skin tone or attractiveness. Light is never judged by how bright a face is (the
 * measurements don't contain face brightness at all), and face focus is measured relative to the
 * face's own contrast so darker skin isn't read as blurrier. A neutral expression costs very little.
 * Group photos and sunglasses are capped because matches can't see who you are, not as a
 * judgement of the person.
 *
 * HOW THE RATING IS MADE
 * share  = sum(weight x score) / sum(weight of the factors that could be checked)
 * rating = 10 x share ^ Reporting.RATING_CURVE (so a photo must be good on everything to score high),
 * then limited by any cap or blocker below, rounded to one decimal.
 */
object Weights {
    /** Seeing your face clearly is the point of a profile photo. */
    const val FACE = 20

    /** Even light shows you as you are; blown-out or murky light hides you. */
    const val LIGHTING = 15

    /** A blurry or low-resolution photo looks careless, however good the moment. */
    const val SHARPNESS = 10

    /** Eye contact and an open, relaxed expression read as approachable (never: how you look). */
    const val EXPRESSION = 15

    /** A portrait-shaped photo with your face well placed survives the profile card's crop. */
    const val FRAMING = 15

    /** A busy background pulls the eye away from you. */
    const val BACKGROUND = 10

    /** Just you with your eyes visible: in a group, matches can't tell which one is you. */
    const val SOLO = 10

    /** No heavy filter, screenshot, watermark or old photo: matches should meet the person they saw. */
    const val AUTHENTICITY = 5

    fun of(id: FactorId): Int = when (id) {
        FactorId.FACE -> FACE
        FactorId.LIGHTING -> LIGHTING
        FactorId.SHARPNESS -> SHARPNESS
        FactorId.EXPRESSION -> EXPRESSION
        FactorId.FRAMING -> FRAMING
        FactorId.BACKGROUND -> BACKGROUND
        FactorId.SOLO -> SOLO
        FactorId.AUTHENTICITY -> AUTHENTICITY
    }

    /** Where the phone and the AI both judge a factor, the phone's share of the blend (the AI gets the rest). */
    const val PHONE_SHARE = 0.5f
}

/** What each AI observation is worth, 0..1. The AI only picks the word; these numbers are ours. */
object AiScores {
    fun face(v: FaceVisibility): Float = when (v) {
        FaceVisibility.CLEAR -> 1f
        FaceVisibility.PARTLY_HIDDEN -> 0.6f
        FaceVisibility.HIDDEN -> 0.2f
        FaceVisibility.NO_FACE -> 0f
    }

    fun lighting(v: Lighting): Float = when (v) {
        Lighting.GOOD -> 1f
        Lighting.OK -> 0.6f
        Lighting.POOR -> 0.2f
    }

    fun background(v: Background): Float = when (v) {
        Background.CLEAN -> 1f
        Background.SOME_CLUTTER -> 0.6f
        Background.BUSY -> 0.25f
    }

    /** Neutral sits only a little below warm: not smiling is fine. Null when the face can't be read. */
    fun expression(v: Expression): Float? = when (v) {
        Expression.WARM -> 1f
        Expression.NEUTRAL -> 0.75f
        Expression.SERIOUS -> 0.55f
        Expression.NOT_VISIBLE -> null
    }

    fun eyeContact(v: EyeContact): Float? = when (v) {
        EyeContact.YES -> 1f
        EyeContact.PARTLY -> 0.7f
        EyeContact.NO -> 0.4f
        EyeContact.NOT_VISIBLE -> null
    }

    /** Head-and-shoulders and half-body show you best; a far-away shot hides who you are. */
    fun shot(v: Shot): Float = when (v) {
        Shot.HEAD_AND_SHOULDERS -> 1f
        Shot.HALF_BODY -> 1f
        Shot.CLOSE_UP -> 0.85f
        Shot.FULL_BODY -> 0.7f
        Shot.FAR_AWAY -> 0.4f
    }
}

/** Limits for the phone's measurements, and what each problem costs (as a share 0..1 of its factor). */
object Thresholds {
    // --- FACE: share of the photo the main face box covers -------------------------------------
    /** Around 1% the face is barely readable on a phone screen (the phone keeps faces down to 0.2%). */
    const val FACE_TINY = 0.01f
    /** Under ~3% a match has to squint to see you. */
    const val FACE_SMALL = 0.03f
    /** From ~5% (a half-body shot) the face reads clearly on a phone screen. */
    const val FACE_GOOD_FROM = 0.05f
    /** Up to ~35% (a close portrait) is still natural. */
    const val FACE_GOOD_TO = 0.35f
    /** Beyond this it's an extreme close-up: cramped, and the lens distorts. */
    const val FACE_TOO_CLOSE = 0.60f
    val FACE_SIZE = Curve(
        0f to 0f,
        FACE_TINY to 0.2f,
        FACE_SMALL to 0.5f,
        FACE_GOOD_FROM to 1f,
        FACE_GOOD_TO to 1f,
        FACE_TOO_CLOSE to 0.7f,
    )
    /** A face box this close to an edge (fraction of the photo) is cut off by the frame. */
    const val FACE_EDGE = 0.01f
    const val FACE_CUT_OFF_PENALTY = 0.3f
    /** Only the AI saw the face (the phone's detector missed it, so it's likely small or turned): an assumed size score. */
    const val FACE_UNMEASURED = 0.6f
    /** A second face under a quarter the size of yours is a bystander, not someone in the photo with you. */
    const val BYSTANDER_SHARE = 0.25f

    // --- LIGHTING: clipping and the AI's call; never face brightness ----------------------------
    /** A few pure-white pixels on a face are catchlights or shine: fine. */
    const val HIGHLIGHTS_OK = 0.02f
    /** A tenth of the face blown to pure white is a visible hot spot. */
    const val HIGHLIGHTS_BAD = 0.10f
    /** Lenient: the face box also holds hair, beards and pupils, which can be near-black in good light. */
    const val SHADOWS_OK = 0.05f
    const val SHADOWS_BAD = 0.20f
    /** The most a blown-out or black face loses of its lighting score, each. */
    const val FACE_CLIP_PENALTY = 0.7f
    /** Face contrast (spread of luma in the face box) counts as flat only when very low... */
    const val CONTRAST_FLAT = 0.04f
    const val CONTRAST_VERY_FLAT = 0.015f
    /** ...and as harsh only when very high. */
    const val CONTRAST_HARSH = 0.30f
    const val CONTRAST_VERY_HARSH = 0.45f
    /**
     * Small on purpose: luma spread is naturally lower on darker skin and higher on lighter skin, so
     * contrast alone can never take lighting below 0.75. Exposure is judged by clipping and the AI.
     */
    const val CONTRAST_PENALTY = 0.25f
    /** Whole photo: a little pure white or black (a window, a dark corner) is normal. */
    const val PHOTO_CLIP_OK = 0.05f
    const val PHOTO_CLIP_BAD = 0.30f
    /** A blown-out sky behind you matters less than light on your face. */
    const val PHOTO_CLIP_PENALTY = 0.25f
    /** The phone's lighting score in words, to compare with the AI's good / ok / poor. */
    const val LIGHT_PHONE_GOOD = 0.8f
    const val LIGHT_PHONE_POOR = 0.5f

    // --- SHARPNESS -------------------------------------------------------------------------------
    /*
     * Face focus uses a contrast-normalised value: sharpness / (contrast x 255)^2.
     * Why: sharpness (variance of the Laplacian) grows with the square of edge contrast, so a darker or
     * softly lit face would read blurrier than it is. Dividing by the face's own contrast squared
     * cancels that: the same edges at half the contrast give the same value.
     * Calibrated on the measurement's 800 px checkerboard (luma 60 vs 190, std ~65, 65^2 ~ 4225):
     * sharp 4661 -> 1.10, box blur 3x3 462 -> 0.11, 5x5 154 -> 0.036, 9x9 39 -> 0.009, 17x17 7 -> 0.002.
     */
    /** About a 9x9 blur on the checkerboard: clearly out of focus. */
    const val FACE_VERY_BLURRY = 0.01f
    /** Between a 5x5 and a 9x9 blur: looks soft on a phone screen. */
    const val FACE_SOFT = 0.03f
    /** Lenient: even a light 3x3 blur (0.11) counts as crisp, since a face has fewer edges than a checkerboard. */
    const val FACE_CRISP = 0.08f
    val FACE_FOCUS = Curve(0f to 0.05f, FACE_VERY_BLURRY to 0.35f, FACE_SOFT to 0.75f, FACE_CRISP to 1f)
    /** Below this face contrast the normalised value is unstable, so the whole photo's sharpness is used instead. */
    const val MIN_CONTRAST_TO_NORMALISE = 0.02f
    /** Whole photo, raw sharpness: a secondary signal with lenient limits (a blurred background behind a sharp face is fine). */
    const val PHOTO_VERY_BLURRY = 25f
    const val PHOTO_SOFT = 80f
    const val PHOTO_CRISP = 250f
    val PHOTO_FOCUS = Curve(0f to 0.05f, PHOTO_VERY_BLURRY to 0.35f, PHOTO_SOFT to 0.75f, PHOTO_CRISP to 1f)
    /** Inside the focus score the face's own focus counts most, the whole photo a little. */
    const val FACE_FOCUS_SHARE = 0.8f
    /** Short side in pixels: 1080 is full quality on any phone screen. */
    const val RES_FULL = 1080
    const val RES_OK = 600
    const val RES_POOR = 300
    val RESOLUTION = Curve(RES_POOR.toFloat() to 0.2f, RES_OK.toFloat() to 0.5f, RES_FULL.toFloat() to 1f)
    /** Focus matters more than pixel count. */
    const val FOCUS_SHARE = 0.75f

    // --- EXPRESSION: eye contact and approachability, never attractiveness ----------------------
    /** Head turned up to ~12 degrees still reads as facing the camera. */
    const val YAW_GOOD = 12f
    /** From ~35 degrees it's close to a profile view: hard to connect with. */
    const val YAW_POOR = 35f
    const val YAW_POOR_SCORE = 0.3f
    /** Average eye-open probability below this means the eyes look closed. */
    const val EYES_CLOSED = 0.2f
    const val EYES_CLOSED_SCORE = 0.3f
    /** A smile this wide narrows the eyes naturally: then low eye-open isn't "closed". */
    const val SMILE_WIDE = 0.7f
    /** A neutral face keeps 85% of the smile part, a full smile 100%: not smiling costs very little. */
    const val NO_SMILE_SCORE = 0.85f
    /** How the phone's part is split: head angle, open eyes, smile. */
    const val YAW_SHARE = 0.5f
    const val EYES_SHARE = 0.3f
    const val SMILE_SHARE = 0.2f
    /** A face is there but its expression can't be read (covered, turned away). */
    const val EXPRESSION_UNREADABLE = 0.3f

    // --- FRAMING ---------------------------------------------------------------------------------
    /** Width / height -> score. Profile cards are portrait (about 4:5 to 2:3); landscape gets cropped hard. */
    val ASPECT = Curve(
        0.45f to 0.75f,   // very tall, e.g. a phone screenshot
        0.5625f to 0.9f,  // 9:16
        0.66f to 1f,      // 2:3
        0.82f to 1f,      // just past 4:5
        1.0f to 0.85f,    // square
        1.34f to 0.65f,   // 4:3 landscape
        1.78f to 0.55f,   // 16:9 landscape
    )
    const val ASPECT_BEST_TO = 0.82f
    /** Face centre lower than halfway down leaves a lot of empty space above. */
    const val FACE_LOW_FROM = 0.5f
    const val FACE_LOW_WORST = 0.75f
    const val FACE_LOW_PENALTY = 0.3f
    /** Face centre this far from the middle (fraction of the width) gets cut by the card's crop. */
    const val OFF_CENTRE_FROM = 0.2f
    const val OFF_CENTRE_WORST = 0.4f
    const val OFF_CENTRE_PENALTY = 0.2f
    /** The face box starting this close to the top means the top of the head is cut off. */
    const val HEADROOM_MIN = 0.03f
    const val HEADROOM_PENALTY = 0.15f
    /** A slight head tilt is natural; a strongly tilted shot looks accidental. */
    const val ROLL_OK = 15f
    const val ROLL_WORST = 35f
    const val ROLL_PENALTY = 0.15f

    // --- SOLO ------------------------------------------------------------------------------------
    const val TWO_PEOPLE = 0.4f
    const val THREE_PLUS_PEOPLE = 0.15f
    const val SUNGLASSES_PENALTY = 0.5f
    const val COVERED_PENALTY = 0.5f

    // --- AUTHENTICITY ----------------------------------------------------------------------------
    const val FILTER_PENALTY = 0.5f
    const val SCREENSHOT_PENALTY = 0.6f
    const val TEXT_PENALTY = 0.4f
    const val DATED_PENALTY = 0.4f
}

/** The most the rating can be when something rules the photo down, whatever the other factors say. */
object Caps {
    /** Matches can't tell which one is you. */
    const val GROUP = 5.0f
    /** Your eyes are what people look at first. */
    const val SUNGLASSES = 6.5f
    const val FACE_COVERED = 6.0f
    const val FACE_HIDDEN = 4.0f
    /** Face under Thresholds.FACE_SMALL of the photo: too small to see who you are. */
    const val SMALL_FACE = 6.0f
    /** Face focus under Thresholds.FACE_VERY_BLURRY. */
    const val VERY_BLURRY = 4.5f
    /** Without this, terrible light could cost at most 1.5 points in the weighted average. */
    const val POOR_LIGHT = 5.5f
    /** Lighting factor score below which POOR_LIGHT applies. */
    const val POOR_LIGHT_BELOW = 0.35f
    const val SCREENSHOT = 5.0f
    /** Blockers: a safety flag, the AI refusing the photo, or no face at all. */
    const val BLOCKED = 2.0f
    /** A profile must show the real you. */
    const val AI_GENERATED = 3.0f
}

/** Verdict cut-offs and how the explanation and tips are chosen. */
object Reporting {
    /**
     * The rating curve: rating = 10 x (share of points earned) ^ RATING_CURVE.
     * A plain average spreads each problem thin, so a busy, badly lit, landscape photo still scored
     * 7.4. With the curve a photo has to be good on everything to score high: 95% of the points
     * gives 9.2, 86% gives 7.9, 75% gives 6.3, 60% gives 4.4. 1.0 switches the curve off.
     */
    const val RATING_CURVE = 1.6f
    const val USE_IT_FROM = 7.0f
    const val COULD_BE_BETTER_FROM = 5.0f
    /** A factor scoring this well is listed as a strength... */
    const val STRENGTH_FROM = 0.8f
    /** ...and this badly as a weakness. */
    const val WEAKNESS_UP_TO = 0.5f
    /** Strengths and weaknesses shown, each. */
    const val MAX_POINTS = 4
    /** Factors below this get a tip... */
    const val TIP_BELOW = 0.85f
    /** ...priced by raising the factor to this score and lifting the caps it causes. */
    const val TIP_TARGET = 0.9f
    /** Tips worth less than this are left out. */
    const val TIP_MIN_GAIN = 0.2f
    const val MAX_TIPS = 4
    /** Comparing photos: factor differences smaller than this many rating points aren't worth naming. */
    const val COMPARE_MIN_GAP = 0.2f
}
