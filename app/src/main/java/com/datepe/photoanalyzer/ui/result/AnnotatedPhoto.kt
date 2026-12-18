package com.datepe.photoanalyzer.ui.result

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.ui.components.PhotoCard
import com.datepe.photoanalyzer.ui.components.drawFaceGuide
import com.datepe.photoanalyzer.ui.components.drawFramingGuide
import com.datepe.photoanalyzer.ui.components.pressScale
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The photo as a match would see it, with the guides that show why it got its rating, and the rating itself
 * where a profile card would show the name.
 *
 * Touch: hold the photo to see it clean (guides fade out until you let go); double tap switches all guides.
 */
@Composable
fun AnnotatedPhotoCard(
    photo: ImageBitmap,
    photoIndex: Int,
    report: PhotoReport,
    view: ReportViewState,
    shownRating: Float,
    modifier: Modifier = Modifier,
) {
    var holding by remember { mutableStateOf(false) }
    val faceAlpha by animateFloatAsState(
        targetValue = if (view.showFace && !holding) 1f else 0f,
        animationSpec = tween(if (holding) 120 else 200),
        label = "faceGuide",
    )
    val framingAlpha by animateFloatAsState(
        targetValue = if (view.showFraming && !holding) 1f else 0f,
        animationSpec = tween(if (holding) 120 else 200),
        label = "framingGuide",
    )
    val otherFaces = remember(report) { report.faces.filter { it != report.face } }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    PhotoCard(
        photo = photo,
        contentDescription = "Your photo, cropped the way a profile card shows it",
        sharedIndex = photoIndex,
        modifier = modifier.pointerInput(view) {
            detectTapGestures(
                onPress = {
                    // Only a real hold hides the guides, so a quick tap or a double tap doesn't make them flicker.
                    val hold = scope.launch {
                        delay(180)
                        holding = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    tryAwaitRelease()
                    hold.cancel()
                    holding = false
                },
                onDoubleTap = { view.toggleAllGuides() },
            )
        },
        overlay = { map ->
            if (framingAlpha > 0f) drawFramingGuide(map, report.face, framingAlpha)
            if (faceAlpha > 0f) drawFaceGuide(map, report.face, otherFaces, faceAlpha)
        },
        footer = {
            RatingOnPhoto(
                rating = shownRating,
                verdict = report.verdict,
                previewTip = view.previewTip,
                previewNote = view.previewNote,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            )
        },
    )
}

/** The two guide switches under the photo, and a line saying what the guides on screen mean. */
@Composable
fun GuideControls(report: PhotoReport, view: ReportViewState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GuideChip("Face", Icons.Rounded.Face, view.showFace, view::setFace)
            GuideChip("Framing", Icons.Rounded.GridOn, view.showFraming, view::setFraming)
        }
        Text(
            text = guideCaption(report, view),
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.InkSoft,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun GuideChip(label: String, icon: ImageVector, on: Boolean, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val background by animateColorAsState(if (on) AppColors.Ink else AppColors.Card, tween(160), label = "chipBg")
    val content by animateColorAsState(if (on) Color.White else AppColors.Ink, tween(160), label = "chipFg")
    Row(
        Modifier
            .pressScale(source)
            .height(40.dp)
            .clip(AppShapes.Pill)
            .background(background)
            .border(1.dp, if (on) AppColors.Ink else AppColors.Ink.copy(alpha = 0.16f), AppShapes.Pill)
            .toggleable(value = on, interactionSource = source, indication = LocalIndication.current, role = Role.Switch, onValueChange = onChange)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text("$label guide", style = MaterialTheme.typography.labelMedium, color = content)
    }
}

private fun guideCaption(report: PhotoReport, view: ReportViewState): String {
    val parts = buildList {
        if (view.showFace) {
            add(
                when (report.faces.size) {
                    0 -> "No face was found in this photo."
                    1 -> "The brackets show your face as the card crops it."
                    else -> "${report.faces.size} faces found. The bold brackets mark the main one."
                },
            )
        }
        if (view.showFraming) {
            add(
                if (report.face != null) {
                    "Eyes look best in the shaded band. The white line marks yours."
                } else {
                    "Eyes look best in the shaded band."
                },
            )
        }
    }
    return if (parts.isEmpty()) {
        "Double tap the photo to show both guides."
    } else {
        parts.joinToString(" ") + " Hold the photo to see it without them."
    }
}
