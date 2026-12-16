package com.ownwave.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.shadow
import com.ownwave.app.ui.components.LocalSnackbar
import com.ownwave.app.ui.components.LocalSongActions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.DeleteForever
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.ArtKey
import com.ownwave.app.data.Song
import com.ownwave.app.data.formatDuration
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.GradientPlayButton
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.LocalSelection
import com.ownwave.app.ui.components.NameDialog
import com.ownwave.app.ui.components.PlaylistArt
import com.ownwave.app.ui.components.SectionHeader
import com.ownwave.app.ui.components.SongRow
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass

private fun plural(n: Int, word: String) = "$n ${if (n == 1) word else word + "s"}"

data class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
fun AlbumScreen(albumId: Long, contentPadding: PaddingValues) {
    val nav = LocalNavigator.current
    val library by OwnWaveApp.instance.music.library.collectAsState()
    val album = library.albumsById[albumId]
    if (album == null) { MissingScreen(contentPadding); return }
    val songActions = LocalSongActions.current
    val coverVersion by OwnWaveApp.instance.covers.version.collectAsState()
    val hasCustom = remember(album.id, coverVersion) { OwnWaveApp.instance.covers.albumFile(album.id) != null }
    val moreByArtist = remember(library, album.id) { library.albums.filter { it.artist == album.artist && it.id != album.id } }
    val meta = buildString {
        append(album.artist)
        if (album.year > 0) append(" • ${album.year}")
        append(" • ${plural(album.songs.size, "song")}, ${formatDuration(album.durationMs)}")
    }
    CollectionScreen(
        title = album.title, subtitle = meta, songs = album.songs, numbered = true, contentPadding = contentPadding,
        colorArt = album.art,
        headerArt = { m -> Artwork(album.art, m, RoundedCornerShape(12.dp), sizeHint = 300.dp, icon = Icons.Rounded.Album) },
        artShape = RoundedCornerShape(12.dp),
        actions = listOf(
            MenuAction("Add to playlist", Icons.AutoMirrored.Rounded.PlaylistAdd) { nav.addToPlaylist(album.songs.map { it.id }) },
            MenuAction("Change cover", Icons.Rounded.Image) { songActions.pickAlbumCover(album.id) },
        ) + (if (hasCustom) listOf(MenuAction("Reset cover", Icons.Rounded.Refresh) { OwnWaveApp.instance.covers.resetAlbum(album.id) }) else emptyList())
            + listOf(MenuAction("Delete album from phone", Icons.Rounded.DeleteForever) { songActions.delete(album.songs) }),
        footer = moreByArtist.takeIf { it.isNotEmpty() }?.let { more ->
            {
                SectionHeader("More by ${album.artist}")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(more, key = { it.id }) { AlbumCard(it) }
                }
            }
        },
    )
}

@Composable
fun ArtistScreen(name: String, contentPadding: PaddingValues) {
    val nav = LocalNavigator.current
    val library by OwnWaveApp.instance.music.library.collectAsState()
    val artist = library.artists.firstOrNull { it.name == name }
    if (artist == null) { MissingScreen(contentPadding); return }
    val counts by OwnWaveApp.instance.history.playCounts.collectAsState()
    // popular first: the songs you play most from this artist lead the list
    val popular = remember(artist, counts) { artist.songs.sortedWith(compareByDescending<Song> { counts[it.id] ?: 0 }.thenBy { it.title.lowercase() }) }
    CollectionScreen(
        title = artist.name,
        subtitle = "${plural(artist.albums.size, "album")} • ${plural(artist.songs.size, "song")}",
        songs = popular, numbered = false, contentPadding = contentPadding,
        colorArt = artist.art,
        headerArt = { m -> Artwork(artist.art, m, CircleShape, sizeHint = 300.dp, icon = ArtistIcon) },
        artShape = CircleShape,
        actions = listOf(MenuAction("Add to playlist", Icons.AutoMirrored.Rounded.PlaylistAdd) { nav.addToPlaylist(artist.songs.map { it.id }) }),
        footer = if (artist.albums.isNotEmpty()) ({
            SectionHeader("Albums")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(artist.albums, key = { it.id }) { AlbumCard(it) }
            }
        }) else null
    )
}

