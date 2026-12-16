package io.demonad.monolith.ui

import com.noop.analytics.Baselines
import com.noop.analytics.ChargeBaselines
import com.noop.analytics.ReadinessEngine
import com.noop.data.DailyMetric
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure helpers behind the MONOLITH screens: day selection, rolling baselines, load ratio and
 * formatting. No Android, no Compose, so every number a screen shows is unit-tested here.
 *
 * Nothing here scores anything: the scores themselves (Readiness, Systemic Load, Restoration) come from
 * upstream's engines through [DailyMetric] and `RestScorer.restFromDaily`. This layer only compares
 * a day against its own history.
 */
object MonolithReadouts {

    /** Days of history a baseline uses. */
    const val BASELINE_DAYS = 30

    /** Fewer than this many prior values and a baseline is not shown at all. */
    const val MIN_BASELINE_SAMPLES = 4

    /** Mean and standard deviation of a series, or null when there are too few samples. */
    data class Baseline(val mean: Double, val sd: Double, val n: Int) {
        val low: Double get() = mean - sd
        val high: Double get() = mean + sd
    }

    fun baseline(values: List<Double?>, minSamples: Int = MIN_BASELINE_SAMPLES): Baseline? {
        val v = values.filterNotNull().filter { it.isFinite() }
        if (v.size < minSamples) return null
        val mean = v.average()
        val sd = if (v.size > 1) sqrt(v.sumOf { (it - mean) * (it - mean) } / (v.size - 1)) else 0.0
        return Baseline(mean, sd, v.size)
    }

    /** Rows sorted newest first, one per day key (the first occurrence wins). */
    fun newestFirst(days: List<DailyMetric>): List<DailyMetric> =
        days.sortedByDescending { it.day }.distinctBy { it.day }

    /** The [BASELINE_DAYS] days strictly before [day], newest first. */
    fun priorWindow(days: List<DailyMetric>, day: String, size: Int = BASELINE_DAYS): List<DailyMetric> =
        newestFirst(days).filter { it.day < day }.take(size)

    /**
     * Acute:chronic load ratio for [day] and the band it falls in, both taken from [ReadinessEngine]'s
     * evaluation of that day, with the acute and chronic mean loads behind the ratio: the engine is the
     * one ACWR resolver (it also feeds the readiness signals and Coach), so the ratio and its status word
     * cannot disagree with the full dashboard. The engine reads load as of [day], so a past day in the day
     * strip shows that day's load, not today's. Null while the engine has too little
     * load history to compute a ratio.
     */
    fun loadFor(days: List<DailyMetric>, day: String): LoadReading? {
        val r = ReadinessEngine.evaluate(days, today = day)
        val ratio = r.acwr ?: return null
        val signal = r.signals.firstOrNull { it.key == "acwr" } ?: return null
        val means = signal.evidence as? ReadinessEngine.Evidence.TrainingLoad ?: return null
        val band = when (signal.detailRes) {
            ReadinessEngine.Copy.TODAY_READINESS_LOAD_RAMPING_DOWN -> LoadBand.RAMPING_DOWN
            ReadinessEngine.Copy.TODAY_READINESS_LOAD_SWEET_SPOT -> LoadBand.SWEET_SPOT
            ReadinessEngine.Copy.TODAY_READINESS_LOAD_BUILDING_FAST -> LoadBand.BUILDING_FAST
            ReadinessEngine.Copy.TODAY_READINESS_LOAD_SPIKING -> LoadBand.SPIKING
            else -> return null
        }
        return LoadReading(ratio, band, acute = means.acute, chronic = means.chronic)
    }

    /**
     * The main sleep that belongs to wake-day [dayKey]: the longest session ending on that local date.
     * Daily rows are keyed by wake day, so pairing by end date keeps a card's session-derived figures
     * (bed/wake clock, in-bed time, hypnogram) on the same night as the row's totals. Null when no
     * session ends that day: a card then shows nothing rather than another night's session.
     */
    fun <S> sessionForWakeDay(
        sessions: List<S>,
        dayKey: String,
        zone: java.time.ZoneId,
        startOf: (S) -> Long,
        endOf: (S) -> Long,
    ): S? = sessions
        .filter { java.time.Instant.ofEpochSecond(endOf(it)).atZone(zone).toLocalDate().toString() == dayKey }
        .maxByOrNull { endOf(it) - startOf(it) }

    /** Signed delta of [value] from a baseline mean, rounded for display ("+12", "-3", "0"). */
    fun signedDelta(value: Double, mean: Double, decimals: Int = 0): String {
        val d = value - mean
        val s = if (decimals == 0) d.roundToInt().toString() else String.format(Locale.US, "%.${decimals}f", d)
        return if (d > 0 && !s.startsWith("+")) "+$s" else if (s == "-0" || s == "-0.0") s.drop(1) else s
    }

    /** Minutes as "7h 42m". */
    fun hm(minutes: Double?): String {
        if (minutes == null || !minutes.isFinite() || minutes < 0) return "--"
        val m = minutes.roundToInt()
        return "${m / 60}h ${(m % 60).toString().padStart(2, '0')}m"
    }

