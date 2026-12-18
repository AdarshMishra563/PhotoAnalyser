package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.Check
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.Expression
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.FaceSignals
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.FactorResult
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.Recent
import com.datepe.photoanalyzer.model.Shot
import com.datepe.photoanalyzer.model.Source
import com.datepe.photoanalyzer.scoring.Thresholds as T
import kotlin.math.abs
import kotlin.math.min

/*
 * The eight factors, one small function each. Each returns a score 0..1, one plain sentence on why,
 * and (when something is wrong) the main problem in a few words plus the fix for it.
 *
 * The AI never scores. It reports what it saw as fixed choices; these functions decide what that is
 * worth (AiScores), and where the phone can measure the same thing, the measurement checks it.
 */

/** A factor's result plus what the advice needs. */
internal data class Scored(
    val result: FactorResult,
    /** The main problem in a few words, e.g. "sunglasses hide your eyes"; null when nothing is wrong. */
    val problem: String? = null,
    val fix: Fix? = null,
    /** A phone-vs-AI reconciliation made while scoring this factor. */
    val check: Check? = null,
) {
    val id: FactorId get() = result.id
}

/** One thing wrong: what it costs (share of the factor), how to say it, a short phrase for the headline, the fix. */
internal class Issue(val cost: Float, val text: String, val problem: String, val fix: Fix)

/** How in focus the photo is, judged on the face where possible. */
internal class Focus(val score: Float, val veryBlurry: Boolean, val words: String, val onFace: Boolean)

internal fun labelOf(id: FactorId): String = when (id) {
    FactorId.FACE -> "Face"
    FactorId.LIGHTING -> "Lighting"
    FactorId.SHARPNESS -> "Sharpness"
    FactorId.EXPRESSION -> "Expression"
    FactorId.FRAMING -> "Framing"
    FactorId.BACKGROUND -> "Background"
    FactorId.SOLO -> "Just you"
    FactorId.AUTHENTICITY -> "Authenticity"
}

/**
 * Face sharpness relative to the face's own contrast: sharpness / (contrast x 255)^2.
 * Sharpness (variance of the Laplacian) grows with the square of edge contrast, so the same in-focus
 * face measures 4x lower at half the contrast (darker skin in dim light, or soft light). Dividing by
 * contrast squared cancels that: same edges, same value, whatever the skin tone.
 */
internal fun normalisedSharpness(sharpness: Float, contrast: Float): Float {
    val c = contrast * 255f
    return sharpness / (c * c)
}

internal object Factors {

    fun all(e: Evidence): List<Scored> = listOf(
        face(e), lighting(e), sharpness(e), expression(e), framing(e), background(e), solo(e), authenticity(e),
    )

    // ---------------------------------------------------------------------------------------------
    // FACE: is the face clearly visible and big enough
    // ---------------------------------------------------------------------------------------------