@Composable
fun LikedScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val library by app.music.library.collectAsState()
    val liked by app.history.liked.collectAsState()
    val songs = remember(library, liked) { liked.mapNotNull { library.songsById[it] ?: app.song(it) } }
    CollectionScreen(
        title = "Liked Songs", subtitle = plural(songs.size, "song"), songs = songs, numbered = false,
        contentPadding = contentPadding, color = Color(0xFF3B3B3B),
        headerArt = { m ->
            Box(m.background(Wave.silverGradient, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(84.dp))
            }
        },
        artShape = RoundedCornerShape(12.dp),
        empty = { EmptyState("Songs you like will appear here", "Tap the heart on any song to save it.") },
        edit = remember {
            EditOps(
                onMove = { f, t -> app.history.moveLiked(f, t) },
                onRemove = { _, song -> if (app.history.isLiked(song.id)) app.history.toggleLike(song.id) },
                onUndo = { i, song -> app.history.insertLiked(i, song.id) },
                removedText = "Removed from Liked Songs",
            )
        }
    )
}

@Composable
fun AllSongsScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val library by app.music.library.collectAsState()
    val order by app.songOrder.order.collectAsState()
    val songs = remember(library, order) { app.songOrder.apply(library.songs, order) }
    val currentSongs by rememberUpdatedState(songs)
    CollectionScreen(
        title = "All Songs",
        subtitle = "${plural(library.songs.size, "song")}, ${formatDuration(library.songs.sumOf { it.durationMs })}" +
            if (order.isNotEmpty()) " • your order" else " • A–Z",
        songs = songs, numbered = false, contentPadding = contentPadding, color = Color(0xFF3B3B3B),
        actions = if (order.isNotEmpty()) listOf(MenuAction("Reset to A–Z", Icons.Rounded.Refresh) { app.songOrder.reset() }) else emptyList(),
        edit = remember {
            EditOps(
                onMove = { f, t -> app.songOrder.move(currentSongs, f, t) },
                onRemove = null, // removing from All Songs would mean deleting the file: use ⋮ → Delete from phone
                onUndo = { _, _ -> },
                removedText = "",
            )
        },
        headerArt = { m ->
            Box(m.background(Wave.greyGradient, RoundedCornerShape(12.dp)).glass(RoundedCornerShape(12.dp), 0.02f), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.LibraryMusic, null, tint = Color.White, modifier = Modifier.size(84.dp))
            }
        },
        artShape = RoundedCornerShape(12.dp),
        empty = { EmptyState("No music found", "Songs on your phone will appear here.") }
    )
}

@Composable
fun SmartScreen(name: String, contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val list = runCatching { com.ownwave.app.data.SmartList.valueOf(name) }.getOrNull() ?: run { MissingScreen(contentPadding); return }
    val library by app.music.library.collectAsState()
    val counts by app.history.playCounts.collectAsState()
    val recent by app.history.recent.collectAsState()
    val liked by app.history.liked.collectAsState()
    val songs = remember(library, counts, recent, liked) { com.ownwave.app.data.Smart.songs(list, library, counts, recent, liked) }
    CollectionScreen(
        title = list.title, subtitle = "${list.subtitle} • ${plural(songs.size, "song")}",
        songs = songs, numbered = false, contentPadding = contentPadding,
        colorArt = songs.firstOrNull()?.art,
        headerArt = { m -> com.ownwave.app.ui.components.MosaicArt(songs.distinctBy { it.albumId }.map { it.art }.take(4), m, RoundedCornerShape(12.dp), 300.dp) },
        artShape = RoundedCornerShape(12.dp),
        empty = { EmptyState("Nothing here yet", "Keep listening and this list fills itself.") },
    )
}

@Composable
fun MixScreen(index: Int, contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val library by app.music.library.collectAsState()
    val counts by app.history.playCounts.collectAsState()
    val mix = remember(library, counts) { com.ownwave.app.data.Mixes.daily(library, counts).getOrNull(index) }
    if (mix == null) { MissingScreen(contentPadding); return }
    val arts = remember(mix) { mix.songs.distinctBy { it.albumId }.map { it.art }.take(4) }
    CollectionScreen(
        title = mix.title, subtitle = "${mix.subtitle} • ${plural(mix.songs.size, "song")}",
        songs = mix.songs, numbered = false, contentPadding = contentPadding,
        colorArt = mix.songs.firstOrNull()?.art,
        headerArt = { m -> com.ownwave.app.ui.components.MosaicArt(arts, m, RoundedCornerShape(12.dp), 300.dp) },
        artShape = RoundedCornerShape(12.dp),
    )
}

