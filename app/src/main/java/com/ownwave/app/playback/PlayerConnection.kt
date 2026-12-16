package com.ownwave.app.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.ownwave.app.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackState(
    val currentId: Long? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val durationMs: Long = 0,
    val queue: List<Long> = emptyList(),
    val queueIndex: Int = 0,
    val hasNext: Boolean = false,
)

/** UI-side handle to the playback service. Main-thread only. */
class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
    private val history: PlaybackHistory,
) {
    private var controller: MediaController? = null
    private val pending = ArrayList<(MediaController) -> Unit>()
    private var connecting = false

    private var lastRecorded: Long? = null
    // listening-time tracking for Stats
    private var playingSince: Long? = null
    private var playingId: Long? = null

    private fun trackListening(p: Player) {
        val now = android.os.SystemClock.elapsedRealtime()
        val id = p.currentMediaItem?.mediaId?.toLongOrNull()
        val since = playingSince
        if (since != null && (!p.isPlaying || id != playingId)) {
            playingId?.let { history.addListening(it, ((now - since) * p.playbackParameters.speed).toLong()) }
            playingSince = null
        }
        if (p.isPlaying && playingSince == null) { playingSince = now; playingId = id }
    }

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    /** Screenshot tests: freeze a fake state and never touch the real player. */
    private var preview: Pair<PlaybackState, Long>? = null
    fun setPreview(state: PlaybackState, positionMs: Long) { preview = state to positionMs; _state.value = state }

    /** Current playback position; read on demand to avoid recomposing everything every frame. */
    val positionMs: Long get() = preview?.second ?: controller?.currentPosition ?: history.savedPosition()
    val bufferedMs: Long get() = controller?.bufferedPosition ?: 0

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            trackListening(player)
            // Count a play once a song actually starts (not when a queue is merely restored).
            if (player.isPlaying) {
                val id = player.currentMediaItem?.mediaId?.toLongOrNull()
                if (id != null && id != lastRecorded) {
                    lastRecorded = id
                    history.recordPlay(id)
                }
            }
            // A stream that fails (offline, removed track) shouldn't stop the whole queue.
            if (events.contains(Player.EVENT_PLAYER_ERROR) && player.playerError != null && player.hasNextMediaItem()) {
                player.seekToNextMediaItem(); player.prepare(); player.play()
            }
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) && player.currentMediaItem?.mediaId?.toLongOrNull() != lastRecorded) {
                lastRecorded = null
            }
            if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED, Player.EVENT_IS_PLAYING_CHANGED)) {
                saveQueue(player)
            }
        }
    }

    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            publish(c)
            _speed.value.let { (s, p) -> if (s != 1f || p != 1f) c.playbackParameters = androidx.media3.common.PlaybackParameters(s, p) }
            pending.forEach { it(c) }
            pending.clear()
        }, MoreExecutors.directExecutor())
    }

    private fun withController(block: (MediaController) -> Unit) {
        if (preview != null) return
        val c = controller
        if (c != null) block(c) else {
            pending += block
            connect()
        }
    }

    private fun publish(p: Player) {
        val ids = ArrayList<Long>(p.mediaItemCount)
        for (i in 0 until p.mediaItemCount) p.getMediaItemAt(i).mediaId.toLongOrNull()?.let(ids::add)
        _state.value = PlaybackState(
            currentId = p.currentMediaItem?.mediaId?.toLongOrNull(),
            isPlaying = p.isPlaying,
            isBuffering = p.playbackState == Player.STATE_BUFFERING,
            shuffle = p.shuffleModeEnabled,
            repeatMode = p.repeatMode,
            durationMs = p.duration.takeIf { it > 0 } ?: 0,
            queue = ids,
            queueIndex = p.currentMediaItemIndex,
            hasNext = p.hasNextMediaItem(),
        )
    }

    private fun saveQueue(p: Player) {
        if (p.mediaItemCount == 0) return
        val ids = (0 until p.mediaItemCount).mapNotNull { p.getMediaItemAt(it).mediaId.toLongOrNull() }
        history.saveQueue(ids, p.currentMediaItemIndex, p.currentPosition)
    }

    // ---- commands ----

    fun play(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        withController { c ->
            c.shuffleModeEnabled = shuffle
            val start = if (shuffle && startIndex == 0) songs.indices.random() else startIndex
            c.setMediaItems(songs.map { it.toMediaItem() }, start.coerceIn(songs.indices), 0)
            c.prepare()
            c.play()
        }
    }

    fun playNext(song: Song) = withController { c ->
        if (c.mediaItemCount == 0) {
            play(listOf(song)); return@withController
        }
        c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
    }

    fun addToQueue(song: Song) = withController { c ->
        if (c.mediaItemCount == 0) play(listOf(song)) else c.addMediaItem(song.toMediaItem())
    }

    /** Restores the last session's queue (paused) so the mini player is ready on launch. */
    fun restore(lookup: (Long) -> Song?) = withController { c ->
        if (c.mediaItemCount > 0) return@withController
        val saved = history.savedQueue()
        val songs = saved.ids.mapNotNull(lookup)
        if (songs.isEmpty()) return@withController
        val idx = saved.index.coerceIn(songs.indices)
        c.setMediaItems(songs.map { it.toMediaItem() }, idx, saved.positionMs)
        c.prepare()
    }

    fun togglePlay() = withController { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition(0)
            c.prepare(); c.play()
        }
    }

    fun next() = withController { it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun skipToQueueIndex(i: Int) = withController { if (i in 0 until it.mediaItemCount) { it.seekToDefaultPosition(i); it.play() } }
    // ---- speed & pitch (remembered) ----
    private val prefs = context.getSharedPreferences("playback", Context.MODE_PRIVATE)
    private val _speed = MutableStateFlow(prefs.getFloat("speed", 1f) to prefs.getFloat("pitch", 1f))
    val speed: StateFlow<Pair<Float, Float>> = _speed.asStateFlow()

    fun setSpeed(speed: Float, pitch: Float) {
        _speed.value = speed to pitch
        prefs.edit().putFloat("speed", speed).putFloat("pitch", pitch).apply()
        withController { it.playbackParameters = androidx.media3.common.PlaybackParameters(speed, pitch) }
    }

    /** Clears everything after (and before) the current song. */
    fun clearQueue() = withController { c ->
        val cur = c.currentMediaItemIndex
        if (cur < 0) return@withController
        if (cur + 1 < c.mediaItemCount) c.removeMediaItems(cur + 1, c.mediaItemCount)
        if (cur > 0) c.removeMediaItems(0, cur)
    }

    fun moveInQueue(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to)
    }
    fun insertInQueue(index: Int, song: Song) = withController { it.addMediaItem(index.coerceIn(0, it.mediaItemCount), song.toMediaItem()) }
    /** Removes every queued copy of these songs (e.g. after deleting the files). */
    fun removeSongs(ids: Set<Long>) = withController { c ->
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (c.getMediaItemAt(i).mediaId.toLongOrNull() in ids) c.removeMediaItem(i)
        }
    }
    fun removeFromQueue(i: Int) = withController { if (i in 0 until it.mediaItemCount) it.removeMediaItem(i) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---- sleep timer ----

    private val _sleep = MutableStateFlow<SleepTimer?>(null)
    val sleepTimer: StateFlow<SleepTimer?> = _sleep.asStateFlow()
    private var sleepJob: Job? = null

    fun setSleepTimer(minutes: Int) {
        cancelSleepTimer()
        val endsAt = System.currentTimeMillis() + minutes * 60_000L
        _sleep.value = SleepTimer.At(endsAt)
        sleepJob = scope.launch {
            delay(minutes * 60_000L - FADE_MS)
            fadeOutAndPause()
        }
    }

    fun sleepAtEndOfTrack() {
        cancelSleepTimer()
        _sleep.value = SleepTimer.EndOfTrack
        sleepJob = scope.launch {
            val startId = _state.value.currentId
            while (true) {
                val c = controller ?: break
                if (c.currentMediaItem?.mediaId?.toLongOrNull() != startId) { c.pause(); break }
                val remaining = c.duration - c.currentPosition
                if (c.duration > 0 && remaining <= 300) { c.pause(); c.seekToNextMediaItem(); break }
                delay(if (c.duration > 0) (remaining - 300).coerceIn(50, 1000) else 1000)
            }
            _sleep.value = null
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _sleep.value = null
        controller?.volume = 1f
    }

    private suspend fun fadeOutAndPause() {
        val c = controller
        if (c != null) {
            val steps = 20
            for (i in steps downTo 0) {
                c.volume = i / steps.toFloat()
                delay(FADE_MS / steps)
            }
            c.pause()
            c.volume = 1f
        }
        _sleep.value = null
    }

    fun release() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
    }
}

sealed interface SleepTimer {
    data class At(val endsAtMs: Long) : SleepTimer
    data object EndOfTrack : SleepTimer
}

private const val FADE_MS = 8_000L

fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setAlbumArtist(artist)
            .setArtworkUri(ArtUri.build(art))
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()
    )
    .build()
