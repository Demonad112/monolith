package io.demonad.monolith.analytics

import com.noop.analytics.SleepStagerV2
import com.noop.data.GravitySample
import com.noop.data.HrSample
import com.noop.data.RrInterval
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class SleepStageBoundsTest {
    private val dev = "w"

    /** A varied synthetic night: cycling HR, RSA-modulated RR, motion bursts, and an HR dropout. */
    private fun night(seed: Int, hours: Int = 7): Triple<List<GravitySample>, List<HrSample>, List<RrInterval>> {
        val r = Random(seed)
        val start = 1_700_000_000L + seed * 86_400L
        val n = hours * 3600
        val grav = ArrayList<GravitySample>(); val hr = ArrayList<HrSample>(); val rr = ArrayList<RrInterval>()
        for (i in 0 until n) {
            val ts = start + i
            val cycle = sin(2 * PI * i / 5400.0)
            val moving = (i / 60) % (37 + seed) == 0
            grav.add(GravitySample(dev, ts, x = if (moving) r.nextDouble() else 0.01 * r.nextDouble(), y = 0.0, z = 1.0))
            if (i in (2 * 3600 + seed * 300) until (2 * 3600 + seed * 300 + 900)) continue // HR dropout
            val bpm = (55 + 6 * cycle + (if (moving) 15 else 0) + r.nextInt(-2, 3)).toInt()
            hr.add(HrSample(dev, ts, bpm))
            rr.add(RrInterval(dev, ts, (60000.0 / bpm + 40 * sin(2 * PI * i / 4.0) * (1 - cycle) / 2).toInt()))
        }
        return Triple(grav, hr, rr)
    }

    private fun start(seed: Int) = 1_700_000_000L + seed * 86_400L

    @Test fun posteriorsDoNotChangeStageSessionAndAgreeWithIt() {
        for (seed in 1..3) {
            val (g, h, rr) = night(seed)
            val s = start(seed); val e = s + 7 * 3600
            val before = SleepStagerV2.stageSession(s, e, g, h, rr, emptyList()).map { Triple(it.start, it.end, it.stage) }
            val post = SleepStagerV2.stageSessionPosteriors(s, e, g, h, rr)
            val after = SleepStagerV2.stageSession(s, e, g, h, rr, emptyList()).map { Triple(it.start, it.end, it.stage) }
            assertEquals(before, after)
            // The posteriors' Viterbi labels tile the night exactly as stageSession's segments do.
            for (p in post) {
                val seg = before.first { p.start >= it.first && p.start < it.second }
                assertEquals(seg.third, p.label)
            }
            for (p in post) assertEquals(1.0, p.posterior.values.sum(), 1e-9)
            if (seed == 1) assertEquals(PINNED_SEED1, before.hashCode())
        }
    }

    @Test fun invariantHoldsAndDurationsAddUp() {
        for (seed in 1..3) {
            val (g, h, rr) = night(seed)
            val s = start(seed); val e = s + 7 * 3600
            val post = SleepStagerV2.stageSessionPosteriors(s, e, g, h, rr)
            val b = SleepStageBounds.bounds(post)
            val dur = (e - s) / 60.0
            for ((stage, x) in b) {
                assertTrue("$stage $x", 0.0 <= x.lo && x.lo <= x.point + 1e-9 && x.point <= x.hi + 1e-9 && x.hi <= dur + 1e-9)
                assertTrue(x.expected in 0.0..dur)
            }
            assertEquals(dur, b.values.sumOf { it.point }, 1e-9)
            assertEquals(dur, b.values.sumOf { it.expected }, 1e-6)
            // The HR dropout is uncovered, so it widens every stage's upper bound.
            assertTrue(post.any { !it.covered })
        }
    }

    @Test fun abstentions() {
        val (g, h, rr) = night(1)
        val s = start(1); val e = s + 7 * 3600
        val post = SleepStagerV2.stageSessionPosteriors(s, e, g, h, rr)
        val stored = SleepStageBounds.bounds(post).mapValues { it.value.point }
        assertEquals("sleep_v2_off", (SleepStageBounds.evaluate(false, post, stored) as MetricEnvelope.Abstain).reason.wire)
        assertEquals("thin_coverage", (SleepStageBounds.evaluate(true, emptyList(), stored) as MetricEnvelope.Abstain).reason.wire)
        val edited = stored + ("deep" to (stored["deep"] ?: 0.0) + 15.0)
        assertEquals("stored_stages_differ", (SleepStageBounds.evaluate(true, post, edited) as MetricEnvelope.Abstain).reason.wire)
        assertTrue(SleepStageBounds.evaluate(true, post, stored) is MetricEnvelope.Value)
    }

    private companion object {
        const val PINNED_SEED1 = 1380210087 // captured from stageSession before the posteriors seam
    }
}
