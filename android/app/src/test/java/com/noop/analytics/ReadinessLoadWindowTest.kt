package com.noop.analytics

import com.noop.data.DailyMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Pins [ReadinessLoadWindow] to its Swift twin by oracle, and [ReadinessEngine.evaluate] to as-of
 * semantics.
 *
 * [SWIFT_ORACLE] is the verbatim stdout of the Swift twin compiled standalone:
 * `swiftc -O ReadinessLoadWindow.swift main.swift -o t -lm && ./t` (`-lm` on Linux only), where
 * `main.swift` builds the same cases as [cases] below and prints each double's IEEE-754 bit pattern.
 * Regenerate it from the Swift side; never edit the literal by hand. The Swift test
 * `ReadinessLoadWindowTests` holds the same cases from the other direction.
 */
class ReadinessLoadWindowTest {

    private fun pad2(n: Int) = if (n < 10) "0$n" else "$n"

    /** Index i -> 2026-MM-DD with 28-day months, so day strings sort in index order. */
    private fun day(i: Int) = "2026-${pad2(1 + i / 28)}-${pad2(1 + i % 28)}"

    private fun varied(i: Int): Double? = ((i * 37 + 11) % 190 + 10).toDouble() / 10.0

    private fun rows(
        n: Int,
        start: Int = 0,
        skip: (Int) -> Boolean = { false },
        strain: (Int) -> Double? = ::varied,
    ): List<Pair<String, Double?>> = (start until start + n).filterNot(skip).map { day(it) to strain(it) }

    private fun hex(d: Double?): String = if (d == null) "null" else java.lang.Long.toHexString(d.toRawBits())

    private val cases: List<Triple<String, List<Pair<String, Double?>>, String>> get() = listOf(
        Triple("c01_30rows_through_last", rows(30), day(29)),
        Triple("c02_10rows_after_today", rows(40), day(29)),
        Triple("c03_past_day_mid_history", rows(60), day(20)),
        Triple("c04_fewer_than_7", rows(5), day(4)),
        Triple("c05_exactly_7", rows(7), day(6)),
        Triple("c06_13_below_min_chronic", rows(13), day(12)),
        Triple("c07_exactly_14", rows(14), day(13)),
        Triple("c08_20_chronic_short_of_28", rows(20), day(19)),
        Triple("c09_after_today_would_tip_min", rows(20), day(12)),
        Triple("c10_gaps_every_third_day", rows(45, skip = { it % 3 == 1 }), day(40)),
        Triple("c11_nil_strain_every_fourth", rows(45, strain = { if (it % 4 == 0) null else varied(it) }), day(38)),
        Triple("c12_today_missing_between_rows", rows(40, skip = { it == 25 }), day(25)),
        Triple("c13_today_missing_after_all", rows(30), day(35)),
        Triple("c14_today_before_all_rows", rows(30, start = 5), day(2)),
        Triple("c15_all_zero_strain", rows(30, strain = { 0.0 }), day(29)),
        Triple("c16_constant_strain", rows(30, strain = { 10.0 }), day(29)),
        Triple("c17_spike_last_week", rows(35, strain = { if (it >= 28) 18.0 else 8.0 }), day(34)),
        Triple("c18_spike_after_today", rows(35, strain = { if (it >= 28) 18.0 else 8.0 }), day(27)),
        Triple("c19_empty", emptyList(), day(0)),
    )

    @Test fun matchesTheSwiftTwinBitForBit() {
        val actual = cases.joinToString("\n") { (name, ds, through) ->
            val r = ReadinessLoadWindow.evaluate(ds, through)
            "$name acute=${hex(r.acute)} chronic=${hex(r.chronic)} acwr=${hex(r.acwr)} monotony=${hex(r.monotony)}"
        }
        assertEquals(SWIFT_ORACLE, actual)
    }

    private fun metric(i: Int, strain: Double?) = DailyMetric(
        deviceId = "test",
        day = day(i),
        restingHr = if (i % 2 == 0) 54 else 50,
        avgHrv = if (i % 3 == 0) 64.0 else 58.0,
        strain = strain,
        respRateBpm = if (i % 2 == 0) 14.5 else 13.5,
    )

