package com.ownwave.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Song
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass

/** Multi-select: long-press a song to start, then tap to add/remove more. */
@Stable
class SongSelection {
    val ids = mutableStateListOf<Long>()
    /** Songs visible on the current screen, used by "select all". */
    var visible: List<Song> = emptyList()
    val active: Boolean get() = ids.isNotEmpty()
    operator fun contains(id: Long) = id in ids
    fun toggle(id: Long) { if (id in ids) ids.remove(id) else ids.add(id) }
    fun clear() = ids.clear()
}

val LocalSelection = staticCompositionLocalOf { SongSelection() }

@Composable
fun SelectionBar(selection: SongSelection, modifier: Modifier = Modifier) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val ctx = LocalContext.current
    val songs = selection.ids.mapNotNull { app.song(it) }
    val actions = LocalSongActions.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .background(Color(0xFF2A2A2A), RoundedCornerShape(12.dp))
            .glass(RoundedCornerShape(12.dp), 0.0f)
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { selection.clear() }) { Icon(Icons.Rounded.Close, "Cancel") }
            Text("${songs.size} selected", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                selection.visible.forEach { if (it.id !in selection) selection.ids.add(it.id) }
            }) { Icon(Icons.Rounded.SelectAll, "Select all") }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            BarAction(Icons.Rounded.PlayArrow, "Play") { app.player.play(songs); selection.clear() }
            BarAction(Icons.AutoMirrored.Rounded.QueueMusic, "Queue") {
                songs.forEach { app.player.addToQueue(it) }
                Toast.makeText(ctx, "Added ${songs.size} to queue", Toast.LENGTH_SHORT).show()
                selection.clear()
            }
            BarAction(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist") { nav.addToPlaylist(songs.map { it.id }); selection.clear() }
            BarAction(Icons.Rounded.DeleteForever, "Delete") { actions.delete(songs); selection.clear() }
            BarAction(Icons.Rounded.FavoriteBorder, "Like") {
                songs.forEach { if (!app.history.isLiked(it.id)) app.history.toggleLike(it.id) }
                Toast.makeText(ctx, "Added to Liked Songs", Toast.LENGTH_SHORT).show()
                selection.clear()
            }
        }
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

