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

private val TITLE = stringPreferencesKey("title")
private val ARTIST = stringPreferencesKey("artist")
private val PREV = stringPreferencesKey("prev")
private val LINE = stringPreferencesKey("line")
private val NEXT = stringPreferencesKey("next")
private val NEXT2 = stringPreferencesKey("next2")
private val PLAYING = booleanPreferencesKey("playing")
private val ART = longPreferencesKey("art")

private val GREEN = ColorProvider(Color(0xFF1FDF64))
private val WHITE = ColorProvider(Color.White)
private val GREY = ColorProvider(Color(0xFFB3B3B3))
private val DIM = ColorProvider(Color(0x99B3B3B3))

/** Home-screen widget: live lyrics plus controls, in three resizable layouts. */
class LyricsWidget : GlanceAppWidget() {
    companion object {
        val SMALL = DpSize(110.dp, 50.dp)
        val WIDE = DpSize(250.dp, 100.dp)
        val BIG = DpSize(250.dp, 220.dp)
    }

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, BIG))
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { Content() }
    }

    @Composable
    private fun Content() {
        val p = currentState<Preferences>()
        val size = LocalSize.current
        val ctx = LocalContext.current
        val title = p[TITLE].orEmpty()
        val playing = p[PLAYING] ?: false
        val open = actionStartActivity<MainActivity>()
        Box(
            GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).cornerRadius(22.dp).clickable(open)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (title.isEmpty()) {
                Column {
                    Text("Own Wave", style = TextStyle(color = GREEN, fontWeight = FontWeight.Bold, fontSize = 13.sp))
                    Text("Play a song to see its lyrics here", style = TextStyle(color = GREY, fontSize = 13.sp), maxLines = 2)
                }
                return@Box
            }
            val art = remember(p[ART]) { File(ctx.filesDir, "widget_art.png").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }
            when {
                size.height >= BIG.height -> Big(p, art, playing)
                size.width >= WIDE.width -> Wide(p, art, playing)
                else -> Small(p)
            }
        }
    }

    @Composable
    private fun Small(p: Preferences) {
        Column(GlanceModifier.fillMaxWidth()) {
            Text(p[LINE].orEmpty().ifEmpty { "♪" }, style = TextStyle(color = WHITE, fontWeight = FontWeight.Bold, fontSize = 15.sp), maxLines = 2)
            Text("${p[TITLE].orEmpty()} · ${p[ARTIST].orEmpty()}", style = TextStyle(color = GREY, fontSize = 11.sp), maxLines = 1)
        }
    }

    @Composable
    private fun Wide(p: Preferences, art: Bitmap?, playing: Boolean) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (art != null) {
                Image(ImageProvider(art), null, GlanceModifier.size(64.dp).cornerRadius(8.dp))
                Spacer(GlanceModifier.width(12.dp))
            }
            Column(GlanceModifier.defaultWeight()) {
                Text(p[TITLE].orEmpty(), style = TextStyle(color = GREY, fontSize = 11.sp), maxLines = 1)
                Text(p[LINE].orEmpty().ifEmpty { "♪" }, style = TextStyle(color = WHITE, fontWeight = FontWeight.Bold, fontSize = 16.sp), maxLines = 2)
                Text(p[NEXT].orEmpty(), style = TextStyle(color = DIM, fontSize = 13.sp), maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Control(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play, "toggle", 40, true)
                Spacer(GlanceModifier.height(6.dp))
                Control(R.drawable.ic_w_next, "next", 32, false)
            }
        }
    }

    @Composable
    private fun Big(p: Preferences, art: Bitmap?, playing: Boolean) {
        Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (art != null) {
                    Image(ImageProvider(art), null, GlanceModifier.size(48.dp).cornerRadius(6.dp))
                    Spacer(GlanceModifier.width(10.dp))
                }
                Column(GlanceModifier.defaultWeight()) {
                    Text(p[TITLE].orEmpty(), style = TextStyle(color = WHITE, fontWeight = FontWeight.Bold, fontSize = 14.sp), maxLines = 1)
                    Text(p[ARTIST].orEmpty(), style = TextStyle(color = GREY, fontSize = 12.sp), maxLines = 1)
                }
            }
            Spacer(GlanceModifier.height(10.dp))
            Column(GlanceModifier.defaultWeight().fillMaxWidth()) {
                Text(p[PREV].orEmpty(), style = TextStyle(color = DIM, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Spacer(GlanceModifier.height(6.dp))
                Text(p[LINE].orEmpty().ifEmpty { "♪" }, style = TextStyle(color = WHITE, fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 3)
                Spacer(GlanceModifier.height(6.dp))
                Text(p[NEXT].orEmpty(), style = TextStyle(color = GREY, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                Text(p[NEXT2].orEmpty(), style = TextStyle(color = DIM, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            }
            Row(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                Control(R.drawable.ic_w_prev, "prev", 34, false)
                Spacer(GlanceModifier.width(18.dp))
                Control(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play, "toggle", 46, true)
                Spacer(GlanceModifier.width(18.dp))
                Control(R.drawable.ic_w_next, "next", 34, false)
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
                var prev = ""; var line = ""; var next = ""; var next2 = ""
                when (lyrics) {
                    is Lyrics.Synced -> {
                        val ls = lyrics.lines
                        val i = currentLineIndex(ls, pos)
                        fun at(k: Int) = ls.getOrNull(k)?.text?.ifBlank { "♪" }.orEmpty()
                        prev = at(i - 1); line = if (i < 0) "♪" else at(i); next = at(i + 1); next2 = at(i + 2)
                        ls.getOrNull(i + 1)?.let { n -> if (state.isPlaying) nextWait = (n.timeMs - pos).coerceIn(250, 2_000) }
                    }
                    is Lyrics.Plain -> lyrics.text.lines().filter { it.isNotBlank() }.let { line = it.getOrElse(0) { "" }; next = it.getOrElse(1) { "" } }
                    Lyrics.Instrumental -> line = "Instrumental"
                    else -> line = song.album
                }
                if (artFor != song.id) { artFor = song.id; saveArt(app, song) }
                values = mapOf(
                    "title" to song.title, "artist" to song.artist, "prev" to prev, "line" to line,
                    "next" to next, "next2" to next2, "playing" to state.isPlaying.toString(), "art" to song.id.toString(),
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
                    p[PREV] = v["prev"].orEmpty(); p[LINE] = v["line"].orEmpty()
                    p[NEXT] = v["next"].orEmpty(); p[NEXT2] = v["next2"].orEmpty()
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
        }
    }
}
