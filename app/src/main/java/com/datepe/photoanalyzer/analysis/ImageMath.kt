package com.datepe.photoanalyzer.analysis

import com.datepe.photoanalyzer.model.Box
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * The pixel maths behind the phone's checks: plain Kotlin over int arrays, no Android types,
 * so every function here runs in a JVM unit test (ImageMathTest).
 *
 * Fairness: nothing here measures how bright a face is. meanLuma() takes no rectangle on purpose,
 * so it can only be used on the whole photo. A face's exposure is judged by clipping (blown-out or
 * crushed pixels) and contrast instead, which do not punish darker skin for being darker.
 */

/** A size in pixels. */
data class PixelSize(val width: Int, val height: Int)

/** A rectangle in pixels: [left] and [top] are included, [right] and [bottom] are not. */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val pixelCount: Int get() = if (width > 0 && height > 0) width * height else 0
}

/**
 * A grey copy of a photo: one luma value 0..255 per pixel, row by row
 * (the pixel at x, y is `luma[y * width + x]`).
 */
class LumaImage(val width: Int, val height: Int, val luma: IntArray) {
    init {
        require(width > 0 && height > 0) { "Image must not be empty" }
        require(luma.size == width * height) { "Expected ${width * height} values, got ${luma.size}" }
    }

    /** The whole image as a rectangle. */
    val all: PixelRect get() = PixelRect(0, 0, width, height)

    companion object {
        /** Builds the grey copy from ARGB pixels (as `Bitmap.getPixels` returns them). */
        fun fromArgb(pixels: IntArray, width: Int, height: Int): LumaImage =
            LumaImage(width, height, IntArray(pixels.size) { i -> ImageMath.lumaOf(pixels[i]) })
    }
}

object ImageMath {
    /** Luma at or above this (of 255) counts as blown out. */
    const val HIGHLIGHT_CLIP = 250

    /** Luma at or below this (of 255) counts as crushed to black. */
    const val SHADOW_CLIP = 5

    /** Rec. 601 luma of one ARGB pixel, 0..255: 0.299 R + 0.587 G + 0.114 B, rounded. Alpha is ignored. */
    fun lumaOf(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (299 * r + 587 * g + 114 * b + 500) / 1000
    }

    /**
     * Average luma of the WHOLE photo, 0..1 (0 = black, 1 = white).
     * There is deliberately no version for a part of the photo: see the fairness note at the top.
     */
    fun meanLuma(image: LumaImage): Float {
        var sum = 0L
        for (value in image.luma) sum += value
        return (sum.toDouble() / image.luma.size / 255.0).toFloat()
    }

    /**
     * Contrast: the standard deviation of luma inside [rect], 0..1.
     * Near 0 = flat, grey light; around 0.2-0.3 = normal, well-defined light.
     */
    fun contrast(image: LumaImage, rect: PixelRect = image.all): Float {
        val r = clampRect(image, rect)
        if (r.pixelCount == 0) return 0f
        var sum = 0L
        var sumOfSquares = 0L
        for (y in r.top until r.bottom) {
            for (x in r.left until r.right) {
                val value = image.luma[y * image.width + x]
                sum += value
                sumOfSquares += value * value
            }
        }
        return (sqrt(variance(sum, sumOfSquares, r.pixelCount)) / 255.0).toFloat()
    }

    /** Share (0..1) of the pixels inside [rect] that are blown out: luma >= [HIGHLIGHT_CLIP]. */
    fun clippedHighlights(image: LumaImage, rect: PixelRect = image.all): Float =
        shareOfPixels(image, rect) { it >= HIGHLIGHT_CLIP }

    /** Share (0..1) of the pixels inside [rect] that are crushed to black: luma <= [SHADOW_CLIP]. */
    fun clippedShadows(image: LumaImage, rect: PixelRect = image.all): Float =
        shareOfPixels(image, rect) { it <= SHADOW_CLIP }

