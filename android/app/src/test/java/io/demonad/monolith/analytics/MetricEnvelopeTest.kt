package io.demonad.monolith.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MetricEnvelopeTest {
    private val method = "personal-banister-load/v1"

    @Test
    fun belowNeedAbstainsAndNeverComputes() {
        for (have in 0..2) {
            var called = false
            val e = MetricEnvelope.gateOnBaseline(method, have = have, need = 3, trustedAt = 7) { called = true; 1.0 }
            assertFalse("compute must not run at have=$have", called)
            assertTrue(e is MetricEnvelope.Abstain)
            assertEquals("need_baseline:have=$have,need=3", (e as MetricEnvelope.Abstain).reason.wire)
            assertNull(e.valueOrNull<Double>())
        }
    }

    @Test
    fun calibratingThenTrusted() {
        for (have in 3..6) {
            val e = MetricEnvelope.gateOnBaseline(method, have, need = 3, trustedAt = 7) { have * 2.0 }
            e as MetricEnvelope.Value
            assertEquals(MetricEnvelope.Status.CALIBRATING, e.status)
            assertEquals(have * 2.0, e.value, 0.0)
        }
        for (have in listOf(7, 8, 28)) {
            val e = MetricEnvelope.gateOnBaseline(method, have, need = 3, trustedAt = 7) { 0.5 }
            assertEquals(MetricEnvelope.Status.TRUSTED, (e as MetricEnvelope.Value).status)
        }
    }

    @Test
    fun reasonWireRoundTrips() {
        val cases = listOf(
            AbstainReason.needBaseline(2, 3),
            AbstainReason.JITTER_REJECTED,
            AbstainReason.OFF_WRIST,
            AbstainReason.STALE_STREAM,
            AbstainReason.MISSING_HR_OR_ACCEL,
            AbstainReason.THIN_COVERAGE,
            AbstainReason.WARMUP,
        )
        for (r in cases) assertEquals(r, AbstainReason.parse(r.wire))
        assertEquals(
            listOf("need_baseline:have=2,need=3", "jitter_rejected", "off_wrist", "stale_stream",
                "missing_hr_or_accel", "thin_coverage", "warmup"),
            cases.map { it.wire },
        )
    }

    @Test
    fun malformedReasonsAreRejected() {
        for (bad in listOf("", "Need", "need baseline", "need:", "need:have", "need:=3", "need:have=", "need:a=1,,b=2"))
            assertNull("'$bad' should not parse", AbstainReason.parse(bad))
        expectFailure { AbstainReason("x", listOf("k" to "a,b")) }
        expectFailure { AbstainReason("x", listOf("k" to "a b")) }
    }

    @Test
    fun valueValidatesMethodAndConfidence() {
        expectFailure { MetricEnvelope.Value(1, "Bad Method") }
        expectFailure { MetricEnvelope.Value(1, method, confidence = 1.01) }
        expectFailure { MetricEnvelope.Value(1, method, confidence = -0.01) }
        expectFailure { MetricEnvelope.Value(1, method, confidence = Double.NaN) }
        MetricEnvelope.Value(1, method, confidence = 0.60)
        MetricEnvelope.Value(1, "causal-alarm-stager")
    }

    @Test
    fun mapKeepsMetadataAndPassesAbstainThrough() {
        val ev = listOf(Evidence("netTrimp", 42.0))
        val v = MetricEnvelope.Value(2.0, method, MetricEnvelope.Status.CALIBRATING, 0.5, ev)
        assertEquals(MetricEnvelope.Value("2.0", method, MetricEnvelope.Status.CALIBRATING, 0.5, ev), v.map { it.toString() })
        val a: MetricEnvelope<Double> = MetricEnvelope.Abstain(AbstainReason.WARMUP, method, ev)
        assertEquals(a, a.map { it * 2 })
    }

    @Test
    fun traceLinesAreStable() {
        val ev = listOf(Evidence("baselineDays", 5.0, "d"), Evidence("acf1", null, note = "no windows"))
        assertEquals(
            listOf(
                "personal-banister-load/v1 value=63.5 status=calibrating confidence=0.6",
                "personal-banister-load/v1 evidence baselineDays=5.0 d",
                "personal-banister-load/v1 evidence acf1=n/a (no windows)",
            ),
            MetricEnvelope.Value(63.5, method, MetricEnvelope.Status.CALIBRATING, 0.6, ev).traceLines(),
        )
        assertEquals(
            listOf("personal-banister-load/v1 abstain=need_baseline:have=1,need=3"),
            MetricEnvelope.Abstain(AbstainReason.needBaseline(1, 3), method).traceLines(),
        )
    }

    private fun expectFailure(block: () -> Unit) {
        try {
            block()
        } catch (_: IllegalArgumentException) {
            return
        }
        fail("expected IllegalArgumentException")
    }
}
