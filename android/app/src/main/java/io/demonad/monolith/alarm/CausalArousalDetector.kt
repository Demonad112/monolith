package io.demonad.monolith.alarm

import kotlin.math.sqrt

/**
 * B3 causal arousal detector (Lab toggle `monolith.lab.causalAlarm`). An immutable state machine over
 * 30 s epochs that only ever looks at the past: [step] folds one epoch into a [State] and returns the
 * verdict for that epoch, so the verdict at t cannot change when later data arrives (prefix invariance).
 *
 * Evidence, per epoch inside the wake window:
 * - HR above the night's p10 baseline (seeded from tonight's stored HR before the window) by
 *   [HR_RISE_BPM], held for [PERSIST_EPOCHS] consecutive epochs (required);
 * - short-window RMSSD from the epoch's live RR below [RMSSD_DROP] x the night's baseline RMSSD (adds
 *   confidence);
 * - stored gravity motion, only when fresh (adds confidence).
 * It decides only whether to ask for an EARLIER wake. Firing goes through upstream's
 * `SmartAlarmScheduler.advanceTo`, which clamps to [windowStart, deadline] and only moves earlier; the
 * hard alarm and the strap's own alarm are untouched. REM/NREM classification is out of scope.
 */
object CausalArousalDetector {
    const val EPOCH_SEC = 30L
    const val HR_RISE_BPM = 6.0
    const val PERSIST_EPOCHS = 4
    const val RMSSD_DROP = 0.70
    const val STALE_SEC = 60L
    const val MIN_BASELINE_MIN = 60
    const val MIN_RR_BEATS = 10
    const val MOTION_THRESHOLD = 0.05

    /** The night's seeded baseline: HR p10 (bpm) and median 5-min RMSSD (ms), from stored data. */
    data class Baseline(val hrP10: Double, val rmssd: Double?, val minutes: Int)

    /** One 30 s epoch. [hr] null: no HR in the epoch. [motion] null or ![motionFresh]: motion unknown. */
    data class Epoch(
        val endTs: Long,
        val hr: Double?,
        val rrMs: List<Double> = emptyList(),
        val motion: Double? = null,
        val motionFresh: Boolean = false,
        val worn: Boolean = true,
        /** Seconds since the newest live sample, as of [endTs]. */
        val dataAgeSec: Long = 0,
    )

    sealed interface Verdict {
        data class Aroused(val runSec: Long, val confidence: Double) : Verdict
        object Settled : Verdict
        data class Abstain(val reason: Reason) : Verdict
    }

    enum class Reason { OFF_WRIST, STALE, WARMUP, THIN_COVERAGE }

    data class State(val baseline: Baseline?, val run: Int = 0, val lastTs: Long = Long.MIN_VALUE)

    fun start(baseline: Baseline?): State = State(baseline)

    fun step(s: State, e: Epoch): Pair<State, Verdict> {
        require(e.endTs > s.lastTs) { "epochs must be strictly increasing" }
        val b = s.baseline
        val verdict: Verdict
        val run: Int
        when {
            !e.worn -> { run = 0; verdict = Verdict.Abstain(Reason.OFF_WRIST) }
            e.dataAgeSec > STALE_SEC -> { run = 0; verdict = Verdict.Abstain(Reason.STALE) }
            b == null || b.minutes < MIN_BASELINE_MIN -> { run = 0; verdict = Verdict.Abstain(Reason.WARMUP) }
            e.hr == null -> { run = 0; verdict = Verdict.Abstain(Reason.THIN_COVERAGE) }
            else -> {
                val above = e.hr >= b.hrP10 + HR_RISE_BPM
                run = if (above) s.run + 1 else 0
                verdict = if (run >= PERSIST_EPOCHS) {
                    var conf = 0.5
                    val r = rmssd(e.rrMs)
                    if (r != null && b.rmssd != null && r < RMSSD_DROP * b.rmssd) conf += 0.25
                    if (e.motionFresh && (e.motion ?: 0.0) >= MOTION_THRESHOLD) conf += 0.25
                    Verdict.Aroused(run * EPOCH_SEC, conf)
                } else Verdict.Settled
            }
        }
        return State(b, run, e.endTs) to verdict
    }

    /** Verdicts for a whole stream, in order (the fold [step] defines). */
    fun run(baseline: Baseline?, epochs: List<Epoch>): List<Verdict> {
        var s = start(baseline)
        return epochs.map { e -> step(s, e).also { s = it.first }.second }
    }

    /** RMSSD over adjacent beats; null below [MIN_RR_BEATS]. */
    fun rmssd(rr: List<Double>): Double? {
        if (rr.size < MIN_RR_BEATS) return null
        var sum = 0.0
        for (i in 1 until rr.size) { val d = rr[i] - rr[i - 1]; sum += d * d }
        return sqrt(sum / (rr.size - 1))
    }

    /**
     * Baseline from tonight's stored 1 Hz HR and RR before the window: HR p10 and the median of 5-min
     * RMSSDs. [minutes] counts minutes that carry HR.
     */
    fun seedBaseline(hr: List<Pair<Long, Int>>, rr: List<Pair<Long, Int>>): Baseline? {
        val bpm = hr.map { it.second }.filter { it > 0 }.sorted()
        if (bpm.isEmpty()) return null
        val p10 = bpm[((bpm.size - 1) * 0.10).toInt()].toDouble()
        val minutes = hr.map { it.first / 60 }.distinct().size
        val windows = rr.groupBy { it.first / 300 }.values
            .mapNotNull { w -> rmssd(w.sortedBy { it.first }.map { it.second.toDouble() }.filter { it in 300.0..2000.0 }) }
            .sorted()
        val rmssdMed = if (windows.isEmpty()) null else windows[windows.size / 2]
        return Baseline(p10, rmssdMed, minutes)
    }
}
