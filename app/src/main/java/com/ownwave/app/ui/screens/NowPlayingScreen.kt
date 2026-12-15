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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.ownwave.app.ui.components.ArtBackdrop
import com.ownwave.app.ui.theme.glass
import com.ownwave.app.data.OnlineMusic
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

/** Keeps just a hint of the cover's hue so the UI stays black & white. */
private fun mono(c: Color): Color {
    val l = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return lerp(Color(l, l, l), c, 0.18f)
}

/** Extracts a mood color from the cover art, darkened so white text stays readable. */
@Composable
fun rememberArtColor(art: ArtKey?, fallback: Color = Color(0xFF2A2A2A)): Color {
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

    // drag down to dismiss
    val offsetY = remember { Animatable(0f) }
    val dismissPx = with(density) { 160.dp.toPx() }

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
        ArtBackdrop(song.art, Modifier.matchParentSize(), dim = 0.35f)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // top bar
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close", modifier = Modifier.size(32.dp)) }
                Column(
                    Modifier.weight(1f).clickable(enabled = !song.isOnline) { onClose(); nav.openAlbum(song.albumId) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        when {
                            song.isPreview -> "PREVIEW FROM TOP CHARTS"
                            song.isOnline -> "STREAMING FROM AUDIUS"
                            else -> "PLAYING FROM ALBUM"
                        }, style = MaterialTheme.typography.labelSmall, color = Wave.TextPrimary.copy(alpha = 0.7f), letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing * 1.5f)
                    Text(song.album, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SongMenuButton(song, tint = Wave.TextPrimary)
            }

            Spacer(Modifier.weight(0.6f))

            // artwork, swipe left/right to change songs
            var dragX by remember { mutableFloatStateOf(0f) }
            val animX by animateFloatAsState(dragX, spring(stiffness = 600f), label = "artX")
            val artScale by animateFloatAsState(if (state.isPlaying) 1f else 0.88f, spring(dampingRatio = 0.6f, stiffness = 300f), label = "artScale")
            AnimatedContent(
                targetState = song,
                contentKey = { it.id },
                transitionSpec = { (fadeIn(tween(250)) + scaleIn(initialScale = 0.94f)) togetherWith fadeOut(tween(150)) },
                label = "art"
            ) { s ->
                Artwork(
                    s.art,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            translationX = animX
                            scaleX = artScale; scaleY = artScale
                            rotationZ = animX / 60f
                        }
                        .shadow(24.dp, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragX < -150) app.player.next() else if (dragX > 150) app.player.previous()
                                    dragX = 0f
                                },
                                onDragCancel = { dragX = 0f }
                            ) { change, amount -> change.consume(); dragX += amount }
                        },
                    RoundedCornerShape(16.dp),
                    sizeHint = 600.dp
                )
            }

            Spacer(Modifier.weight(0.6f))

            // title row
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000)
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = Wave.TextSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = !song.isOnline) { onClose(); nav.openArtist(song.artist) }
                    )
                    if (song.isPreview) FullSongChip(song)
                }
                val isLiked = song.id in liked
                val heartScale by animateFloatAsState(if (isLiked) 1.15f else 1f, spring(dampingRatio = 0.35f), label = "heart")
                IconButton(onClick = { app.history.toggleLike(song.id) }) {
                    Icon(
                        if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp).graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            SeekBar(song, state.isPlaying, state.durationMs.takeIf { it > 0 } ?: song.durationMs)
            Spacer(Modifier.height(8.dp))

            // transport
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { app.player.toggleShuffle() }) {
                    ToggleIcon(Icons.Rounded.Shuffle, "Shuffle", state.shuffle)
                }
                IconButton(onClick = { app.player.previous() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(40.dp))
                }
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color.White).clickable { app.player.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(state.isPlaying, label = "pp", transitionSpec = { scaleIn() togetherWith fadeOut() }) { playing ->
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/pause",
                            tint = Color.Black, modifier = Modifier.size(40.dp)
                        )
                    }
                }
                IconButton(onClick = { app.player.next() }, enabled = state.hasNext || state.repeatMode != Player.REPEAT_MODE_OFF, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", modifier = Modifier.size(40.dp))
                }
                IconButton(onClick = { app.player.cycleRepeat() }) {
                    ToggleIcon(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat",
                        state.repeatMode != Player.REPEAT_MODE_OFF
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SleepTimerButton { showSleep = true }
                Spacer(Modifier.width(8.dp))
                LyricsPill(song, state.isPlaying, Modifier.weight(1f)) { showLyrics = true }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { showQueue = true }) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue")
                }
            }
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
            Text("Up next", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.queueIndex.coerceAtLeast(0))
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().height(520.dp)) {
                itemsIndexed(state.queue, key = { i, id -> "$i-$id" }) { i, id ->
                    val s = library.songsById[id] ?: app.song(id) ?: return@itemsIndexed
                    val current = i == state.queueIndex
                    Row(
                        Modifier.fillMaxWidth().clickable { app.player.skipToQueueIndex(i) }.padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Artwork(s.art, Modifier.size(44.dp), RoundedCornerShape(6.dp), sizeHint = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, color = if (current) Wave.Cyan else Wave.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (current) Icon(Icons.Rounded.GraphicEq, null, tint = Wave.Cyan, modifier = Modifier.padding(12.dp))
                        else IconButton(onClick = { app.player.removeFromQueue(i) }) { Icon(Icons.Rounded.Close, "Remove", tint = Wave.TextSecondary) }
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
        Icon(icon, label, tint = if (on) Color.White else Color.White.copy(alpha = 0.45f))
        Box(Modifier.padding(top = 3.dp).size(4.dp).background(if (on) Color.White else Color.Transparent, CircleShape))
    }
}

/** For 30-second previews: open the full song in a streaming app. */
@Composable
fun FullSongChip(song: Song) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = 8.dp)) {
        Row(
            Modifier.glass(RoundedCornerShape(50)).clickable { open = true }.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("30-sec preview · Play full song", style = MaterialTheme.typography.labelMedium)
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.padding(start = 6.dp).size(14.dp))
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = Wave.SurfaceHigh, shape = RoundedCornerShape(14.dp)) {
            listOf("Spotify" to OnlineMusic.spotifySearch(song), "YouTube Music" to OnlineMusic.youtubeMusicSearch(song)).forEach { (name, url) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text("Open in $name") },
                    onClick = {
                        open = false
                        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(song: Song, isPlaying: Boolean, durationMs: Long) {
    val app = OwnWaveApp.instance
    val position by rememberPlaybackPosition(isPlaying, song.id)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val fraction = dragging ?: if (durationMs > 0) (position.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { app.player.seekTo((it * durationMs).toLong()) }
                dragging = null
            },
            thumb = {
                val size by animateFloatAsState(if (dragging != null) 18f else 13f, label = "thumb")
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(size.dp).shadow(2.dp, CircleShape).background(Color.White, CircleShape))
                }
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = SliderDefaults.colors(activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                    modifier = Modifier.height(4.dp)
                )
            },
            modifier = Modifier.fillMaxWidth().height(28.dp)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = dragging?.let { (it * durationMs).toLong() } ?: position
            Text(formatDuration(shown), style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary)
            Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary)
        }
    }
}
