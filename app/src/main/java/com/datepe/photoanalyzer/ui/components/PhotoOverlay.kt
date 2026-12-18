package com.datepe.photoanalyzer.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Box
import com.datepe.photoanalyzer.ui.theme.AppColors
import kotlin.math.min

/*
 * What the photo card draws on top of the photo. Plain drawing functions, so each guide can be read on its own.
 * Lines are white with a soft dark stroke underneath, which keeps them visible on bright and dark photos alike.
 */

/** On a profile card, eyes look best between 25% and 45% of the way down. */
const val EYE_BAND_TOP = 0.25f
const val EYE_BAND_BOTTOM = 0.45f

/** A face box runs from the forehead to the chin; the eyes sit a little above its middle. */
const val EYES_IN_FACE_BOX = 0.42f

/** Four corner brackets around [rect], like a camera's focus frame. [arm] is how far each one reaches. */
fun DrawScope.drawCornerBrackets(
    rect: Rect,
    strokeWidth: Float,
    alpha: Float = 1f,
    arm: Float = min(rect.width, rect.height) * 0.26f,
) {
    val r = min(arm * 0.4f, 10.dp.toPx()) // the rounded corner of each bracket
    val path = Path().apply {
        with(rect) {
            moveTo(left, top + arm); lineTo(left, top + r); cubicTo(left, top, left, top, left + r, top); lineTo(left + arm, top)
            moveTo(right - arm, top); lineTo(right - r, top); cubicTo(right, top, right, top, right, top + r); lineTo(right, top + arm)
            moveTo(right, bottom - arm); lineTo(right, bottom - r); cubicTo(right, bottom, right, bottom, right - r, bottom); lineTo(right - arm, bottom)
            moveTo(left + arm, bottom); lineTo(left + r, bottom); cubicTo(left, bottom, left, bottom, left, bottom - r); lineTo(left, bottom - arm)
        }
    }
    drawPath(path, Color.Black, alpha = 0.3f * alpha, style = roundStroke(strokeWidth + 2.dp.toPx()))
    drawPath(path, Color.White, alpha = alpha, style = roundStroke(strokeWidth))
}

/**
 * The face guide: bold brackets on the main face, thin ones on any other face.
 * Boxes are grown a little so the brackets frame the face instead of cutting through it.
 */
fun DrawScope.drawFaceGuide(map: CropMapping, mainFace: Box?, otherFaces: List<Box>, alpha: Float) {
    otherFaces.forEach { box ->
        drawCornerBrackets(map.rect(box).grow(0.1f), strokeWidth = 1.5.dp.toPx(), alpha = 0.75f * alpha)
    }
    mainFace?.let { box ->
        drawCornerBrackets(map.rect(box).grow(0.12f), strokeWidth = 3.dp.toPx(), alpha = alpha)
    }
}

/**
 * The framing guide: rule-of-thirds lines, the band where eyes sit best (shaded), and a line at the
 * height of the main face's eyes, so you can see whether they fall inside the band.
 * The band is measured on the card, because that is the crop a match sees.
 */
fun DrawScope.drawFramingGuide(map: CropMapping, mainFace: Box?, alpha: Float) {
    val hairline = 1.dp.toPx()
    for (i in 1..2) {
        val x = size.width * i / 3f
        val y = size.height * i / 3f
        drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), hairline, alpha = 0.5f * alpha)
        drawLine(Color.White, Offset(0f, y), Offset(size.width, y), hairline, alpha = 0.5f * alpha)
    }

    val bandTop = size.height * EYE_BAND_TOP
    val bandBottom = size.height * EYE_BAND_BOTTOM
    drawRect(AppColors.Brand, Offset(0f, bandTop), Size(size.width, bandBottom - bandTop), alpha = 0.24f * alpha)
    val dashes = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
    listOf(bandTop, bandBottom).forEach { y ->
        drawLine(Color.White, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dashes, alpha = 0.9f * alpha)
    }

    mainFace?.let { box ->
        val face = map.rect(box)
        val eyeY = face.top + face.height * EYES_IN_FACE_BOX
        val start = Offset(face.left, eyeY)
        val end = Offset(face.right, eyeY)
        drawLine(Color.Black, start, end, 5.dp.toPx(), StrokeCap.Round, alpha = 0.3f * alpha)
        drawLine(Color.White, start, end, 3.dp.toPx(), StrokeCap.Round, alpha = alpha)
        drawCircle(Color.White, 4.5.dp.toPx(), start, alpha = alpha)
        drawCircle(Color.White, 4.5.dp.toPx(), end, alpha = alpha)
    }
}

private fun roundStroke(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** The same rectangle, grown on every side by [fraction] of its width. */
private fun Rect.grow(fraction: Float): Rect = inflate(width * fraction)
