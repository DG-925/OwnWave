package com.ownwave.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.ImportResult
import com.ownwave.app.data.PlaylistImporter
import com.ownwave.app.ui.components.Artwork
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.theme.Wave
import kotlinx.coroutines.launch

@Composable
private fun ToolHeader(title: String) {
    val nav = LocalNavigator.current
    Row(Modifier.statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

private val SpotifyGreen = Color.White

/** UI state of the import screen; exposed so screenshot tests can show a finished import. */
sealed interface ImportUi {
    data object Idle : ImportUi
    data object Loading : ImportUi
    data class Error(val message: String) : ImportUi
    data class Done(val result: ImportResult, val total: Int) : ImportUi
}

@Composable
fun ImportScreen(contentPadding: PaddingValues, initial: ImportUi = ImportUi.Idle) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var fromLink by rememberSaveable { mutableStateOf(true) }
    var input by rememberSaveable { mutableStateOf("") }
    var ui by remember { mutableStateOf(initial) }
    var name by remember(ui) { mutableStateOf((ui as? ImportUi.Done)?.result?.name.orEmpty()) }

    fun run() {
        ui = ImportUi.Loading
        scope.launch {
            ui = try {
                val remote = if (fromLink) app.importer.fetchSpotify(input) else app.importer.parseText(input)
                if (remote.tracks.isEmpty()) ImportUi.Error("No songs found in that ${if (fromLink) "playlist" else "list"}.")
                else ImportUi.Done(app.importer.match(remote, app.music.library.value), remote.tracks.size)
            } catch (e: PlaylistImporter.ImportException) {
                ImportUi.Error(e.message ?: "Import failed")
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { ToolHeader("Import a playlist") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    "Paste a Spotify playlist or album link. Own Wave finds those songs on your phone and builds the playlist for you.",
                    style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Spotify link", false to "Song list").forEach { (v, label) ->
                        FilterChip(
                            selected = fromLink == v, onClick = { fromLink = v; ui = ImportUi.Idle },
                            label = { Text(label) }, shape = RoundedCornerShape(50), border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Wave.SurfaceHigh, labelColor = Wave.TextPrimary,
                                selectedContainerColor = Wave.Green,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    placeholder = {
                        Text(
                            if (fromLink) "https://open.spotify.com/playlist/…" else "One song per line, e.g.\nArtist - Song title",
                            color = Wave.TextSecondary
                        )
                    },
                    leadingIcon = if (fromLink) ({ Icon(Icons.Rounded.Link, null) }) else null,
                    trailingIcon = {
                        IconButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.let { input = it }
                        }) { Icon(Icons.Rounded.ContentPaste, "Paste") }
                    },
                    singleLine = fromLink, minLines = if (fromLink) 1 else 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Wave.Violet, cursorColor = Wave.Violet),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = ::run, enabled = input.isNotBlank() && ui != ImportUi.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = Wave.Green, contentColor = Color.Black),
                    shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (ui == ImportUi.Loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Find my songs", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, null, tint = Wave.TextSecondary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Own Wave can't download music from Spotify (it's copy-protected). Songs that aren't on your phone are listed so you can get them, then import again.",
                        style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary
                    )
                }
            }
        }

        when (val s = ui) {
            is ImportUi.Error -> item {
                Row(
                    Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x33E5484D)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = Wave.Danger)
                    Spacer(Modifier.width(10.dp))
                    Text(s.message)
                }
            }
            is ImportUi.Done -> {
                val r = s.result
                item {
                    Column(
                        Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF242424), Wave.Surface))).padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = SpotifyGreen)
                            Spacer(Modifier.width(8.dp))
                            Text("Found ${r.matched.size} of ${s.total} songs on your phone", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = name, onValueChange = { name = it }, label = { Text("Playlist name") }, singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SpotifyGreen, cursorColor = SpotifyGreen, focusedLabelColor = SpotifyGreen),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val p = app.playlists.create(name, r.matched.map { it.id }, r.missing)
                                Toast.makeText(ctx, "Created ${p.name}", Toast.LENGTH_SHORT).show()
                                nav.openPlaylist(p.id)
                            },
                            enabled = r.matched.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                            shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()
                        ) { Text("Create playlist (${r.matched.size} songs)", fontWeight = FontWeight.Bold) }
                    }
                }
                if (r.matched.isNotEmpty()) {
                    item { Text("On your phone", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(r.matched, key = { it.id }) { song ->
                                Column(Modifier.width(92.dp)) {
                                    Artwork(song.art, Modifier.size(92.dp), RoundedCornerShape(8.dp), sizeHint = 92.dp)
                                    Text(song.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                if (r.missing.isNotEmpty()) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Not on your phone (${r.missing.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val text = r.missing.joinToString("\n") { if (it.artist.isBlank()) it.title else "${it.artist} - ${it.title}" }
                                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("Missing songs", text))
                                Toast.makeText(ctx, "Copied list", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy list")
                            }
                        }
                    }
                    itemsIndexed(r.missing) { _, t ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(Wave.TextSecondary.copy(alpha = 0.5f), CircleShape))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (t.artist.isNotBlank()) Text(t.artist, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, maxLines = 1)
                            }
                            IconButton(onClick = { com.ownwave.app.ui.components.openUrl(ctx, searchUrl(t)) }) {
                                Icon(Icons.Rounded.Search, "Search for ${t.title}", tint = Wave.Green)
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** A web search for a song the user doesn't have yet. */
fun searchUrl(t: com.ownwave.app.data.RemoteTrack): String =
    "https://www.google.com/search?q=" + android.net.Uri.encode(listOf(t.artist, t.title, "song").filter { it.isNotBlank() }.joinToString(" "))

// ------------------------- Equalizer -------------------------

/** Rotates a horizontal Slider into a vertical one (input included). */
private fun Modifier.vertical() = this
    .graphicsLayer { rotationZ = 270f; transformOrigin = TransformOrigin(0f, 0f) }
    .layout { measurable, constraints ->
        val p = measurable.measure(
            Constraints(minWidth = constraints.minHeight, maxWidth = constraints.maxHeight, minHeight = constraints.minWidth, maxHeight = constraints.maxWidth)
        )
        layout(p.height, p.width) { p.place(-p.width, 0) }
    }

@Composable
fun EqualizerScreen(contentPadding: PaddingValues) {
    val effects = OwnWaveApp.instance.effects
    val eq by effects.state.collectAsState()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { ToolHeader("Equalizer") }
        if (!eq.available) {
            item {
                Text(
                    "The equalizer isn't available on this device right now. Start playing a song and try again.",
                    color = Wave.TextSecondary, modifier = Modifier.padding(20.dp)
                )
            }
            return@LazyColumn
        }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wave.Surface)
                    .clickable { effects.setEnabled(!eq.enabled) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Equalizer", style = MaterialTheme.typography.titleMedium)
                    Text(if (eq.enabled) "On" else "Off", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
                }
                Switch(eq.enabled, { effects.setEnabled(it) }, colors = SwitchDefaults.colors(checkedTrackColor = Wave.Green, checkedThumbColor = Color.Black, uncheckedTrackColor = Wave.SurfaceHigh))
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(eq.presets) { i, p ->
                    FilterChip(
                        selected = eq.preset == i, onClick = { effects.usePreset(i) }, label = { Text(p) },
                        shape = RoundedCornerShape(50), border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Wave.SurfaceHigh, labelColor = Wave.TextPrimary,
                            selectedContainerColor = Wave.Green, selectedLabelColor = Color.Black
                        )
                    )
                }
            }
        }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wave.Surface)
                    .padding(vertical = 16.dp, horizontal = 4.dp)
                    .graphicsLayer { alpha = if (eq.enabled) 1f else 0.5f },
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                eq.bandHz.forEachIndexed { i, hz ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        val level = eq.levels.getOrElse(i) { 0 }
                        Text("${if (level > 0) "+" else ""}${level / 100}", style = MaterialTheme.typography.labelSmall, color = Wave.Cyan)
                        Box(Modifier.height(200.dp), contentAlignment = Alignment.Center) {
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { effects.setBand(i, it.toInt()) },
                                valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Wave.Violet, inactiveTrackColor = Wave.SurfaceHigh),
                                modifier = Modifier.vertical().width(200.dp).height(40.dp)
                            )
                        }
                        Text(if (hz >= 1000) "${hz / 1000}k" else "$hz", style = MaterialTheme.typography.labelSmall, color = Wave.TextSecondary, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (eq.bassSupported) item {
            Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wave.Surface).padding(16.dp)) {
                Text("Bass boost", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = eq.bass.toFloat(), onValueChange = { effects.setBass(it.toInt()) }, valueRange = 0f..1000f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Wave.Cyan, inactiveTrackColor = Wave.SurfaceHigh)
                )
            }
        }
        item {
            TextButton(onClick = { effects.reset() }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Reset to flat", color = Wave.TextSecondary) }
        }
    }
}

