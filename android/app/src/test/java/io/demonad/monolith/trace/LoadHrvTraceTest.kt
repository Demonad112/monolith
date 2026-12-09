package io.demonad.monolith.trace

import com.noop.analytics.ReadinessEngine
import com.noop.analytics.StrainScorer
import com.noop.data.DailyMetric
import com.noop.data.HrSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale
import kotlin.math.sin

/**
 * Pins the Load and HRV traces to what the scores were computed from: the Effort value is
 * StrainScorer.strain's own, the parsed funnel matches it, the ACWR is ReadinessEngine's, and the HRV
 * steps land on ReadinessEngine's HRV flag and evidence for every day of a varied history.
 */
class LoadHrvTraceTest {
    private val start = LocalDate.parse("2026-10-01")

    private fun history(): List<DailyMetric> = (0 until 60).map { i ->
        DailyMetric(
            deviceId = "w", day = start.plusDays(i.toLong()).toString(),
            avgHrv = 55.0 + 9.0 * sin(i / 3.0) - (if (i in 52..55) 22.0 else 0.0) + (if (i % 11 == 0) 30.0 else 0.0),
            restingHr = 52, strain = 40.0 + 6.0 * sin(i / 2.0) + (if (i >= 46) (i - 45) * 3.0 else 0.0),
        )
    }

    /** About an hour of 1 Hz heart rate with a hard middle third. */
    private fun hr(n: Int = 3600): List<HrSample> = (0 until n).map { i ->
        val bpm = if (i in n / 3 until 2 * n / 3) 150 + (i % 20) else 70 + (i % 9)
        HrSample(deviceId = "w", ts = 1_790_000_000L + i, bpm = bpm)
    }

    private fun r1(x: Double) = String.format(Locale.US, "%.1f", x).toDouble()

    @Test fun `effort is the scorer's own value and the funnel reads it back`() {
        for (method in StrainScorer.Method.entries) {
            val samples = hr()
            val plain = StrainScorer.strain(samples, maxHR = 190.0, restingHR = 55.0, method = method, sex = "female")
            val (value, line) = LoadHrvTrace.effort(samples, 190.0, 55.0, method, "female", "2026-11-29")
            assertEquals(plain, value)
            val f = LoadHrvTrace.parseFunnel(line!!)!!
            assertEquals(samples.size, f.hrSamples)
            assertTrue(f.enough)
            assertTrue(f.hrMaxProvided)
            assertEquals(190.0, f.hrMax, 0.0)
            assertEquals(55.0, f.restingHr, 0.0)
            assertEquals(135.0, f.reserve, 0.0)
            assertEquals(method.name.lowercase(), f.method)
            assertEquals(r1(value!!), f.effort!!, 0.0)
            val zones = f.zoneMinutes!!
            assertEquals(6, zones.size)
            // Credited minutes: one per sample at 1 Hz, rounded per bucket.
            assertEquals(samples.size / 60.0, zones.sum(), 0.3)
        }
    }

    @Test fun `a refused day has no score and no zones, not zeros`() {
        val (value, line) = LoadHrvTrace.effort(hr(10), null, 60.0, StrainScorer.Method.EDWARDS, "male", "d")
        assertNull(value)
        val f = LoadHrvTrace.parseFunnel(line!!)!!
        assertFalse(f.enough)
        assertFalse(f.hrMaxProvided)
        assertNull(f.effort)
        assertNull(f.trimp)
        assertNull(f.zoneMinutes)
    }

    @Test fun `load uses the live funnel only when it is the number shown`() {
        val days = history()
        val day = days.last().day
        val live = LoadHrvTrace.effort(hr(), 190.0, 52.0, StrainScorer.Method.EDWARDS, "male", day)
        val recomputed = 12.5 to "effort score day=$day hr=900 enough=true hrMax=190.0(provided) rhr=52.0 reserve=138.0 method=edwards trimp=3.0 strain=12.5 zones=n/a"

        val shownLive = LoadHrvTrace.load(days, day, live.first, live, recomputed)
        assertEquals(EffortSource.LIVE_TODAY, shownLive.source)
        assertEquals(live.first, shownLive.effort)

        // The stored value won effectiveEffort's max, so the live funnel is not what the ring shows.
        val shownStored = LoadHrvTrace.load(days, day, (live.first ?: 0.0) + 5.0, live, recomputed)
        assertEquals(EffortSource.DAY_RECOMPUTE, shownStored.source)
        assertEquals(12.5, shownStored.effort!!, 0.0)
        assertNull(shownStored.funnel!!.zoneMinutes)

        val nothing = LoadHrvTrace.load(days, day, null, null, null)
        assertNull(nothing.source)
        assertNull(nothing.funnel)
    }

    @Test fun `load ratio is the engine's as of the day`() {
        val days = history()
        for (i in listOf(20, 40, 59)) {
            val day = days[i].day
            val t = LoadHrvTrace.load(days, day, null, null, null)
            val r = ReadinessEngine.evaluate(days, today = day)
            assertEquals(r.acwr, t.acwr)
            val ev = r.signals.first { it.key == "acwr" }.evidence as ReadinessEngine.Evidence.TrainingLoad
            assertEquals(ev.acute, t.acute)
            assertEquals(ev.chronic, t.chronic)
            assertNotNull(t.acwrBand)
        }
    }

    @Test fun `hrv steps land on the engine's HRV flag and evidence every day`() {
        val days = history()
        val flags = mutableSetOf<ReadinessEngine.Flag>()
        var calibrating = 0
        for (row in days) {
            val t = LoadHrvTrace.hrv(days, row.day)
            val signal = ReadinessEngine.evaluate(days, today = row.day).signals.firstOrNull { it.key == "hrv" }
            if (signal == null) {
                assertNull(row.day, t.z)
                calibrating++
                continue
            }
            assertEquals(row.day, signal.flag, t.flag)
            val ev = signal.evidence as ReadinessEngine.Evidence.MetricVsBaseline
            assertEquals(row.day, ev.value, t.value!!, 0.0)
            assertEquals(row.day, ev.baseline, t.baselineMs!!, 0.0)
            flags.add(t.flag!!)
        }
        assertEquals(HRV_MIN_BASELINE, calibrating)
        assertTrue("fixture must reach several flags: $flags", flags.size >= 3)
    }
}
