package io.demonad.monolith.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.R
import com.noop.analytics.CaffeineActiveEstimate
import com.noop.analytics.HydrationStore
import com.noop.data.DailyMetric
import com.noop.ui.AppViewModel
import com.noop.ui.addCaffeineIntake
import com.noop.ui.loadCaffeineIntakes
import com.noop.ui.logicalDayKeyNow
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import io.demonad.monolith.weather.WeatherCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@Composable
fun MonolithVitalsScreen(vm: AppViewModel, nav: MonolithNav) {
    val today by vm.today.collectAsStateWithLifecycle()
    val recent by vm.recentDays.collectAsStateWithLifecycle()
    val days = remember(today, recent) { MonolithReadouts.newestFirst(listOfNotNull(today) + recent) }
    val day = days.firstOrNull()
    val logicalToday by produceState(logicalDayKeyNow()) {
        while (true) {
            value = logicalDayKeyNow()
            delay(60_000)
        }
    }
    val conjunctionDay = today?.day?.takeIf { it == LocalDate.now().toString() } ?: logicalToday
    val prior = remember(days) { day?.let { MonolithReadouts.priorWindow(days, it.day) }.orEmpty() }

    LazyColumn(
        Modifier.fillMaxSize().background(ObsidianPalette.void),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { HrvTrend(days.take(14).reversed(), prior) }
        item { PrsaCard(day?.day) }
        item { VitalsMonitor(days, nav) }
        item { DriftCusumCard(days, day?.day) }
        item { OverreachingCard(days, conjunctionDay) }
        item { PercentileOfYouCard(days, day?.day) }
        item { WeatherCard() }
        item { IntakeCard(vm, nav) }
        item {
            EvenRow {
                MetalButton(stringResource(R.string.m_open_stress), onClick = { nav.push(MonolithRoutes.STRESS) }, modifier = Modifier.weight(1f))
                MetalButton(stringResource(R.string.m_open_health), onClick = { nav.push(MonolithRoutes.HEALTH) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Nightly HRV for the last 14 nights against the 30-day band; nights below the band are marked crimson. */
@Composable
private fun HrvTrend(nights: List<DailyMetric>, prior: List<DailyMetric>) {
    val b = MonolithReadouts.baseline(prior.map { it.avgHrv })
    val pts = nights.map { it.avgHrv }
    val below = if (b != null) pts.count { it != null && it < b.low } else 0
    val line = ObsidianPalette.silver
    val breach = MonolithSkin.critical
    val dash = ObsidianPalette.crimson.copy(alpha = 0.45f)
    val grid = ObsidianPalette.slate.copy(alpha = 0.16f)
    MPlate {
        Kicker(
            stringResource(R.string.m_hrv_trend),
            b?.let { stringResource(R.string.m_band, it.low.toInt(), it.high.toInt()) } ?: stringResource(R.string.m_baseline_building),
            ObsidianPalette.silver,
        )
        Column(Modifier.fillMaxWidth().background(ObsidianPalette.plate).border(1.dp, ObsidianPalette.border).padding(8.dp)) {
            val vals = pts.filterNotNull()
            if (vals.size < 2) {
                Text(stringResource(R.string.m_not_enough_nights), style = MonolithText.mono, color = ObsidianPalette.ash,
                    modifier = Modifier.fillMaxWidth().height(90.dp).padding(top = 34.dp))
            } else {
                val lo = (listOfNotNull(vals.min(), b?.low).min() * 0.9)
                val hi = (listOfNotNull(vals.max(), b?.high).max() * 1.1)
                Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                    val w = size.width
                    val h = size.height
                    fun y(v: Double) = (h - 6f) - ((v - lo) / (hi - lo)).toFloat() * (h - 12f)
                    val step = if (pts.size > 1) w / (pts.size - 1) else w
                    for (i in 0..3) { val gy = h * i / 3f; drawLine(grid, Offset(0f, gy), Offset(w, gy), 1f) }
                    if (b != null) {
                        val ty = y(b.low)
                        drawLine(dash, Offset(0f, ty), Offset(w, ty), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                    }
                    val path = Path()
                    var started = false
                    pts.forEachIndexed { i, v ->
                        if (v == null) return@forEachIndexed
                        val p = Offset(i * step, y(v))
                        if (!started) { path.moveTo(p.x, p.y); started = true } else path.lineTo(p.x, p.y)
                    }
                    drawPath(path, line, style = Stroke(4f))
                    pts.forEachIndexed { i, v ->
                        if (v != null && b != null && v < b.low) {
                            drawRect(breach, Offset(i * step - 6f, y(v) - 6f), androidx.compose.ui.geometry.Size(12f, 12f))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(nights.firstOrNull()?.day?.let { shortDay(it) } ?: "", style = MonolithText.mono, color = ObsidianPalette.ash)
            Text(stringResource(R.string.m_nights_below, below), style = MonolithText.mono,
                color = if (below > 0) MonolithSkin.critical else ObsidianPalette.silver)
            Text(nights.lastOrNull()?.day?.let { shortDay(it) } ?: "", style = MonolithText.mono, color = ObsidianPalette.ash)
        }
    }
}

private fun nightLabel(key: String): String =
    runCatching { LocalDate.parse(key).format(java.time.format.DateTimeFormatter.ofPattern("EEE MMM dd", Locale.US)).uppercase(Locale.US) }
        .getOrDefault(key)

private fun shortDay(key: String): String =
    runCatching { LocalDate.parse(key).let { String.format(Locale.US, "%02d/%02d", it.monthValue, it.dayOfMonth) } }.getOrDefault(key)

private data class VitalRow(val nameRes: Int, val value: Double?, val unit: String, val decimals: Int, val history: List<Double?>, val key: String)

/**
 * Last night's vitals against each one's own 30-day range. Out of range = beyond mean +/- 2 SD. "Last
 * night" is the newest row with an overnight vital ([MonolithReadouts.latestNight]), not today's row,
 * which exists before the night is scored, and the plate names that night.
 */
@Composable
private fun VitalsMonitor(days: List<DailyMetric>, nav: MonolithNav) {
    val day = remember(days) { MonolithReadouts.latestNight(days) }
    val prior = remember(days, day) { day?.let { MonolithReadouts.priorWindow(days, it.day) }.orEmpty() }
    val rows = listOf(
        VitalRow(R.string.m_hrv, day?.avgHrv, "ms", 0, prior.map { it.avgHrv }, "hrv"),
        VitalRow(R.string.m_rhr_long, day?.restingHr?.toDouble(), "bpm", 0, prior.map { it.restingHr?.toDouble() }, "rhr"),
        VitalRow(R.string.m_spo2, day?.spo2Pct, "%", 0, prior.map { it.spo2Pct }, "spo2"),
        VitalRow(R.string.m_resp, day?.respRateBpm, "rpm", 1, prior.map { it.respRateBpm }, "resp"),
        VitalRow(R.string.m_skin_temp_dev, MonolithReadouts.skinTempDeviation(day?.skinTempDevC), "°C", 1,
            prior.map { MonolithReadouts.skinTempDeviation(it.skinTempDevC) }, "skin"),
    )
    val scored = rows.filter { it.value != null && MonolithReadouts.baseline(it.history) != null }
    val inRange = scored.count { r -> !MonolithReadouts.outOfRange(r.value!!, MonolithReadouts.baseline(r.history)!!) }
    MPlate {
        Kicker(stringResource(R.string.m_vitals_monitor), if (scored.isEmpty()) null else stringResource(R.string.m_in_range, inRange, scored.size))
        day?.let {
            Text(stringResource(R.string.m_night_of, nightLabel(it.day)), style = MonolithText.monoSmall, color = ObsidianPalette.ash,
                modifier = Modifier.padding(bottom = 6.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { r ->
                val b = MonolithReadouts.baseline(r.history)
                val alert = r.value != null && b != null && MonolithReadouts.outOfRange(r.value, b)
                val frac = if (r.value != null && b != null && b.sd > 0) (0.5 + (r.value - b.mean) / (4 * b.sd)).toFloat().coerceIn(0.04f, 0.96f) else 0f
                Column(
                    Modifier.fillMaxWidth().background(ObsidianPalette.plate).border(1.dp, ObsidianPalette.border)
                        .clickable { nav.push("vital_detail/${r.key}") }.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Text(stringResource(r.nameRes).uppercase(Locale.US), style = MonolithText.mono, color = ObsidianPalette.ash)
                        Text(
                            r.value?.let { MonolithReadouts.fmt(it, r.decimals) + " " + r.unit } ?: "--",
                            style = MonolithText.readoutSmall.copy(fontSize = 14.sp),
                            color = if (alert) MonolithSkin.critical else ObsidianPalette.bone,
                        )
                    }
                    MTrack(frac, if (alert) MonolithSkin.critical else ObsidianPalette.silver, Modifier.fillMaxWidth().padding(vertical = 6.dp), height = 5.dp)
                    Text(
                        b?.let { stringResource(R.string.m_range_30d, MonolithReadouts.fmt(it.low, r.decimals), MonolithReadouts.fmt(it.high, r.decimals), r.unit) }
                            ?: stringResource(R.string.m_baseline_building),
                        style = MonolithText.monoSmall, color = ObsidianPalette.slate,
                    )
                }
            }
        }
    }
}

/** Caffeine (upstream's decay model and log) and hydration (upstream's HydrationStore), quick-logged. */
@Composable
private fun IntakeCard(vm: AppViewModel, nav: MonolithNav) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var intakes by remember { mutableStateOf(loadCaffeineIntakes(context)) }
    var waterMl by remember { mutableStateOf<Double?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { waterMl = runCatching { HydrationStore.total(vm.repo) }.getOrNull() }
    val estimate = CaffeineActiveEstimate.compute(intakes, System.currentTimeMillis() / 1000L)
    val mg = estimate.totalRemainingMg
    MPlate {
        Kicker(
            stringResource(R.string.m_intake),
            when {
                !estimate.hasActive -> stringResource(R.string.m_caff_clear)
                mg != null && mg >= 100 -> stringResource(R.string.m_caff_risk)
                else -> stringResource(R.string.m_caff_active)
            },
            if (mg != null && mg >= 100) MonolithSkin.critical else MonolithSkin.optimal,
        )
        EvenRow {
            MInset(Modifier.weight(1f).clickable { nav.push(MonolithRoutes.HEALTH) }) {
                Text(stringResource(R.string.m_active_caffeine), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                Text(mg?.let { "${it.toInt()} mg" } ?: if (estimate.hasActive) stringResource(R.string.m_dose_unknown) else "0 mg",
                    style = MonolithText.readoutSmall.copy(fontSize = 18.sp), color = ObsidianPalette.bone)
            }
            MInset(Modifier.weight(1f).clickable { nav.push(MonolithRoutes.HYDRATION) }) {
                Text(stringResource(R.string.m_hydration), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                Text(waterMl?.let { MonolithReadouts.fmt(it / 1000.0, 1) + " L" } ?: "--",
                    style = MonolithText.readoutSmall.copy(fontSize = 18.sp), color = ObsidianPalette.bone)
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
        EvenRow(gap = 6.dp) {
            MetalButton(stringResource(R.string.m_add_caffeine), onClick = {
                intakes = addCaffeineIntake(context, System.currentTimeMillis() / 1000L, "100")
            }, modifier = Modifier.weight(1f))
            MetalButton(stringResource(R.string.m_add_water), onClick = {
                scope.launch { runCatching { HydrationStore.log(vm.repo, 500) }; tick++ }
            }, modifier = Modifier.weight(1f))
        }
    }
}
