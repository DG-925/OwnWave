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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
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
    listOf(Color(0xFF3B2A7A), Color(0xFF0E5E6F)),
    listOf(Color(0xFF6B2150), Color(0xFF2B1F5C)),
    listOf(Color(0xFF14532D), Color(0xFF134E4A)),
    listOf(Color(0xFF7C2D12), Color(0xFF581C87)),
    listOf(Color(0xFF1E3A8A), Color(0xFF312E81)),
    listOf(Color(0xFF4C1D95), Color(0xFF9D174D)),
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
        if (!loaded && LocalArtPreview.current == null) {
            Icon(
                icon, null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(sizeHint * 0.36f)
            )
        }
        val previewArt = art?.let { LocalArtPreview.current?.invoke(it) }
        if (previewArt != null) {
            Image(previewArt, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (art != null) {
            val request = remember(art, px) {
                ImageRequest.Builder(ctx).data(art).size(px).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

val ArtistIcon = Icons.Rounded.Person

/** Screenshot tests provide artwork synchronously through this. */
val LocalArtPreview = staticCompositionLocalOf<((ArtKey) -> ImageBitmap?)?> { null }
