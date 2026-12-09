package com.noop.analytics

import kotlin.math.sqrt

/**
 * The training-load half of [ReadinessEngine.evaluate]: acute (7-day) vs chronic (28-day) strain and
 * Foster monotony, read AS OF one day.
 *
 * Only rows dated on or before `through` count. Before this helper the engine took the last 7 / 28
 * strain values of the whole history, so evaluating a past day pulled in the strain of the days after
 * it. HRV, resting-HR and respiratory baselines were never affected: they already read only the rows
 * strictly before the evaluated day.
 *
 * Twin of Swift `ReadinessLoadWindow` (Packages/StrandAnalytics). `ReadinessLoadWindowTest` pins this
 * file to the Swift output by oracle (bit patterns, not printed decimals).
 */
object ReadinessLoadWindow {

    data class Result(
        /** Mean of the last [ACUTE_WINDOW] strain values (null below [MIN_CHRONIC] values). */
        val acute: Double?,
        /** Mean of the last [CHRONIC_WINDOW] strain values (null below [MIN_CHRONIC] values). */
        val chronic: Double?,
        /** `acute / chronic` (null when either is null or `chronic` is not positive). */
        val acwr: Double?,
        /** Foster monotony (mean / sample SD) of the last [ACUTE_WINDOW] values (null when the SD is 0). */
        val monotony: Double?,
    )

    const val ACUTE_WINDOW = 7
    const val CHRONIC_WINDOW = 28

    /** Strain values needed before any load figure is reported. */
    const val MIN_CHRONIC = 14

    /**
     * [days] must be ascending by day (YYYY-MM-DD). A null strain is skipped, not read as zero, so the
     * windows count strain VALUES, not calendar days; that matches the engine before this fix.
     * [through] need not be present in [days].
     */
    fun evaluate(days: List<Pair<String, Double?>>, through: String): Result {
        val series = days.filter { it.first <= through }.mapNotNull { it.second }
        if (series.size < MIN_CHRONIC) return Result(null, null, null, null)
        val acute = mean(series.takeLast(ACUTE_WINDOW))!!
        val chronic = mean(series.takeLast(CHRONIC_WINDOW))!!
        val acwr = if (chronic > 0) acute / chronic else null
        val week = series.takeLast(ACUTE_WINDOW)
        val sd = sampleSD(week)
        val m = mean(week)
        val monotony = if (week.size >= 4 && sd != null && sd > 0 && m != null) m / sd else null
        return Result(acute, chronic, acwr, monotony)
    }

    // Same arithmetic, in the same order, as ReadinessEngine.mean / sampleSD.
    private fun mean(xs: List<Double>): Double? = if (xs.isEmpty()) null else xs.sum() / xs.size

    private fun sampleSD(xs: List<Double>): Double? {
        if (xs.size < 2) return null
        val m = mean(xs) ?: return null
        val ss = xs.fold(0.0) { acc, x -> acc + (x - m) * (x - m) }
        return sqrt(ss / (xs.size - 1))
    }
}
