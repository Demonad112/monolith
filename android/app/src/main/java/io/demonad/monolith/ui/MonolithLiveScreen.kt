package io.demonad.monolith.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.R
import com.noop.analytics.HrZones
import com.noop.ui.AppViewModel
import com.noop.ui.ProfileStore
import com.noop.ui.UnitFormatter
import com.noop.ui.UnitPrefs
import io.demonad.monolith.instruments.AutonomicPhaseSpaceMatrix
import io.demonad.monolith.instruments.DualRailTensionBars
import io.demonad.monolith.instruments.PhaseSpace
import io.demonad.monolith.instruments.TrainingPhasePrefs
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "01:02:03" from milliseconds. Pure, for tests. */
fun elapsedClock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}

/** Active milliseconds of a session: wall time since start, minus pauses, frozen while paused. */
fun activeMs(startMs: Long, pausedAtMs: Long?, pausedDurationMs: Long, nowMs: Long): Long =
    ((pausedAtMs ?: nowMs) - startMs - pausedDurationMs).coerceAtLeast(0)

@Composable
fun MonolithLiveScreen(vm: AppViewModel, nav: MonolithNav) {
    val context = LocalContext.current
    val live by vm.live.collectAsStateWithLifecycle()
    val workout by vm.activeWorkout.collectAsStateWithLifecycle()
    val workouts by vm.workouts.collectAsStateWithLifecycle()
    val effortScale = UnitPrefs.effortScale(context)
    val zoneSet = remember { ProfileStore.from(context).hrZoneSet }

    // Instruments for the newest day, read from the same funnels as the Today tab: the row's Readiness,
    // Systemic Load from the shared MONOLITH resolver, ACWR and the HRV z from PhaseSpace.
    val today by vm.today.collectAsStateWithLifecycle()
    val recent by vm.recentDays.collectAsStateWithLifecycle()
    val days = remember(today, recent) { MonolithReadouts.newestFirst(listOfNotNull(today) + recent) }
    val newest = days.firstOrNull()
    val load = rememberSystemicLoad(vm, newest, isToday = true)
    val reading = remember(days, newest?.day) { newest?.let { PhaseSpace.reading(days, it.day) } }

    // Ask the strap for realtime HR while this console is on screen, as upstream's Live screen does.
    DisposableEffect(Unit) {
        vm.requestRealtimeHr()
        onDispose { vm.releaseRealtimeHr() }
    }
    LaunchedEffect(Unit) { vm.loadWorkouts() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(workout?.startMs) {
        while (workout != null) { now = System.currentTimeMillis(); delay(1000) }
    }

    val bpm = live.heartRate?.takeIf { live.connected && it > 0 }
    val withheldVerdict = rememberDataWithheldState(vm)
    val withheld = dataWithheldCopy(withheldVerdict)
    val syncInputs = SyncStatus.inputs(live, withheldVerdict)
    val syncNowSec = System.currentTimeMillis() / 1000L
    val syncLine = SyncStatus.line(syncInputs, syncNowSec)
    val syncHint = SyncStatus.hint(syncInputs)
    val tiz = remember(workout?.samples?.size) { workout?.samples?.takeIf { it.size > 1 }?.let { HrZones.timeInZone(it, zoneSet) } }
    val zoneTotal = tiz?.seconds?.sum()?.takeIf { it > 0 }
    val currentZone = bpm?.let { zoneSet.zoneNumber(it.toDouble()) }

    LazyColumn(
        Modifier.fillMaxSize().background(ObsidianPalette.void),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MPlate(crimson = true) {
                Kicker(
                    stringResource(R.string.m_console, vm.activeDeviceName.collectAsStateWithLifecycle().value ?: stringResource(R.string.m_strap)),
                    when {
                        workout?.pausedAtMs != null -> stringResource(R.string.m_paused)
                        workout != null -> stringResource(R.string.m_recording)
                        live.connected -> stringResource(R.string.m_standby)
                        else -> stringResource(R.string.m_link_down)
                    },
                    ObsidianPalette.crimsonHover,
                )
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Column {
                        BpmReadout(bpm?.toString() ?: "--", stringResource(R.string.m_bpm), size = 34.sp)
                        Text(
                            currentZone?.takeIf { it in 1..5 }?.let { stringResource(R.string.m_zone_now, it) } ?: stringResource(R.string.m_below_zones),
                            style = MonolithText.mono, color = currentZone?.let { MonolithSkin.zone(it) } ?: ObsidianPalette.ash,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val w = workout
                        Text(
                            if (w == null) "00:00:00" else elapsedClock(activeMs(w.startMs, w.pausedAtMs, w.pausedDurationMs, now)),
                            style = MonolithText.readout.copy(fontSize = 18.sp), color = ObsidianPalette.bone,
                        )
                        Text(
                            stringResource(R.string.m_session_load, w?.let { UnitFormatter.effortDisplay(it.liveStrain, effortScale) } ?: "--"),
                            style = MonolithText.mono, color = ObsidianPalette.ash,
                        )
                    }
                }
                PulseTrace(bpm, heightDp = 62.dp, beatsShown = if (workout != null) 3.2f else 2.1f)
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (z in 5 downTo 1) {
                        val secs = tiz?.seconds?.getOrNull(z - 1) ?: 0.0
                        val frac = if (zoneTotal != null) (secs / zoneTotal).toFloat() else 0f
                        val zone = zoneSet.zones.getOrNull(z - 1)
                        MBar(
                            stringResource(R.string.m_zone_label, z), ObsidianPalette.silver, frac, MonolithSkin.zone(z),
                            if (zoneTotal != null) "${(frac * 100).toInt()}%" else zone?.let { "${it.lower.toInt()}+" } ?: "--",
                            labelWidth = 32.dp, valueWidth = 44.dp,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val w = workout
                if (w == null) {
                    EvenRow {
                        MetalButton(stringResource(R.string.m_start_session), onClick = { vm.startWorkout() }, cta = true,
                            enabled = live.connected, modifier = Modifier.weight(1f))
                        MetalButton(stringResource(if (live.connected) R.string.m_sync_now else R.string.m_connect),
                            onClick = { if (live.connected) vm.syncNow() else vm.connect() }, modifier = Modifier.weight(1f))
                    }
                } else {
                    EvenRow {
                        MetalButton(stringResource(if (w.pausedAtMs != null) R.string.m_resume else R.string.m_pause),
                            onClick = { vm.toggleWorkoutPause() }, cta = true, modifier = Modifier.weight(1f))
                        MetalButton(stringResource(R.string.m_end_save), onClick = { vm.endWorkout() }, modifier = Modifier.weight(1f))
                    }
                }
                if (syncLine != null || syncHint != null) SyncStatusLines(syncLine, syncHint, Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.m_pulse_note), style = MonolithText.monoSmall, color = ObsidianPalette.slate, modifier = Modifier.padding(top = 8.dp))
            }
        }
        if (withheld != null) item { DataWithheldPlate(withheld) }
        if (reading != null) {
            item {
                val phase = TrainingPhasePrefs.phase
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutonomicPhaseSpaceMatrix(
                        reading = reading.copy(readiness = newest?.recovery, strain = load),
                        phase = phase,
                        onClick = { nav.toTab(MonolithTab.TODAY) },
                    )
                    DualRailTensionBars(
                        readiness = newest?.recovery, strain = load, acwr = reading.acwr, phase = phase,
                        effortScale = effortScale,
                    )
                }
            }
        }
        item {
            MPlate {
                Kicker(stringResource(R.string.m_recent_sessions), stringResource(R.string.m_all), ObsidianPalette.crimsonHover)
                val recent = workouts.sortedByDescending { it.startTs }.take(5)
                if (recent.isEmpty()) {
                    Text(stringResource(R.string.m_no_sessions), style = MonolithText.body, color = ObsidianPalette.ash)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().background(ObsidianPalette.plate).border(1.dp, ObsidianPalette.border).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(r.sport.replace('_', ' ').uppercase(Locale.US), style = MonolithText.cardTitle.copy(fontSize = 12.sp), color = ObsidianPalette.bone)
                                Text(sessionLine(r.startTs, r.durationS, r.avgHr), style = MonolithText.mono, color = ObsidianPalette.ash)
                            }
                            Text(r.strain?.let { UnitFormatter.effortDisplay(it, effortScale) } ?: "--",
                                style = MonolithText.readoutSmall, color = ObsidianPalette.crimsonHover)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                EvenRow {
                    MetalButton(stringResource(R.string.m_all_workouts), onClick = { nav.push(MonolithRoutes.WORKOUTS) }, modifier = Modifier.weight(1f))
                    MetalButton(stringResource(R.string.m_full_live), onClick = { nav.push(MonolithRoutes.LIVE_FULL) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun sessionLine(startTs: Long, durationS: Double?, avgHr: Int?): String {
    val z = Instant.ofEpochSecond(startTs).atZone(ZoneId.systemDefault())
    val d = z.toLocalDate()
    val dayWord = when (d) {
        LocalDate.now() -> stringResource(R.string.m_today_word)
        LocalDate.now().minusDays(1) -> stringResource(R.string.m_yesterday_word)
        else -> d.format(DateTimeFormatter.ofPattern("MMM dd", Locale.US)).uppercase(Locale.US)
    }
    val parts = mutableListOf("$dayWord ${z.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))}")
    durationS?.let { parts += stringResource(R.string.m_minutes_short, (it / 60).toInt()) }
    avgHr?.let { parts += stringResource(R.string.m_avg_bpm, it) }
    return parts.joinToString(" · ")
}
