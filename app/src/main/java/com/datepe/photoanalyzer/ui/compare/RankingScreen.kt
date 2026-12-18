package com.datepe.photoanalyzer.ui.compare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.model.RankedPhoto
import com.datepe.photoanalyzer.ui.components.PhotoCard
import com.datepe.photoanalyzer.ui.components.PrimaryButton
import com.datepe.photoanalyzer.ui.components.SecondaryButton
import com.datepe.photoanalyzer.ui.components.TopBar
import com.datepe.photoanalyzer.ui.components.VerdictPill
import com.datepe.photoanalyzer.ui.components.pressScale
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes
import com.datepe.photoanalyzer.ui.theme.Space

/** The photos in rank order, best first. Tap one for its full report. */
@Composable
fun RankingScreen(
    photos: List<ImageBitmap>,
    comparison: Comparison,
    onOpen: (position: Int) -> Unit,
    onShare: () -> Unit,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(AppColors.Page)) {
        TopBar(
            onBack = onStartOver,
            backLabel = "Start over",
            actions = {
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share ranking", tint = AppColors.Ink)
                }
            },
        ) {
            Text(
                text = "Your photos, ranked",
                style = MaterialTheme.typography.titleMedium,
                color = AppColors.Ink,
                modifier = Modifier.semantics { heading() },
            )
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.Page),
        ) {
            Spacer(Modifier.height(8.dp))
            Text(comparison.summary, style = MaterialTheme.typography.titleLarge, color = AppColors.Ink)
            Spacer(Modifier.height(24.dp))
            comparison.ranked.forEachIndexed { position, ranked ->
                val photo = photos.getOrNull(ranked.index) ?: return@forEachIndexed
                RankedRow(position, ranked, photo, best = position == 0, onClick = { onOpen(position) })
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Share ranking", onShare, Modifier.fillMaxWidth(), icon = Icons.Rounded.Share)
            Spacer(Modifier.height(12.dp))
            SecondaryButton("Start over", onStartOver, Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

/**
 * One photo in the ranking. The best one gets a bigger photo and a border in DatePe's gradient;
 * the others sit quieter, so the order reads at a glance.
 */
@Composable
private fun RankedRow(position: Int, ranked: RankedPhoto, photo: ImageBitmap, best: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val outline = if (best) BorderStroke(1.5.dp, AppColors.BrandGradient) else BorderStroke(1.dp, AppColors.Hairline)
    Column(
        Modifier
            .pressScale(source)
            .fillMaxWidth()
            .clip(AppShapes.Panel)
            .background(AppColors.Card)
            .border(outline, AppShapes.Panel)
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClickLabel = "Open the full report", onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = "${position + 1}",
                style = MaterialTheme.typography.displaySmall,
                color = if (best) AppColors.Brand else AppColors.Ink,
                modifier = Modifier
                    .width(36.dp)
                    .semantics { contentDescription = "Ranked ${position + 1}" },
            )
            PhotoCard(
                photo = photo,
                contentDescription = null,
                sharedIndex = ranked.index,
                shape = AppShapes.Thumbnail,
                elevated = false,
                modifier = Modifier.width(if (best) 112.dp else 84.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row {
                    Text(
                        text = ranked.report.ratingText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AppColors.Ink,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = "/10",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.InkSoft,
                        modifier = Modifier
                            .alignByBaseline()
                            .padding(start = 3.dp)
                            .semantics { contentDescription = "out of 10" },
                    )
                }
                Spacer(Modifier.height(8.dp))
                VerdictPill(ranked.report.verdict, short = true)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = AppColors.InkSoft,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = ranked.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.Ink,
            modifier = Modifier.padding(start = 36.dp),
        )
    }
}
