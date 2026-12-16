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
    fun setForPreview(lib: Library) { _library.value = lib }

    fun start() {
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
            val lib = withContext(Dispatchers.IO) { query() }
            _library.value = lib
        } finally {
            _scanning.value = false
        }
    }

    private fun query(): Library {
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
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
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
