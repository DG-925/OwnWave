package com.ownwave.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.imageLoader
import com.ownwave.app.BuildConfig
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.ui.theme.glass
import com.ownwave.app.update.UpdateState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(contentPadding: PaddingValues) {
    val app = OwnWaveApp.instance
    val nav = LocalNavigator.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val update by app.updates.state.collectAsState()
    val library by app.music.library.collectAsState()
    val scanning by app.music.scanning.collectAsState()
    var autoUpdate by remember { mutableStateOf(app.updates.autoCheck) }
    var onlineArt by remember { mutableStateOf(app.onlineArtwork.enabled) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(bottom = contentPadding.calculateBottomPadding())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
        }

        // App card
        Row(
            Modifier.padding(16.dp).fillMaxWidth().glass(RoundedCornerShape(26.dp)).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(52.dp).background(Wave.silverGradient, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.GraphicEq, null, tint = Color.Black, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Own Wave", style = MaterialTheme.typography.titleLarge)
                Text("Version ${app.updates.currentVersion}", color = Wave.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Text("${library.songs.size} songs • ${library.albums.size} albums", color = Wave.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        Group("Updates")
        val updateSubtitle = when (val u = update) {
            UpdateState.Checking -> "Checking GitHub…"
            UpdateState.UpToDate -> "You're on the latest version"
            is UpdateState.Available -> "Version ${u.release.version} is available — tap to update"
            is UpdateState.Downloading -> "Downloading ${(u.progress * 100).toInt()}%"
            is UpdateState.ReadyToInstall -> "Downloaded — tap to install"
            is UpdateState.Failed -> u.message
            UpdateState.Idle -> "Get new versions straight from GitHub"
        }
        SettingRow(Icons.Rounded.SystemUpdate, "Check for updates", updateSubtitle, trailing = {
            if (update is UpdateState.Checking || update is UpdateState.Downloading)
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Wave.Cyan)
        }) {
            when (val u = update) {
                is UpdateState.Available -> scope.launch { app.updates.download(u.release) }
                is UpdateState.ReadyToInstall -> app.updates.install(u.file)
                is UpdateState.Downloading, UpdateState.Checking -> Unit
                else -> scope.launch { app.updates.check() }
            }
        }
        SettingRow(Icons.Rounded.Update, "Check automatically", "Look for a new version when the app opens", trailing = {
            Switch(autoUpdate, { autoUpdate = it; app.updates.autoCheck = it }, colors = switchColors())
        }) { autoUpdate = !autoUpdate; app.updates.autoCheck = autoUpdate }

        Group("Lyrics")
        var lockLyrics by remember { mutableStateOf(app.settings.getBoolean("lyrics_notification", true)) }
        SettingRow(Icons.Rounded.Lyrics, "Lyrics on lock screen", "Show the current lyric line in the music notification and on the lock screen", trailing = {
            Switch(lockLyrics, { lockLyrics = it; app.settings.edit().putBoolean("lyrics_notification", it).apply() }, colors = switchColors())
        }) { lockLyrics = !lockLyrics; app.settings.edit().putBoolean("lyrics_notification", lockLyrics).apply() }

        var karaoke by remember { mutableStateOf(app.settings.getBoolean("karaoke", true)) }
        SettingRow(Icons.Rounded.Mic, "Karaoke lyrics", "Light up the current line word by word in the lyrics view", trailing = {
            Switch(karaoke, { karaoke = it; app.settings.edit().putBoolean("karaoke", it).apply() }, colors = switchColors())
        }) { karaoke = !karaoke; app.settings.edit().putBoolean("karaoke", karaoke).apply() }

        Group("Look")
        Text("Theme colour", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
        ) {
            items(com.ownwave.app.ui.theme.Accent.choices.size) { i ->
                val (name, c) = com.ownwave.app.ui.theme.Accent.choices[i]
                val sel = !com.ownwave.app.ui.theme.Accent.followCover && com.ownwave.app.ui.theme.Accent.color == c
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(c)
                        .then(if (sel) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                        .clickable {
                            com.ownwave.app.ui.theme.Accent.followCover = false
                            com.ownwave.app.ui.theme.Accent.color = c
                            app.settings.edit().putInt("accent", c.toArgb()).putBoolean("accent_follow_cover", false).apply()
                        },
                    contentAlignment = Alignment.Center
                ) { if (sel) Icon(Icons.Rounded.Check, name, tint = Color.Black) }
            }
        }
        var follow by remember { mutableStateOf(com.ownwave.app.ui.theme.Accent.followCover) }
        SettingRow(Icons.Rounded.Palette, "Match cover", "The theme colour follows the cover of the song that's playing", trailing = {
            Switch(follow, { follow = it; com.ownwave.app.ui.theme.Accent.followCover = it; app.settings.edit().putBoolean("accent_follow_cover", it).apply() }, colors = switchColors())
        }) { follow = !follow; com.ownwave.app.ui.theme.Accent.followCover = follow; app.settings.edit().putBoolean("accent_follow_cover", follow).apply() }
        var moving by remember { mutableStateOf(app.settings.getBoolean("moving_background", true)) }
        SettingRow(Icons.Rounded.Animation, "Moving background", "A slowly drifting, blurred cover behind the player and lyrics (Android 12+)", trailing = {
            Switch(moving, { moving = it; app.settings.edit().putBoolean("moving_background", it).apply() }, colors = switchColors())
        }) { moving = !moving; app.settings.edit().putBoolean("moving_background", moving).apply() }

        Group("Sound")
        var shake by remember { mutableStateOf(app.settings.getBoolean("shake_to_skip", false)) }
        SettingRow(Icons.Rounded.Vibration, "Shake to skip", "Shake your phone to jump to the next song", trailing = {
            Switch(shake, { shake = it; app.settings.edit().putBoolean("shake_to_skip", it).apply() }, colors = switchColors())
        }) { shake = !shake; app.settings.edit().putBoolean("shake_to_skip", shake).apply() }
        SettingRow(Icons.Rounded.GraphicEq, "Equalizer", "Bass boost and sound presets") { nav.openEqualizer() }

        Group("You")
        SettingRow(Icons.Rounded.Insights, "Your Stats", "Minutes listened, top songs and artists, streaks") { nav.openStats() }

        Group("Library")
        SettingRow(Icons.Rounded.FolderOff, "What counts as music", "Hide folders like WhatsApp Audio and very short clips") { nav.openHiddenFolders() }
        SettingRow(Icons.Rounded.ContentCopy, "Find duplicates", "Songs you have more than once") { nav.openDuplicates() }
        SettingRow(Icons.Rounded.Link, "Import from Spotify", "Rebuild a playlist from songs on your phone") { nav.openImport() }
        SettingRow(Icons.Rounded.Refresh, "Rescan music", if (scanning) "Scanning…" else "Look for new songs on this device") {
            scope.launch { app.music.scan() }
        }
        SettingRow(Icons.Rounded.Image, "Download missing covers", "Find album art online (iTunes / Deezer) when a song has none", trailing = {
            Switch(onlineArt, { onlineArt = it; setOnlineArt(it) }, colors = switchColors())
        }) { onlineArt = !onlineArt; setOnlineArt(onlineArt) }
        SettingRow(Icons.Rounded.Refresh, "Refresh covers", "Clear the artwork cache and look them up again") {
            app.onlineArtwork.clear()
            ctx.imageLoader.memoryCache?.clear()
            ctx.imageLoader.diskCache?.clear()
            scope.launch { app.music.scan() }
        }

        Group("Backup")
        val songActions = com.ownwave.app.ui.components.LocalSongActions.current
        SettingRow(Icons.Rounded.Backup, "Back up", "Save playlists, likes, stats and settings to a file") { songActions.backup() }
        SettingRow(Icons.Rounded.Restore, "Restore", "Bring everything back from a backup file") { songActions.restore() }
        SettingRow(Icons.Rounded.Lyrics, "Clear saved lyrics", "Look all lyrics up again") {
            app.lyrics.clearAll()
            android.widget.Toast.makeText(ctx, "Lyrics cleared", android.widget.Toast.LENGTH_SHORT).show()
        }

        Group("About")
        SettingRow(Icons.Rounded.Code, "Source code", "github.com/${BuildConfig.GITHUB_REPO}") {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GITHUB_REPO}")))
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun setOnlineArt(enabled: Boolean) {
    val app = OwnWaveApp.instance
    app.onlineArtwork.enabled = enabled
    app.settings.edit().putBoolean("online_art", enabled).apply()
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = Wave.Green, checkedThumbColor = Color.Black, uncheckedTrackColor = Wave.SurfaceHigh
)

@Composable
private fun Group(title: String) {
    Text(
        title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Wave.TextSecondary,
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector, title: String, subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Wave.TextSecondary)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Wave.TextSecondary)
        }
        trailing?.let { Spacer(Modifier.width(12.dp)); it() }
    }
}
