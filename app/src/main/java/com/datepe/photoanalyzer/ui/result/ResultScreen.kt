package com.datepe.photoanalyzer.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.PhotoReport
import com.datepe.photoanalyzer.ui.components.PrimaryButton
import com.datepe.photoanalyzer.ui.components.SecondaryButton
import com.datepe.photoanalyzer.ui.components.TopBar
import com.datepe.photoanalyzer.ui.theme.AppColors

/**
 * The result for one photo. Back (arrow or system) starts over; "Check another photo" goes straight to the picker.
 */
@Composable
fun ResultScreen(
    photo: ImageBitmap,
    report: PhotoReport,
    onShare: () -> Unit,
    onStartOver: () -> Unit,
    onCheckAnother: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(AppColors.Page)) {
        TopBar(
            onBack = onStartOver,
            backLabel = "Start over",
            actions = {
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share report", tint = AppColors.Ink)
                }
            },
        ) {
            Text(
                text = "Your photo",
                style = MaterialTheme.typography.titleMedium,
                color = AppColors.Ink,
                modifier = Modifier.semantics { heading() },
            )
        }
        ReportBody(photo = photo, photoIndex = 0, report = report, modifier = Modifier.weight(1f)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton(
                    text = "Check another photo",
                    onClick = onCheckAnother,
                    icon = Icons.Rounded.AddPhotoAlternate,
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    text = "Share report",
                    onClick = onShare,
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
