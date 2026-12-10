package io.demonad.monolith.analytics

import com.noop.analytics.HrvAnalyzer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * B2 RR artifact classifier, implemented from Lipponen & Tarvainen (2019), "A robust algorithm for heart
 * rate variability time series artefact correction using novel beat classification", J Med Eng Technol
 * 43(3). Lab toggle `monolith.lab.lipponenRr`.
 *
 * Two deviations from the paper's correction step, both to protect RMSSD:
 * - no interpolation: ectopic, long and short beats are EXCLUDED and every successive difference touching
 *   one is dropped (interpolation smooths RR and biases RMSSD down);
 * - only exact fixes are applied: a MISSED beat is split in two when RR/2 is within threshold of the local
 *   median, an EXTRA beat is merged with its successor when the sum is.
 * A run of two or more consecutive artifacts is a segment break. Pure Kotlin.
 */
object RrArtifactClassifier {
    enum class Label { NORMAL, ECTOPIC, MISSED, EXTRA, LONG, SHORT }

    const val QD_WINDOW = 91
    const val MEDIAN_WINDOW = 11
    const val ALPHA = 5.2
    const val C1 = 0.13
    const val C2 = 0.17
    /**
     * Floor (ms) under both adaptive thresholds. MONOLITH addition: on a very steady night 5.2 x QD can
     * fall to a few ms and flag ordinary beat-to-beat variation; a real artifact moves RR far more.
     */
    const val TH_FLOOR_MS = 20.0

    data class Cleaned(
        /** Corrected NN series (ms). */
        val nn: List<Double>,
        /** contiguous[i]: nn[i] and nn[i-1] are both clean and adjacent, so their difference counts. */
        val contiguous: List<Boolean>,
        val nInput: Int,
        val nEctopic: Int,
        val nMissed: Int,
        val nExtra: Int,
        val nLongShort: Int,
        /** Runs of >= 2 consecutive artifacts (segment breaks). */
        val nRuns: Int,
    ) {
        val nClean: Int get() = nn.size
    }

    /** Quartile deviation (Q3 - Q1) / 2 of [v], linear-interpolated quartiles. */
    internal fun quartileDeviation(v: List<Double>): Double {
        if (v.isEmpty()) return 0.0
        val s = v.sorted()
        fun q(p: Double): Double {
            val pos = p * (s.size - 1)
            val lo = pos.toInt()
            val hi = min(lo + 1, s.size - 1)
            return s[lo] + (s[hi] - s[lo]) * (pos - lo)
        }
        return (q(0.75) - q(0.25)) / 2.0
    }

    private fun median(v: List<Double>): Double {
        val s = v.sorted(); val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2.0
    }

    private fun window(n: Int, i: Int, w: Int): IntRange {
        val half = w / 2
        return max(0, i - half)..min(n - 1, i + half)
    }

    /** Per-beat labels for [rr] (ms). */
    fun classify(rr: List<Double>): List<Label> {
        val n = rr.size
        if (n < 3) return List(n) { Label.NORMAL }
        val drr = DoubleArray(n) { if (it == 0) 0.0 else rr[it] - rr[it - 1] }
        val absDrr = drr.map { abs(it) }
        val th1 = DoubleArray(n) { i -> max(TH_FLOOR_MS, ALPHA * quartileDeviation(window(n, i, QD_WINDOW).map { absDrr[it] })) }
        val medRr = DoubleArray(n) { i -> median(window(n, i, MEDIAN_WINDOW).map { rr[it] }) }
        val mrr = DoubleArray(n) { i -> (rr[i] - medRr[i]).let { if (it < 0) 2 * it else it } }
        val absMrr = mrr.map { abs(it) }
        val th2 = DoubleArray(n) { i -> max(TH_FLOOR_MS, ALPHA * quartileDeviation(window(n, i, QD_WINDOW).map { absMrr[it] })) }
        fun s(x: Double, th: Double) = if (th > 0) x / th else 0.0
        val drrs = DoubleArray(n) { s(drr[it], th1[it]) }
        val mrrs = DoubleArray(n) { s(mrr[it], th2[it]) }
        fun d(i: Int) = if (i in 0 until n) drrs[i] else 0.0

        val out = MutableList(n) { Label.NORMAL }
        var j = 0
        while (j < n) {
            // Exact fixes first: they are the stricter, verifiable tests (a missed beat also has the
            // long-short dRR shape the ectopic rule matches).
            val missed = rr[j] > 1.5 * medRr[j] && abs(rr[j] / 2 - medRr[j]) < th2[j]
            val extra = j + 1 < n && rr[j] < 0.75 * medRr[j] && abs(rr[j] + rr[j + 1] - medRr[j]) < th2[j]
            if (missed) { out[j] = Label.MISSED; j++; continue }
            if (extra) { out[j] = Label.EXTRA; j += 2; continue } // the successor is consumed by the merge
            val s11 = drrs[j]
            val s12 = if (s11 > 0) min(d(j - 1), d(j + 1)) else max(d(j - 1), d(j + 1))
            val s22 = if (s11 >= 0) min(d(j + 1), d(j + 2)) else max(d(j + 1), d(j + 2))
            val ectopic = abs(mrrs[j]) > 1 &&
                ((s11 > 1 && s12 < -C1 * s11 - C2) || (s11 < -1 && s12 > -C1 * s11 + C2))
            val longShort = (s11 > 1 && s22 < -1) || (s11 < -1 && s22 > 1) || abs(mrrs[j]) > 3
            out[j] = when {
                ectopic -> Label.ECTOPIC
                longShort -> if (rr[j] > medRr[j]) Label.LONG else Label.SHORT
                else -> Label.NORMAL
            }
            j++
        }
        return out
    }

