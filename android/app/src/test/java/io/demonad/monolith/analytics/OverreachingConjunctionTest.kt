package io.demonad.monolith.analytics

import io.demonad.monolith.analytics.OverreachingConjunction.State
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OverreachingConjunctionTest {
    private val today = LocalDate.parse("2026-03-01")

    /**
     * [n] days oldest-first. Baseline RHR 55 +/- 1 (robust SD about 1.48 bpm), load 10.
     * The last [spikeDays] days get load [spikeLoad]; the last [rhrDays] days get RHR + [rhrShift].
     */
    private fun series(
        n: Int = 40,
        spikeLoad: Double = 10.0, spikeDays: Int = 0,
        rhrShift: Double = 0.0, rhrDays: Int = 0,
    ) = (n - 1 downTo 0).map { back ->
        val wobble = if (back % 2 == 0) 1.0 else -1.0
        OverreachingConjunction.Day(
            today.minusDays(back.toLong()).toString(),
            55.0 + wobble + if (back < rhrDays) rhrShift else 0.0,
            if (back < spikeDays) spikeLoad else 10.0,
        )
    }

    private fun value(days: List<OverreachingConjunction.Day>) =
        OverreachingConjunction.evaluate(days, today.toString()) as MetricEnvelope.Value

    @Test fun steadyIsNeither() {
        val v = value(series())
        assertEquals(State.NEITHER, v.value.state)
        assertEquals(1.0, v.value.acwr, 1e-12)
        assertEquals(55.0, v.value.rhrBaseline, 1e-12)
        assertEquals(MetricEnvelope.Status.TRUSTED, v.status)
    }

    @Test fun loadSpikeAloneIsLoadOnly() {
        // 7 days at 20 in a 28-value window of otherwise 10: acute 20, chronic 12.5, ratio 1.6.
        val v = value(series(spikeLoad = 20.0, spikeDays = 7))
        assertEquals(State.LOAD_ONLY, v.value.state)
        assertEquals(1.6, v.value.acwr, 1e-12)
        assertFalse(v.value.conjunction)
    }

    @Test fun raisedRhrAloneIsRhrOnly() {
        val v = value(series(rhrShift = 4.0, rhrDays = 4))
        assertEquals(State.RHR_ONLY, v.value.state)
        assertEquals(4, v.value.raisedNights)
    }

    @Test fun bothTogetherIsTheConjunction() {
        val v = value(series(spikeLoad = 20.0, spikeDays = 7, rhrShift = 4.0, rhrDays = 4))
        assertEquals(State.BOTH, v.value.state)
        assertTrue(v.value.conjunction)
    }

    @Test fun twoRaisedNightsAreNotEnough() {
        val v = value(series(spikeLoad = 20.0, spikeDays = 7, rhrShift = 4.0, rhrDays = 2))
        assertEquals(State.LOAD_ONLY, v.value.state)
        assertEquals(2, v.value.raisedNights)
    }

    @Test fun recentNightsNeverEnterTheirOwnBaseline() {
        // A large shift over the last 7 days leaves the baseline (days 7..34 back) at 55.
        val v = value(series(rhrShift = 20.0, rhrDays = 7))
        assertEquals(55.0, v.value.rhrBaseline, 1e-12)
    }

    @Test fun abstainsWithoutLoadHistory() {
        val days = series().map { it.copy(load = null) }
        val a = OverreachingConjunction.evaluate(days, today.toString()) as MetricEnvelope.Abstain
        assertEquals("need_baseline:signal=load", a.reason.wire)
    }

    @Test fun abstainsOnShortRhrBaseline() {
        val a = OverreachingConjunction.evaluate(series(n = 18), today.toString()) as MetricEnvelope.Abstain
        assertEquals("need_baseline:have=11,need=14", a.reason.wire)
    }

    @Test fun oldLoadSpikeCannotPairWithCurrentRaisedRhr() {
        val days = series(n = 49, rhrShift = 4.0, rhrDays = 4).map { day ->
            val age = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(day.day), today)
            day.copy(load = when (age) {
                in 0L..13L -> null
                in 14L..20L -> 20.0
                else -> 10.0
            })
        }
        val result = OverreachingConjunction.evaluate(days, today.toString()) as MetricEnvelope.Abstain
        assertEquals("thin_coverage:signal=load", result.reason.wire)
    }

    @Test fun recentObservationsDoNotBorrowAnAcuteSpikeFromOldData() {
        val days = series(rhrShift = 4.0, rhrDays = 4).map { day ->
            val age = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(day.day), today)
            day.copy(load = when (age) {
                in 4L..13L -> null
                in 14L..16L -> 40.0
                else -> 5.0
            })
        }
        assertEquals(State.RHR_ONLY, value(days).value.state)
    }

    @Test fun abstainsOnThinRecentNights() {
        val days = series().map { d ->
            if (LocalDate.parse(d.day) > today.minusDays(4) && d.day != today.toString()) d.copy(rhr = null) else d
        }
        val a = OverreachingConjunction.evaluate(days, today.toString()) as MetricEnvelope.Abstain
        assertEquals("thin_coverage", a.reason.wire)
    }

    @Test fun zeroRhrIsMissingNotLow() {
        val days = series().map { if (it.day == today.toString()) it.copy(rhr = 0.0) else it }
        val v = value(days)
        assertEquals(3, v.value.recentNights)
    }

    @Test fun calibratingBetweenNeedAndTrusted() {
        // 24 days: baseline days 7..23 back = 17 days, below the trusted 21.
        val v = value(series(n = 24))
        assertEquals(MetricEnvelope.Status.CALIBRATING, v.status)
    }
}
