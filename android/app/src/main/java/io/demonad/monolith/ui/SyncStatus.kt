package io.demonad.monolith.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.noop.R
import com.noop.ble.LiveState
import com.noop.ui.relativeAgo
import io.demonad.monolith.ble.DataWithheldState
import io.demonad.monolith.ble.DataWithheldVerdict
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import java.util.Locale

/**
 * Strap sync state for the MONOLITH shell (X2): the line upstream's Live screen draws, a compact chip for
 * Today, and a hedged hint on a WHOOP 4.0 whose offloads keep coming back empty while live HR works.
 * Reads [LiveState] and the one data-withheld verdict; resolves nothing new. Pure: copy is a string id
 * plus already-formatted args, so the decision is unit-tested without resources.
 */
object SyncStatus {
    enum class Tone { ACTIVE, WARN, QUIET }

    data class Copy(@StringRes val res: Int, val args: List<Any> = emptyList(), val tone: Tone)

    /** The fields this reads, one snapshot. [lastSyncAtSec] is unix seconds. */
    data class Inputs(
        val backfilling: Boolean,
        val chunks: Int,
        val lastSyncError: String?,
        val lastSyncAtSec: Long?,
        /** Non-null only when [emptyHistoryStreak] says the 4.0 hint applies. */
        val emptyHistoryStreak: Int? = null,
    )

    fun inputs(live: LiveState, verdict: DataWithheldVerdict): Inputs = Inputs(
        backfilling = live.backfilling,
        chunks = live.syncChunksThisSession,
        lastSyncError = live.lastSyncError,
        lastSyncAtSec = live.lastSyncAt,
        emptyHistoryStreak = emptyHistoryStreak(verdict, liveHr = live.streamingLiveHR || (live.heartRate ?: 0) > 0),
    )

    /**
     * The streak for the 4.0 hint, or null. Only on a 4.0 ([DataWithheldVerdict.ownNotice] false: no
     * MONOLITH notice there), only when the verdict is not CLEAR (3+ empty offloads on this link) and
     * only while live HR proves the sensor and link work.
     */
    fun emptyHistoryStreak(verdict: DataWithheldVerdict, liveHr: Boolean): Int? =
        verdict.emptyStreak.takeIf { verdict.state != DataWithheldState.CLEAR && !verdict.ownNotice && liveHr }

    /** Live tab line, upstream's order: offloading > last error > "history synced N ago". */
    fun line(i: Inputs, nowSec: Long): Copy? = when {
        i.backfilling && i.chunks > 0 -> Copy(R.string.m_sync_line_syncing_n, listOf(i.chunks), Tone.ACTIVE)
        i.backfilling -> Copy(R.string.m_sync_line_syncing, tone = Tone.ACTIVE)
        i.lastSyncError != null -> Copy(R.string.m_sync_line_error, listOf(i.lastSyncError), Tone.WARN)
        i.lastSyncAtSec != null -> Copy(R.string.m_sync_line_synced, listOf(relativeAgo(i.lastSyncAtSec, nowSec)), Tone.QUIET)
        else -> null
    }

    /** Today chip under the day strip; null when there is nothing to say. An empty streak beats "synced". */
    fun chip(i: Inputs, nowSec: Long): Copy? = when {
        i.backfilling && i.chunks > 0 -> Copy(R.string.m_sync_chip_syncing_n, listOf(i.chunks), Tone.ACTIVE)
        i.backfilling -> Copy(R.string.m_sync_chip_syncing, tone = Tone.ACTIVE)
        i.lastSyncError != null -> Copy(R.string.m_sync_chip_stalled, tone = Tone.WARN)
        i.emptyHistoryStreak != null -> Copy(R.string.m_sync_chip_empty, listOf(i.emptyHistoryStreak), Tone.WARN)
        i.lastSyncAtSec != null ->
            Copy(R.string.m_sync_chip_synced, listOf(relativeAgo(i.lastSyncAtSec, nowSec).uppercase(Locale.US)), Tone.QUIET)
        else -> null
    }

    /** The hedged one-liner under the Live line. */
    fun hint(i: Inputs): Copy? = i.emptyHistoryStreak?.let { Copy(R.string.m_sync_empty_hint, listOf(it), Tone.QUIET) }

    fun color(t: Tone): Color = when (t) {
        Tone.ACTIVE -> ObsidianPalette.silver
        Tone.WARN -> MonolithSkin.warn
        Tone.QUIET -> ObsidianPalette.ash
    }
}

@Composable
private fun SyncStatus.Copy.text(): String = stringResource(res, *args.toTypedArray())

/** Live tab: the sync line and, on a 4.0 with an empty streak, the hint. Draws nothing when both are null. */
@Composable
fun SyncStatusLines(line: SyncStatus.Copy?, hint: SyncStatus.Copy?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        line?.let { Text(it.text(), style = MonolithText.mono, color = SyncStatus.color(it.tone)) }
        hint?.let { Text(it.text(), style = MonolithText.monoSmall, color = SyncStatus.color(it.tone)) }
    }
}

/** Today: compact one-line chip. */
@Composable
fun SyncChip(copy: SyncStatus.Copy, modifier: Modifier = Modifier) {
    Text(copy.text(), style = MonolithText.monoSmall, color = SyncStatus.color(copy.tone), modifier = modifier)
}
