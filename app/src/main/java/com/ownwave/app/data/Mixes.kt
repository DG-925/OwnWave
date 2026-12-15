package com.ownwave.app.data

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import kotlin.random.Random

@Immutable
data class Mix(val index: Int, val title: String, val subtitle: String, val songs: List<Song>)

/** Auto-made playlists that change daily, built from what you listen to most. */
object Mixes {
    fun today(): Long = LocalDate.now().toEpochDay()

    fun daily(library: Library, counts: Map<Long, Int>, day: Long = today()): List<Mix> {
        if (library.songs.size < 8) return emptyList()
        val artists = library.artists.filterNot { it.name.startsWith("Unknown") }
            .sortedByDescending { a -> a.songs.sumOf { counts[it.id] ?: 0 } * 1000 + a.songs.size }
            .take(4)
        return artists.mapIndexed { i, a ->
            val rnd = Random(day * 31 + i)
            val core = a.songs.shuffled(rnd).take(12)
            val extra = library.songs.filter { it.artist != a.name }.shuffled(rnd).take(18)
            val others = extra.map { it.artist }.distinct().take(2)
            Mix(
                index = i,
                title = "Daily Mix ${i + 1}",
                subtitle = (listOf(a.name) + others).joinToString(", ") + " and more",
                songs = (core + extra).shuffled(rnd),
            )
        }
    }

    /** Songs you haven't played recently (or ever), refreshed daily. */
    fun rediscover(library: Library, counts: Map<Long, Int>, recent: List<Long>, day: Long = today()): List<Song> {
        val recentSet = recent.take(40).toSet()
        return library.songs.filter { it.id !in recentSet && (counts[it.id] ?: 0) <= 1 }
            .shuffled(Random(day * 7 + 3)).take(15)
    }
}
