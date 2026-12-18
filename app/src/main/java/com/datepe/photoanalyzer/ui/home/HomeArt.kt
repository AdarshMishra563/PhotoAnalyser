package com.datepe.photoanalyzer.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.ui.components.CARD_ASPECT
import com.datepe.photoanalyzer.ui.components.EYE_BAND_BOTTOM
import com.datepe.photoanalyzer.ui.components.EYE_BAND_TOP
import com.datepe.photoanalyzer.ui.components.drawCornerBrackets
import com.datepe.photoanalyzer.ui.theme.AppColors

/**
 * Three profile cards fanned out, the front one already "checked": face brackets and the eye band.
 * It previews the result screen's guides, so the first thing a person sees is what they will get.
 * Drawn, not a bitmap, so it stays sharp and in the brand colours. Purely decorative (no content description).
 */
@Composable
fun HomeArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val cardHeight = size.height * 0.86f
        val cardWidth = cardHeight * CARD_ASPECT
        val center = Offset(size.width / 2f, size.height / 2f)
        val spread = cardWidth * 0.42f

        profileCard(center + Offset(-spread, 6.dp.toPx()), cardWidth * 0.9f, -9f, Brush.verticalGradient(listOf(Color(0xFFF9C9D8), Color(0xFFF6B3C8))), checked = false)
        profileCard(center + Offset(spread, 6.dp.toPx()), cardWidth * 0.9f, 8f, Brush.verticalGradient(listOf(Color(0xFFFFD6C9), Color(0xFFFFBDA8))), checked = false)
        profileCard(center, cardWidth, 0f, Brush.linearGradient(listOf(AppColors.Brand, AppColors.Coral)), checked = true)
    }
}

/** One card: a head-and-shoulders shape on a gradient, a dark fade at the bottom where the name would go. */
private fun DrawScope.profileCard(center: Offset, width: Float, degrees: Float, fill: Brush, checked: Boolean) {
    val height = width / CARD_ASPECT
    val card = Rect(center.x - width / 2, center.y - height / 2, center.x + width / 2, center.y + height / 2)
    val corner = CornerRadius(width * 0.12f)
    val outline = Path().apply { addRoundRect(RoundRect(card, corner)) }

    rotate(degrees, pivot = center) {
        // A soft lift under the card.
        translate(top = 8.dp.toPx()) {
            drawRoundRect(AppColors.Brand.copy(alpha = 0.10f), card.topLeft, card.size, corner)
        }
        clipPath(outline) {
            drawRect(fill, card.topLeft, card.size)

            val headRadius = width * 0.17f
            val head = Offset(card.center.x, card.top + height * 0.36f)
            val person = Color.White.copy(alpha = if (checked) 0.92f else 0.7f)
            drawOval(person, Offset(card.center.x - width * 0.36f, card.top + height * 0.6f), Size(width * 0.72f, height * 0.6f))
            drawCircle(person, headRadius, head)

            // The name area of a profile card.
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startY = card.top + height * 0.62f, endY = card.bottom),
                Offset(card.left, card.top + height * 0.62f),
                Size(width, height * 0.38f),
            )
            val bar = width * 0.08f
            drawRoundRect(Color.White, Offset(card.left + bar, card.bottom - bar * 2.6f), Size(width * 0.42f, bar * 0.7f), CornerRadius(bar))
            drawRoundRect(Color.White.copy(alpha = 0.7f), Offset(card.left + bar, card.bottom - bar * 1.5f), Size(width * 0.26f, bar * 0.5f), CornerRadius(bar))

            if (checked) {
                drawRect(Color.White.copy(alpha = 0.18f), Offset(card.left, card.top + height * EYE_BAND_TOP), Size(width, height * (EYE_BAND_BOTTOM - EYE_BAND_TOP)))
                drawCornerBrackets(
                    Rect(head, headRadius).inflate(headRadius * 0.35f),
                    strokeWidth = 3.dp.toPx(),
                )
            }
        }
    }
}
