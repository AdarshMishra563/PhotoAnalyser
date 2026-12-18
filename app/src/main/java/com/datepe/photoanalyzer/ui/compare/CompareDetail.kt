package com.datepe.photoanalyzer.ui.compare

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.ui.components.PrimaryButton
import com.datepe.photoanalyzer.ui.components.TopBar
import com.datepe.photoanalyzer.ui.result.ReportBody
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/**
 * The full reports of the compared photos, one per page in rank order. Swipe between them; the header
 * shows the rank of the one on screen. Back returns to the ranking.
 */
@Composable
fun CompareDetail(
    photos: List<ImageBitmap>,
    comparison: Comparison,
    startPosition: Int,
    onPageChange: (position: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = comparison.ranked.size
    val pager = rememberPagerState(initialPage = startPosition.coerceIn(0, (count - 1).coerceAtLeast(0))) { count }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect(onPageChange)
    }

    Column(modifier.fillMaxSize().background(AppColors.Page)) {
        TopBar(
            onBack = onBack,
            backLabel = "Back to ranking",
            actions = {
                PageDots(count = count, current = pager.currentPage, modifier = Modifier.padding(end = 14.dp))
            },
        ) {
            AnimatedContent(
                targetState = pager.currentPage,
                transitionSpec = {
                    val down = targetState > initialState
                    (fadeIn() + slideInVertically { if (down) it / 2 else -it / 2 }) togetherWith
                        (fadeOut() + slideOutVertically { if (down) -it / 2 else it / 2 })
                },
                label = "rankTitle",
            ) { page ->
                Text(
                    text = "Ranked ${page + 1} of $count",
                    style = MaterialTheme.typography.titleMedium,
                    color = AppColors.Ink,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            key = { page -> comparison.ranked[page].index },
        ) { page ->
            val ranked = comparison.ranked[page]
            val photo = photos.getOrNull(ranked.index)
            if (photo != null) {
                ReportBody(
                    photo = photo,
                    photoIndex = ranked.index,
                    report = ranked.report,
                    intro = ranked.reason,
                ) {
                    PrimaryButton("Back to ranking", onBack, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** One dot per photo; the current one is a longer brand-coloured bar. */
@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = "Photo ${current + 1} of $count. Swipe to see the others." },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 20.dp else 8.dp, tween(200), label = "dot")
            Box(
                Modifier
                    .height(8.dp)
                    .width(width)
                    .background(if (i == current) AppColors.Brand else AppColors.InkFaint, AppShapes.Pill),
            )
        }
    }
}
