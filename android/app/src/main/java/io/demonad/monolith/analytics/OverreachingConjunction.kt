package io.demonad.monolith.analytics

import com.noop.analytics.ReadinessLoadWindow
import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.LocalDate

/**
 * D2: overreaching conjunction. Reports when two things are true at once: the acute:chronic load ratio
 * is high AND resting HR has sat above your own baseline for several nights. It states co-occurrence
 * only; it never says the load caused the resting-HR rise, and it is not an overtraining diagnosis.
 *
 * Method:
 * - Load ratio: mean of the last 7 calendar days with observations, over the upstream
 *   [ReadinessLoadWindow] chronic mean of up to 28 strain values, as of the evaluated day. High at [ACWR_HIGH] (1.3, upstream's "building fast" cut; Gabbett 2016). ACWR's
 *   predictive value is disputed (Impellizzeri 2020), which is one reason this needs a second signal.
 * - Resting HR: robust baseline (median, 1.4826 MAD floored at [MIN_SD_RHR] bpm) over days
 *   [BASE_FROM, BASE_TO) back, so the recent nights never sit in their own baseline. A night is raised at
 *   z >= [Z_RAISED]. Raised when at least [RAISED_NIGHTS] of the last [RECENT_DAYS] days (today included)
 *   are raised nights. Sustained morning-HR elevation is one of the weaker overreaching markers
 *   (Meeusen 2013 consensus; Bosquet 2008), hence the conjunction rather than either signal alone.
 * - Abstains: `need_baseline` when either the load window or the RHR baseline is short, `thin_coverage`
 *   when fewer than [RAISED_NIGHTS] recent nights have a resting HR or the last 7 days have fewer than
 *   [MIN_RECENT_LOAD_DAYS] load readings. CALIBRATING until [TRUSTED_BASELINE].
 *
 * Pure Kotlin. Days with a null or non-positive resting HR count as missing.
 */
object OverreachingConjunction {
    const val METHOD = "overreaching-conjunction/v1"
    const val ACWR_HIGH = 1.3
    const val Z_RAISED = 1.0
    const val MIN_RECENT_LOAD_DAYS = 4
    const val RECENT_DAYS = 4
    const val RAISED_NIGHTS = 3
    const val BASE_FROM = 35L
    const val BASE_TO = 7L
    const val NEED_BASELINE = 14
    const val TRUSTED_BASELINE = 21
    const val MIN_SD_RHR = 1.0

    data class Day(val day: String, val rhr: Double?, val load: Double?)

    enum class State { BOTH, LOAD_ONLY, RHR_ONLY, NEITHER }

    data class Result(
        val state: State,
        val acwr: Double,
        val raisedNights: Int,
        val recentNights: Int,
        val rhrBaseline: Double,
    ) {
        val conjunction: Boolean get() = state == State.BOTH
    }

    fun evaluate(days: List<Day>, today: String): MetricEnvelope<Result> {
        val t = LocalDate.parse(today)
        val byDay = days.associateBy { it.day }
        fun rhrAt(back: Long) = byDay[t.minusDays(back).toString()]?.rhr?.takeIf { it > 0 && it.isFinite() }

        val loads = byDay.values.sortedBy { it.day }.map { day ->
            day.day to day.load?.takeIf { it.isFinite() && it >= 0 }
        }
        val load = ReadinessLoadWindow.evaluate(loads, today)
        val acuteStart = t.minusDays(ReadinessLoadWindow.ACUTE_WINDOW - 1L).toString()
        val recentLoad = loads.mapNotNull { (day, value) -> value.takeIf { day in acuteStart..today } }
        val chronicLoad = load.chronic?.takeIf { it > 0 }
        val acwr = if (chronicLoad != null && recentLoad.size >= MIN_RECENT_LOAD_DAYS) {
            recentLoad.average() / chronicLoad
        } else {
            null
        }
        val baseRhr = (BASE_TO until BASE_FROM).mapNotNull(::rhrAt)
        val recent = (0 until RECENT_DAYS.toLong()).mapNotNull(::rhrAt)
        val ev = mutableListOf(
            Evidence("acwr", acwr, "", "last 7 calendar days / up to 28 load values, high at $ACWR_HIGH"),
            Evidence("recent_load_days", recentLoad.size.toDouble(), "days", "need $MIN_RECENT_LOAD_DAYS in the last 7"),
            Evidence("rhr_baseline_days", baseRhr.size.toDouble(), "days", "days $BASE_TO..${BASE_FROM - 1} back"),
            Evidence("recent_nights", recent.size.toDouble(), "nights", "last $RECENT_DAYS days"),
        )
        if (chronicLoad == null) {
            return MetricEnvelope.Abstain(AbstainReason("need_baseline", listOf("signal" to "load")), METHOD, ev)
        }
        if (acwr == null) {
            return MetricEnvelope.Abstain(AbstainReason("thin_coverage", listOf("signal" to "load")), METHOD, ev)
        }
        if (baseRhr.size < NEED_BASELINE) {
            return MetricEnvelope.Abstain(AbstainReason.needBaseline(baseRhr.size, NEED_BASELINE), METHOD, ev)
        }
        if (recent.size < RAISED_NIGHTS) return MetricEnvelope.Abstain(AbstainReason.THIN_COVERAGE, METHOD, ev)

        val (m, sd) = IllnessCusum.robust(baseRhr, MIN_SD_RHR)
        val raised = recent.count { (it - m) / sd >= Z_RAISED }
        val loadHigh = acwr >= ACWR_HIGH
        val rhrHigh = raised >= RAISED_NIGHTS
        val state = when {
            loadHigh && rhrHigh -> State.BOTH
            loadHigh -> State.LOAD_ONLY
            rhrHigh -> State.RHR_ONLY
            else -> State.NEITHER
        }
        ev += listOf(
            Evidence("rhr_baseline", m, "bpm", "median"),
            Evidence("rhr_scale", sd, "bpm", "1.4826 MAD"),
            Evidence("raised_nights", raised.toDouble(), "nights", "z >= $Z_RAISED, need $RAISED_NIGHTS"),
        )
        return MetricEnvelope.gateOnBaseline(METHOD, baseRhr.size, NEED_BASELINE, TRUSTED_BASELINE, ev) {
            Result(state, acwr, raised, recent.size, m)
        }
    }
}
