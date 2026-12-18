package com.datepe.photoanalyzer.ui.result

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Check
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/**
 * "How we checked the AI": where the phone's own measurements and the AI agreed or not. Closed by default;
 * it is for the curious. When the AI was not used, a note says so plainly and stays visible.
 */
@Composable
fun ChecksSection(report: PhotoReport, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val arrow by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "checksArrow")
    val hasChecks = report.checks.isNotEmpty()

    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(color = AppColors.Hairline)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = hasChecks,
                    role = Role.Button,
                    onClickLabel = if (open) "Hide the checks" else "Show the checks",
                ) { open = !open }
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "How we checked the AI",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.Ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Where your phone's measurements and the AI agreed, and where they didn't.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.InkSoft,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (hasChecks) {
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = AppColors.Ink,
                    modifier = Modifier.padding(start = 12.dp).size(24.dp).rotate(arrow),
                )
            }
        }
        if (!report.aiUsed) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .background(AppColors.FairTint, AppShapes.Block)
                    .padding(14.dp),
            ) {
                Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = AppColors.Fair, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(notCheckedSentence(report), style = MaterialTheme.typography.bodyMedium, color = AppColors.Ink)
            }
        }
        AnimatedVisibility(
            visible = open && hasChecks,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.padding(bottom = 8.dp)) {
                report.checks.forEach { CheckRow(it) }
            }
        }
    }
}

@Composable
private fun CheckRow(check: Check) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Icon(
            check.outcome.icon,
            contentDescription = null, // the outcome is written out below
            tint = check.outcome.color,
            modifier = Modifier.padding(top = 1.dp).size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(check.title, style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
            Spacer(Modifier.height(2.dp))
            Text(check.detail, style = MaterialTheme.typography.bodyMedium, color = AppColors.InkSoft)
            Spacer(Modifier.height(4.dp))
            Text(check.outcome.label, style = MaterialTheme.typography.labelSmall, color = check.outcome.color)
        }
    }
}
