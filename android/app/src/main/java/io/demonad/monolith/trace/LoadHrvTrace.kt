package io.demonad.monolith.trace

import com.noop.analytics.Baselines
import com.noop.analytics.ReadinessEngine
import com.noop.analytics.StrainScorer
import com.noop.data.DailyMetric
import com.noop.data.HrSample
import kotlin.math.exp
import kotlin.math.ln

// FormulaTrace for Systemic Load and HRV. Same rule as FormulaTrace.kt: no new math. Load reads upstream's
// own Effort funnel line (StrainScorer.scoreFunnelLine, emitted by StrainScorer.strain's diag sink) and the
// ACWR evidence ReadinessEngine already reports. HRV repeats ReadinessEngine.zSignal for HRV step for step
// (the same steps PhaseSpace.hrvZ takes); LoadHrvTraceTest pins it to the engine's own HRV flag and evidence.

/** Upstream's `effort score` line, read into fields. Null fields are the line's `n/a`. */
data class EffortFunnel(
    val hrSamples: Int,
    val enough: Boolean,
    val hrMax: Double,
    val hrMaxProvided: Boolean,
    val restingHr: Double,
    val reserve: Double,
    val method: String,
    val trimp: Double?,
    val effort: Double?,
    /** Minutes below zone 1, then zones 1..5. Null when the scorer refused the day. */
    val zoneMinutes: List<Double>?,
)

enum class EffortSource {
    /** Today's in-progress recompute (#402/#1001): the exact call that fed the ring. */
    LIVE_TODAY,

    /** Recomputed for this trace over the calendar day with the daily pass's parameters. */
    DAY_RECOMPUTE,
}

data class LoadTrace(
    val day: String,
    /** The Effort the hero shows (StrainScorer.effectiveEffort). */
    val shown: Double?,
    /** The traced Effort, StrainScorer.strain's own return value. */
    val effort: Double?,
    val source: EffortSource?,
    val funnel: EffortFunnel?,
    val line: String?,
    /** ReadinessEngine's acute (7) and chronic (28) mean load and their ratio, as of [day]. */
    val acute: Double?,
    val chronic: Double?,
    val acwr: Double?,
    val acwrBand: ReadinessEngine.Copy?,
    /** B1: the personal quiet load behind [effort], when the Lab toggle scored this day. */
    val quiet: io.demonad.monolith.analytics.PersonalQuietTrace? = null,
)

data class HrvTrace(
    val day: String,
    /** Tonight's HRV (ms), the row's avgHrv. */
    val value: Double?,
    /** Nights in the trailing window that carry HRV (needs at least [HRV_MIN_BASELINE]). */
    val baselineNights: Int,
    /** ln(max(value, 1)). */
    val lnValue: Double?,
    /** Winsorized-EWMA centre and spread in ln space; sigma = max(1.253 x spread, 1e-9). */
    val center: Double?,
    val spread: Double?,
    val sigma: Double?,
    val z: Double?,
    /** exp(center): the geometric-mean baseline ReadinessEngine shows as evidence. */
    val baselineMs: Double?,
    val flag: ReadinessEngine.Flag?,
)

const val HRV_BASELINE_WINDOW = 30
const val HRV_MIN_BASELINE = 7

object LoadHrvTrace {

    /**
     * StrainScorer.strain with its diag sink attached: the returned value IS the scorer's, and the line
     * is the one it builds for that same call.
     */
    fun effort(
        hr: List<HrSample>,
        maxHR: Double?,
        restingHR: Double,
        method: StrainScorer.Method,
        sex: String,
        day: String,
    ): Pair<Double?, String?> {
        var line: String? = null
        val value = StrainScorer.strain(hr, maxHR = maxHR, restingHR = restingHR, method = method, sex = sex,
            diag = { line = it }, day = day, banisterHook = StrainScorer.dailyBanisterHook)
        return value to line
    }

    private val KV = Regex("""(\w+)=([^\s(]+)""")

