package com.ownwave.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Song
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import kotlinx.coroutines.delay

/** Polls the player position only while something that shows it is on screen. */
@Composable
fun rememberPlaybackPosition(isPlaying: Boolean, songId: Long?, intervalMs: Long = 250): State<Long> {
    val app = OwnWaveApp.instance
    return produceState(app.player.positionMs, isPlaying, songId) {
        value = app.player.positionMs
        while (isPlaying) {
            delay(intervalMs)
            value = app.player.positionMs
        }
    }
}

/** Compact card tinted with the cover's colour: cover, title, like, play/pause, thin progress line. */
@Composable
fun MiniPlayer(song: Song, modifier: Modifier = Modifier) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val state by app.player.state.collectAsState()
    val liked by app.history.liked.collectAsState()
    val position by rememberPlaybackPosition(state.isPlaying, song.id, 500)
    val progress = if (state.durationMs > 0) (position.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    var dragX by remember { mutableFloatStateOf(0f) }
    val animatedDrag by animateFloatAsState(dragX, label = "drag")
    val tint = com.ownwave.app.ui.screens.rememberArtColor(song.art, Color(0xFF3A3A3A))
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier
            .padding(horizontal = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(androidx.compose.ui.graphics.lerp(tint, Color.Black, 0.35f))
            .clickable { nav.openNowPlaying() }
            // swipe up to open the full player
            .pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(
                    onDragEnd = { if (dy < -60) nav.openNowPlaying(); dy = 0f },
                    onDragCancel = { dy = 0f },
                ) { _, amount -> dy += amount }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragX < -120) app.player.next() else if (dragX > 120) app.player.previous()
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                ) { _, amount -> dragX = (dragX + amount).coerceIn(-300f, 300f) }
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = song,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentKey = { it.id },
                modifier = Modifier.weight(1f).graphicsLayer { translationX = animatedDrag * 0.4f },
                label = "mini"
            ) { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Artwork(s.art, Modifier.size(40.dp), RoundedCornerShape(4.dp), sizeHint = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(s.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            val isLiked = song.id in liked
            val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
            IconButton(onClick = { app.history.toggleLike(song.id); haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }) {
                Icon(
                    if (isLiked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                    if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs", tint = if (isLiked) Wave.Green else Color.White
                )
            }
            IconButton(onClick = { app.player.togglePlay() }) {
                Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/pause", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        // thin progress line along the bottom
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp).fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(1.dp)))
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp).fillMaxWidth(progress).height(2.dp).background(Wave.Green, RoundedCornerShape(1.dp)))
    }
}
