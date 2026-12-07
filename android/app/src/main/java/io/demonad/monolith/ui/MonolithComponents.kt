package io.demonad.monolith.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette

// MONOLITH component kit: 45-degree chamfered gunmetal plates, tabular telemetry readouts and crimson
// thresholds, after the wing-M emblem's bevels. Colours come from ObsidianPalette / MonolithSkin only.

/** A shape with its top-left and bottom-right corners cut at 45 degrees (the emblem's bevel), [cut] deep. */
@Composable
fun rememberChamfer(cut: Dp): Shape {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val px = with(density) { cut.toPx() }
    return androidx.compose.runtime.remember(px) {
        GenericShape { size, _ ->
            moveTo(px, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - px)
            lineTo(size.width - px, size.height)
            lineTo(0f, size.height)
            lineTo(0f, px)
            close()
        }
    }
}

/** The faceted metal card. [crimson] = the alert / live variant with a crimson rim. */
@Composable
fun MPlate(
    modifier: Modifier = Modifier,
    crimson: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: Dp = 13.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = rememberChamfer(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (crimson) MonolithSkin.crimsonPlateBrush else MonolithSkin.plateBrush)
            .border(1.dp, if (crimson) ObsidianPalette.crimson.copy(alpha = 0.45f) else ObsidianPalette.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** A flat inset box used inside plates for a single labelled readout. */
@Composable
fun MInset(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .background(ObsidianPalette.plate)
            .border(1.dp, ObsidianPalette.border)
            .padding(8.dp),
        content = content,
    )
}

/** "// SECTION" kicker row with an optional right-hand status. */
@Composable
fun Kicker(left: String, right: String? = null, rightColor: Color = ObsidianPalette.ash, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(left.uppercase(), style = MonolithText.kicker, color = ObsidianPalette.ash, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (right != null) {
            Spacer(Modifier.width(8.dp))
            Text(right.uppercase(), style = MonolithText.kicker, color = rightColor, maxLines = 1)
        }
    }
}

/** The glowing crimson threshold rule. */
@Composable
fun ThresholdBar(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(2.dp)
            .background(MonolithSkin.thresholdBrush),
    )
}

/** Chamfered metal button. [cta] = crimson call-to-action; [active] = selected segment. */
@Composable
fun MetalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cta: Boolean = false,
    active: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val shape = rememberChamfer(8.dp)
    val rim = when {
        cta -> ObsidianPalette.crimsonLight
        active -> ObsidianPalette.crimson
        else -> ObsidianPalette.borderStrong
    }
    val fg = when {
        !enabled -> ObsidianPalette.slate
        cta || active -> ObsidianPalette.bone
        else -> ObsidianPalette.ash
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (cta) MonolithSkin.ctaBrush else MonolithSkin.buttonBrush)
            .border(1.dp, rim, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text.uppercase(), style = MonolithText.button, color = fg, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Square chamfered icon button for the header. */
@Composable
fun MIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val shape = rememberChamfer(8.dp)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(shape)
            .background(MonolithSkin.buttonBrush)
            .border(1.dp, ObsidianPalette.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = ObsidianPalette.silver, modifier = Modifier.size(16.dp))
    }
}

/** A circular gauge: track + arc from 12 o'clock, value centred. [fraction] null = no data (track only). */
@Composable
fun MRing(fraction: Float?, color: Color, value: String, size: Dp = 68.dp, stroke: Dp = 5.dp) {
    val sweep by animateFloatAsState(targetValue = (fraction ?: 0f).coerceIn(0f, 1f), animationSpec = tween(600), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = stroke.toPx()
            val r = (this.size.minDimension - s) / 2f
            val tl = Offset(center.x - r, center.y - r)
            val arcSize = androidx.compose.ui.geometry.Size(r * 2, r * 2)
            drawArc(ObsidianPalette.track, 0f, 360f, false, tl, arcSize, style = Stroke(s))
            if (fraction != null && sweep > 0f) {
                drawArc(color, -90f, 360f * sweep, false, tl, arcSize, style = Stroke(s, cap = StrokeCap.Butt))
            }
        }
        Text(value, style = MonolithText.readoutSmall.copy(fontSize = 16.sp), color = ObsidianPalette.bone)
    }
}

