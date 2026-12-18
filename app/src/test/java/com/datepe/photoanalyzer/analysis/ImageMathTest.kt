package com.datepe.photoanalyzer.analysis

import com.datepe.photoanalyzer.model.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMathTest {

    // --- luma ----------------------------------------------------------------------------------

    @Test
    fun `luma follows Rec 601 weights`() {
        assertEquals(0, ImageMath.lumaOf(argb(0, 0, 0)))
        assertEquals(255, ImageMath.lumaOf(argb(255, 255, 255)))
        assertEquals(128, ImageMath.lumaOf(argb(128, 128, 128)))
        assertEquals(76, ImageMath.lumaOf(argb(255, 0, 0)))   // 0.299 * 255 = 76.2
        assertEquals(150, ImageMath.lumaOf(argb(0, 255, 0)))  // 0.587 * 255 = 149.7
        assertEquals(29, ImageMath.lumaOf(argb(0, 0, 255)))   // 0.114 * 255 = 29.1
    }

    @Test
    fun `luma ignores alpha`() {
        assertEquals(255, ImageMath.lumaOf(0x00FFFFFF))
        assertEquals(255, ImageMath.lumaOf(0xFFFFFFFF.toInt()))
    }

    @Test
    fun `grey copy is built pixel by pixel`() {
        val image = LumaImage.fromArgb(intArrayOf(argb(0, 0, 0), argb(255, 255, 255)), 2, 1)
        assertEquals(listOf(0, 255), image.luma.toList())
    }

    // --- mean and contrast ---------------------------------------------------------------------

    @Test
    fun `mean and contrast of a half black half white image`() {
        val image = image(4, 4) { x, _ -> if (x < 2) 0 else 255 }
        assertEquals(0.5f, ImageMath.meanLuma(image), 1e-6f)
        assertEquals(0.5f, ImageMath.contrast(image), 1e-6f) // std dev 127.5 of 255
    }

    @Test
    fun `a flat image has no contrast`() {
        val image = image(10, 10) { _, _ -> 90 }
        assertEquals(90f / 255f, ImageMath.meanLuma(image), 1e-6f)
        assertEquals(0f, ImageMath.contrast(image), 0f)
    }

    // --- clipping ------------------------------------------------------------------------------

    @Test
    fun `clipping counts only pixels at or beyond the limits`() {
        val values = intArrayOf(0, 3, 5, 6, 128, 249, 250, 255)
        val image = LumaImage(values.size, 1, values)
        assertEquals(3f / 8f, ImageMath.clippedShadows(image), 1e-6f)    // 0, 3, 5
        assertEquals(2f / 8f, ImageMath.clippedHighlights(image), 1e-6f) // 250, 255
    }

    // --- sharpness -----------------------------------------------------------------------------

    @Test
    fun `a flat image has zero sharpness`() {
        assertEquals(0f, ImageMath.sharpness(image(50, 50) { _, _ -> 128 }), 0f)
    }

    @Test
    fun `a one-pixel checkerboard gives the exact Laplacian variance`() {
        // Every inner pixel has four neighbours of the other colour: Laplacian = +-4 * 255 = +-1020.
        // 6 x 6 leaves a 4 x 4 interior: 8 of each sign, mean 0, variance 1020^2.
        val board = checkerboard(6, 6, square = 1, dark = 0, light = 255)
        assertEquals(1020f * 1020f, ImageMath.sharpness(board), 0.5f)
    }

    @Test
    fun `blurring lowers sharpness`() {
        val sharp = checkerboard(200, 200, square = 16, dark = 60, light = 190)
        val soft = boxBlur(sharp, radius = 2)
        val blurry = boxBlur(sharp, radius = 4)
        val sSharp = ImageMath.sharpness(sharp)
        val sSoft = ImageMath.sharpness(soft)
        val sBlurry = ImageMath.sharpness(blurry)
        assertTrue("sharp $sSharp > soft $sSoft", sSharp > sSoft)
        assertTrue("soft $sSoft > blurry $sBlurry", sSoft > sBlurry)
        assertTrue(sBlurry > 0f)
    }

    /**
     * Sanity check of the scale the scoring uses (measured at 800 px):
     * < 40 very blurry, 40-120 soft, 120-400 fine, > 400 crisp.
     * The printed numbers are quoted in ImageMath.sharpness's KDoc.
     */
    @Test
    fun `sharpness scale on an 800 px synthetic photo`() {
        val sharp = checkerboard(800, 800, square = 16, dark = 60, light = 190)
        val results = linkedMapOf(
            "sharp" to ImageMath.sharpness(sharp),
            "box blur 3x3" to ImageMath.sharpness(boxBlur(sharp, radius = 1)),
            "box blur 5x5" to ImageMath.sharpness(boxBlur(sharp, radius = 2)),
            "box blur 9x9" to ImageMath.sharpness(boxBlur(sharp, radius = 4)),
            "box blur 17x17" to ImageMath.sharpness(boxBlur(sharp, radius = 8)),
        )
        results.forEach { (name, value) -> println("sharpness, $name: $value") }

        assertTrue("a focused pattern is crisp", results.getValue("sharp") > 400f)
        assertTrue("a 9x9 blur is at most soft", results.getValue("box blur 9x9") < 120f)
        assertTrue("a 17x17 blur is very blurry", results.getValue("box blur 17x17") < 40f)
        val values = results.values.toList()
        for (i in 1 until values.size) assertTrue("each stronger blur scores lower", values[i] < values[i - 1])
    }

    @Test
    fun `sharpness grows with the square of edge contrast`() {
        val strong = ImageMath.sharpness(checkerboard(200, 200, square = 16, dark = 60, light = 190))
        val weak = ImageMath.sharpness(checkerboard(200, 200, square = 16, dark = 60, light = 125))
        println("sharpness, contrast 130: $strong, contrast 65: $weak")
        assertEquals(4f, strong / weak, 0.01f)
    }

    // --- rectangles ----------------------------------------------------------------------------

    @Test
    fun `measurements inside a rectangle ignore the rest of the photo`() {
        // Left half flat grey, right half a black/white checkerboard.
        val image = image(20, 10) { x, y -> if (x < 10) 128 else if ((x + y) % 2 == 0) 0 else 255 }
        val left = PixelRect(0, 0, 10, 10)
        val right = PixelRect(10, 0, 20, 10)

        // The left half's border pixels touch the checkerboard, but only pixels whose four
        // neighbours are inside the rectangle are used, so it is exactly 0.
        assertEquals(0f, ImageMath.sharpness(image, left), 0f)
        assertEquals(0f, ImageMath.contrast(image, left), 0f)
        assertEquals(0f, ImageMath.clippedHighlights(image, left), 0f)
        assertEquals(0f, ImageMath.clippedShadows(image, left), 0f)

        assertTrue(ImageMath.sharpness(image, right) > 1_000_000f)
        assertEquals(0.5f, ImageMath.contrast(image, right), 1e-6f)
        assertEquals(0.5f, ImageMath.clippedHighlights(image, right), 1e-6f)
        assertEquals(0.5f, ImageMath.clippedShadows(image, right), 1e-6f)
    }

    @Test
    fun `rectangles outside the image are cut to it, empty ones give zero`() {
        val image = image(10, 10) { x, _ -> if (x < 5) 0 else 255 }
        assertEquals(0.5f, ImageMath.clippedShadows(image, PixelRect(-5, -5, 50, 50)), 1e-6f)
        assertEquals(0f, ImageMath.contrast(image, PixelRect(3, 3, 3, 8)), 0f)
        assertEquals(0f, ImageMath.sharpness(image, PixelRect(2, 2, 4, 4)), 0f) // no inner pixels
    }

    // --- sizes and boxes -----------------------------------------------------------------------

    @Test
    fun `analysis size has a longest side of exactly 800`() {
        assertEquals(PixelSize(800, 600), ImageMath.sizeWithLongestSide(4000, 3000, 800))
        assertEquals(PixelSize(600, 800), ImageMath.sizeWithLongestSide(3000, 4000, 800))
        assertEquals(PixelSize(800, 600), ImageMath.sizeWithLongestSide(400, 300, 800)) // enlarges
    }

    @Test
    fun `sizeWithin only ever shrinks`() {
        assertEquals(PixelSize(1000, 500), ImageMath.sizeWithin(1000, 500, 1600))
        assertEquals(PixelSize(1600, 1200), ImageMath.sizeWithin(3200, 2400, 1600))
        assertEquals(PixelSize(1280, 720), ImageMath.sizeWithin(1920, 1080, 1280))
    }

    @Test
    fun `sample size keeps the longest side at least the target`() {
        assertEquals(2, ImageMath.sampleSize(4000, 3000, 1600)) // decodes at 2000 x 1500
        assertEquals(1, ImageMath.sampleSize(1600, 1200, 1600))
        assertEquals(4, ImageMath.sampleSize(9000, 6000, 1600)) // decodes at 2250 x 1500
    }

    @Test
    fun `face boxes become clamped fractions`() {
        val box = ImageMath.fractionBox(-10, -10, 110, 50, 100, 100)
        assertEquals(Box(0f, 0f, 1f, 0.5f), box)
    }

    @Test
    fun `fraction boxes map back to pixels`() {
        assertEquals(PixelRect(200, 150, 600, 450), ImageMath.pixelRect(Box(0.25f, 0.25f, 0.75f, 0.75f), 800, 600))
        assertEquals(PixelRect(0, 0, 800, 600), ImageMath.pixelRect(Box(0f, 0f, 1f, 1f), 800, 600))
    }

    // --- test helpers --------------------------------------------------------------------------

    private fun argb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun image(width: Int, height: Int, valueAt: (x: Int, y: Int) -> Int): LumaImage =
        LumaImage(width, height, IntArray(width * height) { i -> valueAt(i % width, i / width) })

    private fun checkerboard(width: Int, height: Int, square: Int, dark: Int, light: Int): LumaImage =
        image(width, height) { x, y -> if ((x / square + y / square) % 2 == 0) dark else light }

    /** Each pixel becomes the average of the (2 * radius + 1)^2 square around it (edges repeated). */
    private fun boxBlur(source: LumaImage, radius: Int): LumaImage {
        val w = source.width
        val h = source.height
        return image(w, h) { x, y ->
            var sum = 0
            for (dy in -radius..radius) {
                for (dx in -radius..radius) {
                    val sx = (x + dx).coerceIn(0, w - 1)
                    val sy = (y + dy).coerceIn(0, h - 1)
                    sum += source.luma[sy * w + sx]
                }
            }
            Math.round(sum.toFloat() / ((2 * radius + 1) * (2 * radius + 1)))
        }
    }
}
