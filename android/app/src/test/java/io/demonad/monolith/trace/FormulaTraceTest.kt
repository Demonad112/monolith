package io.demonad.monolith.trace

import com.noop.analytics.BaselineState
import com.noop.analytics.BaselineStatus
import com.noop.analytics.IntelligenceEngine
import com.noop.analytics.ProfileBaselines
import com.noop.analytics.RecoveryScorer
import com.noop.analytics.RecoveryScorerTrace
import com.noop.analytics.RestScorer
import com.noop.data.DailyMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The FormulaTrace values must be the scorer's values exactly (plan Phase 5 acceptance). Readiness is
 * pinned to the engine's own recompute path; Restoration to the path that writes sleep_performance.
 */
class FormulaTraceTest {
    private val hrvB = BaselineState(52.0, 6.0, 21, 0, BaselineStatus.TRUSTED)
    private val rhrB = BaselineState(54.0, 2.5, 21, 0, BaselineStatus.TRUSTED)
    private val respB = BaselineState(14.5, 0.6, 21, 0, BaselineStatus.TRUSTED)
    private val respCalibrating = BaselineState(14.5, 0.6, 2, 0, BaselineStatus.CALIBRATING)

    private fun day(hrv: Double = 58.0, rhr: Int = 52, resp: Double? = 14.1, skin: Double? = null) = DailyMetric(
        deviceId = "my-whoop-noop", day = "2026-12-06", totalSleepMin = 432.0, efficiency = 0.91,
        deepMin = 82.0, remMin = 101.0, lightMin = 249.0, restingHr = rhr, avgHrv = hrv,
        respRateBpm = resp, skinTempDevC = skin,
    )

    @Test fun readinessEqualsTheEngineRecompute() {
        for ((hrv, rhr) in listOf(58.0 to 52, 41.0 to 60, 70.0 to 49, 52.0 to 54)) {
            for (resp in listOf(respB, respCalibrating, null)) {
                val d = day(hrv, rhr)
                // nightlySkinTempC = null leaves skinTempDevC null on the engine side too.
                val engine = IntelligenceEngine.recomputeRecoveryDaily(
                    d, null, ProfileBaselines(hrv = hrvB, restingHR = rhrB, resp = resp?.takeIf { it.usable }),
                ).recovery
                val traced = FormulaTrace.readiness(d, hrvB, rhrB, resp)
                assertNotNull(engine)
                assertEquals("hrv=$hrv rhr=$rhr resp=$resp", engine!!, traced.score!!, 0.0)
            }
        }
    }

    @Test fun readinessWithSkinTempEqualsTheScorer() {
        val d = day(skin = 0.42)
        val restQuality = RestScorer.restFromDaily(d)!! / 100.0
        val expected = RecoveryScorer.recovery(58.0, 52.0, 14.1, hrvB, rhrB, respB, restQuality, 0.42)
        assertEquals(expected!!, FormulaTrace.readiness(d, hrvB, rhrB, respB).score!!, 0.0)
    }

    @Test fun parsedFieldsReproduceTheScore() {
        val t = FormulaTrace.readiness(day(skin = -0.2), hrvB, rhrB, respB)
        assertEquals(listOf("hrv", "rhr", "resp", "sleepPerf", "skinTempDev"), t.terms.map { it.name })
        assertEquals(listOf("hrv", "rhr", "resp"), t.baselines.map { it.metric })
        assertTrue(t.dropped.isEmpty())
        // The parsed composite feeds the scorer's own logistic to the parsed score (2 dp trace rounding).
        val sumW = t.terms.sumOf { it.weight }
        assertEquals(t.totalWeight!!, sumW, 0.011)
        val z = t.terms.sumOf { it.contribution } / sumW
        assertEquals(t.compositeZ!!, z, 0.02)
        assertEquals(RecoveryScorerTrace.r2(t.score!!), RecoveryScorerTrace.r2(RecoveryScorer.logisticScore(t.compositeZ!!)), 1.0)
        assertEquals(RecoveryScorer.band(t.score!!), t.band)
    }

    @Test fun droppedTermsAreNamed() {
        val t = FormulaTrace.readiness(day(resp = null), hrvB, null, null)
        assertEquals(listOf("rhr", "resp", "skinTempDev"), t.dropped)
    }

    @Test fun missingInputHasNoScore() {
        val t = FormulaTrace.readiness(day().copy(avgHrv = null), hrvB, rhrB, respB)
        assertNull(t.score)
        assertEquals("missingInput", t.nilReason)
        val cold = FormulaTrace.readiness(day(), BaselineState(52.0, 6.0, 2, 0, BaselineStatus.CALIBRATING), rhrB, respB)
        assertNull(cold.score)
        assertEquals("hrvBaselineNotUsable", cold.nilReason)
    }

    @Test fun restorationEqualsThePersistedComposite() {
        for (deep in listOf(82.0, 12.0, 0.0, null)) {
            val d = day().copy(deepMin = deep)
            val t = FormulaTrace.restoration(d)
            assertEquals(RestScorer.restFromDaily(d)!!, t.composite!!, 0.0)
            assertEquals(listOf("dur", "eff", "restor", "consist"), t.parts.map { it.first })
            // The parsed sub-scores and weights rebuild the composite (2 dp rounding in the line).
            val rebuilt = t.parts.sumOf { (_, sw) -> sw.first * 100.0 * sw.second }
            assertEquals(t.composite!!, rebuilt, 0.6)
        }
    }

    @Test fun restorationWithoutSleepIsEmpty() {
        assertNull(FormulaTrace.restoration(day().copy(totalSleepMin = null)).composite)
    }
}