@Composable
fun FolderScreen(path: String, contentPadding: PaddingValues) {
    val library by OwnWaveApp.instance.music.library.collectAsState()
    val songs = library.folders[path].orEmpty()
    CollectionScreen(
        title = path.substringAfterLast('/'),
        subtitle = "$path • ${plural(songs.size, "song")}",
        songs = songs, numbered = false, contentPadding = contentPadding, color = Color(0xFF3B3B3B),
        headerArt = { m ->
            Box(m.background(Wave.greyGradient, RoundedCornerShape(12.dp)).glass(RoundedCornerShape(12.dp), 0.02f), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Folder, null, tint = Color.White, modifier = Modifier.size(84.dp))
            }
        },
        artShape = RoundedCornerShape(12.dp),
    )
}

@Composable
fun PlaylistScreen(id: Long, contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val library by app.music.library.collectAsState()
    val playlists by app.playlists.playlists.collectAsState()
    val playlist = playlists.firstOrNull { it.id == id }
    if (playlist == null) { MissingScreen(contentPadding); return }
    val songs = remember(library, playlist.songIds) { playlist.songIds.mapNotNull { library.songsById[it] ?: app.song(it) } }
    var renaming by remember { mutableStateOf(false) }
    val songActions = LocalSongActions.current
    var deleting by remember { mutableStateOf(false) }

    CollectionScreen(
        title = playlist.name,
        subtitle = "${plural(songs.size, "song")}, ${formatDuration(songs.sumOf { it.durationMs })}",
        songs = songs, numbered = false, contentPadding = contentPadding, playlistId = playlist.id,
        colorArt = songs.firstOrNull()?.art,
        headerArt = { m -> PlaylistArt(playlist, library, m, RoundedCornerShape(12.dp), 300.dp) },
        artShape = RoundedCornerShape(12.dp),
        actions = listOf(
            MenuAction("Rename", Icons.Rounded.Edit) { renaming = true },
            MenuAction("Change cover", Icons.Rounded.Image) { songActions.pickPlaylistCover(playlist.id) },
            MenuAction("Reset cover", Icons.Rounded.Refresh) { app.covers.resetPlaylist(playlist.id) },
            MenuAction("Sort by title", Icons.AutoMirrored.Rounded.Sort) { app.playlists.reorder(playlist.id, songs.sortedBy { it.title.lowercase() }.map { it.id }) },
            MenuAction("Sort by artist", Icons.AutoMirrored.Rounded.Sort) { app.playlists.reorder(playlist.id, songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() })).map { it.id }) },
            MenuAction("Sort by newest", Icons.AutoMirrored.Rounded.Sort) { app.playlists.reorder(playlist.id, songs.sortedByDescending { it.dateAdded }.map { it.id }) },
            MenuAction("Duplicate playlist", Icons.Rounded.ContentCopy) {
                val copy = app.playlists.create("${playlist.name} (copy)", playlist.songIds)
                nav.openPlaylist(copy.id)
            },
            MenuAction("Export as M3U", Icons.Rounded.Share) { songActions.exportPlaylist(playlist.id) },
            MenuAction("Delete playlist", Icons.Rounded.Delete) { deleting = true },
        ),
        empty = { EmptyState("This playlist is empty", "Use ⋮ → Add to playlist on any song.") },
        footer = if (playlist.missing.isNotEmpty()) ({ MissingSongs(playlist) }) else null,
        edit = remember(playlist.id) {
            EditOps(
                onMove = { f, t -> app.playlists.move(playlist.id, f, t) },
                onRemove = { _, song -> app.playlists.remove(playlist.id, song.id) },
                onUndo = { i, song -> app.playlists.insert(playlist.id, i, song.id) },
                removedText = "Removed from ${playlist.name}",
            )
        }
    )

    if (renaming) NameDialog("Rename playlist", playlist.name, "Save", { renaming = false }) {
        app.playlists.rename(playlist.id, it); renaming = false
    }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        containerColor = Wave.Surface,
        title = { Text("Delete \"${playlist.name}\"?") },
        text = { Text("The songs stay on your phone.", color = Wave.TextSecondary) },
        confirmButton = {
            Button(
                onClick = { deleting = false; nav.back(); app.playlists.delete(playlist.id) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5484D))
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } }
    )
}

