package com.edge.integrations.widgets

import android.content.Context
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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.edge.data.db.EdgeDatabase

object EdgeWidgetRefresher {
    suspend fun refreshAll(context: Context) {
        runCatching { EdgeCompactWidget().updateAll(context) }
        runCatching { EdgeCockpitWidget().updateAll(context) }
        runCatching { EdgeTrendWidget().updateAll(context) }
    }
}

private fun recoveryColor(recPct: Int): Color = when {
    recPct >= 67 -> Color(0xFF10B981)
    recPct >= 34 -> Color(0xFFF59E0B)
    else -> Color(0xFFEF4444)
}

class EdgeCompactWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = EdgeDatabase.build(context).telemetryDao()
        val latest = dao.getRecentDailyMetrics(1).firstOrNull()
        val recPct = latest?.recoveryScorePct ?: 0
        val hrv = latest?.hrvRmssdMs?.let { "%.0f".format(it) } ?: "--"
        val hrvZ = latest?.hrvZScore?.let { "%+.1fσ".format(it) } ?: "--"
        val rhr = latest?.rhrBpm?.let { "%.0f".format(it) } ?: "--"

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF000000))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MONOLITH",
                    style = TextStyle(color = ColorProvider(Color(0xFF64748B)), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = if (latest != null) "$recPct%" else "--%",
                    style = TextStyle(color = ColorProvider(recoveryColor(recPct)), fontSize = 30.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "HRV $hrv ($hrvZ)",
                    style = TextStyle(color = ColorProvider(Color(0xFFE2E8F0)), fontSize = 11.sp),
                )
                Text(
                    text = "RHR $rhr bpm",
                    style = TextStyle(color = ColorProvider(Color(0xFF94A3B8)), fontSize = 10.sp),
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
        val acwr = latest?.acwr?.let { "%.2f".format(it) } ?: "--"
        val debt = latest?.sleepDebtMin?.let { "${it.toInt()}m" } ?: "--"

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF000000))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MONOLITH TELEMETRY",
                    style = TextStyle(color = ColorProvider(Color(0xFF64748B)), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (latest != null) "$recPct%" else "--%",
                        style = TextStyle(color = ColorProvider(recoveryColor(recPct)), fontSize = 32.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(GlanceModifier.width(12.dp))
                    Column {
                        Text(
                            text = "HRV $hrv ms ($hrvZ)",
                            style = TextStyle(color = ColorProvider(Color(0xFFE2E8F0)), fontSize = 12.sp),
                        )
                        Text(
                            text = "STR $strain • ACWR $acwr • DEBT $debt",
                            style = TextStyle(color = ColorProvider(Color(0xFF94A3B8)), fontSize = 11.sp),
                        )
                    }
                }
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

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF000000))
                    .padding(14.dp),
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        text = "MONOLITH 7D READINESS",
                        style = TextStyle(color = ColorProvider(Color(0xFF64748B)), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = if (latest != null) "$recPct%  •  HRV ${"%.0f".format(latest.hrvRmssdMs)} ms  •  ACWR ${"%.2f".format(latest.acwr)}" else "No Data",
                    style = TextStyle(color = ColorProvider(recoveryColor(recPct)), fontSize = 14.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.height(8.dp))
                for (day in last7.takeLast(5).reversed()) {
                    Text(
                        text = "${day.dayIso.takeLast(5)}   REC ${day.recoveryScorePct}%   HRV ${"%.0f".format(day.hrvRmssdMs)}   STR ${"%.1f".format(day.strainScore)}",
                        style = TextStyle(color = ColorProvider(Color(0xFFCBD5E1)), fontSize = 11.sp),
                    )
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
