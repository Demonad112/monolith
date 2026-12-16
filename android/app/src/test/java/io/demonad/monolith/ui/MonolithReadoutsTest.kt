package io.demonad.monolith.ui

import com.noop.analytics.ReadinessEngine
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

    @Test fun loadReadingIsTheReadinessEnginesAcwr() {
        // Gappy history (day 2 missing) is where a calendar window and the engine's row window differ:
        // the MONOLITH readout must equal the engine's figure, not compute its own.
        val gappy = (0L until 28L).filter { it != 2L }.map { day(it, strain = if (it < 7) 40.0 else 20.0) }
        val engine = ReadinessEngine.evaluate(gappy, today = "2026-12-07").acwr!!
        val reading = MonolithReadouts.loadFor(gappy, "2026-12-07")!!
        assertEquals(engine, reading.acwr, 0.0)
        // The 7-day tile is the ratio's numerator: the engine's last 7 rows, not 7 calendar days.
        // Rows: days 0,1,3..7 at 40 except day 7 at 20, so acute = (6*40 + 20)/7, not the calendar 40.
        assertEquals((6 * 40.0 + 20.0) / 7.0, reading.acute, 1e-9)
        assertEquals(reading.acute / reading.chronic, reading.acwr, 1e-9)
        // Too little history: the engine has no ratio, so neither does the card.
        assertNull(MonolithReadouts.loadFor(gappy.take(5), "2026-12-07"))
    }

    @Test fun loadReadingOnAPastDayIsThatDaysLoad() {
        // 28 easy days, then a hard week. Looking back at the last easy day must show its own ratio:
        // the engine handed the full list would take the hard week as that day's acute window.
        val days = (0L until 35L).map { day(it, strain = if (it < 7) 60.0 else 20.0) }
        val past = LocalDate.of(2026, 12, 7).minusDays(7).toString()
        val reading = MonolithReadouts.loadFor(days, past)!!
        assertEquals(1.0, reading.acwr, 1e-9)
        assertEquals(LoadBand.SWEET_SPOT, reading.band)
        assertEquals(20.0, reading.acute, 1e-9)
        // The newest day still reads the spike.
        assertEquals(LoadBand.SPIKING, MonolithReadouts.loadFor(days, "2026-12-07")!!.band)
    }

    @Test fun loadBandFollowsTheEnginesSignal() {
        fun band(acute: Double) =
            MonolithReadouts.loadFor((0L until 28L).map { day(it, strain = if (it < 7) acute else 20.0) }, "2026-12-07")!!.band
        // ratio = acute / ((7*acute + 21*20)/28)
        assertEquals(LoadBand.RAMPING_DOWN, band(10.0))   // 0.57
        assertEquals(LoadBand.SWEET_SPOT, band(20.0))     // 1.00
        assertEquals(LoadBand.SWEET_SPOT, band(28.0))     // 1.27
        assertEquals(LoadBand.BUILDING_FAST, band(32.0))  // 1.39
        assertEquals(LoadBand.SPIKING, band(40.0))        // 1.60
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

    @Test fun sessionForWakeDayPairsByEndDate() {
        val zone = java.time.ZoneOffset.UTC
        fun at(d: String, h: Int) = LocalDate.parse(d).atStartOfDay(zone).toEpochSecond() + h * 3600L
        val lastNight = at("2026-12-06", 23) to at("2026-12-07", 7)
        val nap = at("2026-12-07", 14) to at("2026-12-07", 15)
        val nightBefore = at("2026-12-05", 23) to at("2026-12-06", 6)
        val all = listOf(nightBefore, nap, lastNight)
        assertEquals(lastNight, MonolithReadouts.sessionForWakeDay(all, "2026-12-07", zone, { it.first }, { it.second }))
        assertEquals(nightBefore, MonolithReadouts.sessionForWakeDay(all, "2026-12-06", zone, { it.first }, { it.second }))
        assertNull(MonolithReadouts.sessionForWakeDay(all, "2026-12-04", zone, { it.first }, { it.second }))
    }
    @Test fun readinessStateTable() {
        fun d(key: String, rec: Double? = null, hrv: Double? = null) =
            DailyMetric(deviceId = "my-whoop", day = key, recovery = rec, avgHrv = hrv)
        val scoredPrior = listOf(
            d("2026-12-06", rec = 99.0, hrv = 120.0), d("2026-12-05", rec = 70.0, hrv = 60.0),
            d("2026-12-04", hrv = 61.0), d("2026-12-03", rec = 50.0, hrv = 59.0),
        )
        val today = d("2026-12-15")
        // (day, prior) -> state
        val table = listOf(
            Triple(null, scoredPrior, MonolithReadouts.ReadinessState.Building),
            Triple(today, emptyList(), MonolithReadouts.ReadinessState.Building),
            Triple(today, scoredPrior.take(3), MonolithReadouts.ReadinessState.Building), // 3 HRV nights < 4
            Triple(today, scoredPrior.shuffled(), MonolithReadouts.ReadinessState.NoNight("2026-12-15", "2026-12-06")),
            Triple(today, scoredPrior.map { it.copy(recovery = null) }, MonolithReadouts.ReadinessState.NoNight("2026-12-15", null)),
            Triple(today.copy(recovery = 64.0), emptyList(), MonolithReadouts.ReadinessState.Scored()),
            Triple(today.copy(recovery = Double.NaN), scoredPrior, MonolithReadouts.ReadinessState.NoNight("2026-12-15", "2026-12-06")),
        )
        for ((day, prior, want) in table) assertEquals("$day / ${prior.size}", want, MonolithReadouts.readinessState(day, prior))

        // Y2: SEEDED rows. The flag rides on Scored / NO_NIGHT; BUILDING has no baseline to be seeded.
        val seed = MonolithReadouts.Seed(importedNights = 9, ownNights = 3, ownTarget = 14)
        val seededTable = listOf(
            Triple(today.copy(recovery = 64.0), scoredPrior, MonolithReadouts.ReadinessState.Scored(seed)),
            Triple(today, scoredPrior, MonolithReadouts.ReadinessState.NoNight("2026-12-15", "2026-12-06", seed)),
            Triple(today, emptyList(), MonolithReadouts.ReadinessState.Building),
        )
        for ((day, prior, want) in seededTable) {
            val got = MonolithReadouts.readinessState(day, prior, seed)
            assertEquals("seeded $day / ${prior.size}", want, got)
            assertEquals(want !is MonolithReadouts.ReadinessState.Building, got.seeded)
        }
    }

    @Test fun shortDayAndStagelessSleep() {
        assertEquals("Dec 6", MonolithReadouts.shortDay("2026-12-06"))
        assertEquals("bogus", MonolithReadouts.shortDay("bogus"))
        val night = DailyMetric(deviceId = "my-whoop", day = "2026-12-14", totalSleepMin = 470.0)
        assertTrue(MonolithReadouts.sleepWithoutStages(night, restoration = null))
        assertFalse(MonolithReadouts.sleepWithoutStages(night, restoration = 80.0))
        assertFalse(MonolithReadouts.sleepWithoutStages(night.copy(deepMin = 60.0), null))
        assertFalse(MonolithReadouts.sleepWithoutStages(night.copy(totalSleepMin = null), null))
        assertFalse(MonolithReadouts.sleepWithoutStages(null, null))
    }
}