/** Songs from an imported playlist that aren't on the phone yet, with a search button each. */
@Composable
private fun MissingSongs(playlist: com.ownwave.app.data.Playlist) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.padding(top = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Missing from your phone (${playlist.missing.size})", style = MaterialTheme.typography.titleMedium)
                Text("They'll be added here automatically once they're on your phone.", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
            }
            TextButton(onClick = {
                val text = playlist.missing.joinToString("\n") { if (it.artist.isBlank()) it.title else "${it.artist} - ${it.title}" }
                (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                    .setPrimaryClip(android.content.ClipData.newPlainText("Missing songs", text))
                android.widget.Toast.makeText(ctx, "Copied list", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("Copy list", color = Wave.Green) }
        }
        playlist.missing.forEach { t ->
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).background(Wave.SurfaceHigh, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CloudOff, null, tint = Wave.TextSecondary)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = MaterialTheme.typography.bodyLarge, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (t.artist.isNotBlank()) Text(t.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { com.ownwave.app.ui.components.openUrl(ctx, searchUrl(t)) }) {
                    Icon(Icons.Rounded.Search, "Search for ${t.title}", tint = Wave.Green)
                }
            }
        }
    }
}

@Composable
private fun MissingScreen(contentPadding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(contentPadding).statusBarsPadding()) {
        BackButton()
        EmptyState("Not found", "This item is no longer on your device.", Modifier.align(Alignment.Center))
    }
}

@Composable
private fun BackButton(modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    IconButton(onClick = { nav.back() }, modifier = modifier.padding(4.dp)) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
    }
}

