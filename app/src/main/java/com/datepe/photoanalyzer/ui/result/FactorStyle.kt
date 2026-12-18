package com.datepe.photoanalyzer.ui.result

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.Source
import com.datepe.photoanalyzer.ui.theme.AppColors

/** One icon per factor, shared by the tips and the breakdown so a tip visibly points at its row. */
val FactorId.icon: ImageVector
    get() = when (this) {
        FactorId.FACE -> Icons.Rounded.Face
        FactorId.LIGHTING -> Icons.Rounded.WbSunny
        FactorId.SHARPNESS -> Icons.Rounded.CenterFocusStrong
        FactorId.EXPRESSION -> Icons.Rounded.SentimentSatisfied
        FactorId.FRAMING -> Icons.Rounded.CropPortrait
        FactorId.BACKGROUND -> Icons.Rounded.Landscape
        FactorId.SOLO -> Icons.Rounded.Person
        FactorId.AUTHENTICITY -> Icons.Rounded.Verified
    }

/** The short tag on a factor row. */
val Source.tag: String
    get() = when (this) {
        Source.PHONE -> "Phone"
        Source.AI -> "AI"
        Source.PHONE_AND_AI -> "Phone + AI"
    }

/** Where the score came from, as the end of a sentence: "14 of 20 points, measured on your phone." */
val Source.howChecked: String
    get() = when (this) {
        Source.PHONE -> "measured on your phone"
        Source.AI -> "judged by the AI"
        Source.PHONE_AND_AI -> "measured on your phone and checked by the AI"
    }

/** How well a factor did, as a colour for its bar. */
fun scoreColor(score: Float): Color = when {
    score >= 0.75f -> AppColors.Good
    score >= 0.45f -> AppColors.Fair
    else -> AppColors.Poor
}

val CheckOutcome.icon: ImageVector
    get() = when (this) {
        CheckOutcome.AGREED -> Icons.Rounded.CheckCircle
        CheckOutcome.PHONE_OVERRODE_AI -> Icons.Rounded.Smartphone
        CheckOutcome.AI_FILLED_GAP -> Icons.Rounded.AutoAwesome
        CheckOutcome.AI_UNAVAILABLE -> Icons.Rounded.CloudOff
    }

val CheckOutcome.color: Color
    get() = when (this) {
        CheckOutcome.AGREED -> AppColors.Good
        CheckOutcome.PHONE_OVERRODE_AI -> AppColors.Fair
        CheckOutcome.AI_FILLED_GAP -> AppColors.BrandDeep
        CheckOutcome.AI_UNAVAILABLE -> AppColors.InkSoft
    }

val CheckOutcome.label: String
    get() = when (this) {
        CheckOutcome.AGREED -> "Phone and AI agreed"
        CheckOutcome.PHONE_OVERRODE_AI -> "The phone's measurement was used"
        CheckOutcome.AI_FILLED_GAP -> "Only the AI could check this"
        CheckOutcome.AI_UNAVAILABLE -> "Skipped, the AI wasn't available"
    }
