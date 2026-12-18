package com.datepe.photoanalyzer.scoring

import com.datepe.photoanalyzer.model.CheckOutcome
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.Source

/**
 * The plain-text report the app shares (the assignment's "sample report"). Plain lines, no table
 * alignment, so it reads the same in a chat app, an email or a text file.
 */
object ReportText {
    const val FAIRNESS = "Rates the photo's quality and presentation, never your looks; faces are detected, never identified."

    fun single(report: PhotoReport): String = buildString {
        appendLine("DatePe profile photo report")
        appendLine()
        appendReport(report)
        appendLine()
        append(FAIRNESS)
    }

    fun comparison(comparison: Comparison): String = buildString {
        val n = comparison.ranked.size
        appendLine("DatePe profile photo comparison ($n ${if (n == 1) "photo" else "photos"}, most likeable first)")
        appendLine()
        appendLine(comparison.summary)
        appendLine()
        comparison.ranked.forEachIndexed { rank, photo ->
            val r = photo.report
            appendLine("#${rank + 1}  Photo ${photo.index + 1}: ${r.ratingText}/10, ${r.verdict.title}")
            appendLine("    ${photo.reason}")
        }
        comparison.ranked.forEachIndexed { rank, photo ->
            appendLine()
            appendLine("---------------------------------------------")
            appendLine("Photo ${photo.index + 1} (ranked #${rank + 1})")
            appendLine()
            appendReport(photo.report)
        }
        appendLine()
        append(FAIRNESS)
    }

    private fun StringBuilder.appendReport(r: PhotoReport) {
        appendLine("${r.verdict.title}: ${r.ratingText}/10")
        appendLine(r.headline)

        if (r.blockers.isNotEmpty()) {
            appendLine()
            appendLine("Why it can't be used")
            r.blockers.forEach { appendLine("- $it") }
        }

        if (r.strengths.isNotEmpty() || r.weaknesses.isNotEmpty()) {
            appendLine()
            appendLine("Why this rating")
            if (r.strengths.isNotEmpty()) {
                appendLine("What works:")
                r.strengths.forEach { appendLine("+ $it") }
            }
            if (r.weaknesses.isNotEmpty()) {
                appendLine("What holds it back:")
                r.weaknesses.forEach { appendLine("- $it") }
            }
        }

        if (r.caps.isNotEmpty()) {
            appendLine()
            appendLine("Limits on the rating")
            r.caps.forEach { appendLine("- ${it.reason}: at most ${one(it.maxRating)}/10") }
        }

        appendLine()
        if (r.tips.isNotEmpty()) {
            appendLine("How to raise it (in order: each step builds on the ones before)")
            r.tips.forEachIndexed { i, t ->
                val from = if (i == 0) r.rating else r.tips[i - 1].ratingAfter
                appendLine("${i + 1}. ${t.title}: ${one(from)} → ${one(t.ratingAfter)} (+${one(t.gain)})")
                appendLine("   ${t.detail}")
            }
        } else if (r.blockers.isNotEmpty()) {
            appendLine("How to fix it: choose a different photo; the reasons above can't be fixed by editing.")
        } else {
            appendLine("How to raise it: nothing big to fix.")
        }

        appendLine()
        appendLine("Score by factor (points earned / points possible)")
        r.factors.forEach { f ->
            if (f.notChecked) {
                appendLine("- ${f.label}: not checked (worth ${f.weight}). ${f.finding}")
            } else {
                appendLine("- ${f.label}: ${one(f.weight * f.score)}/${f.weight} (${sourceWords(f.source)}). ${f.finding}")
            }
        }
        val checked = r.factors.filter { !it.notChecked }
        val possible = checked.sumOf { it.weight }
        val earned = checked.map { it.weight * it.score }.sum()
        val points = Rating.points(r.factors)
        val made = "Rating: ${one(earned)} of $possible points = ${one(points)}/10 on the rating curve"
        appendLine(if (round1(points) > r.rating) "$made, limited to ${r.ratingText} by the rules above." else "$made.")

        if (r.checks.isNotEmpty()) {
            appendLine()
            appendLine("How we checked the AI")
            r.checks.forEach { appendLine("- ${it.title} (${outcomeWords(it.outcome)}): ${it.detail}") }
        }
    }

    private fun sourceWords(s: Source): String = when (s) {
        Source.PHONE -> "measured on the phone"
        Source.AI -> "from the AI"
        Source.PHONE_AND_AI -> "phone + AI"
    }

    private fun outcomeWords(o: CheckOutcome): String = when (o) {
        CheckOutcome.AGREED -> "agreed"
        CheckOutcome.PHONE_OVERRODE_AI -> "phone overrode the AI"
        CheckOutcome.AI_FILLED_GAP -> "AI filled a gap"
        CheckOutcome.AI_UNAVAILABLE -> "no AI"
    }
}