    /** Minute-of-day as "06:30". */
    fun clock(minuteOfDay: Int): String {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    /** Efficiency stored either as a 0..1 fraction or a 0..100 percentage, as a percentage. */
    fun efficiencyPct(eff: Double?): Double? = when {
        eff == null || !eff.isFinite() -> null
        eff <= 1.0 -> eff * 100.0
        else -> eff
    }

    /** Whether a value sits outside mean +/- 2 SD of its baseline. */
    fun outOfRange(value: Double, b: Baseline): Boolean = b.sd > 0 && abs(value - b.mean) > 2 * b.sd

    /**
     * Skin temperature deviation for display. The column is bimodal upstream (#1636): strap rows store a
     * deviation, some imports store an absolute wrist temperature. Anything beyond +/-5 C is not a
     * deviation, so it is not shown as one.
     */
    fun skinTempDeviation(v: Double?): Double? = v?.takeIf { it.isFinite() && abs(it) <= 5.0 }

    fun fmt(v: Double, decimals: Int): String = String.format(Locale.US, "%.${decimals}f", v)

    /**
     * The newest night that carries any overnight vital (HRV, resting HR, SpO2, respiratory rate, skin
     * temperature), else the newest row. Today's row exists as soon as the phone syncs steps or calories,
     * before the night is scored; "last night's vitals" must not read that empty row as "--".
     */
    fun latestNight(days: List<DailyMetric>): DailyMetric? {
        val sorted = newestFirst(days)
        return sorted.firstOrNull {
            it.avgHrv != null || it.restingHr != null || it.spo2Pct != null || it.respRateBpm != null ||
                skinTempDeviation(it.skinTempDevC) != null
        } ?: sorted.firstOrNull()
    }

    /**
     * Y2: the HRV baseline is still seeded by imported vendor nights. [importedNights] take part until
     * [ownTarget] valid own nights exist; [ownNights] is the count so far.
     */
    data class Seed(val importedNights: Int, val ownNights: Int, val ownTarget: Int)

    /**
     * The seed state from the one Charge-baseline resolver ([com.noop.ui.AppViewModel.chargeBaselines],
     * `hrvHistory`); no second resolver. Null when the history is not seeded by import (handed off, no
     * import in the window, or the Y1 Lab own-only switch on), so no seed line can show.
     */
    fun seed(h: ChargeBaselines.History?, ownTarget: Int = Baselines.minNightsTrust): Seed? =
        h?.takeIf { it.seededByImport && it.importedNights > 0 }?.let { Seed(it.importedNights, it.ownValidNights, ownTarget) }

    /** What the Readiness pillar can honestly say about a day (X3), plus the import-seed flag (Y2). */
    sealed class ReadinessState {
        /** Non-null (SEEDED) while the baseline this state was judged against is seeded by imported nights. */
        open val seed: Seed? get() = null
        val seeded: Boolean get() = seed != null

        /** Fewer than [MIN_BASELINE_SAMPLES] prior nights with HRV: the baseline is still building. */
        object Building : ReadinessState()

        /** The baseline exists but this day has no score. [lastScored] is the newest prior scored day key. */
        data class NoNight(val day: String, val lastScored: String?, override val seed: Seed? = null) : ReadinessState()

        data class Scored(override val seed: Seed? = null) : ReadinessState()
    }

    /**
     * [prior] is the day's prior window ([priorWindow]). Scored when the row carries a readiness score;
     * otherwise NO_NIGHT once the HRV baseline exists (same bar as the tiles' baseline), else BUILDING.
     * [seed] ([seed]) marks Scored / NO_NIGHT as SEEDED; BUILDING has no baseline to be seeded.
     */
    fun readinessState(day: DailyMetric?, prior: List<DailyMetric>, seed: Seed? = null): ReadinessState = when {
        day?.recovery?.isFinite() == true -> ReadinessState.Scored(seed)
        day == null || baseline(prior.map { it.avgHrv }) == null -> ReadinessState.Building
        else -> ReadinessState.NoNight(day.day, newestFirst(prior).firstOrNull { it.recovery?.isFinite() == true }?.day, seed)
    }

    /** A string resource and its format args. */
    data class Copy(val res: Int, val args: List<Any> = emptyList())

    /**
     * Y2 brief lines for a seeded baseline: "Compared against N imported nights until 14 own nights (X so far)."
     * then the way out (Recalibrate restarts from tonight, or the Y1 Lab switch). Empty when not seeded.
     */
    fun seedCopy(state: ReadinessState): List<Copy> {
        val s = state.seed ?: return emptyList()
        return listOf(
            Copy(com.noop.R.string.m_brief_readiness_seed, listOf(s.importedNights, s.ownTarget, s.ownNights)),
            Copy(com.noop.R.string.m_brief_readiness_seed_pointer),
        )
    }

    /** "Dec 6" from a day key; the key itself if it does not parse. */
    fun shortDay(dayKey: String): String =
        runCatching { java.time.LocalDate.parse(dayKey).format(java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.US)) }
            .getOrDefault(dayKey)

    /** Sleep total with no stage detail and no Restoration score: say so instead of "0m deep". */
    fun sleepWithoutStages(day: DailyMetric?, restoration: Double?): Boolean =
        day?.totalSleepMin != null && day.deepMin == null && day.remMin == null && restoration == null

    /** Fraction of a 0..100 score for a ring. */
    fun ring(score: Double?): Float? = score?.takeIf { it.isFinite() }?.let { (it / 100.0).coerceIn(0.0, 1.0).toFloat() }
}

/** The readiness engine's training-load band for an ACWR value. */
enum class LoadBand { RAMPING_DOWN, SWEET_SPOT, BUILDING_FAST, SPIKING }

/**
 * One day's ACWR, its band, and the engine's [acute] (7-row) and [chronic] (28-row) mean loads it is
 * the ratio of, resolved together by [MonolithReadouts.loadFor].
 */
data class LoadReading(val acwr: Double, val band: LoadBand, val acute: Double, val chronic: Double)
