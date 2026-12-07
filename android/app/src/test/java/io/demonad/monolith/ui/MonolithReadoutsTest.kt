package io.demonad.monolith.ui

import com.noop.data.DailyMetric
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.ObsidianPalette
import io.demonad.monolith.theme.PaletteMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MonolithReadoutsTest {
    private fun day(offset: Long, strain: Double? = null, hrv: Double? = null) =
        DailyMetric(deviceId = "my-whoop", day = LocalDate.of(2026, 12, 7).minusDays(offset).toString(), strain = strain, avgHrv = hrv)

    @Test fun baselineNeedsEnoughSamplesAndIgnoresGaps() {
        assertNull(MonolithReadouts.baseline(listOf(50.0, null, 60.0, 70.0)))
        val b = MonolithReadouts.baseline(listOf(50.0, null, 60.0, 70.0, 80.0))!!
        assertEquals(65.0, b.mean, 1e-9)
        assertEquals(4, b.n)
        assertEquals(12.909944, b.sd, 1e-6) // sample SD
        assertEquals(b.mean - b.sd, b.low, 1e-9)
    }

    @Test fun priorWindowIsStrictlyBeforeTheDayNewestFirst() {
        val days = (0L..40L).map { day(it, hrv = it.toDouble()) }.shuffled()
        val w = MonolithReadouts.priorWindow(days, "2026-12-07")
        assertEquals(30, w.size)
        assertEquals("2026-12-06", w.first().day)
        assertEquals("2026-11-07", w.last().day)
    }

    @Test fun acwrRatioOfSevenToTwentyEightDayMeans() {
        val days = (0L until 28L).map { day(it, strain = if (it < 7) 40.0 else 20.0) }
        // acute mean 40; chronic mean (7*40 + 21*20)/28 = 25
        assertEquals(1.6, MonolithReadouts.acwr(days, "2026-12-07")!!, 1e-9)
        assertNull(MonolithReadouts.acwr(days.take(10), "2026-12-07"))
        assertNull(MonolithReadouts.acwr((0L until 28L).map { day(it, strain = 0.0) }, "2026-12-07"))
    }

    @Test fun formatting() {
        assertEquals("+12", MonolithReadouts.signedDelta(108.0, 96.0))
        assertEquals("-3", MonolithReadouts.signedDelta(46.0, 49.2))
        assertEquals("0", MonolithReadouts.signedDelta(46.0, 46.2))
        assertEquals("+0.4", MonolithReadouts.signedDelta(1.0, 0.6, 1))
        assertEquals("7h 42m", MonolithReadouts.hm(462.0))
        assertEquals("0h 05m", MonolithReadouts.hm(5.0))
        assertEquals("--", MonolithReadouts.hm(null))
        assertEquals("06:30", MonolithReadouts.clock(390))
        assertEquals("23:59", MonolithReadouts.clock(-1))
        assertEquals(94.0, MonolithReadouts.efficiencyPct(0.94)!!, 1e-9)
        assertEquals(94.0, MonolithReadouts.efficiencyPct(94.0)!!, 1e-9)
        assertNull(MonolithReadouts.skinTempDeviation(33.4)) // absolute wrist temperature, not a deviation
        assertEquals(-0.2, MonolithReadouts.skinTempDeviation(-0.2)!!, 0.0)
        assertEquals(1f, MonolithReadouts.ring(140.0)!!)
        assertNull(MonolithReadouts.ring(null))
    }

    @Test fun outOfRangeIsBeyondTwoSd() {
        val b = MonolithReadouts.Baseline(mean = 50.0, sd = 5.0, n = 10)
        assertFalse(MonolithReadouts.outOfRange(59.9, b))
        assertTrue(MonolithReadouts.outOfRange(60.1, b))
        assertFalse(MonolithReadouts.outOfRange(99.0, b.copy(sd = 0.0)))
    }

    @Test fun parseSegmentsDropsBadRowsAndSorts() {
        val json = """[{"start":200,"end":300,"stage":"rem"},{"start":100,"end":200,"stage":"deep"},
            {"start":300,"end":300,"stage":"light"},{"start":300,"end":400,"stage":"nap"}]"""
        assertEquals(listOf(Segment(100, 200, "deep"), Segment(200, 300, "rem")), parseSegments(json))
        assertTrue(parseSegments("""{"deep":40}""").isEmpty()) // minutes-object form has no timeline
        assertTrue(parseSegments("not json").isEmpty())
        assertTrue(parseSegments(null).isEmpty())
    }

    @Test fun sessionClockExcludesPauses() {
        assertEquals("01:02:03", elapsedClock(3_723_000))
        assertEquals(60_000, activeMs(startMs = 0, pausedAtMs = null, pausedDurationMs = 30_000, nowMs = 90_000))
        // Paused: frozen at the pause instant however late "now" is.
        assertEquals(50_000, activeMs(startMs = 0, pausedAtMs = 80_000, pausedDurationMs = 30_000, nowMs = 999_000))
    }

    @Test fun boxBreathCycles() {
        assertEquals(0 to 4, boxPhase(0))
        assertEquals(0 to 1, boxPhase(3))
        assertEquals(1 to 4, boxPhase(4))
        assertEquals(3 to 1, boxPhase(15))
        assertEquals(0 to 4, boxPhase(16))
    }

    @Test fun pulseShapeHasOneSharpPeak() {
        val samples = (0 until 1000).map { pulseShape(it / 1000f) }
        assertEquals(1.0f, samples.max(), 0.02f)
        assertEquals(0f, pulseShape(0.9f))
    }

    @Test fun strictModeLeavesCrimsonAsTheOnlyColour() {
        MonolithSkin.mode = PaletteMode.STRICT
        try {
            val dataColours = listOf(MonolithSkin.optimal, MonolithSkin.warn, MonolithSkin.stageDeep, MonolithSkin.stageRem,
                MonolithSkin.stageLight) + (1..4).map { MonolithSkin.zone(it) }
            assertTrue(dataColours.none { it == ObsidianPalette.optimal || it == ObsidianPalette.warn || it == ObsidianPalette.remTint })
            assertEquals(ObsidianPalette.crimsonHover, MonolithSkin.zone(5))
            assertEquals(ObsidianPalette.crimsonHover, MonolithSkin.critical)
        } finally {
            MonolithSkin.mode = PaletteMode.HYBRID
        }
        assertNotNull(MonolithSkin.optimal)
        assertEquals(ObsidianPalette.optimal, MonolithSkin.optimal)
    }

    @Test fun coachTabHidesWithTheMasterSwitch() {
        assertEquals(5, MonolithTab.visible(coachEnabled = true).size)
        assertFalse(MonolithTab.visible(coachEnabled = false).contains(MonolithTab.COACH))
        assertEquals(MonolithTab.SLEEP, MonolithTab.forRoute("m_sleep"))
        assertNull(MonolithTab.forRoute("sleep"))
    }
}
