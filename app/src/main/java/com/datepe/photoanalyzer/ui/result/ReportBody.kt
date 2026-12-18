package com.datepe.photoanalyzer.ui.result

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.model.Tip
import com.datepe.photoanalyzer.model.Verdict
import com.datepe.photoanalyzer.ui.components.IconLine
import com.datepe.photoanalyzer.ui.components.PhotoCard
import com.datepe.photoanalyzer.ui.components.VerdictPill
import com.datepe.photoanalyzer.ui.components.oneDecimal
import com.datepe.photoanalyzer.ui.components.rememberReducedMotion
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes
import com.datepe.photoanalyzer.ui.theme.Space
import kotlinx.coroutines.delay

/**
 * One photo's full report, top to bottom: the annotated photo with its rating, the headline, the blockers,
 * why it got that rating, how to improve it, every part of the score, and how the AI was checked.
 * Used by the single result and by each page of the comparison.
 *
 * @param photoIndex the photo's position in the picked list (for the shared photo transition).
 * @param intro an optional line above the photo (in a comparison: why this photo ranks where it does).
 * @param actions the buttons at the end (share, start over, back to ranking).
 */
@Composable
fun ReportBody(
    photo: ImageBitmap,
    photoIndex: Int,
    report: PhotoReport,
    modifier: Modifier = Modifier,
    intro: String? = null,
    actions: @Composable ColumnScope.() -> Unit,
) {
    val reduced = rememberReducedMotion()
    val haptics = LocalHapticFeedback.current
    val view = remember(report) { ReportViewState(report) }

    // The rating counts up once when the report appears, then follows the tip being tried.
    val shownRating = remember(report) { Animatable(if (reduced) report.rating else 0f) }
    val target = view.previewTip?.ratingAfter ?: report.rating
    LaunchedEffect(report, target) {
        when {
            reduced -> shownRating.snapTo(target)
            shownRating.value == 0f -> {
                delay(250) // let the photo land first
                shownRating.animateTo(target, tween(1100, easing = FastOutSlowInEasing))
            }
            else -> shownRating.animateTo(target, tween(450, easing = FastOutSlowInEasing))
        }
    }

    // The compact bar appears once the rating on the photo has scrolled away.
    val scroll = rememberScrollState()
    var ratingBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val showBar by remember { derivedStateOf { scroll.value > ratingBottom } }
    val barOffset = with(LocalDensity.current) { 72.dp.roundToPx() }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = Space.Page),
        ) {
            Spacer(Modifier.height(4.dp))
            if (intro != null) {
                IconLine(Icons.Rounded.Leaderboard, AppColors.Brand, intro, Modifier.padding(bottom = 12.dp))
            }
            AnnotatedPhotoCard(
                photo = photo,
                photoIndex = photoIndex,
                report = report,
                view = view,
                shownRating = shownRating.value,
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { ratingBottom = (it.positionInParent().y + it.size.height).toInt() - barOffset },
            )
            Spacer(Modifier.height(14.dp))
            GuideControls(report, view)

            Spacer(Modifier.height(28.dp))
            Text(report.headline, style = MaterialTheme.typography.titleLarge, color = AppColors.Ink)
            Spacer(Modifier.height(16.dp))
            RatingRuler(
                shown = shownRating.value,
                rating = report.rating,
                potential = report.tips.maxOfOrNull { it.ratingAfter },
            )
            if (!report.aiUsed) {
                Spacer(Modifier.height(10.dp))
                PhoneOnlyNote()
            }

            if (report.blockers.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                BlockersBlock(report.blockers)
            }

            Spacer(Modifier.height(Space.Section))
            WhySection(report)

            if (report.tips.isNotEmpty()) {
                Spacer(Modifier.height(Space.Section))
                TipsSection(
                    tips = report.tips,
                    previewTip = view.previewTip,
                    onTipClick = { tip ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        view.togglePreview(tip)
                    },
                )
            }

            Spacer(Modifier.height(Space.Section))
            FactorBreakdown(report.factors, highlighted = view.previewTip?.factor)

            Spacer(Modifier.height(Space.Section))
            ChecksSection(report)

            Spacer(Modifier.height(24.dp))
            actions()
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }

        AnimatedVisibility(
            visible = showBar,
            enter = fadeIn(tween(160)) + slideInVertically(tween(220)) { -it },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            StickyRating(photo, shownRating.value, report.verdict, view.previewTip, view.previewNote)
        }
    }
}

/** A slim bar with the rating, so trying a tip further down still shows its effect. */
@Composable
private fun StickyRating(photo: ImageBitmap, rating: Float, verdict: Verdict, previewTip: Tip?, previewNote: String?) {
    Column(Modifier.fillMaxWidth().background(AppColors.Page)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.Page, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoCard(
                photo = photo,
                contentDescription = null,
                sharedIndex = null,
                shape = AppShapes.Tag,
                elevated = false,
                modifier = Modifier.width(32.dp),
            )
            Spacer(Modifier.width(12.dp))
            Row(Modifier.clearAndSetSemantics { }) {
                Text(
                    text = rating.oneDecimal(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    color = AppColors.Ink,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = "/10",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.InkSoft,
                    modifier = Modifier.alignByBaseline().padding(start = 3.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                targetState = previewTip,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "stickyVerdict",
            ) { tip ->
                if (tip == null) VerdictPill(verdict, short = true) else PreviewPill(previewNote ?: "If you fix this", background = AppColors.BrandTint)
            }
        }
        HorizontalDivider(color = AppColors.Hairline)
    }
}
