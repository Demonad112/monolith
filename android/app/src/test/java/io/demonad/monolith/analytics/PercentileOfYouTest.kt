package io.demonad.monolith.analytics

import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PercentileOfYouTest {
    private val today = "2026-06-30"

    /** History day k back (1-based) carries [f](k); today carries [x]. */
    private fun values(n: Int, x: Double?, f: (Int) -> Double?): Map<String, Double?> {
        val t = LocalDate.parse(today)
        return (1..n).associate { t.minusDays(it.toLong()).toString() to f(it) } + (today to x)
    }

    private fun value(env: MetricEnvelope<PercentileOfYou.Rank>) = (env as MetricEnvelope.Value).value

    @Test fun midRankCountsTiesAsHalf() {
        assertEquals(50.0, PercentileOfYou.midRank(5.0, listOf(5.0, 5.0, 5.0)), 0.0)
        assertEquals(62.5, PercentileOfYou.midRank(3.0, listOf(1.0, 2.0, 3.0, 4.0)), 0.0)
        assertEquals(0.0, PercentileOfYou.midRank(0.0, listOf(1.0, 2.0)), 0.0)
        assertEquals(100.0, PercentileOfYou.midRank(9.0, listOf(1.0, 2.0)), 0.0)
    }

    @Test fun tracksWhereTodaySits() {
        // History 1..60; today at 15.5 is above 15 of 60 days, at 45.5 above 45.
        assertEquals(25.0, value(PercentileOfYou.evaluate(values(60, 15.5) { it.toDouble() }, today)).percentile, 1e-9)
        assertEquals(75.0, value(PercentileOfYou.evaluate(values(60, 45.5) { it.toDouble() }, today)).percentile, 1e-9)
    }

    @Test fun usesOnlyTheWindowBeforeToday() {
        // 120 history days: the 30 beyond the 90-day window are huge and must not count.
        val env = PercentileOfYou.evaluate(values(120, 50.0) { if (it > 90) 1e6 else 10.0 }, today)
        val r = value(env)
        assertEquals(90, r.days)
        assertEquals(100.0, r.percentile, 0.0)
        assertTrue((env as MetricEnvelope.Value).status == MetricEnvelope.Status.TRUSTED)
    }

    @Test fun skipsMissingDaysAndCalibratesBelowSixty() {
        // 60 days, every other one empty: 30 history days, CALIBRATING.
        val env = PercentileOfYou.evaluate(values(60, 1.0) { if (it % 2 == 0) null else 2.0 }, today)
        assertEquals(30, value(env).days)
        assertEquals(MetricEnvelope.Status.CALIBRATING, (env as MetricEnvelope.Value).status)
    }

    @Test fun abstainsOnThinHistoryOrNoValueToday() {
        val thin = PercentileOfYou.evaluate(values(27, 1.0) { 1.0 }, today) as MetricEnvelope.Abstain
        assertEquals("need_baseline:have=27,need=28", thin.reason.wire)
        val none = PercentileOfYou.evaluate(values(40, null) { 1.0 }, today) as MetricEnvelope.Abstain
        assertEquals("missing_today", none.reason.wire)
        val nan = PercentileOfYou.evaluate(values(40, Double.NaN) { 1.0 }, today) as MetricEnvelope.Abstain
        assertEquals("missing_today", nan.reason.wire)
    }
}
