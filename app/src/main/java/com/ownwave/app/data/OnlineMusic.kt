package com.ownwave.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** A genre filter for an online source. */
data class OnlineGenre(val label: String, val key: String)

/**
 * Legal, free online music:
 *  - Audius (https://audius.co): full songs uploaded by independent artists; some allow downloads.
 *  - Deezer charts: today's famous hits as 30-second previews (full songs need a streaming app).
 * Songs seen online are remembered so likes, playlists and the queue keep working.
 */
class OnlineMusic(context: Context, private val client: OkHttpClient, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private val file = File(context.filesDir, "online_songs.json")
    private val known = ConcurrentHashMap<Long, Song>()
    private val order = ArrayDeque<Long>()

    private val _downloads = MutableStateFlow<Map<Long, Float>>(emptyMap())
    /** Song id -> progress 0..1 for downloads in progress. */
    val downloads: StateFlow<Map<Long, Float>> = _downloads.asStateFlow()

    init {
        runCatching {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) fromJson(arr.getJSONObject(i))?.let { remember(it, save = false) }
        }
    }

    fun known(id: Long): Song? = known[id]

    private fun remember(song: Song, save: Boolean = true) {
        known[song.id] = song
        synchronized(order) {
            order.remove(song.id); order.addLast(song.id)
            while (order.size > 1500) known.remove(order.removeFirst())
        }
        if (save) scheduleSave()
    }

    @Volatile private var saveQueued = false
    private fun scheduleSave() {
        if (saveQueued) return
        saveQueued = true
        scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(1500)
            saveQueued = false
            val arr = JSONArray()
            synchronized(order) { order.toList() }.mapNotNull { known[it] }.forEach { arr.put(toJson(it)) }
            runCatching { File(file.parentFile, "online_songs.tmp").apply { writeText(arr.toString()) }.renameTo(file) }
        }
    }

    // ------------------------------- Audius -------------------------------

    suspend fun audiusTrending(genre: String?): List<Song> = io {
        val url = AUDIUS.toHttpUrl().newBuilder().addPathSegments("tracks/trending")
            .addQueryParameter("app_name", APP).addQueryParameter("time", "week")
            .apply { if (!genre.isNullOrBlank()) addQueryParameter("genre", genre) }
            .build()
        audiusList(getJson(url.toString()))
    }

    suspend fun audiusSearch(query: String): List<Song> = io {
        val url = AUDIUS.toHttpUrl().newBuilder().addPathSegments("tracks/search")
            .addQueryParameter("app_name", APP).addQueryParameter("query", query).build()
        audiusList(getJson(url.toString()))
    }

    private fun audiusList(json: JSONObject): List<Song> {
        val data = json.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val t = data.getJSONObject(i)
            val streamable = t.optBoolean("is_streamable", true) &&
                t.optJSONObject("access")?.optBoolean("stream", true) != false &&
                !t.optBoolean("is_delete", false)
            if (!streamable) return@mapNotNull null
            val rid = "audius:" + t.getString("id")
            val art = t.optJSONObject("artwork")
            Song(
                id = idFor(rid),
                title = t.optString("title"),
                artist = t.optJSONObject("user")?.optString("name").orEmpty().ifBlank { "Unknown artist" },
                album = t.optString("genre").ifBlank { "Audius" },
                albumId = -1,
                durationMs = t.optLong("duration") * 1000,
                track = 0, year = 0, dateAdded = 0,
                remoteId = rid,
                artUrl = art?.optString("480x480")?.takeIf { it.isNotBlank() } ?: art?.optString("150x150")?.takeIf { it.isNotBlank() },
                downloadable = t.optBoolean("is_downloadable", false) &&
                    t.optJSONObject("access")?.optBoolean("download", true) != false,
                plays = t.optLong("play_count"),
            ).also { remember(it) }
        }
    }

    // ------------------------------- Deezer -------------------------------

    suspend fun deezerChart(genreId: String?): List<Song> = io {
        deezerList(getJson("$DEEZER/chart/${genreId ?: "0"}/tracks?limit=50"))
    }

    suspend fun deezerSearch(query: String): List<Song> = io {
        val url = "$DEEZER/search".toHttpUrl().newBuilder().addQueryParameter("q", query).addQueryParameter("limit", "40").build()
        deezerList(getJson(url.toString()))
    }

    private fun deezerList(json: JSONObject): List<Song> {
        val data = json.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val t = data.getJSONObject(i)
            val preview = t.optString("preview").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val rid = "deezer:" + t.getLong("id")
            val album = t.optJSONObject("album")
            Song(
                id = idFor(rid),
                title = t.optString("title_short").ifBlank { t.optString("title") },
                artist = t.optJSONObject("artist")?.optString("name").orEmpty(),
                album = album?.optString("title").orEmpty(),
                albumId = -1,
                durationMs = 30_000, // previews are 30 s
                track = 0, year = 0, dateAdded = 0,
                remoteId = rid,
                artUrl = album?.optString("cover_xl")?.takeIf { it.isNotBlank() } ?: album?.optString("cover_big"),
                streamUrl = preview,
                isPreview = true,
                plays = t.optLong("rank"),
            ).also { remember(it) }
        }
    }

    /** Playable URL for an online song (refreshes Deezer preview links, which expire). */
    suspend fun resolveStream(song: Song): Uri? = io {
        val rid = song.remoteId ?: return@io null
        when {
            rid.startsWith("audius:") -> Uri.parse(audiusStream(rid.removePrefix("audius:")))
            rid.startsWith("deezer:") -> {
                val cached = song.streamUrl
                if (cached != null && !expired(cached)) return@io Uri.parse(cached)
                val fresh = runCatching { getJson("$DEEZER/track/${rid.removePrefix("deezer:")}").optString("preview") }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: return@io cached?.let(Uri::parse)
                remember(song.copy(streamUrl = fresh))
                Uri.parse(fresh)
            }
            else -> null
        }
    }

    private fun expired(url: String): Boolean {
        val exp = Regex("exp=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull() ?: return false
        return exp * 1000 < System.currentTimeMillis() + 60_000
    }

    // ------------------------------- Downloads -------------------------------

    /** Saves an Audius song the artist made downloadable into Music/Own Wave. */
    suspend fun download(song: Song): Result<Unit> = io {
        runCatching {
            val rid = song.remoteId ?: error("Not an online song")
            check(rid.startsWith("audius:") && song.downloadable) { "This artist doesn't allow downloads" }
            setProgress(song.id, 0f)
            val url = "$AUDIUS/tracks/${rid.removePrefix("audius:")}/download?app_name=$APP"
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val body = resp.body ?: throw IOException("Empty download")
                val mime = body.contentType()?.let { "${it.type}/${it.subtype}" }?.takeIf { it.startsWith("audio/") } ?: "audio/mpeg"
                val ext = when (mime) { "audio/flac", "audio/x-flac" -> "flac"; "audio/wav", "audio/x-wav" -> "wav"; "audio/ogg" -> "ogg"; "audio/mp4", "audio/aac" -> "m4a"; else -> "mp3" }
                val name = "${song.artist} - ${song.title}".replace(Regex("[\\\\/:*?\"<>|]"), "_").take(120) + ".$ext"
                val total = body.contentLength()
                body.byteStream().use { input ->
                    writeToMusic(name, mime, song) { out ->
                        val buf = ByteArray(64 * 1024)
                        var read = 0L
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); read += n
                            if (total > 0) setProgress(song.id, read.toFloat() / total)
                        }
                    }
                }
            }
        }.also { clearProgress(song.id) }
    }

    private fun writeToMusic(name: String, mime: String, song: Song, write: (java.io.OutputStream) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Own Wave")
                put(MediaStore.Audio.Media.TITLE, song.title)
                put(MediaStore.Audio.Media.ARTIST, song.artist)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("Couldn't create the file")
            try {
                resolver.openOutputStream(uri)!!.use(write)
                resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null); throw e
            }
        } else {
            val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Own Wave").apply { mkdirs() }
            val f = File(dir, name)
            f.outputStream().use(write)
            MediaScannerConnection.scanFile(appContext, arrayOf(f.absolutePath), arrayOf(mime), null)
        }
    }

    private fun setProgress(id: Long, p: Float) { _downloads.value = _downloads.value + (id to p) }
    private fun clearProgress(id: Long) { _downloads.value = _downloads.value - id }

    // ------------------------------- helpers -------------------------------

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun getJson(url: String): JSONObject =
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            JSONObject(r.body?.string().orEmpty())
        }

    /** Screenshot tests: register sample online songs. */
    fun addForPreview(songs: List<Song>) = songs.forEach { remember(it, save = false) }

    private fun toJson(s: Song) = JSONObject()
        .put("id", s.id).put("title", s.title).put("artist", s.artist).put("album", s.album)
        .put("dur", s.durationMs).put("rid", s.remoteId).put("art", s.artUrl).put("stream", s.streamUrl)
        .put("preview", s.isPreview).put("dl", s.downloadable).put("plays", s.plays)

    private fun fromJson(o: JSONObject): Song? = runCatching {
        Song(
            id = o.getLong("id"), title = o.getString("title"), artist = o.getString("artist"),
            album = o.optString("album"), albumId = -1, durationMs = o.optLong("dur"), track = 0, year = 0, dateAdded = 0,
            remoteId = o.getString("rid"), artUrl = o.optString("art").takeIf { it.isNotBlank() && it != "null" },
            streamUrl = o.optString("stream").takeIf { it.isNotBlank() && it != "null" },
            isPreview = o.optBoolean("preview"), downloadable = o.optBoolean("dl"), plays = o.optLong("plays"),
        )
    }.getOrNull()

    companion object {
        const val APP = "OwnWave"
        const val AUDIUS = "https://api.audius.co/v1"
        const val DEEZER = "https://api.deezer.com"

        val audiusGenres = listOf(
            OnlineGenre("All", ""), OnlineGenre("Electronic", "Electronic"), OnlineGenre("Hip-Hop", "Hip-Hop/Rap"),
            OnlineGenre("Pop", "Pop"), OnlineGenre("Lo-Fi", "Lo-Fi"), OnlineGenre("R&B", "R&B/Soul"),
            OnlineGenre("Rock", "Rock"), OnlineGenre("House", "House"), OnlineGenre("Alternative", "Alternative"),
            OnlineGenre("Ambient", "Ambient"), OnlineGenre("Jazz", "Jazz"), OnlineGenre("Latin", "Latin"),
        )
        val deezerGenres = listOf(
            OnlineGenre("All", "0"), OnlineGenre("Pop", "132"), OnlineGenre("Hip-Hop", "116"), OnlineGenre("Dance", "113"),
            OnlineGenre("R&B", "165"), OnlineGenre("Rock", "152"), OnlineGenre("Latin", "197"), OnlineGenre("Electro", "106"),
            OnlineGenre("Alternative", "85"), OnlineGenre("Reggae", "144"), OnlineGenre("Jazz", "129"), OnlineGenre("Classical", "98"),
        )

        fun audiusStream(id: String) = "$AUDIUS/tracks/$id/stream?app_name=$APP"

        /** Stable negative id for an online song, so it never clashes with phone songs. */
        fun idFor(remoteId: String): Long {
            var h = -0x340d631b7bdddcdbL // FNV-1a 64
            for (c in remoteId) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
            return -((h and Long.MAX_VALUE) or 1L)
        }

        /** What gets handed to the player; Deezer links are refreshed by the playback service. */
        fun streamUri(song: Song): Uri? {
            val rid = song.remoteId ?: return null
            return when {
                rid.startsWith("audius:") -> Uri.parse(audiusStream(rid.removePrefix("audius:")))
                else -> song.streamUrl?.let(Uri::parse) ?: Uri.parse("ownwave://$rid")
            }
        }

        fun spotifySearch(song: Song) = "https://open.spotify.com/search/" + Uri.encode("${song.artist} ${song.title}")
        fun youtubeMusicSearch(song: Song) = "https://music.youtube.com/search?q=" + Uri.encode("${song.artist} ${song.title}")
    }
}
