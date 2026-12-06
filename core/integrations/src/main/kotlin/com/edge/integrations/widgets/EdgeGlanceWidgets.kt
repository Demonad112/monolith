package com.edge.integrations.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.edge.data.db.EdgeDatabase
import kotlin.math.roundToInt

private object MonolithGlanceColors {
    val ObsidianVoid = Color(0xFF000000)
    val OxidizedPlate = Color(0xFF07080A)
    val CharcoalElevated = Color(0xFF111318)
    val TarnishedHairline = Color(0xFF27272A)
    val BoneReadout = Color(0xFFE5E7EB)
    val AshSilver = Color(0xFF9CA3AF)
    val MutedPewter = Color(0xFF525866)
    val OxbloodCore = Color(0xFF7F1D1D)
    val ArterialCrimson = Color(0xFFDC2626)
}

object EdgeWidgetRefresher {
    suspend fun refreshAll(context: Context) {
        runCatching { EdgeCompactWidget().updateAll(context) }
        runCatching { EdgeCockpitWidget().updateAll(context) }
        runCatching { EdgeTrendWidget().updateAll(context) }
    }
}

@Composable
private fun MonolithWidgetFrame(
    isAlert: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(if (isAlert) MonolithGlanceColors.ArterialCrimson else MonolithGlanceColors.TarnishedHairline)
            .padding(1.dp),
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(MonolithGlanceColors.ObsidianVoid),
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(2.dp),
            ) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .background(MonolithGlanceColors.OxbloodCore),
                ) {}
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .background(MonolithGlanceColors.ArterialCrimson),
                ) {}
            }
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(MonolithGlanceColors.OxidizedPlate)
                    .padding(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun GlanceSegmentedBar(
    fraction: Float,
    segments: Int = 10,
    modifier: GlanceModifier = GlanceModifier.fillMaxWidth().height(5.dp),
) {
    val active = (fraction.coerceIn(0f, 1f) * segments).roundToInt().coerceIn(0, segments)
    Row(modifier = modifier) {
        for (i in 0 until segments) {
            if (i > 0) {
                Spacer(GlanceModifier.width(2.dp))
            }
            val color = when {
                i >= active -> MonolithGlanceColors.CharcoalElevated
                i >= (segments * 0.6f).toInt() -> MonolithGlanceColors.ArterialCrimson
                else -> MonolithGlanceColors.OxbloodCore
            }
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .background(color),
            ) {}
        }
    }
}

class EdgeCompactWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = EdgeDatabase.build(context).telemetryDao()
        val latest = dao.getRecentDailyMetrics(1).firstOrNull()
        val recPct = latest?.recoveryScorePct ?: 0
        val hrv = latest?.hrvRmssdMs?.let { "%.0f".format(it) } ?: "--"
        val hrvZ = latest?.hrvZScore?.let { "%+.1fσ".format(it) } ?: "--"
        val rhr = latest?.rhrBpm?.let { "%.0f".format(it) } ?: "--"
        val cns = latest?.illnessRiskFlag ?: "NORMAL"
        val isAlert = cns != "NORMAL"

        provideContent {
            MonolithWidgetFrame(isAlert = isAlert) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MONOLITH",
                        style = TextStyle(
                            color = ColorProvider(MonolithGlanceColors.AshSilver),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        text = cns,
                        style = TextStyle(
                            color = ColorProvider(
                                if (isAlert) MonolithGlanceColors.ArterialCrimson else MonolithGlanceColors.MutedPewter,
                            ),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = if (latest != null) "$recPct%" else "--%",
                    style = TextStyle(
                        color = ColorProvider(MonolithGlanceColors.BoneReadout),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(GlanceModifier.height(4.dp))
                GlanceSegmentedBar(fraction = recPct / 100f)
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = "HRV $hrv ($hrvZ)",
                    style = TextStyle(
                        color = ColorProvider(MonolithGlanceColors.BoneReadout),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                )
                Text(
                    text = "RHR $rhr bpm",
                    style = TextStyle(
                        color = ColorProvider(MonolithGlanceColors.AshSilver),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                )
            }
        }
    }
}

class EdgeCockpitWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = EdgeDatabase.build(context).telemetryDao()
        val latest = dao.getRecentDailyMetrics(1).firstOrNull()

        val recPct = latest?.recoveryScorePct ?: 0
        val hrv = latest?.hrvRmssdMs?.let { "%.0f".format(it) } ?: "--"
        val hrvZ = latest?.hrvZScore?.let { "%+.1fσ".format(it) } ?: "--"
        val strain = latest?.strainScore?.let { "%.1f".format(it) } ?: "--"
        val acwrVal = latest?.acwr ?: 0.0
        val acwr = latest?.acwr?.let { "%.2f".format(it) } ?: "--"
        val debt = latest?.sleepDebtMin?.let { "${it.toInt()}m" } ?: "--"
        val overMrv = acwrVal > 1.50

        provideContent {
            MonolithWidgetFrame(isAlert = overMrv || (latest?.illnessRiskFlag ?: "NORMAL") != "NORMAL") {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MONOLITH // TELEMETRY",
                        style = TextStyle(
                            color = ColorProvider(MonolithGlanceColors.AshSilver),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        text = "ACWR $acwr",
                        style = TextStyle(
                            color = ColorProvider(
                                if (overMrv) MonolithGlanceColors.ArterialCrimson else MonolithGlanceColors.BoneReadout,
                            ),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = if (latest != null) "$recPct%" else "--%",
                        style = TextStyle(
                            color = ColorProvider(MonolithGlanceColors.BoneReadout),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(GlanceModifier.width(12.dp))
                    Column {
                        Text(
                            text = "HRV $hrv ms ($hrvZ)",
                            style = TextStyle(
                                color = ColorProvider(MonolithGlanceColors.BoneReadout),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                        )
                        Text(
                            text = "STR $strain • DEBT $debt",
                            style = TextStyle(
                                color = ColorProvider(MonolithGlanceColors.AshSilver),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                        )
                    }
                }
                Spacer(GlanceModifier.height(8.dp))
                GlanceSegmentedBar(fraction = (acwrVal / 1.80).toFloat(), segments = 12)
            }
        }
    }
}

class EdgeTrendWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = EdgeDatabase.build(context).telemetryDao()
        val last7 = dao.getRecentDailyMetrics(7).reversed()
        val latest = last7.lastOrNull()
        val recPct = latest?.recoveryScorePct ?: 0
        val overMrv = (latest?.acwr ?: 0.0) > 1.50

        provideContent {
            MonolithWidgetFrame(isAlert = overMrv) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MONOLITH // 7D READINESS",
                        style = TextStyle(
                            color = ColorProvider(MonolithGlanceColors.AshSilver),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        text = if (latest != null) "$recPct% • ACWR ${"%.2f".format(latest.acwr)}" else "NO DATA",
                        style = TextStyle(
                            color = ColorProvider(
                                if (overMrv) MonolithGlanceColors.ArterialCrimson else MonolithGlanceColors.BoneReadout,
                            ),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                for (day in last7.takeLast(5).reversed()) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = day.dayIso.takeLast(5),
                            style = TextStyle(
                                color = ColorProvider(MonolithGlanceColors.MutedPewter),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                        GlanceSegmentedBar(
                            fraction = day.recoveryScorePct / 100f,
                            segments = 8,
                            modifier = GlanceModifier.defaultWeight().height(5.dp),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                        Text(
                            text = "${day.recoveryScorePct}%  HRV ${"%.0f".format(day.hrvRmssdMs)}  STR ${"%.1f".format(day.strainScore)}",
                            style = TextStyle(
                                color = ColorProvider(
                                    if (day.strainScore >= 15.0) MonolithGlanceColors.ArterialCrimson else MonolithGlanceColors.BoneReadout,
                                ),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                        )
                    }
                }
            }
        }
    }
}

class EdgeCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EdgeCompactWidget()
}

class EdgeCockpitWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EdgeCockpitWidget()
}

class EdgeTrendWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EdgeTrendWidget()
}
