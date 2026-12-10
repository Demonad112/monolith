package io.demonad.monolith.analytics

import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.SleepStager
import com.noop.data.RrInterval
import io.demonad.monolith.analytics.RrArtifactClassifier.Label
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class RrArtifactClassifierTest {
    @After fun reset() { HrvAnalyzer.windowCleaner = null }

    /** Sinus rhythm: RSA sinusoid of amplitude [a] ms at [f] cycles/beat plus small Gaussian noise. */
    private fun sinus(n: Int = 300, mean: Double = 1000.0, a: Double = 25.0, f: Double = 0.1, noise: Double = 2.0, seed: Int = 1): MutableList<Double> {
        val r = Random(seed)
        return MutableList(n) { mean + a * sin(2 * PI * f * it) + noise * gauss(r) }
    }

    private fun gauss(r: Random): Double {
        var s = 0.0; repeat(12) { s += r.nextDouble() }; return s - 6.0
    }

    @Test fun cleanSinusHasNoFalsePositives() {
        for (seed in 1..5) for (a in listOf(10.0, 25.0, 50.0)) {
            val labels = RrArtifactClassifier.classify(sinus(a = a, seed = seed))
            assertTrue("seed=$seed a=$a ${labels.withIndex().filter { it.value != Label.NORMAL }}", labels.all { it == Label.NORMAL })
        }
    }

    @Test fun injectedArtifactsAreClassified() {
        val ect = sinus(); ect[100] -= 250.0; ect[101] += 250.0
        assertEquals(Label.ECTOPIC, RrArtifactClassifier.classify(ect)[100])

        val missed = sinus(mean = 850.0); missed[150] = missed[150] + missed[151]; missed.removeAt(151)
        assertEquals(Label.MISSED, RrArtifactClassifier.classify(missed)[150])

        val extra = sinus(); val v = extra[200]; extra[200] = 0.35 * v; extra.add(201, 0.65 * v)
        assertEquals(Label.EXTRA, RrArtifactClassifier.classify(extra)[200])

        val c = RrArtifactClassifier.clean(missed)
        assertEquals(1, c.nMissed)
        assertEquals(300, c.nClean) // split back into two beats
    }

    @Test fun burstBecomesAGap() {
        val rr = sinus()
        val burst = listOf(420.0, 1700.0, 380.0, 1650.0, 450.0)
        for (k in burst.indices) rr[120 + k] = burst[k]
        val c = RrArtifactClassifier.clean(rr)
        assertTrue(c.nRuns >= 1)
        // No successive difference spans the burst: every kept diff is a sinus-sized step.
        assertTrue(RrArtifactClassifier.successiveDiffs(c).all { kotlin.math.abs(it) < 40.0 })
    }

    @Test fun whiteNoiseIsRejectedAndFastRsaIsExempt() {
        val r = Random(7)
        val noise = List(300) { 1000.0 + 30.0 * gauss(r) }
        val (envN, _, vN) = LipponenWindow.evaluate(noise)
        assertEquals(RmssdJitterGate.Verdict.REJECTED_JITTER, vN)
        assertEquals("jitter_rejected", (envN as MetricEnvelope.Abstain).reason.wire)

        // 0.25 Hz breathing at 45 bpm is 0.33 cycles/beat, which drives ACF1 to about -0.5 like jitter.
        val rsa = sinus(n = 225, mean = 1333.0, a = 40.0, f = 0.25 / 0.75, noise = 1.0)
        val (envR, _, vR) = LipponenWindow.evaluate(rsa)
        assertEquals(RmssdJitterGate.Verdict.EXEMPT_RSA, vR)
        assertTrue(envR is MetricEnvelope.Value)
        // Slow breathing is not even suspected.
        assertEquals(RmssdJitterGate.Verdict.PASS, LipponenWindow.evaluate(sinus()).verdict)
    }

    /** Sinusoid RMSSD is 2a sin(pi f) / sqrt 2. Recovered through artifacts, at several values. */
    @Test fun recoversMultipleInjectedRmssdValues() {
        for (a in listOf(8.0, 20.0, 35.0, 60.0)) {
            val f = 0.1
            val truth = 2 * a * sin(PI * f) / kotlin.math.sqrt(2.0)
            val rr = sinus(a = a, f = f, noise = 0.0)
            rr[60] -= 300.0; rr[61] += 300.0                 // ectopic pair
            rr[140] = rr[140] + rr[141]; rr.removeAt(141)    // missed beat
            val v = rr[220]; rr[220] = 0.3 * v; rr.add(221, 0.7 * v) // extra beat
            val got = (LipponenWindow.evaluate(rr).envelope as MetricEnvelope.Value).value
            assertEquals("a=$a", truth, got, truth * 0.05)
        }
    }

    @Test fun defaultCleanerIsByteIdentical() {
        val rr = sinus(n = 1200).mapIndexed { i, v -> RrInterval("w", 1_000_000L + i, v.toInt()) }
        val start = 1_000_000L; val end = start + 1200
        val before = SleepStager.sessionHrvWindows(start, end, rr, emptyList())
        val explicitNull = SleepStager.sessionHrvWindows(start, end, rr, emptyList(), cleaner = null)
        assertEquals(before, explicitNull)
        assertEquals(PINNED_WINDOWS, before.map { it.rmssd?.toBits() })

        HrvAnalyzer.windowCleaner = LipponenCleaner(ZoneOffset.UTC)
        val lab = SleepStager.sessionHrvWindows(start, end, rr, emptyList())
        assertEquals(before.size, lab.size)
        HrvAnalyzer.windowCleaner = null
        assertEquals(before, SleepStager.sessionHrvWindows(start, end, rr, emptyList()))
    }

    @Test fun thinWindowAbstains() {
        val env = LipponenWindow.evaluate(sinus(n = 12)).envelope
        assertEquals("thin_coverage", (env as MetricEnvelope.Abstain).reason.wire)
        assertNull(env.valueOrNullForTest())
    }

    private fun MetricEnvelope<Double>.valueOrNullForTest() = (this as? MetricEnvelope.Value)?.value

    private companion object {
        val PINNED_WINDOWS: List<Long?> = listOf(4622508128523807960, 4622472802992786959, 4622572550290931889, 4622567899097012656)
    }
}
