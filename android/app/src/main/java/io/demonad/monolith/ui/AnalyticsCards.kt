package io.demonad.monolith.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.noop.NoopApplication
import com.noop.R
import com.noop.data.WhoopRepository
import com.noop.data.DailyMetric
import com.noop.data.RrInterval
import io.demonad.monolith.analytics.AlertnessForecast
import io.demonad.monolith.analytics.CvhrScreen
import io.demonad.monolith.analytics.IllnessCusum
import io.demonad.monolith.analytics.OverreachingConjunction
import io.demonad.monolith.analytics.PercentileOfYou
import io.demonad.monolith.analytics.Prsa
import io.demonad.monolith.analytics.SleepRegularity
import androidx.compose.runtime.remember
import io.demonad.monolith.shift.ShiftWork
import io.demonad.monolith.shift.ShiftWorkPrefs
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import io.demonad.monolith.trace.MetricEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Phase C cards: one envelope each. A value shows its line; an abstention shows its reason in plain words, never a
 * stand-in number. [note] is the card's fixed caveat and is always shown. Reasons go through [AbstainText].
 */
@Composable
fun EnvelopeCard(title: String, env: MetricEnvelope<*>?, valueLine: String?, note: String) {
    MPlate {
        Kicker(title, env?.method, ObsidianPalette.slate)
        val line = when (env) {
            null -> "--"
            is MetricEnvelope.Abstain -> stringResource(R.string.m_env_abstain, AbstainText.of(env.reason))
            is MetricEnvelope.Value -> valueLine ?: "--"
        }
        Text(line, style = MonolithText.mono, color = ObsidianPalette.bone)
        Text(note, style = MonolithText.monoSmall, color = ObsidianPalette.slate, modifier = Modifier.padding(top = 6.dp))
    }
}

internal fun strapOf(context: Context): String {
    val app = context.applicationContext as NoopApplication
    return app.sourceCoordinator.activeDeviceId.value ?: app.activeDeviceId
}

/** C1 resolver: the last 4 days of stored main sleeps plus the next Shift-Work Mode target sleep. */
object AlertnessResolver {
    suspend fun now(context: Context): MetricEnvelope<AlertnessForecast.Trough> = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        val now = Instant.now().epochSecond
        val sessions = runCatching {
            WhoopRepository.from(context).sleepSessionsMerged(strapOf(context), now - 4 * 86_400L, now)
        }.getOrDefault(emptyList())
        val past = sessions.mapNotNull { s ->
            val st = s.startTsAdjusted ?: s.startTs
            if (s.endTs > st) AlertnessForecast.Episode(st, s.endTs) else null
        }
        val planned = AlertnessForecast.nextPlanned(now, zone, ShiftWorkPrefs.targetSleepHour, ShiftWorkPrefs.sleepLengthHours)
        AlertnessForecast.forecast(past, listOf(planned), now, zone)
    }
}

@Composable
fun AlertnessCard() {
    if (!ShiftWorkPrefs.enabled) return
    val context = LocalContext.current
    val env by produceState<MetricEnvelope<AlertnessForecast.Trough>?>(null, ShiftWorkPrefs.targetSleepHour, ShiftWorkPrefs.sleepLengthHours) {
        value = runCatching { AlertnessResolver.now(context) }.getOrNull()
    }
    val zone = ZoneId.systemDefault()
    fun clock(t: Long) = Instant.ofEpochSecond(t).atZone(zone).let { ShiftWork.clock(it.hour + it.minute / 60.0) }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        stringResource(R.string.m_alert_line, clock(it.windowStartSec), clock(it.windowEndSec), clock(it.minAtSec))
    }
    EnvelopeCard(stringResource(R.string.m_alert_title), env, line, stringResource(R.string.m_alert_note))
}

/** C2: Drift Audit slow-creep CUSUM over the same merged daily rows the Vitals tab shows. */
@Composable
fun DriftCusumCard(days: List<DailyMetric>, today: String?) {
    val env = remember(days, today) {
        today?.let { t -> IllnessCusum.evaluate(days.map { IllnessCusum.Day(it.day, it.restingHr?.toDouble(), it.avgHrv) }, t) }
    }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        stringResource(
            if (it.flagged) R.string.m_cusum_flag else R.string.m_cusum_clear,
            "%.1f".format(it.rhrSum), "%.1f".format(it.hrvSum), "%.0f".format(IllnessCusum.H),
        )
    }
    EnvelopeCard(stringResource(R.string.m_cusum_title), env, line, stringResource(R.string.m_cusum_note))
}

