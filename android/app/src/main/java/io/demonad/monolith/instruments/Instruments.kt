package io.demonad.monolith.instruments

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.noop.R
import com.noop.ui.EffortScale
import com.noop.ui.Metrics
import com.noop.ui.NoopType
import com.noop.ui.Palette
import com.noop.ui.UnitFormatter
import kotlin.math.roundToInt

// MONOLITH instruments, ported from the pre-rebase MONOLITH TelemetryComponents (tag
// legacy-edge-final) onto upstream's tokens: every colour is a Palette read, every type style a
// NoopType, so they follow Obsidian, the other presets and light mode alike.
//
// Colour roles: the live trace and systemic load use the chrome accent (crimson on Obsidian);
// anything past the MRV ceiling or in BURNOUT uses statusCritical; readiness is monochrome text.

private const val ACWR_MIN = 0.50
private const val ACWR_MAX = 1.80
private const val Z_MIN = -2.0
private const val Z_MAX = 2.0

@Composable
private fun phaseLabel(phase: TrainingPhase): String = stringResource(
    when (phase) {
        TrainingPhase.HYPERTROPHY -> R.string.monolith_phase_hypertrophy
        TrainingPhase.CUT -> R.string.monolith_phase_cut
        TrainingPhase.STAGE -> R.string.monolith_phase_stage
    },
)

@Composable
private fun stateLabel(state: PhaseState): String = stringResource(
    when (state) {
        PhaseState.BURNOUT -> R.string.monolith_state_burnout
        PhaseState.PRIMED -> R.string.monolith_state_primed
        PhaseState.SUPERCOMP -> R.string.monolith_state_supercomp
        PhaseState.DETRAIN -> R.string.monolith_state_detrain
        PhaseState.CALIBRATING -> R.string.monolith_state_calibrating
    },
)

private fun stateColor(state: PhaseState): Color = when (state) {
    PhaseState.BURNOUT -> Palette.statusCritical
    PhaseState.PRIMED -> Palette.textPrimary
    PhaseState.SUPERCOMP -> Palette.textSecondary
    PhaseState.DETRAIN, PhaseState.CALIBRATING -> Palette.textTertiary
}

@Composable
private fun ratio(v: Double?): String =
    if (v == null) stringResource(R.string.monolith_no_value) else stringResource(R.string.monolith_ratio, v)

/** The instrument frame: a 1dp hairline panel on the raised surface with an overline title row. */
@Composable
fun InstrumentPanel(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeColor: Color = Palette.textSecondary,
    badgeOutlined: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Metrics.cornerBadge)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Palette.surfaceRaised, shape)
            .border(Metrics.divider, Palette.hairline, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(Metrics.space12),
        verticalArrangement = Arrangement.spacedBy(Metrics.space8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title.uppercase(), style = NoopType.overline, color = Palette.textSecondary)
            if (badge != null) {
                val chip = RoundedCornerShape(Metrics.cornerXs)
                Text(
                    badge.uppercase(),
                    style = NoopType.overline,
                    color = badgeColor,
                    modifier = if (badgeOutlined) {
                        Modifier
                            .background(Palette.surfaceInset, chip)
                            .border(Metrics.divider, badgeColor, chip)
                            .padding(horizontal = Metrics.space6, vertical = Metrics.space2)
                    } else Modifier,
                )
            }
        }
        content()
    }
}

@Composable
private fun ReadoutRow(label: String, value: String, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label.uppercase(), style = NoopType.overline, color = Palette.textTertiary)
        Text(value, style = NoopType.captionNumber, color = valueColor)
    }
}

/** Three-way training-phase selector. */
@Composable
fun PhaseSwitcher(selected: TrainingPhase, onSelect: (TrainingPhase) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Metrics.cornerXs)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Metrics.space6)) {
        TrainingPhase.entries.forEach { p ->
            val on = p == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(if (on) Palette.accentMuted else Palette.surfaceInset, shape)
                    .border(Metrics.divider, if (on) Palette.accent else Palette.hairline, shape)
                    .clickable { onSelect(p) }
                    .padding(vertical = Metrics.space6),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    phaseLabel(p).uppercase(),
                    style = NoopType.overline,
                    color = if (on) Palette.textPrimary else Palette.textTertiary,
                )
            }
        }
    }
}

/**
 * The 2D phase-space matrix: ACWR on x, HRV z on y, a 7-day fading trajectory ending in a live beacon,
 * and the phase's MRV ceiling as a dashed vertical.
 */
