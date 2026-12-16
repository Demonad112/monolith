package io.demonad.monolith.analytics

import com.noop.analytics.Baselines
import com.noop.analytics.ChargeBaselines
import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.StrainScorer
import com.noop.data.DailyMetric
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Y1 (`monolith.lab.ownOnlyChargeBaseline`): Charge baselines from the strap's own nights only.
 *
 * Method: a composition rule, not a new score. An individual HRV baseline must come from one measurement
 * method (Plews et al. 2012, 2013); imported and strap values disagree beyond any agreement band (Bland &
 * Altman 1986). The hook drops the imported seed in [ChargeBaselines.history]; the fold is unchanged.
 *
 * R1b: the app default is ON (`MonolithLab.load`, pinned in `OptInDefaultsTest`). The upstream hook default
 * ([ChargeBaselines.seedFromImport] = true) is unchanged, so the default-case pins below still compare
 * against the upstream (hook-null) path byte for byte.
 */
class OwnOnlyChargeBaselineTest {
    @After fun reset() {
        ChargeBaselines.seedFromImport = true
    }

    private val anchor = "2026-09-30"
    private val hrvCfg = Baselines.hrvCfg

    // Golden fixture: 7 imported nights (one without a value) and 5 own nights, one day covered by both.
    private val imported: List<Pair<String, Double?>> = listOf(
        "2026-09-20" to 61.0, "2026-09-21" to 62.0, "2026-09-22" to 63.0, "2026-09-23" to null,
        "2026-09-24" to 65.0, "2026-09-25" to 66.0, "2026-09-26" to 67.0,
    )
    private val own: List<Pair<String, Double?>> = listOf(
        "2026-09-23" to 35.0, "2026-09-26" to 30.0, "2026-09-28" to 40.0, "2026-09-29" to 42.0,
        "2026-09-30" to 44.0,
    )

    // Handoff fixture: 14 valid own nights (09-17..09-30) and an import that ended before them.
    private val ownFull: List<Pair<String, Double?>> =
        (17..30).map { d -> "2026-09-%02d".format(d) to (40.0 + (d - 17) * 0.5) }
    private val importedOld: List<Pair<String, Double?>> =
        (10..16).map { d -> "2026-09-%02d".format(d) to 70.0 }

    @Test fun defaultSeedCaseIsPinned() {
        assertTrue(ChargeBaselines.seedFromImport)
        val h = ChargeBaselines.history(imported, own, anchor, hrvCfg, 0.0)
        assertEquals(
            listOf(
                "2026-09-20", "2026-09-21", "2026-09-22", "2026-09-23", "2026-09-24", "2026-09-25",
                "2026-09-26", "2026-09-28", "2026-09-29", "2026-09-30",
            ),
            h.dayKeys,
        )
        assertEquals(listOf<Double?>(61.0, 62.0, 63.0, 35.0, 65.0, 66.0, 67.0, 40.0, 42.0, 44.0), h.values)
        assertTrue(h.seededByImport)
        assertEquals(5, h.ownValidNights)
        assertEquals(7, h.importedNights)
        // The explicit `true` and the default are the same call.
        assertEquals(h, ChargeBaselines.history(imported, own, anchor, hrvCfg, 0.0, seedFromImport = true))
    }

    @Test fun defaultHandoffCaseIsPinned() {
        val h = ChargeBaselines.history(importedOld, ownFull, anchor, hrvCfg, 0.0)
        assertEquals(ownFull.map { it.first }, h.dayKeys)
        assertEquals(ownFull.map { it.second }, h.values)
        assertFalse(h.seededByImport)
        assertEquals(14, h.ownValidNights)
        assertEquals(0, h.importedNights)
    }

    @Test fun toggleOffDropsTheSeed() {
        ChargeBaselines.seedFromImport = false
        val h = ChargeBaselines.history(imported, own, anchor, hrvCfg, 0.0)
        assertFalse(h.seededByImport)
        assertEquals(0, h.importedNights)
        assertEquals(5, h.ownValidNights)
        assertEquals(own.map { it.first }, h.dayKeys)
        assertEquals(own.map { it.second }, h.values)
        // Same as no import at all, and as the engine's explicit snapshot argument.
        assertEquals(ChargeBaselines.history(emptyList(), own, anchor, hrvCfg, 0.0), h)
        ChargeBaselines.seedFromImport = true
        assertEquals(h, ChargeBaselines.history(imported, own, anchor, hrvCfg, 0.0, seedFromImport = false))
    }

    @Test fun toggleOffLeavesTheHandoffUnchanged() {
        val on = ChargeBaselines.history(importedOld, ownFull, anchor, hrvCfg, 0.0)
        ChargeBaselines.seedFromImport = false
        assertEquals(on, ChargeBaselines.history(importedOld, ownFull, anchor, hrvCfg, 0.0))
    }

    private fun rows(id: String, src: List<Pair<String, Double?>>) =
        src.map { (day, v) -> DailyMetric(deviceId = id, day = day, avgHrv = v, restingHr = v?.toInt()) }

    @Test fun resolveFollowsTheFlag() {
        val imp = rows("my-whoop", imported)
        val mine = rows("my-whoop-noop", own)
        val seeded = ChargeBaselines.resolve(imp, mine, anchor, 0.0, 0.0)
        assertTrue(seeded.hrvHistory.seededByImport)
        assertTrue(seeded.restingHRHistory.seededByImport)

        ChargeBaselines.seedFromImport = false
        val ownOnly = ChargeBaselines.resolve(imp, mine, anchor, 0.0, 0.0)
        assertEquals(ChargeBaselines.resolve(emptyList(), mine, anchor, 0.0, 0.0), ownOnly)
        assertFalse(ownOnly.hrvHistory.seededByImport)
        assertEquals(0, ownOnly.hrvHistory.importedNights)
        assertEquals(0, ownOnly.restingHRHistory.importedNights)
        assertEquals(5, ownOnly.hrv.nValid)
        assertNotEquals(seeded.hrv.baseline, ownOnly.hrv.baseline)
    }

    @Test fun toggleOffUnderFourOwnNightsIsBuilding() {
        ChargeBaselines.seedFromImport = false
        val r = ChargeBaselines.resolve(rows("my-whoop", imported), rows("my-whoop-noop", own.take(3)), anchor, 0.0, 0.0)
        assertEquals(3, r.hrv.nValid)
        assertFalse(r.hrv.usable)
    }

    @Test fun allOffSnapshotKeyIsUnchanged() {
        val off = HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS)
        assertFalse(off.ownOnlyCharge)
        assertEquals(HrvAnalyzer.NightlyHrvMode(false, null), off)
        assertEquals("whole", off.cacheKey)
        assertEquals("fp|nightly-hrv-v2:whole", off.watermark("fp"))
        assertEquals("deep", HrvAnalyzer.NightlyHrvMode.current(true, StrainScorer.Method.EDWARDS).cacheKey)
    }

    @Test fun flippingTheToggleMovesTheSnapshot() {
        ChargeBaselines.seedFromImport = false
        val on = HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS)
        assertTrue(on.ownOnlyCharge)
        assertEquals("whole+ownbase", on.cacheKey)
        assertNotEquals(HrvAnalyzer.NightlyHrvMode(false, null).watermark("fp"), on.watermark("fp"))
        assertEquals("deep+ownbase", HrvAnalyzer.NightlyHrvMode(true, null, ownOnlyCharge = true).cacheKey)
    }
}
