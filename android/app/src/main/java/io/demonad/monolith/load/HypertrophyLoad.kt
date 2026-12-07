package io.demonad.monolith.load

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.noop.data.WorkoutRow
import com.noop.ingest.LiftingImporter

/**
 * Hypertrophy load (MONOLITH Phase 5, EXPERIMENTAL, default off): the mechanical channel that
 * heart-rate Systemic Load cannot see.
 *
 * Heart-rate TRIMP under-reads resistance training, because heart rate stays low between sets. This
 * readout sits BESIDE Systemic Load and never changes it. It reports two figures the user can redo by
 * hand from their own imported lifting log:
 *
 *  * 7-day volume load (Σ weight x reps over working sets, the figure upstream's LiftingImporter already
 *    computes and records on each Strength session), and
 *  * that week against the average week of the 28 days before it (a progression read, not a risk score).
 *
 * Deliberately NOT done, for upstream's stated reasons (LiftMetrics header, AGENTS.md):
 *  * no conversion of sets into a cardiovascular-strain equivalent, and nothing fed into Systemic Load,
 *    Readiness, the phase-space state or any alert;
 *  * no injury-risk wording on the ratio.
 *
 * Source: workout rows with upstream's Strength sport token. Their volume is parsed from the note
 * LiftingImporter writes ("… volume load 12,400 kg …"); HypertrophyLoadTest round-trips the importer's
 * own formatter so a change to that text fails a test instead of reading as zero.
 */
object HypertrophyLoad {
    private const val DAY = 86_400L
    private val VOLUME = Regex("""volume load ([0-9,]+) kg""")

    /** The volume load recorded in a LiftingImporter note, in kg, or null when the note has none. */
    fun volumeFromNote(note: String?): Double? =
        note?.let { VOLUME.find(it) }?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()

    data class Reading(
        val sessions7: Int,
        val volume7Kg: Double,
        val minutes7: Double,
        /** Mean weekly volume over the 28 days before the current week; null with no sessions there. */
        val priorWeeklyAvgKg: Double?,
        /** volume7Kg / priorWeeklyAvgKg; null when there is no prior baseline. */
        val ratio: Double?,
    )

    /** Pure: the reading at [nowSec] from [workouts] (any sources; non-Strength rows are ignored). */
    fun reading(workouts: List<WorkoutRow>, nowSec: Long): Reading {
        val lifts = workouts.filter { it.sport == LiftingImporter.SPORT && it.startTs <= nowSec }
        val weekStart = nowSec - 7 * DAY
        val priorStart = weekStart - 28 * DAY
        val week = lifts.filter { it.startTs > weekStart }
        val prior = lifts.filter { it.startTs in (priorStart + 1)..weekStart }
        val v7 = week.sumOf { volumeFromNote(it.notes) ?: 0.0 }
        val min7 = week.sumOf { (it.durationS ?: (it.endTs - it.startTs).toDouble()) / 60.0 }
        val priorAvg = if (prior.isEmpty()) null else prior.sumOf { volumeFromNote(it.notes) ?: 0.0 } / 4.0
        val ratio = priorAvg?.takeIf { it > 0.0 }?.let { v7 / it }
        return Reading(week.size, v7, min7, priorAvg, ratio)
    }

    /** How far back [reading] needs workouts. */
    const val LOOKBACK_SECONDS: Long = 35 * DAY
}

/** Device-local opt-in in `noop_prefs`; snapshot state so the Today hero follows the switch live. */
object HypertrophyLoadPrefs {
    private const val FILE = "noop_prefs"
    private const val KEY = "monolith.hypertrophyLoad"

    var enabled by mutableStateOf(false)
        private set

    fun load(ctx: Context) {
        enabled = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(ctx: Context, value: Boolean) {
        enabled = value
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}
