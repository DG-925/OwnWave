package com.ownwave.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The user's own order for All Songs. Songs it doesn't know yet (new ones) go at the end. */
class SongOrder(context: Context) {
    private val prefs = context.getSharedPreferences("song_order", Context.MODE_PRIVATE)
    private val _order = MutableStateFlow(read())
    val order: StateFlow<List<Long>> = _order.asStateFlow()

    val isCustom: Boolean get() = _order.value.isNotEmpty()

    fun apply(songs: List<Song>, order: List<Long> = _order.value): List<Song> {
        if (order.isEmpty()) return songs
        val rank = HashMap<Long, Int>(order.size * 2).apply { order.forEachIndexed { i, id -> put(id, i) } }
        val known = songs.filter { it.id in rank }.sortedBy { rank[it.id] }
        return known + songs.filter { it.id !in rank }
    }

    /** Moves one song in the list as currently shown and remembers the whole order. */
    fun move(shown: List<Song>, from: Int, to: Int) {
        if (from !in shown.indices || to !in shown.indices) return
        val ids = shown.map { it.id }.toMutableList()
        ids.add(to, ids.removeAt(from))
        _order.value = ids
        prefs.edit().putString("ids", ids.joinToString(",")).apply()
    }

    fun reset() {
        _order.value = emptyList()
        prefs.edit().remove("ids").apply()
    }

    private fun read(): List<Long> =
        prefs.getString("ids", null)?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList()
}
