package com.datepe.photoanalyzer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ThumbsUpDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.model.Verdict
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/** How each verdict looks. Colour is never the only signal: the words and the icon say it too. */
val Verdict.color: Color
    get() = when (this) {
        Verdict.USE_IT -> AppColors.Good
        Verdict.COULD_BE_BETTER -> AppColors.Fair
        Verdict.DONT_USE -> AppColors.Poor
    }

val Verdict.tint: Color
    get() = when (this) {
        Verdict.USE_IT -> AppColors.GoodTint
        Verdict.COULD_BE_BETTER -> AppColors.FairTint
        Verdict.DONT_USE -> AppColors.PoorTint
    }

val Verdict.icon: ImageVector
    get() = when (this) {
        Verdict.USE_IT -> Icons.Rounded.CheckCircle
        Verdict.COULD_BE_BETTER -> Icons.Rounded.ThumbsUpDown
        Verdict.DONT_USE -> Icons.Rounded.Block
    }

/** For tight spots like the ranking and the sticky bar. */
val Verdict.shortTitle: String
    get() = when (this) {
        Verdict.USE_IT -> "Use it"
        Verdict.COULD_BE_BETTER -> "Could be better"
        Verdict.DONT_USE -> "Don't use"
    }

/** The verdict as a small tinted label. Readable on a photo too, because it brings its own background. */
@Composable
fun VerdictPill(verdict: Verdict, modifier: Modifier = Modifier, short: Boolean = false) {
    Row(
        modifier
            .background(verdict.tint, AppShapes.Pill)
            .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(verdict.icon, contentDescription = null, tint = verdict.color, modifier = Modifier.size(16.dp))
        Text(
            text = if (short) verdict.shortTitle else verdict.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = verdict.color,
        )
    }
}
