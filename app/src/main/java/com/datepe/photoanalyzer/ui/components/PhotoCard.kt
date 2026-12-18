package com.datepe.photoanalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.datepe.photoanalyzer.ui.theme.AppColors
import com.datepe.photoanalyzer.ui.theme.AppShapes

/** Profile cards on DatePe are portrait 4:5; the photo is shown cropped to that, as a match would see it. */
const val CARD_ASPECT = 4f / 5f

/**
 * A photo in a 4:5 profile card, cropped the way a match would see it.
 *
 * @param sharedIndex the photo's position in the picked list, so it can fly between screens; null to opt out.
 * @param overlay draws on top of the photo; it gets the crop mapping so analysis boxes land in the right place.
 * @param footer content over a dark fade at the bottom of the card, where a profile card shows the name.
 */
@Composable
fun PhotoCard(
    photo: ImageBitmap,
    contentDescription: String?,
    sharedIndex: Int?,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.Photo,
    elevated: Boolean = true,
    overlay: (DrawScope.(CropMapping) -> Unit)? = null,
    footer: (@Composable BoxScope.() -> Unit)? = null,
) {
    val shared = if (sharedIndex != null) Modifier.sharedPhoto(sharedIndex, shape) else Modifier
    val lift = if (elevated) {
        Modifier.shadow(
            elevation = 18.dp,
            shape = shape,
            ambientColor = AppColors.Brand.copy(alpha = 0.3f),
            spotColor = AppColors.Brand.copy(alpha = 0.4f),
        )
    } else {
        Modifier
    }
    Box(
        modifier
            .aspectRatio(CARD_ASPECT)
            .then(shared)
            .then(lift)
            .clip(shape)
            .background(AppColors.Hairline),
    ) {
        Image(
            bitmap = photo,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (overlay != null) {
            Canvas(Modifier.fillMaxSize()) { overlay(CropMapping(photo.width, photo.height, size)) }
        }
        if (footer != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                    .padding(top = 64.dp),
                content = footer,
            )
        }
    }
}
