package com.ownwave.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import com.ownwave.app.ui.components.scallopShape
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Album
import com.ownwave.app.data.ArtKey
import com.ownwave.app.data.Artist
import com.ownwave.app.data.Mixes
import com.ownwave.app.data.Song
import com.ownwave.app.data.formatDuration
import com.ownwave.app.ui.components.ArtistIcon
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.EmptyState
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.MosaicArt
import com.ownwave.app.ui.components.PlaylistArt
import com.ownwave.app.ui.components.SongMenuButton
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import java.util.Calendar
import kotlin.math.absoluteValue

private enum class HomeFilter(val label: String) { All("All"), Playlists("Playlists"), Albums("Albums"), Artists("Artists"), Songs("Songs") }

/** A big card in the featured carousel: a daily mix or an album. */
private data class Featured(val title: String, val subtitle: String, val tag: String, val arts: List<ArtKey>, val songs: List<Song>, val open: () -> Unit)

@OptIn(ExperimentalFoundationApi::class)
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
    var filter by rememberSaveable { mutableStateOf(HomeFilter.All) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val mixes = remember(library, counts) { Mixes.daily(library, counts) }
    val newAlbums = remember(library) { library.albums.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }.take(12) }
    val featured = remember(mixes, newAlbums) {
        (mixes.map { m ->
            Featured(m.title, m.subtitle, "MADE FOR YOU", m.songs.distinctBy { it.albumId }.map { it.art }.take(4), m.songs) { nav.openMix(m.index) }
        } + newAlbums.take(3).map { a ->
            Featured(a.title, a.artist, "NEW IN YOUR LIBRARY", listOf(a.art), a.songs) { nav.openAlbum(a.id) }
        }).take(6)
    }
    val topArtists = remember(library, counts) {
        library.artists.filterNot { it.name.startsWith("Unknown") }
            .sortedByDescending { a -> a.songs.sumOf { counts[it.id] ?: 0 } * 1000 + a.songs.size }.take(15)
    }
    val songList = remember(library, counts, recentIds) {
        val played = counts.entries.sortedByDescending { it.value }.mapNotNull { library.songsById[it.key] }
        (played + recentIds.mapNotNull { library.songsById[it] } + library.songs.sortedByDescending { it.dateAdded }).distinctBy { it.id }
    }
    val rediscover = remember(library, counts, recentIds) { Mixes.rediscover(library, counts, recentIds) }
    val show = { f: HomeFilter -> filter == HomeFilter.All || filter == f }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        // header: big "Music" title, black search button, settings
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 18.dp, top = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Music", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp), modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(46.dp).background(Wave.Ink, CircleShape).clickable { nav.openSearch() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Search, "Search", tint = Color.White, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(10.dp))
                GlassCircle(onClick = { nav.openSettings() }, size = 46.dp) { Icon(Icons.Rounded.Settings, "Settings", modifier = Modifier.size(22.dp)) }
            }
        }
        // mixed-weight greeting (option 2)
        item {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(greeting) }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Wave.TextSecondary)) { append(", what will you\n") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Wave.TextSecondary)) { append("play ") }
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("today?") }
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp),
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 10.dp)
            )
        }
        // chips: black when selected, white otherwise (option 2)
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HomeFilter.entries) { f ->
                    val sel = f == filter
                    Text(
                        f.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Color.White else Wave.Ink,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (sel) Wave.Ink else Color.White)
                            .clickable { filter = f }.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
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

        // featured banners (option 1), with flower covers (option 2)
        if (filter == HomeFilter.All && featured.isNotEmpty()) item {
            val pager = rememberPagerState { featured.size }
            HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 22.dp), pageSpacing = 12.dp, modifier = Modifier.fillMaxWidth()) { page ->
                FeaturedBanner(featured[page])
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
                repeat(featured.size) { i ->
                    val sel = i == pager.currentPage
                    Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(if (sel) 18.dp else 6.dp)
                        .background(if (sel) Wave.Ink else Color.Black.copy(alpha = 0.15f), RoundedCornerShape(3.dp)))
                }
            }
        }

        if (show(HomeFilter.Albums) && newAlbums.isNotEmpty()) {
            item { SectionTitle("New Albums") { nav.openLibrary() } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(newAlbums, key = { it.id }) { AlbumCard(it, 112.dp) }
                }
            }
        }

        if (show(HomeFilter.Playlists)) {
            item { SectionTitle("Your Playlists") { nav.openLibrary() } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        CoverCard("Liked Songs", "${liked.size} songs", { nav.openLiked() }) { m ->
                            Box(m.background(Wave.Ink), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                    item {
                        CoverCard("All Songs", "${library.songs.size} songs", { nav.openAllSongs() }) { m ->
                            Box(m.background(Color.White), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.LibraryMusic, null, tint = Wave.Ink, modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                    items(playlists, key = { it.id }) { p ->
                        CoverCard(p.name, "${p.songIds.size} songs", { nav.openPlaylist(p.id) }) { m -> PlaylistArt(p, library, m, RoundedCornerShape(0.dp), 130.dp) }
                    }
                    items(mixes, key = { "m${it.index}" }) { mx ->
                        val arts = remember(mx) { mx.songs.distinctBy { it.albumId }.map { it.art }.take(4) }
                        CoverCard(mx.title, mx.subtitle, { nav.openMix(mx.index) }) { m -> MosaicArt(arts, m, RoundedCornerShape(0.dp), 130.dp) }
                    }
                }
            }
        }

        if (show(HomeFilter.Artists) && topArtists.isNotEmpty()) {
            item { SectionTitle("Top Artists") { nav.openLibrary() } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(topArtists, key = { it.name }) { ArtistFlower(it) }
                }
            }
        }

        if (show(HomeFilter.Songs) && songList.isNotEmpty()) {
            item { SectionTitle("Song List") { nav.openAllSongs() } }
            val list = songList.take(if (filter == HomeFilter.Songs) 40 else 6)
            itemsIndexed(list, key = { _, s -> "l${s.id}" }) { i, s ->
                PlayRow(s, s.id == state.currentId && state.isPlaying) { app.player.play(list, i) }
            }
        }

        if (filter == HomeFilter.All && rediscover.size >= 4) {
            item { SectionTitle("Rediscover", action = null) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(rediscover, key = { _, s -> "r${s.id}" }) { i, s ->
                        CoverCard(s.title, s.artist, { app.player.play(rediscover, i) }) { m -> Artwork(s.art, m, RoundedCornerShape(0.dp), sizeHint = 130.dp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SectionTitle(title: String, action: String? = "See all", onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 26.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), modifier = Modifier.weight(1f))
        action?.let {
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(it, style = MaterialTheme.typography.labelMedium, color = Wave.TextSecondary)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Wave.TextSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FeaturedBanner(f: Featured) {
    val app = OwnWaveApp.instance
    val flower = remember { scallopShape() }
    Box(
        Modifier.fillMaxWidth().height(184.dp).clip(RoundedCornerShape(26.dp))
            .background(Color(0xFFE9E3DA)).clickable(onClick = f.open)
    ) {
        // three overlapping flower covers on the right
        val arts = (f.arts + f.arts + f.arts).take(3)
        Box(Modifier.align(Alignment.CenterEnd).size(width = 190.dp, height = 184.dp)) {
            Artwork(arts.getOrNull(1), Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 6.dp).size(86.dp).shadow(10.dp, flower), flower, sizeHint = 90.dp)
            Artwork(arts.getOrNull(2), Modifier.align(Alignment.BottomEnd).padding(bottom = 8.dp, end = 48.dp).size(74.dp).shadow(10.dp, flower), flower, sizeHint = 80.dp)
            Artwork(arts.getOrNull(0), Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(112.dp).shadow(14.dp, flower), flower, sizeHint = 120.dp)
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp).width(150.dp)) {
            Text(f.tag, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp), color = Wave.TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(f.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(f.subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Wave.Ink).clickable { app.player.play(f.songs) }
                    .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text("Play", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

@Composable
private fun ArtistFlower(artist: Artist) {
    val nav = LocalNavigator.current
    val flower = remember { scallopShape(lobes = 8, depth = 0.08f) }
    Column(Modifier.width(78.dp).clickable { nav.openArtist(artist.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Artwork(artist.art, Modifier.size(74.dp), flower, sizeHint = 80.dp, icon = ArtistIcon, colorFilter = Wave.desaturate(0f))
        Spacer(Modifier.height(6.dp))
        Text(artist.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CoverCard(title: String, subtitle: String, onClick: () -> Unit, art: @Composable (Modifier) -> Unit) {
    Column(Modifier.width(130.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(130.dp).clip(RoundedCornerShape(22.dp))) { art(Modifier.fillMaxSize()) }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** List row with a round play button, like the reference designs. */
@Composable
private fun PlayRow(song: Song, playing: Boolean, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(start = 22.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(song.art, Modifier.size(54.dp), RoundedCornerShape(16.dp), sizeHint = 54.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${song.artist} • ${formatDuration(song.durationMs)}", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.size(38.dp).clip(CircleShape)
                .background(Wave.Ink)
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (playing) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        SongMenuButton(song)
    }
}

@Composable
fun AlbumCard(album: Album, width: Dp = 150.dp) {
    val nav = LocalNavigator.current
    Column(Modifier.width(width).clickable { nav.openAlbum(album.id) }) {
        Artwork(album.art, Modifier.size(width), RoundedCornerShape(22.dp), sizeHint = width)
        Spacer(Modifier.height(8.dp))
        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


