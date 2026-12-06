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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.sp
import com.edge.analytics.FormulaTrace
import com.edge.app.ui.theme.MonolithColors
import com.edge.app.ui.theme.MonolithShapes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class PhaseSpacePoint(
    val acwr: Double,
    val hrvZ: Double,
)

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
            // Angular phase-space reticle + vector crosshair
            val inset = sw
            drawRect(
                color = color,
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                style = stroke,
            )
            drawLine(color = color, start = Offset(cx, inset), end = Offset(cx, h - inset), strokeWidth = sw * 0.7f)
            drawLine(color = color, start = Offset(inset, cy), end = Offset(w - inset, cy), strokeWidth = sw * 0.7f)
            drawRect(
                color = color,
                topLeft = Offset(w * 0.62f, h * 0.24f),
                size = Size(sw * 2.2f, sw * 2.2f),
            )
        }

        MonolithNavTab.SLEEP -> {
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
            drawLine(color = color, start = Offset(w * 0.22f, cy), end = Offset(w * 0.78f, cy), strokeWidth = sw)
            drawRect(color = color, topLeft = Offset(w * 0.14f, h * 0.24f), size = Size(w * 0.12f, h * 0.52f), style = stroke)
            drawRect(color = color, topLeft = Offset(w * 0.74f, h * 0.24f), size = Size(w * 0.12f, h * 0.52f), style = stroke)
            drawLine(color = color, start = Offset(w * 0.06f, h * 0.36f), end = Offset(w * 0.06f, h * 0.64f), strokeWidth = sw)
            drawLine(color = color, start = Offset(w * 0.94f, h * 0.36f), end = Offset(w * 0.94f, h * 0.64f), strokeWidth = sw)
        }

        MonolithNavTab.SETTINGS -> {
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
                            text = badge,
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
fun AutonomicPhaseSpaceMatrix(
    recoveryPct: Int,
    hrvZScore: Double,
    acwr: Double,
    illnessFlag: String,
    phase: TrainingPhase,
    trajectory7d: List<PhaseSpacePoint>,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clampedRecovery = recoveryPct.coerceIn(0, 100)
    val isBurnout = acwr > phase.mrvCeilingAcwr || hrvZScore < -1.2 || illnessFlag == "ALERT"
    val stateLabel = when {
        isBurnout -> "BURNOUT"
        acwr >= 0.90 && hrvZScore >= 0.0 -> "PRIMED"
        acwr < 0.90 && hrvZScore >= 0.0 -> "SUPERCOMP"
        else -> "DETRAIN"
    }
    val stateColor = when (stateLabel) {
        "BURNOUT" -> MonolithColors.ArterialCrimson
        "PRIMED" -> MonolithColors.BoneReadout
        "SUPERCOMP" -> MonolithColors.AshSilver
        else -> MonolithColors.MutedPewter
    }

    TelemetryPanel(
        modifier = modifier.fillMaxWidth(),
        title = "AUTONOMIC PHASE-SPACE",
        badge = stateLabel,
        badgeColor = stateColor,
        badgeBorderColor = if (isBurnout) MonolithColors.ArterialCrimson else null,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(0.42f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "READINESS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.MutedPewter,
                )
                Text(
                    text = "$clampedRecovery%",
                    style = MaterialTheme.typography.displayLarge,
                    color = MonolithColors.BoneReadout,
                )
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("HRV", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedPewter)
                    Text(
                        text = "%+.2fσ".format(hrvZScore),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hrvZScore < -1.2) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ACWR", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedPewter)
                    Text(
                        text = "%.2f".format(acwr),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (acwr > phase.mrvCeilingAcwr) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("MRV", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedPewter)
                    Text(
                        text = "%.2f".format(phase.mrvCeilingAcwr),
                        style = MaterialTheme.typography.labelSmall,
                        color = MonolithColors.AshSilver,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .height(164.dp)
                    .background(MonolithColors.ObsidianVoid, MonolithShapes.Bar)
                    .border(1.dp, MonolithColors.TarnishedHairline, MonolithShapes.Bar),
            ) {
                val points = if (trajectory7d.isNotEmpty()) trajectory7d else listOf(PhaseSpacePoint(acwr, hrvZScore))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val pad = 10.dp.toPx()
                    val plotW = (w - pad * 2f).coerceAtLeast(1f)
                    val plotH = (h - pad * 2f).coerceAtLeast(1f)

                    val minAcwr = 0.50
                    val maxAcwr = 1.80
                    val minZ = -2.0
                    val maxZ = 2.0

                    fun mapX(a: Double): Float {
                        val f = ((a - minAcwr) / (maxAcwr - minAcwr)).coerceIn(0.0, 1.0).toFloat()
                        return pad + f * plotW
                    }

                    fun mapY(z: Double): Float {
                        val f = ((z - minZ) / (maxZ - minZ)).coerceIn(0.0, 1.0).toFloat()
                        return pad + (1f - f) * plotH
                    }

                    // 4x4 oscilloscope grid
                    for (i in 1 until 4) {
                        val gx = w * (i / 4f)
                        val gy = h * (i / 4f)
                        drawLine(MonolithColors.OscilloscopeGrid, Offset(gx, 0f), Offset(gx, h), 0.75.dp.toPx())
                        drawLine(MonolithColors.OscilloscopeGrid, Offset(0f, gy), Offset(w, gy), 0.75.dp.toPx())
                    }

                    // Primary axes at ACWR = 1.00 and HRV_z = 0.0
                    val zeroX = mapX(1.0)
                    val zeroY = mapY(0.0)
                    drawLine(MonolithColors.MutedPewter.copy(alpha = 0.7f), Offset(zeroX, 0f), Offset(zeroX, h), 1.dp.toPx())
                    drawLine(MonolithColors.MutedPewter.copy(alpha = 0.7f), Offset(0f, zeroY), Offset(w, zeroY), 1.dp.toPx())

                    // Vertical dashed MRV ceiling marker
                    val mrvX = mapX(phase.mrvCeilingAcwr)
                    drawLine(
                        color = if (acwr > phase.mrvCeilingAcwr) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout.copy(alpha = 0.85f),
                        start = Offset(mrvX, 0f),
                        end = Offset(mrvX, h),
                        strokeWidth = 1.25.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f),
                    )

                    // 7-day fading vector trajectory
                    val mapped = points.map { Offset(mapX(it.acwr), mapY(it.hrvZ)) }
                    for (i in 0 until mapped.lastIndex) {
                        val progress = (i + 1).toFloat() / mapped.lastIndex.coerceAtLeast(1).toFloat()
                        val segColor = if (i == mapped.lastIndex - 1) {
                            MonolithColors.ArterialCrimson
                        } else {
                            MonolithColors.AshSilver.copy(alpha = 0.25f + 0.65f * progress)
                        }
                        drawLine(
                            color = segColor,
                            start = mapped[i],
                            end = mapped[i + 1],
                            strokeWidth = if (i == mapped.lastIndex - 1) 2.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Square,
                        )
                    }

                    // Live beacon crosshair at terminal point
                    val tip = mapped.last()
                    drawLine(
                        color = MonolithColors.ArterialCrimson.copy(alpha = 0.45f),
                        start = Offset(tip.x - 8.dp.toPx(), tip.y),
                        end = Offset(tip.x + 8.dp.toPx(), tip.y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = MonolithColors.ArterialCrimson.copy(alpha = 0.45f),
                        start = Offset(tip.x, tip.y - 8.dp.toPx()),
                        end = Offset(tip.x, tip.y + 8.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawCircle(color = MonolithColors.ArterialCrimson, radius = 4.dp.toPx(), center = tip)
                    drawCircle(
                        color = MonolithColors.BoneReadout,
                        radius = 4.dp.toPx(),
                        center = tip,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                // Subtle quadrant labels
                Text(
                    text = "SUPERCOMP",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                    color = MonolithColors.MutedPewter,
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
                )
                Text(
                    text = "OVERLOAD",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                    color = MonolithColors.MutedPewter,
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                )
                Text(
                    text = "DETRAIN",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                    color = MonolithColors.MutedPewter,
                    modifier = Modifier.align(Alignment.BottomStart).padding(5.dp),
                )
                Text(
                    text = "BURNOUT",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                    color = MonolithColors.OxbloodCore,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
                )
            }
        }
    }
}

@Composable
fun DualRailTensionBars(
    recoveryPct: Int,
    strain: Double,
    acwr: Double,
    phase: TrainingPhase,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val clampedRecovery = recoveryPct.coerceIn(0, 100)
    val strainFrac = (strain / 21.0).coerceIn(0.0, 1.0).toFloat()
    val mrvFrac = (phase.mrvCeilingAcwr / 1.80).coerceIn(0.0, 1.0).toFloat()
    val isOverreaching = acwr > phase.mrvCeilingAcwr

    TelemetryPanel(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "READINESS $clampedRecovery%",
                style = MaterialTheme.typography.titleSmall,
                color = MonolithColors.BoneReadout,
            )
            Text(
                text = "SYMPATHETIC LOAD ${"%.1f".format(strain)}",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.ArterialCrimson,
            )
        }
        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            val segments = 24
            val gap = 2.5.dp.toPx()
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            val railH = 18.dp.toPx()
            val dividerY = railH + 6.dp.toPx()
            val bottomRailY = dividerY + 6.dp.toPx()

            val activeRecoveryCount = ((clampedRecovery / 100f) * segments).roundToInt().coerceIn(0, segments)
            val activeStrainCount = (strainFrac * segments).roundToInt().coerceIn(0, segments)

            // Top rail: Readiness left-to-right (AshSilver -> BoneReadout)
            for (i in 0 until segments) {
                val x = i * (segW + gap)
                val color = if (i < activeRecoveryCount) {
                    val p = if (activeRecoveryCount <= 1) 1f else i.toFloat() / (activeRecoveryCount - 1)
                    lerp(MonolithColors.AshSilver, MonolithColors.BoneReadout, p)
                } else {
                    MonolithColors.CharcoalElevated
                }
                drawRect(color = color, topLeft = Offset(x, 0f), size = Size(segW, railH))
            }

            // Center tarnished-silver hairline
            drawLine(
                color = MonolithColors.TarnishedHairline,
                start = Offset(0f, dividerY),
                end = Offset(size.width, dividerY),
                strokeWidth = 1.dp.toPx(),
            )

            // Bottom rail: Sympathetic Load right-to-left (OxbloodCore -> ArterialCrimson)
            val startActiveIdx = segments - activeStrainCount
            for (i in 0 until segments) {
                val x = i * (segW + gap)
                val color = if (i >= startActiveIdx && activeStrainCount > 0) {
                    val localIdx = i - startActiveIdx
                    val p = if (activeStrainCount <= 1) 1f else localIdx.toFloat() / (activeStrainCount - 1)
                    lerp(MonolithColors.OxbloodCore, MonolithColors.ArterialCrimson, p)
                } else {
                    MonolithColors.CharcoalElevated
                }
                drawRect(color = color, topLeft = Offset(x, bottomRailY), size = Size(segW, railH))
            }

            // Vertical MRV threshold hairline cutting across both rails
            val mrvX = size.width * mrvFrac
            drawLine(
                color = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                start = Offset(mrvX, 0f),
                end = Offset(mrvX, size.height),
                strokeWidth = 2.dp.toPx(),
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "RECOVERY VS. SYMPATHETIC DRIVE",
                style = MaterialTheme.typography.labelSmall,
                color = MonolithColors.MutedPewter,
            )
            Text(
                text = "ACWR ${"%.2f".format(acwr)} • MRV ${"%.2f".format(phase.mrvCeilingAcwr)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.AshSilver,
            )
        }
    }
}

@Composable
fun MonolithManometerPanel(
    strain: Double,
    acwr: Double,
    illnessFlag: String,
    phase: TrainingPhase,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val maxScale = 1.80
    val mrvPct = ((acwr / phase.mrvCeilingAcwr) * 100.0).coerceIn(0.0, 199.0).roundToInt()
    val isOverreaching = acwr > phase.mrvCeilingAcwr
    val fillFrac = (acwr / maxScale).coerceIn(0.0, 1.0).toFloat()
    val mrvLineFrac = (phase.mrvCeilingAcwr / maxScale).coerceIn(0.0, 1.0).toFloat()

    TelemetryPanel(
        modifier = modifier.fillMaxWidth(),
        title = "LOAD MANOMETER // ${phase.label}",
        badge = if (isOverreaching) "OVER MRV" else "MRV $mrvPct%",
        badgeColor = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.AshSilver,
        badgeBorderColor = if (isOverreaching) MonolithColors.ArterialCrimson else null,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "MRV PRESSURE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.MutedPewter,
                )
                Text(
                    text = "$mrvPct%",
                    style = MaterialTheme.typography.displayLarge,
                    color = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "STR ${"%.1f".format(strain)} / 21",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.BoneReadout,
                )
                Text(
                    text = "ACWR ${"%.2f".format(acwr)}  •  CEIL ${"%.2f".format(phase.mrvCeilingAcwr)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonolithColors.AshSilver,
                )
                Text(
                    text = "CNS $illnessFlag",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (illnessFlag != "NORMAL") MonolithColors.ArterialCrimson else MonolithColors.MutedPewter,
                )
            }

            Spacer(Modifier.width(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .width(64.dp)
                        .height(144.dp),
                ) {
                    val bars = 20
                    val gap = 2.dp.toPx()
                    val barH = ((size.height - gap * (bars - 1)) / bars).coerceAtLeast(1f)
                    val rulerW = 10.dp.toPx()
                    val colX = rulerW + 4.dp.toPx()
                    val colW = (size.width - colX).coerceAtLeast(1f)

                    // Left vertical precision scale ruler
                    drawLine(
                        color = MonolithColors.TarnishedHairline,
                        start = Offset(rulerW, 0f),
                        end = Offset(rulerW, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                    for (t in 0..bars) {
                        val ty = size.height - (t.toFloat() / bars) * size.height
                        val isMajor = t % 5 == 0
                        drawLine(
                            color = if (isMajor) MonolithColors.AshSilver else MonolithColors.TarnishedHairline,
                            start = Offset(if (isMajor) 2.dp.toPx() else 5.dp.toPx(), ty),
                            end = Offset(rulerW, ty),
                            strokeWidth = if (isMajor) 1.dp.toPx() else 0.75.dp.toPx(),
                        )
                    }

                    // 20 vertical segmented bars (bottom-to-top)
                    val activeBars = (fillFrac * bars).roundToInt().coerceIn(0, bars)
                    for (i in 0 until bars) {
                        val y = size.height - (i + 1) * barH - i * gap
                        val color = if (i < activeBars) {
                            val p = if (activeBars <= 1) 1f else i.toFloat() / (activeBars - 1)
                            lerp(MonolithColors.OxbloodCore, MonolithColors.ArterialCrimson, p)
                        } else {
                            MonolithColors.CharcoalElevated
                        }
                        drawRect(color = color, topLeft = Offset(colX, y), size = Size(colW, barH))
                    }

                    // Horizontal MRV cutoff notch
                    val mrvY = size.height * (1f - mrvLineFrac)
                    val notchColor = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout
                    drawLine(
                        color = notchColor,
                        start = Offset(colX - 2.dp.toPx(), mrvY),
                        end = Offset(size.width, mrvY),
                        strokeWidth = 1.75.dp.toPx(),
                    )
                }

                Column(
                    modifier = Modifier.height(144.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("1.8", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedPewter)
                    Text(
                        text = "MRV",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverreaching) MonolithColors.ArterialCrimson else MonolithColors.BoneReadout,
                    )
                    Text("0.0", style = MaterialTheme.typography.labelSmall, color = MonolithColors.MutedPewter)
                }
            }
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
