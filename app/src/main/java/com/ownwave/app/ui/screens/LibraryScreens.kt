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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.lazy.rememberLazyListState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.runtime.SideEffect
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
import com.ownwave.app.ui.components.LocalSelection
import com.ownwave.app.ui.components.NameDialog
import com.ownwave.app.ui.components.PlaylistArt
import com.ownwave.app.ui.components.SectionHeader
import com.ownwave.app.ui.components.SongRow
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import java.text.Normalizer

private fun String.norm(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

@Composable
fun SearchScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val state by app.player.state.collectAsState()
    val searches by app.history.searches.collectAsState()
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
                    Modifier.fillMaxWidth().glass(RoundedCornerShape(50), 0.09f).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Wave.TextSecondary)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Songs, albums or artists", color = Wave.TextSecondary)
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(Icons.Rounded.Clear, "Clear", modifier = Modifier.clickable { query = "" })
                    }
                }
            }
        }
        if (results == null) {
            if (searches.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent searches", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("Clear", color = Wave.TextSecondary, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { app.history.clearSearches() }.padding(8.dp))
                    }
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(searches) { q ->
                            Text(q, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f)).clickable { query = q }
                                    .padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                }
            }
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
                        Column(Modifier.width(100.dp).clickable { app.history.rememberSearch(query); nav.openArtist(a.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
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
                SongRow(s, s.id == state.currentId, onClick = { app.history.rememberSearch(query); app.player.play(songs, i) })
            }
        }
    }
}

