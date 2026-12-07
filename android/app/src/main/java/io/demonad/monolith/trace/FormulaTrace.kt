package io.demonad.monolith.trace

import com.noop.analytics.BaselineState
import com.noop.analytics.RecoveryScorerTrace
import com.noop.analytics.RestScorer
import com.noop.data.DailyMetric

// FormulaTrace (MONOLITH Phase 5): the working behind a headline score, read from upstream's own trace
// functions. No new math lives here. Each builder hands upstream's side-effect-free trace the SAME
// inputs the engine's scorer reads, and the trace returns the scorer's own result verbatim, so the
// drawer can never show a number the score was not computed from:
//
//  * Readiness  -> RecoveryScorerTrace.recoveryTrace, fed exactly what IntelligenceEngine.recomputeRecovery
//                  feeds RecoveryScorer.recovery (Rest composite / 100 as the sleep term, falling back to
//                  efficiency; resp baseline only when usable). Baselines come from the one Charge-baseline
//                  funnel the Today readouts already share (AppViewModel.chargeBaselines).
//  * Restoration -> RestScorer.subScoreLine, fed exactly what RestScorer.restFromDaily feeds rest(), the
//                  path that writes the persisted sleep_performance series.
//
// The parsers below only read the trace text into fields for display. FormulaTraceTest pins both
// builders to the engine's score and the parsed fields to the trace.

/** One baseline line: `charge baseline <metric> mean=.. spread=.. nValid=.. status=..`. */
data class TraceBaseline(val metric: String, val mean: Double, val spread: Double, val nValid: Int, val status: String)

/** One weighted term: `charge term <name> z=.. w=.. (<note>)`. */
data class TraceTerm(val name: String, val z: Double, val weight: Double, val note: String) {
    /** The term's share of the weighted sum, z x w, before renormalisation. */
    val contribution: Double get() = z * weight
}

data class ReadinessTrace(
    val day: String,
    /** RecoveryScorer.recovery for these inputs, unrounded. Null when the scorer returns no score. */
    val score: Double?,
    val baselines: List<TraceBaseline>,
    val terms: List<TraceTerm>,
    val dropped: List<String>,
    val totalWeight: Double?,
    val compositeZ: Double?,
    val band: String?,
    val nilReason: String?,
    /** The detected-not-applied parasympathetic-saturation note, verbatim, when it fires. */
    val saturation: String?,
    /** Upstream's trace lines, verbatim, for the raw view. */
    val lines: List<String>,
)

data class RestorationTrace(
    val day: String,
    /** RestScorer.restFromDaily for this row: the persisted sleep_performance value for a computed night. */
    val composite: Double?,
    /** Sub-scores parsed from RestScorer.subScoreLine: name -> (score 0..1, weight). */
    val parts: List<Pair<String, Pair<Double, Double>>>,
    val deepFactor: Double?,
    val line: String?,
)

object FormulaTrace {

    /**
     * The Readiness trace for [daily] against the shared Charge baselines. Returns a trace with a
     * nilReason, not null, when a hard input is missing, mirroring the engine's own early null.
     */
    fun readiness(
        daily: DailyMetric,
        hrvBaseline: BaselineState?,
        restingHRBaseline: BaselineState?,
        respBaseline: BaselineState?,
    ): ReadinessTrace {
        val hrv = daily.avgHrv
        val rhr = daily.restingHr
        if (hrv == null || rhr == null || hrvBaseline == null) {
            return ReadinessTrace(
                day = daily.day, score = null, baselines = emptyList(), terms = emptyList(),
                dropped = emptyList(), totalWeight = null, compositeZ = null, band = null,
                nilReason = "missingInput", saturation = null, lines = emptyList(),
            )
        }
        // The same sleep-quality term IntelligenceEngine.recomputeRecovery builds.
        val restQuality = RestScorer.restFromDaily(daily)?.let { it / 100.0 } ?: daily.efficiency
        val (score, lines) = RecoveryScorerTrace.recoveryTrace(
            hrv = hrv,
            rhr = rhr.toDouble(),
            resp = daily.respRateBpm,
            hrvBaseline = hrvBaseline,
            rhrBaseline = restingHRBaseline,
            // The engine only ever hands the scorer a usable respiration baseline.
            respBaseline = respBaseline?.takeIf { it.usable },
            sleepPerf = restQuality,
            skinTempDev = daily.skinTempDevC,
        )
        return parseReadiness(daily.day, score, lines)
    }

