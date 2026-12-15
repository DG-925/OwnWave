package com.ownwave.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** Pictures the user picked as album or playlist covers, kept inside the app. */
class CoverStore(private val context: Context) {
    private val dir = File(context.filesDir, "covers").apply { mkdirs() }
    private val _version = MutableStateFlow(0)
    /** Bumps whenever a cover changes, so screens reload their artwork. */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun albumFile(albumId: Long): File? = File(dir, "album_$albumId.jpg").takeIf { it.exists() }
    fun playlistFile(playlistId: Long): File? = File(dir, "playlist_$playlistId.jpg").takeIf { it.exists() }

    /** Art for a playlist's custom cover, or null if it has none. */
    fun playlistArt(playlistId: Long): ArtKey? = playlistFile(playlistId)?.let {
        ArtKey(-1, "", "playlist", it.lastModified().toString(), Uri.fromFile(it).toString())
    }

    suspend fun setAlbum(albumId: Long, picked: Uri) = save(picked, File(dir, "album_$albumId.jpg"))
    suspend fun setPlaylist(playlistId: Long, picked: Uri) = save(picked, File(dir, "playlist_$playlistId.jpg"))
    fun resetAlbum(albumId: Long) { File(dir, "album_$albumId.jpg").delete(); _version.value++ }
    fun resetPlaylist(playlistId: Long) { File(dir, "playlist_$playlistId.jpg").delete(); _version.value++ }

    private suspend fun save(picked: Uri, target: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(picked)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1024 && bounds.outHeight / (sample * 2) >= 1024) sample *= 2
            val bmp = resolver.openInputStream(picked)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            // centre-crop to a square, like a real cover
            val side = minOf(bmp.width, bmp.height)
            val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            tmp.renameTo(target)
            true
        }.getOrDefault(false).also { _version.value++ }
    }
}
