package com.steady.noise.audio

import com.steady.noise.NoiseType
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

const val SAMPLE_RATE = 48_000

/** Loudness multiplier with [remainingMs] left. Squared, because ears hear loudness on a curve. */
fun fadeGain(remainingMs: Long, fadeMs: Long): Double =
    if (fadeMs <= 0 || remainingMs >= fadeMs) 1.0
    else (remainingMs.coerceAtLeast(0).toDouble() / fadeMs).pow(2)

/**
 * Fills PCM buffers in place. Filter state is kept across calls so successive buffers are one
 * continuous signal, and changes in tone or loudness glide across a buffer instead of clicking.
 */
class NoiseGenerator(seed: Long = System.nanoTime()) {
    private val random = Random(seed)
    private var brown = 0.0
    private var low = 0.0
    private var setting: Pair<NoiseType, Int>? = null
    private var target = Gains(1.0, 1.0)
    private var lowGain = Double.NaN
    private var highGain = Double.NaN

    /** [tone] runs from 0 (deep) to 100 (bright); 50 leaves the noise unchanged. */
    fun fill(buffer: ShortArray, type: NoiseType, tone: Int = 50, gain: Double = 1.0) {
        if (setting != type to tone) {
            setting = type to tone
            target = gainsFor(type, tone)
        }
        val lowEnd = target.low * gain
        val highEnd = target.high * gain
        if (lowGain.isNaN()) {
            lowGain = lowEnd
            highGain = highEnd
        }
        val lowStep = (lowEnd - lowGain) / buffer.size
        val highStep = (highEnd - highGain) / buffer.size
        for (index in buffer.indices) {
            lowGain += lowStep
            highGain += highStep
            val x = next(type)
            low += SPLIT * (x - low)
            val y = lowGain * low + highGain * (x - low)
            buffer[index] = (y.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        lowGain = lowEnd
        highGain = highEnd
    }

    private fun next(type: NoiseType): Double {
        val white = random.nextDouble() * 2.0 - 1.0
        if (type == NoiseType.WHITE) return white * WHITE_PEAK
        brown = (brown + BROWN_STEP * white) / BROWN_LEAK
        return (brown * BROWN_GAIN).coerceIn(-1.0, 1.0)
    }

    private data class Gains(val low: Double, val high: Double)

    private companion object {
        const val WHITE_PEAK = 12_000.0 / Short.MAX_VALUE
        const val BROWN_STEP = 0.02
        const val BROWN_LEAK = 1.02
        const val BROWN_GAIN = 3.5
        const val MAX_TILT_DB = 12.0

        /** One-pole filter that splits the sound at 800 Hz into lows and highs. */
        val SPLIT = 1 - exp(-2 * PI * 800 / SAMPLE_RATE)

        /** Boosts one side and cuts the other, then evens out the overall level by measuring it. */
        fun gainsFor(type: NoiseType, tone: Int): Gains {
            if (tone == 50) return Gains(1.0, 1.0)
            val high = 10.0.pow((tone.coerceIn(0, 100) - 50) / 50.0 * MAX_TILT_DB / 20)
            val source = NoiseGenerator(seed = 1)
            var low = 0.0
            var before = 0.0
            var after = 0.0
            repeat(SAMPLE_RATE * 2) {
                val x = source.next(type)
                low += SPLIT * (x - low)
                val y = low / high + high * (x - low)
                before += x * x
                after += y * y
            }
            val level = sqrt(before / after)
            return Gains(level / high, level * high)
        }
    }
}
