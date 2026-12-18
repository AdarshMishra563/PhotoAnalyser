package com.datepe.photoanalyzer.ui.compare

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.datepe.photoanalyzer.model.Comparison
import com.datepe.photoanalyzer.ui.components.LocalAnimatedContentScope
import com.datepe.photoanalyzer.ui.components.rememberReducedMotion

/**
 * The comparison result: the ranking, or (after a tap) the swipeable full reports.
 *
 * @param openPosition which ranked photo's report is open, or null for the ranking. Held by AppRoot so the
 *   system back button can close it.
 */
@Composable
fun CompareScreen(
    photos: List<ImageBitmap>,
    comparison: Comparison,
    openPosition: Int?,
    onOpen: (Int) -> Unit,
    onBackToRanking: () -> Unit,
    onShare: () -> Unit,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    AnimatedContent(
        targetState = openPosition != null, // swiping between reports changes the position, not the screen
        transitionSpec = {
            when {
                reduced -> ContentTransform(EnterTransition.None, ExitTransition.None)
                targetState -> // into a report: it comes in from the right
                    (fadeIn(tween(220, delayMillis = 60)) + slideInHorizontally(tween(300)) { it / 8 }) togetherWith fadeOut(tween(150))
                else -> // back to the ranking
                    (fadeIn(tween(220, delayMillis = 60)) + slideInHorizontally(tween(300)) { -it / 8 }) togetherWith fadeOut(tween(150))
            }
        },
        modifier = modifier,
        label = "compare",
    ) { reading ->
        CompositionLocalProvider(LocalAnimatedContentScope provides this) {
            if (!reading) {
                RankingScreen(photos, comparison, onOpen = onOpen, onShare = onShare, onStartOver = onStartOver)
            } else {
                // The photo that was tapped; after that, which page is showing is the pager's business.
                val start = remember { openPosition ?: 0 }
                CompareDetail(photos, comparison, startPosition = start, onPageChange = onOpen, onBack = onBackToRanking)
            }
        }
    }
}
