package io.demonad.monolith.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.noop.R
import com.noop.ble.LiveState
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import kotlinx.coroutines.delay

/**
 * The MONOLITH five-tab shell: Today · Sleep · Vitals · Live · Coach. Routes are MONOLITH's own
 * ("m_*"), registered beside upstream's in AppRoot, so every upstream screen stays reachable through
 * the header's grid button (upstream's More page) and through the "full view" links on each tab.
 */
enum class MonolithTab(val route: String, @StringRes val labelRes: Int, val icon: ImageVector) {
    TODAY("m_today", R.string.m_tab_today, Icons.Filled.Speed),
    SLEEP("m_sleep", R.string.m_tab_sleep, Icons.Filled.Bedtime),
    VITALS("m_vitals", R.string.m_tab_vitals, Icons.Filled.MonitorHeart),
    LIVE("m_live", R.string.m_tab_live, Icons.Filled.ShowChart),
    COACH("m_coach", R.string.m_tab_coach, Icons.Filled.Memory);

    companion object {
        fun forRoute(route: String?): MonolithTab? = entries.firstOrNull { it.route == route }

        /** The tabs on the bar. Coach goes when the AI Coach master switch is off, like upstream's tab. */
        fun visible(coachEnabled: Boolean): List<MonolithTab> =
            if (coachEnabled) entries.toList() else entries.filterNot { it == COACH }
    }
}

/** Header: emblem + wordmark, strap pill, Protocol Log and the grid (everything else). */
@Composable
fun MonolithHeader(
    tab: MonolithTab?,
    live: LiveState,
    onBrand: () -> Unit,
    onStrap: () -> Unit,
    onProtocolLog: () -> Unit,
    onMore: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(MonolithSkin.barBrush)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).clickable(onClick = onBrand),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painterResource(R.drawable.monolith_emblem), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(28.dp).border(1.dp, ObsidianPalette.borderStrong),
                )
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(stringResource(R.string.m_wordmark), style = MonolithText.wordmark, color = ObsidianPalette.bone)
                    Text(
                        stringResource(tab?.let { subtitleFor(it) } ?: R.string.m_sub_engine),
                        style = MonolithText.monoSmall, color = ObsidianPalette.ash,
                    )
                }
            }
            StrapPill(live, onStrap)
            Spacer(Modifier.width(6.dp))
            MIconButton(Icons.Filled.EditNote, stringResource(R.string.m_protocol_log), onProtocolLog)
            Spacer(Modifier.width(6.dp))
            MIconButton(Icons.Filled.Apps, stringResource(R.string.m_more), onMore)
        }
        // The short crimson underline under the brand, as in the lockup.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp)
                .width(64.dp)
                .height(1.dp)
                .background(ObsidianPalette.crimsonHover),
        )
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(ObsidianPalette.border).alpha(0.8f))
    }
}

@StringRes
private fun subtitleFor(tab: MonolithTab): Int = when (tab) {
    MonolithTab.TODAY -> R.string.m_sub_engine
    MonolithTab.SLEEP -> R.string.m_sub_sleep
    MonolithTab.VITALS -> R.string.m_sub_vitals
    MonolithTab.LIVE -> R.string.m_sub_live
    MonolithTab.COACH -> R.string.m_sub_coach
}

/** Connected strap + battery. The dot is crimson only while the link is actually up. */
@Composable
private fun StrapPill(live: LiveState, onClick: () -> Unit) {
    val shape = rememberChamfer(8.dp)
    val label = when {
        !live.connected -> stringResource(R.string.m_strap_offline)
        live.batteryPct != null -> stringResource(R.string.m_strap_batt, live.batteryPct!!.toInt())
        else -> stringResource(R.string.m_strap_linked)
    }
    Row(
        Modifier
            .clip(shape)
            .background(MonolithSkin.buttonBrush)
            .border(1.dp, ObsidianPalette.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(if (live.connected) ObsidianPalette.crimsonHover else ObsidianPalette.slate))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MonolithText.mono, color = ObsidianPalette.silver, maxLines = 1)
    }
}

/** Five-slot bar with the crimson top indicator on the active tab. */
@Composable
fun MonolithBottomBar(tabs: List<MonolithTab>, current: MonolithTab?, onSelect: (MonolithTab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MonolithSkin.barBrush)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(ObsidianPalette.borderStrong))
        // Capped and centred on wide windows (tablets, unfolded foldables); widthIn must precede any fill.
        Row(
            Modifier.navigationBarsPadding().height(62.dp).widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val active = tab == current
                val label = stringResource(tab.labelRes)
                val indicator by animateFloatAsState(if (active) 1f else 0f, tween(150), label = "tab")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(tab) }
                        .semantics { selected = active },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(0.64f)
                            .height(2.dp)
                            .alpha(indicator)
                            .background(ObsidianPalette.crimsonHover),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val tint = if (active) ObsidianPalette.bone else ObsidianPalette.slate
                        Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        Text(label.uppercase(), style = MonolithText.tab, color = tint, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Cold-start brand splash: the W2 lockup on pure obsidian. Shows for [holdMs] or until tapped, then
 * calls [onDone]. Off in Settings › MONOLITH.
 */
@Composable
fun MonolithSplash(onDone: () -> Unit, holdMs: Long = 1_100) {
    var leaving by remember { mutableStateOf(false) }
    val a by animateFloatAsState(if (leaving) 0f else 1f, tween(260), label = "splash", finishedListener = { if (leaving) onDone() })
    LaunchedEffect(Unit) {
        delay(holdMs)
        leaving = true
    }
    Box(
        Modifier
            .fillMaxSize()
            .alpha(a)
            .background(ObsidianPalette.void)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { leaving = true },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.monolith_emblem), contentDescription = null,
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, ObsidianPalette.borderStrong, RoundedCornerShape(22.dp)),
            )
            Spacer(Modifier.height(28.dp))
            Image(
                painterResource(R.drawable.monolith_lockup), contentDescription = stringResource(R.string.m_wordmark),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(0.86f).widthIn(max = 360.dp),
            )
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.m_splash_tag), style = MonolithText.kicker, color = ObsidianPalette.ash, textAlign = TextAlign.Center)
        }
    }
}