@Composable
private fun BrowseGrid(albums: List<Album>) {
    val nav = LocalNavigator.current
    val gradients = listOf(
        listOf(Color(0xFFE13300), Color(0xFFB02A00)), listOf(Color(0xFF1E3264), Color(0xFF152447)),
        listOf(Color(0xFF8D67AB), Color(0xFF6A4C82)), listOf(Color(0xFF148A08), Color(0xFF0E6306)),
        listOf(Color(0xFFBA5D07), Color(0xFF8C4605)), listOf(Color(0xFF477D95), Color(0xFF355E70)),
        listOf(Color(0xFFE8115B), Color(0xFFAE0D44)), listOf(Color(0xFF503750), Color(0xFF3C293C)),
    )
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        albums.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { col, album ->
                    val g = gradients[(row * 2 + col) % gradients.size]
                    Box(
                        Modifier.weight(1f).height(100.dp).clip(RoundedCornerShape(8.dp))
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

private enum class LibTab(val label: String) { Playlists("Playlists"), Songs("Songs"), Albums("Albums"), Artists("Artists"), Folders("Folders") }

private enum class SongSort(val label: String) { Title("Title"), Custom("Your order"), Artist("Artist"), Added("Recently added"), Plays("Most played") }
private enum class AlbumSort(val label: String) { Title("Title"), Artist("Artist"), Year("Year"), Added("Recently added") }

@Composable
fun LibraryScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val state by app.player.state.collectAsState()
    val liked by app.history.liked.collectAsState()
    val playlists by app.playlists.playlists.collectAsState()
    val counts by app.history.playCounts.collectAsState()
    var tab by rememberSaveable { mutableStateOf(LibTab.Playlists) }
    var songSort by rememberSaveable { mutableStateOf(SongSort.Title) }
    var albumSort by rememberSaveable { mutableStateOf(AlbumSort.Title) }
    var creating by remember { mutableStateOf(false) }
    val playlistListState = rememberLazyListState()
    val currentPlaylists by rememberUpdatedState(playlists)
    val playlistReorder = rememberReorderableLazyListState(playlistListState) { from, to ->
        val f = currentPlaylists.indexOfFirst { "p${it.id}" == from.key }
        val t = currentPlaylists.indexOfFirst { "p${it.id}" == to.key }
        if (f >= 0 && t >= 0) app.playlists.movePlaylist(f, t)
    }

    val customOrder by app.songOrder.order.collectAsState()
    val songs = remember(library, songSort, counts, customOrder) {
        when (songSort) {
            SongSort.Title -> library.songs
            SongSort.Custom -> app.songOrder.apply(library.songs, customOrder)
            SongSort.Artist -> library.songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.track }))
            SongSort.Added -> library.songs.sortedByDescending { it.dateAdded }
            SongSort.Plays -> library.songs.sortedByDescending { counts[it.id] ?: 0 }
        }
    }
    val songListState = rememberLazyListState()
    val currentSongList by rememberUpdatedState(songs)
    val songReorder = rememberReorderableLazyListState(songListState) { from, to ->
        val f = currentSongList.indexOfFirst { "s${it.id}" == from.key }
        val t = currentSongList.indexOfFirst { "s${it.id}" == to.key }
        if (f >= 0 && t >= 0) app.songOrder.move(currentSongList, f, t)
    }
    val albums = remember(library, albumSort) {
        when (albumSort) {
            AlbumSort.Title -> library.albums
            AlbumSort.Artist -> library.albums.sortedWith(compareBy({ it.artist.lowercase() }, { it.year }))
            AlbumSort.Year -> library.albums.sortedByDescending { it.year }
            AlbumSort.Added -> library.albums.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your Library", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { app.player.play(library.songs, shuffle = true) }) { Icon(Icons.Rounded.Shuffle, "Shuffle all") }
                IconButton(onClick = { creating = true }) { Icon(Icons.Rounded.Add, "New playlist") }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibTab.entries) { t ->
                    FilterChip(
                        selected = tab == t, onClick = { tab = t },
                        label = { Text(t.label) },
                        shape = RoundedCornerShape(50),
                        colors = chipColors(),
                        border = null
                    )
                }
            }
        }
        when (tab) {
            LibTab.Playlists -> LazyColumn(Modifier.fillMaxSize(), state = playlistListState, contentPadding = contentPadding) {
                item {
                    LibraryEntry(
                        art = { m -> Box(m.background(Wave.silverGradient), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Favorite, null, tint = Color.White) } },
                        title = "Liked Songs", subtitle = "Playlist • ${liked.size} songs", onClick = { nav.openLiked() }
                    )
                }
                item {
                    LibraryEntry(
                        art = { m -> Box(m.background(Wave.greyGradient), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LibraryMusic, null, tint = Color.White) } },
                        title = "All Songs", subtitle = "Everything on your phone • ${library.songs.size} songs", onClick = { nav.openAllSongs() }
                    )
                }
                items(playlists, key = { "p${it.id}" }) { p ->
                    ReorderableItem(playlistReorder, key = "p${p.id}") { dragging ->
                        Box(Modifier.background(if (dragging) Wave.SurfaceHigh else Color.Transparent).longPressDraggableHandle()) {
                            LibraryEntry(
                                art = { m -> PlaylistArt(p, library, m, RoundedCornerShape(8.dp), 64.dp) },
                                title = p.name,
                                subtitle = "Playlist • ${p.songIds.size} songs" + if (p.missing.isNotEmpty()) " • ${p.missing.size} missing" else "",
                                onClick = { nav.openPlaylist(p.id) }
                            )
                        }
                    }
                }
                item {
                    LibraryEntry(
                        art = { m -> Box(m.background(Wave.SurfaceHigh), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = Wave.TextPrimary) } },
                        title = "Create playlist", subtitle = "Build your own mix", onClick = { creating = true }
                    )
                }
                item {
                    LibraryEntry(
                        art = { m -> Box(m.background(Wave.greyGradient), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Link, null, tint = Color.White) } },
                        title = "Import from Spotify", subtitle = "Rebuild a playlist from songs on your phone", onClick = { nav.openImport() }
                    )
                }
                item { Text("Smart playlists", style = MaterialTheme.typography.titleSmall, color = Wave.TextSecondary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)) }
                items(com.ownwave.app.data.SmartList.entries) { sl ->
                    LibraryEntry(
                        art = { m -> Box(m.background(Wave.greyGradient), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoAwesome, null, tint = Wave.Green) } },
                        title = sl.title, subtitle = "Smart playlist • ${sl.subtitle}", onClick = { nav.openSmart(sl.name) }
                    )
                }
            }
            LibTab.Songs -> LazyColumn(Modifier.fillMaxSize(), state = songListState, contentPadding = contentPadding) {
                item {
                    val selection = LocalSelection.current
                    SideEffect { selection.visible = songs }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SortRow(SongSort.entries, songSort, { it.label }) { songSort = it }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (songSort == SongSort.Custom) "Hold & drag to reorder" else "Long-press to select",
                            style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary,
                            modifier = Modifier.padding(end = 16.dp, top = 8.dp)
                        )
                    }
                }
                if (library.loaded && library.songs.isEmpty()) {
                    item { EmptyState("No music found", "Songs on your phone will appear here.") }
                }
                itemsIndexed(songs, key = { _, s -> "s${s.id}" }) { i, s ->
                    if (songSort == SongSort.Custom) {
                        ReorderableItem(songReorder, key = "s${s.id}") { dragging ->
                            Row(
                                Modifier.background(if (dragging) Wave.SurfaceHigh else Color.Transparent).longPressDraggableHandle(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongRow(
                                    s, s.id == state.currentId, onClick = { app.player.play(songs, i) }, modifier = Modifier.weight(1f),
                                    selectable = false,
                                    onMoveUp = if (i > 0) ({ app.songOrder.move(songs, i, i - 1) }) else null,
                                    onMoveDown = if (i < songs.lastIndex) ({ app.songOrder.move(songs, i, i + 1) }) else null,
                                )
                                Icon(Icons.Rounded.DragHandle, "Drag to move", tint = Wave.TextSecondary,
                                    modifier = Modifier.draggableHandle().padding(start = 4.dp, end = 14.dp).size(24.dp))
                            }
                        }
                    } else {
                        SongRow(s, s.id == state.currentId, onClick = { app.player.play(songs, i) }, modifier = Modifier.animateItem())
                    }
                }
            }
            LibTab.Albums -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, contentPadding.calculateBottomPadding() + 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.padding(start = 0.dp)) { SortRow(AlbumSort.entries, albumSort, { it.label }, padStart = 0.dp) { albumSort = it } }
                }
                items(albums, key = { it.id }) { a -> GridAlbum(a) }
                if (library.albums.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyState("No albums yet", "") }
            }
            LibTab.Folders -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = contentPadding.calculateBottomPadding())) {
                items(library.folders.entries.toList(), key = { it.key }) { (path, list) ->
                    LibraryEntry(
                        art = { m -> Box(m.background(Wave.greyGradient), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Folder, null, tint = Color.White) } },
                        title = path.substringAfterLast('/'), subtitle = "$path • ${list.size} songs", onClick = { nav.openFolder(path) }
                    )
                }
            }
            LibTab.Artists -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = contentPadding.calculateBottomPadding())) {
                items(library.artists, key = { it.name }) { a -> ArtistRow(a) }
            }
        }
    }

    if (creating) NameDialog("New playlist", "My playlist #${playlists.size + 1}", "Create", { creating = false }) {
        val p = app.playlists.create(it)
        creating = false
        nav.openPlaylist(p.id)
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.White.copy(alpha = 0.08f), labelColor = Wave.TextPrimary,
    selectedContainerColor = Wave.Green, selectedLabelColor = Color.Black
)

@Composable
private fun <T> SortRow(options: List<T>, selected: T, label: (T) -> String, padStart: androidx.compose.ui.unit.Dp = 16.dp, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(start = padStart, top = 8.dp, bottom = 4.dp)) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).clickable { open = true }.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = Wave.TextSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label(selected), style = MaterialTheme.typography.labelLarge, color = Wave.TextSecondary)
        }
        DropdownMenu(open, { open = false }, containerColor = Wave.SurfaceHigh, shape = RoundedCornerShape(14.dp)) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(label(o), color = if (o == selected) Wave.Cyan else Wave.TextPrimary) },
                    onClick = { onSelect(o); open = false }
                )
            }
        }
    }
}

@Composable
private fun LibraryEntry(art: @Composable (Modifier) -> Unit, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        art(Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1)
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
