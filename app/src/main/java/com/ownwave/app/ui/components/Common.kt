package com.ownwave.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.ownwave.app.data.OnlineMusic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Song
import com.ownwave.app.data.formatDuration
import com.ownwave.app.ui.theme.Wave

/** Navigation actions available anywhere in the tree. */
interface Navigator {
    fun openAlbum(id: Long)
    fun openArtist(name: String)
    fun openNowPlaying()
    fun openSettings()
    fun openLiked()
    fun openAllSongs()
    fun openFolder(path: String)
    fun openImport()
    fun openEqualizer()
    fun openOnline(free: Boolean)
    fun openMix(index: Int)
    fun openPlaylist(id: Long)
    fun addToPlaylist(songIds: List<Long>)
    fun back()
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArt: Boolean = true,
    index: Int? = null,
    playlistId: Long? = null,
) {
    val selection = LocalSelection.current
    val selected = song.id in selection
    Row(
        modifier
            .fillMaxWidth()
            .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .combinedClickable(
                onClick = { if (selection.active) selection.toggle(song.id) else onClick() },
                onLongClick = { selection.toggle(song.id) },
            )
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showArt) {
            Box {
                Artwork(song.art, Modifier.size(50.dp), RoundedCornerShape(8.dp), sizeHint = 50.dp)
                if (selected) Box(
                    Modifier.size(50.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.CheckCircle, null, tint = Wave.Cyan) }
            }
            Spacer(Modifier.width(14.dp))
        } else if (index != null) {
            Box(Modifier.width(32.dp), contentAlignment = Alignment.CenterStart) {
                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Wave.Cyan, modifier = Modifier.size(20.dp))
                else if (isCurrent) Icon(Icons.Rounded.GraphicEq, null, tint = Wave.Cyan, modifier = Modifier.size(18.dp))
                else Text("$index", style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary)
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent && showArt) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrent) Color.White else Color(0xFFE2E2E2),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                when {
                    !showArt -> song.artist
                    song.isPreview -> "${song.artist} • Preview"
                    song.downloadable -> "${song.artist} • ${formatDuration(song.durationMs)} • Free download"
                    else -> "${song.artist} • ${formatDuration(song.durationMs)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Wave.TextSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (!selection.active) SongMenuButton(song, playlistId = playlistId) else Spacer(Modifier.size(48.dp))
    }
}

@Composable
fun SongMenuButton(song: Song, tint: Color = Wave.TextSecondary, playlistId: Long? = null) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    var open by remember { mutableStateOf(false) }
    val liked by app.history.liked.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, "More", tint = tint)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = Wave.SurfaceHigh,
            shape = RoundedCornerShape(14.dp)
        ) {
            val isLiked = song.id in liked
            MenuItem(if (isLiked) "Remove from Liked" else "Like", if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder) {
                app.history.toggleLike(song.id); open = false
            }
            MenuItem("Add to playlist", Icons.Rounded.LibraryAdd) { open = false; nav.addToPlaylist(listOf(song.id)) }
            if (playlistId != null) {
                MenuItem("Remove from this playlist", Icons.Rounded.RemoveCircleOutline) {
                    app.playlists.remove(playlistId, song.id); open = false
                }
            }
            MenuItem("Play next", Icons.AutoMirrored.Rounded.QueueMusic) { app.player.playNext(song); open = false }
            MenuItem("Add to queue", Icons.AutoMirrored.Rounded.PlaylistAdd) { app.player.addToQueue(song); open = false }
            if (!song.isOnline) {
                MenuItem("Go to album", Icons.Rounded.Album) { open = false; nav.openAlbum(song.albumId) }
                MenuItem("Go to artist", Icons.Rounded.Person) { open = false; nav.openArtist(song.artist) }
            }
            if (song.downloadable) {
                MenuItem("Download to phone", Icons.Rounded.Download) {
                    open = false
                    Toast.makeText(ctx, "Downloading ${song.title}…", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        val r = app.online.download(song)
                        Toast.makeText(
                            ctx,
                            if (r.isSuccess) "Saved to Music/Own Wave" else "Download failed: ${r.exceptionOrNull()?.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            if (song.isPreview) {
                MenuItem("Full song on Spotify", Icons.AutoMirrored.Rounded.OpenInNew) {
                    open = false; openUrl(ctx, OnlineMusic.spotifySearch(song))
                }
                MenuItem("Full song on YouTube Music", Icons.AutoMirrored.Rounded.OpenInNew) {
                    open = false; openUrl(ctx, OnlineMusic.youtubeMusicSearch(song))
                }
            }
        }
    }
}

fun openUrl(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = { Icon(icon, null) },
        onClick = onClick
    )
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        action?.invoke()
    }
}

@Composable
fun GradientPlayButton(onClick: () -> Unit, size: Dp = 56.dp, icon: ImageVector) {
    Box(
        Modifier
            .size(size)
            .background(Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.Black, modifier = Modifier.size(size * 0.5f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.GraphicEq, null, tint = Wave.Violet, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary)
    }
}