    fun face(e: Evidence): Scored {
        val ai = e.ai
        val f = e.face
        if (f == null) {
            if (!e.aiSawFace) {
                return scored(
                    FactorId.FACE, 0f, if (ai == null) Source.PHONE else Source.PHONE_AND_AI,
                    "No face was found in this photo.",
                    listOf(Issue(1f, "", "no face is visible", Fixes.SHOW_FACE)),
                )
            }
            // The phone's detector missed the face (small or turned); the AI saw one, so it fills the gap.
            val v = ai!!.faceVisibility
            val fix = if (v == FaceVisibility.CLEAR) Fixes.GET_CLOSER else Fixes.SHOW_FACE
            return scored(
                FactorId.FACE, T.FACE_UNMEASURED * AiScores.face(v), Source.AI,
                "The phone couldn't measure your face (it's likely small or turned away); the AI saw it ${visibilityWords(v)}.",
                listOf(Issue(1f, "", "your face is hard to make out", fix)),
            )
        }

        val area = f.box.area
        val size = T.FACE_SIZE.at(area)
        val issues = mutableListOf<Issue>()
        if (area < T.FACE_GOOD_FROM) issues += Issue(1f - size, "that's small on a phone screen", "your face is small in the frame", Fixes.GET_CLOSER)
        if (area > T.FACE_GOOD_TO) issues += Issue(1f - size, "it's a very tight close-up", "it's a very tight close-up", Fixes.STEP_BACK)
        val b = f.box
        val cutOff = b.left < T.FACE_EDGE || b.top < T.FACE_EDGE || b.right > 1f - T.FACE_EDGE || b.bottom > 1f - T.FACE_EDGE
        if (cutOff) issues += Issue(T.FACE_CUT_OFF_PENALTY, "part of it is cut off by the edge of the photo", "your face is cut off by the edge", Fixes.WHOLE_FACE)
        val phone = (size - if (cutOff) T.FACE_CUT_OFF_PENALTY else 0f).coerceAtLeast(0f)

        // The AI's visibility multiplies in. If it said "no face", the phone measured one, so the phone wins.
        val v = ai?.faceVisibility?.takeIf { it != FaceVisibility.NO_FACE }
        val aiMultiplier = v?.let(AiScores::face) ?: 1f
        when (v) {
            FaceVisibility.PARTLY_HIDDEN -> issues += Issue(phone * (1f - aiMultiplier), "something hides part of it", "part of your face is hidden", Fixes.CLEAR_FACE)
            FaceVisibility.HIDDEN -> issues += Issue(phone * (1f - aiMultiplier), "it's mostly hidden or turned away", "your face is mostly hidden", Fixes.SHOW_FACE)
            else -> Unit
        }

        val lead = "Your face fills about ${pct(area)} of the photo"
        val finding = if (issues.isEmpty()) {
            "$lead, fully in frame${if (v == FaceVisibility.CLEAR) " and clearly visible" else ""}."
        } else {
            "$lead, but ${andList(issues.map { it.text })}."
        }
        return scored(FactorId.FACE, phone * aiMultiplier, if (v == null) Source.PHONE else Source.PHONE_AND_AI, finding, issues)
    }

    // ---------------------------------------------------------------------------------------------
    // LIGHTING: clipping and contrast on the face, plus the AI's call
    // ---------------------------------------------------------------------------------------------

