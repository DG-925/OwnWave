package com.ownwave.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Library
import com.ownwave.app.data.Playlist
import com.ownwave.app.ui.theme.Wave

/** 2x2 mosaic of the playlist's album covers, like a real streaming app. */
@Composable
fun PlaylistArt(playlist: Playlist, library: Library, modifier: Modifier, shape: Shape, sizeHint: Dp) {
    val arts = remember(playlist.songIds, library) {
        playlist.songIds.asSequence().mapNotNull { library.songsById[it] ?: OwnWaveApp.instance.song(it) }
            .distinctBy { it.art.url ?: it.albumId.toString() }.map { it.art }.take(4).toList()
    }
    val version by OwnWaveApp.instance.covers.version.collectAsState()
    val custom = remember(playlist.id, version) { OwnWaveApp.instance.covers.playlistArt(playlist.id) }
    if (custom != null) Artwork(custom, modifier, shape, sizeHint = sizeHint)
    else MosaicArt(arts, modifier, shape, sizeHint)
}

@Composable
fun MosaicArt(arts: List<com.ownwave.app.data.ArtKey>, modifier: Modifier, shape: Shape, sizeHint: Dp) {
    when {
        arts.size >= 4 -> Column(modifier.clip(shape)) {
            for (r in 0 until 2) Row(Modifier.weight(1f)) {
                for (c in 0 until 2) Artwork(arts[r * 2 + c], Modifier.weight(1f).fillMaxSize(), RoundedCornerShape(0.dp), sizeHint = sizeHint / 2)
            }
        }
        arts.isNotEmpty() -> Artwork(arts[0], modifier, shape, sizeHint = sizeHint)
        else -> Box(
            modifier.clip(shape).background(Wave.greyGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Wave.TextSecondary, modifier = Modifier.size(sizeHint * 0.36f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(songIds: List<Long>, onDismiss: () -> Unit) {
    val app = OwnWaveApp.instance
    val ctx = LocalContext.current
    val playlists by app.playlists.playlists.collectAsState()
    val library by app.music.library.collectAsState()
    var creating by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Wave.Surface,
    ) {
        Text(
            if (songIds.size == 1) "Add to playlist" else "Add ${songIds.size} songs to playlist",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp).navigationBarsPadding()) {
            item {
                Row(
                    Modifier.fillMaxWidth().clickable { creating = true }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(Wave.brush), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, null, tint = Color.Black)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text("New playlist", style = MaterialTheme.typography.titleMedium)
                }
            }
            items(playlists, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        val added = app.playlists.add(p.id, songIds)
                        val msg = if (added == 0) "Already in ${p.name}" else "Added to ${p.name}"
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlaylistArt(p, library, Modifier.size(52.dp), RoundedCornerShape(8.dp), 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${p.songIds.size} songs", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog("New playlist", "My playlist #${playlists.size + 1}", "Create", onDismiss = { creating = false }) { name ->
            val p = app.playlists.create(name, songIds)
            Toast.makeText(ctx, "Added to ${p.name}", Toast.LENGTH_SHORT).show()
            creating = false
            onDismiss()
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Wave.Surface,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value, onValueChange = { value = it }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, cursorColor = Color.White),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.text) }, enabled = value.text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Wave.Green, contentColor = Color.Black)
            ) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
