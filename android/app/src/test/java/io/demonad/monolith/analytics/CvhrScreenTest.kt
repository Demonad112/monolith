package io.demonad.monolith.analytics

import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CvhrScreenTest {
    /** [hours] of 1000 ms beats with a 20 s, 10 % RR dip every [period] s (0 = none). */
    private fun series(period: Int, hours: Double = 3.0): List<Double> {
        var t = 0.0
        val nn = mutableListOf<Double>()
        while (t < hours * 3600) {
            val r = if (period > 0 && t % period < 20) 900.0 else 1000.0
            nn += r; t += r / 1000
        }
        return nn
    }

    private fun perHour(nn: List<Double>, contiguous: List<Boolean> = List(nn.size) { it > 0 }) =
        (CvhrScreen.evaluate(nn, contiguous) as MetricEnvelope.Value).value.perHour

    @Test fun recoversDifferentInjectedCycleRates() {
        assertEquals(60.0, perHour(series(60)), 1.0)
        assertEquals(90.0, perHour(series(40)), 1.0)
        assertEquals(0.0, perHour(series(0)), 0.0)
    }

    @Test fun isolatedDipsAreNotCycles() {
        assertEquals(0.0, perHour(series(200)), 0.0) // spacing beyond the 120 s band
    }

    @Test fun abstainsUnderTwoHoursOfCleanData() {
        val nn = series(60, hours = 1.5)
        assertEquals("thin_coverage", (CvhrScreen.evaluate(nn, List(nn.size) { it > 0 }) as MetricEnvelope.Abstain).reason.wire)
    }

    @Test fun shortSegmentsAreSkipped() {
        val nn = series(60)
        // Break every 200 beats: every segment is under 5 min, so nothing is analysed.
        assertTrue(CvhrScreen.evaluate(nn, List(nn.size) { it % 200 != 0 }) is MetricEnvelope.Abstain)
    }

    @Test fun resampleHoldsEachBeatForItsDuration() {
        val x = CvhrScreen.resample(listOf(1000.0, 2000.0, 1000.0))
        assertEquals(listOf(1000.0, 2000.0, 2000.0, 1000.0), x.toList())
    }

    /** Stored timestamps for [nn], with a [gapS]-second hole inserted before every [every]-th beat. */
    private fun stamps(nn: List<Double>, every: Int, gapS: Long): List<Long> {
        var t = 0.0; var shift = 0L
        return nn.mapIndexed { i, r -> if (i > 0 && i % every == 0) shift += gapS; t += r / 1000; t.toLong() + shift }
    }

    @Test fun fromBeatsMatchesEvaluateWithoutGaps() {
        val nn = series(60)
        val viaBeats = (CvhrScreen.fromBeats(stamps(nn, Int.MAX_VALUE, 0), nn) as MetricEnvelope.Value).value
        assertEquals(perHour(nn), viaBeats.perHour, 1e-9)
    }

    @Test fun fromBeatsBreaksAtStoredGaps() {
        // A 10-minute hole every 200 beats: every gap-free piece is under 5 min, so nothing is analysed,
        // even though the beat sums alone would close the holes into one long segment.
        val nn = series(60)
        assertTrue(CvhrScreen.fromBeats(stamps(nn, 200, 600), nn) is MetricEnvelope.Abstain)
    }
}