@Composable
fun AutonomicPhaseSpaceMatrix(
    reading: InstrumentReading,
    phase: TrainingPhase,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val state = reading.state(phase)
    val overMrv = reading.overMrv(phase)
    val hrvLow = reading.hrvZ != null && reading.hrvZ < -1.0
    val hrvText = reading.hrvZ?.let { stringResource(R.string.monolith_hrv_sigma, it) }
        ?: stringResource(R.string.monolith_no_value)
    val acwrText = ratio(reading.acwr)
    val stateText = stateLabel(state)
    val cd = stringResource(R.string.monolith_phase_space_cd, acwrText, hrvText, stateText)

    InstrumentPanel(
        title = stringResource(R.string.monolith_phase_space_title),
        modifier = modifier,
        badge = stateText,
        badgeColor = stateColor(state),
        badgeOutlined = state == PhaseState.BURNOUT,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Metrics.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(Metrics.space4)) {
                Text(
                    stringResource(R.string.monolith_readiness).uppercase(),
                    style = NoopType.overline, color = Palette.textTertiary,
                )
                Text(
                    reading.readiness?.let { stringResource(R.string.monolith_percent, it.roundToInt()) }
                        ?: stringResource(R.string.monolith_no_value),
                    style = NoopType.display(44f),
                    color = Palette.textPrimary,
                )
                ReadoutRow(stringResource(R.string.monolith_hrv), hrvText,
                    if (hrvLow) Palette.statusCritical else Palette.textPrimary)
                ReadoutRow(stringResource(R.string.monolith_acwr), acwrText,
                    if (overMrv) Palette.statusCritical else Palette.textPrimary)
                ReadoutRow(stringResource(R.string.monolith_mrv),
                    stringResource(R.string.monolith_ratio, phase.mrvCeilingAcwr), Palette.textSecondary)
            }
            PhaseSpacePlot(
                reading = reading,
                phase = phase,
                modifier = Modifier
                    .weight(0.58f)
                    .height(164.dp)
                    .semantics { contentDescription = cd },
            )
        }
        if (state == PhaseState.CALIBRATING) {
            Text(stringResource(R.string.monolith_calibrating_body), style = NoopType.footnote, color = Palette.textTertiary)
        }
    }
}

@Composable
private fun PhaseSpacePlot(reading: InstrumentReading, phase: TrainingPhase, modifier: Modifier) {
    val shape = RoundedCornerShape(Metrics.cornerXs)
    val grid = Palette.hairline
    val axis = Palette.textTertiary
    val trace = Palette.accent
    val critical = Palette.statusCritical
    val bone = Palette.textPrimary
    val ash = Palette.textSecondary
    val overMrv = reading.overMrv(phase)
    Box(
        modifier = modifier
            .background(Palette.surfaceBase, shape)
            .border(Metrics.divider, Palette.hairline, shape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 10.dp.toPx()
            val plotW = (w - pad * 2f).coerceAtLeast(1f)
            val plotH = (h - pad * 2f).coerceAtLeast(1f)
            fun mapX(a: Double) = pad + ((a - ACWR_MIN) / (ACWR_MAX - ACWR_MIN)).coerceIn(0.0, 1.0).toFloat() * plotW
            fun mapY(z: Double) = pad + (1f - ((z - Z_MIN) / (Z_MAX - Z_MIN)).coerceIn(0.0, 1.0).toFloat()) * plotH

            for (i in 1 until 4) {
                val gx = w * (i / 4f)
                val gy = h * (i / 4f)
                drawLine(grid, Offset(gx, 0f), Offset(gx, h), 0.75.dp.toPx())
                drawLine(grid, Offset(0f, gy), Offset(w, gy), 0.75.dp.toPx())
            }
            val zeroX = mapX(1.0)
            val zeroY = mapY(0.0)
            drawLine(axis, Offset(zeroX, 0f), Offset(zeroX, h), 1.dp.toPx())
            drawLine(axis, Offset(0f, zeroY), Offset(w, zeroY), 1.dp.toPx())

            val mrvX = mapX(phase.mrvCeilingAcwr)
            drawLine(
                color = if (overMrv) critical else bone.copy(alpha = 0.85f),
                start = Offset(mrvX, 0f), end = Offset(mrvX, h),
                strokeWidth = 1.25.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f),
            )

            val mapped = reading.trajectory.map { Offset(mapX(it.acwr), mapY(it.hrvZ)) }
            if (mapped.isEmpty()) return@Canvas
            for (i in 0 until mapped.lastIndex) {
                val last = i == mapped.lastIndex - 1
                val progress = (i + 1).toFloat() / mapped.lastIndex.coerceAtLeast(1)
                drawLine(
                    color = if (last) trace else ash.copy(alpha = 0.25f + 0.65f * progress),
                    start = mapped[i], end = mapped[i + 1],
                    strokeWidth = if (last) 2.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Square,
                )
            }
            val tip = mapped.last()
            val arm = 8.dp.toPx()
            drawLine(trace.copy(alpha = 0.45f), Offset(tip.x - arm, tip.y), Offset(tip.x + arm, tip.y), 1.dp.toPx())
            drawLine(trace.copy(alpha = 0.45f), Offset(tip.x, tip.y - arm), Offset(tip.x, tip.y + arm), 1.dp.toPx())
            drawCircle(trace, radius = 4.dp.toPx(), center = tip)
            drawCircle(bone, radius = 4.dp.toPx(), center = tip, style = Stroke(width = 1.dp.toPx()))
        }
        val q = NoopType.overline
        val m = Modifier.padding(Metrics.space4)
        Text(stringResource(R.string.monolith_state_supercomp).uppercase(), style = q, color = Palette.textTertiary, modifier = m.align(Alignment.TopStart))
        Text(stringResource(R.string.monolith_quadrant_overload).uppercase(), style = q, color = Palette.textTertiary, modifier = m.align(Alignment.TopEnd))
        Text(stringResource(R.string.monolith_state_detrain).uppercase(), style = q, color = Palette.textTertiary, modifier = m.align(Alignment.BottomStart))
        Text(stringResource(R.string.monolith_state_burnout).uppercase(), style = q, color = Palette.statusCritical.copy(alpha = 0.7f), modifier = m.align(Alignment.BottomEnd))
    }
}

