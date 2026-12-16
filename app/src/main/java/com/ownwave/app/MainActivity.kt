package com.ownwave.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ownwave.app.ui.components.LocalNavigator
import com.ownwave.app.ui.components.MiniPlayer
import com.ownwave.app.ui.components.Navigator
import com.ownwave.app.ui.screens.AlbumScreen
import com.ownwave.app.ui.screens.ArtistScreen
import com.ownwave.app.ui.screens.HomeScreen
import com.ownwave.app.ui.screens.LibraryScreen
import com.ownwave.app.ui.screens.LikedScreen
import com.ownwave.app.ui.screens.NowPlayingScreen
import com.ownwave.app.ui.screens.PlaylistScreen
import com.ownwave.app.ui.screens.MixScreen
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import com.ownwave.app.ui.theme.glass
import com.ownwave.app.ui.screens.AllSongsScreen
import com.ownwave.app.ui.screens.FolderScreen
import com.ownwave.app.ui.screens.ImportScreen
import com.ownwave.app.ui.screens.ImportUi
import com.ownwave.app.ui.screens.EqualizerScreen
import com.ownwave.app.ui.components.LocalSelection
import com.ownwave.app.ui.components.LocalSnackbar
import com.ownwave.app.ui.components.LocalSongActions
import com.ownwave.app.ui.components.SongActions
import com.ownwave.app.data.Song
import com.ownwave.app.data.SongDeleter
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
import com.ownwave.app.ui.components.SelectionBar
import com.ownwave.app.ui.components.SongSelection
import androidx.activity.compose.BackHandler
import com.ownwave.app.ui.components.AddToPlaylistSheet
import com.ownwave.app.ui.screens.SearchScreen
import com.ownwave.app.ui.screens.SettingsScreen
import com.ownwave.app.ui.theme.OwnWaveTheme
import com.ownwave.app.ui.theme.Wave
import com.ownwave.app.update.UpdateState
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val audioPermission =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = application as OwnWaveApp

        shortcut.value = intent?.action
        setContent {
            OwnWaveTheme {
                var granted by remember { mutableStateOf(hasPermission()) }
                val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    granted = hasPermission()
                }
                LaunchedEffect(granted) {
                    if (granted) {
                        app.music.start()
                        app.player.connect()
                    }
                }
                LaunchedEffect(Unit) { app.updates.checkIfDue() }

                Box(Modifier.fillMaxSize().background(Wave.Background)) {
                    if (granted) OwnWaveRoot(shortcut = shortcut.value, onShortcutHandled = { shortcut.value = null })
                    else PermissionScreen {
                        val perms = buildList {
                            add(audioPermission)
                            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        launcher.launch(perms.toTypedArray())
                    }
                    UpdateDialog()
                }
            }
        }
    }

    /** App-icon shortcut that opened us (Shuffle all, Liked, Search, Stats). */
    private val shortcut = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        shortcut.value = intent.action
    }

    private fun hasPermission() =
        ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED
}

internal object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val LIKED = "liked"
    const val ALBUM = "album/{id}"
    const val ARTIST = "artist/{name}"
    const val PLAYLIST = "playlist/{id}"
    const val ALL = "all"
    const val FOLDER = "folder/{path}"
    const val IMPORT = "import"
    const val EQUALIZER = "equalizer"
    const val MIX = "mix/{i}"
    const val SMART = "smart/{name}"
    const val STATS = "stats"
    const val DUPLICATES = "duplicates"
    const val HIDDEN = "hidden"
}

