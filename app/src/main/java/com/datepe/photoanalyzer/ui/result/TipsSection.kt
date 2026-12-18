package com.datepe.photoanalyzer.ui.result

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Tip
import com.datepe.photoanalyzer.ui.components.SectionHeading
import com.datepe.photoanalyzer.ui.components.oneDecimal
import com.datepe.photoanalyzer.ui.components.pressScale
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/**
 * "How to get to 8.1": the fixes as numbered steps, each building on the ones before. Each one is a
 * switch: tap it to see the rating after that step. The heading names where the last step lands.
 */
@Composable
fun TipsSection(tips: List<Tip>, previewTip: Tip?, onTipClick: (Tip) -> Unit, modifier: Modifier = Modifier) {
    if (tips.isEmpty()) return
    val best = tips.maxOf { it.ratingAfter }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeading(
            title = "How to get to ${best.oneDecimal()}",
            hint = "Each step builds on the one before. Tap a step to see where it takes your rating.",
            modifier = Modifier.padding(bottom = 6.dp),
        )
        tips.forEachIndexed { i, tip ->
            TipCard(step = i + 1, tip = tip, selected = tip == previewTip, onClick = { onTipClick(tip) })
        }
    }
}

@Composable
private fun TipCard(step: Int, tip: Tip, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val background by animateColorAsState(if (selected) AppColors.BrandTint else AppColors.Card, tween(200), label = "tipBg")
    val border by animateColorAsState(if (selected) AppColors.Brand else AppColors.Hairline, tween(200), label = "tipBorder")
    Row(
        Modifier
            .pressScale(source)
            .fillMaxWidth()
            .clip(AppShapes.Block)
            .background(background)
            .border(if (selected) 1.5.dp else 1.dp, border, AppShapes.Block)
            .toggleable(
                value = selected,
                interactionSource = source,
                indication = LocalIndication.current,
                role = Role.Switch,
                onValueChange = { onClick() },
            )
            .semantics { stateDescription = if (selected) "Shown on your rating" else "Not shown" }
            .padding(16.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (selected) AppColors.Card else AppColors.BrandTint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tip.factor.icon, contentDescription = null, tint = AppColors.Brand, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "$step. ${tip.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = AppColors.Ink,
                    modifier = Modifier.weight(1f).padding(top = 1.dp),
                )
                Spacer(Modifier.width(8.dp))
                GainChip(tip, onTint = selected)
            }
            Spacer(Modifier.height(4.dp))
            Text(tip.detail, style = MaterialTheme.typography.bodyMedium, color = AppColors.InkSoft)
            AnimatedVisibility(
                visible = selected,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Text(
                    text = "Shown on your rating above. Tap again to undo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.BrandDeep,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** "+1.3 → 8.1": what the fix adds and where it lands. */
@Composable
private fun GainChip(tip: Tip, onTint: Boolean) {
    Text(
        text = "+${tip.gain.oneDecimal()} → ${tip.ratingAfter.oneDecimal()}",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = AppColors.BrandDeep,
        modifier = Modifier
            .background(if (onTint) AppColors.Card else AppColors.BrandTint, AppShapes.Pill)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .semantics { contentDescription = "Adds ${tip.gain.oneDecimal()}, to ${tip.ratingAfter.oneDecimal()}" },
    )
}
