package com.ownwave.app.data

import android.content.ContentUris
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import coil.size.pxOrElse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.source
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads cover art for an [ArtKey]:
 *  1. the art embedded in the files (via MediaStore), which is instant and offline;
 *  2. otherwise the free iTunes Search API, then the free Deezer API, as a fallback.
 * Online lookups are remembered on disk so each album is only looked up once.
 */
class ArtworkFetcher(
    private val key: ArtKey,
    private val options: Options,
    private val imageLoader: ImageLoader,
    private val online: OnlineArtwork,
    private val covers: CoverStore,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        key.url?.let { url ->
            val (fetcher, _) = imageLoader.components.newFetcher(url, options, imageLoader) ?: return null
            return fetcher.fetch()
        }
        // a cover the user picked wins over everything else
        covers.albumFile(key.albumId)?.let { file ->
            val (fetcher, _) = imageLoader.components.newFetcher(file, options, imageLoader) ?: return null
            return fetcher.fetch()
        }
        loadEmbedded()?.let { return it }
        val url = online.lookup(key) ?: return null
        val (fetcher, _) = imageLoader.components.newFetcher(url, options, imageLoader) ?: return null
        return fetcher.fetch()
    }

    private fun loadEmbedded(): FetchResult? {
        if (key.albumId < 0) return null
        val ctx = options.context
        val albumUri = ContentUris.withAppendedId(ALBUM_ART_URI, key.albumId)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val w = options.size.width.pxOrElse { 512 }.coerceIn(64, 1024)
                val h = options.size.height.pxOrElse { 512 }.coerceIn(64, 1024)
                val albumsUri = ContentUris.withAppendedId(
                    android.provider.MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, key.albumId
                )
                val bmp = ctx.contentResolver.loadThumbnail(albumsUri, Size(w, h), null)
                DrawableResult(BitmapDrawable(ctx.resources, bmp), isSampled = true, dataSource = DataSource.DISK)
            } else {
                val stream = ctx.contentResolver.openInputStream(albumUri) ?: return null
                SourceResult(ImageSource(stream.source().buffer(), ctx), null, DataSource.DISK)
            }
        }.getOrNull()
    }

    class Factory(private val online: OnlineArtwork, private val covers: CoverStore) : Fetcher.Factory<ArtKey> {
        override fun create(data: ArtKey, options: Options, imageLoader: ImageLoader): Fetcher =
            ArtworkFetcher(data, options, imageLoader, online, covers)
    }

    class KeyerImpl(private val covers: CoverStore) : Keyer<ArtKey> {
        override fun key(data: ArtKey, options: Options): String =
            data.url?.let { "art:$it:${data.title}" }
                ?: covers.albumFile(data.albumId)?.let { "art:${data.albumId}:custom:${it.lastModified()}" }
                ?: if (data.albumId >= 0) "art:${data.albumId}" else "art:${data.artist}|${data.album}"
    }

    companion object {
        private val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}

class OnlineArtwork(context: Context, private val client: OkHttpClient) {
    private val prefs = context.getSharedPreferences("online_art", Context.MODE_PRIVATE)
    private val memory = ConcurrentHashMap<String, String>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    @Volatile var enabled: Boolean = true

    suspend fun lookup(key: ArtKey): String? {
        if (!enabled) return null
        val artist = key.artist.takeUnless { it.startsWith("Unknown") }
        val album = key.album.takeUnless { it.startsWith("Unknown") }
        if (artist == null && album == null) return null
        val cacheKey = "${artist.orEmpty()}|${album ?: key.title}".lowercase(Locale.ROOT)
        memory[cacheKey]?.let { return it.ifEmpty { null } }
        val mutex = locks.getOrPut(cacheKey) { Mutex() }
        return mutex.withLock {
            memory[cacheKey]?.let { return@withLock it.ifEmpty { null } }
            prefs.getString(cacheKey, null)?.let {
                memory[cacheKey] = it
                return@withLock it.ifEmpty { null }
            }
            val found = runCatching { search(artist, album, key.title) }.getOrElse { return@withLock null }
            // Only cache definite answers (network errors above are retried later).
            memory[cacheKey] = found.orEmpty()
            prefs.edit().putString(cacheKey, found.orEmpty()).apply()
            found
        }
    }

    private fun search(artist: String?, album: String?, title: String): String? {
        val term = listOfNotNull(artist, album ?: title).joinToString(" ")
        itunes(term, if (album != null) "album" else "song")?.let { return it }
        return deezer(artist, album, title)
    }

    private fun itunes(term: String, entity: String): String? {
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", term)
            .addQueryParameter("entity", entity)
            .addQueryParameter("limit", "1")
            .build()
        val json = get(url.toString()) ?: return null
        val results = JSONObject(json).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val art = results.getJSONObject(0).optString("artworkUrl100").ifEmpty { return null }
        return art.replace("100x100bb", "600x600bb")
    }

    private fun deezer(artist: String?, album: String?, title: String): String? {
        val q = buildList {
            artist?.let { add("artist:\"$it\"") }
            if (album != null) add("album:\"$album\"") else add("track:\"$title\"")
        }.joinToString(" ")
        val url = "https://api.deezer.com/search/album".toHttpUrl().newBuilder()
            .addQueryParameter("q", q).addQueryParameter("limit", "1").build()
        val json = get(url.toString()) ?: return null
        val data = JSONObject(json).optJSONArray("data") ?: return null
        if (data.length() == 0) return null
        return data.getJSONObject(0).optString("cover_xl").ifEmpty { null }
    }

    private fun get(url: String): String? {
        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw java.io.IOException("HTTP ${resp.code}")
            return resp.body?.string()
        }
    }

    fun clear() {
        memory.clear()
        prefs.edit().clear().apply()
    }
}
