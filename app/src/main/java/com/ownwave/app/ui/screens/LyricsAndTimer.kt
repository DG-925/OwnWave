package com.ownwave.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.LyricLine
import com.ownwave.app.data.LyricsRepository
import com.ownwave.app.data.TimedWord
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.ownwave.app.data.Lyrics
import com.ownwave.app.data.Song
import com.ownwave.app.playback.SleepTimer
import com.ownwave.app.ui.components.rememberPlaybackPosition
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import kotlinx.coroutines.delay

/** null while loading / offline. Screenshot tests can inject lyrics through [LocalLyricsPreview]. */
@Composable
fun rememberLyrics(song: Song, version: Int = 0): Lyrics? {
    val preview = LocalLyricsPreview.current
    if (preview != null) return preview(song)
    val app = OwnWaveApp.instance
    return produceState<Lyrics?>(null, song.id, version) { value = null; value = app.lyrics.get(song) }.value
}

val LocalLyricsPreview = androidx.compose.runtime.staticCompositionLocalOf<((Song) -> Lyrics?)?> { null }

fun currentLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
    // binary search: last line whose time <= position
    var lo = 0; var hi = lines.lastIndex; var ans = -1
    while (lo <= hi) {
        val mid = (lo + hi) / 2
        if (lines[mid].timeMs <= positionMs + 300) { ans = mid; lo = mid + 1 } else hi = mid - 1
    }
    return ans
}

/** Compact card under the controls showing the current lyric line. */
@Composable
fun LyricsPill(song: Song, isPlaying: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val lyrics = rememberLyrics(song)
    val position by rememberPlaybackPosition(isPlaying, song.id, 300)
    val line = when (lyrics) {
        is Lyrics.Synced -> currentLineIndex(lyrics.lines, position + OwnWaveApp.instance.lyrics.offset(song.id)).let { i ->
            lyrics.lines.getOrNull(i)?.text?.ifBlank { "♪" } ?: lyrics.lines.firstOrNull { it.text.isNotBlank() }?.text ?: "♪"
        }
        is Lyrics.Plain -> lyrics.text.lineSequence().firstOrNull { it.isNotBlank() } ?: ""
        Lyrics.Instrumental -> "Instrumental"
        Lyrics.NotFound -> "No lyrics found"
        null -> "Lyrics"
    }
    val enabled = lyrics is Lyrics.Synced || lyrics is Lyrics.Plain
    Row(
        modifier.glass(RoundedCornerShape(50), 0.10f)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lyrics, null, modifier = Modifier.size(18.dp), tint = if (enabled) Color.White else Wave.TextSecondary)
        Spacer(Modifier.width(8.dp))
        Text(
            line, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (enabled) Wave.TextPrimary else Wave.TextSecondary
        )
    }
}

@Composable
fun LyricsView(song: Song, isPlaying: Boolean, color: Color, onClose: () -> Unit) {
    val app = OwnWaveApp.instance
    var version by remember { mutableIntStateOf(0) }
    val lyrics = rememberLyrics(song, version)
    var size by remember { mutableIntStateOf(app.settings.getInt("lyrics_size", 1)) }
    var showSync by remember { mutableStateOf(false) }
    var shareLine by remember { mutableStateOf<String?>(null) }
    shareLine?.let { line -> com.ownwave.app.ui.components.LyricCardSheet(song, line) { shareLine = null } }
    val offsets by app.lyrics.offsets.collectAsState()
    val offset = offsets[song.id] ?: 0L
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Wave.Background)) {
        com.ownwave.app.ui.components.MovingBackdrop(song.art, isPlaying, rememberArtColor(song.art), Modifier.matchParentSize(), dark = 0.62f)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close", modifier = Modifier.size(32.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextPrimary.copy(alpha = 0.7f), maxLines = 1)
                }
                // text size: S / M / L / XL
                IconButton(onClick = { size = (size + 1) % 4; app.settings.edit().putInt("lyrics_size", size).apply() }) {
                    Icon(Icons.Rounded.FormatSize, "Text size")
                }
                IconButton(onClick = { showSync = !showSync }) {
                    Icon(Icons.Rounded.Timer, "Fix timing", tint = if (offset != 0L || showSync) Wave.Green else Color.White)
                }
            }
            androidx.compose.animation.AnimatedVisibility(showSync) {
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.1f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { app.lyrics.setOffset(song.id, offset - 500) }) { Text("−0.5s", color = Color.White) }
                    Text(
                        if (offset == 0L) "In sync" else "%+.1fs".format(offset / 1000f),
                        style = MaterialTheme.typography.labelLarge, color = Wave.Green, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    TextButton(onClick = { app.lyrics.setOffset(song.id, offset + 500) }) { Text("+0.5s", color = Color.White) }
                    TextButton(onClick = { app.lyrics.setOffset(song.id, 0) }) { Text("Reset", color = Wave.TextSecondary) }
                    TextButton(onClick = { app.lyrics.forget(song.id); version++ }) { Text("Search again", color = Wave.Green) }
                }
            }
            when (lyrics) {
                is Lyrics.Synced -> SyncedLyrics(song, lyrics.lines, isPlaying, size, onShare = { shareLine = it }) { app.player.seekTo(it) }
                is Lyrics.Plain -> Text(
                    lyrics.text,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = lyricSizes[size].sp, lineHeight = (lyricSizes[size] + 12).sp),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)
                )
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No lyrics for this song", color = Wave.TextSecondary)
                }
            }
        }
    }
}

