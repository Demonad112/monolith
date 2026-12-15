package io.demonad.monolith.ui

import com.noop.data.DailyMetric
import com.noop.ui.CaloriesResolver
import com.noop.ui.CaloriesResolver.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Q1: readout fixes found on-device (calories source, last night's vitals, abstain text). */
class TodayReadoutsTest {

    @Test fun caloriesPreferImportedThenFallBackToTheStrapEstimate() {
        val merged = CaloriesResolver.merge(
            onDevice = mapOf("2026-12-06" to 410.0, "2026-12-07" to 380.0),
            imported = listOf(
                Source.APPLE_HEALTH to listOf("2026-12-05" to 90.0),
                Source.HEALTH_CONNECT to listOf("2026-12-06" to 143.0, "2026-12-05" to 99.0, "2026-12-07" to 0.0),
            ),
        )
        assertEquals(CaloriesResolver.Reading(143.0, Source.HEALTH_CONNECT), merged["2026-12-06"])
        // Apple Health is first in priority; Health Connect's later value for the same day does not replace it.
        assertEquals(CaloriesResolver.Reading(90.0, Source.APPLE_HEALTH), merged["2026-12-05"])
        // A zero import is "not covered" (#616), so the strap estimate fills the day.
        assertEquals(CaloriesResolver.Reading(380.0, Source.STRAP_ESTIMATE), merged["2026-12-07"])
        assertNull(merged["2026-12-08"])
    }

    @Test fun caloriesFirstPositiveImportedRowWinsWithinOneSource() {
        val merged = CaloriesResolver.merge(emptyMap(), listOf(
            Source.HEALTH_CONNECT to listOf("2026-12-06" to null, "2026-12-06" to 143.0, "2026-12-06" to 200.0),
        ))
        assertEquals(143.0, merged.getValue("2026-12-06").kcal, 0.0)
    }

    private fun row(day: String, hrv: Double? = null, rhr: Int? = null, skin: Double? = null, kcal: Double? = null) =
        DailyMetric(deviceId = "my-whoop", day = day, avgHrv = hrv, restingHr = rhr, skinTempDevC = skin, activeKcalEst = kcal)

    @Test fun latestNightSkipsTodaysUnscoredRow() {
        val days = listOf(
            row("2026-12-15", kcal = 28.0), // synced steps/calories, night not scored yet
            row("2026-12-14", hrv = 72.0, rhr = 47),
            row("2026-12-13", hrv = 70.0, rhr = 48),
        ).shuffled()
        assertEquals("2026-12-14", MonolithReadouts.latestNight(days)?.day)
    }

    @Test fun latestNightIgnoresAnAbsoluteSkinTempAndFallsBackToTheNewestRow() {
        // 33.5 C is an absolute wrist temperature (#1636), not a deviation, so it does not make a night.
        val days = listOf(row("2026-12-15", skin = 33.5), row("2026-12-14", kcal = 10.0))
        assertEquals("2026-12-15", MonolithReadouts.latestNight(days)?.day)
        assertNull(MonolithReadouts.latestNight(emptyList()))
    }

    /** Every abstain code written in MONOLITH sources has plain-language text. */
    @Test fun everyAbstainCodeInSourceHasText() {
        val root = listOf(File("src/main/java/io/demonad/monolith"), File("app/src/main/java/io/demonad/monolith"))
            .first { it.isDirectory }
        val code = Regex("""AbstainReason\("([a-z][a-z0-9_]*)"""")
        val codes = root.walk().filter { it.extension == "kt" }
            .flatMap { f -> code.findAll(f.readText()).map { it.groupValues[1] } }
            .toSortedSet()
        codes += listOf("need_baseline", "jitter_rejected", "off_wrist", "stale_stream", "missing_hr_or_accel", "thin_coverage", "warmup")
        assertTrue("found ${codes.size} codes", codes.size >= 15)
        val missing = codes.filter { AbstainText.res(it) == null }
        assertTrue("abstain codes without text: $missing", missing.isEmpty())
        assertNotNull(AbstainText.res("thin_coverage"))
        assertNull(AbstainText.res("some_future_code"))
    }
}
