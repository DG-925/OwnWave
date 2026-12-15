package com.ownwave.app.playback

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * Wraps the real player and, when enabled, shows the current lyric line as the
 * "artist" line of the media notification and lock screen. Audio is untouched.
 */
@OptIn(UnstableApi::class)
class LyricsPlayer(player: Player) : ForwardingSimpleBasePlayer(player) {
    private var line: String? = null

    /** Sets the line to show (null = show the real artist). */
    fun showLine(text: String?) {
        if (text == line) return
        line = text
        invalidateState()
    }

    override fun getState(): State {
        val state = super.getState()
        val text = line ?: return state
        val index = state.currentMediaItemIndex
        if (index !in state.playlist.indices) return state
        val playlist = state.playlist.toMutableList()
        val item = playlist[index]
        val base = item.mediaMetadata ?: item.mediaItem.mediaMetadata
        playlist[index] = item.buildUpon()
            .setMediaMetadata(base.buildUpon().setArtist(text).setSubtitle(text).build())
            .build()
        return state.buildUpon().setPlaylist(playlist).build()
    }
}
