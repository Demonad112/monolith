package io.demonad.monolith.instruments

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.noop.analytics.Baselines
import com.noop.analytics.ReadinessEngine
import com.noop.data.DailyMetric
import io.demonad.monolith.ReadinessAsOf
import java.time.LocalDate
import kotlin.math.ln

/**
 * The training phase the instruments judge load against. Each phase sets the acute:chronic workload
 * ratio (ACWR) ceiling above which load reads as past maximum recoverable volume (MRV). Display-only:
 * it moves the MRV marker on the instruments and nothing else, so no score anywhere changes.
 */
enum class TrainingPhase(val storageValue: String, val mrvCeilingAcwr: Double) {
    /** Progressive overload. */
    HYPERTROPHY("hypertrophy", 1.50),
    /** Energy deficit: preserve the nervous system, so the ceiling tightens. */
    CUT("cut", 1.30),
    /** Peak week and taper. */
    STAGE("stage", 1.05);

    companion object {
        fun fromStorage(raw: String?): TrainingPhase = entries.firstOrNull { it.storageValue == raw } ?: HYPERTROPHY
    }
}

/** Device-local training-phase preference in `noop_prefs`, mirrored in snapshot state. Deliberately
 *  outside the `.noopbak` whitelist: it changes no stored number. */
object TrainingPhasePrefs {
    private const val FILE = "noop_prefs"
    private const val KEY = "monolith.trainingPhase"

    var phase by mutableStateOf(TrainingPhase.HYPERTROPHY)
        private set

    fun load(ctx: Context) {
        phase = TrainingPhase.fromStorage(
            ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null))
    }

    fun set(ctx: Context, value: TrainingPhase) {
        phase = value
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, value.storageValue).apply()
    }
}

/** One day on the phase-space plane. */
data class PhaseSpacePoint(val day: String, val acwr: Double, val hrvZ: Double)

/** Where the latest point sits. [CALIBRATING] when ACWR or the HRV baseline isn't available yet. */
enum class PhaseState { BURNOUT, PRIMED, SUPERCOMP, DETRAIN, CALIBRATING }

/** Everything the three instruments draw, resolved once so they can't disagree with each other. */
data class InstrumentReading(
    val day: String,
    /** Charge / Readiness score 0..100 for [day], or null if unscored. */
    val readiness: Double?,
    /** Stored Effort / Systemic Load for [day], NOOP's native 0..100 axis. */
    val strain: Double?,
    val acwr: Double?,
    val hrvZ: Double?,
    /** Oldest first, at most [PhaseSpace.TRAJECTORY_DAYS] points, only days where both axes exist. */
    val trajectory: List<PhaseSpacePoint>,
    val readinessLevel: ReadinessEngine.Level,
) {
    fun state(phase: TrainingPhase): PhaseState = PhaseSpace.classify(acwr, hrvZ, readinessLevel, phase)
    fun overMrv(phase: TrainingPhase): Boolean = acwr != null && acwr > phase.mrvCeilingAcwr
}

/**
 * Builds [InstrumentReading]s from upstream's daily rows with upstream's own math. No new physiology:
 * - ACWR comes from [ReadinessEngine.evaluate] as of each day, through [ReadinessAsOf] (7-day vs 28-day
 *   mean strain), so each trajectory point carries its own day's load.
 * - The HRV z-score repeats `ReadinessEngine.zSignal` for HRV step for step: ln domain, trailing 30
 *   nights before the day, Winsorized-EWMA fold with [Baselines.readinessHRVLnCfg] and hard-outlier
 *   rejection off, sigma = 1.253 x spread. A unit test pins it against the engine's HRV flag.
 */
object PhaseSpace {
    const val TRAJECTORY_DAYS = 7
    private const val BASELINE_WINDOW = 30
    private const val MIN_BASELINE = 7

    /** HRV z-score for [day] (positive = better than baseline), or null with too little history. */
    fun hrvZ(days: List<DailyMetric>, day: String): Double? {
        val sorted = days.sortedBy { it.day }
        val value = sorted.firstOrNull { it.day == day }?.avgHrv ?: return null
        val baseline = sorted.filter { it.day < day }.takeLast(BASELINE_WINDOW).mapNotNull { it.avgHrv }
        if (baseline.size < MIN_BASELINE) return null
        val state = Baselines.foldHistory(
            baseline.map { ln(maxOf(it, 1.0)) }, Baselines.readinessHRVLnCfg, rejectHardOutliers = false)
        if (!state.usable) return null
        val sigma = maxOf(1.253 * state.spread, 1e-9)
        return (ln(maxOf(value, 1.0)) - state.baseline) / sigma
    }

    fun reading(days: List<DailyMetric>, day: String): InstrumentReading {
        val row = days.firstOrNull { it.day == day }
        val readiness = ReadinessAsOf.evaluate(days, day)
        val anchor = LocalDate.parse(day)
        val trajectory = (TRAJECTORY_DAYS - 1 downTo 0).mapNotNull { back ->
            val d = anchor.minusDays(back.toLong()).toString()
            val acwr = if (d == day) readiness.acwr else ReadinessAsOf.evaluate(days, d).acwr
            val z = hrvZ(days, d)
            if (acwr != null && z != null) PhaseSpacePoint(d, acwr, z) else null
        }
        return InstrumentReading(
            day = day,
            readiness = row?.recovery,
            strain = row?.strain,
            acwr = readiness.acwr,
            hrvZ = hrvZ(days, day),
            trajectory = trajectory,
            readinessLevel = readiness.level,
        )
    }

    /**
     * BURNOUT uses the same cut-offs upstream's Readiness card already shows, so the two never disagree:
     * HRV z below -1.0 is upstream's BAD flag, and RUNDOWN is upstream's "several signals down". The
     * MONOLITH addition is the phase's ACWR ceiling. Then the quadrant: ACWR at or above 0.9 with HRV at
     * or above baseline is PRIMED, below 0.9 with HRV up is SUPERCOMP, anything else DETRAIN.
     */
    fun classify(acwr: Double?, hrvZ: Double?, level: ReadinessEngine.Level, phase: TrainingPhase): PhaseState {
        if (acwr == null || hrvZ == null) return PhaseState.CALIBRATING
        return when {
            acwr > phase.mrvCeilingAcwr || hrvZ < -1.0 || level == ReadinessEngine.Level.RUNDOWN -> PhaseState.BURNOUT
            hrvZ >= 0.0 && acwr >= 0.90 -> PhaseState.PRIMED
            hrvZ >= 0.0 -> PhaseState.SUPERCOMP
            else -> PhaseState.DETRAIN
        }
    }
}
