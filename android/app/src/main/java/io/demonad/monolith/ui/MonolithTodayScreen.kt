package io.demonad.monolith.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.R
import com.noop.analytics.RestScorer
import com.noop.data.DailyMetric
import com.noop.ui.AppViewModel
import com.noop.ui.CaloriesResolver
import com.noop.ui.EffortScale
import com.noop.ui.Palette
import com.noop.ui.UnitFormatter
import com.noop.ui.UnitPrefs
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Navigation the MONOLITH tabs hand back to AppRoot. Every target is an existing upstream route. */
data class MonolithNav(
    val toTab: (MonolithTab) -> Unit,
    val push: (String) -> Unit,
    val openDevices: () -> Unit,
    val openBreathe: () -> Unit,
)

private enum class Pillar { READINESS, LOAD, RESTORATION }

@Composable
fun MonolithTodayScreen(vm: AppViewModel, nav: MonolithNav) {
    val context = LocalContext.current
    val today by vm.today.collectAsStateWithLifecycle()
    val recent by vm.recentDays.collectAsStateWithLifecycle()

    // Day strip: the newest row is "today"; step back through up to six earlier days that have a row.
    val days = remember(today, recent) { MonolithReadouts.newestFirst(listOfNotNull(today) + recent) }
    var offset by remember { mutableIntStateOf(0) }
    val maxBack = (days.size - 1).coerceIn(0, 6)
    if (offset > maxBack) offset = maxBack
    val day: DailyMetric? = days.getOrNull(offset)
    val prior = remember(days, day) { day?.let { MonolithReadouts.priorWindow(days, it.day) }.orEmpty() }
    // ACWR has ONE resolver: the readiness engine's, which also feeds the readiness signals and Coach.
    // Both the Load pillar and the Load card read this value, so they cannot disagree with each other
    // or with the full dashboard for the same day.
    val loadReading = remember(days, day) { day?.let { MonolithReadouts.loadFor(days, it.day) } }

    // Systemic Load: the one MONOLITH resolver, shared with the Live tab (see rememberSystemicLoad).
    val load = rememberSystemicLoad(vm, day, isToday = offset == 0)
    // Calories: imported-first per day (upstream #616), so the tile agrees with the calorie detail screen.
    val calories by androidx.compose.runtime.produceState(emptyMap<String, CaloriesResolver.Reading>(), days) {
        value = DailyCalories.load(vm)
    }
    val effortScale = UnitPrefs.effortScale(context)
    val readiness = day?.recovery
    val restoration = day?.let { RestScorer.restFromDaily(it) }
    // Y2: the seed state describes today's baseline (the resolver anchors on today), so only the newest day shows it.
    val chargeBaselines by vm.chargeBaselines.collectAsStateWithLifecycle()
    val seed = if (offset == 0) MonolithReadouts.seed(chargeBaselines?.hrvHistory) else null
    val readinessState = MonolithReadouts.readinessState(day, prior, seed)

    var pillar by remember { mutableStateOf(Pillar.READINESS) }
    // Strap sync chip (X2): same LiveState fields and data-withheld verdict as the Live tab's sync line.
    val live by vm.live.collectAsStateWithLifecycle()
    val syncChip = SyncStatus.chip(SyncStatus.inputs(live, rememberDataWithheldState(vm)), System.currentTimeMillis() / 1000L)

    LazyColumn(
        Modifier.fillMaxSize().background(ObsidianPalette.void),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DayStrip(
                label = day?.let { dayLabel(it.day, offset == 0) } ?: stringResource(R.string.m_no_data_yet),
                canBack = offset < maxBack, canForward = offset > 0,
                onBack = { offset++ }, onForward = { offset-- },
            )
        }
        if (syncChip != null) item { SyncChip(syncChip, Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
        item {
            EvenRow {
                PillarPlate(
                    name = stringResource(R.string.m_readiness), value = readiness?.let { "${it.toInt()}%" } ?: "--",
                    sub = pillarSub(readiness, readinessState),
                    fraction = MonolithReadouts.ring(readiness),
                    ringColor = readiness?.let { MonolithSkin.readinessTint(it) } ?: ObsidianPalette.slate,
                    active = pillar == Pillar.READINESS, onClick = { pillar = Pillar.READINESS }, modifier = Modifier.weight(1f),
                )
                PillarPlate(
                    name = stringResource(R.string.m_load), value = load?.let { UnitFormatter.effortDisplay(it, effortScale) } ?: "--",
                    sub = stringResource(R.string.m_of_scale, UnitFormatter.effortScaleMax(effortScale)),
                    fraction = MonolithReadouts.ring(load), ringColor = ObsidianPalette.crimsonHover,
                    active = pillar == Pillar.LOAD, onClick = { pillar = Pillar.LOAD }, modifier = Modifier.weight(1f),
                )
                PillarPlate(
                    name = stringResource(R.string.m_restoration), value = restoration?.let { "${it.toInt()}%" } ?: "--",
                    sub = MonolithReadouts.hm(day?.totalSleepMin),
                    fraction = MonolithReadouts.ring(restoration), ringColor = ObsidianPalette.silver,
                    active = pillar == Pillar.RESTORATION, onClick = { pillar = Pillar.RESTORATION }, modifier = Modifier.weight(1f),
                )
            }
        }
        item { PillarBrief(pillar, day, prior, readinessState, loadReading?.acwr, load, effortScale, restoration, nav) }
        item { LiveStrip(vm) }
        item {
            EvenRow(gap = 6.dp) {
                QuickButton(Icons.AutoMirrored.Filled.DirectionsRun, stringResource(R.string.m_q_workout), { nav.toTab(MonolithTab.LIVE) },
                    Modifier.weight(1f), iconTint = ObsidianPalette.crimsonHover)
                QuickButton(Icons.Filled.EditNote, stringResource(R.string.m_q_log), { nav.push(MonolithRoutes.PROTOCOL_LOG) }, Modifier.weight(1f))
                QuickButton(Icons.Filled.Air, stringResource(R.string.m_q_breathe), nav.openBreathe, Modifier.weight(1f))
                QuickButton(Icons.Filled.Alarm, stringResource(R.string.m_q_alarm), { nav.push(MonolithRoutes.ALARMS) }, Modifier.weight(1f))
            }
        }
        item { MetricsGrid(day, prior, calories, nav) }
        item { LoadCard(loadReading, effortScale) }
        item {
            MetalButton(stringResource(R.string.m_full_dashboard), onClick = { nav.push(MonolithRoutes.TODAY_FULL) },
                modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DayStrip(label: String, canBack: Boolean, canForward: Boolean, onBack: () -> Unit, onForward: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(ObsidianPalette.plate).border(1.dp, ObsidianPalette.border).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, enabled = canBack) {
            Icon(Icons.Filled.ChevronLeft, stringResource(R.string.m_prev_day), tint = if (canBack) ObsidianPalette.ash else ObsidianPalette.border)
        }
        Text(label, style = MonolithText.mono.copy(fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)),
            color = ObsidianPalette.silver, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = onForward, enabled = canForward) {
            Icon(Icons.Filled.ChevronRight, stringResource(R.string.m_next_day), tint = if (canForward) ObsidianPalette.ash else ObsidianPalette.border)
        }
    }
}

/** Pillar sub: NO NIGHT first, then the Y2 seed count ("Seeded 3/14"), then the score band or Calibrating. */
@Composable
private fun pillarSub(readiness: Double?, state: MonolithReadouts.ReadinessState): String {
    val seed = state.seed
    return when {
        state is MonolithReadouts.ReadinessState.NoNight -> readinessSub(state)
        seed != null -> stringResource(R.string.m_seeded_sub, seed.ownNights, seed.ownTarget)
        readiness != null -> Palette.recoveryState(readiness)
        else -> readinessSub(state)
    }
}

/** Pillar/brief badge when there is no readiness score: NO NIGHT once the baseline exists. */
@Composable
private fun readinessSub(state: MonolithReadouts.ReadinessState): String =
    if (state is MonolithReadouts.ReadinessState.NoNight) stringResource(R.string.m_no_night) else stringResource(R.string.m_calibrating)

@Composable
private fun readinessNone(state: MonolithReadouts.ReadinessState): String = when (state) {
    is MonolithReadouts.ReadinessState.NoNight -> state.lastScored?.let {
        stringResource(R.string.m_brief_readiness_no_night, MonolithReadouts.shortDay(state.day), MonolithReadouts.shortDay(it))
    } ?: stringResource(R.string.m_brief_readiness_no_night_never, MonolithReadouts.shortDay(state.day))
    else -> stringResource(R.string.m_brief_readiness_none)
}

@Composable
private fun dayLabel(dayKey: String, isNewest: Boolean): String {
    val d = runCatching { LocalDate.parse(dayKey) }.getOrNull() ?: return dayKey
    val s = d.format(DateTimeFormatter.ofPattern("EEE, MMM dd", Locale.US)).uppercase(Locale.US)
    return if (isNewest && d == LocalDate.now()) stringResource(R.string.m_day_live, s) else stringResource(R.string.m_day_archive, s)
}

@Composable
private fun PillarBrief(
    pillar: Pillar,
    day: DailyMetric?,
    prior: List<DailyMetric>,
    readinessState: MonolithReadouts.ReadinessState,
    acwr: Double?,
    load: Double?,
    scale: EffortScale,
    restoration: Double?,
    nav: MonolithNav,
) {
    val hrvB = MonolithReadouts.baseline(prior.map { it.avgHrv })
    val rhrB = MonolithReadouts.baseline(prior.map { it.restingHr?.toDouble() })
    val (kicker, badge, body) = when (pillar) {
        Pillar.READINESS -> {
            val r = day?.recovery
            Triple(
                stringResource(R.string.m_brief_readiness),
                if (r != null && readinessState.seeded) stringResource(R.string.m_seeded)
                else r?.let { Palette.recoveryState(it) } ?: readinessSub(readinessState),
                (if (r == null) readinessNone(readinessState)
                else buildString {
                    append(stringResource(R.string.m_brief_readiness_score, r.toInt()))
                    val hrv = day.avgHrv
                    if (hrv != null && hrvB != null) append(" ").append(stringResource(R.string.m_brief_hrv,
                        hrv.toInt(), MonolithReadouts.signedDelta(hrv, hrvB.mean), hrvB.n))
                    val rhr = day.restingHr
                    if (rhr != null && rhrB != null) append(" ").append(stringResource(R.string.m_brief_rhr,
                        rhr, MonolithReadouts.signedDelta(rhr.toDouble(), rhrB.mean)))
                }) + MonolithReadouts.seedCopy(readinessState).map { " " + stringResource(it.res, *it.args.toTypedArray()) }
                    .joinToString(""),
            )
        }
        Pillar.LOAD -> {
            Triple(
                stringResource(R.string.m_brief_load),
                acwr?.let { stringResource(R.string.m_acwr, MonolithReadouts.fmt(it, 2)) } ?: stringResource(R.string.m_acwr_pending),
                if (load == null) stringResource(R.string.m_brief_load_none)
                else stringResource(R.string.m_brief_load_body, UnitFormatter.effortDisplay(load, scale), UnitFormatter.effortScaleMax(scale)),
            )
        }
        Pillar.RESTORATION -> {
            val eff = MonolithReadouts.efficiencyPct(day?.efficiency)
            Triple(
                stringResource(R.string.m_brief_restoration),
                eff?.let { stringResource(R.string.m_efficiency_badge, it.toInt()) } ?: "--",
                if (day?.totalSleepMin == null) stringResource(R.string.m_brief_restoration_none)
                else if (MonolithReadouts.sleepWithoutStages(day, restoration))
                    stringResource(R.string.m_brief_restoration_no_stages, MonolithReadouts.hm(day.totalSleepMin))
                else stringResource(R.string.m_brief_restoration_body, MonolithReadouts.hm(day.totalSleepMin),
                    MonolithReadouts.hm(day.deepMin), MonolithReadouts.hm(day.remMin), restoration?.toInt()?.toString() ?: "--"),
            )
        }
    }
    MPlate {
        Kicker(kicker, badge, ObsidianPalette.crimsonHover)
        Text(body, style = MonolithText.body, color = ObsidianPalette.silver)
        ThresholdBar()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                hrvB?.let { stringResource(R.string.m_baseline_n, it.n) } ?: stringResource(R.string.m_baseline_building),
                style = MonolithText.mono, color = ObsidianPalette.ash,
            )
            // The link follows the AI Coach master switch, as the Coach tab does.
            if (com.noop.ui.BottomBarStyleStore.coachEnabled) {
                Text(stringResource(R.string.m_ask_coach), style = MonolithText.mono, color = ObsidianPalette.crimsonHover,
                    modifier = Modifier.clickable { nav.toTab(MonolithTab.COACH) })
            }
        }
    }
}

