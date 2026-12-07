package io.demonad.monolith.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.noop.R
import com.noop.ui.CoachViewModel
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette

/**
 * The MONOLITH Coach console over upstream's [CoachViewModel]: same provider, key, consent gate and
 * streaming as upstream's Coach. Setup (provider, key, data-sharing consent) stays on upstream's Coach
 * page, which the "Configure" button opens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonolithCoachScreen(nav: MonolithNav, coach: CoachViewModel = viewModel()) {
    val context = LocalContext.current
    val messages by coach.messages.collectAsStateWithLifecycle()
    val sending by coach.sending.collectAsStateWithLifecycle()
    val error by coach.error.collectAsStateWithLifecycle()
    val suggestions by coach.suggestions.collectAsStateWithLifecycle()
    val consent by coach.consent.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE") val keyVersion by coach.keyVersion.collectAsStateWithLifecycle()
    val configured = coach.isConfigured(context)
    var draft by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) list.animateScrollToItem(messages.size - 1)
    }
    LaunchedEffect(Unit) { coach.refreshSuggestions() }

    Column(Modifier.fillMaxSize().background(ObsidianPalette.void).padding(horizontal = 13.dp, vertical = 12.dp).imePadding()) {
        MPlate(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.monolith_emblem), null, Modifier.size(32.dp).border(1.dp, ObsidianPalette.borderStrong))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.m_coach_title), style = MonolithText.cardTitle, color = ObsidianPalette.bone)
                    Text(
                        stringResource(if (consent) R.string.m_coach_signals_on else R.string.m_coach_signals_off),
                        style = MonolithText.monoSmall, color = ObsidianPalette.ash,
                    )
                }
                Text(stringResource(R.string.m_configure), style = MonolithText.mono, color = ObsidianPalette.crimsonHover,
                    modifier = Modifier.clickable { nav.push(MonolithRoutes.COACH_FULL) }.padding(6.dp))
            }
            ThresholdBar()
            if (!configured) {
                Text(stringResource(R.string.m_coach_setup), style = MonolithText.body, color = ObsidianPalette.silver)
                Spacer(Modifier.padding(top = 10.dp))
                MetalButton(stringResource(R.string.m_configure_coach), onClick = { nav.push(MonolithRoutes.COACH_FULL) }, cta = true,
                    modifier = Modifier.fillMaxWidth())
            } else {
                LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (messages.isEmpty()) item {
                        CoachBubble(stringResource(R.string.m_coach_engine), stringResource(R.string.m_coach_empty), user = false)
                    }
                    items(messages, key = { it.id }) { m ->
                        CoachBubble(
                            stringResource(if (m.role == "user") R.string.m_you else R.string.m_coach_engine),
                            m.text.ifBlank { "…" }, user = m.role == "user",
                        )
                    }
                }
                error?.let {
                    Text(it, style = MonolithText.mono, color = ObsidianPalette.crimsonHover,
                        modifier = Modifier.padding(top = 6.dp).clickable { coach.clearError() })
                }
                if (suggestions.isNotEmpty() && !sending) {
                    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.take(3).forEach { s ->
                            Text(
                                s, style = MonolithText.mono, color = ObsidianPalette.silver, maxLines = 1,
                                modifier = Modifier.background(ObsidianPalette.plateTop).border(1.dp, ObsidianPalette.borderStrong)
                                    .clickable { coach.send(context, s) }.padding(horizontal = 9.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = draft, onValueChange = { draft = it },
                        textStyle = MonolithText.body.copy(color = ObsidianPalette.bone),
                        cursorBrush = SolidColor(ObsidianPalette.crimsonHover),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { coach.send(context, draft); draft = "" }),
                        modifier = Modifier.weight(1f).background(ObsidianPalette.plate)
                            .border(1.dp, if (draft.isNotEmpty()) ObsidianPalette.crimson else ObsidianPalette.borderStrong)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        decorationBox = { inner ->
                            if (draft.isEmpty()) Text(stringResource(R.string.m_coach_hint), style = MonolithText.body, color = ObsidianPalette.slate)
                            inner()
                        },
                    )
                    Spacer(Modifier.width(6.dp))
                    MetalButton(
                        stringResource(if (sending) R.string.m_sending else R.string.m_send),
                        onClick = { coach.send(context, draft); draft = "" }, cta = true, enabled = !sending && draft.isNotBlank(),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachBubble(head: String, text: String, user: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = if (user) 24.dp else 0.dp)
            .background(if (user) ObsidianPalette.crimsonMuted else ObsidianPalette.plateTop)
            .border(1.dp, if (user) ObsidianPalette.crimson.copy(alpha = 0.4f) else ObsidianPalette.border)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Text(head.uppercase(), style = MonolithText.monoSmall, color = ObsidianPalette.ash, modifier = Modifier.padding(bottom = 4.dp))
        Text(text, style = MonolithText.body, color = ObsidianPalette.silver)
    }
}