    /*
     * Fairness: light is never judged by how bright a face is. The measurements don't even contain a
     * face brightness, because it would mix up skin tone with lighting. Exposure is judged by pixels
     * clipped to pure white or pure black (with lenient limits) and by the AI's call. Face contrast
     * only nudges, at extreme values: alone it can never take lighting below 0.75.
     */
    fun lighting(e: Evidence): Scored {
        val f = e.face
        val m = e.m
        val ai = e.ai
        val issues = mutableListOf<Issue>()
        if (f != null) {
            val blown = ramp(f.clippedHighlights, T.HIGHLIGHTS_OK, T.HIGHLIGHTS_BAD, T.FACE_CLIP_PENALTY)
            if (blown > 0f) issues += Issue(blown, "${pct(f.clippedHighlights)} of your face is blown out to pure white", "harsh light blows out part of your face", Fixes.OUT_OF_SUN)
            val crushed = ramp(f.clippedShadows, T.SHADOWS_OK, T.SHADOWS_BAD, T.FACE_CLIP_PENALTY)
            if (crushed > 0f) issues += Issue(crushed, "${pct(f.clippedShadows)} of your face is lost in black shadow", "part of your face is lost in shadow", Fixes.LIGHT_IN_FRONT)
            val flat = ramp(f.contrast, T.CONTRAST_FLAT, T.CONTRAST_VERY_FLAT, T.CONTRAST_PENALTY)
            if (flat > 0f) issues += Issue(flat, "the light on your face is very flat", "the light is flat", Fixes.FACE_WINDOW)
            val harsh = ramp(f.contrast, T.CONTRAST_HARSH, T.CONTRAST_VERY_HARSH, T.CONTRAST_PENALTY)
            if (harsh > 0f) issues += Issue(harsh, "the light on your face is harsh, with hard shadows", "the light is harsh", Fixes.SOFTEN_LIGHT)
        }
        val bright = ramp(m.clippedHighlights, T.PHOTO_CLIP_OK, T.PHOTO_CLIP_BAD, T.PHOTO_CLIP_PENALTY)
        if (bright > 0f) issues += Issue(bright, "${pct(m.clippedHighlights)} of the photo is blown-out white, often a bright sky or window", "a bright, blown-out background", Fixes.LIGHT_IN_FRONT)
        val dark = ramp(m.clippedShadows, T.PHOTO_CLIP_OK, T.PHOTO_CLIP_BAD, T.PHOTO_CLIP_PENALTY)
        if (dark > 0f) issues += Issue(dark, "${pct(m.clippedShadows)} of the photo is pure black", "large parts of the photo are pure black", Fixes.MORE_LIGHT)

        val phone = (1f - issues.map { it.cost }.sum()).coerceIn(0f, 1f)
        val measured = issues.maxByOrNull { it.cost }
        val where = if (f != null) "on your face" else "in the photo"
        val phoneFinding = measured?.let { sentence(it.text) } ?: "Even light $where: nothing blown out or lost in shadow."
        if (ai == null) return scored(FactorId.LIGHTING, phone, Source.PHONE, phoneFinding, issues)

        val title = "Lighting"
        val aiWord = ai.lighting.name.lowercase()
        val note = ai.lightingNote.trim()

        // A measured defect beats the AI's impression: the phone decides alone.
        if (ai.lighting == Lighting.GOOD && phone < T.LIGHT_PHONE_POOR && measured != null) {
            val check = Check(title, "The AI called the light good, but the phone measured that ${measured.text}, so the measurement decides.", CheckOutcome.PHONE_OVERRODE_AI)
            return scored(FactorId.LIGHTING, phone, Source.PHONE, phoneFinding, issues, check)
        }

        val aiScore = AiScores.lighting(ai.lighting)
        if (aiScore < 1f && measured == null) {
            // The phone found nothing, but the AI saw a problem pixel counts can't (direction, colour cast, dimness).
            val problem = if (ai.lighting == Lighting.POOR) "the light on your face is poor" else "the light on your face is uneven"
            issues += Issue((1f - Weights.PHONE_SHARE) * (1f - aiScore), note, problem, lightingFixFromNote(note))
        }
        val phoneWord = when {
            phone >= T.LIGHT_PHONE_GOOD -> "good"
            phone >= T.LIGHT_PHONE_POOR -> "ok"
            else -> "poor"
        }
        val check = when {
            ai.lighting == Lighting.POOR && phone >= T.LIGHT_PHONE_GOOD -> Check(
                title,
                "The phone found no blown-out or black patches, but the AI saw poor light${if (note.isNotEmpty()) " (${clause(note)})" else ""}. Pixel counts can't see that, so both count.",
                CheckOutcome.AI_FILLED_GAP,
            )
            phoneWord == aiWord -> Check(title, "The phone's measurement and the AI both found the light $aiWord.", CheckOutcome.AGREED)
            else -> Check(title, "The phone measured $phoneWord light and the AI saw $aiWord light: close enough, so each counts for half.", CheckOutcome.AGREED)
        }
        val finding = when {
            measured != null -> phoneFinding
            note.isNotEmpty() -> sentence(note)
            ai.lighting == Lighting.GOOD -> phoneFinding
            else -> "The AI rated the light on your face $aiWord."
        }
        return scored(FactorId.LIGHTING, blend(phone, aiScore), Source.PHONE_AND_AI, finding, issues, check)
    }

    /** Picks the lighting fix from the AI's note when the phone measured nothing wrong. */
    private fun lightingFixFromNote(note: String): Fix {
        val n = note.lowercase()
        return when {
            listOf("backlit", "behind", "silhouette").any { it in n } -> Fixes.LIGHT_IN_FRONT
            listOf("direct sun", "harsh", "glare", "overexposed", "blown").any { it in n } -> Fixes.OUT_OF_SUN
            listOf("dim", "dark", "underexposed", "grain", "noise").any { it in n } -> Fixes.MORE_LIGHT
            else -> Fixes.FACE_WINDOW
        }
    }

    // ---------------------------------------------------------------------------------------------
    // SHARPNESS: phone only
    // ---------------------------------------------------------------------------------------------

