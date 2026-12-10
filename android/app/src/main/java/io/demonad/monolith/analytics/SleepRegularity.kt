package io.demonad.monolith.analytics

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.LocalDate
import java.time.ZoneId

/**
 * C4: sleep regularity from stored sleep sessions, clean-room from the published definitions.
 *
 * - SRI, Phillips et al. (2017), Sci Rep 7: the chance that the sleep/wake state at one minute matches the
 *   state 24 h later, scaled to -100..100 (`200 * agree - 100`). 100 = identical days.
 * - IS, IV, L5, M10, RA, van Someren et al. (1999), Chronobiol Int 16: nonparametric rhythm measures on
 *   an hourly series. Here the series is hourly WAKE fraction (1 - minutes asleep / 60), not activity
 *   counts, which the evidence rows state.
 *
 * The window is the most recent run of consecutive local days that each hold at least [MIN_SLEEP_MIN]
 * minutes of sleep, up to [MAX_DAYS]; a day with no stored sleep ends the run rather than counting as a
 * day awake (a strap off the wrist is not regularity). Minutes are counted from local midnight of the
 * first day, so a DST change shifts that day's bins by an hour. Pure Kotlin.
 */
object SleepRegularity {
    const val METHOD = "phillips-sri-vansomeren-npcra/v1"
    const val NEED_DAYS = 7
    const val TRUSTED_DAYS = 14
    const val MAX_DAYS = 14
    const val MIN_SLEEP_MIN = 180

    data class Episode(val startSec: Long, val endSec: Long)

    data class Rhythm(
        val sri: Double,
        val interdailyStability: Double,
        val intradailyVariability: Double,
        val l5: Double, val l5StartHour: Int,
        val m10: Double, val m10StartHour: Int,
        val relativeAmplitude: Double,
        val days: Int,
    )

    /** Minute grid asleep[minute] over [days] local days from [first]. */
    internal fun grid(episodes: List<Episode>, first: LocalDate, days: Int, zone: ZoneId): BooleanArray {
        val t0 = first.atStartOfDay(zone).toEpochSecond()
        val g = BooleanArray(days * 1440)
        for (e in episodes) {
            val a = ((e.startSec - t0) / 60).coerceIn(0, g.size.toLong()).toInt()
            val b = ((e.endSec - t0) / 60).coerceIn(0, g.size.toLong()).toInt()
            for (m in a until b) g[m] = true
        }
        return g
    }

    fun sri(g: BooleanArray): Double {
        val n = g.size - 1440
        var agree = 0
        for (m in 0 until n) if (g[m] == g[m + 1440]) agree++
        return 200.0 * agree / n - 100.0
    }

    /** IS and IV on hourly values [x] (length a multiple of 24); null when the series has no variance. */
    fun isIv(x: DoubleArray): Pair<Double, Double>? {
        val n = x.size; val mean = x.average()
        val ss = x.sumOf { (it - mean) * (it - mean) }
        if (ss <= 1e-12) return null
        val hourly = DoubleArray(24) { h -> (h until n step 24).map { x[it] }.average() }
        val isv = n * hourly.sumOf { (it - mean) * (it - mean) } / (24 * ss)
        var diff = 0.0
        for (i in 1 until n) diff += (x[i] - x[i - 1]) * (x[i] - x[i - 1])
        return isv to n * diff / ((n - 1) * ss)
    }

    /** Lowest (or highest) mean of [len] consecutive hours on the 24 h average profile, with its start hour. */
    internal fun extreme(profile: DoubleArray, len: Int, lowest: Boolean): Pair<Double, Int> =
        (0 until 24).map { s -> (0 until len).sumOf { profile[(s + it) % 24] } / len to s }
            .let { all -> if (lowest) all.minBy { it.first } else all.maxBy { it.first } }

    fun evaluate(episodes: List<Episode>, today: LocalDate, zone: ZoneId): MetricEnvelope<Rhythm> {
        // Most recent run of covered days ending yesterday (today is still in progress).
        val last = today.minusDays(1)
        var days = 0
        while (days < MAX_DAYS) {
            val d = last.minusDays(days.toLong())
            val g = grid(episodes, d, 1, zone)
            if (g.count { it } < MIN_SLEEP_MIN) break
            days++
        }
        val ev = mutableListOf(Evidence("covered_days", days.toDouble(), "days", "consecutive, >= $MIN_SLEEP_MIN min sleep each"))
        if (days < NEED_DAYS) return MetricEnvelope.Abstain(AbstainReason.needBaseline(days, NEED_DAYS), METHOD, ev)
        val g = grid(episodes, last.minusDays(days - 1L), days, zone)
        val wake = DoubleArray(days * 24) { h -> 1.0 - (0 until 60).count { g[h * 60 + it] } / 60.0 }
        val isIv = isIv(wake) ?: return MetricEnvelope.Abstain(AbstainReason("no_variance"), METHOD, ev)
        val profile = DoubleArray(24) { h -> (h until wake.size step 24).map { wake[it] }.average() }
        val (l5, l5s) = extreme(profile, 5, lowest = true)
        val (m10, m10s) = extreme(profile, 10, lowest = false)
        val ra = if (m10 + l5 > 0) (m10 - l5) / (m10 + l5) else 0.0
        ev += Evidence("series", null, "", "hourly wake fraction from sleep sessions, not activity counts")
        return MetricEnvelope.gateOnBaseline(METHOD, days, NEED_DAYS, TRUSTED_DAYS, ev) {
            Rhythm(sri(g), isIv.first, isIv.second, l5, l5s, m10, m10s, ra, days)
        }
    }
}
