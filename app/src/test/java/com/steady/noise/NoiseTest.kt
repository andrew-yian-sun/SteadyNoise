package com.steady.noise

import com.steady.noise.audio.NoiseGenerator
import com.steady.noise.audio.fadeGain
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

class NoiseTest {
    private fun at(s: String) = ZonedDateTime.parse("$s[America/New_York]")
    private fun make(type: NoiseType, tone: Int, gain: Double = 1.0) = NoiseGenerator(7).run {
        ShortArray(48_000 * 4).also { fill(it, type, tone, gain) }
    }
    private fun rms(b: ShortArray) = sqrt(b.sumOf { it.toDouble() * it } / b.size)
    /** Sample-to-sample change relative to level: higher means brighter. */
    private fun brightness(b: ShortArray) = sqrt((1 until b.size).sumOf { (b[it] - b[it - 1]).toDouble().let { d -> d * d } } / b.size) / rms(b)

    @Test fun toneChangesBrightnessButNotLevel() {
        for (type in NoiseType.entries) {
            val sounds = listOf(0, 25, 50, 75, 100).map { make(type, it) }
            assertEquals(sounds.map(::brightness).sorted(), sounds.map(::brightness))
            assertTrue(brightness(sounds.last()) > brightness(sounds.first()) * 1.5)
            for (s in sounds) assertTrue("$type", abs(20 * log10(rms(s) / rms(sounds[2]))) < 1.0)
            for (s in sounds) assertTrue("$type clips", s.count { abs(it.toInt()) >= Short.MAX_VALUE - 1 } < s.size / 1000)
        }
    }
    @Test fun fadeFallsSmoothlyToSilence() {
        assertEquals(1.0, fadeGain(300_000, 300_000), 0.0)
        assertEquals(0.25, fadeGain(150_000, 300_000), 1e-9)
        assertEquals(0.0, fadeGain(0, 300_000), 0.0)
        assertEquals(0.0, fadeGain(-50, 300_000), 0.0)
        assertEquals(1.0, fadeGain(10, 0), 0.0)
        assertEquals(0.0, rms(make(NoiseType.BROWN, 50, 0.0)), 0.0)
    }
    @Test fun gainGlidesWithoutJumps() {
        val g = NoiseGenerator(7); val a = ShortArray(2400); val b = ShortArray(2400)
        g.fill(a, NoiseType.BROWN, 50, 1.0); g.fill(b, NoiseType.BROWN, 50, 0.0)
        assertTrue(abs(b.first() - a.last()) < 2000)
        assertTrue(abs(b.last().toInt()) < 50)
    }
    @Test fun scheduleFindsNextStart() {
        val s = NoiseSchedule(on = true, days = setOf(1, 2, 3, 4, 5))
        assertEquals(at("2026-12-29T22:00:00-05:00"), s.nextStart(at("2026-12-29T21:59:00-05:00")))
        assertEquals(at("2027-01-04T22:00:00-05:00"), s.nextStart(at("2027-01-01T22:00:00-05:00")))
        assertNull(s.copy(days = emptySet()).nextStart(at("2026-12-29T12:00:00-05:00")))
    }
    @Test fun endIsNextMorning() =
        assertEquals(at("2026-12-30T07:00:00-05:00"), nextClockTime(420, at("2026-12-29T22:00:00-05:00")))
}