@Composable
internal fun OwnWaveRoot(
    startRoute: String = Routes.HOME,
    startNowPlaying: Boolean = false,
    startLyrics: Boolean = false,
    initialImport: ImportUi = ImportUi.Idle,
    initialSelection: List<Long> = emptyList(),
    shortcut: String? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val app = OwnWaveApp.instance
    val nav = rememberNavController()
    var nowPlayingOpen by rememberSaveable { mutableStateOf(startNowPlaying) }
    val state by app.player.state.collectAsState()
    val library by app.music.library.collectAsState()
    val current = state.currentId?.let { library.songsById[it] ?: app.song(it) }
    var addToPlaylist by remember { mutableStateOf<List<Long>?>(null) }
    // keeps the mini player's content while it slides away
    var lastSong by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(current) { if (current != null) lastSong = current }
    val selection = remember { SongSelection().apply { ids.addAll(initialSelection) } }
    // Leaving a screen ends multi-select.
    val backStack by nav.currentBackStackEntryAsState()
    val lastScreen = remember { arrayOfNulls<String>(1) }
    LaunchedEffect(backStack?.id) {
        val id = backStack?.id ?: return@LaunchedEffect
        if (lastScreen[0] != null && lastScreen[0] != id) selection.clear()
        lastScreen[0] = id
    }
    BackHandler(enabled = selection.active && !nowPlayingOpen) { selection.clear() }

    // Restore last session's queue once the library is ready.
    LaunchedEffect(library.loaded) {
        if (library.loaded) app.player.restore { library.songsById[it] ?: app.song(it) }
    }

    val navigator = remember(nav) {
        object : Navigator {
            override fun openAlbum(id: Long) { nowPlayingOpen = false; nav.navigate("album/$id") { launchSingleTop = true } }
            override fun openArtist(name: String) { nowPlayingOpen = false; nav.navigate("artist/${android.net.Uri.encode(name)}") { launchSingleTop = true } }
            override fun openNowPlaying() { nowPlayingOpen = true }
            override fun openSettings() { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } }
            override fun openLiked() { nowPlayingOpen = false; nav.navigate(Routes.LIKED) { launchSingleTop = true } }
            override fun openPlaylist(id: Long) { nowPlayingOpen = false; nav.navigate("playlist/$id") { launchSingleTop = true } }
            override fun openAllSongs() { nowPlayingOpen = false; nav.navigate(Routes.ALL) { launchSingleTop = true } }
            override fun openFolder(path: String) { nav.navigate("folder/${android.net.Uri.encode(path)}") { launchSingleTop = true } }
            override fun openImport() { nowPlayingOpen = false; nav.navigate(Routes.IMPORT) { launchSingleTop = true } }
            override fun openSearch() = tab(Routes.SEARCH)
            override fun openSmart(name: String) { nowPlayingOpen = false; nav.navigate("smart/$name") { launchSingleTop = true } }
            override fun openStats() { nowPlayingOpen = false; nav.navigate(Routes.STATS) { launchSingleTop = true } }
            override fun openDuplicates() { nav.navigate(Routes.DUPLICATES) { launchSingleTop = true } }
            override fun openHiddenFolders() { nav.navigate(Routes.HIDDEN) { launchSingleTop = true } }
            override fun openLibrary() = tab(Routes.LIBRARY)
            fun tab(r: String) {
                nowPlayingOpen = false
                nav.navigate(r) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            override fun openMix(index: Int) { nav.navigate("mix/$index") { launchSingleTop = true } }
            override fun openEqualizer() { nowPlayingOpen = false; nav.navigate(Routes.EQUALIZER) { launchSingleTop = true } }
            override fun addToPlaylist(songIds: List<Long>) { if (songIds.isNotEmpty()) addToPlaylist = songIds }
            override fun back() { nav.popBackStack() }
        }
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(shortcut, library.loaded) {
        if (shortcut == null || !library.loaded) return@LaunchedEffect
        when (shortcut) {
            "com.ownwave.app.SHUFFLE" -> { app.player.play(library.songs, shuffle = true); nowPlayingOpen = true }
            "com.ownwave.app.LIKED" -> navigator.openLiked()
            "com.ownwave.app.SEARCH" -> navigator.openSearch()
            "com.ownwave.app.STATS" -> navigator.openStats()
        }
        onShortcutHandled()
    }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current

    // ---- deleting files: our confirmation (Android 8–10), then the system's where needed
    var askDelete by remember { mutableStateOf<List<Song>?>(null) }
    var pendingDelete by remember { mutableStateOf<List<Song>>(emptyList()) }
    fun deleted(songs: List<Song>) {
        app.forgetSongs(songs.map { it.id }.toSet())
        scope.launch { snackbar.showSnackbar(if (songs.size == 1) "Deleted \"${songs[0].title}\"" else "Deleted ${songs.size} songs") }
    }
    fun failed(msg: String) { scope.launch { snackbar.showSnackbar(msg) } }
    val systemConfirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val songs = pendingDelete
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            when (val step = app.deleter.finish(songs)) {
                is SongDeleter.Step.Failed -> failed(step.message)
                else -> deleted(songs)
            }
        }
    }
    fun runDelete(songs: List<Song>) {
        pendingDelete = songs
        when (val step = app.deleter.start(songs)) {
            is SongDeleter.Step.Confirm -> systemConfirm.launch(IntentSenderRequest.Builder(step.sender).build())
            SongDeleter.Step.Done -> deleted(songs)
            is SongDeleter.Step.Failed -> failed(step.message)
        }
    }
    val writePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) runDelete(pendingDelete) else failed("Storage permission is needed to delete songs")
    }

    // ---- picking a cover picture
    var coverTarget by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = coverTarget
        if (uri != null && target != null) scope.launch {
            val ok = if (target.first == "album") app.covers.setAlbum(target.second, uri) else app.covers.setPlaylist(target.second, uri)
            snackbar.showSnackbar(if (ok) "Cover updated" else "Couldn't use that picture")
        }
    }

    // ---- backup / restore / playlist export (the system file picker chooses where)
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val r = com.ownwave.app.data.Backup.export(ctx, uri)
            snackbar.showSnackbar(if (r.isSuccess) "Backup saved" else "Backup failed: ${r.exceptionOrNull()?.message}")
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val r = com.ownwave.app.data.Backup.restore(ctx, uri)
            if (r.isSuccess) {
                snackbar.showSnackbar("Restored! Restarting…")
                // restart so every screen reloads the restored data
                val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)!!
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                ctx.startActivity(i)
                Runtime.getRuntime().exit(0)
            } else snackbar.showSnackbar("Couldn't restore: ${r.exceptionOrNull()?.message}")
        }
    }
    var exportId by remember { mutableStateOf<Long?>(null) }
    val m3uLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        val p = exportId?.let { app.playlists.get(it) }
        if (uri != null && p != null) scope.launch {
            val ok = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val text = buildString {
                        appendLine("#EXTM3U")
                        p.songIds.mapNotNull { app.song(it) }.forEach { s ->
                            val path = ctx.contentResolver.query(s.uri, arrayOf(android.provider.MediaStore.Audio.Media.DATA), null, null, null)
                                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                            appendLine("#EXTINF:${s.durationMs / 1000},${s.artist} - ${s.title}")
                            appendLine(path ?: "${s.artist} - ${s.title}")
                        }
                    }
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }
            }.isSuccess
            snackbar.showSnackbar(if (ok) "Playlist exported" else "Couldn't export")
        }
    }

    // ---- "Match cover": the accent colour follows the playing song
    LaunchedEffect(current?.albumId, com.ownwave.app.ui.theme.Accent.followCover) {
        if (!com.ownwave.app.ui.theme.Accent.followCover) {
            com.ownwave.app.ui.theme.Accent.color = Color(app.settings.getInt("accent", 0xFF1FDF64.toInt()))
            return@LaunchedEffect
        }
        val song = current ?: return@LaunchedEffect
        val result = coil.Coil.imageLoader(ctx).execute(coil.request.ImageRequest.Builder(ctx).data(song.art).size(96).allowHardware(false).build())
        val bmp = ((result as? coil.request.SuccessResult)?.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return@LaunchedEffect
        val p = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { androidx.palette.graphics.Palette.from(bmp).generate() }
        val sw = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.dominantSwatch ?: return@LaunchedEffect
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(sw.rgb, it) }
        hsv[1] = hsv[1].coerceAtLeast(0.45f); hsv[2] = hsv[2].coerceAtLeast(0.85f) // bright enough to read on black
        com.ownwave.app.ui.theme.Accent.color = Color(android.graphics.Color.HSVToColor(hsv))
    }

    val songActions = remember {
        object : SongActions {
            override fun backup() = backupLauncher.launch("OwnWave-backup-${java.time.LocalDate.now()}.json")
            override fun restore() = restoreLauncher.launch(arrayOf("application/json", "*/*"))
            override fun exportPlaylist(playlistId: Long) {
                exportId = playlistId
                m3uLauncher.launch((app.playlists.get(playlistId)?.name ?: "playlist").replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".m3u")
            }
            override fun delete(songs: List<Song>) {
                if (songs.isEmpty()) return
                // Android 11+ shows its own confirmation, so only ask ourselves on older versions
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) runDelete(songs) else askDelete = songs
            }
            override fun pickAlbumCover(albumId: Long) {
                coverTarget = "album" to albumId
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            override fun pickPlaylistCover(playlistId: Long) {
                coverTarget = "playlist" to playlistId
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }

    askDelete?.let { songs ->
        AlertDialog(
            onDismissRequest = { askDelete = null },
            containerColor = Wave.SurfaceHigh,
            title = { Text(if (songs.size == 1) "Delete \"${songs[0].title}\"?" else "Delete ${songs.size} songs?") },
            text = { Text("The files will be removed from your phone. This can't be undone.", color = Wave.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        askDelete = null
                        pendingDelete = songs
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                        ) writePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        else runDelete(songs)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Wave.Danger, contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text("Cancel", color = Color.White) } }
        )
    }

    CompositionLocalProvider(
        LocalNavigator provides navigator, LocalSelection provides selection,
        LocalSnackbar provides snackbar, LocalSongActions provides songActions,
    ) {
        Box(Modifier.fillMaxSize()) {
            // Space for the mini player + nav bar so lists can scroll under them.
            val bottomSpace = if (current != null) 150.dp else 90.dp
            val padding = PaddingValues(bottom = bottomSpace)
            NavHost(
                nav, startDestination = startRoute,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 12 } },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { it / 12 } },
            ) {
                composable(Routes.HOME) { HomeScreen(padding) }
                composable(Routes.SEARCH) { SearchScreen(padding) }
                composable(Routes.LIBRARY) { LibraryScreen(padding) }
                composable(Routes.SETTINGS) { SettingsScreen(padding) }
                composable(Routes.LIKED) { LikedScreen(padding) }
                composable(Routes.ALBUM, listOf(navArgument("id") { type = NavType.LongType })) {
                    AlbumScreen(it.arguments?.getLong("id") ?: -1, padding)
                }
                composable(Routes.ALL) { AllSongsScreen(padding) }
                composable(Routes.STATS) { com.ownwave.app.ui.screens.StatsScreen(padding) }
                composable(Routes.DUPLICATES) { com.ownwave.app.ui.screens.DuplicatesScreen(padding) }
                composable(Routes.HIDDEN) { com.ownwave.app.ui.screens.HiddenFoldersScreen(padding) }
                composable(Routes.SMART, listOf(navArgument("name") { type = NavType.StringType })) {
                    com.ownwave.app.ui.screens.SmartScreen(it.arguments?.getString("name").orEmpty(), padding)
                }
                composable(Routes.MIX, listOf(navArgument("i") { type = NavType.IntType })) {
                    MixScreen(it.arguments?.getInt("i") ?: 0, padding)
                }
                composable(Routes.IMPORT) { ImportScreen(padding, initialImport) }
                composable(Routes.EQUALIZER) { EqualizerScreen(padding) }
                composable(Routes.FOLDER, listOf(navArgument("path") { type = NavType.StringType })) {
                    FolderScreen(it.arguments?.getString("path").orEmpty(), padding)
                }
                composable(Routes.PLAYLIST, listOf(navArgument("id") { type = NavType.LongType })) {
                    PlaylistScreen(it.arguments?.getLong("id") ?: -1, padding)
                }
                composable(Routes.ARTIST, listOf(navArgument("name") { type = NavType.StringType })) {
                    ArtistScreen(it.arguments?.getString("name").orEmpty(), padding)
                }
            }

            // Bottom: mini player card above a full-width tab bar that fades to black.
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Black.copy(alpha = 0.85f), 1f to Color.Black))
                    .padding(top = 24.dp)
            ) {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        data, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp), containerColor = Color.White, contentColor = Color.Black,
                        actionColor = Color.Black,
                    )
                }
                if (selection.active) SelectionBar(selection)
                AnimatedVisibility(
                    visible = current != null && !selection.active,
                    enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
                ) { lastSong?.let { MiniPlayer(it) } }
                BottomBar(nav)
            }

            AnimatedVisibility(
                visible = nowPlayingOpen && current != null,
                enter = slideInVertically(tween(320)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(280)) { it } + fadeOut(tween(250)),
            ) {
                current?.let { NowPlayingScreen(it, onClose = { nowPlayingOpen = false }, startWithLyrics = startLyrics) }
            }

            addToPlaylist?.let { ids -> AddToPlaylistSheet(ids) { addToPlaylist = null } }
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Triple(Routes.HOME, "Home", Icons.Rounded.Home),
        Triple(Routes.SEARCH, "Search", Icons.Rounded.Search),
        Triple(Routes.LIBRARY, "Your Library", Icons.Rounded.LibraryMusic),
    )
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tabs.forEach { (r, label, icon) ->
            val selected = route == r
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .clickable {
                        nav.navigate(r) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val scale by androidx.compose.animation.core.animateFloatAsState(if (selected) 1.12f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f), label = "tab")
                Icon(icon, null, tint = if (selected) Wave.Green else Wave.TextSecondary, modifier = Modifier.size(26.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                Spacer(Modifier.height(3.dp))
                Text(
                    label, style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Wave.Green else Wave.TextSecondary
                )
            }
        }
    }
}

