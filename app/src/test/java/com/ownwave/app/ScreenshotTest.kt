package com.ownwave.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureRoboImage
import com.ownwave.app.data.Album
import com.ownwave.app.data.ArtKey
import com.ownwave.app.data.Artist
import com.ownwave.app.data.Library
import com.ownwave.app.data.Song
import com.ownwave.app.playback.PlaybackState
import com.ownwave.app.ui.components.LocalArtPreview
import com.ownwave.app.ui.screens.OnlineCache
import com.ownwave.app.ui.screens.OnlineSource
import com.ownwave.app.data.OnlineMusic
import com.ownwave.app.ui.screens.ImportUi
import com.ownwave.app.playback.EqState
import com.ownwave.app.data.RemotePlaylist
import com.ownwave.app.data.RemoteTrack
import androidx.compose.ui.test.performScrollTo
import com.ownwave.app.ui.screens.LocalLyricsPreview
import com.ownwave.app.data.LyricLine
import com.ownwave.app.data.Lyrics
import com.ownwave.app.ui.theme.OwnWaveTheme
import com.ownwave.app.ui.theme.Wave
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.sin

/**
 * Renders every main screen with a sample library into docs/screenshots.
 * Run: ./gradlew recordRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private val out = "../docs/screenshots"

    @Before
    fun setUp() {
        val app = OwnWaveApp.instance
        app.music.setForPreview(sampleLibrary)
        val now = sampleLibrary.albums[0].songs[2]
        app.player.setPreview(
            PlaybackState(
                currentId = now.id, isPlaying = true, durationMs = now.durationMs,
                queue = sampleLibrary.albums[0].songs.map { it.id }, queueIndex = 2, hasNext = true, shuffle = true,
            ),
            positionMs = 83_000
        )
        listOf(sampleLibrary.songs[0], sampleLibrary.songs[5], now, sampleLibrary.songs[17]).forEach {
            if (!app.history.isLiked(it.id)) app.history.toggleLike(it.id)
        }
        if (app.playlists.playlists.value.isEmpty()) {
            app.playlists.create("Late Night Drive", sampleLibrary.songs.filterIndexed { i, _ -> i % 3 == 0 }.map { it.id })
            app.playlists.create("Focus Flow", sampleLibrary.albums.flatMap { it.songs.take(1) }.map { it.id })
            app.playlists.create("Sunday Morning", sampleLibrary.albums[2].songs.map { it.id })
        }
        app.online.addForPreview(sampleCharts + sampleFree)
        OnlineCache.results["${OnlineSource.Charts.name}|0|"] = sampleCharts
        OnlineCache.results["${OnlineSource.Free.name}||"] = sampleFree
        sampleLibrary.albums.reversed().forEach { app.history.recordPlay(it.songs.first().id) }
        repeat(3) { app.history.recordPlay(sampleLibrary.songs[9].id) }
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            OwnWaveTheme {
                CompositionLocalProvider(LocalArtPreview provides ::art, LocalLyricsPreview provides { sampleLyrics }) {
                    Box(Modifier.fillMaxSize().background(Wave.Background)) { content() }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("$out/$name.png")

    @Test fun a_welcome() { show { PermissionScreen {} }; shot("01_welcome") }
    @Test fun b_home() { show { OwnWaveRoot() }; shot("02_home") }
    @Test fun c_nowPlaying() { show { OwnWaveRoot(startNowPlaying = true) }; shot("03_now_playing") }
    @Test fun d_search() { show { OwnWaveRoot(Routes.SEARCH) }; shot("04_search") }
    @Test fun e_searchResults() {
        show { OwnWaveRoot(Routes.SEARCH) }
        compose.onNode(hasSetTextAction()).performTextInput("night")
        compose.mainClock.advanceTimeBy(800)
        shot("05_search_results")
    }
    @Test fun f_library() {
        show { OwnWaveRoot(Routes.LIBRARY) }
        compose.onNodeWithText("Songs").performClick()
        compose.mainClock.advanceTimeBy(800)
        shot("06_library_songs")
    }
    @Test fun g_libraryAlbums() {
        show { OwnWaveRoot(Routes.LIBRARY) }
        compose.onNodeWithText("Albums").performClick()
        compose.mainClock.advanceTimeBy(800)
        shot("07_library_albums")
    }
    @Test fun h_libraryArtists() {
        show { OwnWaveRoot(Routes.LIBRARY) }
        compose.onNodeWithText("Artists").performClick()
        compose.mainClock.advanceTimeBy(800)
        shot("08_library_artists")
    }
    @Test fun i_album() { show { OwnWaveRoot("album/${sampleLibrary.albums[0].id}") }; shot("09_album") }
    @Test fun j_artist() { show { OwnWaveRoot("artist/${sampleLibrary.albums[2].artist}") }; shot("10_artist") }
    @Test fun k_liked() { show { OwnWaveRoot(Routes.LIKED) }; shot("11_liked_songs") }
    @Test fun m_libraryPlaylists() { show { OwnWaveRoot(Routes.LIBRARY) }; shot("13_library_playlists") }
    @Test fun n_playlist() {
        val id = OwnWaveApp.instance.playlists.playlists.value.last().id
        show { OwnWaveRoot("playlist/$id") }; shot("14_playlist")
    }
    @Test fun o_lyrics() { show { OwnWaveRoot(startNowPlaying = true, startLyrics = true) }; shot("15_lyrics") }
    @Test fun p_allSongs() { show { OwnWaveRoot(Routes.ALL) }; shot("16_all_songs") }
    @Test fun q_folders() {
        show { OwnWaveRoot(Routes.LIBRARY) }
        compose.onNodeWithText("Folders").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(800)
        shot("17_library_folders")
    }
    @Test fun r_select() {
        val ids = sampleLibrary.songs.let { listOf(it[1].id, it[2].id, it[4].id) }
        show { OwnWaveRoot(Routes.ALL, initialSelection = ids) }
        shot("18_multi_select")
    }
    @Test fun s_import() {
        val lib = sampleLibrary
        val remote = RemotePlaylist("Late Night Vibes", lib.songs.take(9).map { RemoteTrack(it.title, it.artist, it.durationMs) } + listOf(
            RemoteTrack("Moonlight Avenue", "Harbor Kids", 0), RemoteTrack("Paper Planes Tonight", "Vela", 0),
            RemoteTrack("Glow", "Arlo North", 0),
        ))
        val result = OwnWaveApp.instance.importer.match(remote, lib)
        show { OwnWaveRoot(Routes.IMPORT, initialImport = ImportUi.Done(result, remote.tracks.size)) }
        shot("19_import_spotify")
    }
    @Test fun t_equalizer() {
        OwnWaveApp.instance.effects.setPreview(
            EqState(
                available = true, enabled = true, bandHz = listOf(60, 230, 910, 3600, 14000),
                levels = listOf(600, 300, -200, 200, 500),
                presets = listOf("Normal", "Classical", "Dance", "Flat", "Folk", "Heavy Metal", "Hip Hop", "Jazz", "Pop", "Rock"),
                preset = -1, bassSupported = true, bass = 450,
            )
        )
        show { OwnWaveRoot(Routes.EQUALIZER) }; shot("20_equalizer")
    }
    @Test fun u_onlineCharts() { show { OwnWaveRoot("online?src=charts") }; shot("21_online_charts") }
    @Test fun v_onlineFree() { show { OwnWaveRoot("online?src=free") }; shot("22_online_free") }
    @Test fun w_mix() { show { OwnWaveRoot("mix/0") }; shot("23_daily_mix") }
    @Test fun x_previewPlaying() {
        val s = sampleCharts[0]
        OwnWaveApp.instance.player.setPreview(
            PlaybackState(currentId = s.id, isPlaying = true, durationMs = 30_000, queue = sampleCharts.map { it.id }, queueIndex = 0, hasNext = true),
            positionMs = 12_000
        )
        show { OwnWaveRoot(startNowPlaying = true) }; shot("24_now_playing_preview")
    }
    @Test fun l_settings() { show { OwnWaveRoot(Routes.SETTINGS) }; shot("12_settings") }

    // ---------------- sample data ----------------

    companion object {
        private val albumDefs = listOf(
            Triple("Midnight Static", "Luma Vale", 270f),
            Triple("Neon Tides", "The Paper Kites Club", 190f),
            Triple("Golden Hour Drive", "Sora Lane", 30f),
            Triple("Velvet Signals", "Noir Atlas", 320f),
            Triple("Night Garden", "Ivy & The Echoes", 140f),
            Triple("Low Orbit", "Kairo", 210f),
            Triple("Summer Glass", "Mira Sol", 45f),
            Triple("Concrete Bloom", "Static Youth", 0f),
        )
        private val titles = listOf(
            "Afterglow", "Slow Motion", "Paper Moon", "Neon Rain", "Satellites", "Ocean Eyes Tonight",
            "Run Wild", "Drift", "Lights Out", "Echo Chamber", "Hold On", "Weightless", "Wildfire",
            "Fading Polaroids", "Night Drive", "City of Glass", "Lost Signal", "Daydream", "Gravity",
            "Midnight Call", "Blue Hour", "Kaleidoscope", "Silver Lining", "Undertow", "Firefly",
            "Northern Lights", "Velvet", "Static Hearts", "Horizon", "Golden", "Overdrive", "Tidal",
        )
        private val hues = HashMap<Long, Float>()

        val sampleLibrary: Library by lazy {
            var id = 1L
            val songs = ArrayList<Song>()
            albumDefs.forEachIndexed { ai, (album, artist, hue) ->
                val albumId = 100L + ai
                hues[albumId] = hue
                val count = 4 + (ai % 3)
                repeat(count) { t ->
                    songs += Song(
                        id = id, title = titles[(id.toInt() * 7) % titles.size], artist = artist, album = album,
                        albumId = albumId, durationMs = 150_000L + (id * 37_123L) % 120_000L, track = t + 1,
                        year = 2019 + ai % 6, dateAdded = 1_700_000_000L + id * 1000,
                        folder = if (ai % 3 == 0) "Download" else "Music/$artist",
                    )
                    id++
                }
            }
            val albums = songs.groupBy { it.albumId }.map { (aid, l) -> Album(aid, l[0].album, l[0].artist, l[0].year, l) }
            val artists = songs.groupBy { it.artist }.map { (n, l) ->
                Artist(n, albums.filter { it.artist == n }, l)
            }.sortedBy { it.name }
            Library(songs.sortedBy { it.title }, albums.sortedBy { it.title }, artists, loaded = true)
        }

        val sampleLyrics: Lyrics = Lyrics.Synced(
            listOf(
                "City lights are bleeding through the rain", "I keep your number but I never call",
                "Neon signs that spell out your name", "Painted shadows dancing on the wall",
                "And we were running, running out of time", "Under the static of a midnight sky",
                "Hold on, hold on", "Neon rain is falling down tonight", "Wash away the reasons why we fight",
                "Hold on, hold on", "", "Every color fading into one",
            ).mapIndexed { i, s -> LyricLine(60_000L + i * 4_500L, s) }
        )

        private fun online(prefix: String, i: Int, title: String, artist: String, preview: Boolean) = Song(
            id = OnlineMusic.idFor("$prefix:$i"), title = title, artist = artist, album = if (preview) "Single" else "Electronic",
            albumId = -1, durationMs = if (preview) 30_000 else 150_000L + i * 13_000, track = 0, year = 0, dateAdded = 0,
            remoteId = "$prefix:$i", artUrl = "preview:$i:$prefix", isPreview = preview, downloadable = !preview && i % 2 == 0,
        )
        val sampleCharts = listOf(
            "Golden Skies" to "Ava Monroe", "Back to You" to "The Night Arcade", "Fever Dream" to "Kai Rivers",
            "Paper Hearts" to "Lena Vox", "Supernova" to "Milo & June", "Electric Love" to "DNVR", "Heatwave" to "Sola",
            "Stay Up" to "Rae Collins", "Pulse" to "Northbound", "Sugar Rush" to "Juno Park",
        ).mapIndexed { i, (t, a) -> online("deezer", i, t, a, true) }
        val sampleFree = listOf(
            "Midnight Circuit" to "pixelwave", "Sunset Tape" to "lofi.kid", "Glass City" to "ORBIT", "Low Tide" to "maren",
            "Afterhours" to "Neon Youth", "Driftwood" to "elm & ash", "Static Bloom" to "Kova", "Moonrise" to "SOLACE",
        ).mapIndexed { i, (t, a) -> online("audius", i, t, a, false) }

        private val cache = HashMap<Long, ImageBitmap>()

        /** Procedural abstract cover art so the screenshots look like a real library. */
        private val urlCache = HashMap<String, ImageBitmap>()

        fun art(key: ArtKey): ImageBitmap? {
            key.url?.let { url ->
                val (_, n, src) = url.split(':')
                val i = n.toInt()
                return urlCache.getOrPut(url) {
                    drawCover((i * 47f + if (src == "audius") 180f else 0f) % 360f, (i + if (src == "audius") 1 else 0) % 4).asImageBitmap()
                }
            }
            val hue = hues[key.albumId] ?: return null
            return cache.getOrPut(key.albumId) { drawCover(hue, (key.albumId % 4).toInt()).asImageBitmap() }
        }

        private fun hsv(h: Float, s: Float, v: Float) = AColor.HSVToColor(floatArrayOf((h + 360) % 360, s, v))

        private fun drawCover(hue: Float, style: Int): Bitmap {
            val n = 400
            val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = LinearGradient(0f, 0f, n.toFloat(), n.toFloat(), hsv(hue, 0.75f, 0.55f), hsv(hue + 50, 0.85f, 0.18f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, n.toFloat(), n.toFloat(), p)
            p.shader = null
            when (style) {
                0 -> { // sun
                    p.shader = RadialGradient(n * 0.5f, n * 0.55f, n * 0.32f, hsv(hue + 30, 0.6f, 1f), hsv(hue - 20, 0.9f, 0.85f), Shader.TileMode.CLAMP)
                    c.drawCircle(n * 0.5f, n * 0.55f, n * 0.3f, p); p.shader = null
                    p.color = hsv(hue + 50, 0.85f, 0.18f)
                    for (i in 0 until 6) c.drawRect(0f, n * 0.6f + i * 22f, n.toFloat(), n * 0.6f + i * 22f + 6f + i * 2f, p)
                }
                1 -> { // waves
                    p.style = Paint.Style.STROKE; p.strokeWidth = 7f
                    for (k in 0 until 9) {
                        p.color = hsv(hue + k * 12, 0.6f, 0.95f); p.alpha = 90 + k * 18
                        val path = android.graphics.Path()
                        for (x in 0..n step 8) {
                            val y = n * 0.25f + k * 30f + sin(x / 40f + k * 0.7f).toFloat() * 26f
                            if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
                        }
                        c.drawPath(path, p)
                    }
                    p.style = Paint.Style.FILL
                }
                2 -> { // circles
                    for (k in 0 until 5) {
                        p.color = hsv(hue + k * 25, 0.7f, 0.9f); p.alpha = 150
                        c.drawCircle(n * (0.25f + 0.13f * k), n * (0.7f - 0.1f * k), n * (0.28f - 0.03f * k), p)
                    }
                }
                else -> { // grid of bars
                    for (k in 0 until 12) {
                        p.color = hsv(hue + k * 8, 0.65f, 0.95f)
                        val h = n * (0.15f + abs(sin(k * 0.9)).toFloat() * 0.55f)
                        c.drawRoundRect(30f + k * 29f, n - 40f - h, 50f + k * 29f, n - 40f, 10f, 10f, p)
                    }
                }
            }
            return bmp
        }
    }
}