    /**
     * Focus on the face, normalised by the face's own contrast (see [normalisedSharpness]), with the
     * whole photo's raw sharpness as a small secondary signal. Falls back to the whole photo when
     * there is no face or the face is too flat to normalise.
     */
    fun focus(e: Evidence): Focus {
        val photo = T.PHOTO_FOCUS.at(e.m.sharpness)
        val f: FaceSignals? = e.face?.takeIf { it.contrast >= T.MIN_CONTRAST_TO_NORMALISE }
        if (f != null) {
            val n = normalisedSharpness(f.sharpness, f.contrast)
            val score = T.FACE_FOCUS_SHARE * T.FACE_FOCUS.at(n) + (1f - T.FACE_FOCUS_SHARE) * photo
            return Focus(score, n < T.FACE_VERY_BLURRY, focusWords(n, T.FACE_VERY_BLURRY, T.FACE_SOFT, T.FACE_CRISP), onFace = true)
        }
        val s = e.m.sharpness
        return Focus(photo, s < T.PHOTO_VERY_BLURRY, focusWords(s, T.PHOTO_VERY_BLURRY, T.PHOTO_SOFT, T.PHOTO_CRISP), onFace = false)
    }

    private fun focusWords(x: Float, veryBlurry: Float, soft: Float, crisp: Float): String = when {
        x < veryBlurry -> "very blurry"
        x < soft -> "a little soft"
        x < crisp -> "in focus"
        else -> "crisp"
    }

    fun sharpness(e: Evidence): Scored {
        val focus = focus(e)
        val shortSide = min(e.m.width, e.m.height)
        val res = T.RESOLUTION.at(shortSide.toFloat())
        val score = T.FOCUS_SHARE * focus.score + (1f - T.FOCUS_SHARE) * res
        val what = if (focus.onFace) "Your face" else "The photo"
        val resText = if (shortSide >= T.RES_FULL) "full resolution ($shortSide px on the short side)" else "only $shortSide px on its short side"
        val finding = "$what is ${focus.words}, and the photo is $resText."

        val focusLoss = T.FOCUS_SHARE * (1f - focus.score)
        val resLoss = (1f - T.FOCUS_SHARE) * (1f - res)
        val issues = buildList {
            if (focusLoss > 0f) add(Issue(focusLoss, "", if (focus.veryBlurry) "the photo is blurry" else "the focus is soft", Fixes.HOLD_STILL))
            if (resLoss > 0f) add(Issue(resLoss, "", "the photo is low resolution", Fixes.ORIGINAL_FILE))
        }
        return scored(FactorId.SHARPNESS, score, Source.PHONE, finding, issues)
    }

    // ---------------------------------------------------------------------------------------------
    // EXPRESSION: eye contact and approachability, never attractiveness
    // ---------------------------------------------------------------------------------------------

