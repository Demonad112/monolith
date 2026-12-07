package io.demonad.monolith.load

import com.noop.data.WorkoutRow
import com.noop.ingest.LiftingImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HypertrophyLoadTest {
    private val day = 86_400L
    private val now = 1_765_000_000L

    private fun session(daysAgo: Int, kg: Double, minutes: Int = 60, title: String? = "Push"): WorkoutRow {
        val start = now - daysAgo * day
        val s = LiftingImporter.Session(start, start + minutes * 60L, kg, 18, 5, 120, 100.0, title)
        return WorkoutRow(
            deviceId = LiftingImporter.SOURCE_ID, startTs = start, endTs = s.endTs, sport = LiftingImporter.SPORT,
            source = "hevy", durationS = s.durationS, notes = s.volumeLoadNote(),
        )
    }

    @Test fun parsesTheImportersOwnNote() {
        for (kg in listOf(950.0, 12_400.0, 1_234_567.0)) {
            val note = LiftingImporter.Session(0, 3600, kg, 10, 3, 80, null, null).volumeLoadNote()
            assertEquals(note, kg, HypertrophyLoad.volumeFromNote(note)!!, 0.0)
        }
        assertNull(HypertrophyLoad.volumeFromNote("Strength · 0 sets"))
        assertNull(HypertrophyLoad.volumeFromNote(null))
    }

    @Test fun weekAgainstPriorWeeklyMean() {
        val rows = listOf(
            session(1, 10_000.0), session(3, 12_000.0, minutes = 75),          // this week: 22,000 kg
            session(10, 8_000.0), session(17, 8_000.0), session(24, 8_000.0), session(31, 8_000.0), // prior 28 d
            session(40, 99_000.0),                                              // outside the window
            WorkoutRow("my-whoop", now - day, now - day + 1800, "Running", "whoop", strain = 40.0),
        )
        val r = HypertrophyLoad.reading(rows, now)
        assertEquals(2, r.sessions7)
        assertEquals(22_000.0, r.volume7Kg, 0.0)
        assertEquals(135.0, r.minutes7, 1e-9)
        assertEquals(8_000.0, r.priorWeeklyAvgKg!!, 0.0)
        assertEquals(2.75, r.ratio!!, 1e-12)
    }

    @Test fun noPriorMeansNoRatio() {
        val r = HypertrophyLoad.reading(listOf(session(2, 5_000.0)), now)
        assertNull(r.priorWeeklyAvgKg)
        assertNull(r.ratio)
    }
}
