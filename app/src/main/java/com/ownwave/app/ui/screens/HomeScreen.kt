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
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Album
import com.ownwave.app.data.Artist
import com.ownwave.app.data.Library
import com.ownwave.app.data.Mix
import com.ownwave.app.data.Mixes
import com.ownwave.app.data.Playlist
import com.ownwave.app.data.Song
import com.ownwave.app.ui.components.ArtBackdrop
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.MosaicArt
import com.ownwave.app.ui.components.PlaylistArt
import com.ownwave.app.ui.components.rememberPlaybackPosition
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

@Composable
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
    val current = state.currentId?.let { library.songsById[it] ?: app.song(it) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val date = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())) }

    val recentAlbums = remember(library, recentIds) {
        recentIds.mapNotNull { library.songsById[it]?.albumId }.distinct()
            .mapNotNull { library.albumsById[it] }
            .let { if (it.size < 6) (it + library.albums.take(6)).distinctBy { a -> a.id } else it }
            .take(6)
    }
    val quickTiles = remember(recentAlbums, playlists, liked) {
        buildList<@Composable (Modifier) -> Unit> {
            if (liked.isNotEmpty()) add { m -> LikedTile(m) }
            playlists.take(2).forEach { p -> add { m -> PlaylistTile(p, library, m) } }
            recentAlbums.forEach { a -> add { m -> QuickTile(a, m) } }
        }.take(6)
    }
    val mixes = remember(library, counts) { Mixes.daily(library, counts) }
    val newlyAdded = remember(library) { library.albums.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }.take(12) }
    val topArtists = remember(library, counts) {
        library.artists.filterNot { it.name.startsWith("Unknown") }
            .sortedByDescending { a -> a.songs.sumOf { counts[it.id] ?: 0 } * 1000 + a.songs.size }.take(12)
    }
    val mostPlayed = remember(library, counts) {
        counts.entries.sortedByDescending { it.value }.mapNotNull { library.songsById[it.key] ?: app.song(it.key) }.take(12)
    }
    val rediscover = remember(library, counts, recentIds) { Mixes.rediscover(library, counts, recentIds) }

    // Online rows (hidden quietly when offline).
    val chartsKey = "${OnlineSource.Charts.name}|0|"
    val freeKey = "${OnlineSource.Free.name}||"
    val charts = OnlineCache.results[chartsKey]
    val free = OnlineCache.results[freeKey]
    LaunchedEffect(Unit) {
        if (OnlineCache.results[chartsKey] == null) runCatching { loadOnline(OnlineSource.Charts, "0", "") }.onSuccess { OnlineCache.results[chartsKey] = it }
        if (OnlineCache.results[freeKey] == null) runCatching { loadOnline(OnlineSource.Free, "", "") }.onSuccess { OnlineCache.results[freeKey] = it }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Box(
                Modifier.fillMaxWidth().background(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), radius = 900f)
                )
            ) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(date.uppercase(), style = MaterialTheme.typography.labelMedium, color = Wave.TextSecondary, letterSpacing = 1.5.sp)
                        Text(greeting, style = MaterialTheme.typography.headlineLarge)
                    }
                    Box(
                        Modifier.size(44.dp).glass(CircleShape).clickable { nav.openSettings() },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Settings, "Settings") }
                }
            }
        }

        if (library.loaded && library.songs.isEmpty() && charts == null) {
            item {
                EmptyState(
                    if (scanning) "Scanning your music…" else "No music on this phone yet",
                    "Add songs to your phone (e.g. the Music or Download folder), or explore the Online tab."
                )
            }
        }

        item { HeroCard(current, state.isPlaying, library.songs) }

        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { ActionPill("Shuffle all", Icons.Rounded.Shuffle) { app.player.play(library.songs, shuffle = true) } }
                item { ActionPill("All songs", Icons.Rounded.LibraryMusic) { nav.openAllSongs() } }
                item { ActionPill("Liked", Icons.Rounded.Favorite) { nav.openLiked() } }
                item { ActionPill("Online", Icons.Rounded.Public) { nav.openOnline(false) } }
                item { ActionPill("Import playlist", Icons.Rounded.Link) { nav.openImport() } }
            }
        }

        if (quickTiles.isNotEmpty()) item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickTiles.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { it(Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (mixes.isNotEmpty()) {
            item { Header("Made for you", "Fresh mixes every day") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(mixes, key = { it.index }) { MixCard(it) }
                }
            }
        }

        if (!charts.isNullOrEmpty()) {
            item { Header("Top charts today", "Famous songs · previews", action = "See all") { nav.openOnline(false) } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(charts.take(15), key = { _, s -> s.id }) { i, s -> RankedCard(i + 1, s) { app.player.play(charts, i) } }
                }
            }
        }

        if (mostPlayed.isNotEmpty()) {
            item { Header("On repeat") }
            item { SongCarousel(mostPlayed) }
        }

        if (!free.isNullOrEmpty()) {
            item { Header("Free music to discover", "Full songs from Audius artists", action = "See all") { nav.openOnline(true) } }
            item { SongCarousel(free.take(15)) }
        }

        if (newlyAdded.isNotEmpty()) {
            item { Header("Recently added") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(newlyAdded, key = { it.id }) { AlbumCard(it) }
                }
            }
        }

        if (rediscover.size >= 4) {
            item { Header("Rediscover", "Songs you haven't played in a while") }
            item { SongCarousel(rediscover) }
        }

        if (topArtists.isNotEmpty()) {
            item { Header("Your artists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(topArtists, key = { it.name }) { ArtistCircle(it) }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Header(title: String, subtitle: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp))
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary) }
        }
        action?.let {
            Text(
                it, style = MaterialTheme.typography.labelLarge, color = Wave.TextSecondary,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

/** Big glass card: continue the current song, or start a shuffle. */
@Composable
private fun HeroCard(current: Song?, isPlaying: Boolean, all: List<Song>) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    if (current == null && all.isEmpty()) return
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(172.dp).clip(shape)
            .clickable { if (current != null) nav.openNowPlaying() else app.player.play(all, shuffle = true) }
    ) {
        ArtBackdrop(current?.art ?: all.firstOrNull()?.art, Modifier.matchParentSize(), dim = 0.25f)
        Box(Modifier.matchParentSize().glass(shape, 0.06f))
        Row(Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(current?.art ?: all.firstOrNull()?.art, Modifier.size(120.dp), RoundedCornerShape(16.dp), sizeHint = 140.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (current != null) "CONTINUE LISTENING" else "YOUR LIBRARY",
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), letterSpacing = 1.5.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    current?.title ?: "Shuffle everything", style = MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(
                    current?.artist ?: "${all.size} songs", style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).background(Color.White, CircleShape)
                            .clickable { if (current != null) app.player.togglePlay() else app.player.play(all, shuffle = true) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (current != null && isPlaying) Icons.Rounded.Pause else if (current != null) Icons.Rounded.PlayArrow else Icons.Rounded.Shuffle,
                            "Play", tint = Color.Black
                        )
                    }
                    if (current != null) {
                        Spacer(Modifier.width(12.dp))
                        val pos by rememberPlaybackPosition(isPlaying, current.id, 1000)
                        val dur = app.player.state.value.durationMs.takeIf { it > 0 } ?: current.durationMs
                        Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.2f))) {
                            Box(Modifier.fillMaxWidth((pos.toFloat() / dur.coerceAtLeast(1)).coerceIn(0f, 1f)).height(3.dp).background(Color.White))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.glass(RoundedCornerShape(50)).clickable(onClick = onClick).padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(28.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.Black, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TileShell(modifier: Modifier, onClick: () -> Unit, art: @Composable (Modifier) -> Unit, title: String) {
    Row(
        modifier.height(58.dp).glass(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        art(Modifier.size(58.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
    }
}

private val tileArtShape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)

@Composable
private fun LikedTile(modifier: Modifier) {
    val nav = LocalNavigator.current
    TileShell(modifier, { nav.openLiked() }, { m ->
        Box(m.background(Wave.silverGradient, tileArtShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Favorite, null, tint = Color.Black, modifier = Modifier.size(22.dp))
        }
    }, "Liked Songs")
}

@Composable
private fun PlaylistTile(p: Playlist, library: Library, modifier: Modifier) {
    val nav = LocalNavigator.current
    TileShell(modifier, { nav.openPlaylist(p.id) }, { m -> PlaylistArt(p, library, m, tileArtShape, 58.dp) }, p.name)
}

@Composable
private fun QuickTile(album: Album, modifier: Modifier) {
    val nav = LocalNavigator.current
    TileShell(modifier, { nav.openAlbum(album.id) }, { m -> Artwork(album.art, m, tileArtShape, sizeHint = 58.dp) }, album.title)
}

@Composable
private fun MixCard(mix: Mix) {
    val nav = LocalNavigator.current
    val arts = remember(mix) { mix.songs.distinctBy { it.albumId }.map { it.art }.take(4) }
    Column(Modifier.width(160.dp).clickable { nav.openMix(mix.index) }) {
        Box {
            MosaicArt(arts, Modifier.size(160.dp), RoundedCornerShape(14.dp), 160.dp)
            Box(Modifier.size(160.dp).background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f)), RoundedCornerShape(14.dp)))
            Text(
                mix.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                    .glass(RoundedCornerShape(8.dp), 0.16f).padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(mix.subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RankedCard(rank: Int, song: Song, onClick: () -> Unit) {
    Column(Modifier.width(140.dp).clickable(onClick = onClick)) {
        Box {
            Artwork(song.art, Modifier.size(140.dp), RoundedCornerShape(12.dp), sizeHint = 140.dp)
            Text(
                "$rank", fontSize = 28.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.padding(8.dp).glass(RoundedCornerShape(10.dp), 0.18f).padding(horizontal = 8.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(song.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(song.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AlbumCard(album: Album, width: Dp = 150.dp) {
    val nav = LocalNavigator.current
    Column(Modifier.width(width).clickable { nav.openAlbum(album.id) }) {
        Artwork(album.art, Modifier.size(width), RoundedCornerShape(12.dp), sizeHint = width)
        Spacer(Modifier.height(8.dp))
        Text(album.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArtistCircle(artist: Artist) {
    val nav = LocalNavigator.current
    Column(Modifier.width(120.dp).clickable { nav.openArtist(artist.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Artwork(artist.art, Modifier.size(120.dp), CircleShape, sizeHint = 120.dp, icon = ArtistIcon)
        Spacer(Modifier.height(8.dp))
        Text(artist.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SongCarousel(songs: List<Song>) {
    val app = OwnWaveApp.instance
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(songs.size, key = { songs[it].id }) { i ->
            val s = songs[i]
            Column(Modifier.width(140.dp).clickable { app.player.play(songs, i) }) {
                Artwork(s.art, Modifier.size(140.dp), RoundedCornerShape(12.dp), sizeHint = 140.dp)
                Spacer(Modifier.height(8.dp))
                Text(s.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