    fun expression(e: Evidence): Scored {
        val f = e.face
        val ai = e.ai
        if (e.noFace) {
            return scored(
                FactorId.EXPRESSION, 0f, if (ai == null) Source.PHONE else Source.PHONE_AND_AI,
                "No face, so there's no expression to read.",
                listOf(Issue(1f, "", "no face is visible", Fixes.SHOW_FACE)),
            )
        }

        // Phone: head angle and open eyes, plus a smile as a mild plus (not smiling costs very little).
        val yaw = f?.let { abs(it.yaw) }
        val yawScore = yaw?.let { 1f - ramp(it, T.YAW_GOOD, T.YAW_POOR, 1f - T.YAW_POOR_SCORE) }
        val eyesOpen = f?.let { listOfNotNull(it.leftEyeOpen, it.rightEyeOpen) }?.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        // A wide, genuine smile narrows the eyes and sunglasses hide them: neither counts as "eyes closed".
        val eyesClosed = f != null && ai?.sunglasses != true && eyesOpen != null &&
            eyesOpen < T.EYES_CLOSED && (f.smiling ?: 0f) < T.SMILE_WIDE
        val phone = if (f == null || yawScore == null) null else {
            T.YAW_SHARE * yawScore +
                T.EYES_SHARE * (if (eyesClosed) T.EYES_CLOSED_SCORE else 1f) +
                T.SMILE_SHARE * (T.NO_SMILE_SCORE + (1f - T.NO_SMILE_SCORE) * (f.smiling ?: 0.5f))
        }

        // AI: expression and eye contact. Where the phone measured the head, it checks the eye contact.
        var contact = ai?.eyeContact
        var check: Check? = null
        if (ai != null) {
            val title = "Eye contact"
            val c = ai.eyeContact
            if (f == null || yaw == null) {
                if (c != EyeContact.NOT_VISIBLE) {
                    check = Check(title, "The phone couldn't measure your head angle, so the AI's view stands: you're ${eyeWords(c)}.", CheckOutcome.AI_FILLED_GAP)
                }
            } else if (c == EyeContact.YES && eyesClosed) {
                contact = EyeContact.NO
                check = Check(title, "The AI saw eye contact, but the phone measured your eyes as closed, so it counts as none.", CheckOutcome.PHONE_OVERRODE_AI)
            } else if (c == EyeContact.YES && yaw >= T.YAW_POOR) {
                contact = EyeContact.PARTLY
                check = Check(title, "The AI saw eye contact, but the phone measured your head turned ${deg(f.yaw)}° away, so it counts as partial.", CheckOutcome.PHONE_OVERRODE_AI)
            } else if (c == EyeContact.NO && yaw <= T.YAW_GOOD) {
                check = Check(
                    title,
                    "Your head faces the camera (${deg(f.yaw)}°), but the AI saw your eyes looking away. Only the AI can see where your eyes point, so its view stands.",
                    CheckOutcome.AI_FILLED_GAP,
                )
            } else if (c != EyeContact.NOT_VISIBLE) {
                check = Check(title, "The phone measured your head turned ${deg(f.yaw)}° and the AI saw you ${eyeWords(c)}: these agree.", CheckOutcome.AGREED)
            }
        }
        val exprScore = ai?.let { AiScores.expression(it.expression) }
        val contactScore = contact?.let(AiScores::eyeContact)
        val aiPart = listOfNotNull(exprScore, contactScore).takeIf { it.isNotEmpty() }?.average()?.toFloat()

        val phoneShare = when {
            phone == null -> 0f
            aiPart == null -> 1f
            else -> Weights.PHONE_SHARE
        }
        val aiShare = if (aiPart == null) 0f else 1f - phoneShare
        val aiEach = if (exprScore != null && contactScore != null) 0.5f else 1f
        val readable = phone != null || aiPart != null
        val score = if (readable) phoneShare * (phone ?: 0f) + aiShare * (aiPart ?: 0f) else T.EXPRESSION_UNREADABLE

        val issues = buildList {
            if (yawScore != null && yawScore < 1f) {
                add(Issue(phoneShare * T.YAW_SHARE * (1f - yawScore), "your head is turned about ${deg(f!!.yaw)}° from the camera", "your head is turned away from the camera", Fixes.LOOK_AT_LENS))
            }
            if (eyesClosed) add(Issue(phoneShare * T.EYES_SHARE * (1f - T.EYES_CLOSED_SCORE), "your eyes look closed", "your eyes look closed", Fixes.EYES_OPEN))
            if (contactScore != null && contactScore < 1f && !eyesClosed) {
                add(Issue(aiShare * aiEach * (1f - contactScore), "you're ${eyeWords(contact!!)}", "you're not looking at the camera", Fixes.LOOK_AT_LENS))
            }
            if (ai?.expression == Expression.SERIOUS && exprScore != null) {
                add(Issue(aiShare * aiEach * (1f - exprScore), "your expression reads as serious", "the expression reads as serious", Fixes.RELAXED))
            }
            if (!readable) add(Issue(1f - T.EXPRESSION_UNREADABLE, "", "your expression can't be seen", Fixes.SHOW_FACE))
        }

        val finding = when {
            !readable -> "Your expression can't be read in this photo."
            issues.isNotEmpty() -> sentence(andList(issues.sortedByDescending { it.cost }.take(2).map { it.text }))
            else -> goodExpression(f, ai?.expression, contact, eyesOpen)
        }
        val source = when {
            phone != null && aiPart != null -> Source.PHONE_AND_AI
            phone != null -> Source.PHONE
            else -> Source.AI
        }
        return scored(FactorId.EXPRESSION, score, source, finding, issues, check)
    }