private val lyricSizes = listOf(20, 24, 29, 34)

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun SyncedLyrics(song: Song, lines: List<LyricLine>, isPlaying: Boolean, size: Int, onShare: (String) -> Unit, onSeek: (Long) -> Unit) {
    val karaoke = remember { OwnWaveApp.instance.settings.getBoolean("karaoke", true) }
    // fast updates only while this screen is open, so the word fill looks smooth
    val rawPosition by rememberPlaybackPosition(isPlaying, song.id, if (karaoke) 60 else 150)
    val offsets by OwnWaveApp.instance.lyrics.offsets.collectAsState()
    val position = rawPosition + (offsets[song.id] ?: 0L)
    val current = currentLineIndex(lines, position)
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val offsetPx = with(density) { (maxHeight * 0.3f).roundToPx() }
        // while you scroll yourself, auto-scroll waits a few seconds before catching up
        var userUntil by remember { mutableLongStateOf(0L) }
        LaunchedEffect(listState) {
            listState.interactionSource.interactions.collect { i ->
                if (i is androidx.compose.foundation.interaction.DragInteraction.Start) userUntil = Long.MAX_VALUE
                if (i is androidx.compose.foundation.interaction.DragInteraction.Stop || i is androidx.compose.foundation.interaction.DragInteraction.Cancel)
                    userUntil = System.currentTimeMillis() + 3_000
            }
        }
        LaunchedEffect(current, userUntil) {
            if (current < 0) return@LaunchedEffect
            val wait = userUntil - System.currentTimeMillis()
            if (wait > 0) { if (wait > 60_000) return@LaunchedEffect; kotlinx.coroutines.delay(wait) }
            listState.animateScrollToItem(current, -offsetPx)
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = maxHeight * 0.6f),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // fade lines in/out at the top and bottom edges
                    drawRect(
                        Brush.verticalGradient(0f to Color.Transparent, 0.08f to Color.Black, 0.85f to Color.Black, 1f to Color.Transparent),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                    )
                }
        ) {
            itemsIndexed(lines) { i, line ->
                val active = i == current
                val passed = i < current
                val alpha by animateFloatAsState(if (active) 1f else if (passed) 0.45f else 0.6f, tween(300), label = "a")
                val c by animateColorAsState(if (active) Color.White else Wave.TextPrimary, label = "c")
                val words = remember(lines, i) { if (karaoke) LyricsRepository.timedWords(lines, i) else emptyList() }
                if (active && words.isNotEmpty()) {
                    // karaoke: sung words bright, the word being sung fades in, the rest waits dimmed
                    Text(
                        karaokeText(words, position),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = lyricSizes[size].sp, lineHeight = (lyricSizes[size] + 10).sp),
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.fillMaxWidth().combinedClickable(onLongClick = { onShare(line.text) }) { onSeek(line.timeMs) }
                    )
                } else {
                    Text(
                        line.text.ifBlank { "♪" },
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = lyricSizes[size].sp, lineHeight = (lyricSizes[size] + 10).sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = c,
                        modifier = Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha }
                            .combinedClickable(onLongClick = { if (line.text.isNotBlank()) onShare(line.text) }) { onSeek(line.timeMs) }
                    )
                }
            }
        }
    }
}

private val Unsung = Color.White.copy(alpha = 0.38f)

