package io.demonad.monolith.analytics

import com.noop.analytics.StrainScorer
import com.noop.data.HrSample
import io.demonad.monolith.trace.LoadHrvTrace
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PersonalQuietLoadTest {
    private val rhr = 50.0
    private val maxHr = 190.0
    private val reserve = maxHr - rhr
    private val day = "2026-11-20"
    private val dayStart = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toEpochSecond()
    private val sleep = listOf(dayStart until dayStart + 7 * 3600L)

    @After fun reset() { StrainScorer.dailyBanisterHook = null }

    private fun bpmAt(h: Double) = (rhr + h * reserve).toInt()

    /** 1 Hz day: asleep 00-07 near RHR, waking at [quiet] %HRR, [exMin] minutes at [exHrr] from 18:00. */
    private fun dayHr(quiet: Double = 0.15, exMin: Int = 60, exHrr: Double = 0.70): List<HrSample> =
        (0 until 86_400 step 5).map { s ->
            val ts = dayStart + s
            val bpm = when {
                s < 7 * 3600 -> rhr.toInt() + 2
                s >= 18 * 3600 && s < 18 * 3600 + exMin * 60 -> bpmAt(exHrr)
                else -> bpmAt(quiet)
            }
            HrSample("w", ts, bpm)
        }

    private class MapStore(val m: MutableMap<String, Double> = mutableMapOf()) : QuietHrrStore {
        override fun all() = m.toMap()
        override fun put(day: String, value: Double?) { if (value == null) m.remove(day) else m[day] = value }
    }

    private fun history(n: Int, v: Double = 0.12) =
        (1..n).associate { LocalDate.parse(day).minusDays(it.toLong()).toString() to v }

    @Test fun abstentionLadder() {
        for (n in 0..10) {
            val q = PersonalQuietLoad.personalQuiet(history(n), day)
            when {
                n < 3 -> assertEquals("need_baseline:have=$n,need=3", (q as MetricEnvelope.Abstain).reason.wire)
                n < 7 -> assertEquals(MetricEnvelope.Status.CALIBRATING, (q as MetricEnvelope.Value).status)
                else -> assertEquals(MetricEnvelope.Status.TRUSTED, (q as MetricEnvelope.Value).status)
            }
        }
        // Only the 28 days BEFORE the day count; the day itself and older days are ignored.
        val h = history(40) + (day to 0.9)
        val q = PersonalQuietLoad.personalQuiet(h, day) as MetricEnvelope.Value
        assertEquals(28.0, q.evidence.single().value!!, 0.0)
        assertEquals(0.12, q.value, 1e-12)
    }

    @Test fun dailyQuietExcludesSleepAndGates() {
        val q = PersonalQuietLoad.dailyQuietWakingHrr(dayHr(quiet = 0.15), rhr, maxHr, sleep)!!
        assertEquals((bpmAt(0.15) - rhr) / reserve, q, 1e-9)
        // Thin waking coverage abstains.
        assertNull(PersonalQuietLoad.dailyQuietWakingHrr(dayHr().take(2000), rhr, maxHr, emptyList()))
        // A "quiet" level at or above the exercise boundary is not quiet.
        assertNull(PersonalQuietLoad.dailyQuietWakingHrr(dayHr(quiet = 0.45), rhr, maxHr, sleep))
    }

    private fun net(hr: List<HrSample>, q: Double, sexF: Boolean = false) =
        PersonalQuietLoad.netTrimp(hr, rhr, reserve, StrainScorer.sampleDurationsMinutes(hr),
            StrainScorer.banisterCoefficients(sexF), q, sleep)

    @Test fun quietMinutesNeverReduceExercise() {
        val base = net(dayHr(quiet = 0.20), q = 0.12)
        val quieter = net(dayHr(quiet = 0.02), q = 0.12)
        assertEquals(base.exercise, quieter.exercise, 1e-9)
        assertEquals(0.0, quieter.living, 0.0)
        assertTrue(base.living > 0)
        assertTrue(quieter.exercise > 0)
    }

    @Test fun coefficientPairsAndMonotonicity() {
        val m = net(dayHr(), 0.12, sexF = false)
        val f = net(dayHr(), 0.12, sexF = true)
        assertTrue(m.net != f.net)
        var prev = -1.0
        for (ex in listOf(0.45, 0.55, 0.65, 0.75, 0.85)) {
            val n = net(dayHr(exHrr = ex), 0.12).net
            assertTrue("net rises with exercise intensity", n > prev); prev = n
        }
        // A higher personal q lowers the day (more of it is the cost of being alive).
        assertTrue(net(dayHr(), 0.15).net < net(dayHr(), 0.08).net)
    }

    @Test fun defaultArgsAreByteIdentical() {
        val hr = dayHr()
        for (method in StrainScorer.Method.values()) for (sex in listOf("male", "female")) {
            val plain = StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, method = method, sex = sex)
            val nullHook = StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, method = method, sex = sex, banisterHook = null)
            val abstaining = object : StrainScorer.BanisterDailyHook {
                override fun trimp(hr: List<HrSample>, restingHR: Double, hrReserve: Double, durations: List<Double>,
                                   c: StrainScorer.BanisterCoefficients): Double? = null
            }
            val abst = StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, method = method, sex = sex, banisterHook = abstaining)
            assertEquals(plain!!.toBits(), nullHook!!.toBits())
            assertEquals(plain.toBits(), abst!!.toBits())
        }
        // Pinned literals for the incumbent recipe (the null-hook path, so a later edit to the seam that moves them fails here).
        assertEquals(PINNED_BANISTER_MALE, StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr,
            method = StrainScorer.Method.BANISTER, sex = "male")!!, 0.0)
        assertEquals(PINNED_EDWARDS, StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr)!!, 0.0)
    }

    @Test fun hookAbstainsUntilBaselineThenScoresAndTracesTheSameCall() {
        val store = MapStore(history(2).toMutableMap())
        val hook = PersonalQuietHook(store, ZoneOffset.UTC)
        val hr = dayHr()
        hook.observeDay(day, hr, sleep, rhr, maxHr)
        val incumbent = StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, method = StrainScorer.Method.BANISTER)
        // 2 prior days: abstain, so upstream's recipe stands.
        assertEquals(incumbent, StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr,
            method = StrainScorer.Method.BANISTER, banisterHook = hook))
        store.m.putAll(history(8))
        StrainScorer.dailyBanisterHook = hook
        val (value, line) = LoadHrvTrace.effort(hr, maxHr, rhr, StrainScorer.Method.BANISTER, "male", day)
        val t = hook.traceFor(day)!!
        val expected = StrainScorer.trimpToStrain(t.net!!.net,
            StrainScorer.logMapDenominator(StrainScorer.Method.BANISTER, "male"))
        assertEquals(expected, value!!, 0.0)
        assertEquals(t.net!!.net, LoadHrvTrace.parseFunnel(line!!)!!.trimp!!, 0.05)
        assertTrue(value != incumbent)
        // The hook never touches Edwards.
        assertEquals(StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr),
            StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, banisterHook = hook))
    }

    @Test fun unknownSleepWindowsFallBackToIncumbent() {
        val hook = PersonalQuietHook(MapStore(history(10).toMutableMap()), ZoneOffset.UTC)
        val hr = dayHr()
        assertEquals(StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, method = StrainScorer.Method.BANISTER),
            StrainScorer.strain(hr, maxHR = maxHr, restingHR = rhr, method = StrainScorer.Method.BANISTER, banisterHook = hook))
        assertEquals("warmup", (hook.traceFor(day)!!.q as MetricEnvelope.Abstain).reason.wire)
    }

    private companion object {
        const val PINNED_BANISTER_MALE = 57.24
        const val PINNED_EDWARDS = 58.53
    }
}