    private fun goodExpression(f: FaceSignals?, expression: Expression?, contact: EyeContact?, eyesOpen: Float?): String {
        val with = listOfNotNull(
            if (contact == EyeContact.YES) "direct eye contact" else null,
            when (expression) {
                Expression.WARM -> "a warm expression"
                Expression.NEUTRAL -> "a relaxed, neutral expression"
                else -> if ((f?.smiling ?: 0f) >= 0.6f) "a smile" else null
            },
        )
        if (f == null) return if (with.isEmpty()) "The AI could read your expression." else sentence("${andList(with)}, as the AI saw it")
        return when {
            with.isNotEmpty() -> "You're facing the camera with ${andList(with)}."
            eyesOpen != null -> "You're facing the camera with your eyes open."
            else -> "You're facing the camera."
        }
    }

    // ---------------------------------------------------------------------------------------------
    // FRAMING: shape of the photo and where the face sits, plus the AI's shot type
    // ---------------------------------------------------------------------------------------------

    fun framing(e: Evidence): Scored {
        val m = e.m
        val f = e.face
        val ai = e.ai
        val issues = mutableListOf<Issue>()
        val ratio = ratioName(m.width, m.height)
        val aspectScore = T.ASPECT.at(m.aspect)
        if (aspectScore < 1f) {
            issues += when {
                m.aspect > 1.05f -> Issue(1f - aspectScore, "the photo is landscape ($ratio), and profile cards are portrait, so the sides get cut off", "it's a landscape photo", Fixes.PORTRAIT)
                m.aspect > T.ASPECT_BEST_TO -> Issue(1f - aspectScore, "the photo is square-ish ($ratio), a little wide for a portrait card", "the photo is too wide for a profile card", Fixes.PORTRAIT)
                else -> Issue(1f - aspectScore, "the photo is very tall ($ratio), so the top and bottom get cut off", "the photo is too tall for a profile card", Fixes.PORTRAIT)
            }
        }
        if (f != null) {
            val b = f.box
            val low = ramp(b.centerY, T.FACE_LOW_FROM, T.FACE_LOW_WORST, T.FACE_LOW_PENALTY)
            if (low > 0f) issues += Issue(low, "your face sits low in the frame, with a lot of empty space above", "your face sits low in the frame", Fixes.FACE_HIGHER)
            val off = ramp(abs(b.centerX - 0.5f), T.OFF_CENTRE_FROM, T.OFF_CENTRE_WORST, T.OFF_CENTRE_PENALTY)
            if (off > 0f) issues += Issue(off, "you're pushed toward the ${if (b.centerX < 0.5f) "left" else "right"} edge", "you're off to one side", Fixes.CENTRE)
            if (b.top < T.HEADROOM_MIN) issues += Issue(T.HEADROOM_PENALTY, "the top of your head is cut off", "the top of your head is cut off", Fixes.HEADROOM)
            val tilt = ramp(abs(f.roll), T.ROLL_OK, T.ROLL_WORST, T.ROLL_PENALTY)
            if (tilt > 0f) issues += Issue(tilt, "the shot is tilted about ${deg(f.roll)}°", "the shot is tilted", Fixes.LEVEL)
        }
        val phone = (1f - issues.map { it.cost }.sum()).coerceIn(0f, 1f)

        // The AI's shot type multiplies in: the phone can't tell a half-body shot from a far-away one.
        val shot = ai?.shot
        val shotScore = shot?.let(AiScores::shot) ?: 1f
        when (shot) {
            Shot.FAR_AWAY -> issues += Issue(phone * (1f - shotScore), "you're far from the camera", "you're far from the camera", Fixes.GET_CLOSER)
            Shot.FULL_BODY -> issues += Issue(phone * (1f - shotScore), "it's a full-body shot, where your face is small", "it's a full-body shot", Fixes.HEAD_AND_SHOULDERS)
            Shot.CLOSE_UP -> issues += Issue(phone * (1f - shotScore), "it's a tight close-up with little of you beyond your face", "it's a tight close-up", Fixes.STEP_BACK)
            else -> Unit
        }

        val finding = if (issues.isNotEmpty()) {
            sentence(andList(issues.sortedByDescending { it.cost }.take(2).map { it.text }))
        } else {
            val what = shot?.let { "${capFirst(shotWords(it))} in a $ratio portrait frame" } ?: "A $ratio portrait frame"
            val face = if (f != null) ", with your face well placed" else ""
            val note = ai?.poseNote?.trim().orEmpty()
            "$what$face." + if (note.isNotEmpty()) " ${sentence(note)}" else ""
        }
        return scored(FactorId.FRAMING, phone * shotScore, if (ai == null) Source.PHONE else Source.PHONE_AND_AI, finding, issues)
    }