@Composable
private fun LiveStrip(vm: AppViewModel) {
    val live by vm.live.collectAsStateWithLifecycle()
    val bpm = live.heartRate?.takeIf { live.connected && it > 0 }
    val lastRr = live.rrRecent.lastOrNull()
    Column(
        Modifier.fillMaxWidth().background(ObsidianPalette.plate).border(1.dp, ObsidianPalette.border)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                Text(stringResource(R.string.m_live_strip), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                BpmReadout(bpm?.toString() ?: "--", stringResource(R.string.m_bpm))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.m_rr, lastRr?.toString() ?: "--"), style = MonolithText.mono, color = ObsidianPalette.silver)
                Text(
                    if (live.connected) stringResource(R.string.m_link_up) else stringResource(R.string.m_link_down),
                    style = MonolithText.mono, color = if (live.connected) MonolithSkin.optimal else ObsidianPalette.slate,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        PulseTrace(bpm)
    }
}

@Composable
private fun MetricsGrid(day: DailyMetric?, prior: List<DailyMetric>, calories: Map<String, CaloriesResolver.Reading>, nav: MonolithNav) {
    val hrvB = MonolithReadouts.baseline(prior.map { it.avgHrv })
    val rhrB = MonolithReadouts.baseline(prior.map { it.restingHr?.toDouble() })
    val calB = MonolithReadouts.baseline(prior.map { calories[it.day]?.kcal })
    val temp = MonolithReadouts.skinTempDeviation(day?.skinTempDevC)
    val noBase = stringResource(R.string.m_baseline_building)
    val noNight = stringResource(R.string.m_no_night_scored)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EvenRow {
            val hrv = day?.avgHrv
            MetricTile(
                stringResource(R.string.m_hrv), Icons.Filled.ShowChart, hrv?.toInt()?.toString() ?: "--", "ms",
                when {
                    hrv != null && hrvB != null -> stringResource(R.string.m_vs_30d, MonolithReadouts.signedDelta(hrv, hrvB.mean), "ms")
                    hrvB != null -> noNight
                    else -> noBase
                },
                when { hrv == null || hrvB == null -> ObsidianPalette.ash; hrv < hrvB.low -> MonolithSkin.critical; else -> MonolithSkin.optimal },
                { nav.push("vital_detail/hrv") }, Modifier.weight(1f),
            )
            val rhr = day?.restingHr
            MetricTile(
                stringResource(R.string.m_rhr), Icons.Filled.Favorite, rhr?.toString() ?: "--", "bpm",
                when {
                    rhr != null && rhrB != null -> stringResource(R.string.m_vs_30d, MonolithReadouts.signedDelta(rhr.toDouble(), rhrB.mean), "bpm")
                    rhrB != null -> noNight
                    else -> noBase
                },
                when { rhr == null || rhrB == null -> ObsidianPalette.ash; rhr > rhrB.high -> MonolithSkin.critical; else -> MonolithSkin.optimal },
                { nav.push("vital_detail/rhr") }, Modifier.weight(1f),
            )
        }
        EvenRow {
            MetricTile(
                stringResource(R.string.m_skin_temp), Icons.Filled.Thermostat,
                temp?.let { (if (it > 0) "+" else "") + MonolithReadouts.fmt(it, 1) } ?: "--", "°C",
                if (temp == null) stringResource(R.string.m_no_reading) else if (kotlin.math.abs(temp) >= 0.5) stringResource(R.string.m_temp_elevated) else stringResource(R.string.m_temp_stable),
                when { temp == null -> ObsidianPalette.ash; kotlin.math.abs(temp) >= 0.5 -> MonolithSkin.warn; else -> MonolithSkin.optimal },
                { nav.push("vital_detail/skin") }, Modifier.weight(1f),
            )
            val cal = day?.let { calories[it.day] }
            val kcal = cal?.kcal
            MetricTile(
                stringResource(R.string.m_calories), Icons.Filled.LocalFireDepartment,
                kcal?.let { String.format(Locale.US, "%,d", it.toInt()) } ?: "--", "kcal",
                when {
                    kcal != null && calB != null -> stringResource(R.string.m_vs_30d, MonolithReadouts.signedDelta(kcal, calB.mean), "kcal")
                    cal == null -> stringResource(R.string.m_no_reading)
                    cal.source == CaloriesResolver.Source.STRAP_ESTIMATE -> stringResource(R.string.m_hr_estimate)
                    cal.source == CaloriesResolver.Source.HEALTH_CONNECT -> stringResource(R.string.m_src_health_connect)
                    else -> stringResource(R.string.m_src_apple_health)
                },
                if (cal == null) ObsidianPalette.ash else MonolithSkin.warn,
                { nav.push("vital_detail/active_kcal") }, Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LoadCard(reading: LoadReading?, scale: EffortScale) {
    val acwr = reading?.acwr
    MPlate {
        Kicker(stringResource(R.string.m_load_card), acwr?.let { stringResource(R.string.m_acwr, MonolithReadouts.fmt(it, 2)) })
        EvenRow(gap = 10.dp) {
            MInset(Modifier.weight(1f)) {
                Text(stringResource(R.string.m_load_7d), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                Text(reading?.let { UnitFormatter.effortDisplay(it.acute, scale) } ?: "--", style = MonolithText.readoutSmall,
                    color = ObsidianPalette.bone, modifier = Modifier.padding(top = 3.dp))
            }
            MInset(Modifier.weight(1f)) {
                Text(stringResource(R.string.m_load_status), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                val (word, color) = when (reading?.band) {
                    null -> stringResource(R.string.m_acwr_pending) to ObsidianPalette.ash
                    LoadBand.SPIKING -> stringResource(R.string.m_load_spike) to MonolithSkin.critical
                    LoadBand.BUILDING_FAST -> stringResource(R.string.m_load_building) to MonolithSkin.warn
                    LoadBand.SWEET_SPOT -> stringResource(R.string.m_load_productive) to MonolithSkin.optimal
                    LoadBand.RAMPING_DOWN -> stringResource(R.string.m_load_detraining) to MonolithSkin.warn
                }
                Text(word, style = MonolithText.readoutSmall, color = color, modifier = Modifier.padding(top = 3.dp))
            }
        }
        Text(stringResource(R.string.m_acwr_note), style = MonolithText.monoSmall, color = ObsidianPalette.slate, modifier = Modifier.padding(top = 8.dp))
    }
}
