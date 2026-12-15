package com.ownwave.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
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
import com.ownwave.app.ui.components.SectionHeader
import com.ownwave.app.ui.components.SongRow
import com.ownwave.app.ui.theme.Wave

@Composable
fun AlbumScreen(albumId: Long, contentPadding: PaddingValues) {
    val library by OwnWaveApp.instance.music.library.collectAsState()
    val album = library.albumsById[albumId]
    if (album == null) { MissingScreen(contentPadding); return }
    val meta = buildString {
        append(album.artist)
        if (album.year > 0) append(" • ${album.year}")
        append(" • ${album.songs.size} songs, ${formatDuration(album.durationMs)}")
    }
    CollectionScreen(
        title = album.title, subtitle = meta, art = album.art, artShape = RoundedCornerShape(12.dp),
        songs = album.songs, numbered = true, contentPadding = contentPadding,
    )
}

@Composable
fun ArtistScreen(name: String, contentPadding: PaddingValues) {
    val library by OwnWaveApp.instance.music.library.collectAsState()
    val artist = library.artists.firstOrNull { it.name == name }
    if (artist == null) { MissingScreen(contentPadding); return }
    CollectionScreen(
        title = artist.name,
        subtitle = "${artist.albums.size} ${if (artist.albums.size == 1) "album" else "albums"} • ${artist.songs.size} ${if (artist.songs.size == 1) "song" else "songs"}",
        art = artist.art, artShape = CircleShape, artIcon = ArtistIcon,
        songs = artist.songs, numbered = false, contentPadding = contentPadding,
        footer = if (artist.albums.size > 0) ({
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
    val songs = remember(library, liked) { liked.mapNotNull { library.songsById[it] } }
    CollectionScreen(
        title = "Liked Songs", subtitle = "${songs.size} songs", art = null,
        artShape = RoundedCornerShape(12.dp), songs = songs, numbered = false,
        contentPadding = contentPadding, likedHeader = true,
        empty = { EmptyState("Songs you like will appear here", "Tap the heart on any song to save it.") }
    )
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

@Composable
private fun CollectionScreen(
    title: String,
    subtitle: String,
    art: ArtKey?,
    artShape: Shape,
    songs: List<Song>,
    numbered: Boolean,
    contentPadding: PaddingValues,
    artIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    likedHeader: Boolean = false,
    footer: (@Composable () -> Unit)? = null,
    empty: (@Composable () -> Unit)? = null,
) {
    val app = OwnWaveApp.instance
    val state by app.player.state.collectAsState()
    val color = if (likedHeader) Color(0xFF3B2A8A) else rememberArtColor(art)
    val listState = rememberLazyListState()
    // Shrink + fade the art as it scrolls away, for a smooth parallax header.
    val headerProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 700f).coerceIn(0f, 1f)
        }
    }
    val playingThis = state.isPlaying && songs.any { it.id == state.currentId }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            item(key = "header") {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(color, Wave.Background)))
                        .statusBarsPadding()
                        .padding(top = 48.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val artMod = Modifier.size(230.dp).graphicsLayer {
                        val s = 1f - headerProgress * 0.25f
                        scaleX = s; scaleY = s; alpha = 1f - headerProgress
                    }.shadow(20.dp, artShape)
                    if (likedHeader) {
                        Box(artMod.background(Brush.linearGradient(listOf(Wave.Violet, Wave.Cyan)), artShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(84.dp))
                        }
                    } else {
                        Artwork(art, artMod, artShape, sizeHint = 300.dp, icon = artIcon ?: Icons.Rounded.Album)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        subtitle, style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    if (songs.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            IconButton(onClick = { app.player.play(songs, shuffle = true) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Shuffle, "Shuffle", modifier = Modifier.size(28.dp))
                            }
                            GradientPlayButton(
                                onClick = { if (playingThis) app.player.togglePlay() else app.player.play(songs) },
                                icon = if (playingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                size = 60.dp
                            )
                            Spacer(Modifier.size(48.dp))
                        }
                    }
                }
            }
            if (songs.isEmpty()) {
                item { empty?.invoke() }
            }
            itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
                SongRow(
                    s, isCurrent = s.id == state.currentId,
                    onClick = { app.player.play(songs, i) },
                    showArt = !numbered, index = if (numbered) i + 1 else null
                )
            }
            footer?.let { f -> item(key = "footer") { f() } }
            item { Spacer(Modifier.height(16.dp)) }
        }

        // Toolbar that fades in as the header scrolls away.
        Box(
            Modifier.fillMaxWidth()
                .background(color.copy(alpha = headerProgress).compositeOverBackground())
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

private fun Color.compositeOverBackground(): Color {
    val a = alpha
    if (a <= 0f) return Color.Transparent
    val bg = Wave.Background
    val darkened = Color(red * 0.6f + bg.red * 0.4f, green * 0.6f + bg.green * 0.4f, blue * 0.6f + bg.blue * 0.4f)
    return darkened.copy(alpha = a)
}
