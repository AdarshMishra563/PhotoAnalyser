package com.datepe.photoanalyzer.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Cap
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.ui.components.IconLine
import com.datepe.photoanalyzer.ui.components.SectionHeading
import com.datepe.photoanalyzer.ui.components.SubHeading
import com.datepe.photoanalyzer.ui.components.joinedWithAnd
import com.datepe.photoanalyzer.ui.components.oneDecimal
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/** Reasons the photo must not be used. Solid red, white text: the one block on the screen nobody can miss. */
@Composable
fun BlockersBlock(blockers: List<String>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(AppColors.Poor, AppShapes.Block)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Report, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = "This photo can't go on your profile",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.semantics { heading() },
            )
        }
        Spacer(Modifier.height(8.dp))
        blockers.forEach { IconLine(Icons.Rounded.Remove, Color.White, it, textColor = Color.White) }
        Spacer(Modifier.height(6.dp))
        Text("Choose a different photo for your profile.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
    }
}

/** A short line under the rating when the AI could not be reached, so the number is never mistaken for the full check. */
@Composable
fun PhoneOnlyNote(modifier: Modifier = Modifier) {
    IconLine(
        icon = Icons.Rounded.Smartphone,
        iconTint = AppColors.InkSoft,
        text = "Checked on your phone only. The AI wasn't available, so some parts weren't rated.",
        textColor = AppColors.InkSoft,
        modifier = modifier,
    )
}

/** "Why it's a 6.8": the limits that capped it, what works, what doesn't. */
@Composable
fun WhySection(report: PhotoReport, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        SectionHeading("Why it's a ${report.ratingText}")
        if (report.caps.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SubHeading("Held back by")
            Spacer(Modifier.height(4.dp))
            report.caps.forEach { CapLine(it) }
        }
        if (report.strengths.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SubHeading("What works")
            Spacer(Modifier.height(4.dp))
            report.strengths.forEach { IconLine(Icons.Rounded.Check, AppColors.Good, it) }
        }
        if (report.weaknesses.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SubHeading("What doesn't")
            Spacer(Modifier.height(4.dp))
            report.weaknesses.forEach { IconLine(Icons.Rounded.Remove, AppColors.Fair, it) }
        }
    }
}

/** A cap: the reason, and the highest rating it allows. */
@Composable
private fun CapLine(cap: Cap) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Icon(
            Icons.Rounded.VerticalAlignTop,
            contentDescription = null,
            tint = AppColors.Fair,
            modifier = Modifier.padding(top = 2.dp).size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(cap.reason, style = MaterialTheme.typography.bodyMedium, color = AppColors.Ink, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            text = "Max ${cap.maxRating.oneDecimal()}",
            style = MaterialTheme.typography.labelMedium,
            color = AppColors.Fair,
            modifier = Modifier
                .background(AppColors.FairTint, AppShapes.Tag)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** The parts that could not be rated, for the note in "How we checked the AI". */
fun notCheckedSentence(report: PhotoReport): String {
    val skipped = report.factors.filter { it.notChecked }.map { it.label }
    val base = "The AI wasn't available, so this rating comes from the checks on your phone only."
    return when (skipped.size) {
        0 -> base
        1 -> "$base ${skipped.first()} wasn't checked."
        else -> "$base ${skipped.joinedWithAnd()} weren't checked."
    }
}
