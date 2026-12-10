package io.demonad.monolith.analytics

import com.noop.analytics.HrvAnalyzer
import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * B2 jitter gate for one 5-minute RMSSD window.
 *
 * Differenced white noise has lag-1 autocorrelation of about -0.5, so a window whose clean successive
 * differences have ACF1 below [JITTER_ACF1_FLOOR] is suspected beat-timing jitter (it inflates RMSSD).
 * Respiratory sinus arrhythmia at a high breaths-per-beat ratio also drives ACF1 negative, so a suspected
 * window gets a 64-beat Hann Welch spectrum over 0.15-0.50 cycles/beat: a coherent peak is RSA
 * ([Verdict.EXEMPT_RSA]); a flat band is jitter ([Verdict.REJECTED_JITTER]).
 */
object RmssdJitterGate {
    enum class Verdict { PASS, EXEMPT_RSA, REJECTED_JITTER }

    /** Initial value, to be tuned from wear. */
    const val JITTER_ACF1_FLOOR = -0.40
    const val SEGMENT = 64
    const val BAND_LO = 0.15
    const val BAND_HI = 0.50
    /** Peak bin power over the band's median bin power at or above which the band is "coherent". */
    const val PEAK_RATIO = 4.0

    fun acf1(d: List<Double>): Double? {
        if (d.size < 3) return null
        val m = d.average()
        var num = 0.0; var den = 0.0
        for (i in d.indices) {
            val x = d[i] - m
            den += x * x
            if (i + 1 < d.size) num += x * (d[i + 1] - m)
        }
        return if (den > 0) num / den else null
    }

    /** Welch PSD (Hann, 50% overlap) of [x] over bins k = 0..SEGMENT/2; null when shorter than a segment. */
    fun welch(x: List<Double>): DoubleArray? {
        if (x.size < SEGMENT) return null
        val w = DoubleArray(SEGMENT) { 0.5 - 0.5 * cos(2 * PI * it / (SEGMENT - 1)) }
        val bins = SEGMENT / 2 + 1
        val psd = DoubleArray(bins)
        var segs = 0
        var start = 0
        while (start + SEGMENT <= x.size) {
            val seg = x.subList(start, start + SEGMENT)
            val mean = seg.average()
            for (k in 0 until bins) {
                var re = 0.0; var im = 0.0
                for (t in 0 until SEGMENT) {
                    val v = (seg[t] - mean) * w[t]
                    re += v * cos(2 * PI * k * t / SEGMENT); im -= v * sin(2 * PI * k * t / SEGMENT)
                }
                psd[k] += re * re + im * im
            }
            segs++
            start += SEGMENT / 2
        }
        for (k in psd.indices) psd[k] = psd[k] / segs.toDouble()
        return psd
    }

    /** Peak-to-median power ratio inside [BAND_LO]..[BAND_HI] cycles/beat; null without a full segment. */
    fun bandPeakRatio(nn: List<Double>): Double? {
        val psd = welch(nn) ?: return null
        val band = psd.indices.filter { val f = it.toDouble() / SEGMENT; f >= BAND_LO && f <= BAND_HI }.map { psd[it] }
        if (band.isEmpty()) return null
        val med = band.sorted()[band.size / 2]
        return if (med > 0) band.max() / med else Double.POSITIVE_INFINITY
    }

    fun verdict(c: RrArtifactClassifier.Cleaned): Pair<Verdict, Double?> {
        val a = acf1(RrArtifactClassifier.successiveDiffs(c)) ?: return Verdict.PASS to null
        if (a >= JITTER_ACF1_FLOOR) return Verdict.PASS to a
        // Too few beats for a spectrum: no evidence of RSA, so the suspicion stands.
        val ratio = bandPeakRatio(c.nn) ?: return Verdict.REJECTED_JITTER to a
        return (if (ratio >= PEAK_RATIO) Verdict.EXEMPT_RSA else Verdict.REJECTED_JITTER) to a
    }
}

/** One window through the Lipponen classifier and the jitter gate, as an envelope. */
object LipponenWindow {
    const val METHOD = "lipponen-rr/v1"

    data class Result(
        val envelope: MetricEnvelope<Double>,
        val cleaned: RrArtifactClassifier.Cleaned,
        val verdict: RmssdJitterGate.Verdict,
    )

    fun evaluate(rrMs: List<Double>): Result {
        val c = RrArtifactClassifier.clean(rrMs)
        val (v, a) = RmssdJitterGate.verdict(c)
        val ev = listOf(
            Evidence("n_input", c.nInput.toDouble()), Evidence("n_clean", c.nClean.toDouble()),
            Evidence("n_ectopic", c.nEctopic.toDouble()), Evidence("n_missed", c.nMissed.toDouble()),
            Evidence("n_extra", c.nExtra.toDouble()), Evidence("n_long_short", c.nLongShort.toDouble()),
            Evidence("n_runs", c.nRuns.toDouble()), Evidence("acf1", a, note = v.name.lowercase()),
        )
        val env: MetricEnvelope<Double> = when {
            v == RmssdJitterGate.Verdict.REJECTED_JITTER -> MetricEnvelope.Abstain(AbstainReason.JITTER_REJECTED, METHOD, ev)
            c.nClean < HrvAnalyzer.MIN_BEATS -> MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD, ev)
            else -> RrArtifactClassifier.rmssd(c)?.let { MetricEnvelope.Value(it, METHOD, evidence = ev) }
                ?: MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD, ev)
        }
        return Result(env, c, v)
    }
}

/** Per-night totals for the HRV tab. */
data class LipponenNight(
    val windows: Int, val rejected: Int, val exempt: Int,
    val nInput: Int, val nClean: Int, val nEctopic: Int, val nMissed: Int, val nExtra: Int, val nRuns: Int,
)

/**
 * The installed [HrvAnalyzer.RrWindowCleaner]. Keeps per-night totals keyed by the local date of
 * window start + 12 h (an overnight window lands on the morning it is attributed to).
 */
class LipponenCleaner(private val zone: ZoneId) : HrvAnalyzer.RrWindowCleaner {
    private val nights = ConcurrentHashMap<String, ConcurrentHashMap<Long, Pair<RmssdJitterGate.Verdict, RrArtifactClassifier.Cleaned>>>()

    override fun window(startTs: Long, rrMs: List<Double>): HrvAnalyzer.WindowRmssd {
        val (env, c, verdict) = LipponenWindow.evaluate(rrMs)
        val night = Instant.ofEpochSecond(startTs + 12 * 3600).atZone(zone).toLocalDate().toString()
        nights.getOrPut(night) { ConcurrentHashMap() }[startTs] = verdict to c
        return HrvAnalyzer.WindowRmssd(c.nClean, (env as? MetricEnvelope.Value)?.value)
    }

    fun night(day: String): LipponenNight? {
        val w = nights[day]?.values ?: return null
        if (w.isEmpty()) return null
        return LipponenNight(
            windows = w.size,
            rejected = w.count { it.first == RmssdJitterGate.Verdict.REJECTED_JITTER },
            exempt = w.count { it.first == RmssdJitterGate.Verdict.EXEMPT_RSA },
            nInput = w.sumOf { it.second.nInput }, nClean = w.sumOf { it.second.nClean },
            nEctopic = w.sumOf { it.second.nEctopic }, nMissed = w.sumOf { it.second.nMissed },
            nExtra = w.sumOf { it.second.nExtra }, nRuns = w.sumOf { it.second.nRuns },
        )
    }
}
