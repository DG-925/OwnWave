package com.ownwave.app.data

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Scans the device's music through MediaStore and keeps it fresh when files change. */
class MusicRepository(private val context: Context, private val scope: CoroutineScope) {

    private val _library = MutableStateFlow(Library())
    val library: StateFlow<Library> = _library.asStateFlow()

    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val cacheFile = java.io.File(context.filesDir, "library_cache.json")
    /** Every audio file found, before the user's filters (hidden folders, minimum length). */
    @Volatile private var raw: List<Song> = emptyList()

    private val _folders = MutableStateFlow<List<Pair<String, Int>>>(emptyList())
    /** All folders with music and how many songs each holds (for Settings → Hidden folders). */
    val folders: StateFlow<List<Pair<String, Int>>> = _folders.asStateFlow()

    var hiddenFolders: Set<String>
        get() = prefs.getStringSet("hidden_folders", setOf("WhatsApp Audio", "WhatsApp Voice Notes"))?.toSet() ?: emptySet()
        set(v) { prefs.edit().putStringSet("hidden_folders", v).apply(); refilter() }

    /** Songs shorter than this (seconds) are left out: ringtones, notification sounds, voice clips. */
    var minDurationSec: Int
        get() = prefs.getInt("min_duration_s", 30)
        set(v) { prefs.edit().putInt("min_duration_s", v).apply(); refilter() }

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var observerRegistered = false
    private var pendingRescan: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // MediaStore fires bursts of changes; debounce them.
            pendingRescan?.cancel()
            pendingRescan = scope.launch {
                delay(1500)
                scan()
            }
        }
    }

    /** Used by screenshot tests to show sample data. */
    fun setForPreview(lib: Library) {
        _library.value = lib
        _folders.value = lib.songs.groupingBy { it.folder }.eachCount().toList().sortedBy { it.first.lowercase() }
    }

    fun start() {
        // Show the last known library instantly, then refresh it in the background.
        if (!_library.value.loaded && raw.isEmpty()) {
            runCatching { readCache() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { cached ->
                raw = cached
                refilter()
            }
        }
        if (!observerRegistered) {
            runCatching {
                context.contentResolver.registerContentObserver(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer
                )
                observerRegistered = true
            }
        }
        scope.launch { scan() }
    }

    suspend fun scan() {
        _scanning.value = true
        try {
            val found = withContext(Dispatchers.IO) { query() }
            raw = found
            refilter()
            withContext(Dispatchers.IO) { runCatching { writeCache(found) } }
        } finally {
            _scanning.value = false
        }
    }

    /** Re-applies hidden folders / minimum length without rescanning the phone. */
    fun refilter() {
        val hidden = hiddenFolders
        val minMs = minDurationSec * 1000L
        val all = raw
        _folders.value = all.groupingBy { it.folder }.eachCount().toList().sortedBy { it.first.lowercase() }
        _library.value = build(all.filter { it.durationMs >= minMs && !isHidden(it.folder, hidden) })
    }

    private fun isHidden(folder: String, hidden: Set<String>) =
        hidden.any { h -> folder.equals(h, true) || folder.startsWith("$h/", true) || folder.endsWith("/$h", true) || folder.contains("/$h/", true) }

    private fun writeCache(songs: List<Song>) {
        val arr = org.json.JSONArray()
        songs.forEach { s ->
            arr.put(org.json.JSONArray().put(s.id).put(s.title).put(s.artist).put(s.album).put(s.albumId)
                .put(s.durationMs).put(s.track).put(s.year).put(s.dateAdded).put(s.folder))
        }
        val tmp = java.io.File(cacheFile.parentFile, cacheFile.name + ".tmp")
        tmp.writeText(arr.toString()); tmp.renameTo(cacheFile)
    }

    private fun readCache(): List<Song> {
        val arr = org.json.JSONArray(cacheFile.readText())
        return (0 until arr.length()).map { i ->
            val a = arr.getJSONArray(i)
            Song(a.getLong(0), a.getString(1), a.getString(2), a.getString(3), a.getLong(4), a.getLong(5),
                a.getInt(6), a.getInt(7), a.getLong(8), a.optString(9))
        }
    }

    private fun query(): List<Song> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
        val songs = ArrayList<Song>(512)
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val iYear = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val iPath = c.getColumnIndexOrThrow(projection.last())
                while (c.moveToNext()) {
                    val rawTitle = c.getString(iTitle)
                    var title = if (isUnknown(rawTitle)) c.getString(iName)?.substringBeforeLast('.') ?: "Unknown" else rawTitle
                    var artist = c.getString(iArtist).let { if (isUnknown(it)) "Unknown artist" else it }
                    // untagged files are often named "Artist - Title": use that instead of "Unknown artist"
                    if (artist == "Unknown artist" && " - " in title) {
                        val a = title.substringBefore(" - ").trim()
                        val t = title.substringAfter(" - ").trim()
                        if (a.isNotEmpty() && t.isNotEmpty() && a.length <= 60) { artist = a; title = t }
                    }
                    val album = c.getString(iAlbum).let { if (isUnknown(it)) "Unknown album" else it }
                    songs += Song(
                        id = c.getLong(iId),
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = c.getLong(iAlbumId),
                        durationMs = c.getLong(iDur),
                        track = c.getInt(iTrack) % 1000,
                        year = c.getInt(iYear),
                        dateAdded = c.getLong(iAdded),
                        folder = folderOf(c.getString(iPath)),
                    )
                }
            }
        }

        return songs
    }

    private fun build(songs: List<Song>): Library {
        val albums = songs.groupBy { it.albumId }.map { (id, list) ->
            val sorted = list.sortedWith(compareBy<Song> { it.track }.thenBy { it.title.lowercase() })
            val artist = sorted.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key ?: "Unknown artist"
            Album(id, sorted.first().album, artist, sorted.maxOf { it.year }, sorted)
        }.sortedBy { it.title.lowercase() }

        val artists = songs.groupBy { it.artist }.map { (name, list) ->
            Artist(
                name = name,
                albums = list.mapTo(HashSet()) { it.albumId }.let { ids -> albums.filter { it.id in ids } },
                songs = list,
            )
        }.sortedBy { it.name.lowercase() }

        return Library(songs, albums, artists, loaded = true)
    }

    /** "Music/Rock/" (Android 10+) or "/storage/emulated/0/Music/Rock/song.mp3" -> "Music/Rock" */
    private fun folderOf(path: String?): String {
        if (path.isNullOrBlank()) return "Unknown folder"
        val p = if (Build.VERSION.SDK_INT >= 29) path else path.substringBeforeLast('/')
            .replace(Regex("^/storage/emulated/\\d+/"), "").replace(Regex("^/storage/[^/]+/"), "")
        return p.trim('/').ifEmpty { "Internal storage" }
    }
}
