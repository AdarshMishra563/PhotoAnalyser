package com.datepe.photoanalyzer.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.datepe.photoanalyzer.model.Box
import kotlin.math.max

/**
 * Where points of the photo land inside a frame that shows it with ContentScale.Crop and Alignment.Center
 * (how the photo card draws it).
 *
 * Crop scales the photo up until it covers the whole frame, keeping its shape, then centres it, so whatever
 * sticks out is cut off equally on both sides. A face box is stored as fractions of the full photo, so to draw
 * it on the card: fraction -> pixel in the scaled photo -> shift by the part that was cut off.
 *
 * Example: a 1000 x 1000 photo in a 400 x 500 card. scale = max(400/1000, 500/1000) = 0.5, so the photo is
 * drawn 500 x 500 and 50 px is cut from each side: a face at left = 0.5 lands at x = -50 + 0.5 * 500 = 200,
 * the centre of the card.
 */
class CropMapping(imageWidth: Int, imageHeight: Int, frame: Size) {
    private val scale = if (imageWidth > 0 && imageHeight > 0) {
        max(frame.width / imageWidth, frame.height / imageHeight)
    } else {
        1f
    }

    /** The photo's size once scaled to cover the frame (at least as big as the frame on both sides). */
    val drawnWidth = imageWidth * scale
    val drawnHeight = imageHeight * scale

    /** How far the scaled photo starts left of / above the frame's corner (zero or negative). */
    val offsetX = (frame.width - drawnWidth) / 2f
    val offsetY = (frame.height - drawnHeight) / 2f

    fun x(fraction: Float): Float = offsetX + fraction * drawnWidth
    fun y(fraction: Float): Float = offsetY + fraction * drawnHeight

    /** A box from the analysis, in the frame's pixels. Parts can fall outside the frame when cropped away. */
    fun rect(box: Box): Rect = Rect(x(box.left), y(box.top), x(box.right), y(box.bottom))
}
