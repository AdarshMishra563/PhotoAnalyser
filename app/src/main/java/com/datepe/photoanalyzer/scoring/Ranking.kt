package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.RankedPhoto

/**
 * The bonus: rank 2 or 3 photos of the same person, most likeable first.
 * Only the photos are compared (light, framing, eye contact...), never the person's looks.
 */
internal object Ranking {

    fun compare(reports: List<PhotoReport>): Comparison {
        if (reports.isEmpty()) return Comparison(emptyList(), "No photos to compare.")
        val order = reports.indices.sortedWith(
            compareBy<Int> { reports[it].blockers.isNotEmpty() }            // usable photos before blocked ones
                .thenByDescending { reports[it].rating }
                .thenByDescending { facePlusExpression(reports[it]) }      // tie-break: the clearest, most direct face
                .thenBy { reports[it].caps.size }
                .thenBy { it },
        )
        val sorted = order.map { reports[it] }
        val ranked = order.mapIndexed { rank, index -> RankedPhoto(index, reports[index], reason(rank, sorted)) }
        return Comparison(ranked, summary(ranked))
    }

    private fun reason(rank: Int, sorted: List<PhotoReport>): String {
        val me = sorted[rank]
        if (sorted.size == 1) return "The only photo."
        if (me.blockers.isNotEmpty()) return "Don't use it. ${me.blockers.first()}"
        if (rank == 0) {
            val next = sorted[1]
            val leads = leads(me, sorted.drop(1))
            val overNext = gaps(me, next).take(2)
            return when {
                leads.isNotEmpty() -> "Best ${ofThe(sorted.size)}: ${andList(leads.map { bestPhrase(it) })}."
                me.rating == next.rating -> "Level with #2 on rating, and ahead on how clearly your face and expression come across."
                overNext.isNotEmpty() -> "Best ${ofThe(sorted.size)}: ahead of #2 on ${andList(overNext.map { (id, pts) -> "${noun(id)} (+${one(pts)} pts)" })}."
                else -> "Best ${ofThe(sorted.size)} overall, by a small margin on several things."
            }
        }
        val above = sorted[rank - 1]
        val ref = "#$rank"
        val newCap = me.caps.filter { c -> above.caps.none { it.reason == c.reason } }.minByOrNull { it.maxRating }
        // When a cap is named, its own factor isn't repeated as a points gap.
        val capFactor = newCap?.let { cap -> CapRule.entries.firstOrNull { it.reason == cap.reason }?.factor }
        val gaps = gaps(above, me).filter { it.first != capFactor }.take(2)
        val gapText = andList(gaps.map { (id, pts) -> "${noun(id)} (−${one(pts)} pts)" })
        return when {
            newCap != null && gaps.isNotEmpty() ->
                "Behind $ref: capped at ${one(newCap.maxRating)} because ${lowerFirst(newCap.reason)}, and it trails on $gapText."
            newCap != null -> "Behind $ref: capped at ${one(newCap.maxRating)} because ${lowerFirst(newCap.reason)}."
            me.rating == above.rating -> "Level with $ref on rating; ranked after it on how clearly your face and expression come across."
            gaps.isNotEmpty() -> "Behind $ref mainly on $gapText."
            else -> "Just behind $ref (${me.ratingText} vs ${above.ratingText}), with no single big difference."
        }
    }

    private fun summary(ranked: List<RankedPhoto>): String {
        val best = ranked.first()
        val r = best.report
        if (ranked.size == 1) return "Only one photo: ${r.verdict.title.lowercase()} (${r.ratingText}/10)."
        if (r.blockers.isNotEmpty()) return "None of these photos should be used as they are; each one's reasons are below."
        val leads = leads(r, ranked.drop(1).map { it.report })
        val overNext = gaps(r, ranked[1].report).take(2)
        val first = "Lead with photo ${best.index + 1} (${r.ratingText}/10)" + when {
            leads.isNotEmpty() -> ": it has ${andList(leads.map { bestPhrase(it) })}."
            overNext.isNotEmpty() -> ": it's ahead of the next best on ${andList(overNext.map { noun(it.first) })}."
            else -> "."
        }
        val last = ranked.last()
        val second = when {
            last.report.blockers.isNotEmpty() -> "Photo ${last.index + 1} can't be used. ${last.report.blockers.first()}"
            else -> {
                val cap = last.report.caps.firstOrNull { c -> r.caps.none { it.reason == c.reason } }
                val gaps = gaps(r, last.report).take(2)
                when {
                    cap != null -> "Photo ${last.index + 1} is held to ${one(cap.maxRating)} because ${lowerFirst(cap.reason)}."
                    gaps.isNotEmpty() -> "Photo ${last.index + 1} trails most on ${andList(gaps.map { noun(it.first) })}."
                    else -> "The others are close behind."
                }
            }
        }
        return "$first $second"
    }

    /** Factors where [best] beats every other photo by at least the minimum gap, biggest lead first (at most 2). */
    private fun leads(best: PhotoReport, others: List<PhotoReport>): List<FactorId> =
        FactorId.entries.mapNotNull { id ->
            val mine = points(best, id) ?: return@mapNotNull null
            val theirs = others.mapNotNull { points(it, id) }
            if (theirs.size < others.size || theirs.isEmpty()) null else id to (mine - theirs.max())
        }.filter { it.second >= Reporting.COMPARE_MIN_GAP }.sortedByDescending { it.second }.take(2).map { it.first }

    /** Factors where [ahead] earned more rating points than [behind], biggest gap first. */
    private fun gaps(ahead: PhotoReport, behind: PhotoReport): List<Pair<FactorId, Float>> =
        FactorId.entries.mapNotNull { id ->
            val a = points(ahead, id) ?: return@mapNotNull null
            val b = points(behind, id) ?: return@mapNotNull null
            id to (a - b)
        }.filter { it.second >= Reporting.COMPARE_MIN_GAP }.sortedByDescending { it.second }

    /** What a factor added to the rating (out of 10), or null when it wasn't checked. */
    private fun points(r: PhotoReport, id: FactorId): Float? {
        val f = r.factors.firstOrNull { it.id == id } ?: return null
        if (f.notChecked) return null
        val possible = r.factors.filter { !it.notChecked }.sumOf { it.weight }
        return if (possible == 0) null else 10f * f.weight * f.score / possible
    }

    private fun facePlusExpression(r: PhotoReport): Float =
        (points(r, FactorId.FACE) ?: 0f) + (points(r, FactorId.EXPRESSION) ?: 0f)

    private fun ofThe(n: Int): String = when (n) {
        2 -> "of the two"
        3 -> "of the three"
        else -> "of all $n"
    }

    private fun bestPhrase(id: FactorId): String = when (id) {
        FactorId.FACE -> "the clearest view of your face"
        FactorId.LIGHTING -> "the best light"
        FactorId.SHARPNESS -> "the sharpest focus"
        FactorId.EXPRESSION -> "the clearest eye contact"
        FactorId.FRAMING -> "the best framing"
        FactorId.BACKGROUND -> "the cleanest background"
        FactorId.SOLO -> "the clearest view of just you"
        FactorId.AUTHENTICITY -> "the most natural look"
    }

    private fun noun(id: FactorId): String = when (id) {
        FactorId.FACE -> "face visibility"
        FactorId.LIGHTING -> "lighting"
        FactorId.SHARPNESS -> "sharpness"
        FactorId.EXPRESSION -> "expression"
        FactorId.FRAMING -> "framing"
        FactorId.BACKGROUND -> "background"
        FactorId.SOLO -> "being solo"
        FactorId.AUTHENTICITY -> "authenticity"
    }
}