/**
 * Dual-rail tension bars: readiness filling left to right on top, systemic load filling right to left
 * underneath, and the phase's MRV ceiling as a vertical hairline across both. [strain] is NOOP's native
 * 0..100 Effort, so pass the live in-progress value on Today/Live and the stored value otherwise. The
 * rail always fills on 0..100; the printed value follows the user's [effortScale] (Settings > Units), like
 * every other Effort read-out.
 */
@Composable
fun DualRailTensionBars(
    readiness: Double?,
    strain: Double?,
    acwr: Double?,
    phase: TrainingPhase,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    effortScale: EffortScale = EffortScale.HUNDRED,
) {
    val readinessFrac = ((readiness ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
    val strainFrac = ((strain ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
    val mrvFrac = (phase.mrvCeilingAcwr / ACWR_MAX).coerceIn(0.0, 1.0).toFloat()
    val over = acwr != null && acwr > phase.mrvCeilingAcwr
    val bone = Palette.textPrimary
    val ash = Palette.textSecondary
    val idle = Palette.surfaceInset
    val trace = Palette.accent
    val critical = Palette.statusCritical
    val divider = Palette.hairline

    InstrumentPanel(title = stringResource(R.string.monolith_tension_title), modifier = modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "${stringResource(R.string.monolith_readiness).uppercase()} " +
                    (readiness?.let { stringResource(R.string.monolith_percent, it.roundToInt()) }
                        ?: stringResource(R.string.monolith_no_value)),
                style = NoopType.captionNumber, color = bone,
            )
            Text(
                "${stringResource(R.string.monolith_systemic_load).uppercase()} " +
                    (effortReadout(strain, effortScale) ?: stringResource(R.string.monolith_no_value)),
                style = NoopType.captionNumber, color = trace,
            )
        }
        Canvas(Modifier.fillMaxWidth().height(50.dp)) {
            val segments = 24
            val gap = 2.5.dp.toPx()
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
            val railH = 18.dp.toPx()
            val dividerY = railH + 6.dp.toPx()
            val bottomY = dividerY + 6.dp.toPx()
            val onTop = (readinessFrac * segments).roundToInt().coerceIn(0, segments)
            val onBottom = (strainFrac * segments).roundToInt().coerceIn(0, segments)
            for (i in 0 until segments) {
                val x = i * (segW + gap)
                val c = if (i < onTop) lerp(ash, bone, if (onTop <= 1) 1f else i.toFloat() / (onTop - 1)) else idle
                drawRect(c, Offset(x, 0f), Size(segW, railH))
            }
            drawLine(divider, Offset(0f, dividerY), Offset(size.width, dividerY), 1.dp.toPx())
            val first = segments - onBottom
            for (i in 0 until segments) {
                val x = i * (segW + gap)
                val c = if (onBottom > 0 && i >= first) {
                    lerp(trace.copy(alpha = 0.45f), trace, if (onBottom <= 1) 1f else (i - first).toFloat() / (onBottom - 1))
                } else idle
                drawRect(c, Offset(x, bottomY), Size(segW, railH))
            }
            val mx = size.width * mrvFrac
            drawLine(if (over) critical else bone, Offset(mx, 0f), Offset(mx, size.height), 2.dp.toPx())
        }
        Text(
            stringResource(R.string.monolith_tension_footer, ratio(acwr), phase.mrvCeilingAcwr),
            style = NoopType.captionNumber,
            color = if (over) critical else Palette.textTertiary,
        )
    }
}

/** The load manometer: ACWR as a 20-bar vertical column against the phase's MRV notch. */
@Composable
fun LoadManometer(
    strain: Double?,
    acwr: Double?,
    phase: TrainingPhase,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    effortScale: EffortScale = EffortScale.HUNDRED,
) {
    val over = acwr != null && acwr > phase.mrvCeilingAcwr
    val mrvPct = acwr?.let { ((it / phase.mrvCeilingAcwr) * 100.0).coerceIn(0.0, 199.0).roundToInt() }
    val fillFrac = ((acwr ?: 0.0) / ACWR_MAX).coerceIn(0.0, 1.0).toFloat()
    val notchFrac = (phase.mrvCeilingAcwr / ACWR_MAX).coerceIn(0.0, 1.0).toFloat()
    val idle = Palette.surfaceInset
    val trace = Palette.accent
    val critical = Palette.statusCritical
    val bone = Palette.textPrimary
    val ash = Palette.textSecondary
    val hair = Palette.hairline

    InstrumentPanel(
        title = stringResource(R.string.monolith_manometer_title, phaseLabel(phase)),
        modifier = modifier,
        badge = when {
            over -> stringResource(R.string.monolith_over_mrv)
            mrvPct != null -> stringResource(R.string.monolith_mrv_pct, mrvPct)
            else -> null
        },
        badgeColor = if (over) critical else ash,
        badgeOutlined = over,
        onClick = onClick,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Metrics.space4)) {
                Text(stringResource(R.string.monolith_mrv_pressure).uppercase(), style = NoopType.overline, color = Palette.textTertiary)
                Text(
                    mrvPct?.let { stringResource(R.string.monolith_percent, it) } ?: stringResource(R.string.monolith_no_value),
                    style = NoopType.display(44f),
                    color = if (over) critical else bone,
                )
                Text(
                    stringResource(R.string.monolith_load_line,
                        effortReadout(strain, effortScale) ?: stringResource(R.string.monolith_no_value),
                        UnitFormatter.effortScaleMax(effortScale)),
                    style = NoopType.captionNumber, color = bone,
                )
                Text(
                    stringResource(R.string.monolith_ceiling_line, ratio(acwr), phase.mrvCeilingAcwr),
                    style = NoopType.captionNumber, color = ash,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Metrics.space6)) {
                Canvas(Modifier.width(64.dp).height(144.dp)) {
                    val bars = 20
                    val gap = 2.dp.toPx()
                    val barH = ((size.height - gap * (bars - 1)) / bars).coerceAtLeast(1f)
                    val rulerW = 10.dp.toPx()
                    val colX = rulerW + 4.dp.toPx()
                    val colW = (size.width - colX).coerceAtLeast(1f)
                    drawLine(hair, Offset(rulerW, 0f), Offset(rulerW, size.height), 1.dp.toPx())
                    for (t in 0..bars) {
                        val ty = size.height - (t.toFloat() / bars) * size.height
                        val major = t % 5 == 0
                        drawLine(
                            if (major) ash else hair,
                            Offset(if (major) 2.dp.toPx() else 5.dp.toPx(), ty), Offset(rulerW, ty),
                            if (major) 1.dp.toPx() else 0.75.dp.toPx(),
                        )
                    }
                    val on = (fillFrac * bars).roundToInt().coerceIn(0, bars)
                    for (i in 0 until bars) {
                        val y = size.height - (i + 1) * barH - i * gap
                        val c = if (i < on) lerp(trace.copy(alpha = 0.45f), trace, if (on <= 1) 1f else i.toFloat() / (on - 1)) else idle
                        drawRect(c, Offset(colX, y), Size(colW, barH))
                    }
                    val ny = size.height * (1f - notchFrac)
                    drawLine(if (over) critical else bone, Offset(colX - 2.dp.toPx(), ny), Offset(size.width, ny), 1.75.dp.toPx())
                }
                Column(Modifier.height(144.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.monolith_scale_top), style = NoopType.captionNumber, color = Palette.textTertiary)
                    Text(stringResource(R.string.monolith_mrv), style = NoopType.overline, color = if (over) critical else bone)
                    Text(stringResource(R.string.monolith_scale_bottom), style = NoopType.captionNumber, color = Palette.textTertiary)
                }
            }
        }
    }
}

/**
 * A stored 0..100 Effort as the instruments print it: the shared [UnitFormatter.effortDisplay] on the
 * user's scale (one decimal; WHOOP's 0..21 when chosen). Null for no value. Only the printed number
 * converts; bar fills and ACWR stay on 0..100.
 */
internal fun effortReadout(strain: Double?, scale: EffortScale): String? =
    strain?.takeIf { it.isFinite() }?.let { UnitFormatter.effortDisplay(it, scale) }
