package com.edge.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edge.analytics.FormulaTrace
import com.edge.app.ui.theme.MonolithColors
import com.edge.app.ui.theme.MonolithShapes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TrainingPhase(
    val label: String,
    val mrvTargetAcwr: Double,
    val mrvCeilingAcwr: Double,
    val description: String,
) {
    HYPERTROPHY(
        label = "HYPERTROPHY",
        mrvTargetAcwr = 1.25,
        mrvCeilingAcwr = 1.50,
        description = "Progressive overload phase; MRV burnout tipping point at 1.50 ACWR.",
    ),
    CUT(
        label = "CUT",
        mrvTargetAcwr = 1.05,
        mrvCeilingAcwr = 1.30,
        description = "Deficit CNS preservation; MRV burnout tipping point tightened to 1.30 ACWR.",
    ),
    STAGE(
        label = "STAGE",
        mrvTargetAcwr = 0.85,
        mrvCeilingAcwr = 1.05,
        description = "Peak-week taper & supercompensation; MRV ceiling locked at 1.05 ACWR.",
    ),
}

enum class MonolithNavTab(val label: String) {
    COCKPIT("Cockpit"),
    SLEEP("Sleep"),
    ICHOR("Ichor"),
    WORKOUTS("Workouts"),
    SETTINGS("Settings"),
}

@Composable
fun MonolithBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MonolithColors.OxidizedPlate)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = MonolithColors.TarnishedHairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonolithNavTab.entries.forEachIndexed { idx, tab ->
                val isSelected = selectedTab == idx
                val glyphColor = if (isSelected) MonolithColors.BoneReadout else MonolithColors.MutedPewter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = tab.label
                            selected = isSelected
                        }
                        .clickable(role = Role.Tab) { onSelectTab(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(MonolithColors.ArterialCrimson),
                        )
                    }
                    Canvas(modifier = Modifier.size(22.dp)) {
                        drawMonolithNavGlyph(tab = tab, color = glyphColor)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMonolithNavGlyph(tab: MonolithNavTab, color: Color) {
    val sw = 1.6.dp.toPx()
    val stroke = Stroke(width = sw, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f

    when (tab) {
        MonolithNavTab.COCKPIT -> {
            // Angular instrument dial arc + precision needle
            val inset = sw
            drawArc(
                color = color,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(cx, cy),
                end = Offset(cx + w * 0.24f, cy - h * 0.24f),
                strokeWidth = sw,
                cap = StrokeCap.Square,
            )
            drawRect(
                color = color,
                topLeft = Offset(cx - sw, cy - sw),
                size = Size(sw * 2f, sw * 2f),
            )
        }

        MonolithNavTab.SLEEP -> {
            // Angular geometric crescent / architectural sleep vault
            val path = Path().apply {
                moveTo(w * 0.68f, h * 0.14f)
                lineTo(w * 0.30f, h * 0.26f)
                lineTo(w * 0.18f, h * 0.56f)
                lineTo(w * 0.36f, h * 0.84f)
                lineTo(w * 0.78f, h * 0.80f)
                lineTo(w * 0.52f, h * 0.64f)
                lineTo(w * 0.46f, h * 0.40f)
                close()
            }
            drawPath(path = path, color = color, style = stroke)
        }

        MonolithNavTab.ICHOR -> {
            // Sharp ECG / arterial pulse waveform
            val path = Path().apply {
                moveTo(w * 0.04f, cy)
                lineTo(w * 0.24f, cy)
                lineTo(w * 0.36f, h * 0.20f)
                lineTo(w * 0.52f, h * 0.82f)
                lineTo(w * 0.66f, h * 0.36f)
                lineTo(w * 0.76f, cy)
                lineTo(w * 0.96f, cy)
            }
            drawPath(path = path, color = color, style = stroke)
        }

        MonolithNavTab.WORKOUTS -> {
            // Sharp industrial barbell / kinetic load glyph
            drawLine(color = color, start = Offset(w * 0.22f, cy), end = Offset(w * 0.78f, cy), strokeWidth = sw)
            drawRect(color = color, topLeft = Offset(w * 0.14f, h * 0.24f), size = Size(w * 0.12f, h * 0.52f), style = stroke)
            drawRect(color = color, topLeft = Offset(w * 0.74f, h * 0.24f), size = Size(w * 0.12f, h * 0.52f), style = stroke)
            drawLine(color = color, start = Offset(w * 0.06f, h * 0.36f), end = Offset(w * 0.06f, h * 0.64f), strokeWidth = sw)
            drawLine(color = color, start = Offset(w * 0.94f, h * 0.36f), end = Offset(w * 0.94f, h * 0.64f), strokeWidth = sw)
        }

        MonolithNavTab.SETTINGS -> {
            // Hexagonal hardware calibration nut + center reticle
            val r = w * 0.42f
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val angle = (i * 60.0 - 30.0) * (PI / 180.0)
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(path = hex, color = color, style = stroke)
            drawRect(
                color = color,
                topLeft = Offset(cx - w * 0.12f, cy - h * 0.12f),
                size = Size(w * 0.24f, h * 0.24f),
                style = stroke,
            )
        }
    }
}

@Composable
fun TelemetryPanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    badge: String? = null,
    badgeColor: Color = MonolithColors.AshSilver,
    badgeBorderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = if (onClick != null) {
            modifier
                .clip(MonolithShapes.Panel)
                .clickable(onClick = onClick)
        } else {
            modifier
        },
        shape = MonolithShapes.Panel,
        color = MonolithColors.OxidizedPlate,
        border = BorderStroke(1.dp, MonolithColors.TarnishedHairline),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.AshSilver,
                    )
                    if (badge != null) {
                        val badgeModifier = if (badgeBorderColor != null) {
                            Modifier
                                .background(MonolithColors.CharcoalElevated, MonolithShapes.Chip)
                                .border(1.dp, badgeBorderColor, MonolithShapes.Chip)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        } else {
                            Modifier
                        }
                        Text(
                            text = badge.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            modifier = badgeModifier,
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
fun PhaseSwitcher(
    selectedPhase: TrainingPhase,
    onSelectPhase: (TrainingPhase) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MonolithShapes.Chip,
        color = MonolithColors.OxidizedPlate,
        border = BorderStroke(1.dp, MonolithColors.TarnishedHairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrainingPhase.entries.forEachIndexed { idx, phase ->
                val isSelected = phase == selectedPhase
                if (idx > 0) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MonolithColors.TarnishedHairline),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (isSelected) MonolithColors.CharcoalElevated else Color.Transparent,
                        )
                        .clickable { onSelectPhase(phase) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(MonolithColors.ArterialCrimson),
                        )
                    }
                    Text(
                        text = phase.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MonolithColors.BoneReadout else MonolithColors.MutedPewter,
                    )
                }
            }
        }
    }
}