    /**
     * Range filter ([HrvAnalyzer.RR_MIN_MS]..[HrvAnalyzer.RR_MAX_MS], a dropped beat breaks contiguity),
     * classify, apply the exact fixes, exclude the rest.
     */
    fun clean(rr: List<Double>): Cleaned {
        val ranged = ArrayList<Double>(rr.size)
        val rangedBreak = ArrayList<Boolean>(rr.size) // true: a beat was range-dropped right before this one
        var dropped = false
        for (v in rr) {
            if (v >= HrvAnalyzer.RR_MIN_MS && v <= HrvAnalyzer.RR_MAX_MS) { ranged.add(v); rangedBreak.add(dropped); dropped = false }
            else dropped = true
        }
        val labels = classify(ranged)
        val nn = ArrayList<Double>(ranged.size)
        val contiguous = ArrayList<Boolean>(ranged.size)
        var nE = 0; var nM = 0; var nX = 0; var nLS = 0; var nRuns = 0
        var run = 0
        var prevClean = false
        var i = 0
        while (i < ranged.size) {
            val lab = labels[i]
            val brk = rangedBreak[i]
            when (lab) {
                Label.NORMAL -> {
                    if (run >= 2) nRuns++
                    run = 0
                    nn.add(ranged[i]); contiguous.add(prevClean && !brk); prevClean = true
                }
                Label.MISSED -> {
                    nM++; if (run >= 2) nRuns++; run = 0
                    val half = ranged[i] / 2
                    nn.add(half); contiguous.add(prevClean && !brk)
                    nn.add(half); contiguous.add(true); prevClean = true
                }
                Label.EXTRA -> {
                    nX++; if (run >= 2) nRuns++; run = 0
                    val merged = ranged[i] + (if (i + 1 < ranged.size) ranged[i + 1] else 0.0)
                    val brkNext = i + 1 < ranged.size && rangedBreak[i + 1]
                    if (i + 1 < ranged.size && !brkNext) {
                        nn.add(merged); contiguous.add(prevClean && !brk); prevClean = true
                    } else prevClean = false
                    i++ // consumed
                }
                else -> {
                    if (lab == Label.ECTOPIC) nE++ else nLS++
                    run++; prevClean = false
                }
            }
            i++
        }
        if (run >= 2) nRuns++
        return Cleaned(nn, contiguous, rr.size, nE, nM, nX, nLS, nRuns)
    }

    /** RMSSD over clean adjacent pairs only; null when none. */
    fun rmssd(c: Cleaned): Double? = HrvAnalyzer.rmssdGapAware(c.nn, c.contiguous)

    /** The clean successive differences, in order (input to the jitter gate). */
    fun successiveDiffs(c: Cleaned): List<Double> =
        (1 until c.nn.size).filter { c.contiguous[it] }.map { c.nn[it] - c.nn[it - 1] }

    internal fun rms(v: List<Double>) = if (v.isEmpty()) 0.0 else sqrt(v.sumOf { it * it } / v.size)
}
