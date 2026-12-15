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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Album
import com.ownwave.app.data.Artist
import com.ownwave.app.data.Library
import com.ownwave.app.data.Playlist
import com.ownwave.app.ui.components.PlaylistArt
import com.ownwave.app.data.Song
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.SectionHeader
import com.ownwave.app.ui.theme.Wave
import java.util.Calendar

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

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    // Derived sections, recomputed only when inputs change.
    val recentAlbums = remember(library, recentIds) {
        recentIds.mapNotNull { library.songsById[it]?.albumId }.distinct()
            .mapNotNull { library.albumsById[it] }
            .let { if (it.size < 6) (it + library.albums.shuffled().take(6)).distinctBy { a -> a.id } else it }
            .take(6)
    }
    // Quick-access tiles: Liked Songs, a couple of playlists, then recent albums.
    val quickTiles = remember(recentAlbums, playlists, liked) {
        buildList<@Composable (Modifier) -> Unit> {
            if (liked.isNotEmpty()) add { m -> LikedTile(m) }
            playlists.take(2).forEach { p -> add { m -> PlaylistTile(p, library, m) } }
            recentAlbums.forEach { a -> add { m -> QuickTile(a, m) } }
        }.take(6)
    }
    val newlyAdded = remember(library) {
        library.albums.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }.take(12)
    }
    val topArtists = remember(library, counts) {
        library.artists.filterNot { it.name.startsWith("Unknown") }
            .sortedByDescending { a -> a.songs.sumOf { counts[it.id] ?: 0 } * 1000 + a.songs.size }
            .take(12)
    }
    val mostPlayed = remember(library, counts) {
        counts.entries.sortedByDescending { it.value }.mapNotNull { library.songsById[it.key] }.take(12)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF241A4D), Wave.Background)))
                    .statusBarsPadding()
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(greeting, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { nav.openSettings() }) { Icon(Icons.Rounded.Settings, "Settings") }
                }
            }
        }

        if (library.loaded && library.songs.isEmpty()) {
            item {
                EmptyState(
                    if (scanning) "Scanning your music…" else "No music found",
                    "Add songs to your phone (e.g. the Music or Download folder) and they'll show up here automatically."
                )
            }
            return@LazyColumn
        }

        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { ActionPill("Shuffle all", Icons.Rounded.Shuffle, Modifier) { app.player.play(library.songs, shuffle = true) } }
                item { ActionPill("All songs", Icons.Rounded.LibraryMusic, Modifier) { nav.openAllSongs() } }
                item { ActionPill("Liked", Icons.Rounded.Favorite, Modifier) { nav.openLiked() } }
                item { ActionPill("Import playlist", Icons.Rounded.Link, Modifier) { nav.openImport() } }
            }
        }

        if (quickTiles.isNotEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickTiles.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { it(Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (mostPlayed.isNotEmpty()) {
            item { SectionHeader("On repeat") }
            item { SongCarousel(mostPlayed) }
        }

        if (newlyAdded.isNotEmpty()) {
            item { SectionHeader("Recently added") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(newlyAdded, key = { it.id }) { AlbumCard(it) }
                }
            }
        }

        if (topArtists.isNotEmpty()) {
            item { SectionHeader("Your artists") }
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
private fun ActionPill(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Wave.SurfaceHigh).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(28.dp).background(Wave.brush, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TileShell(modifier: Modifier, onClick: () -> Unit, art: @Composable (Modifier) -> Unit, title: String) {
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(8.dp)).background(Wave.SurfaceHigh).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        art(Modifier.size(56.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
private fun LikedTile(modifier: Modifier) {
    val nav = LocalNavigator.current
    TileShell(modifier, { nav.openLiked() }, { m ->
        Box(m.background(Wave.brush, RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }, "Liked Songs")
}

@Composable
private fun PlaylistTile(p: Playlist, library: Library, modifier: Modifier) {
    val nav = LocalNavigator.current
    TileShell(modifier, { nav.openPlaylist(p.id) }, { m ->
        PlaylistArt(p, library, m, RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp), 56.dp)
    }, p.name)
}

@Composable
private fun QuickTile(album: Album, modifier: Modifier) {
    val nav = LocalNavigator.current
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(8.dp)).background(Wave.SurfaceHigh).clickable { nav.openAlbum(album.id) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(album.art, Modifier.size(56.dp), RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp), sizeHint = 56.dp)
        Spacer(Modifier.width(10.dp))
        Text(album.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
fun AlbumCard(album: Album, width: androidx.compose.ui.unit.Dp = 150.dp) {
    val nav = LocalNavigator.current
    Column(Modifier.width(width).clickable { nav.openAlbum(album.id) }) {
        Artwork(album.art, Modifier.size(width), RoundedCornerShape(10.dp), sizeHint = width)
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
                Artwork(s.art, Modifier.size(140.dp), RoundedCornerShape(10.dp), sizeHint = 140.dp)
                Spacer(Modifier.height(8.dp))
                Text(s.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
