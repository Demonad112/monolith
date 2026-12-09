import XCTest
@testable import StrandAnalytics
import WhoopStore

/// The Swift side of the ReadinessLoadWindow oracle. `expected` is the stdout the Kotlin test
/// `ReadinessLoadWindowTest.SWIFT_ORACLE` pins, so a change to either twin fails on its own platform
/// rather than only on the other one. Cases and output format match that test line for line.
final class ReadinessLoadWindowTests: XCTestCase {

    private func pad2(_ n: Int) -> String { n < 10 ? "0\(n)" : "\(n)" }
    /// Index i -> 2026-MM-DD with 28-day months, so day strings sort in index order.
    private func day(_ i: Int) -> String { "2026-\(pad2(1 + i / 28))-\(pad2(1 + i % 28))" }
    private static func varied(_ i: Int) -> Double? { Double((i * 37 + 11) % 190 + 10) / 10.0 }

    private func rows(_ n: Int, start: Int = 0, skip: (Int) -> Bool = { _ in false },
                      strain: (Int) -> Double? = varied) -> [(day: String, strain: Double?)] {
        var out: [(day: String, strain: Double?)] = []
        for i in start..<(start + n) where !skip(i) { out.append((day(i), strain(i))) }
        return out
    }

    private func hex(_ d: Double?) -> String {
        guard let d else { return "null" }
        return String(d.bitPattern, radix: 16)
    }

    func testMatchesTheOracleBitForBit() {
        let varied = Self.varied
        let cases: [(String, [(day: String, strain: Double?)], String)] = [
            ("c01_30rows_through_last", rows(30), day(29)),
            ("c02_10rows_after_today", rows(40), day(29)),
            ("c03_past_day_mid_history", rows(60), day(20)),
            ("c04_fewer_than_7", rows(5), day(4)),
            ("c05_exactly_7", rows(7), day(6)),
            ("c06_13_below_min_chronic", rows(13), day(12)),
            ("c07_exactly_14", rows(14), day(13)),
            ("c08_20_chronic_short_of_28", rows(20), day(19)),
            ("c09_after_today_would_tip_min", rows(20), day(12)),
            ("c10_gaps_every_third_day", rows(45, skip: { $0 % 3 == 1 }), day(40)),
            ("c11_nil_strain_every_fourth", rows(45, strain: { $0 % 4 == 0 ? nil : varied($0) }), day(38)),
            ("c12_today_missing_between_rows", rows(40, skip: { $0 == 25 }), day(25)),
            ("c13_today_missing_after_all", rows(30), day(35)),
            ("c14_today_before_all_rows", rows(30, start: 5), day(2)),
            ("c15_all_zero_strain", rows(30, strain: { _ in 0.0 }), day(29)),
            ("c16_constant_strain", rows(30, strain: { _ in 10.0 }), day(29)),
            ("c17_spike_last_week", rows(35, strain: { $0 >= 28 ? 18.0 : 8.0 }), day(34)),
            ("c18_spike_after_today", rows(35, strain: { $0 >= 28 ? 18.0 : 8.0 }), day(27)),
            ("c19_empty", [], day(0)),
        ]
        let actual = cases.map { name, ds, through -> String in
            let r = ReadinessLoadWindow.evaluate(days: ds, through: through)
            return "\(name) acute=\(hex(r.acute)) chronic=\(hex(r.chronic)) acwr=\(hex(r.acwr)) monotony=\(hex(r.monotony))"
        }.joined(separator: "\n")
        XCTAssertEqual(actual, Self.expected)
    }

    private func metric(_ i: Int, strain: Double?) -> DailyMetric {
        DailyMetric(day: day(i), totalSleepMin: nil, efficiency: nil,
                    deepMin: nil, remMin: nil, lightMin: nil, disturbances: nil,
                    restingHr: i % 2 == 0 ? 54 : 50, avgHrv: i % 3 == 0 ? 64 : 58,
                    recovery: nil, strain: strain, exerciseCount: nil,
                    spo2Pct: nil, skinTempDevC: nil, respRateBpm: i % 2 == 0 ? 14.5 : 13.5)
    }

    func testEngineEvaluatesAPastDayAsOfThatDay() {
        // 28 easy days, then a hard week. Day 27 must read its own load, not the hard week after it.
        let all = (0..<35).map { metric($0, strain: $0 >= 28 ? 18.0 : 8.0) }
        let past = day(27)
        let asOf = ReadinessEngine.evaluate(days: all, today: past)
        let truncated = ReadinessEngine.evaluate(days: all.filter { $0.day <= past }, today: past)
        // Every field (signals, HRV/RHR/resp evidence, confidence), not only ACWR.
        XCTAssertEqual(asOf, truncated)
        XCTAssertEqual(asOf.acwr, 1.0)
        let newest = ReadinessEngine.evaluate(days: all, today: day(34))
        XCTAssertNotEqual(asOf.acwr, newest.acwr)
        XCTAssertEqual(newest.acwr ?? 0, 18.0 / (7 * 18.0 + 21 * 8.0) * 28, accuracy: 1e-12)
    }

    func testEngineLoadEvidenceIsTheHelpersResult() {
        let all = (0..<60).map { metric($0, strain: Self.varied($0)) }
        for t in [13, 20, 33, 59] {
            let r = ReadinessEngine.evaluate(days: all, today: day(t))
            let w = ReadinessLoadWindow.evaluate(days: all.map { ($0.day, $0.strain) }, through: day(t))
            XCTAssertEqual(r.acwr, w.acwr)
            XCTAssertEqual(r.monotony, w.monotony)
            guard case let .trainingLoad(acute, chronic)? = r.signals.first(where: { $0.key == "acwr" })?.evidenceData
            else { return XCTFail("no acwr signal on day \(t)") }
            XCTAssertEqual(acute, w.acute)
            XCTAssertEqual(chronic, w.chronic)
        }
    }

    private static let expected = """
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
"""
}
