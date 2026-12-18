package com.datepe.photoanalyzer.ui.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import com.datepe.photoanalyzer.model.Box
import com.datepe.photoanalyzer.model.Cap
import com.datepe.photoanalyzer.model.Check
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.FactorResult
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.RankedPhoto
import com.datepe.photoanalyzer.model.Source
import com.datepe.photoanalyzer.model.Tip
import com.datepe.photoanalyzer.model.Verdict
import com.datepe.photoanalyzer.ui.Step
import com.datepe.photoanalyzer.ui.UiState
import com.datepe.photoanalyzer.ui.analyzing.AnalyzingScreen
import com.datepe.photoanalyzer.ui.compare.CompareScreen
import com.datepe.photoanalyzer.ui.failed.FailedScreen
import com.datepe.photoanalyzer.ui.home.HomeScreen
import com.datepe.photoanalyzer.ui.result.ResultScreen
import com.datepe.photoanalyzer.ui.theme.AppTheme

/**
 * Realistic sample results, so every screen can be reviewed in Android Studio's preview without a phone,
 * the backend or the scoring code.
 */
object FakeData {
    /** Where the drawn "face" sits in the fake photos, as fractions (like the real analysis). */
    val faceBox = Box(left = 0.37f, top = 0.2f, right = 0.63f, bottom = 0.45f)
    val secondFace = Box(left = 0.72f, top = 0.3f, right = 0.86f, bottom = 0.44f)

    /** A stand-in photo: a gradient background with a simple head and shoulders where [face] says. */
    fun photo(
        width: Int = 900,
        height: Int = 1200,
        top: Int = 0xFF9CB7C9.toInt(),
        bottom: Int = 0xFF5D6E7A.toInt(),
        face: Box = faceBox,
        extraFace: Box? = null,
    ): ImageBitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        fun person(box: Box) {
            val w = box.width * width
            paint.color = 0xFF2F3A56.toInt() // shirt
            canvas.drawOval(RectF(box.left * width - w * 0.55f, box.bottom * height + w * 0.1f, box.right * width + w * 0.55f, box.bottom * height + w * 2.4f), paint)
            paint.color = 0xFFC99A7C.toInt() // face
            canvas.drawOval(RectF(box.left * width, box.top * height, box.right * width, box.bottom * height), paint)
            paint.color = 0xFF3B2A22.toInt() // hair
            canvas.drawArc(RectF(box.left * width, box.top * height - w * 0.06f, box.right * width, box.top * height + w * 0.5f), 180f, 180f, true, paint)
        }
        person(face)
        extraFace?.let(::person)
        return bitmap.asImageBitmap()
    }

    private fun factors(
        face: Float = 0.85f, lighting: Float = 0.55f, sharpness: Float = 0.9f, expression: Float = 0.8f,
        framing: Float = 0.5f, background: Float = 0.3f, solo: Float = 1f, authenticity: Float = 0.9f,
        aiChecked: Boolean = true,
    ) = listOf(
        FactorResult(FactorId.FACE, "Face", 20, face, Source.PHONE_AND_AI, "Your face is clear and fills a good share of the photo."),
        FactorResult(FactorId.LIGHTING, "Lighting", 15, lighting, Source.PHONE_AND_AI, "Light comes from above, leaving shadows under your eyes."),
        FactorResult(FactorId.SHARPNESS, "Sharpness", 10, sharpness, Source.PHONE, "Sharp where it matters: your eyes are in focus."),
        FactorResult(FactorId.EXPRESSION, "Expression", 15, expression, Source.AI, "A relaxed, warm smile.", notChecked = !aiChecked),
        FactorResult(FactorId.FRAMING, "Framing", 10, framing, Source.PHONE, "Your eyes sit low, with a lot of empty space above your head."),
        FactorResult(FactorId.BACKGROUND, "Background", 10, background, Source.AI, "A busy street behind you pulls attention away from you.", notChecked = !aiChecked),
        FactorResult(FactorId.SOLO, "Just you", 10, solo, Source.PHONE_AND_AI, "Only you in the photo, so nobody wonders which one is you."),
        FactorResult(FactorId.AUTHENTICITY, "Looks real", 10, authenticity, Source.AI, "Natural colours, no heavy filter.", notChecked = !aiChecked),
    )

    val goodReport = PhotoReport(
        rating = 6.8f,
        verdict = Verdict.COULD_BE_BETTER,
        headline = "Clear and warm, but the busy street behind you pulls focus.",
        factors = factors(),
        caps = emptyList(),
        blockers = emptyList(),
        strengths = listOf(
            "Your face is clear and in sharp focus.",
            "A relaxed smile with eye contact.",
            "Only you in the photo.",
        ),
        weaknesses = listOf(
            "The street behind you is busy.",
            "Overhead light leaves shadows under your eyes.",
            "Too much empty space above your head.",
        ),
        tips = listOf(
            Tip(FactorId.BACKGROUND, "Stand against a plain wall", "A plain wall or open sky keeps the eye on you. Step a few metres aside and shoot again.", ratingAfter = 7.6f, gain = 0.8f),
            Tip(FactorId.LIGHTING, "Face a window", "Soft daylight from the front fills the shadows under your eyes. Avoid the midday sun overhead.", ratingAfter = 7.4f, gain = 0.6f),
            Tip(FactorId.FRAMING, "Crop a little off the top", "Bring your eyes up to about a third of the way down. Crop from the top, not the sides.", ratingAfter = 7.3f, gain = 0.5f),
        ),
        checks = listOf(
            Check("Face size", "Your phone measured your face at 9% of the photo and the AI saw a clear face.", CheckOutcome.AGREED),
            Check("Lighting", "The AI called the light good, but your phone found dark patches under your eyes, so its reading was used.", CheckOutcome.PHONE_OVERRODE_AI),
            Check("Background", "Your phone can't judge clutter, so this comes from the AI alone.", CheckOutcome.AI_FILLED_GAP),
        ),
        face = faceBox,
        faces = listOf(faceBox),
        aiUsed = true,
    )

    val blockedReport = goodReport.copy(
        rating = 2.1f,
        verdict = Verdict.DONT_USE,
        headline = "A phone number is readable in the corner, so this photo can't be used.",
        caps = listOf(Cap("Contact details can't appear on a profile", 3.0f)),
        blockers = listOf("Readable contact details: a phone number is visible on the sign behind you."),
        tips = emptyList(),
    )

    val phoneOnlyReport = goodReport.copy(
        rating = 5.9f,
        headline = "Sharp and well lit, but sunglasses hide your eyes.",
        factors = factors(face = 0.5f, lighting = 0.8f, aiChecked = false),
        caps = listOf(Cap("Sunglasses hide your eyes", 6.0f)),
        strengths = listOf("Even, soft light on your face.", "Sharp focus."),
        weaknesses = listOf("Sunglasses hide your eyes.", "Someone else is partly in the frame."),
        tips = listOf(
            Tip(FactorId.FACE, "Take the sunglasses off", "Matches want to see your eyes. Keep everything else the same.", ratingAfter = 7.5f, gain = 1.6f),
        ),
        checks = listOf(
            Check("Background", "Not checked: the AI wasn't available.", CheckOutcome.AI_UNAVAILABLE),
        ),
        face = faceBox,
        faces = listOf(faceBox, secondFace),
        aiUsed = false,
    )

    val photos: List<ImageBitmap>
        get() = listOf(
            photo(),
            photo(top = 0xFFE8C9A8.toInt(), bottom = 0xFFB0846A.toInt(), face = Box(0.3f, 0.32f, 0.52f, 0.54f)),
            photo(width = 1200, height = 900, top = 0xFFB9D4B5.toInt(), bottom = 0xFF61805D.toInt(), face = Box(0.42f, 0.18f, 0.58f, 0.42f)),
        )

    val comparison = Comparison(
        ranked = listOf(
            RankedPhoto(2, goodReport.copy(rating = 7.9f, verdict = Verdict.USE_IT, headline = "Bright, sharp and friendly."), "Best light and the clearest eye contact of the three."),
            RankedPhoto(0, goodReport, "Warm smile, but the busy street pulls focus."),
            RankedPhoto(1, phoneOnlyReport, "Sunglasses hide your eyes, which holds it to 6 at most."),
        ),
        summary = "Lead with the garden photo: it has the best light and you look straight at the camera.",
    )
}

