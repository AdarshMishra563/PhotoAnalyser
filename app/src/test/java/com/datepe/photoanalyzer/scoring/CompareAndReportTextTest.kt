package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CompareAndReportTextTest {

    private val strong = Scorer.score(photo(), seen())
    private val sunglasses = Scorer.score(photo(), seen(ai(sunglasses = true, eyeContact = EyeContact.NOT_VISIBLE)))
    private val dimAndBusy = Scorer.score(
        photo(faces = listOf(face(yaw = 18f))),
        seen(ai(lighting = Lighting.OK, lightingNote = "Dim indoor light", background = Background.BUSY, eyeContact = EyeContact.PARTLY)),
    )

    @Test
    fun compareOrdersMostLikeableFirstAndKeepsIndices() {
        val c = Scorer.compare(listOf(sunglasses, strong, dimAndBusy))
        assertEquals(listOf(1, 2, 0), c.ranked.map { it.index })
        val ratings = c.ranked.map { it.report.rating }
        assertEquals(ratings.sortedDescending(), ratings)
        assertTrue(c.ranked[0].reason, c.ranked[0].reason.startsWith("Best of the three"))
        assertTrue(c.ranked[1].reason, c.ranked[1].reason.startsWith("Behind #1"))
        assertTrue(c.ranked[2].reason, c.ranked[2].reason.contains("capped at 6.5"))
        assertTrue(c.summary, c.summary.startsWith("Lead with photo 2"))
    }

    @Test
    fun blockedPhotosRankLast() {
        val noFace = Scorer.score(photo(faces = emptyList()), unavailable)
        val c = Scorer.compare(listOf(noFace, dimAndBusy))
        assertEquals(listOf(1, 0), c.ranked.map { it.index })
        assertTrue(c.ranked[1].reason.startsWith("Don't use it."))
    }

    @Test
    fun tiesKeepTheInputOrder() {
        val c = Scorer.compare(listOf(strong, strong))
        assertEquals(listOf(0, 1), c.ranked.map { it.index })
    }

    @Test
    fun singleReportHasTheEssentials() {
        val text = ReportText.single(sunglasses)
        assertTrue(text.contains("${sunglasses.ratingText}/10"))
        assertTrue(text.contains(Verdict.COULD_BE_BETTER.title))
        assertTrue(text.contains(sunglasses.headline))
        assertTrue(text.contains("Take off the sunglasses"))
        assertTrue(text.contains("How we checked the AI"))
        assertTrue(text.contains("at most 6.5/10"))
        assertTrue(text.endsWith(ReportText.FAIRNESS))
    }

    @Test
    fun comparisonReportListsEveryPhoto() {
        val c = Scorer.compare(listOf(sunglasses, strong, dimAndBusy))
        val text = ReportText.comparison(c)
        assertTrue(text.contains(c.summary))
        c.ranked.forEach { assertTrue(text.contains("Photo ${it.index + 1} (ranked #")) }
        assertTrue(text.endsWith(ReportText.FAIRNESS))
    }

    /** Writes example reports to app/build/sample-reports/ so they can be read and pasted. */
    @Test
    fun writeSampleReports() {
        val dir = File("build/sample-reports").apply { mkdirs() }
        val group = Scorer.score(ScorerTest.groupPhoto(), seen(ScorerTest.groupAi()))
        val mediocre = Scorer.score(ScorerTest.mediocrePhoto(), seen(ScorerTest.mediocreAi()))
        File(dir, "strong.txt").writeText(ReportText.single(strong))
        File(dir, "five-to-eight.txt").writeText(ReportText.single(group))
        File(dir, "sunglasses.txt").writeText(ReportText.single(mediocre))
        File(dir, "no-ai.txt").writeText(ReportText.single(Scorer.score(photo(), unavailable)))
        File(dir, "comparison.txt").writeText(ReportText.comparison(Scorer.compare(listOf(sunglasses, strong, dimAndBusy))))
    }
}
