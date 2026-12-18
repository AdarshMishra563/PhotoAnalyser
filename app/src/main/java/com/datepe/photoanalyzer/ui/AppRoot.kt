package com.datepe.photoanalyzer.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.datepe.photoanalyzer.ui.analyzing.AnalyzingScreen
import com.datepe.photoanalyzer.ui.compare.CompareScreen
import com.datepe.photoanalyzer.ui.components.LocalAnimatedContentScope
import com.datepe.photoanalyzer.ui.components.LocalSharedTransitionScope
import com.datepe.photoanalyzer.ui.components.rememberReducedMotion
import com.datepe.photoanalyzer.ui.failed.FailedScreen
import com.datepe.photoanalyzer.ui.home.HomeScreen
import com.datepe.photoanalyzer.ui.result.ResultScreen
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppTheme

/**
 * The whole UI. The screen comes from the view model's state; there is no navigation library.
 * The only state kept here is which ranked photo's report is open in a comparison.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppRoot(viewModel: AnalyzerViewModel) {
    AppTheme {
        val state by viewModel.state.collectAsState()
        val context = LocalContext.current
        val haptics = LocalHapticFeedback.current
        val reduced = rememberReducedMotion()

        // The system photo picker: no storage permission needed.
        val pickOne = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            if (uri != null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.analyzeOne(uri)
            }
        }
        val pickSeveral = rememberLauncherForActivityResult(PickMultipleVisualMedia(maxItems = 3)) { uris ->
            if (uris.isNotEmpty()) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            when (uris.size) {
                0 -> Unit
                1 -> viewModel.analyzeOne(uris.first()) // one photo picked: a normal check
                else -> viewModel.analyzeMany(uris.take(3)) // older pickers may not enforce the limit
            }
        }
        val openPicker = { pickOne.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
        val openMultiPicker = { pickSeveral.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
        val share = { viewModel.reportText()?.let { shareText(context, it) } ?: Unit }

        // In a comparison: the position (in rank order) of the report being read, or null for the ranking.
        var openPosition by rememberSaveable { mutableStateOf<Int?>(null) }
        LaunchedEffect(state) { if (state !is UiState.Compare) openPosition = null }

        // A firm tap when a result lands (not on rotation: only coming from the analyzing screen).
        var previous by remember { mutableStateOf<UiState?>(null) }
        LaunchedEffect(state) {
            val landed = previous is UiState.Analyzing && (state is UiState.Single || state is UiState.Compare)
            if (landed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            previous = state
        }

        // System back: a compare report goes back to the ranking; anything else goes back to the start.
        BackHandler(enabled = state !is UiState.Home) {
            if (state is UiState.Compare && openPosition != null) openPosition = null else viewModel.reset()
        }

        SharedTransitionLayout(Modifier.fillMaxSize().background(AppColors.Page)) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                AnimatedContent(
                    targetState = state.screen, // a new analysis step changes the state, not the screen
                    transitionSpec = { screenTransition(reduced) },
                    label = "screen",
                ) { screen ->
                    // While this screen is showing it follows the live state; while it fades out it keeps its last one.
                    val last = remember { LastState(state) }
                    if (state.screen == screen) last.value = state
                    CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                        when (val shown = last.value) {
                            UiState.Home -> HomeScreen(onCheckPhoto = openPicker, onCompare = openMultiPicker)

                            is UiState.Analyzing -> AnalyzingScreen(shown, onCancel = viewModel::reset)

                            is UiState.Single -> ResultScreen(
                                photo = shown.photo,
                                report = shown.report,
                                onShare = share,
                                onStartOver = viewModel::reset,
                                onCheckAnother = {
                                    viewModel.reset()
                                    openPicker()
                                },
                            )

                            is UiState.Compare -> CompareScreen(
                                photos = shown.photos,
                                comparison = shown.comparison,
                                openPosition = openPosition,
                                onOpen = { openPosition = it },
                                onBackToRanking = { openPosition = null },
                                onShare = share,
                                onStartOver = viewModel::reset,
                            )

                            is UiState.Failed -> FailedScreen(shown.message, onTryAgain = viewModel::reset)
                        }
                    }
                }
            }
        }
    }
}

/** Which screen a state is shown on. */
private enum class Screen { HOME, ANALYZING, SINGLE, COMPARE, FAILED }

private val UiState.screen: Screen
    get() = when (this) {
        UiState.Home -> Screen.HOME
        is UiState.Analyzing -> Screen.ANALYZING
        is UiState.Single -> Screen.SINGLE
        is UiState.Compare -> Screen.COMPARE
        is UiState.Failed -> Screen.FAILED
    }

/** A plain holder (not observable): updating it must not trigger another recomposition. */
private class LastState(var value: UiState)

/** Screens cross-fade; the photo itself flies between them through the shared transition. */
private fun AnimatedContentTransitionScope<Screen>.screenTransition(reduced: Boolean): ContentTransform =
    if (reduced) {
        ContentTransform(EnterTransition.None, ExitTransition.None)
    } else {
        (fadeIn(tween(260, delayMillis = 80)) togetherWith fadeOut(tween(160)))
            .using(SizeTransform(clip = false))
    }

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "My DatePe photo check")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share report"))
}
