package io.demonad.monolith.ui

import com.noop.R
import io.demonad.monolith.ble.DataWithheldState
import io.demonad.monolith.ble.DataWithheldVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncStatusTest {
    private val now = 1_800_000_000L
    private fun inputs(
        backfilling: Boolean = false, chunks: Int = 0, error: String? = null, at: Long? = null, empty: Int? = null,
    ) = SyncStatus.Inputs(backfilling, chunks, error, at, empty)

    @Test fun lineFollowsUpstreamOrder() {
        assertNull(SyncStatus.line(inputs(), now))
        assertEquals(SyncStatus.Copy(R.string.m_sync_line_syncing, tone = SyncStatus.Tone.ACTIVE),
            SyncStatus.line(inputs(backfilling = true, error = "x", at = now), now))
        assertEquals(SyncStatus.Copy(R.string.m_sync_line_syncing_n, listOf(12), SyncStatus.Tone.ACTIVE),
            SyncStatus.line(inputs(backfilling = true, chunks = 12), now))
        assertEquals(SyncStatus.Copy(R.string.m_sync_line_error, listOf("stalled"), SyncStatus.Tone.WARN),
            SyncStatus.line(inputs(error = "stalled", at = now), now))
        assertEquals(SyncStatus.Copy(R.string.m_sync_line_synced, listOf("2 h ago"), SyncStatus.Tone.QUIET),
            SyncStatus.line(inputs(at = now - 7_300), now))
        // The empty-history streak is the hint's job, not the line's.
        assertNull(SyncStatus.line(inputs(empty = 3), now))
    }

    @Test fun chipOnlyWhenThereIsSomethingToSay() {
        assertNull(SyncStatus.chip(inputs(), now))
        assertEquals(R.string.m_sync_chip_syncing_n, SyncStatus.chip(inputs(backfilling = true, chunks = 4), now)?.res)
        assertEquals(R.string.m_sync_chip_stalled, SyncStatus.chip(inputs(error = "e", empty = 3, at = now), now)?.res)
        assertEquals(SyncStatus.Copy(R.string.m_sync_chip_empty, listOf(3), SyncStatus.Tone.WARN),
            SyncStatus.chip(inputs(empty = 3, at = now), now))
        assertEquals(SyncStatus.Copy(R.string.m_sync_chip_synced, listOf("2 H AGO"), SyncStatus.Tone.QUIET),
            SyncStatus.chip(inputs(at = now - 7_300), now))
    }

    @Test fun hintOnlyOnA40WithAnEmptyStreakWhileLiveHrWorks() {
        val w4 = DataWithheldVerdict(DataWithheldState.WITHHELD_UNKNOWN_CAUSE, emptyStreak = 4, ownNotice = false)
        assertEquals(4, SyncStatus.emptyHistoryStreak(w4, liveHr = true))
        assertNull(SyncStatus.emptyHistoryStreak(w4, liveHr = false))
        assertNull(SyncStatus.emptyHistoryStreak(DataWithheldVerdict.CLEAR, liveHr = true))
        // 5/MG has its own MONOLITH notice; no second readout of the same fact.
        assertNull(SyncStatus.emptyHistoryStreak(w4.copy(state = DataWithheldState.PROBABLY_WITHHELD, ownNotice = true), true))
        assertEquals(SyncStatus.Copy(R.string.m_sync_empty_hint, listOf(4), SyncStatus.Tone.QUIET), SyncStatus.hint(inputs(empty = 4)))
        assertNull(SyncStatus.hint(inputs(at = now)))
    }
}
