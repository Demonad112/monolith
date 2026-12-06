package com.edge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edge.analytics.FormulaTrace
import com.edge.app.ui.components.BaselineSparkline
import com.edge.app.ui.components.FormulaTraceSheet
import com.edge.app.ui.components.HeroReadinessArc
import com.edge.app.ui.components.ScrubbableWaveformCanvas
import com.edge.app.ui.components.StackedSegmentBar
import com.edge.app.ui.components.TelemetryCard
import com.edge.app.ui.theme.EdgeColors
import com.edge.ble.BleTelemetryStatus
import com.edge.ble.ScannedWhoopDevice
import com.edge.data.db.DailyMetricEntity
import com.edge.data.db.HrSampleEntity
import com.edge.data.db.SleepSessionEntity
import com.edge.data.db.WorkoutEntity
import com.edge.integrations.kwgt.KwgtTaskerBroadcaster
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CockpitScreen(
    dailyMetrics: List<DailyMetricEntity>,
    batteryPct: Int?,
    bleStatus: BleTelemetryStatus,
    liveHrBpm: Int?,
    isDemo: Boolean,
) {
    val latest = dailyMetrics.firstOrNull()
    val chrono30 = dailyMetrics.take(30).reversed()
    var activeTrace by remember { mutableStateOf<FormulaTrace?>(null) }

    activeTrace?.let { trace ->
        FormulaTraceSheet(trace = trace, onDismiss = { activeTrace = null })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EdgeColors.OledBlack)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (isDemo) "MONOLITH // DEMO COCKPIT" else "MONOLITH // ${bleStatus.state.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EdgeColors.TextMuted,
                )
                val liveStr = liveHrBpm?.let { "$it BPM • " } ?: ""
                Text(
                    text = "${liveStr}BAT ${batteryPct?.let { "$it%" } ?: "--%"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EdgeColors.OptimalEmerald,
                )
            }
        }

        if (latest == null) {
            item {
                TelemetryCard(title = "No Telemetry Yet") {
                    Text(
                        text = "Pair your WHOOP 4.0 / 5.0 strap over BLE or import an official WHOOP .zip export in Settings to populate 60-day baselines immediately.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EdgeColors.TextSecondary,
                    )
                }
            }
        } else {
            item {
                HeroReadinessArc(
                    recoveryPct = latest.recoveryScorePct,
                    strain = latest.strainScore,
                    acwr = latest.acwr,
                    illnessFlag = latest.illnessRiskFlag,
                    onClick = {
                        activeTrace = FormulaTrace(
                            metric = "Readiness Score (${latest.recoveryScorePct}%)",
                            formula = "0.50*S(HRV_z) + 0.25*S(-RHR_z) + 0.15*SleepPerf + 0.10*Stability",
                            inputs = mapOf(
                                "hrvZScore" to latest.hrvZScore,
                                "rhrZScore" to latest.rhrZScore,
                                "sleepPerfPct" to latest.sleepPerfPct,
                                "acwr" to latest.acwr,
                            ),
                            note = "Tap any card on Cockpit to inspect its deterministic formula & baseline inputs.",
                        )
                    },
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TelemetryCard(
                        modifier = Modifier.weight(1f),
                        title = "HRV RMSSD",
                        badge = "%+.2fσ".format(latest.hrvZScore),
                        badgeColor = if (latest.hrvZScore >= 0) EdgeColors.OptimalEmerald else EdgeColors.ModerateAmber,
                        onClick = {
                            activeTrace = FormulaTrace(
                                metric = "HRV Baseline & 7d CV%",
                                formula = "z = (ln(RMSSD_today) - mean_60d) / max(sd_60d, 0.05); CV_7d = (sd_7d / mean_7d) * 100",
                                inputs = mapOf(
                                    "rmssdMs" to latest.hrvRmssdMs,
                                    "zScore" to latest.hrvZScore,
                                    "cv7dPct" to latest.hrvCv7dPct,
                                ),
                                note = "Task Force 1996 RMSSD with ±20% 5-beat median ectopic rejection.",
                            )
                        },
                    ) {
                        Text(
                            text = "${"%.1f".format(latest.hrvRmssdMs)} ms",
                            style = MaterialTheme.typography.headlineMedium,
                            color = EdgeColors.TextPrimary,
                        )
                        Text(
                            text = "7d CV ${"%.1f".format(latest.hrvCv7dPct)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = EdgeColors.TextMuted,
                        )
                        Spacer(Modifier.height(6.dp))
                        BaselineSparkline(
                            values = chrono30.map { it.hrvRmssdMs },
                            lineColor = EdgeColors.OptimalEmerald,
                        )
                    }

                    TelemetryCard(
                        modifier = Modifier.weight(1f),
                        title = "RHR / ACWR",
                        badge = "%.2f".format(latest.acwr),
                        badgeColor = when {
                            latest.acwr in 0.80..1.30 -> EdgeColors.StrainCyan
                            latest.acwr > 1.50 -> EdgeColors.AlertCrimson
                            else -> EdgeColors.ModerateAmber
                        },
                        onClick = {
                            activeTrace = FormulaTrace(
                                metric = "EWMA ACWR (7d / 28d)",
                                formula = "ACWR = EWMA_7d(TRIMP) / EWMA_28d(TRIMP)",
                                inputs = mapOf(
                                    "acuteLoad7d" to latest.acuteLoad7d,
                                    "chronicLoad28d" to latest.chronicLoad28d,
                                    "acwr" to latest.acwr,
                                    "todayTrimp" to latest.trimp,
                                ),
                                note = "Sweet spot: 0.80–1.30; Overreaching risk: >1.50.",
                            )
                        },
                    ) {
                        Text(
                            text = "${"%.0f".format(latest.rhrBpm)} bpm",
                            style = MaterialTheme.typography.headlineMedium,
                            color = EdgeColors.TextPrimary,
                        )
                        Text(
                            text = "TRIMP ${"%.0f".format(latest.trimp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EdgeColors.TextMuted,
                        )
                        Spacer(Modifier.height(6.dp))
                        BaselineSparkline(
                            values = chrono30.map { it.strainScore },
                            lineColor = EdgeColors.StrainCyan,
                        )
                    }
                }
            }

            item {
                TelemetryCard(
                    title = "Autonomic & Circadian Guard",
                    badge = latest.illnessRiskFlag,
                    badgeColor = when (latest.illnessRiskFlag) {
                        "ALERT" -> EdgeColors.AlertCrimson
                        "ELEVATED" -> EdgeColors.ModerateAmber
                        else -> EdgeColors.OptimalEmerald
                    },
                    onClick = {
                        activeTrace = FormulaTrace(
                            metric = "Multi-Signal Drift Guard",
                            formula = "Triggers >=2: TempΔ > +0.5°C, RespΔ > +1.5, RHR_z > +1.5, HRV_z < -1.5",
                            inputs = mapOf(
                                "skinTempDeltaC" to latest.skinTempDeltaC,
                                "respRateDeltaBpm" to latest.respRateDeltaBpm,
                                "rhrZScore" to latest.rhrZScore,
                                "hrvZScore" to latest.hrvZScore,
                            ),
                        )
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MetricStat("TEMP Δ", "%+.2f°C".format(latest.skinTempDeltaC))
                        MetricStat("RESP Δ", "%+.1f".format(latest.respRateDeltaBpm))
                        MetricStat("DEBT", "${latest.sleepDebtMin.toInt()}m")
                        MetricStat("CIRCADIAN", "${latest.circadianConsistencyPct.toInt()}%")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SleepScreen(sleeps: List<SleepSessionEntity>, dailyMetrics: List<DailyMetricEntity>) {
    val latest = sleeps.firstOrNull()
    val latestDaily = dailyMetrics.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EdgeColors.OledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("SLEEP & CIRCADIAN ARCHITECTURE", style = MaterialTheme.typography.labelSmall, color = EdgeColors.TextMuted)
        }
        if (latest != null) {
            val totalMin = (latest.lightMin + latest.swsMin + latest.remMin).coerceAtLeast(1.0)
            val restPct = ((latest.swsMin + latest.remMin) / totalMin) * 100.0
            item {
                TelemetryCard(
                    title = "Last Night Hypnogram",
                    badge = "EFF ${"%.0f".format(latest.efficiencyPct)}%",
                    badgeColor = EdgeColors.SleepIndigo,
                ) {
                    Text(
                        text = "${(totalMin / 60).toInt()}h ${(totalMin % 60).toInt()}m",
                        style = MaterialTheme.typography.displayLarge,
                        color = EdgeColors.SleepIndigo,
                    )
                    Spacer(Modifier.height(8.dp))
                    StackedSegmentBar(
                        segments = listOf(
                            latest.swsMin.toFloat() to EdgeColors.SleepIndigo,
                            latest.remMin.toFloat() to EdgeColors.StrainCyan,
                            latest.lightMin.toFloat() to EdgeColors.TextMuted,
                            latest.awakeMin.toFloat() to EdgeColors.AlertCrimson,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricStat("SWS", "${latest.swsMin.toInt()}m")
                        MetricStat("REM", "${latest.remMin.toInt()}m")
                        MetricStat("LIGHT", "${latest.lightMin.toInt()}m")
                        MetricStat("RESTORATIVE", "${"%.0f".format(restPct)}%")
                    }
                }
            }
            item {
                TelemetryCard(
                    title = "14d Circadian Consistency & Rolling Debt",
                    badge = latestDaily?.let { "${it.circadianConsistencyPct.toInt()}%" } ?: "--",
                    badgeColor = EdgeColors.OptimalEmerald,
                ) {
                    Text(
                        text = "7d Sleep Debt: ${latestDaily?.sleepDebtMin?.toInt() ?: 0} min  •  Latency: ${latest.latencyMin.toInt()} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = EdgeColors.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    BaselineSparkline(
                        values = dailyMetrics.take(14).reversed().map { it.sleepPerfPct },
                        lineColor = EdgeColors.SleepIndigo,
                    )
                }
            }
        }
    }
}

@Composable
fun TelemetryInspectorScreen(hrSamples: List<HrSampleEntity>) {
    var windowHours by remember { mutableIntStateOf(24) }
    val filtered = remember(hrSamples, windowHours) {
        if (hrSamples.isEmpty()) emptyList()
        else {
            val cutoff = hrSamples.last().epochMs - windowHours * 3_600_000L
            hrSamples.filter { it.epochMs >= cutoff }
        }
    }
    var selectedIdx by remember(filtered.size) { mutableIntStateOf((filtered.size - 1).coerceAtLeast(0)) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EdgeColors.OledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("RAW INTRADAY INSPECTOR", style = MaterialTheme.typography.labelSmall, color = EdgeColors.TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 12, 24).forEach { hrs ->
                        Text(
                            text = "${hrs}H",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (windowHours == hrs) EdgeColors.StrainCyan else EdgeColors.TextMuted,
                            modifier = Modifier
                                .background(
                                    if (windowHours == hrs) EdgeColors.SurfaceElevated else EdgeColors.SurfaceCard,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { windowHours = hrs }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        item {
            TelemetryCard(
                title = "Drag to Scrub Waveform",
                badge = "${filtered.size} SAMPLES",
                badgeColor = EdgeColors.StrainCyan,
            ) {
                if (filtered.size >= 2) {
                    val sample = filtered[selectedIdx.coerceIn(0, filtered.lastIndex)]
                    val tsLabel = timeFmt.format(Instant.ofEpochMilli(sample.epochMs))
                    val approxRrMs = if (sample.bpm > 0) 60_000 / sample.bpm else 0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricStat("TIME", tsLabel)
                        MetricStat("HR", "${sample.bpm} bpm")
                        MetricStat("DERIVED R-R", "$approxRrMs ms")
                    }
                    Spacer(Modifier.height(12.dp))
                    ScrubbableWaveformCanvas(
                        values = filtered.map { it.bpm.toDouble() },
                        selectedIndex = selectedIdx,
                        onSelectIndex = { selectedIdx = it },
                        lineColor = EdgeColors.AlertCrimson,
                    )
                } else {
                    Text("Awaiting live or backfilled intraday samples.", color = EdgeColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
fun WorkoutsScreen(workouts: List<WorkoutEntity>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EdgeColors.OledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("WORKOUTS, HR ZONES & HRR KINETICS", style = MaterialTheme.typography.labelSmall, color = EdgeColors.TextMuted)
        }
        items(workouts.take(25)) { w ->
            val durMin = ((w.endEpochMs - w.startEpochMs) / 60_000L).coerceAtLeast(1L)
            TelemetryCard(
                title = w.sport,
                badge = "STR ${"%.1f".format(w.strainScore)}",
                badgeColor = EdgeColors.StrainCyan,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricStat("DUR", "${durMin}m")
                    MetricStat("AVG/MAX", "${w.avgHrBpm.toInt()}/${w.maxHrBpm}")
                    MetricStat("TRIMP", "${"%.0f".format(w.trimp)}")
                    MetricStat("HRR-60", w.hrRecovery60Bpm?.let { "-$it" } ?: "--")
                }
                val totalZ = w.zone1Sec + w.zone2Sec + w.zone3Sec + w.zone4Sec + w.zone5Sec
                if (totalZ > 0) {
                    Spacer(Modifier.height(8.dp))
                    StackedSegmentBar(
                        segments = listOf(
                            w.zone1Sec.toFloat() to EdgeColors.TextMuted,
                            w.zone2Sec.toFloat() to EdgeColors.StrainCyan,
                            w.zone3Sec.toFloat() to EdgeColors.OptimalEmerald,
                            w.zone4Sec.toFloat() to EdgeColors.ModerateAmber,
                            w.zone5Sec.toFloat() to EdgeColors.AlertCrimson,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    bleStatus: BleTelemetryStatus,
    isScanning: Boolean,
    scannedDevices: List<ScannedWhoopDevice>,
    statusMessage: String?,
    onStartScan: () -> Unit,
    onPairDevice: (ScannedWhoopDevice) -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onImportWhoopZip: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onExportSqlite: () -> Unit,
    onExportPdf: () -> Unit,
    onTriggerKwgtBroadcast: () -> Unit,
    onTriggerHealthConnectSync: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EdgeColors.OledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("STRAP, INTEGRATIONS & LOCAL EXPORTS", style = MaterialTheme.typography.labelSmall, color = EdgeColors.TextMuted)
        }
        if (!statusMessage.isNullOrBlank()) {
            item {
                TelemetryCard(title = "Status", badgeColor = EdgeColors.OptimalEmerald) {
                    Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = EdgeColors.OptimalEmerald)
                }
            }
        }
        item {
            TelemetryCard(
                title = "WHOOP 4.0 / 5.0 BLE Link",
                badge = bleStatus.state.name,
                badgeColor = if (bleStatus.state.name == "STREAMING") EdgeColors.OptimalEmerald else EdgeColors.ModerateAmber,
            ) {
                Text(
                    text = "Packets: ${bleStatus.packetsReceived} • CRC Errors: ${bleStatus.crcErrors}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EdgeColors.TextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionBtn(if (isScanning) "Scanning…" else "Scan WHOOP Strap", onStartScan)
                    ActionBtn("Doze Exempt", onRequestBatteryExemption)
                }
                scannedDevices.forEach { dev ->
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EdgeColors.SurfaceElevated, RoundedCornerShape(8.dp))
                            .clickable { onPairDevice(dev) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${dev.name} (${dev.family?.name ?: "AUTO"})", color = EdgeColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("${dev.rssi} dBm • PAIR", color = EdgeColors.StrainCyan, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        item {
            TelemetryCard(title = "Historical Import & Local Exports (SAF)", badge = "100% OFFLINE") {
                ActionBtn("Import Official WHOOP .zip Export", onImportWhoopZip, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionBtn("CSV", onExportCsv, Modifier.weight(1f))
                    ActionBtn("JSON", onExportJson, Modifier.weight(1f))
                    ActionBtn("SQLite", onExportSqlite, Modifier.weight(1f))
                    ActionBtn("PDF", onExportPdf, Modifier.weight(1f))
                }
            }
        }
        item {
            TelemetryCard(title = "KWGT / Tasker Broadcast Hooks", badge = "\$br(edge, ...)\$", badgeColor = EdgeColors.StrainCyan) {
                KwgtTaskerBroadcaster.formulaCheatsheet.forEach { (label, formula) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = EdgeColors.TextSecondary)
                        Text(formula, style = MaterialTheme.typography.labelSmall, color = EdgeColors.StrainCyan)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ActionBtn("Push Live Broadcast to KWGT / Tasker", onTriggerKwgtBroadcast, Modifier.fillMaxWidth())
            }
        }
        item {
            TelemetryCard(title = "Outbound Android Health Connect", badge = "DEDUPED") {
                ActionBtn("Sync Last 14 Days to Health Connect", onTriggerHealthConnectSync, Modifier.fillMaxWidth())
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ActionBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = EdgeColors.SurfaceElevated),
    ) {
        Text(text, color = EdgeColors.TextPrimary, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MetricStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = EdgeColors.TextMuted)
        Text(value, style = MaterialTheme.typography.titleMedium, color = EdgeColors.TextPrimary)
    }
}
