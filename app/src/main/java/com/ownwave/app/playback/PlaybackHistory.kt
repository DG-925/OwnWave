package com.ownwave.app.playback

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SavedQueue(val ids: List<Long>, val index: Int, val positionMs: Long)

/** Small persistent store for liked songs, recently played and the last queue. */
class PlaybackHistory(context: Context) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)

    private val _recent = MutableStateFlow(readIds("recent"))
    val recent: StateFlow<List<Long>> = _recent.asStateFlow()

    private val _liked = MutableStateFlow(readIds("liked"))
    val liked: StateFlow<List<Long>> = _liked.asStateFlow()

    private val _playCounts = MutableStateFlow(readCounts())
    val playCounts: StateFlow<Map<Long, Int>> = _playCounts.asStateFlow()

    fun recordPlay(id: Long) {
        val list = (listOf(id) + _recent.value.filter { it != id }).take(60)
        _recent.value = list
        val counts = _playCounts.value.toMutableMap().apply { this[id] = (this[id] ?: 0) + 1 }
        _playCounts.value = counts
        prefs.edit()
            .putString("recent", list.joinToString(","))
            .putString("counts", counts.entries.joinToString(",") { "${it.key}:${it.value}" })
            .apply()
    }

    fun isLiked(id: Long) = id in _liked.value

    fun toggleLike(id: Long) {
        val list = if (id in _liked.value) _liked.value - id else listOf(id) + _liked.value
        _liked.value = list
        prefs.edit().putString("liked", list.joinToString(",")).apply()
    }

    /** Reorders Liked Songs (newest first by default). */
    fun moveLiked(from: Int, to: Int) {
        val list = _liked.value.toMutableList()
        if (from !in list.indices || to !in list.indices) return
        list.add(to, list.removeAt(from))
        _liked.value = list
        prefs.edit().putString("liked", list.joinToString(",")).apply()
    }

    fun insertLiked(index: Int, id: Long) {
        if (id in _liked.value) return
        val list = _liked.value.toMutableList().apply { add(index.coerceIn(0, size), id) }
        _liked.value = list
        prefs.edit().putString("liked", list.joinToString(",")).apply()
    }

    fun forget(ids: Set<Long>) {
        _liked.value = _liked.value.filterNot { it in ids }
        _recent.value = _recent.value.filterNot { it in ids }
        _playCounts.value = _playCounts.value.filterKeys { it !in ids }
        prefs.edit()
            .putString("liked", _liked.value.joinToString(","))
            .putString("recent", _recent.value.joinToString(","))
            .putString("counts", _playCounts.value.entries.joinToString(",") { "${it.key}:${it.value}" })
            .apply()
    }

    // ---------- listening time (Your Stats) ----------
    private val _listened = MutableStateFlow(readLongMap("listened"))   // song id -> ms listened
    val listened: StateFlow<Map<Long, Long>> = _listened.asStateFlow()
    private val _daily = MutableStateFlow(readLongMap("daily"))         // epoch day -> ms listened
    val daily: StateFlow<Map<Long, Long>> = _daily.asStateFlow()

    fun addListening(id: Long, ms: Long) {
        if (ms < 1000 || ms > 6 * 3600_000L) return
        _listened.value = _listened.value.toMutableMap().apply { this[id] = (this[id] ?: 0) + ms }
        val day = java.time.LocalDate.now().toEpochDay()
        _daily.value = _daily.value.toMutableMap().apply { this[day] = (this[day] ?: 0) + ms }
        prefs.edit().putString("listened", writeLongMap(_listened.value)).putString("daily", writeLongMap(_daily.value)).apply()
    }

    private fun readLongMap(key: String): Map<Long, Long> =
        prefs.getString(key, null)?.split(',')?.mapNotNull {
            val (k, v) = it.split(':').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            (k.toLongOrNull() ?: return@mapNotNull null) to (v.toLongOrNull() ?: 0)
        }?.toMap() ?: emptyMap()

    private fun writeLongMap(m: Map<Long, Long>) = m.entries.joinToString(",") { "${it.key}:${it.value}" }

    // ---------- search history ----------
    private val _searches = MutableStateFlow(prefs.getString("searches", null)?.split('\u001F')?.filter { it.isNotBlank() } ?: emptyList())
    val searches: StateFlow<List<String>> = _searches.asStateFlow()

    fun rememberSearch(q: String) {
        val t = q.trim(); if (t.length < 2) return
        _searches.value = (listOf(t) + _searches.value.filterNot { it.equals(t, true) }).take(10)
        prefs.edit().putString("searches", _searches.value.joinToString("\u001F")).apply()
    }

    fun clearSearches() { _searches.value = emptyList(); prefs.edit().remove("searches").apply() }

    fun saveQueue(ids: List<Long>, index: Int, positionMs: Long) {
        prefs.edit()
            .putString("queue", ids.joinToString(","))
            .putInt("queue_index", index)
            .putLong("queue_pos", positionMs)
            .apply()
    }

    fun savedQueue() = SavedQueue(readIds("queue"), prefs.getInt("queue_index", 0), prefs.getLong("queue_pos", 0))
    fun savedPosition() = prefs.getLong("queue_pos", 0)

    private fun readIds(key: String): List<Long> =
        prefs.getString(key, null)?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList()

    private fun readCounts(): Map<Long, Int> =
        prefs.getString("counts", null)?.split(',')?.mapNotNull {
            val (k, v) = it.split(':').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            (k.toLongOrNull() ?: return@mapNotNull null) to (v.toIntOrNull() ?: 0)
        }?.toMap() ?: emptyMap()
}
