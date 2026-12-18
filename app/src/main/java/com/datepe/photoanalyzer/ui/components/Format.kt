package com.datepe.photoanalyzer.ui.components

import java.util.Locale

/** A rating as the UI shows it: always one decimal, with a dot (6.8, 10.0). */
fun Float.oneDecimal(): String = String.format(Locale.US, "%.1f", this)

/** "A", "A and B", "A, B and C". */
fun List<String>.joinedWithAnd(): String = when (size) {
    0 -> ""
    1 -> first()
    else -> dropLast(1).joinToString(", ") + " and " + last()
}
