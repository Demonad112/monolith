package io.demonad.monolith.instruments

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.noop.data.DailyMetric
import com.noop.ui.Metrics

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
 */
@Composable
fun InstrumentHero(
    days: List<DailyMetric>,
    day: String,
    readiness: Double?,
    effort: Double?,
    modifier: Modifier = Modifier,
    onReadinessTap: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val reading = remember(days, day) { PhaseSpace.reading(days, day) }
    val phase = TrainingPhasePrefs.phase
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Metrics.space8)) {
        AutonomicPhaseSpaceMatrix(reading = reading.copy(readiness = readiness, strain = effort), phase = phase, onClick = onReadinessTap)
        DualRailTensionBars(readiness = readiness, strain = effort, acwr = reading.acwr, phase = phase)
        PhaseSwitcher(selected = phase, onSelect = { TrainingPhasePrefs.set(context, it) })
    }
}
