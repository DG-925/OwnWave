package com.ownwave.app.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val bandHz: List<Int> = emptyList(),
    val levels: List<Int> = emptyList(), // millibels
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val presets: List<String> = emptyList(),
    val preset: Int = -1, // -1 = custom
    val bassSupported: Boolean = false,
    val bass: Int = 0, // 0..1000
)

/** System equalizer + bass boost on the player's audio session, with settings remembered. */
class AudioEffects(context: Context) {
    private val prefs = context.getSharedPreferences("effects", Context.MODE_PRIVATE)
    private var eq: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state.asStateFlow()

    fun attach(sessionId: Int) {
        release()
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
        val e = eq ?: return
        runCatching {
            val preset = prefs.getInt("preset", -1)
            val saved = prefs.getString("levels", null)?.split(',')?.mapNotNull { it.toIntOrNull() }
            if (preset in 0 until e.numberOfPresets) e.usePreset(preset.toShort())
            else saved?.forEachIndexed { i, l -> if (i < e.numberOfBands) e.setBandLevel(i.toShort(), l.toShort()) }
            bassBoost?.takeIf { it.strengthSupported }?.setStrength(prefs.getInt("bass", 0).toShort())
            val on = prefs.getBoolean("enabled", false)
            e.enabled = on
            bassBoost?.enabled = on
        }
        publish()
    }

    fun setEnabled(on: Boolean) {
        runCatching { eq?.enabled = on; bassBoost?.enabled = on }
        prefs.edit().putBoolean("enabled", on).apply()
        publish()
    }

    fun usePreset(i: Int) {
        val e = eq ?: return
        runCatching { e.usePreset(i.toShort()) }
        prefs.edit().putInt("preset", i).putString("levels", levels(e).joinToString(",")).apply()
        if (!_state.value.enabled) setEnabled(true) else publish()
    }

    fun setBand(band: Int, level: Int) {
        val e = eq ?: return
        runCatching { e.setBandLevel(band.toShort(), level.toShort()) }
        prefs.edit().putInt("preset", -1).putString("levels", levels(e).joinToString(",")).apply()
        if (!_state.value.enabled) setEnabled(true) else publish()
    }

    fun setBass(strength: Int) {
        runCatching { bassBoost?.setStrength(strength.toShort()) }
        prefs.edit().putInt("bass", strength).apply()
        if (!_state.value.enabled && strength > 0) setEnabled(true) else publish()
    }

    fun reset() {
        val e = eq ?: return
        runCatching { for (i in 0 until e.numberOfBands) e.setBandLevel(i.toShort(), 0) }
        runCatching { bassBoost?.setStrength(0) }
        prefs.edit().putInt("preset", -1).putString("levels", "").putInt("bass", 0).apply()
        publish()
    }

    private fun levels(e: Equalizer) = (0 until e.numberOfBands).map { e.getBandLevel(it.toShort()).toInt() }

    private fun publish() {
        val e = eq ?: run { _state.value = EqState(); return }
        _state.value = runCatching {
            val range = e.bandLevelRange
            EqState(
                available = true,
                enabled = e.enabled,
                bandHz = (0 until e.numberOfBands).map { e.getCenterFreq(it.toShort()) / 1000 },
                levels = levels(e),
                minLevel = range[0].toInt(), maxLevel = range[1].toInt(),
                presets = (0 until e.numberOfPresets).map { e.getPresetName(it.toShort()) },
                preset = prefs.getInt("preset", -1),
                bassSupported = bassBoost?.strengthSupported == true,
                bass = prefs.getInt("bass", 0),
            )
        }.getOrDefault(EqState())
    }

    /** Screenshot tests only. */
    fun setPreview(s: EqState) { _state.value = s }

    fun release() {
        runCatching { eq?.release() }
        runCatching { bassBoost?.release() }
        eq = null
        bassBoost = null
    }
}
