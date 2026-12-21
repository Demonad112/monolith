package io.demonad.monolith.instruments

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.noop.R
import com.noop.analytics.ChargeBaselines
import com.noop.data.DailyMetric
import com.noop.data.HrSample
import io.demonad.monolith.trace.EffortRecompute
import com.noop.data.WorkoutRow
import com.noop.ui.Metrics
import com.noop.ui.NoopType
import com.noop.ui.Palette
import io.demonad.monolith.load.HypertrophyLoad
import io.demonad.monolith.load.HypertrophyLoadPrefs
import io.demonad.monolith.trace.FormulaTraceDrawer
import java.util.Locale

/** Which Today hero to draw: upstream's Charge / Effort / Rest rings, or the MONOLITH instruments. */
enum class TodayHeroStyle(val storageValue: String) {
    RINGS("rings"),
    INSTRUMENTS("instruments");

    companion object {
        fun fromStorage(raw: String?): TodayHeroStyle = entries.firstOrNull { it.storageValue == raw } ?: RINGS
    }
}

/** Device-local display preference in `noop_prefs`, mirrored in snapshot state so the switch is live. */
object TodayHeroPrefs {
    private const val FILE = "noop_prefs"
    private const val KEY = "monolith.todayHero"

    var style by mutableStateOf(TodayHeroStyle.RINGS)
        private set

    fun load(ctx: Context) {
        style = TodayHeroStyle.fromStorage(
            ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null))
        TrainingPhasePrefs.load(ctx)
    }

    fun set(ctx: Context, value: TodayHeroStyle) {
        style = value
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, value.storageValue).apply()
    }
}

/**
 * The alternate Today hero: the phase-space matrix over the tension rails, with the training-phase
 * switch. [day] is the day key Today is showing. [readiness] and [effort] are the values Today already
 * resolved for its rings (upstream `displayMetric.recovery` and `effortForDay`, #1001), passed in rather
 * than re-read, so the instruments and the rings can never show two different numbers.
 *
 * Tapping the matrix opens the FormulaTrace drawer for [displayDay], fed upstream's shared Charge
 * baselines ([chargeBaselines]) and the ring values ([readiness], [restoration]) so it can flag a day
 * whose shown score did not come from the formula. [onOpenContributors] reaches upstream's breakdown.
 * [loadWorkouts] feeds the experimental mechanical-load panel (Hypertrophy phase, opt-in).
 */
@Composable
fun InstrumentHero(
    days: List<DailyMetric>,
    day: String,
    readiness: Double?,
    effort: Double?,
    modifier: Modifier = Modifier,
    displayDay: DailyMetric? = null,
    chargeBaselines: ChargeBaselines.Resolved? = null,
    restoration: Double? = null,
    onOpenContributors: (() -> Unit)? = null,
    loadWorkouts: (suspend (fromSec: Long, toSec: Long) -> List<WorkoutRow>)? = null,
    liveEffort: Pair<Double?, String?>? = null,
    loadHr: (suspend (fromSec: Long, toSec: Long) -> List<HrSample>)? = null,
) {
    val context = LocalContext.current
    val reading = remember(days, day) { PhaseSpace.reading(days, day) }
    val phase = TrainingPhasePrefs.phase
    var showTrace by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Metrics.space8)) {
        AutonomicPhaseSpaceMatrix(
            reading = reading.copy(readiness = readiness, strain = effort),
            phase = phase,
            onClick = if (displayDay != null) ({ showTrace = true }) else onOpenContributors,
        )
        DualRailTensionBars(
            readiness = readiness, strain = effort, acwr = reading.acwr, phase = phase,
            effortScale = com.noop.ui.UnitPrefs.effortScale(context),
        )
        if (phase == TrainingPhase.HYPERTROPHY && HypertrophyLoadPrefs.enabled && loadWorkouts != null) {
            MechanicalLoadPanel(loadWorkouts)
        }
        PhaseSwitcher(selected = phase, onSelect = { TrainingPhasePrefs.set(context, it) })
    }
    if (showTrace && displayDay != null) {
        FormulaTraceDrawer(
            day = displayDay,
            baselines = chargeBaselines,
            shownReadiness = readiness,
            shownRestoration = restoration,
            onDismiss = { showTrace = false },
            onOpenContributors = onOpenContributors?.let { open -> { showTrace = false; open() } },
            days = days,
            shownEffort = effort,
            liveEffort = liveEffort,
            recomputeEffort = loadHr?.let { read -> { EffortRecompute.forDay(context, displayDay, read) } },
        )
    }
}

/** Experimental: 7-day lifting volume beside Systemic Load. Display only; see [HypertrophyLoad]. */
@Composable
private fun MechanicalLoadPanel(loadWorkouts: suspend (Long, Long) -> List<WorkoutRow>) {
    var mech by remember { mutableStateOf<HypertrophyLoad.Reading?>(null) }
    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis() / 1000L
        mech = runCatching {
            HypertrophyLoad.reading(loadWorkouts(now - HypertrophyLoad.LOOKBACK_SECONDS, now), now)
        }.getOrNull()
    }
    val m = mech ?: return
    InstrumentPanel(title = stringResource(R.string.monolith_mech_title)) {
        if (m.sessions7 == 0) {
            Text(stringResource(R.string.monolith_mech_none), style = NoopType.footnote, color = Palette.textTertiary)
        } else {
            Text(
                stringResource(R.string.monolith_mech_week, kg(m.volume7Kg), m.sessions7, m.minutes7.toInt()),
                style = NoopType.mono, color = Palette.textPrimary,
            )
            val prior = m.priorWeeklyAvgKg
            if (prior != null && m.ratio != null) {
                Text(
                    stringResource(R.string.monolith_mech_ratio, kg(prior), String.format(Locale.US, "%.2f", m.ratio)),
                    style = NoopType.mono, color = Palette.textSecondary,
                )
            } else {
                Text(stringResource(R.string.monolith_mech_no_prior), style = NoopType.footnote, color = Palette.textTertiary)
            }
        }
        Text(stringResource(R.string.monolith_mech_footnote), style = NoopType.footnote, color = Palette.textTertiary)
    }
}

private fun kg(v: Double): String = String.format(Locale.US, "%,d", Math.round(v))
