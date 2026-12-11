package io.demonad.monolith.analytics

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.LocalDate

/**
 * D1: where today's value sits among your own recent days, as a percentile rank. Descriptive only: it
 * says "higher than X % of your last N days", never better, worse, or why.
 *
 * - History is the days strictly before [today] within [WINDOW_DAYS], skipping days with no value; today
 *   is never in its own reference set.
 * - Mid-rank percentile: (days below + half the days equal) / days x 100, so a value equal to every
 *   historical day reads 50, not 0 or 100.
 * - Abstains `need_baseline` under [NEED_DAYS] history days and `missing_today` when today has no value;
 *   CALIBRATING until [TRUSTED_DAYS].
 *
 * The caller decides what "no value" means per metric (a stored 0 bpm resting HR is missing; a 0 strain
 * is a real day). Pure Kotlin.
 */
object PercentileOfYou {
    const val METHOD = "percentile-of-you/v1"
    const val WINDOW_DAYS = 90
    const val NEED_DAYS = 28
    const val TRUSTED_DAYS = 60
    val MISSING_TODAY = AbstainReason("missing_today")

    data class Rank(val value: Double, val percentile: Double, val days: Int)

    /** Mid-rank percentile of [x] in [history] (non-empty), 0..100. */
    fun midRank(x: Double, history: List<Double>): Double {
        require(history.isNotEmpty()) { "history must not be empty" }
        val below = history.count { it < x }
        val ties = history.count { it == x }
        return (below + 0.5 * ties) / history.size * 100.0
    }

    /** [values] by ISO day key; null or non-finite entries are days with no value. */
    fun evaluate(values: Map<String, Double?>, today: String): MetricEnvelope<Rank> {
        val t = LocalDate.parse(today)
        val history = (1..WINDOW_DAYS).mapNotNull { back ->
            values[t.minusDays(back.toLong()).toString()]?.takeIf { it.isFinite() }
        }
        val x = values[today]?.takeIf { it.isFinite() }
        val ev = mutableListOf(
            Evidence("history_days", history.size.toDouble(), "days", "last $WINDOW_DAYS before today, need $NEED_DAYS"),
            Evidence("today", x),
        )
        if (history.size < NEED_DAYS) return MetricEnvelope.Abstain(AbstainReason.needBaseline(history.size, NEED_DAYS), METHOD, ev)
        if (x == null) return MetricEnvelope.Abstain(MISSING_TODAY, METHOD, ev)
        val p = midRank(x, history)
        ev += Evidence("percentile", p, "%", "mid-rank")
        val status = if (history.size >= TRUSTED_DAYS) MetricEnvelope.Status.TRUSTED else MetricEnvelope.Status.CALIBRATING
        return MetricEnvelope.Value(Rank(x, p, history.size), METHOD, status, evidence = ev)
    }
}
