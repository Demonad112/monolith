package io.demonad.monolith.trace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.noop.R
import com.noop.analytics.ChargeBaselines
import com.noop.data.DailyMetric
import com.noop.ui.Metrics
import com.noop.ui.NoopType
import com.noop.ui.Palette
import com.noop.ui.SegmentedPillControl
import io.demonad.monolith.instruments.InstrumentPanel
import java.util.Locale
import kotlin.math.roundToInt

enum class TraceTab { READINESS, LOAD, RESTORATION, HRV }

/**
 * The FormulaTrace drawer: Readiness and Restoration worked out step by step from upstream's trace
 * functions (see [FormulaTrace]). [day] is the row Today is showing; [baselines] is upstream's shared
 * Charge-baseline funnel; [shownReadiness] and [shownRestoration] are the numbers Today's rings show,
 * so a day whose score came from elsewhere (an import) says so rather than showing a second number
 * silently.
 *
 * Load and HRV (see [LoadHrvTrace]): [days] is the history Today holds; [shownEffort] is the Effort the
 * hero shows; [liveEffort] is today's live-funnel (value, upstream `effort score` line) when there is one;
 * [recomputeEffort] re-runs the scorer over the calendar day for any other case.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormulaTraceDrawer(
    day: DailyMetric,
    baselines: ChargeBaselines.Resolved?,
    shownReadiness: Double?,
    shownRestoration: Double?,
    initialTab: TraceTab = TraceTab.READINESS,
    onDismiss: () -> Unit,
    onOpenContributors: (() -> Unit)? = null,
    days: List<DailyMetric> = emptyList(),
    shownEffort: Double? = null,
    liveEffort: Pair<Double?, String?>? = null,
    recomputeEffort: (suspend () -> Pair<Double?, String?>)? = null,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val readiness = remember(day, baselines) {
        FormulaTrace.readiness(day, baselines?.hrv, baselines?.restingHR, baselines?.resp)
    }
    val restoration = remember(day) { FormulaTrace.restoration(day) }
    val hrv = remember(days, day.day) { LoadHrvTrace.hrv(days, day.day) }
    // The recompute reads the day's raw HR, so it runs only once the Load tab is opened.
    val load by produceState<LoadTrace?>(null, tab == TraceTab.LOAD, days, day.day, shownEffort, liveEffort) {
        if (tab != TraceTab.LOAD) return@produceState
        val useLive = liveEffort?.first != null && liveEffort?.first == shownEffort
        val recomputed = if (useLive) null else recomputeEffort?.invoke()
        value = LoadHrvTrace.load(days, day.day, shownEffort, liveEffort, recomputed,
            quiet = io.demonad.monolith.lab.MonolithLab.quietHook?.traceFor(day.day))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Palette.surfaceBase) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Metrics.space16)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Metrics.space12),
        ) {
            Text(stringResource(R.string.monolith_trace_title, day.day), style = NoopType.title2, color = Palette.textPrimary)
            val labels = mapOf(
                TraceTab.READINESS to stringResource(R.string.monolith_trace_readiness),
                TraceTab.LOAD to stringResource(R.string.monolith_trace_load),
                TraceTab.RESTORATION to stringResource(R.string.monolith_trace_restoration),
                TraceTab.HRV to stringResource(R.string.monolith_trace_hrv),
            )
            SegmentedPillControl(
                items = TraceTab.entries.toList(),
                selection = tab,
                label = { labels.getValue(it) },
                onSelect = { tab = it },
            )
            when (tab) {
                TraceTab.READINESS -> ReadinessSection(readiness, shownReadiness)
                TraceTab.RESTORATION -> RestorationSection(restoration, shownRestoration)
                TraceTab.LOAD -> LoadSection(load)
                TraceTab.HRV -> {
                    HrvMethodSection(io.demonad.monolith.lab.MonolithLab.lipponenCleaner?.night(day.day))
                    HrvSection(hrv)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (onOpenContributors != null && tab == TraceTab.READINESS) {
                    TextButton(onClick = onOpenContributors) {
                        Text(stringResource(R.string.monolith_trace_contributors), color = Palette.accent)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.monolith_trace_close), color = Palette.textSecondary)
                }
            }
        }
    }
}

private fun f2(x: Double): String = String.format(Locale.US, "%.2f", x)

/** Today's rings show whole numbers; a trace that rounds to the same integer agrees with them. */
private fun disagrees(traced: Double?, shown: Double?): Boolean =
    shown != null && (traced == null || traced.roundToInt() != shown.roundToInt())

