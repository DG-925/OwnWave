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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Insights
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.IconButton
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Album
import com.ownwave.app.data.Artist
import com.ownwave.app.data.Mix
import com.ownwave.app.data.Mixes
import com.ownwave.app.data.Song
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.MosaicArt
import com.ownwave.app.ui.components.PlaylistArt
import com.ownwave.app.ui.components.pressScale
import com.ownwave.app.ui.theme.Wave
import java.util.Calendar

private enum class HomeFilter(val label: String) { All("All"), Playlists("Playlists"), Albums("Albums"), Artists("Artists"), Songs("Songs") }

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun HomeScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val recentIds by app.history.recent.collectAsState()
    val counts by app.history.playCounts.collectAsState()
    val scanning by app.music.scanning.collectAsState()
    val playlists by app.playlists.playlists.collectAsState()
    val liked by app.history.liked.collectAsState()
    val state by app.player.state.collectAsState()
    var filter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    val current = state.currentId?.let { library.songsById[it] }
    val glow = rememberArtColor(current?.art ?: library.albums.firstOrNull()?.art, Color(0xFF3A3A3A))

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val recentAlbums = remember(library, recentIds) {
        recentIds.mapNotNull { library.songsById[it]?.albumId }.distinct().mapNotNull { library.albumsById[it] }
            .let { if (it.size < 8) (it + library.albums).distinctBy { a -> a.id } else it }
    }
    val quickTiles = remember(recentAlbums, playlists, liked) {
        buildList<@Composable (Modifier) -> Unit> {
            add { m -> QuickTile("Liked Songs", m, { nav.openLiked() }) { a -> LikedArt(a) } }
            playlists.take(3).forEach { p -> add { m -> QuickTile(p.name, m, { nav.openPlaylist(p.id) }) { a -> PlaylistArt(p, library, a, RoundedCornerShape(0.dp), 56.dp) } } }
            recentAlbums.forEach { al -> add { m -> QuickTile(al.title, m, { nav.openAlbum(al.id) }) { a -> Artwork(al.art, a, RoundedCornerShape(0.dp), sizeHint = 56.dp) } } }
        }.take(8)
    }
    val mixes = remember(library, counts) { Mixes.daily(library, counts) }
    val newAlbums = remember(library) { library.albums.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }.take(12) }
    val topArtists = remember(library, counts) {
        library.artists.filterNot { it.name.startsWith("Unknown") }
            .sortedByDescending { a -> a.songs.sumOf { counts[it.id] ?: 0 } * 1000 + a.songs.size }.take(15)
    }
    val onRepeat = remember(library, counts) {
        counts.entries.sortedByDescending { it.value }.mapNotNull { library.songsById[it.key] }.take(15)
    }
    val rediscover = remember(library, counts, recentIds) { Mixes.rediscover(library, counts, recentIds) }
    val recentlyPlayed = remember(library, recentIds) { recentIds.mapNotNull { library.songsById[it] }.take(15) }
    val show = { f: HomeFilter -> filter == HomeFilter.All || filter == f }

    Box(Modifier.fillMaxSize()) {
        // soft colour glow behind the top of the page
        Box(
            Modifier.fillMaxWidth().height(320.dp)
                .background(Brush.verticalGradient(0f to lerp(glow, Color.Black, 0.35f).copy(alpha = 0.9f), 1f to Wave.Background))
        )
        Column(Modifier.fillMaxSize()) {
            // pinned header: logo, filter chips, settings
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.GraphicEq, "Own Wave", tint = Color.White, modifier = Modifier.size(30.dp))
                LazyRow(
                    Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(HomeFilter.entries) { f ->
                        val sel = f == filter
                        val bg by animateColorAsState(if (sel) Wave.Green else Color.White.copy(alpha = 0.12f), label = "chip")
                        Text(
                            f.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Color.Black else Color.White,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(bg)
                                .clickable { filter = f }.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
                IconButton(onClick = { nav.openStats() }) { Icon(Icons.Rounded.Insights, "Your Stats", tint = Color.White) }
                IconButton(onClick = { nav.openSettings() }) { Icon(Icons.Rounded.Settings, "Settings", tint = Color.White) }
            }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshing = true; scope.launch { app.music.scan(); refreshing = false } },
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Column(Modifier.fillMaxWidth()) {
                Text(greeting, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 12.dp))

                if (filter == HomeFilter.All && library.songs.isNotEmpty()) {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickTiles.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { it(Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    // Spotify import shortcut
                    Row(
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f)).clickable { nav.openImport() }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(40.dp).background(Wave.Green, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Link, null, tint = Color.Black)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Import a Spotify playlist", style = MaterialTheme.typography.titleSmall)
                            Text("See which songs you have and which you're missing", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Wave.TextSecondary)
                    }
                }
            }
        }

        if (library.loaded && library.songs.isEmpty()) {
            item {
                EmptyState(
                    if (scanning) "Scanning your music…" else "No music on this phone yet",
                    "Add songs to your phone (e.g. the Music or Download folder) and they'll show up here."
                )
            }
            return@LazyColumn
        }

        if (show(HomeFilter.Playlists) && mixes.isNotEmpty()) {
            item { Heading("Made for you") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(mixes, key = { it.index }) { MixCard(it) }
                }
            }
        }

        if (show(HomeFilter.Playlists) && filter == HomeFilter.Playlists) {
            item { Heading("Your playlists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { Card("Liked Songs", "${liked.size} songs", { nav.openLiked() }) { m -> LikedArt(m) } }
                    items(playlists, key = { it.id }) { p ->
                        Card(p.name, "${p.songIds.size} songs", { nav.openPlaylist(p.id) }) { m -> PlaylistArt(p, library, m, RoundedCornerShape(0.dp), 150.dp) }
                    }
                }
            }
        }

        if (show(HomeFilter.Albums) && newAlbums.isNotEmpty()) {
            item { Heading("Recently added") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(newAlbums, key = { it.id }) { AlbumCard(it) }
                }
            }
        }

        if (show(HomeFilter.Songs) && recentlyPlayed.isNotEmpty()) {
            item { Heading("Recently played") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(recentlyPlayed, key = { _, s -> "rp${s.id}" }) { i, s ->
                        Card(s.title, s.artist, { app.player.play(recentlyPlayed, i) }) { m -> Artwork(s.art, m, RoundedCornerShape(0.dp), sizeHint = 150.dp) }
                    }
                }
            }
        }

        if (show(HomeFilter.Playlists)) {
            item { Heading("Smart playlists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(com.ownwave.app.data.SmartList.entries) { sl -> SmartChip(sl) { nav.openSmart(sl.name) } }
                }
            }
        }

        if (show(HomeFilter.Songs) && onRepeat.isNotEmpty()) {
            item { Heading("On repeat") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(onRepeat, key = { _, s -> "o${s.id}" }) { i, s ->
                        Card(s.title, s.artist, { app.player.play(onRepeat, i) }) { m -> Artwork(s.art, m, RoundedCornerShape(0.dp), sizeHint = 150.dp) }
                    }
                }
            }
        }

        if (show(HomeFilter.Artists) && topArtists.isNotEmpty()) {
            item { Heading("Your top artists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(topArtists, key = { it.name }) { ArtistCircle(it) }
                }
            }
        }

        if (show(HomeFilter.Songs) && rediscover.size >= 4) {
            item { Heading("Rediscover") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(rediscover, key = { _, s -> "r${s.id}" }) { i, s ->
                        Card(s.title, s.artist, { app.player.play(rediscover, i) }) { m -> Artwork(s.art, m, RoundedCornerShape(0.dp), sizeHint = 150.dp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    }
        }
    }
}

private val smartColors = listOf(
    listOf(Color(0xFF1FDF64), Color(0xFF0B6E3A)), listOf(Color(0xFF3D8BFF), Color(0xFF1B3D8F)),
    listOf(Color(0xFFFF9F2E), Color(0xFFA34A00)), listOf(Color(0xFFA374FF), Color(0xFF4A2A99)),
    listOf(Color(0xFFFF5FA2), Color(0xFF9B1650)),
)

/** Colourful tile for an automatic playlist. */
@Composable
private fun SmartChip(list: com.ownwave.app.data.SmartList, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 150.dp, height = 84.dp).pressScale(onClick).clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(smartColors[list.ordinal % smartColors.size]))
            .padding(12.dp)
    ) {
        Text(list.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2)
    }
}

