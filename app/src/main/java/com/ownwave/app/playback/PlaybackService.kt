package com.ownwave.app.playback

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Intent
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.ownwave.app.MainActivity
import com.ownwave.app.OwnWaveApp
import android.media.AudioManager
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("OwnWave/${com.ownwave.app.BuildConfig.VERSION_NAME}")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000)
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSkipSilenceEnabled(false)
            .build()

        // Own audio session so the equalizer can attach before anything plays.
        val sessionId = (getSystemService(AUDIO_SERVICE) as AudioManager).generateAudioSessionId()
        player.setAudioSessionId(sessionId)
        OwnWaveApp.instance.effects.attach(sessionId)

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // Skip silence: follows the Settings switch live
        val app = OwnWaveApp.instance
        player.skipSilenceEnabled = app.settings.getBoolean("skip_silence", false)
        prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            when (key) {
                "skip_silence" -> player.skipSilenceEnabled = p.getBoolean(key, false)
                "shake_to_skip" -> updateShake(player)
            }
        }
        app.settings.registerOnSharedPreferenceChangeListener(prefListener)
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = updateShake(player)
        })

        val lyricsPlayer = LyricsPlayer(player)
        startLyricTicker(lyricsPlayer)
        session = MediaSession.Builder(this, lyricsPlayer)
            .setSessionActivity(openApp)
            .setBitmapLoader(CacheBitmapLoader(CoilBitmapLoader(this)))
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    return Futures.immediateFuture(mediaItems.mapNotNull { localItem(it) }.toMutableList())
                }
            })
            .build()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Keeps the notification / lock-screen lyric line in step with the song (when enabled in Settings). */
    private fun startLyricTicker(lp: LyricsPlayer) = serviceScope.launch {
        val app = OwnWaveApp.instance
        var lyricsFor: Long? = null
        var lyrics: com.ownwave.app.data.Lyrics? = null
        while (true) {
            val enabled = app.settings.getBoolean("lyrics_notification", true)
            val id = lp.currentMediaItem?.mediaId?.toLongOrNull()
            if (!enabled || id == null) {
                lp.showLine(null); delay(1500); continue
            }
            if (id != lyricsFor) {
                lyricsFor = id; lyrics = null; lp.showLine(null)
                app.song(id)?.let { s -> lyrics = runCatching { app.lyrics.get(s) }.getOrNull() }
            }
            val synced = lyrics as? com.ownwave.app.data.Lyrics.Synced
            if (synced == null) { lp.showLine(null); delay(1500); continue }
            val pos = lp.currentPosition + app.lyrics.offset(id)
            val i = com.ownwave.app.ui.screens.currentLineIndex(synced.lines, pos)
            val text = synced.lines.getOrNull(i)?.text?.takeIf { it.isNotBlank() }?.let { "♪ $it" } ?: "♪"
            lp.showLine(text)
            val next = synced.lines.getOrNull(i + 1)?.timeMs
            delay(if (lp.isPlaying && next != null) (next - pos).coerceIn(150, 1000) else 1000)
        }
    }

    private var prefListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null

    // ---- shake to skip (only listens while music is playing and the option is on) ----
    private var shakeListener: android.hardware.SensorEventListener? = null
    private fun updateShake(player: androidx.media3.common.Player) {
        val sm = getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager
        val want = OwnWaveApp.instance.settings.getBoolean("shake_to_skip", false) && player.isPlaying
        if (want && shakeListener == null) {
            var last = 0L
            val l = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(e: android.hardware.SensorEvent) {
                    val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
                    val g = kotlin.math.sqrt(x * x + y * y + z * z) / android.hardware.SensorManager.GRAVITY_EARTH
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (g > 2.7f && now - last > 1200) { last = now; player.seekToNextMediaItem() }
                }
                override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) = Unit
            }
            sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)?.let {
                sm.registerListener(l, it, android.hardware.SensorManager.SENSOR_DELAY_UI); shakeListener = l
            }
        } else if (!want && shakeListener != null) {
            sm.unregisterListener(shakeListener); shakeListener = null
        }
    }

    private fun localItem(item: MediaItem): MediaItem? {
        val id = item.mediaId.toLongOrNull()?.takeIf { it >= 0 } ?: return null
        return item.buildUpon().setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        // Swiping the app away while paused should fully stop it.
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        OwnWaveApp.instance.effects.release()
        prefListener?.let { OwnWaveApp.instance.settings.unregisterOnSharedPreferenceChangeListener(it) }
        shakeListener?.let { (getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager).unregisterListener(it) }
        serviceScope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
