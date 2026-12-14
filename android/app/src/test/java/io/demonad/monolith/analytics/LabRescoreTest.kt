package io.demonad.monolith.analytics

import com.noop.analytics.AnalyticsEngine
import com.noop.analytics.DetectedSleep
import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.SleepStager
import com.noop.analytics.StageSegment
import com.noop.analytics.StrainScorer
import com.noop.analytics.UserProfile
import com.noop.data.GravitySample
import com.noop.data.HrSample
import com.noop.data.RrInterval
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * G1: the B2 cleaner and the B1 Banister hook are part of the per-pass [HrvAnalyzer.NightlyHrvMode]
 * snapshot, so a Lab flip keys the day cache and the analysis watermark, and analyzeDay scores with the
 * snapshot rather than whatever global is installed mid-pass.
 */
class LabRescoreTest {
    @After fun reset() {
        HrvAnalyzer.nightlyHook = null
        HrvAnalyzer.windowCleaner = null
        StrainScorer.dailyBanisterHook = null
    }

    private val cleaner = HrvAnalyzer.RrWindowCleaner { _, rr -> HrvAnalyzer.WindowRmssd(rr.size, 99.0) }

    private val banister = object : StrainScorer.BanisterDailyHook {
        override fun trimp(
            hr: List<HrSample>, restingHR: Double, hrReserve: Double, durations: List<Double>,
            c: StrainScorer.BanisterCoefficients,
        ): Double? = null
    }

    private val throwingBanister = object : StrainScorer.BanisterDailyHook {
        override fun trimp(
            hr: List<HrSample>, restingHR: Double, hrReserve: Double, durations: List<Double>,
            c: StrainScorer.BanisterCoefficients,
        ): Double? = error("global hook must not be read when the pass snapshot is null")

        override fun observeDay(day: String, dayHr: List<HrSample>, sleepWindows: List<LongRange>, restingHR: Double, maxHR: Double) =
            error("global hook must not be read when the pass snapshot is null")
    }

    @Test fun allOffKeyAndWatermarkAreByteIdentical() {
        assertEquals("whole", HrvAnalyzer.NightlyHrvMode(false, null).cacheKey)
        assertEquals("deep", HrvAnalyzer.NightlyHrvMode(true, null).cacheKey)
        assertEquals("sws", HrvAnalyzer.NightlyHrvMode(false, HrvSws.Hook()).cacheKey)
        assertEquals("fp|nightly-hrv-v2:whole", HrvAnalyzer.NightlyHrvMode(false, null, null, null).watermark("fp"))
        assertEquals(
            HrvAnalyzer.NightlyHrvMode(false, null),
            HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS),
        )
    }

    @Test fun eachToggleFlipsKeyAndWatermark() {
        val off = HrvAnalyzer.NightlyHrvMode(false, null)
        val rr = off.copy(rrCleaner = cleaner)
        val pql = off.copy(banisterHook = banister)
        val both = rr.copy(banisterHook = banister)
        val keys = listOf(off, rr, pql, both).map { it.cacheKey }
        assertEquals(listOf("whole", "whole+lipponen", "whole+pql", "whole+lipponen+pql"), keys)
        assertNotEquals(off.watermark("fp"), rr.watermark("fp"))
        assertNotEquals(off.watermark("fp"), pql.watermark("fp"))
        assertEquals("deep+lipponen", HrvAnalyzer.NightlyHrvMode(true, null, cleaner).cacheKey)
    }

    @Test fun currentSnapshotsGlobalsAndCountsBanisterOnlyUnderBanister() {
        HrvAnalyzer.windowCleaner = cleaner
        StrainScorer.dailyBanisterHook = banister
        val edwards = HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS)
        assertSame(cleaner, edwards.rrCleaner)
        assertNull(edwards.banisterHook)
        assertEquals("whole+lipponen", edwards.cacheKey)
        val bann = HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.BANISTER)
        assertSame(banister, bann.banisterHook)
        assertEquals("whole+lipponen+pql", bann.cacheKey)
    }

    // ---- through analyzeDay: the snapshot, not the global, scores the day ----

    private val profile = UserProfile(weightKg = 75.0, heightCm = 178.0, age = 30.0, sex = "male")
    private val day = "2026-07-27"
    private val dayStart = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toEpochSecond()
    private val start = dayStart - 4 * 3600
    private val end = start + 360 * 60
    private val deepEnd = start + 120 * 60

    private fun hr() = (start until end step 30).map { HrSample("t", it, 52 + ((it / 300) % 4).toInt()) }

    private fun rr() = (start until end).map {
        val swing = if (it < deepEnd) 10 else 20
        RrInterval("t", it, if ((it - start) % 2 == 0L) 1000 - swing else 1000 + swing)
    }

    private fun analyze(
        cleaner: HrvAnalyzer.RrWindowCleaner?,
        hook: StrainScorer.BanisterDailyHook? = null,
        method: StrainScorer.Method = StrainScorer.Method.EDWARDS,
    ) = AnalyticsEngine.analyzeDay(
        day = day, hr = hr(), rr = rr(), profile = profile,
        providedSleep = listOf(
            DetectedSleep(
                start, end, 0.9,
                listOf(StageSegment(start, deepEnd, "deep"), StageSegment(deepEnd, end, "light")),
                restingHR = null, avgHRV = null,
            ),
        ),
        effortMethod = method,
        rrWindowCleaner = cleaner,
        dailyBanisterHook = hook,
    ).daily

    @Test fun analyzeDayUsesThePassCleanerNotTheGlobal() {
        val default = analyze(null).avgHrv!!
        assertEquals(PINNED_DEFAULT_BITS, default.toBits())
        HrvAnalyzer.windowCleaner = cleaner
        assertEquals(default.toBits(), analyze(null).avgHrv!!.toBits())
        HrvAnalyzer.windowCleaner = null
        assertEquals(99.0, analyze(cleaner).avgHrv!!, 1e-9)
    }

    @Test fun analyzeDayUsesThePassBanisterHookNotTheGlobal() {
        val default = analyze(null, null, StrainScorer.Method.BANISTER).strain
        StrainScorer.dailyBanisterHook = throwingBanister
        assertEquals(default, analyze(null, null, StrainScorer.Method.BANISTER).strain)
    }

    @Test fun detectSleepMemoReKeysOnTheCleaner() {
        // 22:00 -> 06:00 still night, low HR, R-R alternating 980/1020 ms (default RMSSD 40 ms).
        val s0 = 1_749_513_600L - 2 * 3_600L
        val dur = 8 * 3_600
        val hr = (0 until dur).map { HrSample("t", s0 + it, 50) }
        val grav = (0 until dur).map { GravitySample("t", s0 + it, 0.0, 0.0, 1.0) }
        val rr = (0 until dur).map { RrInterval("t", s0 + it, if (it % 2 == 0) 980 else 1020) }
        val plain = SleepStager.detectSleep(hr = hr, rr = rr, gravity = grav, rrCleaner = null)
        val cleaned = SleepStager.detectSleep(hr = hr, rr = rr, gravity = grav, rrCleaner = cleaner)
        assertEquals(99.0, cleaned.single().avgHRV!!, 1e-9)
        assertNotEquals(plain.single().avgHRV, cleaned.single().avgHRV)
        assertEquals(plain, SleepStager.detectSleep(hr = hr, rr = rr, gravity = grav, rrCleaner = null))
    }

    private companion object {
        /** Same fixture and value as [HrvSwsTest]'s pinned whole-night default. */
        const val PINNED_DEFAULT_BITS = 4629888066921343659L
    }
}
