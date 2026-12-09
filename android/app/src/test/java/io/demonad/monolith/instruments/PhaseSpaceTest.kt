package io.demonad.monolith.instruments

import com.noop.analytics.ReadinessEngine
import com.noop.data.DailyMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.sin

class PhaseSpaceTest {
    private val start = LocalDate.parse("2026-10-01")

    /** 60 days: HRV oscillates and dips hard near the end, strain ramps up over the last two weeks. */
    private fun fixture(): List<DailyMetric> = (0 until 60).map { i ->
        val hrv = 55.0 + 9.0 * sin(i / 3.0) - (if (i in 52..55) 22.0 else 0.0)
        val strain = 40.0 + 6.0 * sin(i / 2.0) + (if (i >= 46) (i - 45) * 3.0 else 0.0)
        DailyMetric(
            deviceId = "w", day = start.plusDays(i.toLong()).toString(),
            avgHrv = hrv, restingHr = 52, recovery = 50.0 + i % 40, strain = strain,
        )
    }

    private fun flagFor(z: Double) = when {
        z >= 0.5 -> ReadinessEngine.Flag.GOOD
        z >= -0.5 -> ReadinessEngine.Flag.NEUTRAL
        z >= -1.0 -> ReadinessEngine.Flag.WATCH
        else -> ReadinessEngine.Flag.BAD
    }

    @Test
    fun `HRV z agrees with the Readiness engine's HRV flag on every day`() {
        val days = fixture()
        var compared = 0
        val flagsSeen = mutableSetOf<ReadinessEngine.Flag>()
        for (row in days) {
            val engineFlag = ReadinessEngine.evaluate(days, today = row.day).signals.firstOrNull { it.key == "hrv" }?.flag
            val z = PhaseSpace.hrvZ(days, row.day)
            if (engineFlag == null) {
                assertNull(row.day, z)
            } else {
                assertNotNull(row.day, z)
                assertEquals(row.day, engineFlag, flagFor(z!!))
                flagsSeen += engineFlag
                compared++
            }
        }
        assertTrue("compared $compared days", compared >= 50)
        // The fixture must exercise more than one band, or agreement proves little.
        assertTrue("flags seen: $flagsSeen", flagsSeen.size >= 3)
    }

    @Test
    fun `ACWR on the reading is the Readiness engine's ACWR`() {
        val days = fixture()
        val day = days.last().day
        val r = PhaseSpace.reading(days, day)
        assertEquals(ReadinessEngine.evaluate(days, today = day).acwr!!, r.acwr!!, 0.0)
        assertEquals(PhaseSpace.TRAJECTORY_DAYS, r.trajectory.size)
        assertEquals(day, r.trajectory.last().day)
        assertEquals(r.acwr!!, r.trajectory.last().acwr, 0.0)
        assertEquals(r.hrvZ!!, r.trajectory.last().hrvZ, 0.0)
    }

    @Test
    fun `each trajectory point carries its own day's ACWR, not today's`() {
        // Strain ramps over the last two weeks, so the ratio moves day to day. Evaluating a past day on
        // the full list would hand every point the newest rows' ratio.
        val days = fixture()
        val r = PhaseSpace.reading(days, days.last().day)
        for (p in r.trajectory) {
            val asOf = ReadinessEngine.evaluate(days.filter { it.day <= p.day }, today = p.day).acwr!!
            assertEquals(p.day, asOf, p.acwr, 0.0)
        }
        assertTrue("trajectory must move with the ramp", r.trajectory.map { it.acwr }.distinct().size > 1)
        // A past day's reading matches the engine as of that day, not today.
        val past = days[days.size - 8].day
        val pastReading = PhaseSpace.reading(days, past)
        assertEquals(ReadinessEngine.evaluate(days.filter { it.day <= past }, today = past).acwr!!, pastReading.acwr!!, 0.0)
        // The engine itself is as-of: handing it the full list gives the same past-day ratio (this used to
        // differ, which is why a MONOLITH-side truncation existed). It still differs from today's ratio.
        assertEquals(ReadinessEngine.evaluate(days, today = past).acwr!!, pastReading.acwr!!, 0.0)
        assertTrue(pastReading.acwr != r.acwr)
    }

    @Test
    fun `too little history is calibrating, not a guess`() {
        val days = fixture().take(5)
        val r = PhaseSpace.reading(days, days.last().day)
        assertNull(r.acwr)
        assertNull(r.hrvZ)
        assertTrue(r.trajectory.isEmpty())
        assertEquals(PhaseState.CALIBRATING, r.state(TrainingPhase.HYPERTROPHY))
    }

    @Test
    fun `classify uses upstream cut-offs plus the phase ceiling`() {
        val ok = ReadinessEngine.Level.BALANCED
        assertEquals(PhaseState.PRIMED, PhaseSpace.classify(1.2, 0.3, ok, TrainingPhase.HYPERTROPHY))
        assertEquals(PhaseState.BURNOUT, PhaseSpace.classify(1.2, 0.3, ok, TrainingPhase.STAGE))
        assertEquals(PhaseState.SUPERCOMP, PhaseSpace.classify(0.8, 0.3, ok, TrainingPhase.HYPERTROPHY))
        assertEquals(PhaseState.DETRAIN, PhaseSpace.classify(1.0, -0.6, ok, TrainingPhase.HYPERTROPHY))
        assertEquals(PhaseState.BURNOUT, PhaseSpace.classify(1.0, -1.01, ok, TrainingPhase.HYPERTROPHY))
        assertEquals(PhaseState.BURNOUT, PhaseSpace.classify(1.0, 0.5, ReadinessEngine.Level.RUNDOWN, TrainingPhase.HYPERTROPHY))
        assertEquals(TrainingPhase.HYPERTROPHY, TrainingPhase.fromStorage("bogus"))
    }
}
