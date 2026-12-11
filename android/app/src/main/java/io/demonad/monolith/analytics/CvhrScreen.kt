package io.demonad.monolith.analytics

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope

/**
 * C5: cyclic variation of heart rate (CVHR) screen, after the idea in Hayano et al. (2011), Eur Respir J
 * 37: sleep apnoea episodes drive a cycle of RR shortening (a heart-rate rise at each arousal) every 25 to
 * 120 s, and the hourly count of such cycles tracks the apnoea-hypopnoea index. Clean-room and simplified;
 * this is NOT the paper's ACAT implementation and has not been validated against polysomnography:
 *
 * 1. Each clean segment of the B2 NN series ([RrArtifactClassifier.clean]) is resampled to 1 Hz by
 *    step-hold; segments shorter than [MIN_SEGMENT_S] are skipped. [fromBeats] also breaks the series at
 *    stored time gaps ([Prsa.cleanAcrossGaps]), which the beat-sum resample would otherwise close up.
 * 2. Trend = centred moving average over [TREND_S] seconds.
 * 3. A dip is a run of seconds with RR below trend by at least [DEPTH_FRAC], lasting [MIN_DIP_S] to
 *    [MAX_DIP_S] seconds.
 * 4. A dip counts only inside a run of at least [MIN_RUN] dips whose successive centres are [MIN_CYCLE_S]
 *    to [MAX_CYCLE_S] apart; isolated dips (a single arousal, a position change) are not cycles.
 *
 * Output: counted dips per analysed hour. Lab toggle `monolith.lab.cvhrScreen`, default off; every surface
 * says "screen, not diagnosis". Pure Kotlin.
 */
object CvhrScreen {
    const val METHOD = "cvhr-screen/v1"
    const val MIN_SEGMENT_S = 300
    const val TREND_S = 61
    const val DEPTH_FRAC = 0.03
    const val MIN_DIP_S = 10
    const val MAX_DIP_S = 60
    const val MIN_CYCLE_S = 25
    const val MAX_CYCLE_S = 120
    const val MIN_RUN = 3
    const val NEED_HOURS = 2.0
    /** Hayano's reported cut-off for moderate-to-severe apnoea, shown as context only. */
    const val REFERENCE_PER_HOUR = 15.0

    data class Screen(val perHour: Double, val cycles: Int, val hoursAnalysed: Double)

    /** 1 Hz step-hold resample of one segment of NN intervals (ms). */
    internal fun resample(nn: List<Double>): DoubleArray {
        val total = (nn.sum() / 1000.0).toInt()
        val out = DoubleArray(total)
        var beat = 0; var edge = nn.firstOrNull()?.div(1000.0) ?: 0.0
        for (s in 0 until total) {
            while (s + 0.5 > edge && beat < nn.lastIndex) { beat++; edge += nn[beat] / 1000.0 }
            out[s] = nn[beat]
        }
        return out
    }

    /** Dip centres (seconds) in a 1 Hz series. */
    internal fun dips(x: DoubleArray): List<Int> {
        val half = TREND_S / 2
        val pre = DoubleArray(x.size + 1).also { for (i in x.indices) it[i + 1] = it[i] + x[i] }
        val out = mutableListOf<Int>()
        var start = -1
        for (i in 0..x.size) {
            val below = i < x.size && run {
                val lo = maxOf(0, i - half); val hi = minOf(x.size, i + half + 1)
                val trend = (pre[hi] - pre[lo]) / (hi - lo)
                x[i] <= trend * (1 - DEPTH_FRAC)
            }
            if (below && start < 0) start = i
            if (!below && start >= 0) {
                val w = i - start
                if (w in MIN_DIP_S..MAX_DIP_S) out += start + w / 2
                start = -1
            }
        }
        return out
    }

    /** Dips that sit in a run of >= MIN_RUN with every spacing within the cycle band. */
    internal fun cycles(centres: List<Int>): Int {
        var counted = 0; var run = 1
        for (i in 1..centres.size) {
            val ok = i < centres.size && (centres[i] - centres[i - 1]) in MIN_CYCLE_S..MAX_CYCLE_S
            if (ok) run++ else { if (run >= MIN_RUN) counted += run; run = 1 }
        }
        return counted
    }

    /** Stored beats ([tsSec] ascending, [rrMs] aligned), split at time gaps and B2-cleaned per segment. */
    fun fromBeats(tsSec: List<Long>, rrMs: List<Double>): MetricEnvelope<Screen> =
        Prsa.cleanAcrossGaps(tsSec, rrMs).let { (nn, contiguous) -> evaluate(nn, contiguous) }

    fun evaluate(cleaned: RrArtifactClassifier.Cleaned): MetricEnvelope<Screen> = evaluate(cleaned.nn, cleaned.contiguous)

    fun evaluate(nn: List<Double>, contiguous: List<Boolean>): MetricEnvelope<Screen> {
        require(nn.size == contiguous.size) { "nn and contiguous must align" }
        val segments = mutableListOf<MutableList<Double>>()
        for (i in nn.indices) {
            if (i == 0 || !contiguous[i]) segments += mutableListOf<Double>()
            segments.last() += nn[i]
        }
        var seconds = 0; var counted = 0
        for (seg in segments) {
            val x = resample(seg)
            if (x.size < MIN_SEGMENT_S) continue
            seconds += x.size
            counted += cycles(dips(x))
        }
        val hours = seconds / 3600.0
        val ev = listOf(
            Evidence("hours_analysed", hours, "h", "clean segments >= ${MIN_SEGMENT_S / 60} min"),
            Evidence("cycles", counted.toDouble(), "dips", "in runs of >= $MIN_RUN, $MIN_CYCLE_S-$MAX_CYCLE_S s apart"),
            Evidence("reference", REFERENCE_PER_HOUR, "/h", "Hayano 2011 cut-off, context only"),
        )
        if (hours < NEED_HOURS) return MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD, ev)
        return MetricEnvelope.Value(Screen(counted / hours, counted, hours), METHOD, evidence = ev)
    }
}
