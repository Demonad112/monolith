package io.demonad.monolith.ble

import com.noop.ble.LiveState
import com.noop.protocol.DeviceFamily

/**
 * What the offload path publishes at the end of every backfill session (the `exitBackfilling` hook in
 * `WhoopBleClient`). Plain values, so the detector below stays pure.
 *
 *  - [family]: the family of the strap whose offload just ended. null until an offload has ended on
 *    THIS connection (cleared on disconnect), which is also how the detector knows the other fields
 *    describe the current link and not the previous one.
 *  - [emptyOffloadStreak]: upstream's `consecutiveEmptyOffloads` (#battery). Counts clean
 *    HISTORY_COMPLETE-empty sessions AND idle-timeout stalls with zero rows, and is deliberately not
 *    reset on disconnect, matching upstream.
 *  - [lastCompleteBankedNothing]: the last session ended on HISTORY_COMPLETE and upstream's
 *    `classifyCompletedOffload` said it banked nothing (#77/#214). Evidence for the log only.
 *  - [cursorStuck]: the session did NOT advance the strap's trim cursor (upstream's #364
 *    `trimAdvanced`, inverted). Includes a strap that never acknowledged a trim at all.
 *  - [newestRecordStale]: WHOOP 4 only, the same `Backfiller.isStaleNewestRecord` read upstream's
 *    #1683 banner uses. Always false on a 5/MG, as upstream gates it.
 */
data class DataWithheldSignals(
    val family: DeviceFamily? = null,
    val emptyOffloadStreak: Int = 0,
    val lastCompleteBankedNothing: Boolean = false,
    val cursorStuck: Boolean = false,
    val newestRecordStale: Boolean = false,
)

enum class DataWithheldState {
    /** No evidence that history is being withheld (or no connected strap to judge). */
    CLEAR,

    /** Three or more offloads in a row handed over nothing, and nothing attributes a cause. The only
     *  state a WHOOP 4.0 can reach; there it defers to upstream's clock-lost / stale-record banner. */
    WITHHELD_UNKNOWN_CAUSE,

    /** WHOOP 5/MG: live HR proves the link and sensor work, yet three or more offloads handed over
     *  nothing, and either upstream's #580 history-experimental flag is set or the trim cursor is not
     *  moving. "Probably": the strap reports no reason, so this is an inference, and the copy says so. */
    PROBABLY_WITHHELD,
}

/** The detector's inputs, one snapshot. Built only by [DataWithheldDetector.inputs]. */
data class DataWithheldInputs(
    val connected: Boolean,
    val liveHr: Boolean,
    val historySyncExperimental: Boolean,
    val firmware: String?,
    val signals: DataWithheldSignals,
)

/**
 * The one verdict every surface reads. [ownNotice] is false on a WHOOP 4.0: upstream already shows a
 * banner for the same streak (EmptySyncTracker / `lastSyncError`), and two readouts of one fact must not
 * be able to disagree (AGENTS.md), so MONOLITH adds no second one there.
 */
data class DataWithheldVerdict(
    val state: DataWithheldState,
    val emptyStreak: Int = 0,
    val firmware: String? = null,
    val ownNotice: Boolean = false,
) {
    companion object {
        val CLEAR = DataWithheldVerdict(DataWithheldState.CLEAR)
    }
}

object DataWithheldDetector {
    /** Same "sustained" bar upstream's EmptySyncTracker uses for its banner (#126). */
    const val STREAK_THRESHOLD = 3

    fun inputs(live: LiveState, signals: DataWithheldSignals): DataWithheldInputs = DataWithheldInputs(
        connected = live.connected,
        liveHr = live.streamingLiveHR || (live.heartRate ?: 0) > 0,
        historySyncExperimental = live.historySyncExperimental,
        firmware = live.strapFirmware?.takeIf { it.isNotBlank() },
        signals = signals,
    )

    fun evaluate(i: DataWithheldInputs): DataWithheldVerdict {
        val s = i.signals
        val family = s.family
        if (!i.connected || family == null || s.emptyOffloadStreak < STREAK_THRESHOLD) return DataWithheldVerdict.CLEAR
        val probable = family == DeviceFamily.WHOOP5 && i.liveHr && (i.historySyncExperimental || s.cursorStuck)
        val state = if (probable) DataWithheldState.PROBABLY_WITHHELD else DataWithheldState.WITHHELD_UNKNOWN_CAUSE
        return DataWithheldVerdict(
            state = state,
            emptyStreak = s.emptyOffloadStreak,
            firmware = i.firmware,
            ownNotice = family != DeviceFamily.WHOOP4,
        )
    }

    /**
     * The always-on strap-log line for a state change. It names the inputs and nothing else: the strap
     * never says why it hands over nothing, so the line states that the state is inferred.
     */
    fun transitionLine(from: DataWithheldState, to: DataWithheldState, i: DataWithheldInputs): String {
        val s = i.signals
        val stale = if (s.family == DeviceFamily.WHOOP4) s.newestRecordStale.toString() else "n/a"
        return "MONOLITH data-withheld: $from -> $to (family=${s.family ?: "none"}, fw=${i.firmware ?: "unknown"}, " +
            "connected=${i.connected}, liveHr=${i.liveHr}, emptyStreak=${s.emptyOffloadStreak}, " +
            "lastCompleteBankedNothing=${s.lastCompleteBankedNothing}, cursorStuck=${s.cursorStuck}, " +
            "historySyncExperimental=${i.historySyncExperimental}, newestStale=$stale). " +
            "Inferred from these inputs only; the strap reports no cause."
    }
}

/**
 * Remembers the last state and returns the log line when it changes, null otherwise. Starts at CLEAR, so
 * a healthy link logs nothing.
 */
class DataWithheldTransitions {
    var current: DataWithheldState = DataWithheldState.CLEAR
        private set

    fun step(i: DataWithheldInputs, v: DataWithheldVerdict): String? {
        if (v.state == current) return null
        val line = DataWithheldDetector.transitionLine(current, v.state, i)
        current = v.state
        return line
    }
}
