package com.ownwave.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.ownwave.app.data.ArtworkFetcher
import com.ownwave.app.data.LyricsRepository
import com.ownwave.app.data.MusicRepository
import com.ownwave.app.data.PlaylistStore
import com.ownwave.app.data.PlaylistImporter
import com.ownwave.app.data.SongDeleter
import com.ownwave.app.data.CoverStore
import com.ownwave.app.data.SongOrder
import kotlinx.coroutines.launch
import coil.imageLoader
import com.ownwave.app.data.Song
import com.ownwave.app.playback.AudioEffects
import com.ownwave.app.data.OnlineArtwork
import com.ownwave.app.playback.PlaybackHistory
import com.ownwave.app.playback.PlayerConnection
import com.ownwave.app.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class OwnWaveApp : Application(), ImageLoaderFactory {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", "OwnWave/${BuildConfig.VERSION_NAME}").build())
            }
            .build()
    }

    val settings by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    val onlineArtwork by lazy {
        OnlineArtwork(this, http).also { it.enabled = settings.getBoolean("online_art", true) }
    }
    val music by lazy { MusicRepository(this, appScope) }
    val history by lazy { PlaybackHistory(this) }
    val player by lazy { PlayerConnection(this, appScope, history) }
    val updates by lazy { UpdateManager(this, http) }
    val playlists by lazy { PlaylistStore(this, appScope) }
    val lyrics by lazy { LyricsRepository(this, http) }
    val importer by lazy { PlaylistImporter(http) }
    val deleter by lazy { SongDeleter(this) }
    val covers by lazy { CoverStore(this) }
    val songOrder by lazy { SongOrder(this) }

    /** Clean up everywhere once song files are gone. */
    fun forgetSongs(ids: Set<Long>) {
        playlists.removeEverywhere(ids)
        history.forget(ids)
        player.removeSongs(ids)
        appScope.launch { music.scan() }
    }
    val effects by lazy { AudioEffects(this) }
    fun song(id: Long): Song? = music.library.value.songsById[id]

    override fun onCreate() {
        super.onCreate()
        instance = this
        com.ownwave.app.widget.WidgetSync.start(appScope, this)
        com.ownwave.app.ui.theme.Accent.color = androidx.compose.ui.graphics.Color(settings.getInt("accent", 0xFF1FDF64.toInt()))
        com.ownwave.app.ui.theme.Accent.followCover = settings.getBoolean("accent_follow_cover", false)
        prefetchNext()
        // keep the Quick Settings tile in step with playback
        appScope.launch {
            var last: Pair<Long?, Boolean>? = null
            player.state.collect { st ->
                val key = st.currentId to st.isPlaying
                if (key != last) { last = key; com.ownwave.app.playback.PlayTile.poke(this@OwnWaveApp) }
            }
        }
        // Imported playlists pick up their missing songs as soon as they appear on the phone.
        appScope.launch {
            music.library.collect { lib ->
                if (lib.loaded) kotlinx.coroutines.withContext(Dispatchers.Default) { playlists.fillMissing(lib, importer) }
            }
        }
    }

    /** Loads lyrics and cover of the next song in the queue ahead of time, so they appear instantly. */
    private fun prefetchNext() = appScope.launch {
        player.state.collect { st ->
            val nextId = st.queue.getOrNull(st.queueIndex + 1) ?: return@collect
            val next = song(nextId) ?: return@collect
            launch(Dispatchers.IO) {
                runCatching { lyrics.get(next) }
                runCatching { imageLoader.enqueue(coil.request.ImageRequest.Builder(this@OwnWaveApp).data(next.art).size(600).build()) }
            }
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { http }
        .components {
            add(ArtworkFetcher.Factory(onlineArtwork, covers))
            add(ArtworkFetcher.KeyerImpl(covers))
        }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
        .diskCache {
            DiskCache.Builder().directory(cacheDir.resolve("artwork")).maxSizeBytes(250L * 1024 * 1024).build()
        }
        .crossfade(180)
        .respectCacheHeaders(false)
        .build()

    companion object {
        lateinit var instance: OwnWaveApp
            private set
    }
}
