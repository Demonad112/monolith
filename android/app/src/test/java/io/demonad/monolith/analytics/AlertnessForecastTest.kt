package io.demonad.monolith.analytics

import io.demonad.monolith.analytics.AlertnessForecast.Episode
import io.demonad.monolith.trace.MetricEnvelope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class AlertnessForecastTest {
    private val zone = ZoneOffset.UTC
    private val day0 = 1_767_225_600L // 2026-01-01T00:00Z

    private fun nights(startHour: Int, hours: Int, n: Int) =
        (0 until n).map { d -> Episode(day0 + d * 86_400L + startHour * 3600L, day0 + d * 86_400L + (startHour + hours) * 3600L) }

    private fun hourOf(t: Long) = Instant.ofEpochSecond(t).atZone(zone).hour

    @Test fun equationsMatchThePublishedConstants() {
        assertEquals(2.5, AlertnessForecast.c(16.8), 1e-9)
        assertEquals(-2.5, AlertnessForecast.c(4.8), 1e-9)
        assertEquals(-5.72, AlertnessForecast.w(0.0), 1e-9)
        assertEquals(2.4 + 5.56 * Math.exp(-0.0353), AlertnessForecast.sAwake(7.96, 1.0), 1e-9)
        assertEquals(14.3 - 6.34 * Math.exp(-0.381), AlertnessForecast.sAsleep(7.96, 1.0), 1e-9)
    }

    @Test fun abstainsWhenANightIsMissing() {
        val past = nights(23, 8, 4).filterIndexed { i, _ -> i != 2 } // drop one night
        val now = day0 + 4 * 86_400L + 8 * 3600L
        val env = AlertnessForecast.forecast(past, emptyList(), now, zone)
        assertTrue(env is MetricEnvelope.Abstain)
        assertEquals("missing_nights:have=2,need=3", (env as MetricEnvelope.Abstain).reason.wire)
    }

    @Test fun nightShiftTroughFallsInTheEarlyMorning() {
        // Days asleep 08:00-16:00; awake through the night shift.
        val past = nights(8, 8, 4)
        val now = day0 + 3 * 86_400L + 17 * 3600L
        val planned = listOf(AlertnessForecast.nextPlanned(now, zone, 8.0, 8.0))
        val v = AlertnessForecast.forecast(past, planned, now, zone) as MetricEnvelope.Value
        assertTrue(hourOf(v.value.minAtSec) in 4..7)
        assertTrue(v.value.windowStartSec <= v.value.minAtSec && v.value.minAtSec <= v.value.windowEndSec)
        assertTrue(v.value.windowEndSec <= planned[0].startSec)
    }

    @Test fun movingTheScheduleMovesTheTrough() {
        val day = AlertnessForecast.forecast(nights(23, 8, 4), emptyList(), day0 + 3 * 86_400L + 8 * 3600L, zone) as MetricEnvelope.Value
        val night = AlertnessForecast.forecast(nights(8, 8, 4), emptyList(), day0 + 3 * 86_400L + 17 * 3600L, zone) as MetricEnvelope.Value
        assertTrue(hourOf(day.value.minAtSec) != hourOf(night.value.minAtSec))
        assertTrue(night.value.minScore < day.value.minScore)
    }

    @Test fun nextPlannedIsStrictlyAfterNow() {
        val now = day0 + 8 * 3600L
        assertEquals(day0 + 86_400L + 8 * 3600L, AlertnessForecast.nextPlanned(now, zone, 8.0, 8.0).startSec)
        assertEquals(day0 + 23 * 3600L, AlertnessForecast.nextPlanned(now, zone, 23.0, 7.5).startSec)
    }
}
