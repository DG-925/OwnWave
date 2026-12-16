package com.ownwave.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.layout.ContentScale
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.ownwave.app.MainActivity
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.R
import com.ownwave.app.data.Lyrics
import com.ownwave.app.ui.screens.currentLineIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal val TITLE = stringPreferencesKey("title")
internal val ARTIST = stringPreferencesKey("artist")
internal val BEFORE = stringPreferencesKey("before")
internal val LINE = stringPreferencesKey("line")
internal val AFTER = stringPreferencesKey("after")
internal const val SEP = "\u001F"
internal val PLAYING = booleanPreferencesKey("playing")
internal val ART = longPreferencesKey("art")

private val GREEN = ColorProvider(Color(0xFF1FDF64))
private val WHITE = ColorProvider(Color.White)
private val GREY = ColorProvider(Color(0xFFB3B3B3))
private val FADED = ColorProvider(Color(0x59FFFFFF))
private val SOFT = ColorProvider(Color(0xA6FFFFFF))

/** Home-screen widget: big, bold live lyrics on the cover's colour, like the in-app lyrics view. */
class LyricsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { Content() }
    }

    @Composable
    internal fun Content() {
        val p = currentState<Preferences>()
        val size = LocalSize.current
        val ctx = LocalContext.current
        val title = p[TITLE].orEmpty()
        val playing = p[PLAYING] ?: false
        val version = p[ART]
        val art = remember(version) { File(ctx.filesDir, "widget_art.png").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }
        val bg = remember(version) { File(ctx.filesDir, "widget_bg.png").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }

        Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(ImageProvider(R.drawable.widget_bg)).clickable(actionStartActivity<MainActivity>())) {
            if (bg != null) Image(ImageProvider(bg), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (title.isEmpty()) {
                    Text("Own Wave", style = TextStyle(color = GREEN, fontWeight = FontWeight.Bold, fontSize = 14.sp))
                    Text("Play a song to see its lyrics here", style = TextStyle(color = GREY, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                    return@Column
                }
                val tiny = size.height < 100.dp
                if (!tiny) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (art != null) {
                            Image(ImageProvider(art), null, GlanceModifier.size(36.dp).cornerRadius(6.dp))
                            Spacer(GlanceModifier.width(10.dp))
                        }
                        Column(GlanceModifier.defaultWeight()) {
                            Text(title, style = TextStyle(color = WHITE, fontWeight = FontWeight.Bold, fontSize = 13.sp), maxLines = 1)
                            Text(p[ARTIST].orEmpty(), style = TextStyle(color = GREY, fontSize = 11.sp), maxLines = 1)
                        }
                        Control(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play, "toggle", 30, true)
                        Spacer(GlanceModifier.width(10.dp))
                        Control(R.drawable.ic_w_next, "next", 26, false)
                    }
                    Spacer(GlanceModifier.height(10.dp))
                }
                // How many lines fit: the current line may wrap to two, the others take one each.
                val usable = size.height.value - 24 - (if (tiny) 0 else 46)
                val big = if (size.width < 200.dp) 17 else 21
                val small = big - 2
                val others = ((usable - big * 2.6f) / (small * 1.3f)).toInt().coerceIn(0, 9)
                val beforeCount = when { others >= 6 -> 2; others >= 3 -> 1; else -> 0 }
                val before = p[BEFORE].orEmpty().split(SEP).filter { it.isNotEmpty() }.takeLast(beforeCount)
                val after = p[AFTER].orEmpty().split(SEP).filter { it.isNotEmpty() }.take(others - before.size)
                Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    before.forEach { Text(it, style = TextStyle(color = FADED, fontWeight = FontWeight.Bold, fontSize = small.sp), maxLines = 1) }
                    Text(
                        p[LINE].orEmpty().ifEmpty { "♪" },
                        style = TextStyle(color = WHITE, fontWeight = FontWeight.Bold, fontSize = big.sp),
                        maxLines = 2, modifier = GlanceModifier.padding(vertical = 3.dp)
                    )
                    after.forEach { Text(it, style = TextStyle(color = SOFT, fontWeight = FontWeight.Bold, fontSize = small.sp), maxLines = 1) }
                }
            }
        }
    }

    @Composable
    private fun Control(icon: Int, cmd: String, sizeDp: Int, accent: Boolean) {
        Image(
            ImageProvider(icon), cmd,
            GlanceModifier.size(sizeDp.dp).clickable(actionRunCallback<ControlAction>(actionParametersOf(CMD to cmd))),
            colorFilter = ColorFilter.tint(if (accent) GREEN else WHITE)
        )
    }
}

private val CMD = ActionParameters.Key<String>("cmd")

/** Play/pause, next and previous from the widget, without opening the app. */
class ControlAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withContext(Dispatchers.Main) {
            val app = OwnWaveApp.instance
            val p = app.player
            p.connect()
            if (app.music.library.value.songs.isEmpty()) app.music.scan()
            p.restore { app.song(it) } // brings back the last queue if nothing is loaded
            when (parameters[CMD]) {
                "toggle" -> p.togglePlay()
                "next" -> p.next()
                "prev" -> p.previous()
            }
        }
        WidgetSync.kick()
    }
}

class LyricsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LyricsWidget()
}

@Composable
private fun <T> remember(key: Any?, calc: () -> T): T = androidx.compose.runtime.remember(key) { calc() }

/**
 * Keeps widgets in step with playback: pushes an update only when the song, the play state
 * or the current lyric line changes, so it costs almost nothing.
 */
private fun blend(a: Int, b: Int, t: Float): Int {
    fun ch(s: Int) = (((a shr s) and 0xFF) * (1 - t) + ((b shr s) and 0xFF) * t).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

object WidgetSync {
    private var last: String? = null
    private var wake = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private var artFor: Long? = null

    fun kick() { wake.trySend(Unit) }

    fun start(scope: CoroutineScope, app: OwnWaveApp) = scope.launch {
        val manager = GlanceAppWidgetManager(app)
        while (true) {
            val hasWidgets = runCatching { manager.getGlanceIds(LyricsWidget::class.java).isNotEmpty() }.getOrDefault(false)
            if (!hasWidgets) { waitOr(15_000); continue }
            val state = app.player.state.value
            val song = state.currentId?.let { app.song(it) }
            var nextWait = if (state.isPlaying) 1_000L else 5_000L
            val values: Map<String, String>
            if (song == null) {
                values = mapOf("title" to "")
            } else {
                val lyrics = runCatching { app.lyrics.get(song) }.getOrNull()
                val pos = app.player.positionMs
                var before = emptyList<String>(); var line = ""; var after = emptyList<String>()
                when (lyrics) {
                    is Lyrics.Synced -> {
                        val ls = lyrics.lines.map { it.text.ifBlank { "♪" } }
                        val i = currentLineIndex(lyrics.lines, pos + app.lyrics.offset(song.id))
                        before = ls.subList(0, i.coerceAtLeast(0)).takeLast(3)
                        line = if (i < 0) "♪" else ls[i]
                        after = ls.drop(i + 1).take(9)
                        lyrics.lines.getOrNull(i + 1)?.let { n -> if (state.isPlaying) nextWait = (n.timeMs - pos).coerceIn(250, 2_000) }
                    }
                    is Lyrics.Plain -> lyrics.text.lines().filter { it.isNotBlank() }.let { line = it.getOrElse(0) { "" }; after = it.drop(1).take(9) }
                    Lyrics.Instrumental -> line = "Instrumental"
                    else -> line = if (lyrics == null) "Loading lyrics…" else "No lyrics for this song"
                }
                if (artFor != song.id) { artFor = song.id; saveArt(app, song) }
                values = mapOf(
                    "title" to song.title, "artist" to song.artist, "before" to before.joinToString(SEP), "line" to line,
                    "after" to after.joinToString(SEP), "playing" to state.isPlaying.toString(), "art" to song.id.toString(),
                )
            }
            val signature = values.toString()
            if (signature != last) {
                last = signature
                push(app, manager, values)
            }
            waitOr(nextWait)
        }
    }

    private suspend fun waitOr(ms: Long) {
        kotlinx.coroutines.withTimeoutOrNull(ms) { wake.receive() }
    }

    private suspend fun push(app: OwnWaveApp, manager: GlanceAppWidgetManager, v: Map<String, String>) {
        runCatching {
            manager.getGlanceIds(LyricsWidget::class.java).forEach { id ->
                updateAppWidgetState(app, id) { p ->
                    p[TITLE] = v["title"].orEmpty(); p[ARTIST] = v["artist"].orEmpty()
                    p[BEFORE] = v["before"].orEmpty(); p[LINE] = v["line"].orEmpty()
                    p[AFTER] = v["after"].orEmpty()
                    p[PLAYING] = v["playing"] == "true"
                    p[ART] = v["art"]?.toLongOrNull() ?: 0L
                }
            }
            LyricsWidget().updateAll(app)
        }
    }

    private suspend fun saveArt(app: OwnWaveApp, song: com.ownwave.app.data.Song) {
        val file = File(app.filesDir, "widget_art.png")
        val result = app.imageLoader.execute(ImageRequest.Builder(app).data(song.art).size(192).allowHardware(false).build())
        val bmp = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        withContext(Dispatchers.IO) {
            if (bmp == null) file.delete() else file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // background: the cover's colour fading into near-black, like the in-app lyrics view
            val base = bmp?.let { androidx.palette.graphics.Palette.from(it).generate() }
                ?.let { it.darkVibrantSwatch ?: it.vibrantSwatch ?: it.dominantSwatch }?.rgb ?: 0xFF2A2A2A.toInt()
            val top = blend(base, 0xFF000000.toInt(), 0.45f)
            val gradient = Bitmap.createBitmap(8, 256, Bitmap.Config.ARGB_8888)
            for (y in 0 until 256) {
                val c = blend(top, 0xFF121212.toInt(), y / 255f)
                for (x in 0 until 8) gradient.setPixel(x, y, c)
            }
            File(app.filesDir, "widget_bg.png").outputStream().use { gradient.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