/** One of the three hero pillars (Readiness / Load / Restoration). */
@Composable
fun PillarPlate(
    name: String,
    value: String,
    sub: String,
    fraction: Float?,
    ringColor: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = rememberChamfer(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (active) MonolithSkin.crimsonPlateBrush else MonolithSkin.plateBrush)
            .border(1.dp, if (active) ObsidianPalette.crimson.copy(alpha = 0.5f) else ObsidianPalette.borderStrong, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { stateDescription = if (active) "selected" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(if (active) ObsidianPalette.crimsonHover else ObsidianPalette.slate))
        Spacer(Modifier.height(9.dp))
        MRing(fraction, ringColor, value)
        Spacer(Modifier.height(6.dp))
        Text(name.uppercase(), style = MonolithText.pillarName, color = ObsidianPalette.silver, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub.uppercase(), style = MonolithText.monoSmall, color = ObsidianPalette.ash, maxLines = 1,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
    }
}

/** A 2-up grid tile: label + icon, big tabular value with unit, coloured delta line. */
@Composable
fun MetricTile(
    label: String,
    icon: ImageVector,
    value: String,
    unit: String,
    delta: String,
    deltaColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MonolithSkin.plateBrush)
            .border(1.dp, ObsidianPalette.border)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label.uppercase(), style = MonolithText.kicker, color = ObsidianPalette.ash, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            Icon(icon, contentDescription = null, tint = ObsidianPalette.ash, modifier = Modifier.size(12.dp))
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 5.dp, bottom = 3.dp)) {
            Text(value, style = MonolithText.readout, color = ObsidianPalette.bone)
            if (unit.isNotEmpty()) {
                Text(unit, style = MonolithText.mono.copy(fontSize = 11.sp), color = ObsidianPalette.ash,
                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
            }
        }
        Text(delta, style = MonolithText.kicker.copy(letterSpacing = 0.sp), color = deltaColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Quick-action button: icon over a display-face label. */
@Composable
fun QuickButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, iconTint: Color = ObsidianPalette.silver) {
    val shape = rememberChamfer(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MonolithSkin.buttonBrush)
            .border(1.dp, ObsidianPalette.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Text(label.uppercase(), style = MonolithText.tab, color = ObsidianPalette.silver, maxLines = 1)
    }
}

/** Equal-width row helper. */
@Composable
fun EvenRow(gap: Dp = 8.dp, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), content = content)
}

/**
 * The crimson pulse trace (the logo's heartbeat line), paced to the live heart rate.
 *
 * This is a stylised pulse indicator, not an ECG: the strap streams heart rate and R-R intervals, not a
 * waveform. Its cadence follows [bpm]; with no signal ([bpm] null) it draws a flat line, so the trace
 * never animates a heartbeat the app does not have.
 */
@Composable
fun PulseTrace(bpm: Int?, modifier: Modifier = Modifier, heightDp: Dp = 54.dp, beatsShown: Float = 2.2f) {
    val period = if (bpm != null && bpm > 0) (60_000f / bpm).toInt().coerceIn(250, 2_000) else 1_000
    val phase by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(period, easing = LinearEasing)), label = "phase",
    )
    Canvas(modifier.fillMaxWidth().height(heightDp)) {
        val w = size.width
        val h = size.height
        val grid = ObsidianPalette.slate.copy(alpha = 0.14f)
        var x = 0f
        val step = w / 10f
        while (x < w) { drawLine(grid, Offset(x, 0f), Offset(x, h), 1f); x += step }
        drawLine(grid, Offset(0f, h * 0.6f), Offset(w, h * 0.6f), 1f)

        val base = h * 0.62f
        val amp = h * 0.48f
        val path = Path()
        var px = 0f
        while (px <= w) {
            val y = if (bpm == null) base else base - pulseShape(((px / w) * beatsShown + (1f - phase)) % 1f) * amp
            if (px == 0f) path.moveTo(px, y) else path.lineTo(px, y)
            px += 2f
        }
        val traceColor = if (bpm == null) ObsidianPalette.slate else ObsidianPalette.crimsonHover
        // Two passes: a wide low-alpha stroke for the glow, then the sharp trace.
        drawPath(path, traceColor.copy(alpha = 0.25f), style = Stroke(6f))
        drawPath(path, traceColor, style = Stroke(2.5f))
    }
}

