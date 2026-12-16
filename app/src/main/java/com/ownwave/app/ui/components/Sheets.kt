package com.ownwave.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.data.Song
import com.ownwave.app.data.formatDuration
import com.ownwave.app.ui.theme.Wave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ---------------------------------------------------------------- sharing helpers

fun shareText(ctx: Context, text: String) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun shareSong(ctx: Context, song: Song) = shareText(ctx, "🎧 Listening to \"${song.title}\" by ${song.artist} on Own Wave")

suspend fun shareImage(ctx: Context, bitmap: Bitmap, name: String) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "shares").apply { mkdirs() }
        File(dir, "$name.png").also { f -> f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    ctx.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            null
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.Black else Color.White,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Wave.Green else Color.White.copy(alpha = 0.1f))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp)
    )
}

// ---------------------------------------------------------------- playback speed & pitch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedSheet(onDismiss: () -> Unit) {
    val app = OwnWaveApp.instance
    val sp by app.player.speed.collectAsState()
    var skipSilence by remember { mutableStateOf(app.settings.getBoolean("skip_silence", false)) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Wave.SurfaceHigh) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            SheetTitle("Playback")
            Text("Speed", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp))
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0.5f, 0.75f, 0.9f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f)) { v ->
                    Chip(if (v == 1f) "Normal" else "${v}×", sp.first == v) { app.player.setSpeed(v, sp.second) }
                }
            }
            Text("Pitch", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp))
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0.8f to "Deep", 0.9f to "Low", 1f to "Normal", 1.1f to "High", 1.25f to "Chipmunk")) { (v, n) ->
                    Chip(n, sp.second == v) { app.player.setSpeed(sp.first, v) }
                }
            }
            Text(
                "Tip: 1.25× speed with \"High\" pitch gives the sped-up / nightcore sound; 0.8× with \"Deep\" gives slowed.",
                style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
            Row(
                Modifier.fillMaxWidth().clickable { skipSilence = !skipSilence; app.settings.edit().putBoolean("skip_silence", skipSilence).apply() }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Skip silence", style = MaterialTheme.typography.bodyLarge)
                    Text("Jump over quiet gaps in songs", style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
                }
                Switch(skipSilence, { skipSilence = it; app.settings.edit().putBoolean("skip_silence", it).apply() },
                    colors = SwitchDefaults.colors(checkedTrackColor = Wave.Green, checkedThumbColor = Color.Black))
            }
            if (sp.first != 1f || sp.second != 1f) {
                Text(
                    "Reset to normal", color = Wave.Green, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 20.dp, top = 8.dp).clickable { app.player.setSpeed(1f, 1f) }
                )
            }
        }
    }
}

// ---------------------------------------------------------------- song info

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongInfoSheet(song: Song, onDismiss: () -> Unit) {
    val app = OwnWaveApp.instance
    val ctx = LocalContext.current
    val counts by app.history.playCounts.collectAsState()
    val listened by app.history.listened.collectAsState()
    var details by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(song.id) {
        details = withContext(Dispatchers.IO) {
            val out = mutableListOf<Pair<String, String>>()
            runCatching {
                ctx.contentResolver.query(song.uri, arrayOf(MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.MIME_TYPE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        out += "File" to c.getString(0)
                        out += "Size" to "%.1f MB".format(c.getLong(1) / 1_048_576.0)
                        out += "Format" to (c.getString(2)?.substringAfter('/')?.uppercase() ?: "?")
                    }
                }
            }
            runCatching {
                val r = android.media.MediaMetadataRetriever()
                r.setDataSource(ctx, song.uri)
                r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { out += "Quality" to "${it / 1000} kbps" }
                r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() }?.let { out += "Genre" to it }
                r.release()
            }
            out
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Wave.SurfaceHigh) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(song.art, Modifier.size(64.dp), RoundedCornerShape(6.dp), sizeHint = 64.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = Wave.TextSecondary)
                }
            }
            val rows = listOf(
                "Album" to song.album,
                "Length" to formatDuration(song.durationMs),
                "Year" to (song.year.takeIf { it > 0 }?.toString() ?: "—"),
                "Plays" to "${counts[song.id] ?: 0}",
                "Listened" to "${(listened[song.id] ?: 0) / 60_000} min",
                "Added" to java.text.DateFormat.getDateInstance().format(java.util.Date(song.dateAdded * 1000)),
                "Folder" to song.folder,
            ) + details
            rows.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp)) {
                    Text(k, color = Wave.TextSecondary, modifier = Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium)
                    Text(v, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- lyric cards

private val cardStyles = listOf("Cover", "Midnight", "Sunset", "Mint")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricCardSheet(song: Song, line: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var style by remember { mutableIntStateOf(0) }
    val cover = com.ownwave.app.ui.screens.rememberArtColor(song.art, Color(0xFF3A3A3A))
    val bg = when (style) {
        0 -> Brush.verticalGradient(listOf(lerp(cover, Color.White, 0.1f), lerp(cover, Color.Black, 0.55f)))
        1 -> Brush.verticalGradient(listOf(Color(0xFF1B1F3B), Color(0xFF050608)))
        2 -> Brush.linearGradient(listOf(Color(0xFFFF7E5F), Color(0xFF8E2DE2)))
        else -> Brush.linearGradient(listOf(Color(0xFF00C9A7), Color(0xFF0B3D5C)))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = Wave.SurfaceHigh) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SheetTitle("Share lyric")
            // the card itself (recorded into a layer so it can be saved as a picture)
            Box(
                Modifier.padding(horizontal = 40.dp, vertical = 8.dp).fillMaxWidth().aspectRatio(0.8f)
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }
                    .clip(RoundedCornerShape(22.dp)).background(bg)
            ) {
                Column(Modifier.fillMaxSize().padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Artwork(song.art, Modifier.size(44.dp), RoundedCornerShape(6.dp), sizeHint = 48.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(song.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.artist, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(line, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp, maxLines = 7, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Own Wave", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                cardStyles.forEachIndexed { i, name ->
                    Chip(name, style == i) { style = i }
                }
            }
            Button(
                onClick = { scope.launch { shareImage(ctx, layer.toImageBitmap().asAndroidBitmap(), "lyric_card") } },
                colors = ButtonDefaults.buttonColors(containerColor = Wave.Green, contentColor = Color.Black),
                shape = RoundedCornerShape(50), modifier = Modifier.padding(horizontal = 40.dp).fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.Share, null)
                Spacer(Modifier.width(8.dp))
                Text("Share", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

