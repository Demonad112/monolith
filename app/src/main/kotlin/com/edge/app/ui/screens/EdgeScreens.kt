package com.edge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.edge.analytics.FormulaTrace
import com.edge.app.ui.components.AutonomicPhaseSpaceMatrix
import com.edge.app.ui.components.BaselineSparkline
import com.edge.app.ui.components.DualRailTensionBars
import com.edge.app.ui.components.FormulaTraceSheet
import com.edge.app.ui.components.MonolithActionButton
import com.edge.app.ui.components.MonolithManometerPanel
import com.edge.app.ui.components.MonolithMetricStat
import com.edge.app.ui.components.MonolithWindowChip
import com.edge.app.ui.components.PhaseSpacePoint
import com.edge.app.ui.components.PhaseSwitcher
import com.edge.app.ui.components.ScrubbableWaveformCanvas
import com.edge.app.ui.components.StackedSegmentBar
import com.edge.app.ui.components.TelemetryPanel
import com.edge.app.ui.components.TrainingPhase
import com.edge.app.ui.theme.MonolithColors
import com.edge.app.ui.theme.MonolithShapes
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
    val trajectory7d = dailyMetrics.take(7).reversed().map { PhaseSpacePoint(it.acwr, it.hrvZScore) }
    var activeTrace by remember { mutableStateOf<FormulaTrace?>(null) }
    var selectedPhase by remember { mutableStateOf(TrainingPhase.HYPERTROPHY) }

    activeTrace?.let { trace ->
        FormulaTraceSheet(trace = trace, onDismiss = { activeTrace = null })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.ObsidianVoid)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isDemo) "MONOLITH // ENGINE [DEMO]" else "MONOLITH // ENGINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.AshSilver,
                )
                val telemetryStrip = buildAnnotatedString {
                    if (liveHrBpm != null) {
                        withStyle(SpanStyle(color = MonolithColors.BoneReadout)) {
                            append("$liveHrBpm")
                        }
                        withStyle(SpanStyle(color = MonolithColors.AshSilver)) {
                            append(" BPM • ")
                        }
                    }
                    withStyle(SpanStyle(color = MonolithColors.AshSilver)) {
                        append("BAT ")
                    }
                    withStyle(SpanStyle(color = MonolithColors.BoneReadout)) {
                        append(batteryPct?.let { "$it%" } ?: "--%")
                    }
                }
                Text(
                    text = telemetryStrip,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        item {
            PhaseSwitcher(
                selectedPhase = selectedPhase,
                onSelectPhase = { selectedPhase = it },
            )
        }

        if (latest == null) {
            item {
                TelemetryPanel(
                    title = "NO TELEMETRY LINK",
                    badge = bleStatus.state.name,
                    badgeColor = MonolithColors.ArterialCrimson,
                ) {
                    Text(
                        text = "Pair your WHOOP 4.0 / 5.0 strap over BLE or import an official WHOOP .zip export in Settings to populate 60-day baselines.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonolithColors.AshSilver,
                    )
                }
            }
        } else {
            item {
                AutonomicPhaseSpaceMatrix(
                    recoveryPct = latest.recoveryScorePct,
                    hrvZScore = latest.hrvZScore,
                    acwr = latest.acwr,
                    illnessFlag = latest.illnessRiskFlag,
                    phase = selectedPhase,
                    trajectory7d = trajectory7d,
                    onClick = {
                        activeTrace = FormulaTrace(
                            metric = "Autonomic Phase-Space (${latest.recoveryScorePct}%)",
                            formula = "X = ACWR (EWMA_7d / EWMA_28d); Y = HRV_z (60d); Readiness = 0.50*S(HRV_z) + 0.25*S(-RHR_z) + 0.15*SleepPerf + 0.10*Stability",
                            inputs = mapOf(
                                "hrvZScore" to latest.hrvZScore,
                                "rhrZScore" to latest.rhrZScore,
                                "sleepPerfPct" to latest.sleepPerfPct,
                                "acwr" to latest.acwr,
                                "mrvCeilingAcwr" to selectedPhase.mrvCeilingAcwr,
                            ),
                            note = "7-day trajectory across SUPERCOMP / OVERLOAD / DETRAIN / BURNOUT quadrants.",
                        )
                    },
                )
            }

            item {
                DualRailTensionBars(
                    recoveryPct = latest.recoveryScorePct,
                    strain = latest.strainScore,
                    acwr = latest.acwr,
                    phase = selectedPhase,
                    onClick = {
                        activeTrace = FormulaTrace(
                            metric = "Dual-Rail Tension (${selectedPhase.label})",
                            formula = "Top = Recovery % (L→R); Bottom = Strain / 21 (R→L); Hairline = MRV_ceiling(${selectedPhase.label})",
                            inputs = mapOf(
                                "recoveryPct" to latest.recoveryScorePct.toDouble(),
                                "strainScore" to latest.strainScore,
                                "acwr" to latest.acwr,
                                "mrvCeilingAcwr" to selectedPhase.mrvCeilingAcwr,
                            ),
                            note = "Compares recovery capacity directly against acute sympathetic training drive.",
                        )
                    },
                )
            }

            item {
                MonolithManometerPanel(
                    strain = latest.strainScore,
                    acwr = latest.acwr,
                    illnessFlag = latest.illnessRiskFlag,
                    phase = selectedPhase,
                    onClick = {
                        activeTrace = FormulaTrace(
                            metric = "MRV Load Manometer (${selectedPhase.label})",
                            formula = "MRV_Pressure% = (ACWR / MRV_ceiling(${selectedPhase.label})) * 100",
                            inputs = mapOf(
                                "acwr" to latest.acwr,
                                "mrvTargetAcwr" to selectedPhase.mrvTargetAcwr,
                                "mrvCeilingAcwr" to selectedPhase.mrvCeilingAcwr,
                                "acuteLoad7d" to latest.acuteLoad7d,
                                "chronicLoad28d" to latest.chronicLoad28d,
                            ),
                            note = selectedPhase.description,
                        )
                    },
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TelemetryPanel(
                        modifier = Modifier.weight(1f),
                        title = "HRV RMSSD",
                        badge = "%+.2fσ".format(latest.hrvZScore),
                        badgeColor = if (latest.hrvZScore < -1.5) MonolithColors.ArterialCrimson else MonolithColors.AshSilver,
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
                            color = MonolithColors.BoneReadout,
                        )
                        Text(
                            text = "7D CV ${"%.1f".format(latest.hrvCv7dPct)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.MutedPewter,
                        )
                        Spacer(Modifier.height(6.dp))
                        BaselineSparkline(
                            values = chrono30.map { it.hrvRmssdMs },
                            startColor = MonolithColors.AshSilver,
                            lineColor = MonolithColors.OxbloodCore,
                        )
                    }

                    val acwrElevated = latest.acwr > selectedPhase.mrvCeilingAcwr
                    TelemetryPanel(
                        modifier = Modifier.weight(1f),
                        title = "SYSTOLE / RHR",
                        badge = "ACWR ${"%.2f".format(latest.acwr)}",
                        badgeColor = if (acwrElevated) MonolithColors.ArterialCrimson else MonolithColors.AshSilver,
                        onClick = {
                            activeTrace = FormulaTrace(
                                metric = "SYSTOLE & EWMA ACWR (7d / 28d)",
                                formula = "ACWR = EWMA_7d(TRIMP) / EWMA_28d(TRIMP)",
                                inputs = mapOf(
                                    "rhrBpm" to latest.rhrBpm,
                                    "rhrZScore" to latest.rhrZScore,
                                    "acuteLoad7d" to latest.acuteLoad7d,
                                    "chronicLoad28d" to latest.chronicLoad28d,
                                    "acwr" to latest.acwr,
                                    "todayTrimp" to latest.trimp,
                                ),
                                note = "Sweet spot: 0.80–1.30; Overreaching risk: >${"%.2f".format(selectedPhase.mrvCeilingAcwr)} (${selectedPhase.label}).",
                            )
                        },
                    ) {
                        Text(
                            text = "${"%.0f".format(latest.rhrBpm)} bpm",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MonolithColors.BoneReadout,
                        )
                        Text(
                            text = "TRIMP ${"%.0f".format(latest.trimp)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.MutedPewter,
                        )
                        Spacer(Modifier.height(6.dp))
                        BaselineSparkline(
                            values = chrono30.map { it.strainScore },
                            startColor = MonolithColors.OxbloodCore,
                            lineColor = MonolithColors.ArterialCrimson,
                        )
                    }
                }
            }

            item {
                val isRiskElevated = latest.illnessRiskFlag != "NORMAL"
                TelemetryPanel(
                    title = "CNS & SYSTEMIC RESTORATION",
                    badge = latest.illnessRiskFlag,
                    badgeColor = if (isRiskElevated) MonolithColors.ArterialCrimson else MonolithColors.AshSilver,
                    badgeBorderColor = if (isRiskElevated) MonolithColors.ArterialCrimson else null,
                    onClick = {
                        activeTrace = FormulaTrace(
                            metric = "CNS & Systemic Drift Guard",
                            formula = "Triggers >=2: TempΔ > +0.5°C, RespΔ > +1.5, RHR_z > +1.5, HRV_z < -1.5",
                            inputs = mapOf(
                                "skinTempDeltaC" to latest.skinTempDeltaC,
                                "respRateDeltaBpm" to latest.respRateDeltaBpm,
                                "rhrZScore" to latest.rhrZScore,
                                "hrvZScore" to latest.hrvZScore,
                                "sleepDebtMin" to latest.sleepDebtMin,
                                "circadianConsistencyPct" to latest.circadianConsistencyPct,
                            ),
                        )
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MonolithMetricStat(
                            label = "TEMP Δ",
                            value = "%+.2f°C".format(latest.skinTempDeltaC),
                            valueColor = if (latest.skinTempDeltaC > 0.5) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                        )
                        MonolithMetricStat(
                            label = "RESP Δ",
                            value = "%+.1f".format(latest.respRateDeltaBpm),
                            valueColor = if (latest.respRateDeltaBpm > 1.5) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                        )
                        MonolithMetricStat(
                            label = "DEBT",
                            value = "${latest.sleepDebtMin.toInt()}m",
                        )
                        MonolithMetricStat(
                            label = "CNS %",
                            value = "${latest.circadianConsistencyPct.toInt()}%",
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun SleepScreen(sleeps: List<SleepSessionEntity>, dailyMetrics: List<DailyMetricEntity>) {
    val latest = sleeps.firstOrNull()
    val latestDaily = dailyMetrics.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.ObsidianVoid)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "SLEEP & CNS ARCHITECTURE",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.AshSilver,
            )
        }
        if (latest == null) {
            item {
                TelemetryPanel(title = "NO SLEEP SESSIONS RECORDED") {
                    Text(
                        text = "Sync your strap or import a WHOOP archive in Settings to analyze sleep staging and circadian consistency.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonolithColors.AshSilver,
                    )
                }
            }
        } else {
            val totalMin = (latest.lightMin + latest.swsMin + latest.remMin).coerceAtLeast(1.0)
            val restPct = ((latest.swsMin + latest.remMin) / totalMin) * 100.0
            item {
                TelemetryPanel(
                    title = "LAST NIGHT HYPNOGRAM",
                    badge = "EFF ${"%.0f".format(latest.efficiencyPct)}%",
                    badgeColor = MonolithColors.AshSilver,
                ) {
                    Text(
                        text = "${(totalMin / 60).toInt()}h ${(totalMin % 60).toInt()}m",
                        style = MaterialTheme.typography.displayLarge,
                        color = MonolithColors.BoneReadout,
                    )
                    Spacer(Modifier.height(10.dp))
                    StackedSegmentBar(
                        segments = listOf(
                            latest.swsMin.toFloat() to MonolithColors.BoneReadout,
                            latest.remMin.toFloat() to MonolithColors.AshSilver,
                            latest.lightMin.toFloat() to MonolithColors.MutedPewter,
                            latest.awakeMin.toFloat() to MonolithColors.OxbloodCore,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MonolithMetricStat("SWS", "${latest.swsMin.toInt()}m")
                        MonolithMetricStat("REM", "${latest.remMin.toInt()}m")
                        MonolithMetricStat("LIGHT", "${latest.lightMin.toInt()}m")
                        MonolithMetricStat("AWAKE", "${latest.awakeMin.toInt()}m", valueColor = MonolithColors.AshSilver)
                    }
                }
            }
            item {
                TelemetryPanel(
                    title = "14D CIRCADIAN CONSISTENCY",
                    badge = latestDaily?.let { "${it.circadianConsistencyPct.toInt()}%" } ?: "--",
                    badgeColor = MonolithColors.AshSilver,
                ) {
                    Text(
                        text = "DEBT ${latestDaily?.sleepDebtMin?.toInt() ?: 0}m  •  LATENCY ${latest.latencyMin.toInt()}m  •  RESTORATIVE ${"%.0f".format(restPct)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.MutedPewter,
                    )
                    Spacer(Modifier.height(8.dp))
                    BaselineSparkline(
                        values = dailyMetrics.take(14).reversed().map { it.sleepPerfPct },
                        startColor = MonolithColors.AshSilver,
                        lineColor = MonolithColors.OxbloodCore,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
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
            .background(MonolithColors.ObsidianVoid)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ICHOR // INTRADAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.AshSilver,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6, 12, 24).forEach { hrs ->
                        MonolithWindowChip(
                            text = "${hrs}H",
                            selected = windowHours == hrs,
                            onClick = { windowHours = hrs },
                        )
                    }
                }
            }
        }
        item {
            TelemetryPanel(
                title = "OSCILLOSCOPE // SCRUB WAVEFORM",
                badge = "${filtered.size} SAMPLES",
                badgeColor = MonolithColors.AshSilver,
            ) {
                if (filtered.size >= 2) {
                    val sample = filtered[selectedIdx.coerceIn(0, filtered.lastIndex)]
                    val tsLabel = timeFmt.format(Instant.ofEpochMilli(sample.epochMs))
                    val approxRrMs = if (sample.bpm > 0) 60_000 / sample.bpm else 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MonolithMetricStat("TIME", tsLabel)
                        MonolithMetricStat("HR", "${sample.bpm} bpm", valueColor = MonolithColors.ArterialCrimson)
                        MonolithMetricStat("R-R", "$approxRrMs ms")
                    }
                    Spacer(Modifier.height(12.dp))
                    ScrubbableWaveformCanvas(
                        values = filtered.map { it.bpm.toDouble() },
                        selectedIndex = selectedIdx,
                        onSelectIndex = { selectedIdx = it },
                        lineColor = MonolithColors.ArterialCrimson,
                    )
                } else {
                    Text(
                        text = "Awaiting live or backfilled intraday samples.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonolithColors.AshSilver,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun WorkoutsScreen(workouts: List<WorkoutEntity>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MonolithColors.ObsidianVoid)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "WORKOUTS // HR ZONES & HRR KINETICS",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.AshSilver,
            )
        }
        if (workouts.isEmpty()) {
            item {
                TelemetryPanel(title = "NO WORKOUTS RECORDED") {
                    Text(
                        text = "Completed sessions and HR zone distributions will populate automatically after BLE sync or WHOOP archive import.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonolithColors.AshSilver,
                    )
                }
            }
        } else {
            items(workouts.take(25)) { w ->
                val durMin = ((w.endEpochMs - w.startEpochMs) / 60_000L).coerceAtLeast(1L)
                val highStrain = w.strainScore >= 14.0
                TelemetryPanel(
                    title = w.sport,
                    badge = "STR ${"%.1f".format(w.strainScore)}",
                    badgeColor = if (highStrain) MonolithColors.ArterialCrimson else MonolithColors.AshSilver,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MonolithMetricStat("DUR", "${durMin}m")
                        MonolithMetricStat("AVG/MAX", "${w.avgHrBpm.toInt()}/${w.maxHrBpm}")
                        MonolithMetricStat("TRIMP", "${"%.0f".format(w.trimp)}")
                        MonolithMetricStat("HRR-60", w.hrRecovery60Bpm?.let { "-$it" } ?: "--")
                    }
                    val totalZ = w.zone1Sec + w.zone2Sec + w.zone3Sec + w.zone4Sec + w.zone5Sec
                    if (totalZ > 0) {
                        Spacer(Modifier.height(10.dp))
                        StackedSegmentBar(
                            segments = listOf(
                                w.zone1Sec.toFloat() to MonolithColors.MutedPewter.copy(alpha = 0.55f),
                                w.zone2Sec.toFloat() to MonolithColors.MutedPewter,
                                w.zone3Sec.toFloat() to MonolithColors.AshSilver,
                                w.zone4Sec.toFloat() to MonolithColors.OxbloodCore,
                                w.zone5Sec.toFloat() to MonolithColors.ArterialCrimson,
                            ),
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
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
            .background(MonolithColors.ObsidianVoid)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "SYSTEM // STRAP, INTEGRATIONS & EXPORTS",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.AshSilver,
            )
        }
        if (!statusMessage.isNullOrBlank()) {
            item {
                TelemetryPanel(
                    title = "TELEMETRY STATUS",
                    badge = "ACTIVE",
                    badgeColor = MonolithColors.BoneReadout,
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MonolithColors.BoneReadout,
                    )
                }
            }
        }
        item {
            val isStreaming = bleStatus.state.name == "STREAMING"
            TelemetryPanel(
                title = "WHOOP 4.0 / 5.0 BLE LINK",
                badge = bleStatus.state.name,
                badgeColor = if (isStreaming) MonolithColors.BoneReadout else MonolithColors.ArterialCrimson,
                badgeBorderColor = if (isStreaming) MonolithColors.TarnishedHairline else MonolithColors.ArterialCrimson,
            ) {
                Text(
                    text = "PACKETS ${bleStatus.packetsReceived}  •  CRC ERRORS ${bleStatus.crcErrors}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.AshSilver,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonolithActionButton(
                        text = if (isScanning) "Scanning…" else "Scan WHOOP Strap",
                        onClick = onStartScan,
                        modifier = Modifier.weight(1f),
                        isAccent = isScanning,
                    )
                    MonolithActionButton(
                        text = "Doze Exempt",
                        onClick = onRequestBatteryExemption,
                    )
                }
                scannedDevices.forEach { dev ->
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MonolithColors.CharcoalElevated, MonolithShapes.Chip)
                            .border(1.dp, MonolithColors.TarnishedHairline, MonolithShapes.Chip)
                            .clickable { onPairDevice(dev) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${dev.name} (${dev.family?.name ?: "AUTO"})",
                            color = MonolithColors.BoneReadout,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${dev.rssi} dBm • PAIR",
                            color = MonolithColors.ArterialCrimson,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
        item {
            TelemetryPanel(
                title = "HISTORICAL IMPORT & LOCAL EXPORTS (SAF)",
                badge = "100% OFFLINE",
                badgeColor = MonolithColors.AshSilver,
            ) {
                MonolithActionButton(
                    text = "Import Official WHOOP .zip Export",
                    onClick = onImportWhoopZip,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonolithActionButton("CSV", onExportCsv, Modifier.weight(1f))
                    MonolithActionButton("JSON", onExportJson, Modifier.weight(1f))
                    MonolithActionButton("SQLite", onExportSqlite, Modifier.weight(1f))
                    MonolithActionButton("PDF", onExportPdf, Modifier.weight(1f))
                }
            }
        }
        item {
            TelemetryPanel(
                title = "KWGT / TASKER BROADCAST HOOKS",
                badge = "\$br(edge, ...)\$",
                badgeColor = MonolithColors.AshSilver,
            ) {
                KwgtTaskerBroadcaster.formulaCheatsheet.entries.forEachIndexed { idx, (label, formula) ->
                    if (idx > 0) {
                        HorizontalDivider(color = MonolithColors.TarnishedHairline.copy(alpha = 0.5f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MonolithColors.AshSilver,
                        )
                        Text(
                            text = formula,
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.BoneReadout,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                MonolithActionButton(
                    text = "Push Live Broadcast to KWGT / Tasker",
                    onClick = onTriggerKwgtBroadcast,
                    modifier = Modifier.fillMaxWidth(),
                    isAccent = true,
                )
            }
        }
        item {
            TelemetryPanel(
                title = "OUTBOUND ANDROID HEALTH CONNECT",
                badge = "DEDUPED",
                badgeColor = MonolithColors.AshSilver,
            ) {
                MonolithActionButton(
                    text = "Sync Last 14 Days to Health Connect",
                    onClick = onTriggerHealthConnectSync,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
