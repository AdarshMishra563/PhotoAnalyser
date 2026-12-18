package com.datepe.photoanalyzer.ui.home

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.ui.components.IconLine
import com.datepe.photoanalyzer.ui.components.pressScale
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes
import com.datepe.photoanalyzer.ui.theme.Space

/** The start: what the tool does, the picker area, the compare option, and two honest notes. */
@Composable
fun HomeScreen(onCheckPhoto: () -> Unit, onCompare: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(AppColors.Page)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = Space.Page),
    ) {
        Spacer(Modifier.height(18.dp))
        AppMark()
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Is this the right photo for your profile?",
            style = MaterialTheme.typography.headlineLarge,
            color = AppColors.Ink,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Get a rating out of 10, what works and what doesn't, and how to make it better.",
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.InkSoft,
        )
        Spacer(Modifier.height(24.dp))
        PickerArea(onCheckPhoto)
        Spacer(Modifier.height(12.dp))
        CompareOption(onCompare)
        Spacer(Modifier.height(28.dp))
        IconLine(Icons.Rounded.PhotoCamera, AppColors.InkSoft, "It rates the photo, never your looks.", textColor = AppColors.InkSoft)
        IconLine(
            Icons.Rounded.Lock,
            AppColors.InkSoft,
            "Faces are found on your phone. The photo is sent to the AI only for this check and isn't stored.",
            textColor = AppColors.InkSoft,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AppMark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(30.dp)
                .background(AppColors.BrandGradient, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.CenterFocusWeak, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("Photo check", style = MaterialTheme.typography.titleSmall, color = AppColors.Ink)
    }
}

/** The big area that opens the photo picker. The whole thing is one button. */
@Composable
private fun PickerArea(onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(
        Modifier
            .pressScale(source, pressedScale = 0.98f)
            .fillMaxWidth()
            .clip(AppShapes.Photo)
            .background(AppColors.Card)
            .drawBehind {
                val inset = 1.dp.toPx()
                drawRoundRect(
                    color = AppColors.Brand.copy(alpha = 0.4f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(27.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                )
            }
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = "Choose a photo",
                onClick = onClick,
            )
            .padding(top = 22.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HomeArt(
            Modifier
                .fillMaxWidth()
                .height(200.dp),
        )
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier
                .background(AppColors.Brand, AppShapes.Pill)
                .padding(horizontal = 24.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text("Check a photo", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
        Spacer(Modifier.height(10.dp))
        Text("Pick one photo from your gallery", style = MaterialTheme.typography.bodySmall, color = AppColors.InkSoft)
    }
}

@Composable
private fun CompareOption(onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .pressScale(source)
            .fillMaxWidth()
            .clip(AppShapes.Block)
            .background(AppColors.Card)
            .border(1.dp, AppColors.Hairline, AppShapes.Block)
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(AppColors.BrandTint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Leaderboard, contentDescription = null, tint = AppColors.Brand, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Compare up to 3", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
            Text(
                text = "Ranks up to 3 photos of you, best first.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.InkSoft,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = AppColors.InkSoft)
    }
}
