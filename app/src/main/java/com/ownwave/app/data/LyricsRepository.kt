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
data class LyricLine(val timeMs: Long, val text: String)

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

        fun parseLrc(lrc: String): List<LyricLine> = lrc.lineSequence().flatMap { line ->
            val stamps = tag.findAll(line).toList()
            if (stamps.isEmpty()) return@flatMap emptySequence()
            val text = line.substring(stamps.last().range.last + 1).trim()
            stamps.asSequence().map { m ->
                val (mm, ss, frac) = m.destructured
                val ms = when (frac.length) { 0 -> 0; 1 -> frac.toInt() * 100; 2 -> frac.toInt() * 10; else -> frac.take(3).toInt() }
                LyricLine(mm.toLong() * 60_000 + ss.toLong() * 1000 + ms, text)
            }
        }.sortedBy { it.timeMs }.toList()
    }
}
