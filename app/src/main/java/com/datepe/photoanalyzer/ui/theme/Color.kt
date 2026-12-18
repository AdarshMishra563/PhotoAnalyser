package com.datepe.photoanalyzer.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The colour tokens. Every colour in the UI comes from here, so a change is made once.
 *
 * Brand and Coral are DatePe's gradient (from the assignment PDF). The inks are a deep aubergine rather than
 * grey-black so they sit with the magenta. The three verdict colours each pass 4.5:1 contrast on white.
 */
object AppColors {
    /** The screen background: white with a faint rose tint. */
    val Page = Color(0xFFFFF7F9)

    /** Raised surfaces (the factor list, the best photo in a ranking). */
    val Card = Color(0xFFFFFFFF)

    /** Headings and body text. */
    val Ink = Color(0xFF24142B)

    /** Secondary text: explanations, captions. 5.9:1 on Page. */
    val InkSoft = Color(0xFF6A5C70)

    /** Things that are switched off or were not checked. Decorative only, never the only carrier of meaning. */
    val InkFaint = Color(0xFFB3A8B8)

    /** 1dp lines and borders. */
    val Hairline = Color(0xFFF0DDE4)

    val Brand = Color(0xFFE0185D)
    val Coral = Color(0xFFFF6B4A)

    /** A pale brand wash, for icon wells and the gain chips. */
    val BrandTint = Color(0xFFFDE6EE)

    /** Brand text on BrandTint (the gain chips): darker than Brand so it keeps 4.5:1 on the tint. */
    val BrandDeep = Color(0xFFAE0F48)

    val Good = Color(0xFF13784C)
    val GoodTint = Color(0xFFE6F4EC)
    val Fair = Color(0xFFA15C00)
    val FairTint = Color(0xFFFDF0DC)
    val Poor = Color(0xFFBF2A1F)
    val PoorTint = Color(0xFFFCE8E6)

    /** DatePe's gradient, left to right. Used sparingly: the rating ruler, the scan line, the home art. */
    val BrandGradient: Brush = Brush.horizontalGradient(listOf(Brand, Coral))
}
