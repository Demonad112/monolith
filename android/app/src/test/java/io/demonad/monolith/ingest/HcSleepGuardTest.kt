package io.demonad.monolith.ingest

import com.noop.ingest.HealthConnectImporter
import com.noop.ingest.HealthConnectImporter.HcSleepRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Y5: Health Connect sleep guard (schedule drop, per-source union, max across sources). Fixtures are synthetic. */
class HcSleepGuardTest {
    private val tz = ZoneOffset.ofHours(-7)

    /** A record whose local clock is [startH]:[startM] on the day before [wakeDay] (or the same day when [sameDay]). */
    private fun rec(
        wakeDay: String, startHm: Int, endHm: Int, source: String = "schedule.app",
        staged: Boolean = false, minutes: Double? = null, sameDay: Boolean = false,
    ): HcSleepRecord {
        val wake = LocalDate.parse(wakeDay)
        val startDate = if (sameDay || startHm < endHm) wake else wake.minusDays(1)
        val start = startDate.atTime(startHm / 100, startHm % 100).toEpochSecond(tz)
        val end = wake.atTime(endHm / 100, endHm % 100).toEpochSecond(tz)
        val span = (end - start) / 60.0
        return HcSleepRecord(
            day = wakeDay, source = source, startTs = start, endTs = end,
            minutes = minutes ?: span, staged = staged,
            localStartMin = (startHm / 100) * 60 + startHm % 100, localEndMin = (endHm / 100) * 60 + endHm % 100,
        )
    }

    private fun day(n: Int) = LocalDate.parse("2026-12-01").plusDays(n.toLong()).toString()

    /** The Dec 3/4 shape: a stage-less 470 min schedule every day, plus a real staged night. */
    @Test fun scheduleDroppedRealNightKept() {
        val schedule = (0..7).map { rec(day(it), 1410, 2200, sameDay = true) }
        val real = rec(day(7), 2330, 830, source = "sleep.app", staged = true, minutes = 467.0)
        val r = HcSleepGuard.apply(schedule + real)
        assertEquals(467.0, r.minutesByDay.getValue(day(7)), 1e-9)
        // Upstream sums that day to 470 + 467.
        assertTrue(8 in r.keptIndices)
        assertFalse(7 in r.keptIndices)
    }

    @Test fun scheduleNeedsThreePriorRepeats() {
        val schedule = (0..3).map { rec(day(it), 2110, 500) }
        val r = HcSleepGuard.apply(schedule)
        assertEquals(setOf(0, 1, 2), r.keptIndices)
        assertNull(r.minutesByDay[day(3)])
        assertEquals(470.0, r.minutesByDay.getValue(day(2)), 1e-9)
    }

    @Test fun clockToleranceIsTwoMinutesAcrossMidnight() {
        assertTrue(HcSleepGuard.clockClose(23 * 60 + 59, 1))
        assertTrue(HcSleepGuard.clockClose(600, 602))
        assertFalse(HcSleepGuard.clockClose(600, 603))
        val drifting = (0..4).map { rec(day(it), 2300 + it * 5, 700) }
        assertEquals((0..4).toSet(), HcSleepGuard.apply(drifting).keptIndices)
    }

    @Test fun stagedRecordsAreNeverScheduleShaped() {
        val staged = (0..7).map { rec(day(it), 2300, 700, staged = true, minutes = 420.0) }
        val r = HcSleepGuard.apply(staged)
        assertEquals((0..7).toSet(), r.keptIndices)
        assertEquals(420.0, r.minutesByDay.getValue(day(7)), 1e-9)
    }

    @Test fun otherSourceDoesNotCountAsRepeat() {
        val others = (0..6).map { rec(day(it), 2300, 700, source = "a.app") }
        val mine = rec(day(7), 2300, 700, source = "b.app")
        assertFalse(HcSleepGuard.isScheduleShaped(others + mine, 7))
    }

    @Test fun singleRealNightUnchanged() {
        val r = HcSleepGuard.apply(listOf(rec(day(0), 2300, 700, staged = true, minutes = 431.5)))
        assertEquals(431.5, r.minutesByDay.getValue(day(0)), 1e-9)
        assertEquals(setOf(0), r.keptIndices)
    }

    @Test fun maxAcrossSourcesNotSum() {
        val a = rec(day(0), 2300, 700, source = "phone", staged = true, minutes = 400.0)
        val b = rec(day(0), 2310, 650, source = "watch", staged = true, minutes = 410.0)
        assertEquals(410.0, HcSleepGuard.apply(listOf(a, b)).minutesByDay.getValue(day(0)), 1e-9)
    }

    @Test fun sameSourceOverlapCollapsesToUnion() {
        val a = rec(day(0), 2300, 300)               // 240 min
        val b = rec(day(0), 200, 700, sameDay = true) // 300 min, overlaps a by 60
        assertEquals(480.0, HcSleepGuard.apply(listOf(a, b)).minutesByDay.getValue(day(0)), 1e-9)
    }

    @Test fun sameSourceOverlapNeverExceedsTheSum() {
        val a = rec(day(0), 2300, 700, staged = true, minutes = 200.0)
        val b = rec(day(0), 2300, 700, staged = true, minutes = 210.0)
        assertEquals(410.0, HcSleepGuard.apply(listOf(a, b)).minutesByDay.getValue(day(0)), 1e-9)
    }

    @Test fun disjointNapAndNightStillAdd() {
        val night = rec(day(0), 2300, 700, staged = true, minutes = 450.0)
        val nap = rec(day(0), 1400, 1430, sameDay = true)
        assertEquals(480.0, HcSleepGuard.apply(listOf(night, nap)).minutesByDay.getValue(day(0)), 1e-9)
    }

    /** Default path: no hook installed, so the importer sums exactly as upstream. */
    /** The upstream hook stays null by default; the app default (ON since R1b) is pinned in `OptInDefaultsTest`. */
    @Test fun hookDefaultsOff() {
        assertNull(HealthConnectImporter.sleepGuard)
    }
}
