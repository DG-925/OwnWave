package com.ownwave.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.OnlineMusic
import com.ownwave.app.data.Song
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.LocalSelection
import com.ownwave.app.ui.components.SongRow
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import kotlinx.coroutines.delay

enum class OnlineSource(val label: String) { Charts("Top charts"), Free("Free full songs") }

/** Results survive tab switches; keyed by source|genre|query. */
object OnlineCache {
    val results = mutableStateMapOf<String, List<Song>>()
}

suspend fun loadOnline(source: OnlineSource, genreKey: String, query: String): List<Song> {
    val online = OwnWaveApp.instance.online
    return when (source) {
        OnlineSource.Charts -> if (query.isBlank()) online.deezerChart(genreKey) else online.deezerSearch(query)
        OnlineSource.Free -> if (query.isBlank()) online.audiusTrending(genreKey) else online.audiusSearch(query)
    }
}

@Composable
fun OnlineScreen(contentPadding: PaddingValues, initialSource: OnlineSource = OnlineSource.Charts) {
    val app = OwnWaveApp.instance
    val state by app.player.state.collectAsState()
    var source by rememberSaveable { mutableStateOf(initialSource) }
    var genreIndex by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    val genres = if (source == OnlineSource.Charts) OnlineMusic.deezerGenres else OnlineMusic.audiusGenres
    val genre = genres.getOrElse(genreIndex) { genres[0] }
    val key = "${source.name}|${genre.key}|${submitted.trim()}"
    val songs = OnlineCache.results[key]

    LaunchedEffect(query) { delay(600); submitted = query }
    LaunchedEffect(key, retry) {
        if (OnlineCache.results[key] != null && retry == 0) return@LaunchedEffect
        loading = true; error = null
        runCatching { loadOnline(source, genre.key, submitted.trim()) }
            .onSuccess { OnlineCache.results[key] = it }
            .onFailure { error = "Couldn't load music. Check your internet connection." }
        loading = false
    }

    val selection = LocalSelection.current
    SideEffect { selection.visible = songs.orEmpty() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF1C1C1C), Wave.Background)))
                    .statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp)
            ) {
                Text("Online", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (source == OnlineSource.Charts) "Today's famous songs · 30-second previews"
                    else "Full songs, free from independent artists on Audius",
                    style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                // segmented glass switch
                Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(50)).padding(4.dp)) {
                    OnlineSource.entries.forEach { s ->
                        val sel = s == source
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(50))
                                .background(if (sel) Color.White else Color.Transparent)
                                .clickable { if (!sel) { source = s; genreIndex = 0 } }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Color.Black else Wave.TextPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().glass(RoundedCornerShape(14.dp), 0.09f).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Wave.TextSecondary)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text(
                            if (source == OnlineSource.Charts) "Search any song or artist" else "Search free music",
                            color = Wave.TextSecondary
                        )
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submitted = query }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) Icon(Icons.Rounded.Clear, "Clear", modifier = Modifier.clickable { query = ""; submitted = "" })
                }
            }
        }
        if (submitted.isBlank()) item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(genres) { i, g ->
                    val sel = i == genreIndex
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .then(if (sel) Modifier.background(Color.White) else Modifier.glass(RoundedCornerShape(50)))
                            .clickable { genreIndex = i }.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { Text(g.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Color.Black else Wave.TextPrimary) }
                }
            }
        }

        when {
            songs == null && loading -> item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                }
            }
            songs == null && error != null -> item {
                Column(
                    Modifier.padding(16.dp).fillMaxWidth().glass().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.CloudOff, null, modifier = Modifier.size(40.dp), tint = Wave.TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Text(error!!, color = Wave.TextSecondary)
                    TextButton(onClick = { retry++ }) { Text("Try again", color = Color.White) }
                }
            }
            songs != null && songs.isEmpty() -> item {
                Text("No songs found.", color = Wave.TextSecondary, modifier = Modifier.padding(24.dp))
            }
            songs != null -> {
                val top = if (submitted.isBlank()) songs.take(3) else emptyList()
                if (top.isNotEmpty()) item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(top) { i, s -> TopCard(i + 1, s) { app.player.play(songs, i) } }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                itemsIndexed(songs.drop(top.size), key = { _, s -> "o${s.id}" }) { i, s ->
                    SongRow(s, s.id == state.currentId, onClick = { app.player.play(songs, i + top.size) })
                }
                item {
                    Text(
                        if (source == OnlineSource.Charts) "Charts and previews by Deezer. Tap ⋮ → Full song to open it in Spotify or YouTube Music."
                        else "Music streamed from Audius. Songs with ⋮ → Download can be saved to your phone.",
                        style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopCard(rank: Int, song: Song, onClick: () -> Unit) {
    Box(Modifier.size(width = 230.dp, height = 290.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick)) {
        Artwork(song.art, Modifier.fillMaxSize(), RoundedCornerShape(20.dp), sizeHint = 300.dp)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))
            )
        )
        Text(
            "#$rank", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White,
            modifier = Modifier.padding(14.dp)
        )
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp)
                .glass(RoundedCornerShape(14.dp), 0.14f).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(36.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.Black)
            }
        }
    }
}

