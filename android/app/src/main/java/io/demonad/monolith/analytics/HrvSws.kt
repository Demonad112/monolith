package io.demonad.monolith.analytics

import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.SleepStager
import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope

/**
 * F1 (Lab toggle `monolith.lab.hrvSws`): nightly RMSSD from the 5-minute windows staged as slow-wave
 * sleep (N3, the stager's "deep"), falling back to the pooled whole-night mean of window RMSSDs.
 *
 * Method, from papers only:
 * - RMSSD per window is the Task Force (1996) definition, computed upstream by `sessionHrvWindows`
 *   (range + ectopic cleaning, gap-aware, >= 20 clean beats per window); this engine only chooses which
 *   windows are averaged.
 * - Why SWS: HRV reproducibility depends on sleep stage, and is highest in stable, slow-wave sleep, so a
 *   night summarised from SWS windows varies less from night to night than one mixing REM and light
 *   sleep (Herzig et al. 2017, Front. Physiol. 8:1100; Task Force, Circulation 93:1043, 1996, for the
 *   RMSSD definition and the short-term 5-minute window).
 *
 * The three thresholds below are engineering choices, not published values: [MIN_WINDOWS] (30 min of
 * valid windows) is the least evidence for any value, [MIN_SWS_WINDOWS] (15 min) the least SWS evidence
 * before the fallback applies. They are pinned by tests and open to tuning from wear data.
 *
 * Window pooling is an unweighted mean of window RMSSDs, the same statistic upstream uses per session.
 * SWS staging on a wrist device is itself an estimate (see `SleepStageBounds`); this changes which
 * windows count, it does not make the stage labels more certain. Pure Kotlin.
 */
object HrvSws {
    const val METHOD = "hrv-sws/v1"
    const val MIN_WINDOWS = 6
    const val MIN_SWS_WINDOWS = 3
    private const val SWS_STAGE = "deep"

    enum class Source { SWS, POOLED }

    data class Night(val rmssd: Double, val source: Source, val windows: Int, val swsWindows: Int)

    fun evaluate(windows: List<SleepStager.HrvWindow>): MetricEnvelope<Night> {
        val valid = windows.filter { it.rmssd != null && it.rmssd.isFinite() }
        val sws = valid.filter { it.stage == SWS_STAGE }
        val ev = mutableListOf(
            Evidence("valid_windows", valid.size.toDouble(), "windows", "need $MIN_WINDOWS"),
            Evidence("sws_windows", sws.size.toDouble(), "windows", "need $MIN_SWS_WINDOWS for SWS"),
        )
        if (valid.size < MIN_WINDOWS) {
            return MetricEnvelope.Abstain(
                AbstainReason("thin_coverage", listOf("have" to valid.size.toString(), "need" to MIN_WINDOWS.toString())),
                METHOD, ev,
            )
        }
        val useSws = sws.size >= MIN_SWS_WINDOWS
        val picked = if (useSws) sws else valid
        val mean = picked.sumOf { it.rmssd!! } / picked.size
        ev += Evidence("rmssd", mean, "ms", if (useSws) "mean of SWS windows" else "pooled whole night")
        val night = Night(mean, if (useSws) Source.SWS else Source.POOLED, valid.size, sws.size)
        return MetricEnvelope.Value(
            night, METHOD,
            if (useSws) MetricEnvelope.Status.TRUSTED else MetricEnvelope.Status.CALIBRATING,
            evidence = ev,
        )
    }

    /** The installed hook: the engine's value, or null (abstain) so upstream's night stays. */
    class Hook : HrvAnalyzer.NightlyHrvHook {
        override fun night(windows: List<SleepStager.HrvWindow>): HrvAnalyzer.NightlyHrvReading? =
            (evaluate(windows) as? MetricEnvelope.Value)?.value?.let {
                HrvAnalyzer.NightlyHrvReading(it.rmssd, it.source.name.lowercase())
            }
    }
}
