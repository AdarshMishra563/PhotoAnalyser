package com.datepe.photoanalyzer.ui.failed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.ui.components.PrimaryButton
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.Space

/** When the check could not finish: what happened, in the view model's plain words, and one way forward. */
@Composable
fun FailedScreen(message: String, onTryAgain: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(AppColors.Page)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = Space.Page),
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(96.dp))
        Box(
            Modifier
                .size(64.dp)
                .background(AppColors.PoorTint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.HideImage, contentDescription = null, tint = AppColors.Poor, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "This photo couldn't be checked",
            style = MaterialTheme.typography.headlineSmall,
            color = AppColors.Ink,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = AppColors.InkSoft)
        Spacer(Modifier.height(32.dp))
        PrimaryButton("Try again", onTryAgain, Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
    }
}
