package io.demonad.monolith.analytics

import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrsaTest {
    // Integer triangle wave, period 8: no two neighbours tie, so anchor picks never hinge on float rounding.
    private val pattern = intArrayOf(0, 1, 2, 1, 0, -1, -2, -1)
    private fun tri(amp: Double, n: Int = 3000) = List(n) { 1000.0 + amp * pattern[it % 8] }
    private fun chain(n: Int) = List(n) { it > 0 }
    private fun value(nn: List<Double>, contiguous: List<Boolean> = chain(nn.size)) =
        (Prsa.evaluate(nn, contiguous) as MetricEnvelope.Value).value
    private fun anchors(env: MetricEnvelope<*>) = env.evidence.first { it.name == "dc_anchors" }.value!!

    @Test fun definitionOnAHandWorkedSeries() {
        // Anchors at i=2 (1000 > 990): (1000 + 1010 - 990 - 1000) / 4 = 5; i=3: (1010 + 1020 - 1000 - 990) / 4 = 10;
        // i=4: (1020 + 1000 - 1010 - 1000) / 4 = 2.5. Three anchors, below NEED_ANCHORS, so it abstains.
        val nn = listOf(1000.0, 990.0, 1000.0, 1010.0, 1020.0, 1000.0)
        val env = Prsa.evaluate(nn, chain(nn.size))
        assertTrue(env is MetricEnvelope.Abstain)
        assertEquals(3.0, anchors(env), 0.0)
    }

    @Test fun tracksTheInjectedModulationNotAConstant() {
        // Expected values from a Python twin of the definition.
        val small = value(tri(10.0)); val large = value(tri(30.0))
        assertEquals(7.49833, small.dc, 1e-4)
        assertEquals(-7.5, small.ac, 1e-9)
        assertEquals(22.49499, large.dc, 1e-4)
        assertEquals(3.0, large.dc / small.dc, 1e-9)
        assertEquals(1497, large.anchors)
        assertEquals(MetricEnvelope.Status.TRUSTED, (Prsa.evaluate(tri(30.0), chain(3000)) as MetricEnvelope.Value).status)
    }

    @Test fun beatsChangingMoreThanFivePercentAreNotAnchors() {
        val jumpy = List(3000) { if (it % 2 == 0) 900.0 else 1000.0 } // 11 % steps
        assertTrue(Prsa.evaluate(jumpy, chain(jumpy.size)) is MetricEnvelope.Abstain)
    }

    @Test fun windowsNeverSpanABrokenSegment() {
        val nn = tri(20.0)
        val broken = value(nn, List(nn.size) { it > 0 && it % 8 != 3 })
        assertEquals(1122, broken.anchors)
        assertEquals(16.66667, broken.dc, 1e-4)
    }

    @Test fun flatSeriesAbstains() {
        assertEquals("thin_coverage", (Prsa.evaluate(List(3000) { 1000.0 }, chain(3000)) as MetricEnvelope.Abstain).reason.wire)
    }

    @Test fun fromBeatsMatchesTheCleanerWithoutGapsAndBreaksAtGaps() {
        val rr = tri(10.0, 2000)
        val ts = List(rr.size) { it.toLong() }
        assertEquals(Prsa.evaluate(RrArtifactClassifier.clean(rr)), Prsa.fromBeats(ts, rr))
        // A 10-minute dropout every 100 beats: no window may straddle one, so anchors must fall.
        val gapped = List(rr.size) { it.toLong() + (it / 100) * 600L }
        assertTrue(anchors(Prsa.fromBeats(gapped, rr)) < anchors(Prsa.fromBeats(ts, rr)))
    }
}
