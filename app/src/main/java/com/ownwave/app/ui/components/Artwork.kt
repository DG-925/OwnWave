package com.ownwave.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.BlurredEdgeTreatment
import com.ownwave.app.ui.theme.Wave
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ownwave.app.data.ArtKey
import kotlin.math.absoluteValue

private val placeholderPalettes = listOf(
    listOf(Color(0xFF3A3A3A), Color(0xFF202020)),
    listOf(Color(0xFF333333), Color(0xFF1A1A1A)),
    listOf(Color(0xFF404040), Color(0xFF242424)),
    listOf(Color(0xFF363636), Color(0xFF1C1C1C)),
)

/**
 * Cover art with a colorful placeholder (picked from the album name, so it's stable)
 * that stays visible until the image loads or if there is no art at all.
 */
@Composable
fun Artwork(
    art: ArtKey?,
    modifier: Modifier = Modifier,
    shape: Shape,
    sizeHint: Dp = 160.dp,
    icon: ImageVector = Icons.Rounded.MusicNote,
    colorFilter: ColorFilter? = null,
    showIcon: Boolean = true,
) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { sizeHint.roundToPx() }
    val colors = remember(art) {
        placeholderPalettes[((art?.album ?: "").hashCode()).absoluteValue % placeholderPalettes.size]
    }
    var loaded by remember(art) { mutableStateOf(false) }
    Box(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        if (showIcon && !loaded && LocalArtPreview.current == null) {
            Icon(
                icon, null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(sizeHint * 0.36f)
            )
        }
        val previewArt = art?.let { LocalArtPreview.current?.invoke(it) }
        if (previewArt != null) {
            Image(previewArt, null, contentScale = ContentScale.Crop, colorFilter = colorFilter, modifier = Modifier.fillMaxSize())
        } else if (art != null) {
            val coverVersion by com.ownwave.app.OwnWaveApp.instance.covers.version.collectAsState()
            val request = remember(art, px, coverVersion) {
                ImageRequest.Builder(ctx).data(art).size(px).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

val ArtistIcon = Icons.Rounded.Person

/** Full-bleed, blurred and mostly desaturated cover art with a dark fade: the "glass" backdrop. */
@Composable
fun ArtBackdrop(art: ArtKey?, modifier: Modifier = Modifier, dim: Float = 0.45f) {
    val canBlur = android.os.Build.VERSION.SDK_INT >= 31
    Box(modifier.clipToBounds()) {
        if (art != null) Artwork(
            art,
            Modifier.fillMaxSize().graphicsLayer { scaleX = 1.35f; scaleY = 1.35f }
                .blur(80.dp, BlurredEdgeTreatment.Rectangle),
            RectangleShape, sizeHint = 160.dp, colorFilter = Wave.desaturate(0.35f), showIcon = false,
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = if (canBlur) 0.55f + dim * 0.2f else 0.9f),
                    0.65f to Color.Black.copy(alpha = if (canBlur) 0.8f else 0.95f),
                    1f to Wave.Background,
                )
            )
        )
    }
}

/** Screenshot tests provide artwork synchronously through this. */
val LocalArtPreview = staticCompositionLocalOf<((ArtKey) -> ImageBitmap?)?> { null }
