package com.ownwave.app.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.Immutable

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val track: Int,
    val year: Int,
    val dateAdded: Long,
    val folder: String = "",
    /** Online songs: "audius:<id>" or "deezer:<id>". Null for songs on the phone. */
    val remoteId: String? = null,
    val artUrl: String? = null,
    /** Direct audio URL when known (Deezer previews; refreshed when it expires). */
    val streamUrl: String? = null,
    /** True for 30-second previews (Deezer charts). */
    val isPreview: Boolean = false,
    val downloadable: Boolean = false,
    val plays: Long = 0,
) {
    val isOnline: Boolean get() = remoteId != null
    val uri: Uri get() = OnlineMusic.streamUri(this) ?: ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    val art: ArtKey get() = ArtKey(albumId, artist, album, title, artUrl)
}

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val songs: List<Song>,
) {
    val art: ArtKey get() = ArtKey(id, artist, title, songs.firstOrNull()?.title.orEmpty())
    val durationMs: Long get() = songs.sumOf { it.durationMs }
}

@Immutable
data class Artist(
    val name: String,
    val albums: List<Album>,
    val songs: List<Song>,
) {
    val art: ArtKey get() = albums.firstOrNull()?.art ?: ArtKey(-1, name, "", "")
}

/** Identifies the cover art for a song/album. Resolved by [ArtworkFetcher]. */
@Immutable
data class ArtKey(
    val albumId: Long,
    val artist: String,
    val album: String,
    val title: String,
    /** Direct image URL (online songs). */
    val url: String? = null,
)

@Immutable
data class Library(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val loaded: Boolean = false,
) {
    val songsById: Map<Long, Song> by lazy { songs.associateBy { it.id } }
    val albumsById: Map<Long, Album> by lazy { albums.associateBy { it.id } }
    val folders: Map<String, List<Song>> by lazy { songs.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
}

fun isUnknown(s: String?): Boolean =
    s.isNullOrBlank() || s == MediaStore.UNKNOWN_STRING || s.equals("unknown", true)

fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
