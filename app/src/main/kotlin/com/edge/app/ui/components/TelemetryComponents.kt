package com.edge.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.edge.analytics.FormulaTrace
import com.edge.app.ui.theme.EdgeColors

@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    badge: String? = null,
    badgeColor: Color = EdgeColors.TextSecondary,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
        shape = RoundedCornerShape(14.dp),
        color = EdgeColors.SurfaceCard,
        border = BorderStroke(1.dp, EdgeColors.Hairline),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = EdgeColors.TextMuted,
                    )
                    if (badge != null) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
fun HeroReadinessArc(
    recoveryPct: Int,
    strain: Double,
    acwr: Double,
    illnessFlag: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accent = when {
        recoveryPct >= 67 -> EdgeColors.OptimalEmerald
        recoveryPct >= 34 -> EdgeColors.ModerateAmber
        else -> EdgeColors.AlertCrimson
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(190.dp)) {
            val stroke = 12.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)

            drawArc(
                color = EdgeColors.Hairline,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            val sweep = (recoveryPct.coerceIn(0, 100) / 100f) * 260f
            drawArc(
                brush = Brush.sweepGradient(listOf(accent.copy(alpha = 0.6f), accent)),
                startAngle = 140f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "READINESS",
                style = MaterialTheme.typography.labelSmall,
                color = EdgeColors.TextMuted,
            )
            Text(
                text = "$recoveryPct%",
                style = MaterialTheme.typography.displayLarge,
                color = accent,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "STR ${"%.1f".format(strain)}  •  ACWR ${"%.2f".format(acwr)}",
                style = MaterialTheme.typography.labelSmall,
                color = EdgeColors.TextSecondary,
            )
            if (illnessFlag != "NORMAL") {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "AUTONOMIC $illnessFlag",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (illnessFlag == "ALERT") EdgeColors.AlertCrimson else EdgeColors.ModerateAmber,
                    modifier = Modifier
                        .background(EdgeColors.SurfaceElevated, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
fun BaselineSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    val minVal = values.minOrNull() ?: 0.0
    val maxVal = values.maxOrNull() ?: 1.0
    val range = (maxVal - minVal).coerceAtLeast(1.0)
    val mean = values.average()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        val meanY = size.height * (1f - ((mean - minVal) / range).toFloat())
        val bandHalf = size.height * 0.16f
        drawRect(
            color = EdgeColors.BaselineBand,
            topLeft = Offset(0f, (meanY - bandHalf).coerceAtLeast(0f)),
            size = Size(size.width, (bandHalf * 2f).coerceAtMost(size.height)),
        )

        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height * (1f - ((v - minVal) / range).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun StackedSegmentBar(
    segments: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
) {
    val total = segments.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.01f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for ((weight, color) in segments) {
            if (weight > 0f) {
                Box(
                    modifier = Modifier
                        .weight(weight / total)
                        .height(10.dp)
                        .background(color),
                )
            }
        }
    }
}

@Composable
fun ScrubbableWaveformCanvas(
    values: List<Double>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    val minVal = values.minOrNull() ?: 0.0
    val maxVal = values.maxOrNull() ?: 1.0
    val range = (maxVal - minVal).coerceAtLeast(1.0)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
            .pointerInput(values.size) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSelectIndex((frac * (values.size - 1)).toInt())
                }
            }
            .pointerInput(values.size) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSelectIndex((frac * (values.size - 1)).toInt())
                }
            },
    ) {
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height * (1f - ((v - minVal) / range).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        val clampedIdx = selectedIndex.coerceIn(0, values.lastIndex)
        val cx = clampedIdx * stepX
        val cy = size.height * (1f - ((values[clampedIdx] - minVal) / range).toFloat())
        drawLine(
            color = EdgeColors.TextSecondary.copy(alpha = 0.55f),
            start = Offset(cx, 0f),
            end = Offset(cx, size.height),
            strokeWidth = 1.dp.toPx(),
        )
        drawCircle(color = lineColor, radius = 5.dp.toPx(), center = Offset(cx, cy))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormulaTraceSheet(
    trace: FormulaTrace,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = EdgeColors.SurfaceCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "FORMULA TRACE // ${trace.metric.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = EdgeColors.StrainCyan,
            )
            Surface(
                color = EdgeColors.OledBlack,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EdgeColors.Hairline),
            ) {
                Text(
                    text = trace.formula,
                    style = MaterialTheme.typography.labelSmall,
                    color = EdgeColors.TextPrimary,
                    modifier = Modifier.padding(12.dp),
                )
            }
            trace.inputs.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(k, style = MaterialTheme.typography.bodyMedium, color = EdgeColors.TextSecondary)
                    Text("%.2f".format(v), style = MaterialTheme.typography.labelSmall, color = EdgeColors.TextPrimary)
                }
            }
            if (trace.note.isNotBlank()) {
                Text(trace.note, style = MaterialTheme.typography.bodyMedium, color = EdgeColors.TextMuted)
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}