    @Test fun engineEvaluatesAPastDayAsOfThatDay() {
        // 28 easy days, then a hard week. Day 27 must read its own load, not the hard week after it.
        val all = (0 until 35).map { metric(it, if (it >= 28) 18.0 else 8.0) }
        val past = day(27)
        val asOf = ReadinessEngine.evaluate(all, today = past)
        val truncated = ReadinessEngine.evaluate(all.filter { it.day <= past }, today = past)
        // Every field (signals, HRV/RHR/resp evidence, confidence), not only ACWR.
        assertEquals(truncated, asOf)
        assertEquals(1.0, asOf.acwr!!, 0.0)
        // The newest day still reads the spike.
        val newest = ReadinessEngine.evaluate(all, today = day(34))
        assertNotEquals(asOf.acwr, newest.acwr)
        assertEquals(18.0 / (7 * 18.0 + 21 * 8.0) * 28, newest.acwr!!, 1e-12)
    }

    @Test fun engineLoadEvidenceIsTheHelpersResult() {
        val all = (0 until 60).map { metric(it, varied(it)) }
        for (t in listOf(13, 20, 33, 59)) {
            val r = ReadinessEngine.evaluate(all, today = day(t))
            val w = ReadinessLoadWindow.evaluate(all.map { it.day to it.strain }, day(t))
            assertEquals(w.acwr, r.acwr)
            assertEquals(w.monotony, r.monotony)
            val ev = r.signals.firstOrNull { it.key == "acwr" }?.evidence as? ReadinessEngine.Evidence.TrainingLoad
            assertEquals(w.acute, ev?.acute)
            assertEquals(w.chronic, ev?.chronic)
        }
    }

    private companion object {
        val SWIFT_ORACLE = """
c01_30rows_through_last acute=4026e2be2be2be2d chronic=40252f8af8af8af8 acwr=3ff148ac9f80f30f monotony=4001ce7a16b0fb18
c02_10rows_after_today acute=4026e2be2be2be2d chronic=40252f8af8af8af8 acwr=3ff148ac9f80f30f monotony=4001ce7a16b0fb18
c03_past_day_mid_history acute=402adb6db6db6db7 chronic=40244b94b94b94b9 acwr=3ff52c54178bb67b monotony=4002cb6078e710f8
c04_fewer_than_7 acute=null chronic=null acwr=null monotony=null
c05_exactly_7 acute=null chronic=null acwr=null monotony=null
c06_13_below_min_chronic acute=null chronic=null acwr=null monotony=null
c07_exactly_14 acute=40227c57c57c57c5 chronic=402103a83a83a83a acwr=3ff1623ae521bf16 monotony=3ffcc42198ac219f
c08_20_chronic_short_of_28 acute=4028e2be2be2be2d chronic=4023666666666666 acwr=3ff486388dc2ec06 monotony=40035cd87e4eab68
c09_after_today_would_tip_min acute=null chronic=null acwr=null monotony=null
c10_gaps_every_third_day acute=40263a83a83a83a8 chronic=4024cccccccccccc acwr=3ff1195195195196 monotony=3ffef68fb809e5fd
c11_nil_strain_every_fourth acute=40265f15f15f15f1 chronic=40248ea0ea0ea0ea acwr=3ff1697ed7f8e24a monotony=3fff41cc9d680576
c12_today_missing_between_rows acute=4027e2be2be2be2d chronic=40240a3d70a3d70a acwr=3ff31207bcd7c75c monotony=400295a94a7fd340
c13_today_missing_after_all acute=4026e2be2be2be2d chronic=40252f8af8af8af8 acwr=3ff148ac9f80f30f monotony=4001ce7a16b0fb18
c14_today_before_all_rows acute=null chronic=null acwr=null monotony=null
c15_all_zero_strain acute=0 chronic=0 acwr=null monotony=null
c16_constant_strain acute=4024000000000000 chronic=4024000000000000 acwr=3ff0000000000000 monotony=null
c17_spike_last_week acute=4032000000000000 chronic=4025000000000000 acwr=3ffb6db6db6db6db monotony=null
c18_spike_after_today acute=4020000000000000 chronic=4020000000000000 acwr=3ff0000000000000 monotony=null
c19_empty acute=null chronic=null acwr=null monotony=null
        """.trimIndent().trimEnd()
    }
}
