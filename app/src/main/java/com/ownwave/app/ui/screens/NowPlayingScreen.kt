package com.ownwave.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import android.graphics.drawable.BitmapDrawable
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.ArtKey
import com.ownwave.app.data.Song
import com.ownwave.app.data.formatDuration
import com.ownwave.app.ui.components.Artwork
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.runtime.rememberUpdatedState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.ownwave.app.ui.components.WavySeekBar
import com.ownwave.app.ui.components.scallopShape
import com.ownwave.app.ui.components.rememberSpin
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.border
import com.ownwave.app.ui.components.ArtBackdrop
import com.ownwave.app.ui.theme.glass
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import com.ownwave.app.ui.components.LocalArtPreview
import androidx.compose.ui.graphics.asAndroidBitmap
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.SongMenuButton
import com.ownwave.app.ui.components.rememberPlaybackPosition
import com.ownwave.app.ui.theme.Wave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Softens the cover's colour a little so white text always reads well on it. */
private fun mono(c: Color): Color {
    val l = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return lerp(Color(l, l, l), c, 0.8f)
}

/** Extracts a mood color from the cover art, darkened so white text stays readable. */
@Composable
fun rememberArtColor(art: ArtKey?, fallback: Color = Color(0xFF3B3B3B)): Color {
    val ctx = LocalContext.current
    val preview = LocalArtPreview.current
    if (preview != null) {
        return remember(art) {
            art?.let(preview)?.asAndroidBitmap()?.let { bmp ->
                val p = Palette.from(bmp).generate()
                (p.vibrantSwatch ?: p.dominantSwatch)?.let { mono(lerp(Color(it.rgb), Color.Black, 0.35f)) }
            } ?: fallback
        }
    }
    var color by remember { mutableStateOf(fallback) }
    LaunchedEffect(art) {
        if (art == null) return@LaunchedEffect
        val result = ctx.imageLoader.execute(
            ImageRequest.Builder(ctx).data(art).size(128).allowHardware(false).memoryCacheKey("palette:${art.albumId}").build()
        )
        val bmp = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        color = if (bmp == null) fallback else withContext(Dispatchers.Default) {
            val p = Palette.from(bmp).maximumColorCount(16).generate()
            val swatch = p.vibrantSwatch ?: p.darkVibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch
            swatch?.let { mono(lerp(Color(it.rgb), Color.Black, 0.35f)) } ?: fallback
        }
    }
    return animateColorAsState(color, tween(600), label = "artColor").value
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(song: Song, onClose: () -> Unit, startWithLyrics: Boolean = false) {
    val app = OwnWaveApp.instance
    val ctx = LocalContext.current
    val nav = LocalNavigator.current
    val state by app.player.state.collectAsState()
    val liked by app.history.liked.collectAsState()
    val library by app.music.library.collectAsState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val color = rememberArtColor(song.art)
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(startWithLyrics) }
    var showSleep by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)
    val haptics = LocalHapticFeedback.current
    var heartBurst by remember { mutableIntStateOf(0) }
    var showSpeed by remember { mutableStateOf(false) }
    if (showSpeed) com.ownwave.app.ui.components.SpeedSheet { showSpeed = false }

    // drag down to dismiss
    val offsetY = remember { Animatable(0f) }
    val dismissPx = with(density) { 160.dp.toPx() }

    // the record-like cover turns slowly while music plays, and stops where it is on pause
    val spin = rememberSpin(state.isPlaying, 24_000)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = offsetY.value }
            .background(Wave.Background)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (offsetY.value > dismissPx) onClose()
                            else offsetY.animateTo(0f, spring())
                        }
                    }
                ) { change, amount ->
                    change.consume()
                    scope.launch { offsetY.snapTo((offsetY.value + amount).coerceAtLeast(0f)) }
                }
            }
    ) {
        com.ownwave.app.ui.components.MovingBackdrop(song.art, state.isPlaying, color, Modifier.matchParentSize(), dark = 0.35f)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // top: close, where it's playing from, more
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close", modifier = Modifier.size(30.dp)) }
                Column(
                    Modifier.weight(1f).clickable { onClose(); nav.openAlbum(song.albumId) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("PLAYING FROM ALBUM", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = Color.White.copy(alpha = 0.75f))
                    Text(song.album, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SongMenuButton(song, tint = Color.White)
            }

            Spacer(Modifier.weight(0.5f))

            // big square cover; swipe left/right to change songs
            var dragX by remember { mutableFloatStateOf(0f) }
            val animX by animateFloatAsState(dragX, spring(stiffness = 600f), label = "artX")
            val artScale by animateFloatAsState(if (state.isPlaying) 1f else 0.9f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "artScale")
            AnimatedContent(
                targetState = song,
                contentKey = { it.id },
                transitionSpec = { (fadeIn(tween(250)) + scaleIn(initialScale = 0.94f)) togetherWith fadeOut(tween(150)) },
                label = "art",
                modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth()
            ) { s ->
                Box(contentAlignment = Alignment.Center) {
                    Artwork(
                        s.art,
                        Modifier.fillMaxWidth().aspectRatio(1f)
                            .graphicsLayer { translationX = animX; scaleX = artScale; scaleY = artScale }
                            .shadow(24.dp, RoundedCornerShape(8.dp))
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        if (dragX < -150) app.player.next() else if (dragX > 150) app.player.previous()
                                        dragX = 0f
                                    },
                                    onDragCancel = { dragX = 0f }
                                ) { change, amount -> change.consume(); dragX += amount }
                            }
                            // double-tap the cover to like it
                            .pointerInput(s.id) {
                                detectTapGestures(onDoubleTap = {
                                    if (!app.history.isLiked(s.id)) app.history.toggleLike(s.id)
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    heartBurst++
                                })
                            },
                        RoundedCornerShape(8.dp),
                        sizeHint = 600.dp
                    )
                    HeartBurst(heartBurst)
                }
            }

            Spacer(Modifier.weight(0.5f))

            // title on the left, add-to-Liked on the right
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000)
                    )
                    Text(
                        song.artist, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onClose(); nav.openArtist(song.artist) }
                    )
                }
                val isLiked = song.id in liked
                val heartScale by animateFloatAsState(if (isLiked) 1.15f else 1f, spring(dampingRatio = 0.35f), label = "heart")
                IconButton(onClick = { app.history.toggleLike(song.id) }) {
                    Icon(
                        if (isLiked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                        if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                        tint = if (isLiked) Wave.Green else Color.White,
                        modifier = Modifier.size(28.dp).graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SeekBar(song, state.isPlaying, state.durationMs.takeIf { it > 0 } ?: song.durationMs)
            Spacer(Modifier.height(8.dp))

            // controls: plain icons around a big black play button
            Row(
                Modifier.padding(horizontal = 24.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { app.player.cycleRepeat() }) {
                    ToggleIcon(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat",
                        state.repeatMode != Player.REPEAT_MODE_OFF
                    )
                }
                IconButton(onClick = { app.player.previous() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(34.dp))
                }
                Box(
                    Modifier.size(72.dp).shadow(18.dp, CircleShape).clip(CircleShape).background(Wave.Green).clickable { app.player.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(state.isPlaying, label = "pp", transitionSpec = { scaleIn() togetherWith fadeOut() }) { playing ->
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/pause", tint = Color.Black, modifier = Modifier.size(36.dp))
                    }
                }
                IconButton(onClick = { app.player.next() }, enabled = state.hasNext || state.repeatMode != Player.REPEAT_MODE_OFF, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { app.player.toggleShuffle() }) { ToggleIcon(Icons.Rounded.Shuffle, "Shuffle", state.shuffle) }
            }

            // what comes next
            val nextSong = state.queue.getOrNull(state.queueIndex + 1)?.let { library.songsById[it] }
            if (nextSong != null) {
                Row(
                    Modifier.padding(horizontal = 24.dp, vertical = 2.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .clickable { showQueue = true }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("NEXT", style = MaterialTheme.typography.labelSmall, color = Wave.Green)
                    Spacer(Modifier.width(8.dp))
                    Text("${nextSong.title} · ${nextSong.artist}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(Modifier.weight(0.25f))

            LyricsCard(
                song, state.isPlaying, onOpen = { showLyrics = true }, onQueue = { showQueue = true }, onSleep = { showSleep = true },
                color = lerp(color, Color.Black, 0.25f), onSpeed = { showSpeed = true }
            )
        }
    }

    androidx.compose.animation.AnimatedVisibility(
        visible = showLyrics,
        enter = androidx.compose.animation.slideInVertically { it } + fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { it } + fadeOut(),
    ) {
        LyricsView(song, state.isPlaying, color) { showLyrics = false }
    }

    if (showSleep) SleepTimerSheet { showSleep = false }

    if (showQueue) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = sheetState,
            containerColor = Wave.Surface,
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Up next", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = {
                    val ids = state.queue
                    val p = app.playlists.create("Queue ${java.time.LocalDate.now()}", ids)
                    android.widget.Toast.makeText(ctx, "Saved as \"${p.name}\"", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Save as playlist", color = Wave.Green) }
                androidx.compose.material3.TextButton(onClick = { app.player.clearQueue() }) { Text("Clear", color = Color.White) }
            }
            Text("Hold a song to move it · swipe left to remove", style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.queueIndex.coerceAtLeast(0))
            // stable keys even when the same song is queued twice
            val keys = remember(state.queue) {
                val seen = HashMap<Long, Int>()
                state.queue.map { id -> val n = seen.getOrDefault(id, 0); seen[id] = n + 1; "q$id-$n" }
            }
            val currentKeys by rememberUpdatedState(keys)
            val reorder = rememberReorderableLazyListState(listState) { from, to ->
                val f = currentKeys.indexOf(from.key); val t = currentKeys.indexOf(to.key)
                if (f >= 0 && t >= 0) app.player.moveInQueue(f, t)
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().height(520.dp)) {
                itemsIndexed(state.queue, key = { i, _ -> keys[i] }) { i, id ->
                    val s = library.songsById[id] ?: app.song(id) ?: return@itemsIndexed
                    val current = i == state.queueIndex
                    ReorderableItem(reorder, key = keys[i]) { dragging ->
                        val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                            if (v == SwipeToDismissBoxValue.EndToStart && !current) {
                                app.player.removeFromQueue(currentKeys.indexOf(keys[i])); true
                            } else false
                        })
                        SwipeToDismissBox(
                            state = dismiss, enableDismissFromStartToEnd = false, gesturesEnabled = !current,
                            backgroundContent = {
                                Box(Modifier.fillMaxSize().background(Wave.Danger).padding(end = 24.dp), contentAlignment = Alignment.CenterEnd) {
                                    Icon(Icons.Rounded.Delete, "Remove", tint = Color.White)
                                }
                            }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().background(if (dragging) Wave.SurfaceHigh else Wave.Surface)
                                    .longPressDraggableHandle()
                                    .clickable { app.player.skipToQueueIndex(i) }
                                    .padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Artwork(s.art, Modifier.size(44.dp), RoundedCornerShape(4.dp), sizeHint = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.title, color = Wave.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (current) FontWeight.Bold else FontWeight.Medium)
                                    Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (current) Icon(Icons.Rounded.GraphicEq, "Playing", tint = Color.White, modifier = Modifier.padding(12.dp))
                                Icon(Icons.Rounded.DragHandle, "Drag to move", tint = Wave.TextSecondary,
                                    modifier = Modifier.draggableHandle().padding(12.dp).size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** On = bright with a dot underneath; off = dimmed. Clear without any color. */
@Composable
private fun ToggleIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = if (on) Wave.Green else Color.White.copy(alpha = 0.6f))
        Box(Modifier.padding(top = 3.dp).size(4.dp).background(if (on) Wave.Green else Color.Transparent, CircleShape))
    }
}

@Composable
private fun SeekBar(song: Song, isPlaying: Boolean, durationMs: Long) {
    val app = OwnWaveApp.instance
    val position by rememberPlaybackPosition(isPlaying, song.id)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val fraction = if (durationMs > 0) (position.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        WavySeekBar(
            progress = fraction, playing = isPlaying,
            onSeek = { app.player.seekTo((it * durationMs).toLong()) },
            onDrag = { dragging = it },
            color = Wave.Green, track = Color.White.copy(alpha = 0.25f), wavy = false,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = dragging?.let { (it * durationMs).toLong() } ?: position
            Text(formatDuration(shown), style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary)
            Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary)
        }
    }
}

/** A big heart that pops and fades over the cover after a double-tap. */
@Composable
private fun HeartBurst(trigger: Int) {
    if (trigger == 0) return
    val scale = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        alpha.snapTo(1f); scale.snapTo(0.3f)
        launch { scale.animateTo(1.2f, spring(dampingRatio = 0.4f, stiffness = 400f)) }
        kotlinx.coroutines.delay(500)
        alpha.animateTo(0f, tween(350))
    }
    Icon(
        Icons.Rounded.Favorite, null, tint = Wave.Green,
        modifier = Modifier.size(120.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }
    )
}

@Composable
private fun TimeReadout(song: Song, isPlaying: Boolean, durationMs: Long) {
    val position by rememberPlaybackPosition(isPlaying, song.id, 500)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Text(formatDuration(position), style = MaterialTheme.typography.labelLarge)
        Text("  |  ", style = MaterialTheme.typography.labelLarge, color = Wave.TextSecondary)
        Text(formatDuration(durationMs), style = MaterialTheme.typography.labelLarge, color = Wave.TextSecondary)
    }
}

@Composable
fun GlassCircle(onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 44.dp, content: @Composable () -> Unit) {
    Box(Modifier.size(size).shadow(6.dp, CircleShape).background(Color.Black, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}
