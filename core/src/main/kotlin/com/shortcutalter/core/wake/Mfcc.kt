package com.shortcutalter.core.wake

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mel-frequency cepstral coefficients for 16 kHz mono speech: 25 ms frames every 10 ms,
 * 26 mel bands, 13 coefficients (c0 dropped, log energy kept as the first value), with
 * per-utterance mean normalisation so a different phone or distance to the mic matters less.
 * Pure Kotlin, no native code.
 */
class Mfcc(private val sampleRate: Int = SAMPLE_RATE) {
    private val frameLen = sampleRate * 25 / 1000
    private val hop = sampleRate * 10 / 1000
    private val nfft = 512
    private val window = FloatArray(frameLen) { (0.54 - 0.46 * cos(2 * PI * it / (frameLen - 1))).toFloat() }
    private val filters: Array<FloatArray> = melFilters(MEL_BANDS, nfft, sampleRate, 60.0, 7600.0)
    private val dct: Array<FloatArray> = Array(COEFFS) { k ->
        FloatArray(MEL_BANDS) { n -> cos(PI * (k + 1) * (n + 0.5) / MEL_BANDS).toFloat() }
    }

    /** One feature vector per 10 ms frame of [pcm]. */
    fun features(pcm: ShortArray): Array<FloatArray> {
        if (pcm.size < frameLen) return emptyArray()
        val count = 1 + (pcm.size - frameLen) / hop
        val re = DoubleArray(nfft)
        val im = DoubleArray(nfft)
        val out = Array(count) { FloatArray(COEFFS + 1) }
        for (f in 0 until count) {
            val start = f * hop
            var energy = 0.0
            var prev = if (start > 0) pcm[start - 1] / 32768.0 else 0.0
            for (i in 0 until nfft) {
                if (i < frameLen) {
                    val x = pcm[start + i] / 32768.0
                    val emphasised = x - 0.97 * prev
                    prev = x
                    re[i] = emphasised * window[i]
                    energy += x * x
                } else {
                    re[i] = 0.0
                }
                im[i] = 0.0
            }
            fft(re, im)
            val mel = FloatArray(MEL_BANDS)
            for (b in 0 until MEL_BANDS) {
                var sum = 0.0
                val w = filters[b]
                for (k in w.indices) if (w[k] != 0f) sum += w[k] * (re[k] * re[k] + im[k] * im[k])
                mel[b] = ln(max(sum, 1e-10)).toFloat()
            }
            val v = out[f]
            v[0] = (10 * log10(max(energy / frameLen, 1e-10))).toFloat() / 10f
            for (k in 0 until COEFFS) {
                var s = 0f
                for (n in 0 until MEL_BANDS) s += dct[k][n] * mel[n]
                v[k + 1] = s
            }
        }
        normalise(out)
        return out
    }

    /** Cepstral mean normalisation (energy included). */
    private fun normalise(frames: Array<FloatArray>) {
        if (frames.isEmpty()) return
        val dim = frames[0].size
        for (d in 0 until dim) {
            var mean = 0f
            for (f in frames) mean += f[d]
            mean /= frames.size
            for (f in frames) f[d] -= mean
        }
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val MEL_BANDS = 26
        const val COEFFS = 12

        /** Samples per feature frame step (10 ms). */
        fun hopSamples(sampleRate: Int = SAMPLE_RATE) = sampleRate / 100

        private fun hzToMel(hz: Double) = 2595 * log10(1 + hz / 700)
        private fun melToHz(mel: Double) = 700 * (10.0.pow(mel / 2595) - 1)

        private fun melFilters(bands: Int, nfft: Int, rate: Int, low: Double, high: Double): Array<FloatArray> {
            val lo = hzToMel(low)
            val hi = hzToMel(high)
            val points = DoubleArray(bands + 2) { melToHz(lo + (hi - lo) * it / (bands + 1)) }
            val bins = IntArray(bands + 2) { ((nfft + 1) * points[it] / rate).toInt() }
            return Array(bands) { b ->
                FloatArray(nfft / 2 + 1).also { w ->
                    for (k in bins[b] until bins[b + 1]) w[k] = ((k - bins[b]).toDouble() / max(1, bins[b + 1] - bins[b])).toFloat()
                    for (k in bins[b + 1] until bins[b + 2]) w[k] = ((bins[b + 2] - k).toDouble() / max(1, bins[b + 2] - bins[b + 1])).toFloat()
                }
            }
        }

        /** In-place radix-2 FFT. */
        private fun fft(re: DoubleArray, im: DoubleArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    var t = re[i]; re[i] = re[j]; re[j] = t
                    t = im[i]; im[i] = im[j]; im[j] = t
                }
            }
            var len = 2
            while (len <= n) {
                val ang = -2 * PI / len
                val wr = cos(ang)
                val wi = sin(ang)
                var i = 0
                while (i < n) {
                    var cr = 1.0
                    var ci = 0.0
                    for (k in 0 until len / 2) {
                        val ar = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                        val ai = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                        re[i + k + len / 2] = re[i + k] - ar
                        im[i + k + len / 2] = im[i + k] - ai
                        re[i + k] += ar
                        im[i + k] += ai
                        val ncr = cr * wr - ci * wi
                        ci = cr * wi + ci * wr
                        cr = ncr
                    }
                    i += len
                }
                len = len shl 1
            }
        }

        internal fun distance(a: FloatArray, b: FloatArray): Float {
            var s = 0f
            for (i in a.indices) {
                val d = a[i] - b[i]
                s += d * d
            }
            return sqrt(s)
        }
    }
}