@Composable
internal fun PermissionScreen(onRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A2A2A), Wave.Background)))
            .navigationBarsPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(Icons.Rounded.GraphicEq, null, tint = Wave.Cyan, modifier = Modifier.size(96.dp))
        Spacer(Modifier.height(24.dp))
        Text("Own Wave", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "Your music, beautifully. Allow access to the songs on this device to get started.",
            style = MaterialTheme.typography.bodyLarge, color = Wave.TextSecondary, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(36.dp))
        Button(
            onClick = onRequest,
            colors = ButtonDefaults.buttonColors(containerColor = Wave.Green, contentColor = Color.Black),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Allow access to music", style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun UpdateDialog() {
    val app = OwnWaveApp.instance
    val scope = rememberCoroutineScope()
    val state by app.updates.state.collectAsState()
    when (val s = state) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = { app.updates.dismiss() },
            containerColor = Wave.Surface,
            title = { Text("Update available") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Own Wave ${s.release.version} is ready (you have ${app.updates.currentVersion}).", color = Wave.TextSecondary)
                    if (s.release.notes.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(s.release.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { scope.launch { app.updates.download(s.release) } }, colors = ButtonDefaults.buttonColors(containerColor = Wave.Green, contentColor = Color.Black)) {
                    Text("Update")
                }
            },
            dismissButton = { TextButton(onClick = { app.updates.skip(s.release) }) { Text("Skip this version") } }
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            containerColor = Wave.Surface,
            title = { Text("Downloading ${s.release.version}") },
            text = {
                Column {
                    LinearProgressIndicator(progress = { s.progress }, color = Wave.Cyan, trackColor = Wave.SurfaceHigh, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("${(s.progress * 100).toInt()}%", color = Wave.TextSecondary)
                }
            },
            confirmButton = {}
        )
        is UpdateState.ReadyToInstall -> AlertDialog(
            onDismissRequest = { app.updates.dismiss() },
            containerColor = Wave.Surface,
            title = { Text("Ready to install") },
            text = {
                Text(
                    if (app.updates.canInstall()) "Tap Install to update Own Wave."
                    else "Allow Own Wave to install updates in the next screen, then come back and tap Install.",
                    color = Wave.TextSecondary
                )
            },
            confirmButton = {
                Button(onClick = { app.updates.install(s.file) }, colors = ButtonDefaults.buttonColors(containerColor = Wave.Green, contentColor = Color.Black)) { Text("Install") }
            },
            dismissButton = { TextButton(onClick = { app.updates.dismiss() }) { Text("Later") } }
        )
        else -> Unit
    }
}