@Composable
private fun termLabel(name: String): String = when (name) {
    "hrv" -> stringResource(R.string.monolith_trace_term_hrv)
    "rhr" -> stringResource(R.string.monolith_trace_term_rhr)
    "resp" -> stringResource(R.string.monolith_trace_term_resp)
    "sleepPerf" -> stringResource(R.string.monolith_trace_term_sleep)
    "skinTempDev" -> stringResource(R.string.monolith_trace_term_skin)
    else -> name
}

@Composable
private fun partLabel(name: String): String = when (name) {
    "dur" -> stringResource(R.string.monolith_trace_part_dur)
    "eff" -> stringResource(R.string.monolith_trace_part_eff)
    "restor" -> stringResource(R.string.monolith_trace_part_restor)
    "consist" -> stringResource(R.string.monolith_trace_part_consist)
    else -> name
}

@Composable
private fun TraceRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = NoopType.footnote, color = Palette.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = NoopType.mono, color = Palette.textPrimary)
    }
}

@Composable
private fun Note(text: String, critical: Boolean = false) {
    Text(text, style = NoopType.footnote, color = if (critical) Palette.statusCritical else Palette.textTertiary)
}

@Composable
private fun ReadinessSection(t: ReadinessTrace, shown: Double?) {
    if (t.nilReason == "missingInput") {
        Note(stringResource(R.string.monolith_trace_missing_input))
        return
    }
    if (disagrees(t.score, shown)) {
        Note(stringResource(R.string.monolith_trace_display_mismatch, shown!!.roundToInt().toString()), critical = true)
    }
    InstrumentPanel(title = stringResource(R.string.monolith_trace_baselines)) {
        for (b in t.baselines) {
            TraceRow(termLabel(b.metric), stringResource(R.string.monolith_trace_baseline_row, f2(b.mean), f2(b.spread), b.nValid, b.status))
        }
    }
    InstrumentPanel(title = stringResource(R.string.monolith_trace_terms)) {
        for (term in t.terms) {
            TraceRow(termLabel(term.name), stringResource(R.string.monolith_trace_term_row, f2(term.z), f2(term.weight), f2(term.contribution)))
        }
        if (t.dropped.isNotEmpty()) {
            Note(stringResource(R.string.monolith_trace_dropped, t.dropped.map { termLabel(it) }.joinToString(", ")))
        }
        if (t.compositeZ != null && t.totalWeight != null) {
            Text(stringResource(R.string.monolith_trace_composite_short, f2(t.compositeZ), f2(t.totalWeight)), style = NoopType.mono, color = Palette.textPrimary)
        }
        if (t.score != null) {
            Text(stringResource(R.string.monolith_trace_score, f2(t.score), t.band ?: "-"), style = NoopType.mono, color = Palette.accent)
        } else if (t.nilReason != null) {
            Note(stringResource(R.string.monolith_trace_no_score, t.nilReason))
        }
    }
    t.saturation?.let {
        InstrumentPanel(title = stringResource(R.string.monolith_trace_saturation)) { Note(it) }
    }
    RawLines(t.lines)
}

@Composable
private fun RestorationSection(t: RestorationTrace, shown: Double?) {
    if (t.composite == null) {
        Note(stringResource(R.string.monolith_trace_rest_none))
        return
    }
    if (disagrees(t.composite, shown)) {
        Note(stringResource(R.string.monolith_trace_display_mismatch, shown!!.roundToInt().toString()), critical = true)
    }
    InstrumentPanel(title = stringResource(R.string.monolith_trace_parts)) {
        for ((name, sw) in t.parts) {
            TraceRow(partLabel(name), stringResource(R.string.monolith_trace_part_row, f2(sw.first), f2(sw.second)))
        }
        t.deepFactor?.let { Note(stringResource(R.string.monolith_trace_deep_factor, f2(it))) }
        Text(stringResource(R.string.monolith_trace_rest_score, f2(t.composite)), style = NoopType.mono, color = Palette.accent)
    }
    io.demonad.monolith.ui.StageBoundsRows(io.demonad.monolith.ui.rememberStageBounds(t.day))
    Note(stringResource(R.string.monolith_trace_rest_source))
    t.line?.let { RawLines(listOf(it)) }
}

@Composable
private fun RawLines(lines: List<String>) {
    if (lines.isEmpty()) return
    InstrumentPanel(title = stringResource(R.string.monolith_trace_raw)) {
        for (l in lines) Text(l, style = NoopType.mono, color = Palette.textTertiary)
    }
}

private fun f1(x: Double): String = String.format(Locale.US, "%.1f", x)

