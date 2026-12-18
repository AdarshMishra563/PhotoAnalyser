package com.datepe.photoanalyzer.ui.analyzing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.ui.Step
import com.datepe.photoanalyzer.ui.UiState
import com.datepe.photoanalyzer.ui.components.CARD_ASPECT
import com.datepe.photoanalyzer.ui.components.PhotoCard
import com.datepe.photoanalyzer.ui.components.SecondaryButton
import com.datepe.photoanalyzer.ui.components.drawCornerBrackets
import com.datepe.photoanalyzer.ui.components.rememberReducedMotion
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes
import com.datepe.photoanalyzer.ui.theme.Space

/**
 * While the photo is checked: the photo with a framing reticle and a scan line, and the real steps ticking off.
 * With several photos, a strip shows which one is being checked.
 */
@Composable
fun AnalyzingScreen(state: UiState.Analyzing, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val several = state.photos.size > 1
    val current = state.current.coerceIn(0, state.photos.lastIndex.coerceAtLeast(0))

    BoxWithConstraints(modifier.fillMaxSize().background(AppColors.Page)) {
        val viewport = maxHeight
        // The photo takes up to 40% of the screen's height, so the steps and Cancel fit below it on most phones.
        val photoMaxWidth = viewport * 0.4f * CARD_ASPECT
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewport)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = Space.Page),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(28.dp))
                Text(
                    text = if (several) "Checking your photos" else "Checking your photo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AppColors.Ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = if (several) "Photo ${current + 1} of ${state.photos.size}" else "This usually takes a few seconds.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppColors.InkSoft,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.Top) {
                    if (state.photos.isNotEmpty()) {
                        ScanningPhoto(
                            photo = state.photos[current],
                            index = current,
                            modifier = Modifier.weight(1f, fill = false).widthIn(max = photoMaxWidth),
                        )
                    }
                    if (several) {
                        Spacer(Modifier.width(14.dp))
                        PhotoQueue(state.photos, current)
                    }
                }
                Spacer(Modifier.height(28.dp))
                StepList(state.step)
            }
            SecondaryButton(
                text = "Cancel",
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 16.dp),
            )
        }
    }
}

/**
 * The one orchestrated motion in the app: corner brackets settle from the card's edges onto where a face
 * usually sits (once per photo), while a line in DatePe's gradient sweeps down. With animations turned off,
 * the brackets are simply in place and nothing loops.
 */
@Composable
private fun ScanningPhoto(photo: ImageBitmap, index: Int, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val settle = remember(index) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(index) {
        if (!reduced) settle.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessVeryLow))
    }
    val sweep: State<Float>? = if (reduced) {
        null
    } else {
        rememberInfiniteTransition(label = "scan").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
            label = "scanLine",
        )
    }

    PhotoCard(
        photo = photo,
        contentDescription = "The photo being checked",
        sharedIndex = index,
        modifier = modifier,
        overlay = {
            drawRect(Color.Black, alpha = 0.14f)
            val wide = Rect(Offset.Zero, size).deflate(size.width * 0.06f)
            val faceArea = Rect(size.width * 0.24f, size.height * 0.14f, size.width * 0.76f, size.height * 0.56f)
            drawCornerBrackets(lerp(wide, faceArea, settle.value), strokeWidth = 3.dp.toPx())

            sweep?.let { progress ->
                val y = size.height * progress.value
                val trail = 90.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, AppColors.Brand.copy(alpha = 0.32f)), startY = y - trail, endY = y),
                    topLeft = Offset(0f, y - trail),
                    size = Size(size.width, trail),
                )
                drawLine(AppColors.BrandGradient, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            }
        },
    )
}

/** The picked photos down the side: done ones ticked, the current one ringed, the rest faded. */
@Composable
private fun PhotoQueue(photos: List<ImageBitmap>, current: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        photos.forEachIndexed { i, photo ->
            val status = when {
                i < current -> "checked"
                i == current -> "being checked"
                else -> "waiting"
            }
            Box {
                PhotoCard(
                    photo = photo,
                    contentDescription = "Photo ${i + 1}, $status",
                    sharedIndex = null,
                    shape = AppShapes.Thumbnail,
                    elevated = false,
                    modifier = Modifier
                        .width(64.dp)
                        .border(2.dp, if (i == current) AppColors.Brand else Color.Transparent, RoundedCornerShape(15.dp))
                        .padding(3.dp)
                        .alpha(if (i > current) 0.45f else 1f),
                )
                if (i < current) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                            .background(AppColors.Ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

private enum class StepStatus { DONE, NOW, LATER }

/** The real steps, joined by a line that darkens as they finish. */
@Composable
private fun StepList(current: Step) {
    Column {
        Step.entries.forEachIndexed { i, step ->
            val status = when {
                step.ordinal < current.ordinal -> StepStatus.DONE
                step == current -> StepStatus.NOW
                else -> StepStatus.LATER
            }
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    StepMarker(status)
                    if (i < Step.entries.lastIndex) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(if (status == StepStatus.DONE) AppColors.Ink else AppColors.Hairline),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = step.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (status == StepStatus.NOW) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (status == StepStatus.LATER) AppColors.InkSoft else AppColors.Ink,
                    modifier = Modifier
                        .padding(top = 1.dp, bottom = 16.dp)
                        .then(if (status == StepStatus.NOW) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
                )
            }
        }
    }
}

@Composable
private fun StepMarker(status: StepStatus) {
    val reduced = rememberReducedMotion()
    AnimatedContent(
        targetState = status,
        transitionSpec = { (scaleIn(initialScale = 0.5f) + fadeIn()) togetherWith fadeOut() },
        label = "stepMarker",
    ) { s ->
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when (s) {
                StepStatus.DONE -> Box(
                    Modifier
                        .size(24.dp)
                        .background(AppColors.Ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                StepStatus.NOW -> if (reduced) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .border(2.dp, AppColors.Brand, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(8.dp).background(AppColors.Brand, CircleShape))
                    }
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = AppColors.Brand,
                        trackColor = AppColors.BrandTint,
                        strokeWidth = 2.5.dp,
                    )
                }
                StepStatus.LATER -> Box(
                    Modifier
                        .size(24.dp)
                        .border(2.dp, AppColors.Hairline, CircleShape),
                )
            }
        }
    }
}
