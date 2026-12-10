package io.demonad.monolith.analytics

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max

/**
 * C2: slow-creep detector for Drift Audit, a one-sided tabular CUSUM (Page 1954) on resting HR (upward)
 * and ln nightly HRV (downward). Additive beside `IllnessSignalEngine`: that engine judges one day
 * against thresholds; this accumulates small daily deviations that never cross one.
 *
 * Baseline: days [BASE_FROM, BASE_TO) before the evaluated day, robust location (median) and scale
 * (1.4826 MAD). Each of the last [MONITOR_DAYS] days adds `z - K` to the running sum, floored at 0, where
 * z is the illness-ward standard score. A missing day adds nothing. The sum crossing [H] flags a sustained
 * shift; with K = 0.5 and H = 4 that is the textbook setting for detecting a 1 SD shift. Pure Kotlin.
 */
object IllnessCusum {
    const val METHOD = "page-cusum-drift/v1"
    const val K = 0.5
    const val H = 4.0
    const val MONITOR_DAYS = 14
    const val BASE_FROM = 42L
    const val BASE_TO = 14L
    const val NEED_BASELINE = 14
    const val TRUSTED_BASELINE = 21
    const val NEED_MONITORED = 7
    /** Scale floor so a near-constant baseline cannot turn noise into huge z. */
    const val MIN_SD_RHR = 1.0
    const val MIN_SD_LNHRV = 0.05

    data class Day(val day: String, val rhr: Double?, val hrv: Double?)
    data class Result(val rhrSum: Double, val hrvSum: Double, val flagged: Boolean, val flaggedBy: List<String>)

    internal fun median(v: List<Double>): Double {
        val s = v.sorted(); val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2.0
    }

    internal fun robust(v: List<Double>, floor: Double): Pair<Double, Double> {
        val m = median(v)
        return m to max(1.4826 * median(v.map { abs(it - m) }), floor)
    }

    /** Page's recursion: S_t = max(0, S_(t-1) + z_t - K), null z leaves S unchanged. */
    fun cusum(z: List<Double?>, k: Double = K): Double = z.fold(0.0) { s, x -> if (x == null) s else max(0.0, s + x - k) }

    fun evaluate(days: List<Day>, today: String): MetricEnvelope<Result> {
        val t = LocalDate.parse(today)
        val byDay = days.associateBy { it.day }
        fun inRange(from: Long, to: Long) = (to until from).reversed().mapNotNull { byDay[t.minusDays(it).toString()] }
        val base = inRange(BASE_FROM, BASE_TO)
        val mon = inRange(MONITOR_DAYS.toLong(), 0L)
        val baseRhr = base.mapNotNull { it.rhr?.takeIf { v -> v > 0 } }
        val baseHrv = base.mapNotNull { it.hrv?.takeIf { v -> v > 0 }?.let(::ln) }
        val have = minOf(baseRhr.size, baseHrv.size)
        val monitored = mon.count { (it.rhr ?: 0.0) > 0 || (it.hrv ?: 0.0) > 0 }
        val ev = mutableListOf(
            Evidence("baseline_days", have.toDouble(), "days", "days ${BASE_TO}..${BASE_FROM - 1} back"),
            Evidence("monitored_days", monitored.toDouble(), "days", "last $MONITOR_DAYS"),
        )
        if (have < NEED_BASELINE) return MetricEnvelope.Abstain(AbstainReason.needBaseline(have, NEED_BASELINE), METHOD, ev)
        if (monitored < NEED_MONITORED) return MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD, ev)
        val (mr, sr) = robust(baseRhr, MIN_SD_RHR)
        val (mh, sh) = robust(baseHrv, MIN_SD_LNHRV)
        val rhrSum = cusum(mon.map { d -> d.rhr?.takeIf { it > 0 }?.let { (it - mr) / sr } })
        val hrvSum = cusum(mon.map { d -> d.hrv?.takeIf { it > 0 }?.let { (mh - ln(it)) / sh } })
        val by = listOfNotNull("rhr".takeIf { rhrSum >= H }, "hrv".takeIf { hrvSum >= H })
        ev += listOf(
            Evidence("rhr_baseline", mr, "bpm"), Evidence("rhr_scale", sr, "bpm", "1.4826 MAD"),
            Evidence("ln_hrv_baseline", mh), Evidence("ln_hrv_scale", sh, "", "1.4826 MAD"),
            Evidence("rhr_cusum", rhrSum, "", "flag at $H"), Evidence("hrv_cusum", hrvSum, "", "flag at $H"),
        )
        return MetricEnvelope.gateOnBaseline(METHOD, have, NEED_BASELINE, TRUSTED_BASELINE, ev) {
            Result(rhrSum, hrvSum, by.isNotEmpty(), by)
        }
    }
}
