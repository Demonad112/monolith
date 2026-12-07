package io.demonad.monolith.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.R
import com.noop.data.SleepSession
import com.noop.ui.AppViewModel
import com.noop.ui.earliestStrapAlarmEpochSec
import com.noop.ui.nextSmartAlarmEpochSec
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One staged segment of the night, parsed from a session's stagesJSON. */
data class Segment(val start: Long, val end: Long, val stage: String)

/** Pure parse of upstream's stagesJSON (array of {start, end, stage}). Bad input yields an empty list. */
fun parseSegments(json: String?): List<Segment> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val arr = JSONArray(trimmed)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val s = o.optLong("start", -1)
            val e = o.optLong("end", -1)
            val st = o.optString("stage", "")
            if (s < 0 || e <= s || st !in setOf("wake", "light", "deep", "rem")) null else Segment(s, e, st)
        }.sortedBy { it.start }
    }.getOrDefault(emptyList())
}

private val hhmm = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private fun clockOf(epochSec: Long): String = Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()).format(hhmm)

@Composable
fun MonolithSleepScreen(vm: AppViewModel, nav: MonolithNav) {
    val today by vm.today.collectAsStateWithLifecycle()
    val recent by vm.recentDays.collectAsStateWithLifecycle()
    val day = remember(today, recent) { MonolithReadouts.newestFirst(listOfNotNull(today) + recent).firstOrNull { it.totalSleepMin != null } }

    // The main sleep of the SAME wake day as `day`, for the hypnogram and bed/wake clock. In-bed and
    // awake time subtract the row's total from this session, so both must describe one night.
    var session by remember { mutableStateOf<SleepSession?>(null) }
    LaunchedEffect(day?.day) {
        val key = day?.day
        val wake = key?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        session = if (wake == null) null else {
            val zone = ZoneId.systemDefault()
            val from = wake.minusDays(1).atStartOfDay(zone).toEpochSecond()
            val to = wake.plusDays(1).atStartOfDay(zone).toEpochSecond()
            val all = runCatching { vm.repo.sleepSessionsMerged(vm.activeStrapId, from, to) }.getOrDefault(emptyList())
            MonolithReadouts.sessionForWakeDay(all, key, zone, { it.startTs }, { it.endTs })
        }
    }
    val segments = remember(session) { parseSegments(session?.stagesJSON) }
    val inBedMin = session?.let { (it.endTs - (it.startTsAdjusted ?: it.startTs)) / 60.0 }
    val awakeMin = if (inBedMin != null && day?.totalSleepMin != null) (inBedMin - day.totalSleepMin!!).coerceAtLeast(0.0) else null
    val eff = MonolithReadouts.efficiencyPct(day?.efficiency)

    LazyColumn(
        Modifier.fillMaxSize().background(ObsidianPalette.void),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MPlate {
                Kicker(
                    stringResource(R.string.m_sleep_arch),
                    session?.let { "${clockOf(it.startTsAdjusted ?: it.startTs)} → ${clockOf(it.endTs)}" },
                    ObsidianPalette.silver,
                )
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Column {
                        Text(MonolithReadouts.hm(day?.totalSleepMin), style = MonolithText.readoutLarge, color = ObsidianPalette.bone)
                        Text(
                            stringResource(R.string.m_in_bed, MonolithReadouts.hm(inBedMin), day?.disturbances?.toString() ?: "--"),
                            style = MonolithText.mono, color = ObsidianPalette.ash, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(eff?.let { "${it.toInt()}%" } ?: "--", style = MonolithText.readout,
                            color = if (eff != null && eff >= 85) MonolithSkin.optimal else MonolithSkin.warn)
                        Text(stringResource(R.string.m_efficiency), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                    }
                }
                Hypnogram(segments)
                val total = listOfNotNull(day?.deepMin, day?.remMin, day?.lightMin, awakeMin).sum().takeIf { it > 0 } ?: 1.0
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MBar(stringResource(R.string.m_stage_deep), MonolithSkin.stageDeep, ((day?.deepMin ?: 0.0) / total).toFloat(), MonolithSkin.stageDeep, MonolithReadouts.hm(day?.deepMin))
                    MBar(stringResource(R.string.m_stage_rem), MonolithSkin.stageRem, ((day?.remMin ?: 0.0) / total).toFloat(), MonolithSkin.stageRem, MonolithReadouts.hm(day?.remMin))
                    MBar(stringResource(R.string.m_stage_light), MonolithSkin.stageLight, ((day?.lightMin ?: 0.0) / total).toFloat(), MonolithSkin.stageLight, MonolithReadouts.hm(day?.lightMin))
                    MBar(stringResource(R.string.m_stage_awake), MonolithSkin.stageAwake, ((awakeMin ?: 0.0) / total).toFloat(), MonolithSkin.stageAwake, MonolithReadouts.hm(awakeMin))
                }
                Text(stringResource(R.string.m_staging_note), style = MonolithText.monoSmall, color = ObsidianPalette.slate, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item { StrapAlarmCard(vm, nav) }
        item {
            MetalButton(stringResource(R.string.m_full_sleep), onClick = { nav.push(MonolithRoutes.SLEEP_FULL) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Interactive hypnogram: four lanes (wake / REM / light / deep), tap or drag to read a segment. */
@Composable
private fun Hypnogram(segments: List<Segment>) {
    var probe by remember(segments) { mutableStateOf<Int?>(null) }
    val laneOf = mapOf("wake" to 0, "rem" to 1, "light" to 2, "deep" to 3)
    val colorOf: (String) -> Color = {
        when (it) {
            "wake" -> MonolithSkin.stageAwake
            "rem" -> MonolithSkin.stageRem
            "light" -> MonolithSkin.stageLight
            else -> MonolithSkin.stageDeep
        }
    }
    val guide = ObsidianPalette.slate.copy(alpha = 0.16f)
    val riser = ObsidianPalette.borderStrong
    Column(Modifier.fillMaxWidth().background(ObsidianPalette.plate).border(1.dp, ObsidianPalette.border).padding(8.dp)) {
        if (segments.isEmpty()) {
            Text(stringResource(R.string.m_no_hypnogram), style = MonolithText.mono, color = ObsidianPalette.ash,
                modifier = Modifier.fillMaxWidth().height(104.dp).padding(top = 40.dp))
        } else {
            val t0 = segments.first().start
            val t1 = segments.last().end
            fun indexAt(x: Float, w: Float): Int {
                val t = t0 + ((x / w).coerceIn(0f, 1f) * (t1 - t0)).toLong()
                return segments.indexOfFirst { t >= it.start && t < it.end }.takeIf { it >= 0 } ?: segments.lastIndex
            }
            Canvas(
                Modifier.fillMaxWidth().height(104.dp)
                    .pointerInput(segments) { detectTapGestures { probe = indexAt(it.x, size.width.toFloat()) } }
                    .pointerInput(segments) {
                        detectDragGestures(onDragEnd = { probe = null }) { c, _ -> probe = indexAt(c.position.x, size.width.toFloat()) }
                    },
            ) {
                val w = size.width
                val laneY = List(4) { i -> 14f + i * (size.height - 28f) / 3f }
                laneY.forEach { y -> drawLine(guide, Offset(0f, y), Offset(w, y), 1f) }
                val span = (t1 - t0).toFloat().coerceAtLeast(1f)
                segments.forEachIndexed { i, s ->
                    val x0 = (s.start - t0) / span * w
                    val x1 = (s.end - t0) / span * w
                    val y = laneY[laneOf.getValue(s.stage)]
                    val dim = probe != null && probe != i
                    drawRect(colorOf(s.stage).copy(alpha = if (dim) 0.35f else 1f), Offset(x0, y - 6f), Size((x1 - x0).coerceAtLeast(1f), 12f))
                    segments.getOrNull(i + 1)?.let { n -> drawLine(riser, Offset(x1, y), Offset(x1, laneY[laneOf.getValue(n.stage)]), 1f) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(clockOf(t0), style = MonolithText.mono, color = ObsidianPalette.ash)
                val p = probe?.let { segments.getOrNull(it) }
                Text(
                    p?.let { "${clockOf(it.start)} · ${stageWord(it.stage)} · ${MonolithReadouts.hm((it.end - it.start) / 60.0)}" }
                        ?: stringResource(R.string.m_hypno_hint),
                    style = MonolithText.mono, color = ObsidianPalette.silver,
                )
                Text(clockOf(t1), style = MonolithText.mono, color = ObsidianPalette.ash)
            }
        }
    }
}

@Composable
private fun stageWord(stage: String): String = when (stage) {
    "wake" -> stringResource(R.string.m_stage_awake)
    "rem" -> stringResource(R.string.m_stage_rem)
    "light" -> stringResource(R.string.m_stage_light)
    else -> stringResource(R.string.m_stage_deep)
}

/**
 * The strap's firmware wake alarm. The time shown is the NEXT fire, resolved by upstream's own
 * `nextSmartAlarmEpochSec` with the weekday set and per-day overrides, so it cannot disagree with the
 * Alarms screen (#2353). Disarmed shows no time at all: an alarm that will not fire makes no promise.
 */
@Composable
private fun StrapAlarmCard(vm: AppViewModel, nav: MonolithNav) {
    val enabled by vm.smartAlarmEnabled.collectAsStateWithLifecycle()
    val minutes by vm.smartAlarmMinutes.collectAsStateWithLifecycle()
    val weekdays by vm.smartAlarmWeekdays.collectAsStateWithLifecycle()
    val overrides by vm.smartAlarmDayOverrides.collectAsStateWithLifecycle()
    val buzz by vm.buzzWhoop4Enabled.collectAsStateWithLifecycle()
    val phoneMinutes by vm.phoneAlarmTargetMinutes.collectAsStateWithLifecycle()
    val phoneDays by vm.phoneAlarmWeekdays.collectAsStateWithLifecycle()
    val phoneOverrides by vm.phoneAlarmDayOverrides.collectAsStateWithLifecycle()
    // The firmware has ONE alarm slot, armed by reconcileStrapAlarm to the earliest of the smart alarm and
    // the Buzz companion. Resolve the card through the same pair so it states what the strap will do.
    val slot = strapAlarmSlot(
        smartEnabled = enabled, smartMinutes = minutes, smartWeekdays = weekdays, smartOverrides = overrides,
        buzzEnabled = buzz, phoneMinutes = phoneMinutes, phoneWeekdays = phoneDays, phoneOverrides = phoneOverrides,
        nowMs = System.currentTimeMillis(),
    )
    val next = slot?.epochSec
    val armed = slot != null
    MPlate {
        Kicker(
            stringResource(R.string.m_alarm_card),
            stringResource(if (armed) R.string.m_armed else R.string.m_disarmed),
            if (armed) ObsidianPalette.crimsonHover else ObsidianPalette.slate,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (next != null) {
                    val z = Instant.ofEpochSecond(next).atZone(ZoneId.systemDefault())
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(z.format(hhmm), style = MonolithText.readout.copy(fontSize = 22.sp), color = ObsidianPalette.bone)
                        Spacer(Modifier.padding(start = 6.dp))
                        Text(z.format(DateTimeFormatter.ofPattern("EEE", Locale.US)).uppercase(Locale.US), style = MonolithText.mono, color = ObsidianPalette.ash,
                            modifier = Modifier.padding(bottom = 4.dp))
                    }
                } else {
                    Text("--:--", style = MonolithText.readout.copy(fontSize = 22.sp), color = ObsidianPalette.slate)
                }
                Text(stringResource(if (slot?.fromBuzz == true) R.string.m_alarm_detail_buzz else R.string.m_alarm_detail), style = MonolithText.body.copy(fontSize = 11.sp), color = ObsidianPalette.ash,
                    modifier = Modifier.padding(top = 2.dp))
            }
            MToggle(enabled, { vm.setSmartAlarmEnabled(it) }, stringResource(R.string.m_alarm_card))
        }
        Spacer(Modifier.height(10.dp))
        MetalButton(stringResource(R.string.m_all_alarms), onClick = { nav.push(MonolithRoutes.ALARMS) }, modifier = Modifier.fillMaxWidth())
    }
}

/** What the strap's single firmware alarm slot will do: the fire time and whether the Buzz companion set it. */
internal data class StrapAlarmSlot(val epochSec: Long, val fromBuzz: Boolean)

/**
 * Mirror of `AppViewModel.reconcileStrapAlarm`: the smart alarm and the Buzz WHOOP 4/5 companion each
 * request a time; the slot is armed to the earliest, or disarmed when neither wants it. Pure, for tests.
 */
internal fun strapAlarmSlot(
    smartEnabled: Boolean,
    smartMinutes: Int,
    smartWeekdays: Set<Int>,
    smartOverrides: Map<Int, Int>,
    buzzEnabled: Boolean,
    phoneMinutes: Int,
    phoneWeekdays: Set<Int>,
    phoneOverrides: Map<Int, Int>,
    nowMs: Long,
): StrapAlarmSlot? {
    val smart = if (smartEnabled) nextSmartAlarmEpochSec(smartMinutes, smartWeekdays, nowMs = nowMs, dayOverrides = smartOverrides) else null
    val buzz = if (buzzEnabled) nextSmartAlarmEpochSec(phoneMinutes, phoneWeekdays, nowMs = nowMs, dayOverrides = phoneOverrides) else null
    val epoch = earliestStrapAlarmEpochSec(smart, buzz) ?: return null
    return StrapAlarmSlot(epoch, fromBuzz = epoch != smart)
}
