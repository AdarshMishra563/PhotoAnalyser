package com.datepe.photoanalyzer.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** The tokens mapped onto Material 3, so stock components (buttons, ripples, progress) pick them up. */
private val AppColorScheme = lightColorScheme(
    primary = AppColors.Brand,
    onPrimary = Color.White,
    primaryContainer = AppColors.BrandTint,
    onPrimaryContainer = AppColors.BrandDeep,
    secondary = AppColors.Coral,
    onSecondary = Color.White,
    background = AppColors.Page,
    onBackground = AppColors.Ink,
    surface = AppColors.Page,
    onSurface = AppColors.Ink,
    surfaceVariant = AppColors.Card,
    onSurfaceVariant = AppColors.InkSoft,
    surfaceContainer = AppColors.Card,
    surfaceContainerHigh = AppColors.Card,
    outline = AppColors.Hairline,
    outlineVariant = AppColors.Hairline,
    error = AppColors.Poor,
    onError = Color.White,
)

/**
 * Corner radii follow hierarchy rather than one radius everywhere:
 * the photo card is the roundest thing on screen, panels are softer, tags are nearly square.
 */
object AppShapes {
    val Photo = RoundedCornerShape(28.dp)
    val Thumbnail = RoundedCornerShape(12.dp)
    val Panel = RoundedCornerShape(20.dp)
    val Block = RoundedCornerShape(16.dp)
    val Tag = RoundedCornerShape(6.dp)
    val Pill = RoundedCornerShape(50)
}

/** Spacing used across screens. */
object Space {
    /** Left and right margin of every screen. */
    val Page = 20.dp

    /** Between sections of a long screen. */
    val Section = 40.dp
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    // The app is light only, so the system bar icons are always dark, even when the phone is in dark mode.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = AppTypography,
        shapes = Shapes(
            extraSmall = AppShapes.Tag,
            small = AppShapes.Thumbnail,
            medium = AppShapes.Block,
            large = AppShapes.Panel,
            extraLarge = AppShapes.Photo,
        ),
        content = content,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
