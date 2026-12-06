package com.edge.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsEngineTest {

    @Test
    fun ectopicFilterRejectsOutOfRangeAndSpikeArtifacts() {
        val raw = listOf(800.0, 810.0, 805.0, 1450.0, 815.0, 800.0, 120.0, 810.0)
        val cleaned = HrvAnalyzer.filterEctopicBeats(raw)
        assertEquals(6, cleaned.size)
        assertTrue(cleaned.none { it == 1450.0 || it == 120.0 })
    }

    @Test
    fun rmssdAndBaselineZScoreComputeDeterministically() {
        val rr = listOf(800.0, 840.0, 800.0, 840.0, 800.0, 840.0)
        val rmssd = HrvAnalyzer.computeRmssdMs(rr)
        assertNotNull(rmssd)
        assertEquals(40.0, rmssd!!, 0.01)

        val trailing60 = List(60) { 60.0 + (it % 5) * 2.0 }
        val trailing7 = List(7) { 62.0 + (it % 3) * 2.0 }
        val baseline = HrvAnalyzer.computeBaseline(85.0, trailing60, trailing7)
        assertTrue("Higher HRV than baseline must yield positive z-score", baseline.zScore > 1.0)
        assertTrue("7d CV% should be positive", baseline.cv7dPercent > 0.0)
        assertEquals("HRV Z-Score & 7d CV%", baseline.trace.metric)
    }

    @Test
    fun acwrDetectsSweetSpotAndOverreaching() {
        val steady = List(28) { 100.0 }
        val steadyRes = ReadinessEngine.computeAcwr(steady)!!
        assertEquals(AcwrZone.SWEET_SPOT, steadyRes.zone)
        assertEquals(1.0, steadyRes.acwr, 0.05)

        val spiked = List(24) { 60.0 } + List(4) { 240.0 }
        val spikeRes = ReadinessEngine.computeAcwr(spiked)!!
        assertEquals(AcwrZone.OVERREACHING, spikeRes.zone)
        assertTrue(spikeRes.acwr > 1.50)
    }

    @Test
    fun illnessAnomalyTriggersElevatedAndAlert() {
        val normal = ReadinessEngine.evaluateIllnessAnomaly(0.1, 0.2, 0.1, 0.3)
        assertEquals(IllnessRiskLevel.NORMAL, normal.level)

        val elevated = ReadinessEngine.evaluateIllnessAnomaly(0.7, 1.8, 0.4, -0.2)
        assertEquals(IllnessRiskLevel.ELEVATED, elevated.level)
        assertEquals(2, elevated.triggeredSignals.size)

        val alert = ReadinessEngine.evaluateIllnessAnomaly(0.9, 2.0, 1.9, -2.1)
        assertEquals(IllnessRiskLevel.ALERT, alert.level)
        assertEquals(4, alert.triggeredSignals.size)
    }

    @Test
    fun sleepCircadianConsistencyHandlesMidnightWraparound() {
        val baseDayMs = 1_700_000_000_000L - (1_700_000_000_000L % 86_400_000L)
        val nights = (0 until 10).map { d ->
            val offsetMin = if (d % 2 == 0) -10L else 10L
            val start = baseDayMs + d * 86_400_000L + offsetMin * 60_000L
            val end = start + 8L * 3_600_000L
            SleepNightInput(start, end, awakeMin = 20.0, lightMin = 240.0, swsMin = 110.0, remMin = 110.0, latencyMin = 12.0, disturbances = 1)
        }
        val res = SleepAnalytics.analyze(nights.last(), nights, baselineSleepNeedMin = 480.0, priorDayStrain = 14.0)
        assertTrue("20-min jitter across midnight should still score >95% consistency", res.circadianConsistencyPct > 95.0)
        assertEquals(460.0, res.totalSleepMin, 0.01)
    }

    @Test
    fun workoutDetectorFindsSustainedSessionAndHrr60() {
        val t0 = 1_700_000_000_000L
        val samples = mutableListOf<HrSamplePoint>()
        for (min in 0..15) {
            samples.add(HrSamplePoint(t0 + min * 60_000L, 165))
        }
        samples.add(HrSamplePoint(t0 + 16 * 60_000L, 130))
        samples.add(HrSamplePoint(t0 + 17 * 60_000L, 112))

        val detected = WorkoutAnalytics.detectWorkouts(samples, rhrBpm = 50.0, hrMaxBpm = 190.0)
        assertEquals(1, detected.size)
        assertEquals(35, detected[0].hrRecovery60Bpm)
        assertEquals(53, detected[0].hrRecovery120Bpm)
        assertTrue(detected[0].trimp > 20.0)
        assertTrue(detected[0].strainScore > 3.0)
    }
}