    private fun shotWords(shot: Shot): String = when (shot) {
        Shot.CLOSE_UP -> "a close-up"
        Shot.HEAD_AND_SHOULDERS -> "a head-and-shoulders shot"
        Shot.HALF_BODY -> "a half-body shot"
        Shot.FULL_BODY -> "a full-body shot"
        Shot.FAR_AWAY -> "a far-away shot"
    }

    /** "3:4", "16:9" and so on when close to a common shape, otherwise "1000x1300". */
    internal fun ratioName(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "unknown"
        val aspect = width.toFloat() / height
        val common = listOf(
            "1:1" to 1f, "4:5" to 0.8f, "3:4" to 0.75f, "2:3" to 2f / 3f, "9:16" to 9f / 16f, "9:19.5" to 9f / 19.5f,
            "5:4" to 1.25f, "4:3" to 4f / 3f, "3:2" to 1.5f, "16:9" to 16f / 9f,
        )
        val near = common.minByOrNull { abs(it.second - aspect) }!!
        return if (abs(near.second - aspect) / near.second < 0.02f) near.first else "${width}x$height"
    }

    // ---------------------------------------------------------------------------------------------
    // BACKGROUND: AI only
    // ---------------------------------------------------------------------------------------------

    fun background(e: Evidence): Scored {
        val ai = e.ai ?: return notChecked(FactorId.BACKGROUND, e)
        val note = ai.backgroundNote.trim()
        val score = AiScores.background(ai.background)
        val (lead, plain, issue) = when (ai.background) {
            Background.CLEAN -> Triple("Clean background", "A clean background that keeps the focus on you", null)
            Background.SOME_CLUTTER -> Triple(
                "Some clutter behind you", "Some clutter behind you draws the eye",
                Issue(1f - score, "", "there's some clutter in the background", Fixes.PLAIN_BACKGROUND),
            )
            Background.BUSY -> Triple(
                "Busy background", "A busy background competes with you for attention",
                Issue(1f - score, "", "the busy background pulls focus", Fixes.PLAIN_BACKGROUND),
            )
        }
        val finding = if (note.isEmpty()) "$plain." else "$lead: ${clause(note)}."
        return scored(FactorId.BACKGROUND, score, Source.AI, finding, listOfNotNull(issue))
    }

    // ---------------------------------------------------------------------------------------------
    // SOLO: one clearly visible person, eyes not hidden
    // ---------------------------------------------------------------------------------------------

    /** Capped and marked down because matches can't see who you are, not as a judgement of anyone. */
    fun solo(e: Evidence): Scored {
        val ai = e.ai
        val p = e.people
        val base = when {
            p <= 0 -> 0f
            p == 1 -> 1f
            p == 2 -> T.TWO_PEOPLE
            else -> T.THREE_PLUS_PEOPLE
        }
        val sunglasses = ai?.sunglasses == true
        val covered = ai?.faceCovered == true
        val score = (base - (if (sunglasses) T.SUNGLASSES_PENALTY else 0f) - (if (covered) T.COVERED_PENALTY else 0f)).coerceAtLeast(0f)
        val issues = buildList {
            if (p >= 2) add(Issue(1f - base, "there are $p people in the photo, so matches can't tell which one is you", "it's a group photo", Fixes.RETAKE_SOLO))
            if (sunglasses) add(Issue(T.SUNGLASSES_PENALTY, "sunglasses hide your eyes", "sunglasses hide your eyes", Fixes.NO_SUNGLASSES))
            if (covered) add(Issue(T.COVERED_PENALTY, "something covers part of your face", "something covers your face", Fixes.UNCOVER_FACE))
        }
        val finding = when {
            p <= 0 -> "Nobody is clearly visible in the photo."
            issues.isNotEmpty() -> sentence(andList(issues.map { it.text }))
            ai != null -> "Just you in the photo, with your eyes visible."
            else -> "Just you: the phone found one face."
        }
        val source = if (ai == null) Source.PHONE else Source.PHONE_AND_AI
        val noOne = if (p <= 0) listOf(Issue(1f, "", "no one is clearly visible", Fixes.SHOW_FACE)) else emptyList()
        return scored(FactorId.SOLO, score, source, finding, issues + noOne)
    }

