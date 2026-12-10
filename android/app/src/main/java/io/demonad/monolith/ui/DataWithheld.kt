package io.demonad.monolith.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.R
import com.noop.ui.AppViewModel
import io.demonad.monolith.ble.DataWithheldState
import io.demonad.monolith.ble.DataWithheldVerdict
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette

/**
 * The ONE reader of the data-withheld verdict for DevicesSheet, the Live tab and ConnectionHelp. It
 * collects the verdict the BLE client's monitor already computed; no screen evaluates the detector or
 * re-derives #580's history-experimental flag itself (pinned by `DataWithheldSingleResolverTest`).
 */
@Composable
fun rememberDataWithheldState(vm: AppViewModel): DataWithheldVerdict {
    val verdict by vm.ble.dataWithheld.collectAsStateWithLifecycle()
    return verdict
}

data class DataWithheldCopy(val title: String, val body: String)

/**
 * The one copy resolver. null when there is nothing to say, or on a WHOOP 4.0, where upstream's
 * clock-lost / stale-record banner already covers the same streak and a second banner could disagree
 * with it. Hedged on purpose: the strap gives no reason, and upstream (CHANGELOG 1.73) reads a 5/MG
 * reconnect after an update as a Bluetooth pairing reset, not a lockout.
 */
@Composable
fun dataWithheldCopy(v: DataWithheldVerdict): DataWithheldCopy? {
    if (!v.ownNotice) return null
    val fw = v.firmware?.let { " " + stringResource(R.string.m_withheld_fw, it) } ?: ""
    return when (v.state) {
        DataWithheldState.CLEAR -> null
        DataWithheldState.PROBABLY_WITHHELD -> DataWithheldCopy(
            stringResource(R.string.m_withheld_probable_title),
            stringResource(R.string.m_withheld_probable_body, v.emptyStreak) + fw,
        )
        DataWithheldState.WITHHELD_UNKNOWN_CAUSE -> DataWithheldCopy(
            stringResource(R.string.m_withheld_unknown_title),
            stringResource(R.string.m_withheld_unknown_body, v.emptyStreak) + fw,
        )
    }
}

/** MONOLITH-styled notice. Draws nothing when [dataWithheldCopy] has nothing to say. */
@Composable
fun DataWithheldNotice(vm: AppViewModel, modifier: Modifier = Modifier) {
    dataWithheldCopy(rememberDataWithheldState(vm))?.let { DataWithheldPlate(it, modifier) }
}

/** Draws [copy]; for a LazyColumn that must skip the item (and its spacing) when there is no copy. */
@Composable
fun DataWithheldPlate(copy: DataWithheldCopy, modifier: Modifier = Modifier) {
    MPlate(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Kicker(copy.title.uppercase(), stringResource(R.string.m_withheld_kicker), MonolithSkin.warn)
            Text(copy.body, style = MonolithText.body, color = ObsidianPalette.silver)
        }
    }
}
