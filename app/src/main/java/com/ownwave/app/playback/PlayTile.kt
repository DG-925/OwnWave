package com.ownwave.app.playback

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ownwave.app.OwnWaveApp
import com.ownwave.app.R

/** Quick Settings tile: shows what's playing and toggles play / pause from anywhere. */
class PlayTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val app = OwnWaveApp.instance
        val p = app.player
        p.connect()
        p.restore { app.song(it) }
        p.togglePlay()
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val app = OwnWaveApp.instance
        val st = app.player.state.value
        val song = st.currentId?.let { app.song(it) }
        tile.state = if (st.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = song?.title ?: getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = song?.artist ?: "Tap to play"
        tile.icon = Icon.createWithResource(this, if (st.isPlaying) R.drawable.ic_w_pause else R.drawable.ic_w_play)
        tile.updateTile()
    }

    companion object {
        fun poke(context: Context) = runCatching {
            requestListeningState(context, ComponentName(context, PlayTile::class.java))
        }
    }
}
