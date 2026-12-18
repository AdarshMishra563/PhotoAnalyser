package com.datepe.photoanalyzer.scoring

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** A score that runs in straight lines between the given points (x to score), and stays flat beyond the ends. */
class Curve(vararg points: Pair<Float, Float>) {
    private val points = points.sortedBy { it.first }

    init {
        require(this.points.isNotEmpty()) { "A curve needs at least one point" }
    }

    fun at(x: Float): Float {
        if (x <= points.first().first) return points.first().second
        for (i in 1 until points.size) {
            val (x1, y1) = points[i]
            if (x <= x1) {
                val (x0, y0) = points[i - 1]
                return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
            }
        }
        return points.last().second
    }
}

/** A penalty that is 0 at [from], [max] at [to] (either direction), in a straight line between and flat outside. */
internal fun ramp(x: Float, from: Float, to: Float, max: Float): Float {
    if (from == to) return if (x >= to) max else 0f
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * max
}

/** Blends the phone's score with the AI's by [Weights.PHONE_SHARE]. */
internal fun blend(phone: Float, ai: Float): Float = Weights.PHONE_SHARE * phone + (1f - Weights.PHONE_SHARE) * ai

// --- text helpers ----------------------------------------------------------------------------------

/** A 0..1 share as a whole percent, e.g. "12%". */
internal fun pct(share: Float): String {
    val p = (share * 100f).roundToInt()
    return if (p < 1 && share > 0f) "under 1%" else "$p%"
}

/** One decimal place, e.g. "6.8". */
internal fun one(x: Float): String = String.format(Locale.US, "%.1f", x)

/** Rounds to one decimal place. */
internal fun round1(x: Float): Float = (x * 10f).roundToInt() / 10f

/** An angle as a whole number of degrees, without the sign. */
internal fun deg(angle: Float): Int = abs(angle).roundToInt()

internal fun capFirst(s: String): String = s.replaceFirstChar { it.uppercaseChar() }

/** Lower-cases the first letter unless the first word looks like an acronym ("AI", "TV"). */
internal fun lowerFirst(s: String): String =
    if (s.length > 1 && s[1].isUpperCase()) s else s.replaceFirstChar { it.lowercaseChar() }

/** Trimmed, first letter capital, ending in a full stop. */
internal fun sentence(s: String): String {
    val t = s.trim()
    if (t.isEmpty()) return t
    val c = capFirst(t)
    return if (c.last() in ".!?") c else "$c."
}

/** A phrase to go inside a sentence: trimmed, no full stop, first letter small. */
internal fun clause(s: String): String = lowerFirst(s.trim().trimEnd('.', '!', ' '))

/** "a", "a and b", "a, b and c". */
internal fun andList(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

internal fun faces(n: Int): String = when (n) {
    0 -> "no face"
    1 -> "1 face"
    else -> "$n faces"
}

internal fun people(n: Int): String = when (n) {
    0 -> "no one"
    1 -> "1 person"
    else -> "$n people"
}