@Composable
private fun LoadSection(t: LoadTrace?) {
    if (t == null) {
        Note(stringResource(R.string.monolith_trace_load_working))
        return
    }
    val f = t.funnel
    if (t.source == null || f == null) {
        Note(stringResource(R.string.monolith_trace_load_none))
    } else {
        if (disagrees(t.effort, t.shown)) {
            // The hero prints Effort on the user's scale (0..21 under WHOOP), so name the same number here.
            val scale = com.noop.ui.UnitPrefs.effortScale(androidx.compose.ui.platform.LocalContext.current)
            Note(stringResource(R.string.monolith_trace_load_mismatch, com.noop.ui.UnitFormatter.effortDisplay(t.shown!!, scale)), critical = true)
        }
        Note(stringResource(
            if (t.source == EffortSource.LIVE_TODAY) R.string.monolith_trace_load_source_live
            else R.string.monolith_trace_load_source_day,
        ))
        InstrumentPanel(title = stringResource(R.string.monolith_trace_load_inputs)) {
            TraceRow(stringResource(R.string.monolith_trace_load_samples), f.hrSamples.toString())
            TraceRow(
                stringResource(R.string.monolith_trace_load_hrmax),
                stringResource(
                    if (f.hrMaxProvided) R.string.monolith_trace_load_hrmax_provided else R.string.monolith_trace_load_hrmax_default,
                    f1(f.hrMax),
                ),
            )
            TraceRow(stringResource(R.string.monolith_trace_load_rhr), f1(f.restingHr))
            TraceRow(stringResource(R.string.monolith_trace_load_reserve), f1(f.reserve))
            TraceRow(stringResource(R.string.monolith_trace_load_method), f.method)
        }
        f.zoneMinutes?.let { z ->
            InstrumentPanel(title = stringResource(R.string.monolith_trace_load_zones)) {
                for (i in z.indices) {
                    TraceRow(
                        if (i == 0) stringResource(R.string.monolith_trace_load_zone_below)
                        else stringResource(R.string.monolith_trace_load_zone, i),
                        stringResource(R.string.monolith_trace_load_zone_row, f1(z[i]), i),
                    )
                }
            }
        }
        InstrumentPanel(title = stringResource(R.string.monolith_trace_load_effort)) {
            if (!f.enough || f.effort == null) {
                Note(stringResource(R.string.monolith_trace_load_refused))
            } else {
                Text(stringResource(R.string.monolith_trace_load_trimp, f.trimp?.let(::f1) ?: "-"), style = NoopType.mono, color = Palette.textPrimary)
                Text(stringResource(R.string.monolith_trace_load_effort_row, f1(f.effort)), style = NoopType.mono, color = Palette.accent)
            }
        }
    }
    t.quiet?.let { QuietSection(it) }
    InstrumentPanel(title = stringResource(R.string.monolith_trace_load_acwr)) {
        if (t.acwr == null || t.acute == null || t.chronic == null) {
            Note(stringResource(R.string.monolith_trace_load_acwr_none))
        } else {
            TraceRow(stringResource(R.string.monolith_trace_load_acute), f2(t.acute))
            TraceRow(stringResource(R.string.monolith_trace_load_chronic), f2(t.chronic))
            Text(stringResource(R.string.monolith_trace_load_ratio, f2(t.acwr), bandLabel(t.acwrBand)), style = NoopType.mono, color = Palette.accent)
        }
    }
    t.line?.let { RawLines(listOf(it)) }
}

@Composable
private fun QuietSection(t: io.demonad.monolith.analytics.PersonalQuietTrace) {
    InstrumentPanel(title = stringResource(R.string.m_trace_quiet)) {
        when (val q = t.q) {
            is MetricEnvelope.Value -> {
                TraceRow(stringResource(R.string.m_trace_quiet_q), stringResource(R.string.m_trace_quiet_q_row, f1(q.value * 100.0)))
                TraceRow(stringResource(R.string.m_trace_quiet_days),
                    "${q.evidence.firstOrNull()?.value?.toInt() ?: 0} · " + stringResource(
                        if (q.status == MetricEnvelope.Status.TRUSTED) R.string.m_trace_quiet_status_trusted
                        else R.string.m_trace_quiet_status_calibrating))
            }
            is MetricEnvelope.Abstain -> Note(stringResource(R.string.m_trace_quiet_abstain, q.reason.wire))
        }
        t.net?.let { n ->
            TraceRow(stringResource(R.string.m_trace_quiet_living), f1(n.living))
            TraceRow(stringResource(R.string.m_trace_quiet_exercise), f1(n.exercise))
            TraceRow(stringResource(R.string.m_trace_quiet_net), f1(n.net))
        }
    }
}

