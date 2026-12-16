package com.ownwave.app.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    /** Exact word timings, when the lyrics have them ("enhanced" LRC). Empty otherwise. */
    val words: List<LyricWord> = emptyList(),
)

@Immutable
data class LyricWord(val startMs: Long, val text: String)

/** A word of a line with when it starts and stops being sung. */
@Immutable
data class TimedWord(val text: String, val startMs: Long, val endMs: Long)

@Immutable
sealed interface Lyrics {
    data class Synced(val lines: List<LyricLine>) : Lyrics
    data class Plain(val text: String) : Lyrics
    data object Instrumental : Lyrics
    data object NotFound : Lyrics
}

/** Lyrics from LRCLIB (free, no key; https://lrclib.net), cached on disk per song. */
class LyricsRepository(context: Context, private val client: OkHttpClient) {
    private val dir = File(context.filesDir, "lyrics").apply { mkdirs() }
    private val memory = ConcurrentHashMap<Long, Lyrics>()

    private val prefs = context.getSharedPreferences("lyrics", Context.MODE_PRIVATE)
    private val _offsets = kotlinx.coroutines.flow.MutableStateFlow(
        prefs.all.filterKeys { it.startsWith("off_") }.mapNotNull { (k, v) -> k.removePrefix("off_").toLongOrNull()?.let { it to (v as? Long ?: 0L) } }.toMap()
    )
    /** Per-song timing fix in ms (positive = lyrics come earlier). */
    val offsets: kotlinx.coroutines.flow.StateFlow<Map<Long, Long>> = _offsets

    fun offset(songId: Long) = _offsets.value[songId] ?: 0L
    fun setOffset(songId: Long, ms: Long) {
        _offsets.value = _offsets.value + (songId to ms)
        prefs.edit().putLong("off_$songId", ms).apply()
    }

    /** Drops the saved lyrics so they're looked up again. */
    fun forget(songId: Long) {
        memory.remove(songId)
        File(dir, "$songId.json").delete()
    }

    fun clearAll() { memory.clear(); dir.listFiles()?.forEach { it.delete() } }

    suspend fun get(song: Song): Lyrics? = withContext(Dispatchers.IO) {
        memory[song.id]?.let { return@withContext it }
        val cache = File(dir, "${song.id}.json")
        if (cache.exists()) {
            runCatching { decode(JSONObject(cache.readText())) }.getOrNull()?.let {
                memory[song.id] = it; return@withContext it
            }
        }
        val json = runCatching { fetch(song) }.getOrElse { return@withContext null } // offline: retry later
        val lyrics = json?.let(::decode) ?: Lyrics.NotFound
        memory[song.id] = lyrics
        runCatching { cache.writeText((json ?: JSONObject()).toString()) }
        lyrics
    }

    private fun fetch(song: Song): JSONObject? {
        val artist = song.artist.takeUnless { it.startsWith("Unknown") }
        // 1) exact match by signature
        if (artist != null) {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", song.title)
                .addQueryParameter("artist_name", artist)
                .addQueryParameter("album_name", song.album)
                .addQueryParameter("duration", (song.durationMs / 1000).toString())
                .build()
            request(url.toString())?.let { return JSONObject(it) }
        }
        // 2) fuzzy search, pick the result closest in length
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", song.title)
            .apply { if (artist != null) addQueryParameter("artist_name", artist) }
            .build()
        val body = request(url.toString()) ?: return null
        val arr = JSONArray(body)
        val target = song.durationMs / 1000.0
        return (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { kotlin.math.abs(it.optDouble("duration", target) - target) < 8 }
            .sortedByDescending { !it.optString("syncedLyrics").isNullOrBlank() && it.optString("syncedLyrics") != "null" }
            .firstOrNull()
    }

    private fun request(url: String): String? =
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            when {
                r.code == 404 -> null
                !r.isSuccessful -> throw java.io.IOException("HTTP ${r.code}")
                else -> r.body?.string()
            }
        }

    private fun decode(o: JSONObject): Lyrics {
        if (o.optBoolean("instrumental")) return Lyrics.Instrumental
        val synced = o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        if (synced != null) {
            val lines = parseLrc(synced)
            if (lines.isNotEmpty()) return Lyrics.Synced(lines)
        }
        val plain = o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        return if (plain != null) Lyrics.Plain(plain) else Lyrics.NotFound
    }

    companion object {
        private val tag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

        private val wordTag = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>""")

        private fun ms(mm: String, ss: String, frac: String): Long {
            val f = when (frac.length) { 0 -> 0; 1 -> frac.toInt() * 100; 2 -> frac.toInt() * 10; else -> frac.take(3).toInt() }
            return mm.toLong() * 60_000 + ss.toLong() * 1000 + f
        }

        fun parseLrc(lrc: String): List<LyricLine> = lrc.lineSequence().flatMap { line ->
            val stamps = tag.findAll(line).toList()
            if (stamps.isEmpty()) return@flatMap emptySequence()
            val raw = line.substring(stamps.last().range.last + 1)
            // "enhanced" LRC: <mm:ss.xx> before each word
            val tags = wordTag.findAll(raw).toList()
            val words = tags.mapIndexedNotNull { k, m ->
                val (mm, ss, frac) = m.destructured
                val end = tags.getOrNull(k + 1)?.range?.first ?: raw.length
                val w = raw.substring(m.range.last + 1, end).trim()
                if (w.isEmpty()) null else LyricWord(ms(mm, ss, frac), w)
            }
            val text = (if (tags.isEmpty()) raw else raw.replace(wordTag, "")).trim().replace(Regex("\\s+"), " ")
            stamps.asSequence().map { m ->
                val (mm, ss, frac) = m.destructured
                LyricLine(ms(mm, ss, frac), text, if (stamps.size == 1) words else emptyList())
            }
        }.sortedBy { it.timeMs }.toList()

        /**
         * When each word of line [i] is sung. Uses the exact timings when the lyrics have them;
         * otherwise spreads the line's time over its words by length (a natural-looking estimate).
         */
        fun timedWords(lines: List<LyricLine>, i: Int): List<TimedWord> {
            val line = lines.getOrNull(i) ?: return emptyList()
            val nextStart = lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 5_000)
            if (line.words.isNotEmpty()) {
                return line.words.mapIndexed { k, w ->
                    TimedWord(w.text, w.startMs, line.words.getOrNull(k + 1)?.startMs ?: nextStart)
                }
            }
            val tokens = line.text.split(' ').filter { it.isNotBlank() }
            if (tokens.isEmpty()) return emptyList()
            val chars = tokens.sumOf { it.length + 1 }
            // singing usually ends before a long pause: cap the time a line takes
            val span = minOf(nextStart - line.timeMs, chars * 85L + 500).coerceAtLeast(300)
            var t = line.timeMs.toDouble()
            return tokens.map { w ->
                val d = span * (w.length + 1).toDouble() / chars
                TimedWord(w, t.toLong(), (t + d).toLong()).also { t += d }
            }
        }
    }
}
