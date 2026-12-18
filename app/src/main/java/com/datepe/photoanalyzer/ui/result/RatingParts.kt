package com.datepe.photoanalyzer.ui.result

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Tip
import com.datepe.photoanalyzer.model.Verdict
import com.datepe.photoanalyzer.ui.components.VerdictPill
import com.datepe.photoanalyzer.ui.components.oneDecimal
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/**
 * The big number on the photo card: "6.8" and a small "/10", then the verdict.
 * While a tip is being tried, the verdict swaps for [previewNote] ("If you fix this: +0.7").
 */
@Composable
fun RatingOnPhoto(rating: Float, verdict: Verdict, previewTip: Tip?, previewNote: String?, modifier: Modifier = Modifier) {
    val spoken = if (previewTip == null) {
        "Rated ${rating.oneDecimal()} out of 10. ${verdict.title}."
    } else {
        "${previewNote ?: "If you fix this"}: ${previewTip.ratingAfter.oneDecimal()} out of 10."
    }
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Row {
            Text(
                text = rating.oneDecimal(),
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = "/10",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.alignByBaseline().padding(start = 4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            targetState = previewTip,
            transitionSpec = {
                (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 })
            },
            label = "verdictOrPreview",
        ) { tip ->
            if (tip == null) VerdictPill(verdict) else PreviewPill(previewNote ?: "If you fix this")
        }
    }
}

/** Shown in place of the verdict while a tip is being tried. White on the photo, rose on the page. */
@Composable
fun PreviewPill(text: String, modifier: Modifier = Modifier, background: Color = Color.White) {
    Row(
        modifier
            .background(background, AppShapes.Pill)
            .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = AppColors.BrandDeep, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AppColors.BrandDeep,
        )
    }
}

/**
 * A 0 to 10 scale under the headline: filled in DatePe's gradient up to the rating, with a ring where the
 * tips below could take it. It links the number to the advice.
 *
 * @param shown the animated value the fill follows (counts up, and moves while a tip is tried).
 * @param rating the photo's real rating; [potential] is only marked when it is higher.
 */
@Composable
fun RatingRuler(shown: Float, rating: Float, potential: Float?, modifier: Modifier = Modifier) {
    val improvable = potential != null && potential > rating + 0.05f
    val description = buildString {
        append("${rating.oneDecimal()} on a scale of 0 to 10.")
        if (improvable) append(" Up to ${potential!!.oneDecimal()} with the tips below.")
    }
    Column(modifier.clearAndSetSemantics { contentDescription = description }) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(28.dp),
        ) {
            val inset = 10.dp.toPx() // room for the end markers
            val left = inset
            val width = size.width - inset * 2
            val y = size.height / 2
            val track = 8.dp.toPx()
            fun xAt(value: Float) = left + width * (value / 10f).coerceIn(0f, 1f)

            // Ticks at every whole point, below the track.
            for (i in 0..10) {
                val x = xAt(i.toFloat())
                val tall = if (i % 5 == 0) 6.dp.toPx() else 3.dp.toPx()
                drawLine(AppColors.InkFaint, Offset(x, y + track / 2 + 3.dp.toPx()), Offset(x, y + track / 2 + 3.dp.toPx() + tall), 1.dp.toPx())
            }
            drawRoundRect(
                color = AppColors.Hairline,
                topLeft = Offset(left, y - track / 2),
                size = Size(width, track),
                cornerRadius = CornerRadius(track / 2),
            )
            // The gradient spans the whole scale, so a higher rating reaches further into the coral.
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(AppColors.Brand, AppColors.Coral), startX = left, endX = left + width),
                topLeft = Offset(left, y - track / 2),
                size = Size((xAt(shown) - left).coerceAtLeast(track), track),
                cornerRadius = CornerRadius(track / 2),
            )
            if (improvable && potential != null) {
                val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                drawLine(AppColors.Brand.copy(alpha = 0.55f), Offset(xAt(shown), y), Offset(xAt(potential), y), 2.dp.toPx(), pathEffect = dashes)
                drawCircle(AppColors.Page, 7.dp.toPx(), Offset(xAt(potential), y))
                drawCircle(AppColors.Brand, 7.dp.toPx(), Offset(xAt(potential), y), style = Stroke(2.dp.toPx()))
            }
            drawCircle(Color.White, 9.dp.toPx(), Offset(xAt(shown), y))
            drawCircle(AppColors.Brand, 9.dp.toPx(), Offset(xAt(shown), y), style = Stroke(3.dp.toPx()))
        }
        if (improvable && potential != null) {
            Text(
                text = "Up to ${potential.oneDecimal()} with the tips below",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.InkSoft,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp),
            )
        }
    }
}
