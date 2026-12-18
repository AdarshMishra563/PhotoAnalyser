package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.Cap
import com.datepe.photoanalyzer.model.Check
import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.model.Measurements
import com.datepe.photoanalyzer.model.PhotoReport

/**
 * Turns the phone's measurements and the AI's observations into the rating and advice.
 *
 * The AI never gives the score. The rating comes from our own weighted rules (Weights.kt); the AI
 * only supplies what the phone can't measure, and where the phone can, its measurement checks or
 * overrides the AI. Steps:
 *  1. Evidence: put the measurements and the AI's observations side by side, reconcile the people count.
 *  2. Factors: score each of the eight factors 0..1, with a sentence on why.
 *  3. Rules: find the caps and blockers.
 *  4. Rating: the share of points earned on the checked factors, on the rating curve, limited by
 *     caps and blockers.
 *  5. Advice and explanation: the fixes as steps that build on each other (each priced by re-running
 *     the rating), strengths and weaknesses, and the checks of the AI.
 */
object Scorer {
    fun score(measurements: Measurements, ai: AiResult): PhotoReport {
        val evidence = Evidence(measurements, ai)
        val scored = Factors.all(evidence)
        val factors = scored.map { it.result }
        val caps = Rules.caps(evidence, factors)
        val blockers = Rules.blockers(evidence)

        val points = Rating.points(factors)
        val rating = Rating.limit(points, caps.map { it.maxRating } + blockers.map { it.maxRating })
        val activeCaps = caps.filter { it.maxRating < points }.sortedBy { it.maxRating }

        val stakes = Advice.stakes(scored, caps, rating)
        val why = Explain.why(
            scored = scored,
            stakes = stakes,
            cappedFactors = activeCaps.map { it.factor }.toSet(),
            blockers = blockers.map { it.reason },
            ai = evidence.ai,
        )

        return PhotoReport(
            rating = rating,
            verdict = Rating.verdict(rating, blockers.isNotEmpty()),
            headline = why.headline,
            factors = factors,
            caps = activeCaps.map { Cap(it.reason, it.maxRating) },
            blockers = blockers.map { it.reason },
            strengths = why.strengths,
            weaknesses = why.weaknesses,
            tips = Advice.tips(scored, caps, blockers.isNotEmpty(), rating),
            checks = checks(evidence, scored),
            face = measurements.mainFace?.box,
            faces = measurements.faces.map { it.box },
            aiUsed = ai is AiResult.Seen,
        )
    }

    /** The bonus: rank 2 or 3 reports of the same person's photos, most likeable first. */
    fun compare(reports: List<PhotoReport>): Comparison = Ranking.compare(reports)

    /** "How we checked the AI": one line per reconciliation, or one line saying there was no AI. */
    private fun checks(e: Evidence, scored: List<Scored>): List<Check> = when (val r = e.aiResult) {
        is AiResult.Seen -> e.checks() + scored.mapNotNull { it.check }
        is AiResult.Blocked -> listOf(
            Check(
                "AI check",
                "The AI's safety filter refused this photo${detail(r.message)}, so it's treated as unsuitable. The phone's measurements were still scored.",
                CheckOutcome.AI_UNAVAILABLE,
            ),
        )
        is AiResult.Unavailable -> listOf(
            Check(
                "AI check",
                "The AI wasn't available${detail(r.reason)}, so the rating uses the phone's measurements only. Background and authenticity weren't checked, and the other factors count for more.",
                CheckOutcome.AI_UNAVAILABLE,
            ),
        )
    }

    private fun detail(text: String): String {
        val t = text.trim().trimEnd('.')
        return if (t.isEmpty()) "" else " (${t.take(80)})"
    }
}