/**
 * D2: load ratio and multi-night resting HR, reported together. Co-occurrence wording only: the card never
 * says the load caused the resting-HR rise.
 */
@Composable
fun OverreachingCard(days: List<DailyMetric>, today: String?) {
    val env = remember(days, today) {
        today?.let { t ->
            OverreachingConjunction.evaluate(days.map { OverreachingConjunction.Day(it.day, it.restingHr?.toDouble(), it.strain) }, t)
        }
    }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        val res = when (it.state) {
            OverreachingConjunction.State.BOTH -> R.string.m_ovr_both
            OverreachingConjunction.State.LOAD_ONLY -> R.string.m_ovr_load
            OverreachingConjunction.State.RHR_ONLY -> R.string.m_ovr_rhr
            OverreachingConjunction.State.NEITHER -> R.string.m_ovr_neither
        }
        stringResource(res, "%.2f".format(it.acwr), it.raisedNights, it.recentNights)
    }
    EnvelopeCard(stringResource(R.string.m_ovr_title), env, line, stringResource(R.string.m_ovr_note))
}

/**
 * C3/C5 resolver: the wake day's main sleep (same pick as the Sleep tab), its stored R-R over the session
 * window, B2-cleaned per gap-free segment, for PRSA (C3) and the CVHR screen (C5).
 */
object PrsaResolver {
    suspend fun forWakeDay(context: Context, dayKey: String): MetricEnvelope<Prsa.Capacity> = withContext(Dispatchers.Default) {
        val beats = nightBeats(context, dayKey)
        Prsa.fromBeats(beats.map { it.ts }, beats.map { it.rrMs.toDouble() })
    }

    /** The wake day's main-sleep R-R, time-ascending; empty when there is no session. */
    private suspend fun nightBeats(context: Context, dayKey: String): List<RrInterval> {
        val strap = strapOf(context)
        val repo = WhoopRepository.from(context)
        val zone = ZoneId.systemDefault()
        val wake = LocalDate.parse(dayKey)
        val all = runCatching {
            repo.sleepSessionsMerged(strap, wake.minusDays(1).atStartOfDay(zone).toEpochSecond(),
                wake.plusDays(1).atStartOfDay(zone).toEpochSecond())
        }.getOrDefault(emptyList())
        val session = MonolithReadouts.sessionForWakeDay(all, dayKey, zone, { it.startTs }, { it.endTs })
        return session?.let { s ->
            runCatching { repo.rrIntervalsUnion(strap, s.startTs, s.endTs, limit = 200_000) }.getOrDefault(emptyList())
        }.orEmpty().sortedBy { it.ts }
    }

    /** C5 reads the same night's beats. */
    suspend fun cvhrForWakeDay(context: Context, dayKey: String): MetricEnvelope<CvhrScreen.Screen> = withContext(Dispatchers.Default) {
        val beats = nightBeats(context, dayKey)
        CvhrScreen.fromBeats(beats.map { it.ts }, beats.map { it.rrMs.toDouble() })
    }
}

/** C3: deceleration capacity for the newest night, on the Vitals tab beside the HRV trend. */
@Composable
fun PrsaCard(dayKey: String?) {
    val context = LocalContext.current
    val env by produceState<MetricEnvelope<Prsa.Capacity>?>(null, dayKey) {
        value = dayKey?.let { runCatching { PrsaResolver.forWakeDay(context, it) }.getOrNull() }
    }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        stringResource(R.string.m_prsa_line, "%.1f".format(it.dc), "%.1f".format(it.ac), it.anchors)
    }
    EnvelopeCard(stringResource(R.string.m_prsa_title), env, line, stringResource(R.string.m_prsa_note))
}

