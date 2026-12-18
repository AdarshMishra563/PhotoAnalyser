package com.datepe.photoanalyzer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.datepe.photoanalyzer.R

/*
 * One typeface: Bricolage Grotesque (SIL Open Font License, res/raw/ofl_bricolage_grotesque.txt).
 *
 * It is a variable font with an optical-size axis ("opsz"), so one file gives three cuts that each suit their size:
 *   Display (opsz 96)  tight spacing and visible ink traps: the big rating numeral.
 *   Heading (opsz 28)  firm but open: screen titles and section headings.
 *   Text    (opsz 14)  wider spacing and open shapes: everything people read in sentences.
 * The font's default instance is its heaviest display cut, so every axis is always set explicitly.
 */
@OptIn(ExperimentalTextApi::class) // Font(variationSettings = ...) is still marked experimental in Compose 1.7
private fun bricolage(weight: Int, opticalSize: Float) = Font(
    resId = R.font.bricolage_grotesque,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.width(100f),
        FontVariation.Setting("opsz", opticalSize),
    ),
)

val DisplayFamily = FontFamily(bricolage(700, 96f), bricolage(800, 96f))
val HeadingFamily = FontFamily(bricolage(600, 28f), bricolage(700, 28f))
val TextFamily = FontFamily(bricolage(400, 14f), bricolage(500, 14f), bricolage(600, 14f), bricolage(700, 14f))

/** Same-width digits, so a number that counts up does not jitter. */
private const val TabularNumbers = "tnum"

/*
 * The scale steps by about a quarter each time: 12, 13, 15, 17, 21, 26, 34, then the numeral far above.
 * Body text gets roughly 1.45x line height; headings are set tighter.
 */
val AppTypography = Typography(
    // The rating inside the photo card.
    displayLarge = TextStyle(
        fontFamily = DisplayFamily, fontWeight = FontWeight(800),
        fontSize = 88.sp, lineHeight = 84.sp, letterSpacing = (-0.035).em,
        fontFeatureSettings = TabularNumbers,
    ),
    // Rank numbers and ratings in the comparison.
    displaySmall = TextStyle(
        fontFamily = DisplayFamily, fontWeight = FontWeight(700),
        fontSize = 40.sp, lineHeight = 40.sp, letterSpacing = (-0.02).em,
        fontFeatureSettings = TabularNumbers,
    ),
    headlineLarge = TextStyle(
        fontFamily = HeadingFamily, fontWeight = FontWeight(700),
        fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.015).em,
    ),
    headlineSmall = TextStyle(
        fontFamily = HeadingFamily, fontWeight = FontWeight(700),
        fontSize = 26.sp, lineHeight = 31.sp, letterSpacing = (-0.01).em,
    ),
    titleLarge = TextStyle(
        fontFamily = HeadingFamily, fontWeight = FontWeight(700),
        fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.005).em,
    ),
    titleMedium = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(600),
        fontSize = 17.sp, lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(600),
        fontSize = 15.sp, lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(400),
        fontSize = 17.sp, lineHeight = 25.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(400),
        fontSize = 15.sp, lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(400),
        fontSize = 13.sp, lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(600),
        fontSize = 16.sp, lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(500),
        fontSize = 14.sp, lineHeight = 18.sp, fontFeatureSettings = TabularNumbers,
    ),
    labelSmall = TextStyle(
        fontFamily = TextFamily, fontWeight = FontWeight(500),
        fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = TabularNumbers,
    ),
)