    // ---------------------------------------------------------------------------------------------
    // AUTHENTICITY: AI only
    // ---------------------------------------------------------------------------------------------

    fun authenticity(e: Evidence): Scored {
        val ai = e.ai ?: return notChecked(FactorId.AUTHENTICITY, e)
        if (ai.looksAiGenerated) {
            return scored(
                FactorId.AUTHENTICITY, 0f, Source.AI, "It looks AI-generated; a profile photo has to be really you.",
                listOf(Issue(1f, "", "it looks AI-generated", Fixes.REAL_PHOTO)),
            )
        }
        val issues = buildList {
            if (ai.heavyFilter) add(Issue(T.FILTER_PENALTY, "a heavy filter or retouching changes how you look", "a heavy filter changes how you look", Fixes.UNEDITED))
            if (ai.screenshotOrReshot) add(Issue(T.SCREENSHOT_PENALTY, "it looks like a screenshot or a photo of a screen", "it looks like a screenshot", Fixes.NOT_A_SCREENSHOT))
            if (ai.textOrWatermark) add(Issue(T.TEXT_PENALTY, "there's text or a watermark on it", "there's text or a watermark on it", Fixes.NO_TEXT))
            if (ai.looksRecent == Recent.DATED) add(Issue(T.DATED_PENALTY, "it looks like an older photo", "it looks like an older photo", Fixes.RECENT_PHOTO))
        }
        val score = (1f - issues.map { it.cost }.sum()).coerceAtLeast(0f)
        val finding = if (issues.isEmpty()) "Looks natural and current: no heavy filter, text or screenshot." else sentence(andList(issues.map { it.text }))
        return scored(FactorId.AUTHENTICITY, score, Source.AI, finding, issues)
    }

    // ---------------------------------------------------------------------------------------------

    private fun notChecked(id: FactorId, e: Evidence) = Scored(
        FactorResult(
            id = id, label = labelOf(id), weight = Weights.of(id), score = 0f, source = Source.AI,
            finding = "Not checked: ${e.aiMissing}, so the other factors count for more.", notChecked = true,
        ),
    )

    /**
     * Builds the result. The main problem is the costliest issue; if a second issue needs a different
     * fix, the tip mentions it too ("... Also: take off the sunglasses."), because a tip lifts every
     * cap its factor causes.
     */
    private fun scored(
        id: FactorId,
        score: Float,
        source: Source,
        finding: String,
        issues: List<Issue> = emptyList(),
        check: Check? = null,
    ): Scored {
        val ranked = issues.sortedByDescending { it.cost }
        val main = ranked.firstOrNull()
        val also = ranked.drop(1).firstOrNull { it.fix != main?.fix && it.cost >= 0.15f }
        val fix = main?.fix?.let { if (also == null) it else it.copy(detail = "${it.detail} Also: ${lowerFirst(also.fix.title)}.") }
        val result = FactorResult(id, labelOf(id), Weights.of(id), score.coerceIn(0f, 1f), source, finding)
        return Scored(result, main?.problem, fix, check)
    }
}

internal fun eyeWords(c: EyeContact): String = when (c) {
    EyeContact.YES -> "looking at the camera"
    EyeContact.PARTLY -> "partly looking at the camera"
    EyeContact.NO -> "looking away from the camera"
    EyeContact.NOT_VISIBLE -> "not showing your eyes"
}
