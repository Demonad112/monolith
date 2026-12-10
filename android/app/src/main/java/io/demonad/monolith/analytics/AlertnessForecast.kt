package io.demonad.monolith.analytics

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

/**
 * C1: alertness forecast from the three-process model of Åkerstedt and Folkard (1995, 1997), clean-room
 * from the published equations:
 *
 * - S, homeostatic: falls while awake, `S = 2.4 + (S0 - 2.4) e^(-0.0353 t)`, and recovers in sleep,
 *   `S = 14.3 - (14.3 - S0) e^(-0.381 t)` (t in hours).
 * - C, circadian: `C = 2.5 cos(2 pi (h - 16.8) / 24)`, h = local clock hour. The acrophase is fixed: the
 *   model does not know a shifted body clock, which is stated as evidence rather than hidden.
 * - W, sleep inertia: `W = -5.72 e^(-1.51 t)` after waking. Excluded from the trough search, because it
 *   would put every trough at the moment of waking.
 *
 * Output is a unitless S + C trough window in the next [HORIZON_H] hours of planned wake time. The engine
 * abstains when any of the last [NEED_NIGHTS] 24 h periods has no main sleep, and it makes no safety or
 * fitness-for-duty claim: a model trough is a planning hint, not a measurement. Pure Kotlin.
 */
object AlertnessForecast {
    const val METHOD = "akerstedt-folkard-alertness/v1"
    const val NEED_NIGHTS = 3
    const val HORIZON_H = 24
    /** A main sleep is at least this long; naps do not count as a night. */
    const val MAIN_SLEEP_MIN_S = 3 * 3600L
    /** Seed for S at the start of the simulated history; three nights of replay wash it out. */
    const val S_SEED = 7.96
    /** The window is every contiguous wake step within this many units of the minimum. */
    const val WINDOW_BAND = 1.0
    private const val STEP_S = 300L

    data class Episode(val startSec: Long, val endSec: Long) {
        init { require(endSec > startSec) { "episode must end after it starts" } }
    }

    data class Trough(val windowStartSec: Long, val windowEndSec: Long, val minAtSec: Long, val minScore: Double)

    fun sAwake(s0: Double, hours: Double) = 2.4 + (s0 - 2.4) * exp(-0.0353 * hours)
    fun sAsleep(s0: Double, hours: Double) = 14.3 - (14.3 - s0) * exp(-0.381 * hours)
    fun c(localHour: Double) = 2.5 * cos(2 * PI * (localHour - 16.8) / 24.0)
    fun w(hoursSinceWake: Double) = -5.72 * exp(-1.51 * hoursSinceWake)

    /** The next planned sleep starting at [sleepHour] local, strictly after [nowSec]. */
    fun nextPlanned(nowSec: Long, zone: ZoneId, sleepHour: Double, lengthHours: Double): Episode {
        val now = Instant.ofEpochSecond(nowSec).atZone(zone)
        var start = now.toLocalDate().atStartOfDay(zone).plusSeconds((sleepHour * 3600).toLong())
        if (!start.isAfter(now)) start = start.plusDays(1)
        val s = start.toEpochSecond()
        return Episode(s, s + (lengthHours * 3600).toLong())
    }

    fun forecast(past: List<Episode>, planned: List<Episode>, nowSec: Long, zone: ZoneId): MetricEnvelope<Trough> {
        val nights = (0 until NEED_NIGHTS).count { k ->
            val hi = nowSec - k * 86_400L; val lo = hi - 86_400L
            past.any { it.endSec in (lo + 1)..hi && it.endSec - it.startSec >= MAIN_SLEEP_MIN_S }
        }
        val ev = mutableListOf(Evidence("nights_with_main_sleep", nights.toDouble(), "nights", "of last $NEED_NIGHTS"))
        if (nights < NEED_NIGHTS) {
            return MetricEnvelope.Abstain(
                AbstainReason("missing_nights", listOf("have" to "$nights", "need" to "$NEED_NIGHTS")), METHOD, ev)
        }
        val all = (past + planned).sortedBy { it.startSec }
        fun asleep(t: Long) = all.any { t >= it.startSec && t < it.endSec }
        fun localHour(t: Long) = Instant.ofEpochSecond(t).atZone(zone).let { it.hour + it.minute / 60.0 + it.second / 3600.0 }

        var s = S_SEED
        var t = nowSec - NEED_NIGHTS * 86_400L
        val end = nowSec + HORIZON_H * 3600L
        val h = STEP_S / 3600.0
        val steps = mutableListOf<Pair<Long, Double?>>() // score null = asleep
        while (t < end) {
            s = if (asleep(t)) sAsleep(s, h) else sAwake(s, h)
            t += STEP_S
            if (t > nowSec) steps += t to if (asleep(t)) null else s + c(localHour(t))
        }
        val wake = steps.withIndex().filter { it.value.second != null }
        if (wake.isEmpty()) return MetricEnvelope.Abstain(AbstainReason("no_wake_in_horizon"), METHOD, ev)
        val min = wake.minBy { it.value.second!! }
        val cut = min.value.second!! + WINDOW_BAND
        var lo = min.index; var hi = min.index
        while (lo > 0 && steps[lo - 1].second?.let { it <= cut } == true) lo--
        while (hi < steps.lastIndex && steps[hi + 1].second?.let { it <= cut } == true) hi++
        ev += Evidence("trough_s_plus_c", min.value.second, "units", "unitless model score")
        ev += Evidence("c_acrophase", 16.8, "h", "fixed; model does not track a shifted body clock")
        ev += Evidence("planned_sleeps", planned.size.toDouble(), "", "from Shift-Work Mode target")
        return MetricEnvelope.Value(
            Trough(steps[lo].first, steps[hi].first, min.value.first, min.value.second!!),
            METHOD, MetricEnvelope.Status.TRUSTED, evidence = ev,
        )
    }
}