/** Lets a list be rearranged (hold and drag) and trimmed (swipe left, with Undo). */
class EditOps(
    val onMove: (from: Int, to: Int) -> Unit,
    /** null = no swipe-to-remove on this list. */
    val onRemove: ((index: Int, song: Song) -> Unit)?,
    val onUndo: (index: Int, song: Song) -> Unit,
    val removedText: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionScreen(
    title: String,
    subtitle: String,
    songs: List<Song>,
    numbered: Boolean,
    contentPadding: PaddingValues,
    headerArt: @Composable (Modifier) -> Unit,
    artShape: androidx.compose.ui.graphics.Shape,
    colorArt: ArtKey? = null,
    color: Color? = null,
    playlistId: Long? = null,
    actions: List<MenuAction> = emptyList(),
    footer: (@Composable () -> Unit)? = null,
    empty: (@Composable () -> Unit)? = null,
    edit: EditOps? = null,
) {
    val app = OwnWaveApp.instance
    val state by app.player.state.collectAsState()
    val artColor = rememberArtColor(colorArt, Color(0xFF535353))
    val bg = color ?: artColor
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val headerProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 600f).coerceIn(0f, 1f)
        }
    }
    val playingThis = state.isPlaying && songs.any { it.id == state.currentId }
    val selection = LocalSelection.current
    SideEffect { selection.visible = songs }
    val currentSongs by rememberUpdatedState(songs)
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val f = currentSongs.indexOfFirst { "s${it.id}" == from.key }
        val t = currentSongs.indexOfFirst { "s${it.id}" == to.key }
        if (f >= 0 && t >= 0) edit?.onMove(f, t)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            item(key = "header") {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(0f to lerp(bg, Color.Black, 0.1f), 1f to Wave.Background))
                        .statusBarsPadding()
                        .padding(top = 52.dp)
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        headerArt(
                            Modifier.size(236.dp).graphicsLayer {
                                val sc = 1f - headerProgress * 0.2f
                                scaleX = sc; scaleY = sc; alpha = 1f - headerProgress
                            }.shadow(24.dp, artShape)
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        title, style = MaterialTheme.typography.headlineMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, modifier = Modifier.padding(horizontal = 18.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(start = 6.dp, end = 18.dp, top = 6.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (actions.isNotEmpty()) ActionsMenu(actions, Icons.Rounded.MoreVert)
                        Spacer(Modifier.weight(1f))
                        if (songs.isNotEmpty()) {
                            IconButton(onClick = { app.player.play(songs, shuffle = true) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Shuffle, "Shuffle", modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            GradientPlayButton(
                                onClick = { if (playingThis) app.player.togglePlay() else app.player.play(songs) },
                                icon = if (playingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                size = 56.dp
                            )
                        }
                    }
                    if (edit != null && songs.size > 1) {
                        Text(
                            if (edit.onRemove != null) "Hold a song to move it · swipe left to remove" else "Hold a song and drag it to change the order",
                            style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary,
                            modifier = Modifier.padding(start = 18.dp, bottom = 4.dp)
                        )
                    }
                }
            }
            if (songs.isEmpty()) {
                item { empty?.invoke() }
            }
            itemsIndexed(songs, key = { _, s -> "s${s.id}" }) { i, s ->
                if (edit == null) {
                    SongRow(
                        s, isCurrent = s.id == state.currentId,
                        onClick = { app.player.play(songs, i) },
                        showArt = !numbered, index = if (numbered) i + 1 else null,
                        playlistId = playlistId,
                        modifier = Modifier.animateItem(),
                    )
                } else {
                    ReorderableItem(reorder, key = "s${s.id}") { dragging ->
                        val elevation by androidx.compose.animation.core.animateDpAsState(if (dragging) 10.dp else 0.dp, label = "lift")
                        val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                            if (v == SwipeToDismissBoxValue.EndToStart) {
                                val idx = currentSongs.indexOfFirst { it.id == s.id }
                                edit.onRemove?.invoke(idx, s)
                                scope.launch {
                                    val r = snackbar.showSnackbar(edit.removedText, actionLabel = "Undo", duration = SnackbarDuration.Short)
                                    if (r == SnackbarResult.ActionPerformed) edit.onUndo(idx, s)
                                }
                                true
                            } else false
                        })
                        SwipeToDismissBox(
                            state = dismiss,
                            enableDismissFromStartToEnd = false,
                            gesturesEnabled = edit.onRemove != null,
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize().background(Wave.Danger).padding(end = 24.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) { Icon(Icons.Rounded.Delete, "Remove", tint = Color.White) }
                            }
                        ) {
                            Row(
                                Modifier.shadow(elevation).background(if (dragging) Wave.SurfaceHigh else Wave.Background)
                                    .longPressDraggableHandle(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongRow(
                                    s, isCurrent = s.id == state.currentId,
                                    onClick = { app.player.play(songs, i) },
                                    modifier = Modifier.weight(1f),
                                    playlistId = playlistId,
                                    selectable = false,
                                    onMoveUp = if (i > 0) ({ edit.onMove(i, i - 1) }) else null,
                                    onMoveDown = if (i < songs.lastIndex) ({ edit.onMove(i, i + 1) }) else null,
                                )
                                Icon(
                                    Icons.Rounded.DragHandle, "Drag to move", tint = Wave.TextSecondary,
                                    modifier = Modifier.draggableHandle().padding(start = 4.dp, end = 14.dp).size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
            footer?.let { f -> item(key = "footer") { f() } }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // Toolbar that fades in as the header scrolls away.
        Box(
            Modifier.fillMaxWidth()
                .background(lerp(bg, Color.Black, 0.45f).copy(alpha = headerProgress))
                .statusBarsPadding()
        ) {
            BackButton(Modifier.align(Alignment.CenterStart))
            Text(
                title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 64.dp).graphicsLayer { alpha = headerProgress }
            )
        }
    }
}

@Composable
private fun ActionsMenu(actions: List<MenuAction>, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(icon, "More", tint = Wave.TextSecondary) }
        DropdownMenu(open, { open = false }, containerColor = Wave.SurfaceHigh, shape = RoundedCornerShape(14.dp)) {
            actions.forEach { a ->
                DropdownMenuItem(text = { Text(a.label) }, leadingIcon = { Icon(a.icon, null) }, onClick = { open = false; a.onClick() })
            }
        }
    }
}

private fun Color.compositeOverBackground(): Color {
    val a = alpha
    if (a <= 0f) return Color.Transparent
    val bg = Wave.Background
    val darkened = Color(red * 0.6f + bg.red * 0.4f, green * 0.6f + bg.green * 0.4f, blue * 0.6f + bg.blue * 0.4f)
    return darkened.copy(alpha = a)
}
