package io.demonad.monolith.analytics

import io.demonad.monolith.analytics.SleepRegularity.Episode
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SleepRegularityTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.parse("2026-03-20")

    /** Sleep [startHour]..+8 h on each of the [n] days before today, start shifted by [jitterH](day index). */
    private fun nights(n: Int, startHour: Int = 0, jitterH: (Int) -> Int = { 0 }) = (1..n).map { back ->
        val s = today.minusDays(back.toLong()).atStartOfDay(zone).toEpochSecond() + (startHour + jitterH(back)) * 3600L
        Episode(s, s + 8 * 3600L)
    }

    private fun value(e: List<Episode>) = (SleepRegularity.evaluate(e, today, zone) as MetricEnvelope.Value).value

    @Test fun identicalDaysScoreSri100AndIs1() {
        val r = value(nights(14))
        assertEquals(100.0, r.sri, 1e-9)
        assertEquals(1.0, r.interdailyStability, 1e-9)
        assertEquals(0.0, r.l5, 1e-9)
        assertEquals(0, r.l5StartHour)
        assertEquals(1.0, r.m10, 1e-9)
        assertEquals(1.0, r.relativeAmplitude, 1e-9)
    }

    @Test fun sriMatchesTheHandCount() {
        // Alternate 00-08 and 04-12: each day pair disagrees on 480 of 1440 minutes (00-04 and 08-12).
        val r = value(nights(14) { if (it % 2 == 0) 4 else 0 })
        assertEquals(200.0 * (1440 - 480) / 1440 - 100, r.sri, 1e-9)
        assertTrue(r.interdailyStability < 1.0)
    }

    @Test fun moreJitterLowersSri() {
        val a = value(nights(14) { it % 2 })
        val b = value(nights(14) { 3 * (it % 2) })
        assertTrue(b.sri < a.sri)
    }

    @Test fun aDayWithoutSleepEndsTheWindow() {
        val e = nights(14).filterIndexed { i, _ -> i != 5 } // back = 6 missing
        assertEquals("need_baseline:have=5,need=7",
            (SleepRegularity.evaluate(e, today, zone) as MetricEnvelope.Abstain).reason.wire)
    }

    @Test fun isIvOnAKnownSeries() {
        val x = DoubleArray(48) { if (it % 24 < 12) 1.0 else 0.0 }
        val (isv, iv) = SleepRegularity.isIv(x)!!
        assertEquals(1.0, isv, 1e-12)
        // 3 transitions of size 1 over 47 diffs; total variance 48 * 0.25 = 12.
        assertEquals(48.0 * 3 / (47 * 12.0), iv, 1e-12)
    }
}