/** Normalised 0..1 cycle with a sharp spike, mirroring the emblem's trace. Pure, for tests. */
fun pulseShape(t: Float): Float = when {
    t > 0.12f && t < 0.20f -> kotlin.math.sin(((t - 0.12f) / 0.08f) * Math.PI.toFloat()) * 0.18f
    t >= 0.28f && t < 0.31f -> -0.22f * ((t - 0.28f) / 0.03f)
    t >= 0.31f && t < 0.35f -> -0.22f + 1.22f * ((t - 0.31f) / 0.04f)
    t >= 0.35f && t < 0.39f -> 1.0f - 1.48f * ((t - 0.35f) / 0.04f)
    t >= 0.39f && t < 0.43f -> -0.48f + 0.48f * ((t - 0.39f) / 0.04f)
    t > 0.56f && t < 0.70f -> kotlin.math.sin(((t - 0.56f) / 0.14f) * Math.PI.toFloat()) * 0.26f
    else -> 0f
}

/** Labelled horizontal bar: name, track with fill, value. Used for sleep stages, zones and vitals. */
@Composable
fun MBar(label: String, labelColor: Color, fraction: Float, fill: Color, value: String, labelWidth: Dp = 62.dp, valueWidth: Dp = 52.dp) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(300), label = "bar")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label.uppercase(), style = MonolithText.mono.copy(fontSize = 10.5.sp), color = labelColor, modifier = Modifier.width(labelWidth), maxLines = 1)
        MTrack(f, fill, Modifier.weight(1f))
        Text(value, style = MonolithText.mono.copy(fontSize = 10.5.sp), color = ObsidianPalette.silver, textAlign = TextAlign.End,
            modifier = Modifier.width(valueWidth), maxLines = 1)
    }
}

/** A bare progress track. */
@Composable
fun MTrack(fraction: Float, fill: Color, modifier: Modifier = Modifier, height: Dp = 7.dp) {
    Box(
        modifier
            .height(height)
            .background(ObsidianPalette.plateMid)
            .border(1.dp, ObsidianPalette.border),
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).background(fill))
    }
}

/** Square-shouldered toggle (crimson when on). */
@Composable
fun MToggle(checked: Boolean, onToggle: (Boolean) -> Unit, label: String) {
    val knob by animateFloatAsState(if (checked) 1f else 0f, tween(150), label = "knob")
    Box(
        modifier = Modifier
            .size(width = 38.dp, height = 20.dp)
            .background(if (checked) ObsidianPalette.crimson.copy(alpha = 0.35f) else ObsidianPalette.plateTop)
            .border(1.dp, if (checked) ObsidianPalette.crimsonHover else ObsidianPalette.borderStrong)
            .clickable(role = Role.Switch) { onToggle(!checked) }
            .semantics { contentDescription = label; stateDescription = if (checked) "on" else "off" },
    ) {
        Box(
            Modifier
                .padding(2.dp)
                .offset(x = 18.dp * knob)
                .size(14.dp)
                .background(if (checked) ObsidianPalette.bone else ObsidianPalette.silver),
        )
    }
}

/** Big tabular readout + small crimson unit ("54 BPM"). */
@Composable
fun BpmReadout(value: String, unit: String, size: androidx.compose.ui.unit.TextUnit = 24.sp) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = MonolithText.readout.copy(fontSize = size, fontWeight = FontWeight.Bold), color = ObsidianPalette.bone)
        Text(unit.uppercase(), style = MonolithText.kicker.copy(fontSize = 10.sp), color = ObsidianPalette.crimsonHover,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
    }
}
