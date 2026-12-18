package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.AiObservations
import com.datepe.photoanalyzer.model.FactorId

/**
 * "Why this rating": strengths, weaknesses and the one-line headline.
 * They come from the factor results first; the AI's own strengths/problems are added after as
 * supporting detail. The AI's text never changes the score.
 */
internal object Explain {

    class Why(val strengths: List<String>, val weaknesses: List<String>, val headline: String)

    fun why(
        scored: List<Scored>,
        stakes: Map<FactorId, Float>,
        cappedFactors: Set<FactorId>,
        blockers: List<String>,
        ai: AiObservations?,
    ): Why {
        val checked = scored.filter { !it.result.notChecked }
        val byStake = compareByDescending<Scored> { stakes[it.id] ?: 0f }.thenByDescending { it.result.weight * (1f - it.result.score) }

        // Strong: scored well with nothing wrong (a 0.8 with a turned head is not "what works").
        val strong = checked
            .filter { it.result.score >= Reporting.STRENGTH_FROM && it.problem == null }
            .sortedByDescending { it.result.weight * it.result.score }

        // Weak: scored badly, caused a cap, or has a real problem and isn't a strength.
        // Ordered by what fixing it would add to the rating, so a capping problem comes first.
        val weak = checked
            .filter {
                it.result.score <= Reporting.WEAKNESS_UP_TO || it.id in cappedFactors ||
                    (it.result.score < Reporting.STRENGTH_FROM && it.problem != null)
            }
            .sortedWith(byStake)

        return Why(
            strengths = merge(strong.map { it.result.finding }, ai?.strengths.orEmpty()),
            weaknesses = merge(weak.map { it.result.finding }, ai?.problems.orEmpty()),
            headline = headline(blockers, strong, weak),
        )
    }

    private fun headline(blockers: List<String>, strong: List<Scored>, weak: List<Scored>): String {
        if (blockers.isNotEmpty()) return blockers.first()
        val goods = strong.take(2).map { strengthPhrase(it.id) }
        val bad = weak.firstOrNull()?.let { it.problem ?: "the ${it.result.label.lowercase()} could be better" }
        return when {
            goods.isNotEmpty() && bad != null -> "${capFirst(andList(goods))}, but $bad."
            goods.isNotEmpty() -> "${capFirst(andList(goods))}: a strong main photo."
            bad != null -> "Held back mainly because $bad."
            else -> "A fair photo with no big strengths or problems."
        }
    }

    /** What a factor does well, as a short phrase about the photo (never about the person's looks). */
    fun strengthPhrase(id: FactorId): String = when (id) {
        FactorId.FACE -> "a clear view of your face"
        FactorId.LIGHTING -> "good light"
        FactorId.SHARPNESS -> "sharp focus"
        FactorId.EXPRESSION -> "an easy, direct look"
        FactorId.FRAMING -> "good framing"
        FactorId.BACKGROUND -> "a clean background"
        FactorId.SOLO -> "just you in the shot"
        FactorId.AUTHENTICITY -> "a natural, unedited look"
    }

    /**
     * Our points first, then the AI's, skipping repeats and anything about the person's looks
     * (the AI is told never to comment on looks; this is a backstop).
     */
    private fun merge(own: List<String>, fromAi: List<String>): List<String> {
        val out = own.take(Reporting.MAX_POINTS).toMutableList()
        for (raw in fromAi) {
            if (out.size >= Reporting.MAX_POINTS) break
            val s = sentence(raw)
            if (s.isEmpty() || LOOKS_WORDS.containsMatchIn(s)) continue
            if (out.any { similar(it, s) }) continue
            out += s
        }
        return out
    }

    private val LOOKS_WORDS = Regex(
        "\\b(attractive|unattractive|handsome|beautiful|gorgeous|cute|ugly|sexy|good-looking|fat|overweight|skinny|chubby|wrinkles?|acne|complexion|skin tone)\\b",
        RegexOption.IGNORE_CASE,
    )

    private fun similar(a: String, b: String): Boolean {
        val x = normalise(a)
        val y = normalise(b)
        return x == y || x.contains(y) || y.contains(x)
    }

    private fun normalise(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9 ]"), "").replace(Regex("\\s+"), " ").trim()
}