@Composable
private fun bandLabel(c: com.noop.analytics.ReadinessEngine.Copy?): String = when (c) {
    com.noop.analytics.ReadinessEngine.Copy.TODAY_READINESS_LOAD_RAMPING_DOWN -> stringResource(R.string.monolith_trace_band_ramping_down)
    com.noop.analytics.ReadinessEngine.Copy.TODAY_READINESS_LOAD_SWEET_SPOT -> stringResource(R.string.monolith_trace_band_sweet_spot)
    com.noop.analytics.ReadinessEngine.Copy.TODAY_READINESS_LOAD_BUILDING_FAST -> stringResource(R.string.monolith_trace_band_building_fast)
    com.noop.analytics.ReadinessEngine.Copy.TODAY_READINESS_LOAD_SPIKING -> stringResource(R.string.monolith_trace_band_spiking)
    else -> "-"
}

/** B2: which RR cleaner produced the stored nightly HRV, and the Lipponen counts when it is active. */
@Composable
private fun HrvMethodSection(n: io.demonad.monolith.analytics.LipponenNight?) {
    InstrumentPanel(title = stringResource(R.string.m_trace_hrv_method)) {
        if (!io.demonad.monolith.lab.MonolithLab.lipponenRr) {
            TraceRow(stringResource(R.string.m_trace_hrv_method), stringResource(R.string.m_trace_hrv_malik))
            return@InstrumentPanel
        }
        TraceRow(stringResource(R.string.m_trace_hrv_method), stringResource(R.string.m_trace_hrv_lipponen))
        if (n == null) {
            Note(stringResource(R.string.m_trace_hrv_no_windows))
            return@InstrumentPanel
        }
        TraceRow(stringResource(R.string.m_trace_hrv_windows), stringResource(R.string.m_trace_hrv_windows_row, n.windows, n.rejected, n.exempt))
        TraceRow(stringResource(R.string.m_trace_hrv_beats), stringResource(R.string.m_trace_hrv_beats_row, n.nInput, n.nClean))
        TraceRow(stringResource(R.string.m_trace_hrv_artifacts), stringResource(R.string.m_trace_hrv_artifacts_row, n.nEctopic, n.nMissed, n.nExtra, n.nRuns))
    }
}

@Composable
private fun HrvSection(t: HrvTrace) {
    if (t.value == null) {
        Note(stringResource(R.string.monolith_trace_hrv_none))
        return
    }
    if (t.z == null) {
        Note(stringResource(R.string.monolith_trace_hrv_calibrating, t.baselineNights, HRV_MIN_BASELINE))
        return
    }
    InstrumentPanel(title = stringResource(R.string.monolith_trace_hrv_inputs)) {
        TraceRow(stringResource(R.string.monolith_trace_hrv_tonight), stringResource(R.string.monolith_trace_hrv_ln_row, f1(t.value), f2(t.lnValue!!)))
        TraceRow(stringResource(R.string.monolith_trace_hrv_baseline), stringResource(R.string.monolith_trace_hrv_baseline_row, f2(t.center!!), f1(t.baselineMs!!), t.baselineNights))
        TraceRow(stringResource(R.string.monolith_trace_hrv_sigma), stringResource(R.string.monolith_trace_hrv_sigma_row, f2(t.spread!!), f2(t.sigma!!)))
    }
    InstrumentPanel(title = stringResource(R.string.monolith_trace_hrv_result)) {
        Text(stringResource(R.string.monolith_trace_hrv_z, f2(t.z)), style = NoopType.mono, color = Palette.textPrimary)
        Text(stringResource(R.string.monolith_trace_hrv_flag, flagLabel(t.flag)), style = NoopType.mono, color = Palette.accent)
    }
    Note(stringResource(R.string.monolith_trace_hrv_source))
}

@Composable
private fun flagLabel(f: com.noop.analytics.ReadinessEngine.Flag?): String = when (f) {
    com.noop.analytics.ReadinessEngine.Flag.GOOD -> stringResource(R.string.monolith_trace_flag_good)
    com.noop.analytics.ReadinessEngine.Flag.NEUTRAL -> stringResource(R.string.monolith_trace_flag_neutral)
    com.noop.analytics.ReadinessEngine.Flag.WATCH -> stringResource(R.string.monolith_trace_flag_watch)
    com.noop.analytics.ReadinessEngine.Flag.BAD -> stringResource(R.string.monolith_trace_flag_bad)
    null -> "-"
}