    /** The Restoration trace for [daily], on the path that writes the persisted sleep_performance value. */
    fun restoration(daily: DailyMetric): RestorationTrace {
        val composite = RestScorer.restFromDaily(daily)
        val tstMin = daily.totalSleepMin
        val eff = daily.efficiency
        if (composite == null || tstMin == null || eff == null) {
            return RestorationTrace(daily.day, null, emptyList(), null, null)
        }
        val deepS = (daily.deepMin ?: 0.0) * 60.0
        val remS = (daily.remMin ?: 0.0) * 60.0
        // restFromDaily passes no sleep need and no consistency, so neither does the trace.
        val line = RestScorer.subScoreLine(
            tstSeconds = tstMin * 60.0, inBedSeconds = tstMin * 60.0, efficiency = eff,
            restorativeSeconds = deepS + remS, needHours = RestScorer.defaultSleepNeedHours,
            consistency = null, deepSeconds = deepS, groupFragments = 1, groupInBedSeconds = tstMin * 60.0,
        )
        return parseRestoration(daily.day, composite, line)
    }

    private val KV = Regex("""(\w+)=(-?[0-9.]+(?:E-?[0-9]+)?|\w+)""")

    private fun kv(s: String): Map<String, String> = KV.findAll(s).associate { it.groupValues[1] to it.groupValues[2] }

    fun parseReadiness(day: String, score: Double?, lines: List<String>): ReadinessTrace {
        val baselines = ArrayList<TraceBaseline>()
        val terms = ArrayList<TraceTerm>()
        var dropped = emptyList<String>()
        var totalWeight: Double? = null
        var compositeZ: Double? = null
        var band: String? = null
        var nilReason: String? = null
        var saturation: String? = null
        for (raw in lines) {
            val line = raw.removePrefix("charge ")
            when {
                line.startsWith("baseline ") -> {
                    val metric = line.removePrefix("baseline ").substringBefore(' ')
                    val m = kv(line)
                    baselines.add(TraceBaseline(
                        metric, m["mean"]!!.toDouble(), m["spread"]!!.toDouble(),
                        m["nValid"]!!.toInt(), m["status"]!!,
                    ))
                }
                line.startsWith("term ") -> {
                    val name = line.removePrefix("term ").substringBefore(' ')
                    val m = kv(line.substringBefore('('))
                    terms.add(TraceTerm(name, m["z"]!!.toDouble(), m["w"]!!.toDouble(),
                        line.substringAfter('(', "").removeSuffix(")")))
                }
                line.startsWith("nilTerm ") ->
                    dropped = line.substringAfter("dropped=[").substringBefore(']')
                        .split(',').filter { it.isNotBlank() }
                line.startsWith("renorm ") -> {
                    val m = kv(line.substringBefore('('))
                    totalWeight = m["totalWeight"]?.toDouble()
                    compositeZ = m["compositeZ"]?.toDouble()
                }
                line.startsWith("score=") -> band = kv(line.substringBefore('('))["band"]
                line.startsWith("nilScore ") -> nilReason = kv(line)["reason"]
                line.startsWith("saturation ") -> saturation = line
            }
        }
        return ReadinessTrace(day, score, baselines, terms, dropped, totalWeight, compositeZ, band,
            nilReason, saturation, lines)
    }

    fun parseRestoration(day: String, composite: Double, line: String): RestorationTrace {
        // "rest composite=.. dur=a*wDur=b eff=a*wEff=b restor=a*wRestor=b deepFactor=.. consist=a*wConsist=b .."
        val parts = Regex("""(dur|eff|restor|consist)=([0-9.]+)\*w\w+=([0-9.]+)""").findAll(line).map {
            it.groupValues[1] to (it.groupValues[2].toDouble() to it.groupValues[3].toDouble())
        }.toList()
        val deep = Regex("""deepFactor=([0-9.]+)""").find(line)?.groupValues?.get(1)?.toDouble()
        return RestorationTrace(day, composite, parts, deep, line)
    }
}
