package com.ownwave.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Album
import com.ownwave.app.data.Artist
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.SectionHeader
import com.ownwave.app.ui.components.SongRow
import com.ownwave.app.ui.theme.Wave
import java.text.Normalizer

private fun String.norm(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

@Composable
fun SearchScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val state by app.player.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }

    val q = query.trim().norm()
    val results = remember(library, q) {
        if (q.isEmpty()) null else Triple(
            library.songs.filter { it.title.norm().contains(q) || it.artist.norm().contains(q) || it.album.norm().contains(q) }.take(50),
            library.albums.filter { it.title.norm().contains(q) || it.artist.norm().contains(q) }.take(20),
            library.artists.filter { it.name.norm().contains(q) }.take(20),
        )
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Column(Modifier.statusBarsPadding().padding(16.dp)) {
                Text("Search", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Color.Black)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Songs, albums or artists", color = Color(0xFF6B6B7B))
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.Black, fontWeight = FontWeight.Medium),
                            cursorBrush = SolidColor(Wave.Violet),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(Icons.Rounded.Clear, "Clear", tint = Color.Black, modifier = Modifier.clickable { query = "" })
                    }
                }
            }
        }
        if (results == null) {
            item { SectionHeader("Browse your albums") }
            item { BrowseGrid(library.albums.take(8)) }
            return@LazyColumn
        }
        val (songs, albums, artists) = results
        if (songs.isEmpty() && albums.isEmpty() && artists.isEmpty()) {
            item { EmptyState("No results for \"$query\"", "Try a different spelling or another keyword.") }
        }
        if (artists.isNotEmpty()) {
            item { SectionHeader("Artists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(artists, key = { it.name }) { a ->
                        Column(Modifier.width(100.dp).clickable { nav.openArtist(a.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Artwork(a.art, Modifier.size(100.dp), CircleShape, sizeHint = 100.dp, icon = ArtistIcon)
                            Spacer(Modifier.height(6.dp))
                            Text(a.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (albums.isNotEmpty()) {
            item { SectionHeader("Albums") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(albums, key = { it.id }) { AlbumCard(it, 130.dp) }
                }
            }
        }
        if (songs.isNotEmpty()) {
            item { SectionHeader("Songs") }
            itemsIndexed(songs, key = { _, s -> "s${s.id}" }) { i, s ->
                SongRow(s, s.id == state.currentId, onClick = { app.player.play(songs, i) })
            }
        }
    }
}

@Composable
private fun BrowseGrid(albums: List<Album>) {
    val nav = LocalNavigator.current
    val gradients = listOf(
        listOf(Color(0xFF8B6CFF), Color(0xFF4C1D95)), listOf(Color(0xFF22D3EE), Color(0xFF0E7490)),
        listOf(Color(0xFFF472B6), Color(0xFF9D174D)), listOf(Color(0xFF34D399), Color(0xFF065F46)),
    )
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        albums.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { col, album ->
                    val g = gradients[(row * 2 + col) % gradients.size]
                    Box(
                        Modifier.weight(1f).height(100.dp).clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(g)).clickable { nav.openAlbum(album.id) }
                    ) {
                        Text(
                            album.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(12.dp).fillMaxWidth(0.62f)
                        )
                        Artwork(
                            album.art,
                            Modifier.align(Alignment.BottomEnd).offset(x = 10.dp, y = 6.dp).size(64.dp).rotate(25f),
                            RoundedCornerShape(6.dp), sizeHint = 64.dp
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private enum class LibTab(val label: String) { Songs("Songs"), Albums("Albums"), Artists("Artists") }

@Composable
fun LibraryScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val state by app.player.state.collectAsState()
    val liked by app.history.liked.collectAsState()
    var tab by rememberSaveable { mutableStateOf(LibTab.Songs) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Text("Your Library", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibTab.entries.forEach { t ->
                    FilterChip(
                        selected = tab == t, onClick = { tab = t },
                        label = { Text(t.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Wave.SurfaceHigh, labelColor = Wave.TextPrimary,
                            selectedContainerColor = Wave.Violet, selectedLabelColor = Color.White
                        ),
                        border = null
                    )
                }
            }
        }
        when (tab) {
            LibTab.Songs -> LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable { nav.openLiked() }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Wave.brush), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Favorite, null, tint = Color.White)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Liked Songs", style = MaterialTheme.typography.titleMedium)
                            Text("${liked.size} songs", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
                        }
                    }
                }
                if (library.loaded && library.songs.isEmpty()) {
                    item { EmptyState("No music found", "Songs on your phone will appear here.") }
                }
                itemsIndexed(library.songs, key = { _, s -> s.id }) { i, s ->
                    SongRow(s, s.id == state.currentId, onClick = { app.player.play(library.songs, i) })
                }
            }
            LibTab.Albums -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, contentPadding.calculateBottomPadding() + 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(library.albums, key = { it.id }) { a -> GridAlbum(a) }
                if (library.albums.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyState("No albums yet", "") }
            }
            LibTab.Artists -> LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                items(library.artists, key = { it.name }) { a -> ArtistRow(a) }
            }
        }
    }
}

@Composable
private fun GridAlbum(album: Album) {
    val nav = LocalNavigator.current
    Column(Modifier.clickable { nav.openAlbum(album.id) }) {
        Artwork(album.art, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(10.dp), sizeHint = 180.dp)
        Spacer(Modifier.height(8.dp))
        Text(album.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArtistRow(artist: Artist) {
    val nav = LocalNavigator.current
    Row(
        Modifier.fillMaxWidth().clickable { nav.openArtist(artist.name) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(artist.art, Modifier.size(56.dp), CircleShape, sizeHint = 56.dp, icon = ArtistIcon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(artist.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${artist.songs.size} songs", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
        }
    }
}
