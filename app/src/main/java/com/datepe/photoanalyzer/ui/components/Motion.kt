package com.datepe.photoanalyzer.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * True when the person has turned animations off (Settings > Accessibility > Remove animations,
 * which sets the animator duration scale to 0). Count-ups and looping motion are skipped then.
 * Previews count as reduced too, so they show final values (the rating, full bars) instead of frame zero.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}
