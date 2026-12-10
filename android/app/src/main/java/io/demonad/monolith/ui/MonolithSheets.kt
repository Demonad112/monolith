package io.demonad.monolith.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.R
import com.noop.data.PairedDeviceRow
import com.noop.ui.AppViewModel
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import kotlinx.coroutines.delay

/** Bottom sheet chrome: slate panel with the crimson top rule and a title row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ObsidianPalette.basalt,
        contentColor = ObsidianPalette.silver,
        scrimColor = ObsidianPalette.void.copy(alpha = 0.86f),
        shape = GenericShape { s, _ -> addRect(androidx.compose.ui.geometry.Rect(0f, 0f, s.width, s.height)) },
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(ObsidianPalette.crimson))
            Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title.uppercase(), style = MonolithText.cardTitle, color = ObsidianPalette.bone, modifier = Modifier.weight(1f))
                    MIconButton(Icons.Filled.Close, stringResource(R.string.m_close), onDismiss)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(ObsidianPalette.border))
                content()
            }
        }
    }
}

/** Connected sources: the registry's straps with the live link's state on the active one. */
@Composable
fun DevicesSheet(vm: AppViewModel, onDismiss: () -> Unit, onManage: () -> Unit) {
    val live by vm.live.collectAsStateWithLifecycle()
    val activeId by vm.activeStrapIdFlow.collectAsStateWithLifecycle()
    var devices by remember { mutableStateOf<List<PairedDeviceRow>>(emptyList()) }
    LaunchedEffect(Unit) { devices = runCatching { vm.pairedDevices() }.getOrDefault(emptyList()) }
    MSheet(stringResource(R.string.m_sources), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (devices.isEmpty()) Text(stringResource(R.string.m_no_devices), style = MonolithText.body, color = ObsidianPalette.ash)
            devices.forEach { d ->
                val active = d.id == activeId
                Row(
                    Modifier.fillMaxWidth().background(ObsidianPalette.plate)
                        .border(1.dp, if (active) ObsidianPalette.crimson else ObsidianPalette.border).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text((d.nickname ?: d.model).uppercase(), style = MonolithText.mono.copy(fontSize = 11.sp), color = ObsidianPalette.bone)
                        val detail = if (active) buildList {
                            add(stringResource(if (live.connected) R.string.m_link_up else R.string.m_link_down))
                            live.strapFirmware?.let { add(stringResource(R.string.m_fw, it)) }
                            live.batteryPct?.let { add(stringResource(R.string.m_batt, it.toInt())) }
                        }.joinToString(" · ") else d.model.uppercase()
                        Text(detail, style = MonolithText.monoSmall, color = ObsidianPalette.ash)
                    }
                    Text(
                        stringResource(if (active) R.string.m_primary else R.string.m_standby),
                        style = MonolithText.mono, color = if (active) MonolithSkin.optimal else ObsidianPalette.slate,
                    )
                }
            }
        }
        DataWithheldNotice(vm)
        EvenRow {
            MetalButton(stringResource(if (live.connected) R.string.m_sync_now else R.string.m_connect),
                onClick = { if (live.connected) vm.syncNow() else vm.connect() }, cta = true, modifier = Modifier.weight(1f))
            MetalButton(stringResource(R.string.m_manage), onClick = onManage, modifier = Modifier.weight(1f))
        }
    }
}

/** Phase of a 4-4-4-4 box breath at [second] since start. Pure, for tests. */
fun boxPhase(second: Int): Pair<Int, Int> {
    val s = second.coerceAtLeast(0) % 16
    return (s / 4) to (4 - s % 4)
}

/** Coherent box-breath pacer. Visual only; the full Breathe screen (with strap haptics) is one tap away. */
@Composable
fun BreatheSheet(onDismiss: () -> Unit, onFull: () -> Unit) {
    var running by remember { mutableStateOf(false) }
    var second by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        while (running) { delay(1000); second++ }
    }
    val (phase, left) = boxPhase(second)
    val words = listOf(R.string.m_inhale, R.string.m_hold, R.string.m_exhale, R.string.m_hold)
    val scale by animateFloatAsState(if (!running) 1f else if (phase <= 1) 1.12f else 0.92f, tween(1000), label = "breath")
    val octagon = rememberOctagon()
    MSheet(stringResource(R.string.m_box_breath), onDismiss) {
        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.size(150.dp).scale(scale).clip(octagon)
                    .background(ObsidianPalette.crimsonMuted)
                    .border(2.dp, if (running && phase == 0) ObsidianPalette.crimsonHover else ObsidianPalette.borderStrong, octagon),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(stringResource(if (running) words[phase] else R.string.m_ready), style = MonolithText.cardTitle.copy(fontSize = 16.sp), color = ObsidianPalette.bone)
                Text(if (running) left.toString() else "4", style = MonolithText.readout.copy(fontSize = 24.sp), color = ObsidianPalette.crimsonHover)
            }
        }
        Text(stringResource(R.string.m_breath_note), style = MonolithText.mono, color = ObsidianPalette.ash, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        EvenRow {
            MetalButton(stringResource(if (running) R.string.m_stop else R.string.m_start_pacer), onClick = { running = !running; if (running) second = 0 },
                cta = true, modifier = Modifier.weight(1f))
            MetalButton(stringResource(R.string.m_full_breathe), onClick = onFull, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun rememberOctagon() = run {
    val d = androidx.compose.ui.platform.LocalDensity.current
    val c = with(d) { 24.dp.toPx() }
    remember(c) {
        GenericShape { s, _ ->
            moveTo(c, 0f); lineTo(s.width - c, 0f); lineTo(s.width, c); lineTo(s.width, s.height - c)
            lineTo(s.width - c, s.height); lineTo(c, s.height); lineTo(0f, s.height - c); lineTo(0f, c); close()
        }
    }
}