@Composable
fun HeroInstrumentDial(
    recoveryPct: Int,
    strain: Double,
    acwr: Double,
    illnessFlag: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clampedRecovery = recoveryPct.coerceIn(0, 100)
    val normalizedStrain = (strain / 21.0).coerceIn(0.0, 1.0).toFloat()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(228.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(216.dp)) {
            val totalSegments = 40
            val startAngle = 140f
            val totalSweep = 260f
            val gapDeg = 2.2f
            val segmentSweep = (totalSweep - gapDeg * (totalSegments - 1)) / totalSegments
            val activeSegments = ((clampedRecovery / 100f) * totalSegments).roundToInt().coerceIn(0, totalSegments)

            val center = Offset(size.width / 2f, size.height / 2f)
            val outerTickRadius = size.minDimension / 2f - 2.dp.toPx()
            val arcInset = 18.dp.toPx()
            val arcStroke = 11.dp.toPx()
            val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
            val arcTopLeft = Offset(arcInset, arcInset)

            // Outer razor-thin precision tick ring
            for (i in 0..totalSegments) {
                val deg = startAngle + (i.toFloat() / totalSegments) * totalSweep
                val rad = deg * (PI / 180.0)
                val isMajor = i % 5 == 0
                val tickLen = if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                val startR = outerTickRadius
                val endR = outerTickRadius - tickLen
                val tickColor = when {
                    i == activeSegments && activeSegments > 0 -> MonolithColors.BoneReadout
                    isMajor -> MonolithColors.AshSilver
                    else -> MonolithColors.TarnishedHairline
                }
                drawLine(
                    color = tickColor,
                    start = Offset(
                        x = center.x + (startR * cos(rad)).toFloat(),
                        y = center.y + (startR * sin(rad)).toFloat(),
                    ),
                    end = Offset(
                        x = center.x + (endR * cos(rad)).toFloat(),
                        y = center.y + (endR * sin(rad)).toFloat(),
                    ),
                    strokeWidth = if (isMajor) 1.25.dp.toPx() else 0.75.dp.toPx(),
                    cap = StrokeCap.Butt,
                )
            }

            // Segmented Readiness arc (OxbloodCore -> ArterialCrimson)
            for (i in 0 until totalSegments) {
                val segStart = startAngle + i * (segmentSweep + gapDeg)
                val isActive = i < activeSegments
                val segColor = if (isActive) {
                    val progress = if (activeSegments <= 1) 1f else i.toFloat() / (activeSegments - 1).toFloat()
                    lerp(MonolithColors.OxbloodCore, MonolithColors.ArterialCrimson, progress)
                } else {
                    MonolithColors.TarnishedHairline
                }
                drawArc(
                    color = segColor,
                    startAngle = segStart,
                    sweepAngle = segmentSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke, cap = StrokeCap.Butt),
                )
            }

            // Inner concentric Strain telemetry ring
            val innerInset = arcInset + arcStroke + 6.dp.toPx()
            val innerSize = Size(size.width - innerInset * 2f, size.height - innerInset * 2f)
            val innerTopLeft = Offset(innerInset, innerInset)
            val innerStroke = 2.dp.toPx()

            drawArc(
                color = MonolithColors.TarnishedHairline.copy(alpha = 0.6f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = innerStroke, cap = StrokeCap.Butt),
            )
            if (normalizedStrain > 0f) {
                drawArc(
                    color = MonolithColors.AshSilver,
                    startAngle = startAngle,
                    sweepAngle = totalSweep * normalizedStrain,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerStroke, cap = StrokeCap.Butt),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "READINESS",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.AshSilver,
            )
            Text(
                text = "$clampedRecovery%",
                style = MaterialTheme.typography.displayLarge,
                color = MonolithColors.BoneReadout,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "STR ${"%.1f".format(strain)}  •  ACWR ${"%.2f".format(acwr)}",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.AshSilver,
            )
            if (illnessFlag != "NORMAL") {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "CNS $illnessFlag",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.ArterialCrimson,
                    modifier = Modifier
                        .background(MonolithColors.CharcoalElevated, MonolithShapes.Chip)
                        .border(1.dp, MonolithColors.ArterialCrimson, MonolithShapes.Chip)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
fun VolumeThresholdBar(
    acwr: Double,
    strain: Double,
    phase: TrainingPhase,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // Scale ACWR across [0.00 .. 1.80] so all phase MRV ceilings (1.05, 1.30, 1.50) sit cleanly in-frame.
    val maxScale = 1.80
    val currentFrac = (acwr / maxScale).coerceIn(0.0, 1.0).toFloat()
    val targetFrac = (phase.mrvTargetAcwr / maxScale).coerceIn(0.0, 1.0).toFloat()
    val ceilingFrac = (phase.mrvCeilingAcwr / maxScale).coerceIn(0.0, 1.0).toFloat()

    val isOverreaching = acwr > phase.mrvCeilingAcwr
    val isInOptimalZone = acwr >= (phase.mrvTargetAcwr * 0.72) && !isOverreaching
    val statusText = when {
        isOverreaching -> "BURNOUT RISK"
        isInOptimalZone -> "HYPERTROPHY ZONE"
        else -> "SUB-THRESHOLD"
    }
    val statusColor = when {
        isOverreaching -> MonolithColors.ArterialCrimson
        isInOptimalZone -> MonolithColors.BoneReadout
        else -> MonolithColors.MutedPewter
    }

    TelemetryPanel(
        modifier = modifier.fillMaxWidth(),
        title = "VOLUME THRESHOLD",
        badge = statusText,
        badgeColor = statusColor,
        badgeBorderColor = if (isOverreaching) MonolithColors.ArterialCrimson else null,
        onClick = onClick,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(MonolithShapes.Bar)
                .background(MonolithColors.ObsidianVoid)
                .border(1.dp, MonolithColors.TarnishedHairline, MonolithShapes.Bar),
        ) {
            val w = size.width
            val h = size.height

            val zoneStart = w * (targetFrac * 0.72f)
            val zoneEnd = w * ceilingFrac
            drawRect(
                color = MonolithColors.CharcoalElevated,
                topLeft = Offset(zoneStart, 0f),
                size = Size((zoneEnd - zoneStart).coerceAtLeast(0f), h),
            )

            val fillWidth = (w * currentFrac).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                val fillBrush = if (acwr >= phase.mrvTargetAcwr) {
                    Brush.horizontalGradient(
                        colors = listOf(MonolithColors.OxbloodCore, MonolithColors.ArterialCrimson),
                        startX = 0f,
                        endX = fillWidth,
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(MonolithColors.OxbloodCore.copy(alpha = 0.75f), MonolithColors.OxbloodCore),
                        startX = 0f,
                        endX = fillWidth,
                    )
                }
                drawRect(
                    brush = fillBrush,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, h),
                )
            }

            val tickCount = 6
            for (i in 1 until tickCount) {
                val tx = w * (i.toFloat() / tickCount)
                drawLine(
                    color = MonolithColors.TarnishedHairline.copy(alpha = 0.75f),
                    start = Offset(tx, h * 0.6f),
                    end = Offset(tx, h),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val mrvX = w * ceilingFrac
            drawLine(
                color = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                start = Offset(mrvX, 0f),
                end = Offset(mrvX, h),
                strokeWidth = 2.dp.toPx(),
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "LOAD ${"%.2f".format(acwr)}",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.AshSilver,
            )
            Text(
                text = "MRV ${"%.2f".format(phase.mrvCeilingAcwr)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
            )
            Text(
                text = "STR ${"%.1f".format(strain)}/21",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.MutedPewter,
            )
        }
    }
}

@Composable
fun BaselineSparkline(
    values: List<Double>,
    lineColor: Color,
    startColor: Color = lineColor,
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
        val padY = 4.dp.toPx()
        val drawHeight = (size.height - padY * 2f).coerceAtLeast(1f)
        val meanY = padY + drawHeight * (1f - ((mean - minVal) / range).toFloat())
        val bandHalf = drawHeight * 0.16f

        drawRect(
            color = MonolithColors.BaselineBand,
            topLeft = Offset(0f, (meanY - bandHalf).coerceAtLeast(0f)),
            size = Size(size.width, (bandHalf * 2f).coerceAtMost(size.height)),
        )
        drawLine(
            color = MonolithColors.BaselineMeanLine,
            start = Offset(0f, meanY),
            end = Offset(size.width, meanY),
            strokeWidth = 0.75.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
        )

        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        var lastPoint = Offset.Zero
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = padY + drawHeight * (1f - ((v - minVal) / range).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            lastPoint = Offset(x, y)
        }

        drawPath(
            path = path,
            brush = Brush.horizontalGradient(listOf(startColor, lineColor)),
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter),
        )
        drawCircle(
            color = lineColor,
            radius = 2.5.dp.toPx(),
            center = lastPoint,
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
            .clip(MonolithShapes.Bar)
            .background(MonolithColors.ObsidianVoid),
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
    lineColor: Color = MonolithColors.ArterialCrimson,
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
            .background(MonolithColors.ObsidianVoid, MonolithShapes.Bar)
            .border(1.dp, MonolithColors.TarnishedHairline, MonolithShapes.Bar)
            .pointerInput(values.size) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSelectIndex((frac * (values.size - 1)).roundToInt())
                }
            }
            .pointerInput(values.size) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSelectIndex((frac * (values.size - 1)).roundToInt())
                }
            },
    ) {
        val padY = 8.dp.toPx()
        val drawHeight = (size.height - padY * 2f).coerceAtLeast(1f)

        // Oscilloscope gridlines (TarnishedHairline)
        val horizontalDivs = 4
        for (i in 1 until horizontalDivs) {
            val gy = size.height * (i.toFloat() / horizontalDivs)
            drawLine(
                color = MonolithColors.OscilloscopeGrid,
                start = Offset(0f, gy),
                end = Offset(size.width, gy),
                strokeWidth = 0.75.dp.toPx(),
            )
        }
        val verticalDivs = 6
        for (i in 1 until verticalDivs) {
            val gx = size.width * (i.toFloat() / verticalDivs)
            drawLine(
                color = MonolithColors.OscilloscopeGrid,
                start = Offset(gx, 0f),
                end = Offset(gx, size.height),
                strokeWidth = 0.75.dp.toPx(),
            )
        }

        // ECG / HR waveform trace
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = padY + drawHeight * (1f - ((v - minVal) / range).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter),
        )

        // AshSilver precision crosshair
        val clampedIdx = selectedIndex.coerceIn(0, values.lastIndex)
        val cx = clampedIdx * stepX
        val cy = padY + drawHeight * (1f - ((values[clampedIdx] - minVal) / range).toFloat())
        val crosshairDash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()), 0f)

        drawLine(
            color = MonolithColors.AshSilver,
            start = Offset(cx, 0f),
            end = Offset(cx, size.height),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = MonolithColors.AshSilver.copy(alpha = 0.45f),
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = 0.75.dp.toPx(),
            pathEffect = crosshairDash,
        )
        drawCircle(
            color = MonolithColors.ObsidianVoid,
            radius = 5.dp.toPx(),
            center = Offset(cx, cy),
        )
        drawCircle(
            color = lineColor,
            radius = 3.5.dp.toPx(),
            center = Offset(cx, cy),
        )
        drawCircle(
            color = MonolithColors.BoneReadout,
            radius = 5.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
        )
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
        containerColor = MonolithColors.OxidizedPlate,
        shape = MonolithShapes.Sheet,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(2.dp)
                    .background(MonolithColors.TarnishedHairline),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "FORMULA TRACE // ${trace.metric.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = MonolithColors.ArterialCrimson,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MonolithColors.ObsidianVoid,
                shape = MonolithShapes.Chip,
                border = BorderStroke(1.dp, MonolithColors.TarnishedHairline),
            ) {
                Text(
                    text = trace.formula,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonolithColors.BoneReadout,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                trace.inputs.entries.forEachIndexed { idx, (k, v) ->
                    if (idx > 0) {
                        HorizontalDivider(color = MonolithColors.TarnishedHairline.copy(alpha = 0.55f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = k.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MonolithColors.AshSilver,
                        )
                        Text(
                            text = "%.2f".format(v),
                            style = MaterialTheme.typography.titleSmall,
                            color = MonolithColors.BoneReadout,
                        )
                    }
                }
            }
            if (trace.note.isNotBlank()) {
                HorizontalDivider(color = MonolithColors.TarnishedHairline)
                Text(
                    text = trace.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MonolithColors.MutedPewter,
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun MonolithMetricStat(
    label: String,
    value: String,
    valueColor: Color = MonolithColors.BoneReadout,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MonolithColors.MutedPewter,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
        )
    }
}

@Composable
fun MonolithWindowChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) MonolithColors.BoneReadout else MonolithColors.MutedPewter,
        modifier = modifier
            .background(
                color = if (selected) MonolithColors.CharcoalElevated else MonolithColors.OxidizedPlate,
                shape = MonolithShapes.Chip,
            )
            .border(
                width = 1.dp,
                color = if (selected) MonolithColors.ArterialCrimson else MonolithColors.TarnishedHairline,
                shape = MonolithShapes.Chip,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun MonolithActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = MonolithShapes.Chip,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isAccent) MonolithColors.ArterialCrimson else MonolithColors.TarnishedHairline,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MonolithColors.CharcoalElevated,
            contentColor = MonolithColors.BoneReadout,
        ),
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MonolithColors.BoneReadout,
        )
    }
}