/** Builds the current line with each word coloured by how far it has been sung. */
fun karaokeText(words: List<TimedWord>, positionMs: Long) = buildAnnotatedString {
    words.forEachIndexed { k, w ->
        val progress = when {
            positionMs >= w.endMs -> 1f
            positionMs <= w.startMs -> 0f
            else -> (positionMs - w.startMs).toFloat() / (w.endMs - w.startMs).coerceAtLeast(1)
        }
        withStyle(SpanStyle(color = lerp(Unsung, Color.White, progress))) { append(w.text) }
        if (k < words.lastIndex) append(" ")
    }
}

@Composable
fun SleepTimerButton(onClick: () -> Unit) {
    val app = OwnWaveApp.instance
    val timer by app.player.sleepTimer.collectAsState()
    val remaining by produceState<String?>(null, timer) {
        while (true) {
            value = when (val t = timer) {
                is SleepTimer.At -> ((t.endsAtMs - System.currentTimeMillis()) / 60_000 + 1).coerceAtLeast(1).let { "${it}m" }
                SleepTimer.EndOfTrack -> "end"
                null -> null
            }
            if (timer !is SleepTimer.At) break
            delay(15_000)
        }
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Bedtime, "Sleep timer", tint = if (timer != null) Color.White else Color.White.copy(alpha = 0.55f))
        remaining?.let {
            Spacer(Modifier.width(4.dp))
            Text(it, style = MaterialTheme.typography.labelMedium, color = Wave.Cyan)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(onDismiss: () -> Unit) {
    val app = OwnWaveApp.instance
    val timer by app.player.sleepTimer.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Wave.Surface) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Text("Sleep timer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Text(
                "Music fades out and pauses.", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            listOf(5, 15, 30, 45, 60, 90).forEach { m ->
                SheetOption("$m minutes", false) { app.player.setSleepTimer(m); onDismiss() }
            }
            SheetOption("End of this song", timer == SleepTimer.EndOfTrack) { app.player.sleepAtEndOfTrack(); onDismiss() }
            if (timer != null) SheetOption("Turn off timer", false, Wave.Danger) { app.player.cancelSleepTimer(); onDismiss() }
        }
    }
}

@Composable
private fun SheetOption(text: String, selected: Boolean, color: Color = Wave.TextPrimary, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (selected) Wave.Cyan else color, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.Check, null, tint = Wave.Cyan)
    }
}

/** Glass card at the bottom of the player with the current and next lyric line. */
@Composable
fun LyricsCard(song: Song, isPlaying: Boolean, onOpen: () -> Unit, onQueue: () -> Unit, onSleep: () -> Unit = {}, color: Color = Wave.SurfaceHigh, onSpeed: () -> Unit = {}) {
    val lyrics = rememberLyrics(song)
    val position by rememberPlaybackPosition(isPlaying, song.id, 300)
    val (now, next) = when (lyrics) {
        is Lyrics.Synced -> {
            val i = currentLineIndex(lyrics.lines, position + OwnWaveApp.instance.lyrics.offset(song.id))
            val cur = lyrics.lines.getOrNull(i)?.text?.ifBlank { "♪" } ?: lyrics.lines.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
            cur to lyrics.lines.drop(i + 1).firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
        }
        is Lyrics.Plain -> lyrics.text.lineSequence().filter { it.isNotBlank() }.take(2).toList().let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
        Lyrics.Instrumental -> "Instrumental" to ""
        Lyrics.NotFound -> "No lyrics for this song" to ""
        null -> "Looking for lyrics…" to ""
    }
    val enabled = lyrics is Lyrics.Synced || lyrics is Lyrics.Plain
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .background(color, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onOpen)
            .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 14.dp)
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp).size(width = 36.dp, height = 4.dp).background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(2.dp)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Lyrics", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            val sp by OwnWaveApp.instance.player.speed.collectAsState()
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onSpeed).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Speed, "Playback speed", tint = if (sp.first != 1f || sp.second != 1f) Wave.Green else Color.White.copy(alpha = 0.7f))
                if (sp.first != 1f) Text("${sp.first}×", style = MaterialTheme.typography.labelMedium, color = Wave.Green, modifier = Modifier.padding(start = 3.dp))
            }
            SleepTimerButton(onSleep)
            IconButton(onClick = onQueue) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue") }
        }
        Text(now, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (enabled) Wave.Ink else Wave.TextSecondary)
        if (next.isNotEmpty()) Text(next, style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