    fun parseFunnel(line: String): EffortFunnel? {
        if (!line.startsWith("effort score ")) return null
        val m = KV.findAll(line).associate { it.groupValues[1] to it.groupValues[2] }
        fun num(k: String) = m[k]?.takeIf { it != "n/a" }?.toDouble()
        val zones = (0..5).map { num("z$it") }
        return EffortFunnel(
            hrSamples = m["hr"]?.toInt() ?: return null,
            enough = m["enough"] == "true",
            hrMax = num("hrMax") ?: return null,
            hrMaxProvided = line.contains("(provided)"),
            restingHr = num("rhr") ?: return null,
            reserve = num("reserve") ?: return null,
            method = m["method"] ?: return null,
            trimp = num("trimp"),
            effort = num("strain"),
            zoneMinutes = if (zones.all { it != null }) zones.map { it!! } else null,
        )
    }

    /**
     * The Load trace for [day]. [live] is today's live-funnel (value, line) when the hero has one;
     * [recomputed] is the calendar-day recompute. The live funnel is used only when it is the value the
     * hero shows (effectiveEffort takes the larger of live and stored), else the recompute stands in.
     */
    fun load(
        days: List<DailyMetric>,
        day: String,
        shown: Double?,
        live: Pair<Double?, String?>?,
        recomputed: Pair<Double?, String?>?,
        quiet: io.demonad.monolith.analytics.PersonalQuietTrace? = null,
    ): LoadTrace {
        val useLive = live?.first != null && shown != null && live.first == shown && live.second != null
        val (value, line, source) = when {
            useLive -> Triple(live!!.first, live.second, EffortSource.LIVE_TODAY)
            recomputed != null -> Triple(recomputed.first, recomputed.second, EffortSource.DAY_RECOMPUTE)
            else -> Triple(null, null, null)
        }
        val r = ReadinessEngine.evaluate(days, today = day)
        val signal = r.signals.firstOrNull { it.key == "acwr" }
        val evidence = signal?.evidence as? ReadinessEngine.Evidence.TrainingLoad
        return LoadTrace(
            day = day, shown = shown, effort = value, source = source,
            funnel = line?.let(::parseFunnel), line = line,
            acute = evidence?.acute, chronic = evidence?.chronic, acwr = r.acwr, acwrBand = signal?.detailRes,
            quiet = quiet?.takeIf { line?.let(::parseFunnel)?.method == "banister" },
        )
    }

    /** ReadinessEngine.zSignal for HRV, step for step, kept as fields. */
    fun hrv(days: List<DailyMetric>, day: String): HrvTrace {
        val sorted = days.sortedBy { it.day }
        val value = sorted.firstOrNull { it.day == day }?.avgHrv
        val baseline = sorted.filter { it.day < day }.takeLast(HRV_BASELINE_WINDOW).mapNotNull { it.avgHrv }
        val empty = HrvTrace(day, value, baseline.size, null, null, null, null, null, null, null)
        if (value == null || baseline.size < HRV_MIN_BASELINE) return empty
        val state = Baselines.foldHistory(
            baseline.map { ln(maxOf(it, 1.0)) }, Baselines.readinessHRVLnCfg, rejectHardOutliers = false)
        if (!state.usable) return empty
        val sigma = maxOf(1.253 * state.spread, 1e-9)
        val lnValue = ln(maxOf(value, 1.0))
        val z = (lnValue - state.baseline) / sigma
        val flag = when {
            z >= 0.5 -> ReadinessEngine.Flag.GOOD
            z >= -0.5 -> ReadinessEngine.Flag.NEUTRAL
            z >= -1.0 -> ReadinessEngine.Flag.WATCH
            else -> ReadinessEngine.Flag.BAD
        }
        return HrvTrace(day, value, baseline.size, lnValue, state.baseline, state.spread, sigma, z,
            exp(state.baseline), flag)
    }
}
