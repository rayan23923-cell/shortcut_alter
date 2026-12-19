package com.shortcutalter.core.audio

import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Equalizer presets as gains (millibels) at five reference frequencies, mapped onto
 * whatever bands the device's equalizer actually has by interpolating on a log-frequency
 * axis. Pure Kotlin so the mapping is unit-tested on the JVM.
 */
enum class EqPreset(val key: String, val shape: IntArray) {
    FLAT("flat", intArrayOf(0, 0, 0, 0, 0)),
    BASS("bass", intArrayOf(800, 500, 0, 0, 100)),
    POP("pop", intArrayOf(-100, 300, 500, 300, -100)),
    ROCK("rock", intArrayOf(500, 300, -100, 300, 500)),
    CLASSICAL("classical", intArrayOf(400, 200, -100, 200, 400)),
    JAZZ("jazz", intArrayOf(300, 100, 100, 200, 300)),
    VOCAL("vocal", intArrayOf(-200, 0, 500, 400, 0)),
    QURAN("quran", intArrayOf(-100, 100, 400, 300, -100)),
    ELECTRONIC("electronic", intArrayOf(500, 300, 0, 200, 500)),
    TREBLE("treble", intArrayOf(-200, -100, 0, 400, 700)),
    ;

    /** Gains for bands centred at [centersHz], clamped to [minMb]..[maxMb]. */
    fun levelsFor(centersHz: IntArray, minMb: Int, maxMb: Int): IntArray =
        IntArray(centersHz.size) { i -> interpolate(centersHz[i]).coerceIn(minMb, maxMb) }

    private fun interpolate(hz: Int): Int {
        val x = ln(hz.coerceAtLeast(1).toDouble())
        val xs = REFERENCE_HZ.map { ln(it.toDouble()) }
        if (x <= xs.first()) return shape.first()
        if (x >= xs.last()) return shape.last()
        val i = xs.indexOfLast { it <= x }
        val t = (x - xs[i]) / (xs[i + 1] - xs[i])
        return (shape[i] + (shape[i + 1] - shape[i]) * t).roundToInt()
    }

    companion object {
        val REFERENCE_HZ = intArrayOf(60, 230, 910, 3600, 14000)
        fun byKey(key: String?): EqPreset? = entries.firstOrNull { it.key == key }
    }
}

/** Sound effect settings the user picked; applied to every attached audio session. */
data class SoundFxSettings(
    val enabled: Boolean = false,
    /** null = custom band levels in [bands]. */
    val preset: EqPreset? = EqPreset.FLAT,
    val bands: IntArray = IntArray(0),
    /** 0..1000 */
    val bass: Int = 0,
    /** 0..1000 */
    val virtualizer: Int = 0,
    /** Extra loudness in millibels, 0..[MAX_BOOST_MB]. */
    val boostMb: Int = 0,
) {
    /** Boost as a percentage of the maximum, 0..100 (what the UI shows). */
    val boostPercent: Int get() = (boostMb * 100 + MAX_BOOST_MB / 2) / MAX_BOOST_MB

    override fun equals(other: Any?) = other is SoundFxSettings && enabled == other.enabled && preset == other.preset &&
        bands.contentEquals(other.bands) && bass == other.bass && virtualizer == other.virtualizer && boostMb == other.boostMb
    override fun hashCode() = listOf(enabled, preset, bands.contentHashCode(), bass, virtualizer, boostMb).hashCode()

    companion object {
        /** +15 dB: loud enough to help quiet videos, capped to protect hearing and speakers. */
        const val MAX_BOOST_MB = 1500
        fun boostFromPercent(percent: Int) = percent.coerceIn(0, 100) * MAX_BOOST_MB / 100
    }
}
