package io.demonad.monolith.analytics

import com.noop.analytics.AnalyticsEngine
import com.noop.analytics.DetectedSleep
import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.SleepStager
import com.noop.analytics.StageSegment
import com.noop.analytics.UserProfile
import com.noop.data.HrSample
import com.noop.data.RrInterval
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HrvSwsTest {
    @After fun reset() { HrvAnalyzer.nightlyHook = null }

    private fun w(stage: String, rmssd: Double?, i: Int = 0) =
        SleepStager.HrvWindow(startTs = 300L * i, stage = stage, cleanBeats = 300, rmssd = rmssd)

    private fun windows(sws: Int, other: Int, swsV: Double = 20.0, otherV: Double = 40.0) =
        List(sws) { w("deep", swsV, it) } + List(other) { w("light", otherV, sws + it) }

    @Test fun usesSwsWindowsWhenCoverageIsEnough() {
        val env = HrvSws.evaluate(windows(sws = 4, other = 20)) as MetricEnvelope.Value
        assertEquals(20.0, env.value.rmssd, 1e-12)
        assertEquals(HrvSws.Source.SWS, env.value.source)
        assertEquals(MetricEnvelope.Status.TRUSTED, env.status)
    }

    @Test fun fallsBackToPooledWholeNightWhenSwsIsThin() {
        val env = HrvSws.evaluate(windows(sws = 2, other = 10)) as MetricEnvelope.Value
        assertEquals((2 * 20.0 + 10 * 40.0) / 12, env.value.rmssd, 1e-12)
        assertEquals(HrvSws.Source.POOLED, env.value.source)
        assertEquals(MetricEnvelope.Status.CALIBRATING, env.status)
        assertEquals(HrvSws.Source.SWS, (HrvSws.evaluate(windows(3, 3)) as MetricEnvelope.Value).value.source)
    }

    @Test fun abstainsUnderMinimumWindowCount() {
        val env = HrvSws.evaluate(windows(sws = 3, other = 2)) as MetricEnvelope.Abstain
        assertEquals("thin_coverage:have=5,need=6", env.reason.wire)
        assertTrue(HrvSws.evaluate(emptyList()) is MetricEnvelope.Abstain)
        // Windows with no RMSSD never count toward coverage.
        val nulls = windows(sws = 3, other = 2) + List(10) { w("deep", null) }
        assertTrue(HrvSws.evaluate(nulls) is MetricEnvelope.Abstain)
        assertEquals(6, ((HrvSws.evaluate(windows(3, 3)) as MetricEnvelope.Value).value.windows))
    }

    @Test fun hookReturnsNullOnAbstainSoUpstreamStays() {
        assertNull(HrvSws.Hook().night(windows(1, 1)))
        assertEquals(20.0, HrvSws.Hook().night(windows(4, 4))!!.rmssd, 1e-12)
    }

    // ---- through the real seam ----

    private val profile = UserProfile(weightKg = 75.0, heightCm = 178.0, age = 30.0, sex = "male")
    private val day = "2026-07-27"
    private val dayStart = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toEpochSecond()
    private val start = dayStart - 4 * 3600
    private val end = start + 360 * 60
    private val deepEnd = start + 120 * 60

    private fun hr() = (start until end step 30).map { HrSample("t", it, 52 + ((it / 300) % 4).toInt()) }

    /** One beat per second, alternating around 1000 ms: window RMSSD = 2 * swing. Deep half swings 10, rest 20. */
    private fun rr(deepSwing: Int = 10) = (start until end).map {
        val swing = if (it < deepEnd) deepSwing else 20
        RrInterval("t", it, if ((it - start) % 2 == 0L) 1000 - swing else 1000 + swing)
    }

    private fun analyze() = AnalyticsEngine.analyzeDay(
        day = day, hr = hr(), rr = rr(), profile = profile,
        providedSleep = listOf(
            DetectedSleep(
                start, end, 0.9,
                listOf(StageSegment(start, deepEnd, "deep"), StageSegment(deepEnd, end, "light")),
                restingHR = null, avgHRV = null,
            ),
        ),
    ).daily.avgHrv

    @Test fun defaultPathIsByteIdentical() {
        assertNull(HrvAnalyzer.nightlyHook)
        val before = analyze()!!
        // Whole-night mean of 72 windows: 24 deep at 20 ms, 48 light at 40 ms.
        assertEquals(PINNED_DEFAULT_BITS, before.toBits())
        HrvAnalyzer.nightlyHook = HrvSws.Hook()
        val lab = analyze()!!
        assertEquals(20.0, lab, 1e-9)
        HrvAnalyzer.nightlyHook = null
        assertEquals(before.toBits(), analyze()!!.toBits())
    }

    @Test fun persistedWatermarkTracksEffectiveHrvModeWithUnchangedRawData() {
        val hook = HrvSws.Hook()
        val off = HrvAnalyzer.NightlyHrvMode(false, null)
        val on = HrvAnalyzer.NightlyHrvMode(false, hook)
        val deep = HrvAnalyzer.NightlyHrvMode(true, hook)
        assertTrue(off.watermark("same-raw-data") != on.watermark("same-raw-data"))
        assertEquals(off.watermark("same-raw-data"), HrvAnalyzer.NightlyHrvMode(false, null).watermark("same-raw-data"))
        assertEquals(HrvAnalyzer.NightlyHrvMode(true, null).cacheKey, deep.cacheKey)
        assertTrue(off.cacheKey != on.cacheKey)
    }

    private companion object {
        const val PINNED_DEFAULT_BITS = 4629888066921343659L
    }
}
