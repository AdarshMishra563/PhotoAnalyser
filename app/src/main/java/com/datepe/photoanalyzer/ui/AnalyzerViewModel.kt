package com.datepe.photoanalyzer.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.datepe.photoanalyzer.BuildConfig
import com.datepe.photoanalyzer.analysis.DeviceAnalyzer
import com.datepe.photoanalyzer.analysis.LoadedPhoto
import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.network.AiClient
import com.datepe.photoanalyzer.network.TestFallback
import com.datepe.photoanalyzer.scoring.ReportText
import com.datepe.photoanalyzer.scoring.Scorer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Runs one check (or up to three) and holds what the screen shows.
 *
 * For each photo: read it, then measure it on the phone (face, light, focus) while the AI looks
 * at it in parallel, then score both with our own rules. The AI call starts as soon as the photo
 * is read, so the wait is mostly the AI's; the steps on screen are the real ones.
 */
class AnalyzerViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<UiState>(UiState.Home)
    val state: StateFlow<UiState> = _state

    private val analyzer = DeviceAnalyzer(app)
    private val ai = AiClient(BuildConfig.ANALYZER_BASE_URL, BuildConfig.ANALYZER_KEY)
    private var job: Job? = null

    /** One photo: verdict, rating, why, how to improve. */
    fun analyzeOne(uri: Uri) = analyzeMany(listOf(uri))

    /** The bonus: 2 or 3 photos of the same person, each rated and then ranked. */
    fun analyzeMany(uris: List<Uri>) {
        val picked = uris.take(3)
        if (picked.isEmpty()) return
        job?.cancel()
        job = viewModelScope.launch {
            try {
                // Read every photo first, so all thumbnails show while the first one is checked.
                val photos = mutableListOf<LoadedPhoto>()
                for (uri in picked) {
                    _state.value = UiState.Analyzing(photos.map { it.bitmap.asImageBitmap() }, photos.size, Step.READ)
                    photos += analyzer.load(uri)
                }
                val previews = photos.map { it.bitmap.asImageBitmap() }

                val reports = photos.mapIndexed { i, photo -> check(photo, i, previews) }

                _state.value = if (reports.size == 1) {
                    UiState.Single(previews[0], reports[0])
                } else {
                    UiState.Compare(previews, Scorer.compare(reports))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _state.value = UiState.Failed(e.message ?: "This file isn't a photo the app can read.")
            } catch (e: Exception) {
                _state.value = UiState.Failed("Something went wrong while checking the photo. Try again, or pick another photo.")
            }
        }
    }

    private suspend fun check(photo: LoadedPhoto, index: Int, previews: List<ImageBitmap>): PhotoReport = coroutineScope {
        fun show(step: Step) {
            _state.value = UiState.Analyzing(previews, index, step)
        }
        // The AI looks at the photo while the phone measures it (cancelled with the check).
        val aiAnswer = async { ai.observe(photo.uploadJpeg) }

        show(Step.FACE)
        val measurements = analyzer.measure(photo)
        show(Step.LIGHT)
        delay(STEP_PAUSE_MS) // light and focus were measured with the face; a short pause so the step can be read

        show(Step.AI)
        val seen = aiAnswer.await()

        show(Step.SCORE)
        // Testing only: a fixed stand-in answer while the AI is unavailable (see TestFallback).
        val report = if (seen is AiResult.Unavailable && BuildConfig.AI_TEST_FALLBACK) {
            TestFallback.mark(Scorer.score(measurements, TestFallback.answer(measurements, seen.reason)), seen.reason)
        } else {
            Scorer.score(measurements, seen)
        }
        delay(STEP_PAUSE_MS)
        report
    }

    /** Back to the start. */
    fun reset() {
        job?.cancel()
        _state.value = UiState.Home
    }

    /** The current result as plain text for the share sheet; null when there is no result. */
    fun reportText(): String? = when (val s = _state.value) {
        is UiState.Single -> ReportText.single(s.report)
        is UiState.Compare -> ReportText.comparison(s.comparison)
        else -> null
    }

    private companion object {
        const val STEP_PAUSE_MS = 350L
    }
}
