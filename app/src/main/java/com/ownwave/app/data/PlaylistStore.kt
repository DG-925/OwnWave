package com.ownwave.app.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val songIds: List<Long>,
    val createdAt: Long,
)

/** User playlists, saved as a small JSON file. */
class PlaylistStore(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "playlists.json")
    private val _playlists = MutableStateFlow(read())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    fun get(id: Long): Playlist? = _playlists.value.firstOrNull { it.id == id }

    fun create(name: String, songIds: List<Long> = emptyList()): Playlist {
        val id = maxOf(System.currentTimeMillis(), (_playlists.value.maxOfOrNull { it.id } ?: 0) + 1)
        val p = Playlist(id, name.trim().ifEmpty { "My playlist" }, songIds.distinct(), System.currentTimeMillis())
        update { listOf(p) + it }
        return p
    }

    fun rename(id: Long, name: String) = update { list ->
        list.map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }) else it }
    }

    fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    /** Adds songs that aren't in the playlist yet. Returns how many were added. */
    fun add(id: Long, songIds: List<Long>): Int {
        var added = 0
        update { list ->
            list.map { p ->
                if (p.id != id) p else {
                    val new = songIds.filterNot { it in p.songIds }.distinct()
                    added = new.size
                    p.copy(songIds = p.songIds + new)
                }
            }
        }
        return added
    }

    fun remove(id: Long, songId: Long) = update { list ->
        list.map { if (it.id == id) it.copy(songIds = it.songIds - songId) else it }
    }

    /** Puts a song back at a position (used by Undo). */
    fun insert(id: Long, index: Int, songId: Long) = update { list ->
        list.map { p ->
            if (p.id != id || songId in p.songIds) p
            else p.copy(songIds = p.songIds.toMutableList().apply { add(index.coerceIn(0, size), songId) })
        }
    }

    fun move(id: Long, from: Int, to: Int) = update { list ->
        list.map { p ->
            if (p.id != id || from !in p.songIds.indices || to !in p.songIds.indices) p
            else p.copy(songIds = p.songIds.toMutableList().apply { add(to, removeAt(from)) })
        }
    }

    private fun update(block: (List<Playlist>) -> List<Playlist>) {
        val next = block(_playlists.value)
        _playlists.value = next
        scope.launch(Dispatchers.IO) { write(next) }
    }

    private fun read(): List<Playlist> = runCatching {
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ids = o.getJSONArray("songs")
            Playlist(
                id = o.getLong("id"),
                name = o.getString("name"),
                songIds = (0 until ids.length()).map { ids.getLong(it) },
                createdAt = o.optLong("created"),
            )
        }
    }.getOrDefault(emptyList())

    @Synchronized
    private fun write(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("created", p.createdAt).put("songs", JSONArray(p.songIds)))
        }
        val tmp = File(file.parentFile, "playlists.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }
}
