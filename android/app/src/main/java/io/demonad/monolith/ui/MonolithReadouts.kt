package io.demonad.monolith.ui

import com.noop.data.DailyMetric
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure helpers behind the MONOLITH screens: day selection, rolling baselines, load ratio and
 * formatting. No Android, no Compose, so every number a screen shows is unit-tested here.
 *
 * Nothing here scores anything: the scores themselves (Readiness, Systemic Load, Restoration) come from
 * upstream's engines through [DailyMetric] and `RestScorer.restFromDaily`. This layer only compares
 * a day against its own history.
 */
object MonolithReadouts {

    /** Days of history a baseline uses. */
    const val BASELINE_DAYS = 30

    /** Fewer than this many prior values and a baseline is not shown at all. */
    const val MIN_BASELINE_SAMPLES = 4

    /** Mean and standard deviation of a series, or null when there are too few samples. */
    data class Baseline(val mean: Double, val sd: Double, val n: Int) {
        val low: Double get() = mean - sd
        val high: Double get() = mean + sd
    }

    fun baseline(values: List<Double?>, minSamples: Int = MIN_BASELINE_SAMPLES): Baseline? {
        val v = values.filterNotNull().filter { it.isFinite() }
        if (v.size < minSamples) return null
        val mean = v.average()
        val sd = if (v.size > 1) sqrt(v.sumOf { (it - mean) * (it - mean) } / (v.size - 1)) else 0.0
        return Baseline(mean, sd, v.size)
    }

    /** Rows sorted newest first, one per day key (the first occurrence wins). */
    fun newestFirst(days: List<DailyMetric>): List<DailyMetric> =
        days.sortedByDescending { it.day }.distinctBy { it.day }

    /** The [BASELINE_DAYS] days strictly before [day], newest first. */
    fun priorWindow(days: List<DailyMetric>, day: String, size: Int = BASELINE_DAYS): List<DailyMetric> =
        newestFirst(days).filter { it.day < day }.take(size)

    /**
     * Acute:chronic load ratio from daily Systemic Load: 7-day mean over 28-day mean, both ending on
     * [day] inclusive. Null without at least 7 and 21 values respectively, or a zero chronic mean.
     */
    fun acwr(days: List<DailyMetric>, day: String): Double? {
        val window = newestFirst(days).filter { it.day <= day }
        val acute = window.take(7).mapNotNull { it.strain }
        val chronic = window.take(28).mapNotNull { it.strain }
        if (acute.size < 7 || chronic.size < 21) return null
        val c = chronic.average()
        if (c <= 0.0) return null
        return acute.average() / c
    }

    /** Signed delta of [value] from a baseline mean, rounded for display ("+12", "-3", "0"). */
    fun signedDelta(value: Double, mean: Double, decimals: Int = 0): String {
        val d = value - mean
        val s = if (decimals == 0) d.roundToInt().toString() else String.format(Locale.US, "%.${decimals}f", d)
        return if (d > 0 && !s.startsWith("+")) "+$s" else if (s == "-0" || s == "-0.0") s.drop(1) else s
    }

    /** Minutes as "7h 42m". */
    fun hm(minutes: Double?): String {
        if (minutes == null || !minutes.isFinite() || minutes < 0) return "--"
        val m = minutes.roundToInt()
        return "${m / 60}h ${(m % 60).toString().padStart(2, '0')}m"
    }

    /** Minute-of-day as "06:30". */
    fun clock(minuteOfDay: Int): String {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    /** Efficiency stored either as a 0..1 fraction or a 0..100 percentage, as a percentage. */
    fun efficiencyPct(eff: Double?): Double? = when {
        eff == null || !eff.isFinite() -> null
        eff <= 1.0 -> eff * 100.0
        else -> eff
    }

    /** Whether a value sits outside mean +/- 2 SD of its baseline. */
    fun outOfRange(value: Double, b: Baseline): Boolean = b.sd > 0 && abs(value - b.mean) > 2 * b.sd

    /**
     * Skin temperature deviation for display. The column is bimodal upstream (#1636): strap rows store a
     * deviation, some imports store an absolute wrist temperature. Anything beyond +/-5 C is not a
     * deviation, so it is not shown as one.
     */
    fun skinTempDeviation(v: Double?): Double? = v?.takeIf { it.isFinite() && abs(it) <= 5.0 }

    fun fmt(v: Double, decimals: Int): String = String.format(Locale.US, "%.${decimals}f", v)

    /** Fraction of a 0..100 score for a ring. */
    fun ring(score: Double?): Float? = score?.takeIf { it.isFinite() }?.let { (it / 100.0).coerceIn(0.0, 1.0).toFloat() }
}
