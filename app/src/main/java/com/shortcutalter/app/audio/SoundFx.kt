package com.shortcutalter.app.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.core.audio.EqPreset
import com.shortcutalter.core.audio.SoundFxSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sound effects (equalizer, bass, 3D surround, loudness boost) built on the platform's
 * android.media.audiofx effects. They are attached to Wamid's own player, and while
 * [SoundFxService] runs, to the global output mix and to sessions other players announce.
 * Nothing records or analyses audio, so no microphone permission is involved.
 */
object SoundFx {
    data class BandInfo(val centersHz: IntArray, val minMb: Int, val maxMb: Int)

    private class Chain(
        val eq: Equalizer?,
        val bass: BassBoost?,
        val virt: Virtualizer?,
        val loud: LoudnessEnhancer?,
    ) {
        fun release() {
            listOf(eq, bass, virt, loud).forEach { runCatching { it?.release() } }
        }
    }

    private const val PREFS = "sound_fx"
    private val chains = mutableMapOf<Int, Chain>()
    /** Sessions of Wamid's own player (kept when the all-apps service stops). */
    private val own = mutableSetOf<Int>()
    private val _settings = MutableStateFlow(SoundFxSettings())
    val settings: StateFlow<SoundFxSettings> = _settings.asStateFlow()
    private var loaded = false

    @Volatile private var bandInfo: BandInfo? = null

    fun load(context: Context): SoundFxSettings {
        if (loaded) return _settings.value
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val presetKey = p.getString("preset", EqPreset.FLAT.key)
        _settings.value = SoundFxSettings(
            enabled = p.getBoolean("enabled", false),
            preset = if (presetKey == "custom") null else EqPreset.byKey(presetKey) ?: EqPreset.FLAT,
            bands = p.getString("bands", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }.toIntArray(),
            bass = p.getInt("bass", 0),
            virtualizer = p.getInt("virt", 0),
            boostMb = p.getInt("boost", 0),
        )
        loaded = true
        return _settings.value
    }

    fun update(context: Context, transform: (SoundFxSettings) -> SoundFxSettings) {
        load(context)
        val s = transform(_settings.value)
        _settings.value = s
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", s.enabled)
            .putString("preset", s.preset?.key ?: "custom")
            .putString("bands", s.bands.joinToString(","))
            .putInt("bass", s.bass)
            .putInt("virt", s.virtualizer)
            .putInt("boost", s.boostMb)
            .apply()
        synchronized(chains) { chains.values.forEach { apply(it, s) } }
        // Sliders call this on every move; the widgets only need the settled value.
        val app = context.applicationContext
        main.removeCallbacks(refreshWidgets)
        refreshContext = app
        main.postDelayed(refreshWidgets, 350)
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var refreshContext: Context? = null
    private val refreshWidgets = Runnable {
        refreshContext?.let {
            GlassWidgets.refreshKind(it, GlassWidgetKind.SOUNDFX)
            GlassWidgets.refreshKind(it, GlassWidgetKind.MEDIA)
        }
    }

    /** The device equalizer's bands (probed once; a sensible 5-band guess if it has none). */
    fun bands(): BandInfo {
        bandInfo?.let { return it }
        val probed = runCatching {
            val eq = Equalizer(0, 0)
            try {
                val range = eq.bandLevelRange
                BandInfo(IntArray(eq.numberOfBands.toInt()) { eq.getCenterFreq(it.toShort()) / 1000 }, range[0].toInt(), range[1].toInt())
            } finally {
                eq.release()
            }
        }.getOrNull()
        return (probed ?: BandInfo(EqPreset.REFERENCE_HZ, -1500, 1500)).also { bandInfo = it }
    }

    /** Current band gains: the preset's, or the custom ones. */
    fun bandLevels(s: SoundFxSettings = _settings.value): IntArray {
        val info = bands()
        val preset = s.preset
        return if (preset != null || s.bands.size != info.centersHz.size) {
            (preset ?: EqPreset.FLAT).levelsFor(info.centersHz, info.minMb, info.maxMb)
        } else {
            s.bands
        }
    }

    fun attach(context: Context, sessionId: Int, ownPlayer: Boolean = false) {
        val s = load(context)
        synchronized(chains) {
            if (ownPlayer) own += sessionId
            if (chains.containsKey(sessionId)) return
            val chain = Chain(
                runCatching { Equalizer(0, sessionId) }.getOrNull(),
                runCatching { BassBoost(0, sessionId) }.getOrNull(),
                runCatching { Virtualizer(0, sessionId) }.getOrNull(),
                runCatching { LoudnessEnhancer(sessionId) }.getOrNull(),
            )
            chains[sessionId] = chain
            apply(chain, s)
        }
    }

    fun detach(sessionId: Int) {
        synchronized(chains) {
            own -= sessionId
            chains.remove(sessionId)?.release()
        }
    }

    /** Releases every chain except the player's own. */
    fun detachForeign() {
        synchronized(chains) {
            chains.keys.filter { it !in own }.forEach { chains.remove(it)?.release() }
        }
    }

    private fun apply(chain: Chain, s: SoundFxSettings) {
        val on = s.enabled
        runCatching {
            chain.eq?.let { eq ->
                val levels = bandLevels(s)
                for (i in 0 until minOf(levels.size, eq.numberOfBands.toInt())) eq.setBandLevel(i.toShort(), levels[i].toShort())
                eq.enabled = on
            }
        }
        runCatching {
            chain.bass?.let { if (it.strengthSupported) it.setStrength(s.bass.coerceIn(0, 1000).toShort()); it.enabled = on && s.bass > 0 }
        }
        runCatching {
            chain.virt?.let { if (it.strengthSupported) it.setStrength(s.virtualizer.coerceIn(0, 1000).toShort()); it.enabled = on && s.virtualizer > 0 }
        }
        runCatching {
            chain.loud?.let { it.setTargetGain(s.boostMb.coerceIn(0, SoundFxSettings.MAX_BOOST_MB)); it.enabled = on && s.boostMb > 0 }
        }
    }

    fun presetName(context: Context, preset: EqPreset?): String {
        val res = when (preset) {
            null -> com.shortcutalter.app.R.string.fx_preset_custom
            EqPreset.FLAT -> com.shortcutalter.app.R.string.fx_preset_flat
            EqPreset.BASS -> com.shortcutalter.app.R.string.fx_preset_bass
            EqPreset.POP -> com.shortcutalter.app.R.string.fx_preset_pop
            EqPreset.ROCK -> com.shortcutalter.app.R.string.fx_preset_rock
            EqPreset.CLASSICAL -> com.shortcutalter.app.R.string.fx_preset_classical
            EqPreset.JAZZ -> com.shortcutalter.app.R.string.fx_preset_jazz
            EqPreset.VOCAL -> com.shortcutalter.app.R.string.fx_preset_vocal
            EqPreset.QURAN -> com.shortcutalter.app.R.string.fx_preset_quran
            EqPreset.ELECTRONIC -> com.shortcutalter.app.R.string.fx_preset_electronic
            EqPreset.TREBLE -> com.shortcutalter.app.R.string.fx_preset_treble
        }
        return context.getString(res)
    }
}
