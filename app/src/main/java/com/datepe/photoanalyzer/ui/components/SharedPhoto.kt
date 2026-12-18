package com.datepe.photoanalyzer.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/*
 * The photo carries from screen to screen: the card on the analyzing screen grows into the result's card,
 * a thumbnail in the ranking grows into that photo's full report, and back.
 *
 * AppRoot wraps every screen in one SharedTransitionLayout and an AnimatedContent; these two locals hand
 * those scopes down, so screens only write Modifier.sharedPhoto(index) and never pass scopes around.
 * In previews (no scopes) the modifier does nothing.
 */

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The AnimatedContent child the element lives in: its enter/exit drives the shared transition. */
val LocalAnimatedContentScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Marks this element as photo number [index] (its position in the list the person picked). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(index: Int, shape: Shape): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalAnimatedContentScope.current ?: return this
    if (rememberReducedMotion()) return this
    return with(shared) {
        this@sharedPhoto.sharedElement(
            state = rememberSharedContentState(key = "photo-$index"),
            animatedVisibilityScope = animated,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
