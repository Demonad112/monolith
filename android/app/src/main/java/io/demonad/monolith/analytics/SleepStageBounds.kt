package io.demonad.monolith.analytics

import com.noop.analytics.SleepStagerV2
import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope

/**
 * B4 evidence bounds on stage minutes (display-only). Per stage s, from Sleep V2's own posteriors:
 * - lo = minutes of epochs whose Viterbi label is s with posterior(s) >= [SURE];
 * - hi = lo + every other epoch where posterior(s) >= [POSSIBLE], the label is s, or there was no HR;
 * - expected = sum of posterior(s) x epoch minutes; point = minutes labelled s.
 * Invariant: 0 <= lo <= point <= hi <= duration. An evidence bound, not a clinical confidence interval.
 */
object SleepStageBounds {
    const val METHOD = "sleep-stage-bounds/v1"
    const val SURE = 0.80
    const val POSSIBLE = 0.20
    val STAGES = listOf("deep", "rem", "light", "wake")

    data class Bound(val lo: Double, val point: Double, val hi: Double, val expected: Double)

    fun bounds(epochs: List<SleepStagerV2.EpochPosterior>): Map<String, Bound> = STAGES.associateWith { s ->
        var lo = 0.0; var point = 0.0; var hi = 0.0; var exp = 0.0
        for (e in epochs) {
            val min = (e.end - e.start) / 60.0
            val p = e.posterior[s] ?: 0.0
            exp += p * min
            if (e.label == s) point += min
            val sure = e.covered && e.label == s && p >= SURE
            if (sure) lo += min
            if (sure || e.label == s || !e.covered || p >= POSSIBLE) hi += min
        }
        Bound(lo, point, hi, exp)
    }

    /**
     * Bounds for the stored night, or an abstention: Sleep V2 off, no epochs, or the recomputed labels do not
     * reproduce the stored stage minutes (edited, imported or V1-staged night) to within [MATCH_MIN].
     */
    fun evaluate(
        v2Enabled: Boolean,
        epochs: List<SleepStagerV2.EpochPosterior>,
        storedStageMinutes: Map<String, Double>,
    ): MetricEnvelope<Map<String, Bound>> {
        if (!v2Enabled) return MetricEnvelope.Abstain(AbstainReason("sleep_v2_off"), METHOD)
        if (epochs.isEmpty()) return MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD)
        val b = bounds(epochs)
        val ev = STAGES.map { Evidence("${it}_expected", b.getValue(it).expected, "min") }
        val mismatch = STAGES.any { kotlin.math.abs(b.getValue(it).point - (storedStageMinutes[it] ?: 0.0)) > MATCH_MIN }
        if (mismatch) return MetricEnvelope.Abstain(AbstainReason("stored_stages_differ"), METHOD, ev)
        return MetricEnvelope.Value(b, METHOD, evidence = ev)
    }

    const val MATCH_MIN = 1.0
}