private const val PAGE = 0xFFFFF7F9

@Preview(name = "Home", widthDp = 360, heightDp = 800, showBackground = true, backgroundColor = PAGE)
@Composable
private fun HomePreview() = AppTheme { HomeScreen(onCheckPhoto = {}, onCompare = {}) }

@Preview(name = "Analyzing, one photo", widthDp = 360, heightDp = 800, showBackground = true, backgroundColor = PAGE)
@Composable
private fun AnalyzingOnePreview() = AppTheme {
    AnalyzingScreen(UiState.Analyzing(listOf(FakeData.photo()), current = 0, step = Step.LIGHT), onCancel = {})
}

@Preview(name = "Analyzing, three photos", widthDp = 360, heightDp = 800, showBackground = true, backgroundColor = PAGE)
@Composable
private fun AnalyzingManyPreview() = AppTheme {
    AnalyzingScreen(UiState.Analyzing(FakeData.photos, current = 1, step = Step.AI), onCancel = {})
}

@Preview(name = "Result", widthDp = 360, heightDp = 2600, showBackground = true, backgroundColor = PAGE)
@Composable
private fun ResultPreview() = AppTheme {
    ResultScreen(FakeData.photo(), FakeData.goodReport, onShare = {}, onStartOver = {}, onCheckAnother = {})
}

@Preview(name = "Result, don't use", widthDp = 360, heightDp = 1800, showBackground = true, backgroundColor = PAGE)
@Composable
private fun ResultBlockedPreview() = AppTheme {
    ResultScreen(FakeData.photo(), FakeData.blockedReport, onShare = {}, onStartOver = {}, onCheckAnother = {})
}

@Preview(name = "Result, phone only", widthDp = 360, heightDp = 2400, showBackground = true, backgroundColor = PAGE)
@Composable
private fun ResultPhoneOnlyPreview() = AppTheme {
    ResultScreen(
        FakeData.photo(extraFace = FakeData.secondFace),
        FakeData.phoneOnlyReport,
        onShare = {},
        onStartOver = {},
        onCheckAnother = {},
    )
}

@Preview(name = "Ranking", widthDp = 360, heightDp = 1100, showBackground = true, backgroundColor = PAGE)
@Composable
private fun RankingPreview() = AppTheme {
    CompareScreen(FakeData.photos, FakeData.comparison, openPosition = null, onOpen = {}, onBackToRanking = {}, onShare = {}, onStartOver = {})
}

@Preview(name = "Ranked report", widthDp = 360, heightDp = 800, showBackground = true, backgroundColor = PAGE)
@Composable
private fun RankedReportPreview() = AppTheme {
    CompareScreen(FakeData.photos, FakeData.comparison, openPosition = 1, onOpen = {}, onBackToRanking = {}, onShare = {}, onStartOver = {})
}

@Preview(name = "Failed", widthDp = 360, heightDp = 800, showBackground = true, backgroundColor = PAGE)
@Composable
private fun FailedPreview() = AppTheme {
    FailedScreen("The photo couldn't be read. Try a JPEG or PNG from your gallery.", onTryAgain = {})
}
