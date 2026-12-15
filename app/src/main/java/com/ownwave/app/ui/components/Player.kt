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

/** Floating glass pill: spinning round cover with a progress ring, title, play and next. */
@Composable
fun MiniPlayer(song: Song, modifier: Modifier = Modifier) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val state by app.player.state.collectAsState()
    val position by rememberPlaybackPosition(state.isPlaying, song.id, 500)
    val progress = if (state.durationMs > 0) (position.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    var dragX by remember { mutableFloatStateOf(0f) }
    val animatedDrag by animateFloatAsState(dragX, label = "drag")
    val spin = rememberSpin(state.isPlaying, 12_000)

    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .then(modifier)
            .glass(RoundedCornerShape(30.dp), 0.06f)
            .clickable { nav.openNowPlaying() }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragX < -120) app.player.next() else if (dragX > 120) app.player.previous()
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                ) { _, amount -> dragX = (dragX + amount).coerceIn(-300f, 300f) }
            }
            .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // round cover inside a progress ring
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 2.5.dp.toPx()
                drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, style = Stroke(w))
                drawArc(Color.White, -90f, 360f * progress, false, style = Stroke(w, cap = StrokeCap.Round))
            }
            Artwork(song.art, Modifier.size(39.dp).graphicsLayer { rotationZ = spin }, CircleShape, sizeHint = 44.dp)
        }
        Spacer(Modifier.width(12.dp))
        AnimatedContent(
            targetState = song,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it.id },
            modifier = Modifier.weight(1f).graphicsLayer { translationX = animatedDrag * 0.4f },
            label = "mini"
        ) { s ->
            Column {
                Text(s.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(
            Modifier.size(42.dp).background(Color.White, CircleShape).clickable { app.player.togglePlay() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/pause", tint = Color.Black, modifier = Modifier.size(24.dp))
        }
        IconButton(onClick = { app.player.next() }, enabled = state.hasNext) {
            Icon(Icons.Rounded.SkipNext, "Next")
        }
    }
}

