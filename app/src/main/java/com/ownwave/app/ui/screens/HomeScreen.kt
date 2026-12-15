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
        // header: avatar badge, greeting, settings
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(46.dp).background(Wave.silverGradient, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = Color.Black, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("$greeting,", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
                    Text("Welcome back", style = MaterialTheme.typography.titleLarge)
                }
                GlassCircle(onClick = { nav.openSettings() }) { Icon(Icons.Rounded.Settings, "Settings", modifier = Modifier.size(22.dp)) }
            }
        }
        // search pill
        item {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().glass(RoundedCornerShape(50))
                    .clickable { nav.openSearch() }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, null, tint = Wave.TextSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Search songs, albums or artists", color = Wave.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        // filter chips
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HomeFilter.entries) { f ->
                    val sel = f == filter
                    Text(
                        f.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Color.Black else Wave.TextPrimary,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .then(if (sel) Modifier.background(Color.White) else Modifier.glass(RoundedCornerShape(50)))
                            .clickable { filter = f }.padding(horizontal = 18.dp, vertical = 9.dp)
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

        // featured carousel with peeking neighbours
        if (filter == HomeFilter.All && featured.isNotEmpty()) item {
            val pager = rememberPagerState { featured.size }
            Spacer(Modifier.height(18.dp))
            HorizontalPager(
                pager, contentPadding = PaddingValues(horizontal = 36.dp), pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val off = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                FeaturedCard(
                    featured[page],
                    Modifier.graphicsLayer {
                        val s = lerp(1f, 0.9f, off); scaleX = s; scaleY = s; alpha = lerp(1f, 0.6f, off)
                    }
                )
            }
            // page dots
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
                repeat(featured.size) { i ->
                    val sel = i == pager.currentPage
                    Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(if (sel) 18.dp else 6.dp)
                        .background(if (sel) Color.White else Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp)))
                }
            }
        }

        if (show(HomeFilter.Playlists)) {
            item { SectionTitle("Your Playlists") { nav.openLibrary() } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        CoverCard("Liked Songs", "${liked.size} songs", { nav.openLiked() }) { m ->
                            Box(m.background(Wave.silverGradient), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Favorite, null, tint = Color.Black, modifier = Modifier.size(42.dp))
                            }
                        }
                    }
                    item {
                        CoverCard("All Songs", "${library.songs.size} songs", { nav.openAllSongs() }) { m ->
                            Box(m.background(Wave.greyGradient), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.LibraryMusic, null, tint = Color.White, modifier = Modifier.size(42.dp))
                            }
                        }
                    }
                    items(playlists, key = { it.id }) { p ->
                        CoverCard(p.name, "${p.songIds.size} songs", { nav.openPlaylist(p.id) }) { m -> PlaylistArt(p, library, m, RoundedCornerShape(0.dp), 150.dp) }
                    }
                    items(mixes, key = { "m${it.index}" }) { mx ->
                        val arts = remember(mx) { mx.songs.distinctBy { it.albumId }.map { it.art }.take(4) }
                        CoverCard(mx.title, mx.subtitle, { nav.openMix(mx.index) }) { m -> MosaicArt(arts, m, RoundedCornerShape(0.dp), 150.dp) }
                    }
                }
            }
        }

        if (show(HomeFilter.Artists) && topArtists.isNotEmpty()) {
            item { SectionTitle("Top Artists") { nav.openLibrary() } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(topArtists, key = { it.name }) { ArtistCircle(it) }
                }
            }
        }

        if (show(HomeFilter.Albums) && newAlbums.isNotEmpty()) {
            item { SectionTitle("New Albums") { nav.openLibrary() } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(newAlbums, key = { it.id }) { AlbumCard(it) }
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
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(rediscover, key = { _, s -> "r${s.id}" }) { i, s ->
                        CoverCard(s.title, s.artist, { app.player.play(rediscover, i) }) { m -> Artwork(s.art, m, RoundedCornerShape(0.dp), sizeHint = 150.dp) }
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
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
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
private fun FeaturedCard(f: Featured, modifier: Modifier) {
    val app = OwnWaveApp.instance
    val shape = RoundedCornerShape(30.dp)
    Box(modifier.fillMaxWidth().aspectRatio(0.86f).clip(shape).clickable(onClick = f.open)) {
        if (f.arts.size >= 4) MosaicArt(f.arts, Modifier.fillMaxSize(), shape, 340.dp)
        else Artwork(f.arts.firstOrNull(), Modifier.fillMaxSize(), shape, sizeHint = 340.dp)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
        Text(
            f.tag, style = MaterialTheme.typography.labelSmall, letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing * 2,
            modifier = Modifier.padding(16.dp).glass(RoundedCornerShape(50), 0.18f).padding(horizontal = 12.dp, vertical = 5.dp)
        )
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp)
                .glass(RoundedCornerShape(22.dp), 0.14f).padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(f.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(f.subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.size(46.dp).background(Color.White, CircleShape).clickable { app.player.play(f.songs) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.Black) }
        }
    }
}

@Composable
private fun CoverCard(title: String, subtitle: String, onClick: () -> Unit, art: @Composable (Modifier) -> Unit) {
    Column(Modifier.width(150.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(150.dp).clip(RoundedCornerShape(22.dp))) { art(Modifier.fillMaxSize()) }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** List row with a round play button, like the reference designs. */
@Composable
private fun PlayRow(song: Song, playing: Boolean, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(start = 20.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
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
                .then(if (playing) Modifier.background(Color.White) else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape))
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (playing) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow, "Play", tint = if (playing) Color.Black else Color.White, modifier = Modifier.size(20.dp))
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

@Composable
private fun ArtistCircle(artist: Artist) {
    val nav = LocalNavigator.current
    Column(Modifier.width(84.dp).clickable { nav.openArtist(artist.name) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(78.dp).border(1.5.dp, Color.White.copy(alpha = 0.3f), CircleShape).padding(4.dp)) {
            Artwork(artist.art, Modifier.fillMaxSize(), CircleShape, sizeHint = 78.dp, icon = ArtistIcon)
        }
        Spacer(Modifier.height(6.dp))
        Text(artist.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

