package com.ownwave.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Smart
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.SongRow
import com.ownwave.app.ui.theme.Wave
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
private fun PageHeader(title: String, subtitle: String? = null) {
    val nav = LocalNavigator.current
    Row(Modifier.statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Column {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary) }
        }
    }
}

private fun minutes(ms: Long) = ms / 60_000
private fun nice(ms: Long): String {
    val m = minutes(ms)
    return if (m >= 120) "${m / 60} h ${m % 60} min" else "$m min"
}

// ---------------------------------------------------------------- Your Stats

@Composable
fun StatsScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val listened by app.history.listened.collectAsState()
    val daily by app.history.daily.collectAsState()
    val counts by app.history.playCounts.collectAsState()

    val today = LocalDate.now().toEpochDay()
    val monthStart = LocalDate.now().withDayOfMonth(1).toEpochDay()
    val todayMs = daily[today] ?: 0
    val monthMs = daily.filterKeys { it >= monthStart }.values.sum()
    val allMs = daily.values.sum()
    val streak = remember(daily) { var d = today; var n = 0; if ((daily[d] ?: 0) == 0L) d--; while ((daily[d] ?: 0) > 0) { n++; d-- }; n }
    // rank by minutes listened, falling back to play counts for older history
    val score = remember(listened, counts) { (listened.keys + counts.keys).associateWith { (listened[it] ?: 0) + (counts[it] ?: 0) * 1000L } }
    val topSongs = remember(score, library) { score.entries.sortedByDescending { it.value }.mapNotNull { e -> library.songsById[e.key]?.let { it to e.value } }.take(5) }
    val topArtists = remember(score, library) {
        library.songs.groupBy { it.artist }.mapValues { (_, l) -> l.sumOf { score[it.id] ?: 0 } }.filter { it.value > 0 }
            .entries.sortedByDescending { it.value }.take(6).mapNotNull { e -> library.artists.firstOrNull { it.name == e.key } }
    }
    val topAlbums = remember(score, library) {
        library.albums.map { a -> a to a.songs.sumOf { score[it.id] ?: 0 } }.filter { it.second > 0 }.sortedByDescending { it.second }.take(6).map { it.first }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { PageHeader("Your Stats", "How you listen with Own Wave") }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Today", nice(todayMs), Modifier.weight(1f))
                StatCard("This month", nice(monthMs), Modifier.weight(1f))
                StatCard("All time", nice(allMs), Modifier.weight(1f))
            }
        }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFF7A18), Color(0xFFAF002D)))).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color.White, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (streak == 1) "1-day streak" else "$streak-day streak", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(if (streak > 0) "You've listened every day. Keep it going!" else "Play a song today to start a streak.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
        item {
            // last 7 days
            val days = (6 downTo 0).map { today - it }
            val max = days.maxOf { daily[it] ?: 0 }.coerceAtLeast(1)
            Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Wave.Surface).padding(16.dp)) {
                Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    days.forEach { d ->
                        val v = daily[d] ?: 0
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text("${minutes(v)}", style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary)
                            Box(
                                Modifier.padding(vertical = 4.dp).width(20.dp).fillMaxHeight(0.05f + 0.75f * v / max)
                                    .background(if (d == today) Wave.Green else Wave.Green.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            )
                            Text(LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary)
                        }
                    }
                }
                Text("minutes listened per day", style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (topSongs.isEmpty()) {
            item { EmptyState("Your stats will appear here", "Listen to some music and come back.") }
        } else {
            item { Text("Top songs", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp)) }
            itemsIndexed(topSongs) { i, (s, _) ->
                Row(
                    Modifier.fillMaxWidth().clickable { app.player.play(topSongs.map { it.first }, i) }.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${i + 1}", style = MaterialTheme.typography.headlineSmall, color = if (i == 0) Wave.Green else Wave.TextSecondary, modifier = Modifier.width(32.dp))
                    Artwork(s.art, Modifier.size(52.dp), RoundedCornerShape(4.dp), sizeHint = 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${s.artist} • ${counts[s.id] ?: 0} plays • ${nice(listened[s.id] ?: 0)}", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1)
                    }
                }
            }
            if (topArtists.isNotEmpty()) {
                item { Text("Top artists", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(topArtists) { i, a ->
                            Column(Modifier.width(110.dp).clickable { nav.openArtist(a.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    Artwork(a.art, Modifier.size(110.dp), CircleShape, sizeHint = 110.dp, icon = ArtistIcon)
                                    Text("#${i + 1}", fontWeight = FontWeight.Black, fontSize = 15.sp, color = Color.Black,
                                        modifier = Modifier.background(Wave.Green, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (topAlbums.isNotEmpty()) {
                item { Text("Top albums", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(topAlbums) { AlbumCard(it, 130.dp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Wave.Surface).padding(14.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Wave.TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Wave.Green, maxLines = 1)
    }
}

// ---------------------------------------------------------------- duplicates

@Composable
fun DuplicatesScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val library by app.music.library.collectAsState()
    val state by app.player.state.collectAsState()
    val groups = remember(library) { Smart.duplicates(library) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { PageHeader("Duplicates", if (groups.isEmpty()) "No duplicates found" else "${groups.size} songs you have more than once") }
        if (groups.isEmpty()) item { EmptyState("All clean!", "You don't have any song twice.") }
        groups.forEach { g ->
            item {
                Text("${g.first().title} — ${g.size} copies", style = MaterialTheme.typography.titleSmall, color = Wave.Green,
                    modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 2.dp))
            }
            items(g, key = { "d${it.id}" }) { s ->
                Column {
                    SongRow(s, s.id == state.currentId, onClick = { app.player.play(listOf(s)) })
                    Text("📁 ${s.folder}", style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary, modifier = Modifier.padding(start = 80.dp, bottom = 4.dp))
                }
            }
        }
        item {
            Text("Tip: ⋮ → Delete from phone removes the extra copy.", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, modifier = Modifier.padding(16.dp))
        }
    }
}

// ---------------------------------------------------------------- hidden folders & minimum length

@Composable
fun HiddenFoldersScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val folders by app.music.folders.collectAsState()
    var hidden by remember { mutableStateOf(app.music.hiddenFolders) }
    var minSec by remember { mutableIntStateOf(app.music.minDurationSec) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { PageHeader("What counts as music", "Hide voice notes, ringtones and other clips") }
        item {
            Text("Skip audio shorter than", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0, 15, 30, 60, 90)) { s ->
                    val sel = s == minSec
                    Text(
                        if (s == 0) "Keep all" else "$s sec", style = MaterialTheme.typography.labelLarge, color = if (sel) Color.Black else Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) Wave.Green else Color.White.copy(alpha = 0.1f))
                            .clickable { minSec = s; app.music.minDurationSec = s }.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }
        item { Text("Folders (tick to hide)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 4.dp)) }
        items(folders, key = { it.first }) { (path, count) ->
            val isHidden = path in hidden || hidden.any { path.endsWith("/$it") || path.equals(it, true) }
            Row(
                Modifier.fillMaxWidth().clickable {
                    hidden = if (isHidden) hidden.filterNot { path.equals(it, true) || path.endsWith("/$it") }.toSet() else hidden + path
                    app.music.hiddenFolders = hidden
                }.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(isHidden, null, colors = CheckboxDefaults.colors(checkedColor = Wave.Green, checkmarkColor = Color.Black))
                Column(Modifier.weight(1f)) {
                    Text(path.substringAfterLast('/'), style = MaterialTheme.typography.bodyLarge, color = if (isHidden) Wave.TextSecondary else Color.White)
                    Text("$path • $count files", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
