package com.datepe.photoanalyzer.ui.result

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.FactorId
import com.datepe.photoanalyzer.model.FactorResult
import com.datepe.photoanalyzer.ui.components.SectionHeading
import com.datepe.photoanalyzer.ui.components.rememberReducedMotion
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes
import kotlin.math.roundToInt

/**
 * All eight parts of the score in one panel. Each row shows its points and a bar; tap to read what was found
 * and where the score came from. The bars fill once, the first time the panel scrolls into view.
 * [highlighted] is the part the tip being tried would improve.
 */
@Composable
fun FactorBreakdown(factors: List<FactorResult>, highlighted: FactorId?, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    var revealed by rememberSaveable { mutableStateOf(reduced) }
    var expanded by rememberSaveable { mutableStateOf(emptyList<String>()) } // FactorId names, saveable as strings
    val screenHeightPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    Column(modifier.fillMaxWidth()) {
        SectionHeading("How each part scored", hint = "Tap a part to see what was found.")
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    if (!revealed && coordinates.positionInWindow().y < screenHeightPx * 0.9f) revealed = true
                }
                .clip(AppShapes.Panel)
                .background(AppColors.Card)
                .border(1.dp, AppColors.Hairline, AppShapes.Panel),
        ) {
            factors.forEachIndexed { index, factor ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                val isOpen = factor.id.name in expanded
                FactorRow(
                    factor = factor,
                    order = index,
                    revealed = revealed,
                    expanded = isOpen,
                    highlighted = factor.id == highlighted,
                    onToggle = { expanded = if (isOpen) expanded - factor.id.name else expanded + factor.id.name },
                )
            }
        }
    }
}

@Composable
private fun FactorRow(
    factor: FactorResult,
    order: Int,
    revealed: Boolean,
    expanded: Boolean,
    highlighted: Boolean,
    onToggle: () -> Unit,
) {
    val reduced = rememberReducedMotion()
    val points = (factor.score * factor.weight).roundToInt()
    val fill by animateFloatAsState(
        targetValue = if (revealed && !factor.notChecked) factor.score.coerceIn(0f, 1f) else 0f,
        animationSpec = if (reduced) snap() else tween(700, delayMillis = 70 * order, easing = FastOutSlowInEasing),
        label = "factorBar",
    )
    val background by animateColorAsState(if (highlighted) AppColors.BrandTint else Color.Transparent, tween(220), label = "factorBg")
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "factorArrow")
    val dim = factor.notChecked

    Column(
        Modifier
            .fillMaxWidth()
            .background(background)
            .clickable(role = Role.Button, onClickLabel = if (expanded) "Hide details" else "Show details", onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(factor.id.icon, contentDescription = null, tint = if (dim) AppColors.InkFaint else AppColors.InkSoft, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = factor.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (dim) AppColors.InkSoft else AppColors.Ink,
            )
            if (highlighted) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "This fix",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.BrandDeep,
                    modifier = Modifier
                        .background(AppColors.Card, AppShapes.Pill)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (dim) "Not checked" else "$points / ${factor.weight}",
                style = MaterialTheme.typography.labelMedium,
                color = if (dim) AppColors.InkSoft else AppColors.Ink,
            )
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = AppColors.InkSoft,
                modifier = Modifier.padding(start = 6.dp).size(20.dp).rotate(arrow),
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(AppShapes.Pill)
                .background(AppColors.Hairline),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fill)
                    .fillMaxHeight()
                    .clip(AppShapes.Pill)
                    .background(scoreColor(factor.score)),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.padding(top = 12.dp)) {
                if (dim) {
                    Text(
                        text = "Not checked because the AI wasn't available. The rating was worked out from the other parts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.InkSoft,
                    )
                } else {
                    Text(factor.finding, style = MaterialTheme.typography.bodyMedium, color = AppColors.Ink)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceTag(factor.source.tag)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$points of ${factor.weight} points, ${factor.source.howChecked}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.InkSoft,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceTag(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = AppColors.InkSoft,
        modifier = Modifier
            .border(1.dp, AppColors.Ink.copy(alpha = 0.16f), AppShapes.Tag)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