    /**
     * Sharpness: the variance of the Laplacian inside [rect], on 0..255 luma.
     *
     * The Laplacian (kernel 0 1 0 / 1 -4 1 / 0 1 0) is near 0 where the picture is smooth and large at
     * crisp edges. A focused photo has many large values, a blurred one only small values, so the
     * spread (variance) of the values is high when sharp and low when blurred. Only pixels whose four
     * neighbours are also inside [rect] are used, so a face's number depends only on the face.
     *
     * The value depends on the image size, which is why DeviceAnalyzer always measures a copy whose
     * longest side is 800 px. Rough scale at that size: < 40 very blurry, 40-120 soft,
     * 120-400 fine, > 400 crisp.
     *
     * What ImageMathTest observed on a synthetic 800 x 800 image (16 px checkerboard, luma 60 vs 190):
     * sharp 4661; after a box blur of 3x3: 462, 5x5: 154, 9x9: 39, 17x17: 7; a flat image is exactly 0.
     * So the value falls roughly with the square of the blur width, and the scale above puts a slight
     * blur at the crisp/fine border and a 9 px blur (clearly out of focus at this size) at the
     * very-blurry border. A real photo has far fewer edges than a checkerboard, so real numbers sit
     * lower than these for the same focus.
     *
     * It also grows with the square of the edge contrast: halving the contrast of the same pattern
     * divides the value by exactly 4 (tested). A low-contrast face (soft light, or darker skin in dim
     * light) therefore reads less sharp than it looks, so face sharpness needs lenient thresholds.
     */
    fun sharpness(image: LumaImage, rect: PixelRect = image.all): Float {
        val r = clampRect(image, rect)
        val w = image.width
        val luma = image.luma
        var count = 0
        var sum = 0L
        var sumOfSquares = 0L
        for (y in r.top + 1 until r.bottom - 1) {
            for (x in r.left + 1 until r.right - 1) {
                val i = y * w + x
                val laplacian = luma[i - w] + luma[i + w] + luma[i - 1] + luma[i + 1] - 4 * luma[i]
                count++
                sum += laplacian
                sumOfSquares += laplacian.toLong() * laplacian
            }
        }
        if (count == 0) return 0f
        return variance(sum, sumOfSquares, count).toFloat()
    }

    /** The size whose longest side is exactly [longestSide], keeping the aspect ratio (may enlarge). */
    fun sizeWithLongestSide(width: Int, height: Int, longestSide: Int): PixelSize {
        val scale = longestSide.toDouble() / max(width, height)
        return PixelSize(
            width = (width * scale).roundToInt().coerceAtLeast(1),
            height = (height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /** The size that fits inside [maxSide] x [maxSide], keeping the aspect ratio. Never enlarges. */
    fun sizeWithin(width: Int, height: Int, maxSide: Int): PixelSize =
        if (max(width, height) <= maxSide) PixelSize(width, height)
        else sizeWithLongestSide(width, height, maxSide)

    /**
     * For BitmapFactory (Android 8.x): the biggest power-of-two shrink factor that still leaves the
     * longest side at least [maxSide], so decoding is cheap and the final resize only ever shrinks.
     */
    fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        val longest = max(width, height)
        var sample = 1
        while (longest / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    /** A pixel rectangle (e.g. ML Kit's face box) as fractions of an image of [width] x [height], clamped to 0..1. */
    fun fractionBox(left: Int, top: Int, right: Int, bottom: Int, width: Int, height: Int): Box = Box(
        left = (left.toFloat() / width).coerceIn(0f, 1f),
        top = (top.toFloat() / height).coerceIn(0f, 1f),
        right = (right.toFloat() / width).coerceIn(0f, 1f),
        bottom = (bottom.toFloat() / height).coerceIn(0f, 1f),
    )

    /** [box] (fractions) in the pixels of an image of [width] x [height], grown outward to whole pixels. */
    fun pixelRect(box: Box, width: Int, height: Int): PixelRect = PixelRect(
        left = floor(box.left * width).toInt().coerceIn(0, width),
        top = floor(box.top * height).toInt().coerceIn(0, height),
        right = ceil(box.right * width).toInt().coerceIn(0, width),
        bottom = ceil(box.bottom * height).toInt().coerceIn(0, height),
    )

    // --- helpers -------------------------------------------------------------------------------

    /** Variance from the running sums: mean of the squares minus the square of the mean. */
    private fun variance(sum: Long, sumOfSquares: Long, count: Int): Double {
        val mean = sum.toDouble() / count
        return (sumOfSquares.toDouble() / count - mean * mean).coerceAtLeast(0.0)
    }

    /** Share of the pixels inside [rect] whose luma passes [test]. */
    private inline fun shareOfPixels(image: LumaImage, rect: PixelRect, test: (Int) -> Boolean): Float {
        val r = clampRect(image, rect)
        if (r.pixelCount == 0) return 0f
        var matching = 0
        for (y in r.top until r.bottom) {
            for (x in r.left until r.right) {
                if (test(image.luma[y * image.width + x])) matching++
            }
        }
        return matching.toFloat() / r.pixelCount
    }

    /** [rect] cut to the image's edges, so callers can never read outside the array. */
    private fun clampRect(image: LumaImage, rect: PixelRect) = PixelRect(
        left = rect.left.coerceIn(0, image.width),
        top = rect.top.coerceIn(0, image.height),
        right = rect.right.coerceIn(0, image.width),
        bottom = rect.bottom.coerceIn(0, image.height),
    )
}
