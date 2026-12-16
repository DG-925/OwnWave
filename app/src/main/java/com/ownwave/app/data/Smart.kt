package com.ownwave.app.data

import kotlin.random.Random

/** Automatic playlists built from the library and listening history. */
enum class SmartList(val title: String, val subtitle: String) {
    MostPlayed("Most played", "Your favourites by play count"),
    RecentlyPlayed("Recently played", "What you listened to lately"),
    RecentlyAdded("Recently added", "The newest songs on your phone"),
    NeverPlayed("Never played", "Songs you haven't tried yet"),
    Forgotten("Forgotten favourites", "Liked songs you haven't played in a while"),
}

object Smart {
    fun songs(
        list: SmartList, library: Library, counts: Map<Long, Int>, recent: List<Long>, liked: List<Long>,
    ): List<Song> = when (list) {
        SmartList.MostPlayed -> counts.entries.filter { it.value > 0 }.sortedByDescending { it.value }
            .mapNotNull { library.songsById[it.key] }.take(50)
        SmartList.RecentlyPlayed -> recent.mapNotNull { library.songsById[it] }.take(50)
        SmartList.RecentlyAdded -> library.songs.sortedByDescending { it.dateAdded }.take(50)
        SmartList.NeverPlayed -> library.songs.filter { (counts[it.id] ?: 0) == 0 }.shuffled(Random(Mixes.today())).take(50)
        SmartList.Forgotten -> {
            val lately = recent.take(60).toSet()
            liked.filter { it !in lately }.mapNotNull { library.songsById[it] }
        }
    }

    /**
     * "Song radio": starts with the song, then mixes songs by the same artist, from the same
     * album and folder, with a sprinkle of the rest of the library, about 50 in all.
     */
    fun radio(seed: Song, library: Library): List<Song> {
        val rnd = Random(seed.id xor System.currentTimeMillis())
        val sameArtist = library.songs.filter { it.artist == seed.artist && it.id != seed.id }.shuffled(rnd)
        val sameAlbum = library.songs.filter { it.albumId == seed.albumId && it.id != seed.id && it.artist != seed.artist }
        val sameFolder = library.songs.filter { it.folder == seed.folder && it.id != seed.id }.shuffled(rnd).take(15)
        val others = library.songs.shuffled(rnd).take(25)
        val pool = (sameArtist.take(15) + sameAlbum + sameFolder + others).distinctBy { it.id }.filter { it.id != seed.id }
        // interleave: related songs more often near the start
        return listOf(seed) + pool.take(49).shuffled(rnd).sortedBy { s ->
            when {
                s.artist == seed.artist -> rnd.nextInt(0, 30)
                s.albumId == seed.albumId || s.folder == seed.folder -> rnd.nextInt(5, 40)
                else -> rnd.nextInt(10, 60)
            }
        }
    }

    /** Groups of songs that look like the same track (same title and artist, about the same length). */
    fun duplicates(library: Library): List<List<Song>> {
        fun key(s: Song) = PlaylistImporter.normTitle(s.title) + "|" + PlaylistImporter.norm(s.artist)
        return library.songs.groupBy(::key).values
            .flatMap { group ->
                // split groups whose lengths differ a lot (different versions)
                group.sortedBy { it.durationMs }.fold(mutableListOf<MutableList<Song>>()) { acc, s ->
                    val last = acc.lastOrNull()
                    if (last != null && kotlin.math.abs(last.last().durationMs - s.durationMs) <= 3000) last += s else acc += mutableListOf(s)
                    acc
                }
            }
            .filter { it.size > 1 }
            .sortedBy { it.first().title.lowercase() }
    }
}
