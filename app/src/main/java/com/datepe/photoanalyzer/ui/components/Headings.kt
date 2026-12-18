package com.datepe.photoanalyzer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.ui.theme.AppColors

/** A section title, with an optional line under it that says how to use the section. */
@Composable
fun SectionHeading(title: String, modifier: Modifier = Modifier, hint: String? = null) {
    Column(modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = AppColors.Ink,
            modifier = Modifier.semantics { heading() },
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.InkSoft,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** A smaller title inside a section ("What works"). */
@Composable
fun SubHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = AppColors.Ink,
        modifier = modifier.semantics { heading() },
    )
}

/** A point in a list, led by a small icon that says what kind of point it is. */
@Composable
fun IconLine(icon: ImageVector, iconTint: Color, text: String, modifier: Modifier = Modifier, textColor: Color = AppColors.Ink) {
    Row(modifier.padding(vertical = 5.dp)) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.padding(top = 2.dp).size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = textColor)
    }
}
