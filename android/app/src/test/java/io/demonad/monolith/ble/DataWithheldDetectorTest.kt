package io.demonad.monolith.ble

import com.noop.ble.LiveState
import com.noop.protocol.DeviceFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataWithheldDetectorTest {

    private fun live(connected: Boolean = true, hr: Int? = 62, experimental: Boolean = false, fw: String? = "50.36.1.0") =
        LiveState(connected = connected, heartRate = hr, historySyncExperimental = experimental, strapFirmware = fw)

    private fun signals(family: DeviceFamily? = DeviceFamily.WHOOP5, streak: Int = 3, stuck: Boolean = true, stale: Boolean = false) =
        DataWithheldSignals(family = family, emptyOffloadStreak = streak, lastCompleteBankedNothing = true,
            cursorStuck = stuck, newestRecordStale = stale)

    private fun eval(l: LiveState, s: DataWithheldSignals) = DataWithheldDetector.evaluate(DataWithheldDetector.inputs(l, s))

    @Test fun clearWhenDisconnectedNoOffloadOrShortStreak() {
        assertEquals(DataWithheldVerdict.CLEAR, eval(live(connected = false), signals()))
        assertEquals(DataWithheldVerdict.CLEAR, eval(live(), signals(family = null)))
        assertEquals(DataWithheldVerdict.CLEAR, eval(live(), signals(streak = 2)))
        assertEquals(DataWithheldVerdict.CLEAR, eval(live(), DataWithheldSignals()))
    }

    @Test fun whoop5WithLiveHrAndStuckCursorIsProbablyWithheld() {
        val v = eval(live(), signals(streak = 4))
        assertEquals(DataWithheldState.PROBABLY_WITHHELD, v.state)
        assertEquals(4, v.emptyStreak)
        assertEquals("50.36.1.0", v.firmware)
        assertTrue(v.ownNotice)
    }

    @Test fun historyExperimentalFlagAloneIsEnoughOnWhoop5() {
        // #580's flag is an input, read as-is: a moving cursor with the flag set still reads probable.
        assertEquals(DataWithheldState.PROBABLY_WITHHELD, eval(live(experimental = true), signals(stuck = false)).state)
        // Neither the flag nor a stuck cursor: no attribution, so unknown cause.
        assertEquals(DataWithheldState.WITHHELD_UNKNOWN_CAUSE, eval(live(), signals(stuck = false)).state)
    }

    @Test fun whoop5WithoutLiveHrCannotBeAttributed() {
        val v = eval(live(hr = null, experimental = true), signals())
        assertEquals(DataWithheldState.WITHHELD_UNKNOWN_CAUSE, v.state)
        assertTrue("a 5/MG has no upstream banner for this, so MONOLITH shows its own", v.ownNotice)
        // streamingLiveHR alone also counts as live HR.
        assertEquals(DataWithheldState.PROBABLY_WITHHELD,
            eval(live(hr = null).copy(streamingLiveHR = true), signals()).state)
    }

    @Test fun whoop4OnlyReachesUnknownCauseAndDefersToUpstreamBanner() {
        for (hr in listOf(null, 70)) for (exp in listOf(false, true)) for (stuck in listOf(false, true)) for (stale in listOf(false, true)) {
            val v = eval(live(hr = hr, experimental = exp), signals(family = DeviceFamily.WHOOP4, stuck = stuck, stale = stale))
            assertEquals(DataWithheldState.WITHHELD_UNKNOWN_CAUSE, v.state)
            assertFalse("no second banner on a 4.0", v.ownNotice)
        }
    }

    @Test fun blankFirmwareIsUnknown() {
        assertNull(eval(live(fw = " "), signals()).firmware)
    }

    @Test fun transitionsLogOnlyOnStateChangeAndNameTheirInputs() {
        val t = DataWithheldTransitions()
        val clear = DataWithheldDetector.inputs(live(), signals(streak = 1))
        assertNull(t.step(clear, DataWithheldDetector.evaluate(clear)))
        val probable = DataWithheldDetector.inputs(live(), signals(streak = 3))
        val line = t.step(probable, DataWithheldDetector.evaluate(probable))!!
        assertTrue(line, line.startsWith("MONOLITH data-withheld: CLEAR -> PROBABLY_WITHHELD (family=WHOOP5, fw=50.36.1.0,"))
        assertTrue(line, line.contains("emptyStreak=3") && line.contains("cursorStuck=true") && line.contains("newestStale=n/a"))
        assertTrue(line, line.endsWith("Inferred from these inputs only; the strap reports no cause."))
        // Same state with a longer streak: no new line.
        val longer = DataWithheldDetector.inputs(live(), signals(streak = 5))
        assertNull(t.step(longer, DataWithheldDetector.evaluate(longer)))
        val back = DataWithheldDetector.inputs(live(connected = false), signals(streak = 5))
        assertTrue(t.step(back, DataWithheldDetector.evaluate(back))!!.contains("PROBABLY_WITHHELD -> CLEAR"))
        assertEquals(DataWithheldState.CLEAR, t.current)
    }

    @Test fun whoop4LineReportsStaleness() {
        val i = DataWithheldDetector.inputs(live(), signals(family = DeviceFamily.WHOOP4, stale = true))
        assertTrue(DataWithheldDetector.transitionLine(DataWithheldState.CLEAR, DataWithheldState.WITHHELD_UNKNOWN_CAUSE, i)
            .contains("newestStale=true"))
    }

    @Test fun monitorPublishesVerdictAndLogsTransitions() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val liveFlow = MutableStateFlow(live())
            val sig = MutableStateFlow(DataWithheldSignals())
            val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
            val verdicts = DataWithheldMonitor.verdicts(liveFlow, sig, { lines.add(it) }, scope)
            assertEquals(DataWithheldVerdict.CLEAR, verdicts.value)
            sig.value = signals(streak = 3)
            withTimeout(5_000) { verdicts.first { it.state == DataWithheldState.PROBABLY_WITHHELD } }
            liveFlow.value = live(connected = false)
            withTimeout(5_000) { verdicts.first { it.state == DataWithheldState.CLEAR } }
            assertEquals(2, lines.size)
            assertTrue(lines[0].contains("CLEAR -> PROBABLY_WITHHELD"))
            assertTrue(lines[1].contains("PROBABLY_WITHHELD -> CLEAR"))
        } finally {
            scope.cancel()
        }
    }
}
