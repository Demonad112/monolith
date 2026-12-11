package io.demonad.monolith.analytics

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import kotlin.math.abs

/**
 * C3: deceleration capacity by phase-rectified signal averaging, from Bauer et al. (2006), Lancet 367.
 * Clean-room from the paper's definition:
 *
 * - anchors are beats longer than their predecessor (decelerations); a beat that differs from its
 *   predecessor by more than [MAX_CHANGE] is not an anchor (the paper's artifact rule);
 * - X(k) is the mean of RR(anchor + k) over all anchors, for k = -2..1;
 * - DC = (X(0) + X(1) - X(-1) - X(-2)) / 4. AC (acceleration capacity) mirrors it on shortening beats.
 *
 * Input is the B2 cleaned NN series ([RrArtifactClassifier.clean]): an anchor counts only when all four
 * beats of its window are clean and adjacent, so no window spans a dropped beat. [fromBeats] also breaks
 * the series where the stored beats have a time gap, which the cleaner cannot see. Pure Kotlin.
 */
object Prsa {
    const val METHOD = "bauer-prsa-dc/v1"
    const val MAX_CHANGE = 0.05
    const val NEED_ANCHORS = 200
    const val TRUSTED_ANCHORS = 1000

    /** Two stored beats further apart than this (seconds) are not adjacent: RR tops out near 2 s. */
    const val GAP_SEC = 3L

    data class Capacity(val dc: Double, val ac: Double, val anchors: Int)

    /** Mean of (X0 + X1 - X-1 - X-2)/4 over anchors picked by [pick]; null when none. */
    private fun capacity(nn: List<Double>, contiguous: List<Boolean>, pick: (Double, Double) -> Boolean): Pair<Double, Int>? {
        var sum = 0.0; var n = 0
        for (i in 2 until nn.size - 1) {
            if (!(contiguous[i - 1] && contiguous[i] && contiguous[i + 1])) continue
            val prev = nn[i - 1]; val cur = nn[i]
            if (!pick(cur, prev) || abs(cur - prev) > MAX_CHANGE * prev) continue
            sum += (nn[i] + nn[i + 1] - nn[i - 1] - nn[i - 2]) / 4.0
            n++
        }
        return if (n == 0) null else sum / n to n
    }

    /**
     * Stored beats ([tsSec] ascending, [rrMs] aligned) split at time gaps over [GAP_SEC], each segment
     * cleaned by B2 on its own, then joined with the joins marked non-contiguous.
     */
    fun fromBeats(tsSec: List<Long>, rrMs: List<Double>): MetricEnvelope<Capacity> =
        cleanAcrossGaps(tsSec, rrMs).let { (nn, contiguous) -> evaluate(nn, contiguous) }

    /** The gap split [fromBeats] uses, as (nn, contiguous); shared with C5 ([CvhrScreen.fromBeats]). */
    fun cleanAcrossGaps(tsSec: List<Long>, rrMs: List<Double>): Pair<List<Double>, List<Boolean>> {
        require(tsSec.size == rrMs.size) { "ts and rr must align" }
        val nn = ArrayList<Double>(rrMs.size)
        val contiguous = ArrayList<Boolean>(rrMs.size)
        var start = 0
        for (i in 1..rrMs.size) {
            if (i == rrMs.size || tsSec[i] - tsSec[i - 1] > GAP_SEC) {
                val c = RrArtifactClassifier.clean(rrMs.subList(start, i))
                nn.addAll(c.nn)
                // A segment's first beat already carries contiguous = false from the cleaner.
                contiguous.addAll(c.contiguous)
                start = i
            }
        }
        return nn to contiguous
    }

    fun evaluate(cleaned: RrArtifactClassifier.Cleaned): MetricEnvelope<Capacity> = evaluate(cleaned.nn, cleaned.contiguous)

    fun evaluate(nn: List<Double>, contiguous: List<Boolean>): MetricEnvelope<Capacity> {
        require(nn.size == contiguous.size) { "nn and contiguous must align" }
        val dc = capacity(nn, contiguous) { cur, prev -> cur > prev }
        val ac = capacity(nn, contiguous) { cur, prev -> cur < prev }
        val anchors = dc?.second ?: 0
        val ev = listOf(
            Evidence("beats", nn.size.toDouble(), "beats", "after B2 cleaning"),
            Evidence("dc_anchors", anchors.toDouble(), "anchors", "need $NEED_ANCHORS"),
            Evidence("ac", ac?.first, "ms", "acceleration capacity"),
        )
        if (dc == null || anchors < NEED_ANCHORS) return MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD, ev)
        val status = if (anchors >= TRUSTED_ANCHORS) MetricEnvelope.Status.TRUSTED else MetricEnvelope.Status.CALIBRATING
        return MetricEnvelope.Value(Capacity(dc.first, ac?.first ?: 0.0, anchors), METHOD, status, evidence = ev)
    }
}
