package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.AiObservations
import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.Box
import com.datepe.photoanalyzer.model.Expression
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.FaceSignals
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.FactorResult
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.Measurements
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.Recent
import com.datepe.photoanalyzer.model.SafetyFlag
import com.datepe.photoanalyzer.model.Shot

/*
 * Small builders: the defaults describe a strong photo (a 4:5 head-and-shoulders shot, face about
 * 10% of the photo in the upper half, in focus, even light, looking at the camera). Tests change
 * only what they're about.
 */

/** Face box about 34% x 30% of the photo (10% of its area), centred, upper half. */
fun face(
    left: Float = 0.33f,
    top: Float = 0.15f,
    right: Float = 0.67f,
    bottom: Float = 0.45f,
    yaw: Float = 3f,
    pitch: Float = 0f,
    roll: Float = 2f,
    smiling: Float? = 0.8f,
    eyesOpen: Float? = 0.95f,
    sharpness: Float = 300f,
    contrast: Float = 0.15f,
    highlights: Float = 0.005f,
    shadows: Float = 0.01f,
) = FaceSignals(
    box = Box(left, top, right, bottom),
    yaw = yaw,
    pitch = pitch,
    roll = roll,
    smiling = smiling,
    leftEyeOpen = eyesOpen,
    rightEyeOpen = eyesOpen,
    sharpness = sharpness,
    clippedHighlights = highlights,
    clippedShadows = shadows,
    contrast = contrast,
)

fun photo(
    faces: List<FaceSignals> = listOf(face()),
    width: Int = 1080,
    height: Int = 1350,
    sharpness: Float = 200f,
    meanLuma: Float = 0.45f,
    contrast: Float = 0.2f,
    highlights: Float = 0.01f,
    shadows: Float = 0.01f,
) = Measurements(width, height, sharpness, meanLuma, contrast, highlights, shadows, faces)

fun ai(
    peopleCount: Int = 1,
    faceVisibility: FaceVisibility = FaceVisibility.CLEAR,
    sunglasses: Boolean = false,
    faceCovered: Boolean = false,
    lighting: Lighting = Lighting.GOOD,
    lightingNote: String = "Soft window light from the left",
    background: Background = Background.CLEAN,
    backgroundNote: String = "Plain light wall",
    expression: Expression = Expression.WARM,
    eyeContact: EyeContact = EyeContact.YES,
    shot: Shot = Shot.HEAD_AND_SHOULDERS,
    poseNote: String = "",
    heavyFilter: Boolean = false,
    looksAiGenerated: Boolean = false,
    screenshotOrReshot: Boolean = false,
    textOrWatermark: Boolean = false,
    looksRecent: Recent = Recent.YES,
    safetyFlags: Set<SafetyFlag> = emptySet(),
    strengths: List<String> = emptyList(),
    problems: List<String> = emptyList(),
) = AiObservations(
    peopleCount, faceVisibility, sunglasses, faceCovered, lighting, lightingNote, background, backgroundNote,
    expression, eyeContact, shot, poseNote, heavyFilter, looksAiGenerated, screenshotOrReshot, textOrWatermark,
    looksRecent, safetyFlags, strengths, problems,
)

fun seen(observations: AiObservations = ai()): AiResult = AiResult.Seen(observations, "test-model")

val unavailable: AiResult = AiResult.Unavailable("offline")

fun PhotoReport.factor(id: FactorId): FactorResult = factors.first { it.id == id }
