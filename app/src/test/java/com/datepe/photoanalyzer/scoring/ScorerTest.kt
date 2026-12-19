package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.Expression
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.SafetyFlag
import com.datepe.photoanalyzer.model.Shot
import com.datepe.photoanalyzer.model.Source
import com.datepe.photoanalyzer.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScorerTest {

    private fun PhotoReport.check(title: String) = checks.firstOrNull { it.title == title }

    // --- the basics --------------------------------------------------------------------------------

    @Test
    fun weightsAddUpTo100() {
        assertEquals(100, FactorId.entries.sumOf { Weights.of(it) })
    }

    @Test
    fun strongPhotoIsUseIt() {
        val r = Scorer.score(photo(), seen())
        assertTrue("rating ${r.rating}", r.rating >= 7f)
        assertEquals(Verdict.USE_IT, r.verdict)
        assertTrue(r.caps.isEmpty())
        assertTrue(r.blockers.isEmpty())
        assertEquals(FactorId.entries.toList(), r.factors.map { it.id })
        assertTrue(r.aiUsed)
        assertNotNull(r.face)
        assertTrue(r.strengths.isNotEmpty())
        assertTrue(r.headline.isNotBlank())
        // Every reconciliation agreed.
        assertEquals(4, r.checks.size)
        assertTrue(r.checks.all { it.outcome == CheckOutcome.AGREED })
    }

    @Test
    fun ratingIsOneDecimalBetween0And10() {
        val r = Scorer.score(photo(width = 1920, height = 1080), seen(ai(background = Background.BUSY)))
        assertTrue(r.rating in 0f..10f)
        assertEquals(r.rating, round1(r.rating), 0.0001f)
    }

    // --- caps ----------------------------------------------------------------------------------------

    @Test
    fun sunglassesAreCappedAt6_5() {
        val r = Scorer.score(photo(), seen(ai(sunglasses = true, eyeContact = EyeContact.NOT_VISIBLE)))
        assertTrue("rating ${r.rating}", r.rating <= Caps.SUNGLASSES)
        assertTrue(r.caps.any { it.maxRating == Caps.SUNGLASSES && it.reason.contains("Sunglasses") })
        assertEquals(Verdict.COULD_BE_BETTER, r.verdict)
        val first = r.tips.first()
        assertEquals(FactorId.SOLO, first.factor)
        assertEquals("Take off the sunglasses", first.title)
        assertTrue("after ${first.ratingAfter}", first.ratingAfter >= 8f)
        assertTrue(r.weaknesses.first().contains("Sunglasses"))
    }

    @Test
    fun groupPhotoIsCappedAt5() {
        val two = listOf(face(left = 0.1f, right = 0.4f), face(left = 0.55f, right = 0.85f))
        val r = Scorer.score(photo(faces = two), seen(ai(peopleCount = 2)))
        assertTrue("rating ${r.rating}", r.rating <= Caps.GROUP)
        assertTrue(r.caps.any { it.maxRating == Caps.GROUP })
        assertEquals("Retake it on your own", r.tips.first().title)
        assertTrue(r.headline.contains("group photo"))
    }

    @Test
    fun veryBlurryFaceIsCapped() {
        // Normalised sharpness 10 / (0.15 x 255)^2 = 0.007: below the 9x9-blur line.
        val r = Scorer.score(photo(faces = listOf(face(sharpness = 10f)), sharpness = 15f), seen())
        assertTrue("rating ${r.rating}", r.rating <= Caps.VERY_BLURRY)
        assertTrue(r.factor(FactorId.SHARPNESS).finding.contains("very blurry"))
        assertEquals(FactorId.SHARPNESS, r.tips.first().factor)
    }

    @Test
    fun screenshotIsCapped() {
        val r = Scorer.score(photo(), seen(ai(screenshotOrReshot = true)))
        assertTrue(r.rating <= Caps.SCREENSHOT)
    }

    // --- blockers ------------------------------------------------------------------------------------

    @Test
    fun noFaceIsABlocker() {
        val noFace = ai(peopleCount = 0, faceVisibility = FaceVisibility.NO_FACE, expression = Expression.NOT_VISIBLE, eyeContact = EyeContact.NOT_VISIBLE)
        val r = Scorer.score(photo(faces = emptyList()), seen(noFace))
        assertEquals(Verdict.DONT_USE, r.verdict)
        assertTrue(r.rating <= Caps.BLOCKED)
        assertTrue(r.blockers.single().startsWith("No face found"))
        assertTrue(r.tips.isEmpty())
        assertNull(r.face)
        assertEquals(r.blockers.first(), r.headline)
    }

    @Test
    fun noFaceWithoutTheAiIsABlocker() {
        val r = Scorer.score(photo(faces = emptyList()), unavailable)
        assertEquals(Verdict.DONT_USE, r.verdict)
        assertTrue(r.blockers.single().contains("AI check wasn't available"))
    }

    @Test
    fun safetyFlagIsABlocker() {
        val r = Scorer.score(photo(), seen(ai(safetyFlags = setOf(SafetyFlag.WEAPON))))
        assertEquals(Verdict.DONT_USE, r.verdict)
        assertTrue(r.rating <= Caps.BLOCKED)
        assertEquals("Not allowed on a dating profile: a weapon.", r.blockers.single())
        assertTrue(r.tips.isEmpty())
    }

    @Test
    fun aiBlockedIsDontUse() {
        val r = Scorer.score(photo(), AiResult.Blocked("SAFETY"))
        assertEquals(Verdict.DONT_USE, r.verdict)
        assertTrue(r.rating <= Caps.BLOCKED)
        assertFalse(r.aiUsed)
        assertEquals(CheckOutcome.AI_UNAVAILABLE, r.checks.single().outcome)
        assertTrue(r.factor(FactorId.BACKGROUND).notChecked)
        assertTrue(r.factor(FactorId.AUTHENTICITY).notChecked)
    }

    @Test
    fun aiGeneratedIsDontUse() {
        val r = Scorer.score(photo(), seen(ai(looksAiGenerated = true)))
        assertEquals(Verdict.DONT_USE, r.verdict)
        assertTrue(r.rating <= Caps.AI_GENERATED)
    }

    // --- AI unavailable ------------------------------------------------------------------------------

    @Test
    fun withoutTheAiTheOtherWeightsScaleUp() {
        val r = Scorer.score(photo(), unavailable)
        assertTrue(r.factor(FactorId.BACKGROUND).notChecked)
        assertTrue(r.factor(FactorId.AUTHENTICITY).notChecked)
        assertFalse(r.aiUsed)
        assertEquals(CheckOutcome.AI_UNAVAILABLE, r.checks.single().outcome)
        assertTrue("rating ${r.rating}", r.rating >= 7f)
        // 10 x earned / 85 possible points (100 minus background 10 and authenticity 5).
        val checked = r.factors.filter { !it.notChecked }
        assertEquals(85, checked.sumOf { it.weight })
        val expected = round1(10f * checked.map { it.weight * it.score }.sum() / 85f)
        assertEquals(expected, r.rating, 0.0001f)
        // AI-only parts fall back to the phone.
        assertEquals(Source.PHONE, r.factor(FactorId.LIGHTING).source)
        assertEquals(Source.PHONE, r.factor(FactorId.EXPRESSION).source)
    }

    // --- phone vs AI ---------------------------------------------------------------------------------

    @Test
    fun phoneFindsMoreFacesThanTheAi_aiCountIsUsed() {
        // A big second face on a poster behind you: the AI doesn't count it.
        val withPoster = listOf(face(), face(left = 0.7f, top = 0.05f, right = 0.95f, bottom = 0.3f))
        val r = Scorer.score(photo(faces = withPoster), seen(ai(peopleCount = 1)))
        assertEquals(CheckOutcome.AI_FILLED_GAP, r.check("People in the photo")!!.outcome)
        assertTrue(r.caps.none { it.maxRating == Caps.GROUP })
        assertEquals(1f, r.factor(FactorId.SOLO).score, 0.001f)
    }

    @Test
    fun phoneFindsNoFaceButTheAiDoes_aiFillsTheGap() {
        val r = Scorer.score(photo(faces = emptyList()), seen())
        assertTrue(r.blockers.isEmpty())
        assertEquals(CheckOutcome.AI_FILLED_GAP, r.check("Face")!!.outcome)
        assertEquals(Source.AI, r.factor(FactorId.FACE).source)
        assertEquals(CheckOutcome.AI_FILLED_GAP, r.check("Eye contact")!!.outcome)
    }

    @Test
    fun phoneMeasuresAFaceTheAiMissed_phoneOverrides() {
        val r = Scorer.score(photo(), seen(ai(peopleCount = 0, faceVisibility = FaceVisibility.NO_FACE)))
        assertTrue(r.blockers.isEmpty())
        assertEquals(CheckOutcome.PHONE_OVERRODE_AI, r.check("Face")!!.outcome)
        assertEquals(CheckOutcome.PHONE_OVERRODE_AI, r.check("People in the photo")!!.outcome)
        assertTrue(r.factor(FactorId.FACE).score > 0.9f)
    }

    @Test
    fun blownOutFaceOverridesTheAisGoodLight() {
        val r = Scorer.score(photo(faces = listOf(face(highlights = 0.2f))), seen(ai(lighting = Lighting.GOOD)))
        val lighting = r.factor(FactorId.LIGHTING)
        assertEquals(CheckOutcome.PHONE_OVERRODE_AI, r.check("Lighting")!!.outcome)
        assertEquals(Source.PHONE, lighting.source)
        assertTrue(lighting.score < 0.5f)
        assertTrue(lighting.finding.contains("20% of your face is blown out"))
        assertEquals("Move out of direct sun", r.tips.first { it.factor == FactorId.LIGHTING }.title)
    }

    @Test
    fun aiSeesPoorLightThePhoneCannotMeasure_aiFillsTheGap() {
        val r = Scorer.score(photo(), seen(ai(lighting = Lighting.POOR, lightingNote = "Dim room light, grainy")))
        assertEquals(CheckOutcome.AI_FILLED_GAP, r.check("Lighting")!!.outcome)
        assertEquals("Dim room light, grainy.", r.factor(FactorId.LIGHTING).finding)
        assertEquals("Find more light", r.tips.first { it.factor == FactorId.LIGHTING }.title)
    }

    @Test
    fun headTurnedFarOverridesTheAisEyeContact() {
        val r = Scorer.score(photo(faces = listOf(face(yaw = 40f))), seen(ai(eyeContact = EyeContact.YES)))
        assertEquals(CheckOutcome.PHONE_OVERRODE_AI, r.check("Eye contact")!!.outcome)
        assertTrue(r.factor(FactorId.EXPRESSION).finding.contains("40°"))
    }

    @Test
    fun eyesLookingAwayIsSomethingOnlyTheAiSees() {
        val r = Scorer.score(photo(faces = listOf(face(yaw = 2f))), seen(ai(eyeContact = EyeContact.NO)))
        assertEquals(CheckOutcome.AI_FILLED_GAP, r.check("Eye contact")!!.outcome)
    }

    // --- tips ----------------------------------------------------------------------------------------

    @Test
    fun tipsAreStepsThatBuildOnEachOther() {
        val r = Scorer.score(mediocrePhoto(), seen(mediocreAi()))
        // The sunglasses cap no longer hides the other fixes: they show as later steps.
        assertTrue("tips ${r.tips.size}", r.tips.size in 2..Reporting.MAX_TIPS)
        var before = r.rating
        for (t in r.tips) {
            assertTrue("gain ${t.gain}", t.gain >= Reporting.TIP_MIN_GAIN)
            // Step k starts where step k-1 ended.
            assertEquals(before + t.gain, t.ratingAfter, 0.051f)
            assertTrue(t.ratingAfter > before)
            before = t.ratingAfter
        }
        assertEquals(r.tips.size, r.tips.map { it.factor }.toSet().size)
    }

    @Test
    fun aFiveOutOfTenPhotoBecomesAnEight() {
        // A good photo spoiled by being a group shot: capped at 5. "Retake it on your own" comes first,
        // and the steps together take it to 8 or more.
        val r = Scorer.score(groupPhoto(), seen(groupAi()))
        assertEquals(5.0f, r.rating, 0.0001f)
        assertEquals("Retake it on your own", r.tips.first().title)
        assertTrue("after ${r.tips.last().ratingAfter}", r.tips.last().ratingAfter >= 8f)
    }

    @Test
    fun sunglassesTipLiftsTheCap() {
        val r = Scorer.score(mediocrePhoto(), seen(mediocreAi()))
        assertTrue("rating ${r.rating}", r.rating <= Caps.SUNGLASSES)
        val first = r.tips.first()
        assertEquals("Take off the sunglasses", first.title)
        assertTrue("after ${first.ratingAfter}", first.ratingAfter > Caps.SUNGLASSES)
        // A turned head is a problem, not a strength.
        assertTrue(r.strengths.none { it.contains("turned") })
        assertTrue(r.weaknesses.any { it.contains("blown out") || it.contains("landscape") })
    }

    @Test
    fun noTipsForAPhotoThatNeedsNothing() {
        val r = Scorer.score(photo(), seen())
        assertTrue(r.tips.all { it.gain >= Reporting.TIP_MIN_GAIN })
    }

    // --- fairness ------------------------------------------------------------------------------------

    @Test
    fun overallBrightnessNeverChangesTheRating() {
        val dark = Scorer.score(photo(meanLuma = 0.15f), seen())
        val light = Scorer.score(photo(meanLuma = 0.8f), seen())
        assertEquals(dark.rating, light.rating, 0f)
        assertEquals(dark.factors, light.factors)
    }

    @Test
    fun aDarkerLowerContrastFaceInFocusIsNotMarkedBlurry() {
        // Same edges at half the contrast: raw sharpness drops 4x (300 -> 75), the normalised value doesn't.
        assertEquals(normalisedSharpness(300f, 0.16f), normalisedSharpness(75f, 0.08f), 1e-6f)
        val brighter = Scorer.score(photo(faces = listOf(face(sharpness = 300f, contrast = 0.16f))), seen())
        val darker = Scorer.score(photo(faces = listOf(face(sharpness = 75f, contrast = 0.08f))), seen())
        assertEquals(brighter.factor(FactorId.SHARPNESS).score, darker.factor(FactorId.SHARPNESS).score, 1e-6f)
        assertFalse(darker.factor(FactorId.SHARPNESS).finding.contains("blurry"))
        assertFalse(darker.factor(FactorId.SHARPNESS).finding.contains("soft"))
        assertTrue(darker.caps.none { it.maxRating == Caps.VERY_BLURRY })
    }

    @Test
    fun lowContrastAloneNeverSinksTheLighting() {
        val flat = photo(faces = listOf(face(contrast = 0.005f)))
        assertTrue(Scorer.score(flat, unavailable).factor(FactorId.LIGHTING).score >= 0.75f)
        assertTrue(Scorer.score(flat, seen()).factor(FactorId.LIGHTING).score >= 0.85f)
    }

    @Test
    fun notSmilingCostsVeryLittle() {
        val smile = Scorer.score(photo(faces = listOf(face(smiling = 0.95f))), seen(ai(expression = Expression.WARM)))
        val neutral = Scorer.score(photo(faces = listOf(face(smiling = 0.02f))), seen(ai(expression = Expression.NEUTRAL)))
        assertTrue("${smile.rating} vs ${neutral.rating}", smile.rating - neutral.rating <= 0.5f)
        assertEquals(Verdict.USE_IT, neutral.verdict)
    }

    @Test
    fun aWideSmileIsNotReadAsClosedEyes() {
        val r = Scorer.score(photo(faces = listOf(face(smiling = 0.95f, eyesOpen = 0.1f))), seen())
        assertFalse(r.factor(FactorId.EXPRESSION).finding.contains("closed"))
    }

    @Test
    fun aiCommentsAboutLooksAreDropped() {
        val r = Scorer.score(photo(), seen(ai(strengths = listOf("Very attractive smile", "Nice relaxed pose by the window"))))
        assertTrue(r.strengths.none { it.contains("attractive", ignoreCase = true) })
    }

    @Test
    fun aiTextNeverChangesTheScore() {
        val plain = Scorer.score(photo(), seen())
        val chatty = Scorer.score(photo(), seen(ai(strengths = listOf("Great light"), problems = listOf("Busy background", "Bad angle"))))
        assertEquals(plain.rating, chatty.rating, 0f)
    }

    // --- shared scenario -----------------------------------------------------------------------------

    companion object {
        /** Two friends at a street party: a group photo, harsh sun on the face, a busy street. */
        fun groupPhoto() = photo(
            faces = listOf(
                face(left = 0.22f, top = 0.2f, right = 0.42f, bottom = 0.5f, highlights = 0.08f),
                face(left = 0.58f, top = 0.22f, right = 0.77f, bottom = 0.5f),
            ),
        )

        fun groupAi() = ai(
            peopleCount = 2,
            lighting = Lighting.OK,
            lightingNote = "Harsh midday sun, bright patches on the forehead",
            background = Background.BUSY,
            backgroundNote = "A crowded street with stalls and signs",
            shot = Shot.HALF_BODY,
            strengths = listOf("Genuine laughter", "Sharp focus on both faces"),
            problems = listOf("Hard to tell who the profile belongs to"),
        )

        /** Sunglasses, a busy background, a landscape crop and a head turned 20 degrees. */
        fun mediocrePhoto() = photo(
            faces = listOf(face(left = 0.4f, top = 0.2f, right = 0.6f, bottom = 0.5f, yaw = 20f, smiling = 0.3f, highlights = 0.06f)),
            width = 1440,
            height = 1080,
        )

        fun mediocreAi() = ai(
            sunglasses = true,
            lighting = Lighting.OK,
            lightingNote = "Bright midday sun from above",
            background = Background.BUSY,
            backgroundNote = "A crowded street with parked cars",
            expression = Expression.NEUTRAL,
            eyeContact = EyeContact.NOT_VISIBLE,
            shot = Shot.HALF_BODY,
        )
    }

    @Test
    fun aFaceALittleFarAwayIsSmallNotMissing() {
        // About 0.6% of the photo: what a half-body shot taken from a few steps back gives.
        val far = photo(faces = listOf(face(left = 0.46f, top = 0.20f, right = 0.54f, bottom = 0.27f)))
        for (aiResult in listOf(AiResult.Unavailable("offline"), seen())) {
            val r = Scorer.score(far, aiResult)
            assertTrue("blockers ${r.blockers}", r.blockers.none { it.contains("No face") })
            assertTrue("rating ${r.rating}", r.rating <= Caps.SMALL_FACE)
            assertEquals("Get closer: head and shoulders", r.tips.first { it.factor == FactorId.FACE }.title)
        }
    }
}