@Composable
private fun Heading(title: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp))
}

@Composable
private fun LikedArt(m: Modifier) {
    Box(m.background(Brush.linearGradient(listOf(Color(0xFF4F3BB8), Color(0xFFB8B0E0)))), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Favorite, null, tint = Color.White)
    }
}

/** Two-column shortcut tile: square art on the left, bold title. */
@Composable
private fun QuickTile(title: String, modifier: Modifier, onClick: () -> Unit, art: @Composable (Modifier) -> Unit) {
    Row(
        modifier.height(56.dp).pressScale(onClick).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.1f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        art(Modifier.size(56.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
private fun Card(title: String, subtitle: String, onClick: () -> Unit, art: @Composable (Modifier) -> Unit) {
    Column(Modifier.width(150.dp).pressScale(onClick)) {
        Box(Modifier.size(150.dp).clip(RoundedCornerShape(6.dp))) { art(Modifier.fillMaxSize()) }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MixCard(mix: Mix) {
    val nav = LocalNavigator.current
    val arts = remember(mix) { mix.songs.distinctBy { it.albumId }.map { it.art }.take(4) }
    Card(mix.title, mix.subtitle, { nav.openMix(mix.index) }) { m ->
        Box(m) {
            MosaicArt(arts, Modifier.fillMaxSize(), RoundedCornerShape(0.dp), 150.dp)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
            Text(mix.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
        }
    }
}

@Composable
fun AlbumCard(album: Album, width: Dp = 150.dp) {
    val nav = LocalNavigator.current
    Column(Modifier.width(width).pressScale { nav.openAlbum(album.id) }) {
        Artwork(album.art, Modifier.size(width), RoundedCornerShape(6.dp), sizeHint = width)
        Spacer(Modifier.height(8.dp))
        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArtistCircle(artist: Artist) {
    val nav = LocalNavigator.current
    Column(Modifier.width(130.dp).pressScale { nav.openArtist(artist.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Artwork(artist.art, Modifier.size(130.dp), CircleShape, sizeHint = 130.dp, icon = ArtistIcon)
        Spacer(Modifier.height(8.dp))
        Text(artist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