/** C4 resolver: every stored sleep (naps included, as SRI counts them) over the regularity window. */
object SleepRegularityResolver {
    suspend fun now(context: Context): MetricEnvelope<SleepRegularity.Rhythm> = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val from = today.minusDays(SleepRegularity.MAX_DAYS + 2L).atStartOfDay(zone).toEpochSecond()
        val sessions = runCatching {
            WhoopRepository.from(context).sleepSessionsMerged(strapOf(context), from, Instant.now().epochSecond)
        }.getOrDefault(emptyList())
        val episodes = sessions.mapNotNull { s ->
            val st = s.startTsAdjusted ?: s.startTs
            if (s.endTs > st) SleepRegularity.Episode(st, s.endTs) else null
        }
        SleepRegularity.evaluate(episodes, today, zone)
    }
}

/** C4: sleep regularity (SRI) and rest-activity rhythm on the Sleep tab. */
@Composable
fun SleepRegularityCard() {
    val context = LocalContext.current
    val env by produceState<MetricEnvelope<SleepRegularity.Rhythm>?>(null) {
        value = runCatching { SleepRegularityResolver.now(context) }.getOrNull()
    }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        stringResource(
            R.string.m_sri_line,
            "%.0f".format(it.sri), "%.2f".format(it.interdailyStability), "%.2f".format(it.intradailyVariability),
            "%02d:00".format(it.l5StartHour), "%.2f".format(it.relativeAmplitude), it.days,
        )
    }
    EnvelopeCard(stringResource(R.string.m_sri_title), env, line, stringResource(R.string.m_sri_note))
}

/** C5 (Lab, default off): cyclic heart-rate variation per hour for the newest night, on the Sleep tab. */
@Composable
fun CvhrCard(dayKey: String?) {
    val context = LocalContext.current
    val env by produceState<MetricEnvelope<CvhrScreen.Screen>?>(null, dayKey) {
        value = dayKey?.let { runCatching { PrsaResolver.cvhrForWakeDay(context, it) }.getOrNull() }
    }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        stringResource(R.string.m_cvhr_line, "%.1f".format(it.perHour), it.cycles, "%.1f".format(it.hoursAnalysed))
    }
    EnvelopeCard(stringResource(R.string.m_cvhr_title), env, line, stringResource(R.string.m_cvhr_note))
}

/**
 * D1: today's position among your own last 90 days, one bar per metric. The bar is the percentile, drawn
 * in one neutral colour for every metric: it states position, not a grade.
 */
@Composable
fun PercentileOfYouCard(days: List<DailyMetric>, today: String?) {
    val rows = remember(days, today) {
        if (today == null) emptyList() else {
            fun of(pick: (DailyMetric) -> Double?) = PercentileOfYou.evaluate(days.associate { it.day to pick(it) }, today)
            listOf(
                R.string.m_pct_recovery to of { it.recovery },
                R.string.m_pct_hrv to of { it.avgHrv?.takeIf { v -> v > 0 } },
                R.string.m_pct_rhr to of { it.restingHr?.takeIf { v -> v > 0 }?.toDouble() },
                R.string.m_pct_sleep to of { it.totalSleepMin?.takeIf { v -> v > 0 } },
                R.string.m_pct_strain to of { it.strain },
            )
        }
    }
    MPlate {
        val window = rows.maxOfOrNull { (_, env) -> (env as? MetricEnvelope.Value)?.value?.days ?: 0 } ?: 0
        Kicker(stringResource(R.string.m_pct_title), stringResource(R.string.m_pct_days, window), ObsidianPalette.slate)
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for ((label, env) in rows) {
                val v = (env as? MetricEnvelope.Value)?.value
                MBar(
                    stringResource(label), ObsidianPalette.ash, ((v?.percentile ?: 0.0) / 100.0).toFloat(), ObsidianPalette.silver,
                    v?.let { "P%.0f".format(it.percentile) } ?: "--", labelWidth = 70.dp,
                )
            }
        }
        for ((label, env) in rows) {
            if (env !is MetricEnvelope.Abstain) continue
            Text(stringResource(R.string.m_pct_abstain, stringResource(label), AbstainText.of(env.reason)),
                style = MonolithText.monoSmall, color = ObsidianPalette.slate, modifier = Modifier.padding(top = 4.dp))
        }
        Text(stringResource(R.string.m_pct_note), style = MonolithText.monoSmall, color = ObsidianPalette.slate, modifier = Modifier.padding(top = 6.dp))
    }
}
