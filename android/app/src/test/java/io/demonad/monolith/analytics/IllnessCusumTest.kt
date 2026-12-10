package io.demonad.monolith.analytics

import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IllnessCusumTest {
    private val today = LocalDate.parse("2026-03-01")

    /** 45 days oldest-first; [rhrShift]/[hrvScale] applied to the last [shiftDays] days. */
    private fun series(rhrShift: Double = 0.0, hrvScale: Double = 1.0, shiftDays: Int = 0) =
        (44 downTo 0).map { back ->
            val wobble = if (back % 2 == 0) 1.0 else -1.0
            val shifted = back < shiftDays
            IllnessCusum.Day(
                today.minusDays(back.toLong()).toString(),
                55.0 + wobble + if (shifted) rhrShift else 0.0,
                (60.0 + 3 * wobble) * if (shifted) hrvScale else 1.0,
            )
        }

    @Test fun pageRecursionFloorsAtZeroAndSkipsGaps() {
        assertEquals(0.0, IllnessCusum.cusum(listOf(-3.0, 0.2, null)), 1e-12)
        assertEquals(1.5, IllnessCusum.cusum(listOf(1.0, null, 1.5)), 1e-12)
        assertEquals(2.0, IllnessCusum.cusum(listOf(1.5, -0.5, 2.5)), 1e-12)
    }

    @Test fun steadyBaselineDoesNotFlag() {
        val v = IllnessCusum.evaluate(series(), today.toString()) as MetricEnvelope.Value
        assertFalse(v.value.flagged)
        assertEquals(MetricEnvelope.Status.TRUSTED, v.status)
    }

    @Test fun subThresholdRhrCreepAccumulatesToAFlag() {
        // +1.5 bpm for 8 days: about 1 robust SD, below any single-day threshold.
        val v = IllnessCusum.evaluate(series(rhrShift = 1.5, shiftDays = 8), today.toString()) as MetricEnvelope.Value
        assertTrue(v.value.flagged)
        assertEquals(listOf("rhr"), v.value.flaggedBy)
    }

    @Test fun hrvDropFlagsOnTheHrvArm() {
        val v = IllnessCusum.evaluate(series(hrvScale = 0.9, shiftDays = 8), today.toString()) as MetricEnvelope.Value
        assertTrue("hrv" in v.value.flaggedBy)
    }

    @Test fun abstainsOnShortBaselineAndThinMonitoring() {
        val short = series().takeLast(20)
        assertEquals("need_baseline:have=6,need=14",
            (IllnessCusum.evaluate(short, today.toString()) as MetricEnvelope.Abstain).reason.wire)
        val thin = series().filter { LocalDate.parse(it.day) < today.minusDays(8) }
        assertEquals("thin_coverage", (IllnessCusum.evaluate(thin, today.toString()) as MetricEnvelope.Abstain).reason.wire)
    }
}
