// Kept free of imports on purpose: this file compiles on its own with `swiftc`, which is how the
// Kotlin twin (`com.noop.analytics.ReadinessLoadWindow`) is checked byte-for-byte against it.

/// The training-load half of `ReadinessEngine.evaluate`: acute (7-day) vs chronic (28-day) strain and
/// Foster monotony, read AS OF one day.
///
/// Only rows dated on or before `through` count. Before this helper the engine took the last 7 / 28
/// strain values of the whole history, so evaluating a past day pulled in the strain of the days after
/// it. HRV, resting-HR and respiratory baselines were never affected: they already read only the rows
/// strictly before the evaluated day.
public enum ReadinessLoadWindow {

    public struct Result: Sendable, Equatable {
        /// Mean of the last `acuteWindow` strain values (nil below `minChronic` values).
        public let acute: Double?
        /// Mean of the last `chronicWindow` strain values (nil below `minChronic` values).
        public let chronic: Double?
        /// `acute / chronic` (nil when either is nil or `chronic` is not positive).
        public let acwr: Double?
        /// Foster monotony (mean / sample SD) of the last `acuteWindow` values (nil when the SD is 0).
        public let monotony: Double?
        public init(acute: Double?, chronic: Double?, acwr: Double?, monotony: Double?) {
            self.acute = acute; self.chronic = chronic; self.acwr = acwr; self.monotony = monotony
        }
    }

    public static let acuteWindow = 7
    public static let chronicWindow = 28
    /// Strain values needed before any load figure is reported.
    public static let minChronic = 14

    /// `days` must be ascending by day (YYYY-MM-DD). A nil strain is skipped, not read as zero, so the
    /// windows count strain VALUES, not calendar days; that matches the engine before this fix.
    /// `through` need not be present in `days`.
    public static func evaluate(days: [(day: String, strain: Double?)], through: String) -> Result {
        let series = days.filter { $0.day <= through }.compactMap { $0.strain }
        guard series.count >= minChronic,
              let acute = mean(Array(series.suffix(acuteWindow))),
              let chronic = mean(Array(series.suffix(chronicWindow))) else {
            return Result(acute: nil, chronic: nil, acwr: nil, monotony: nil)
        }
        let acwr: Double? = chronic > 0 ? acute / chronic : nil
        let week = Array(series.suffix(acuteWindow))
        var monotony: Double? = nil
        if week.count >= 4, let sd = sampleSD(week), sd > 0, let m = mean(week) {
            monotony = m / sd
        }
        return Result(acute: acute, chronic: chronic, acwr: acwr, monotony: monotony)
    }

    // Same arithmetic, in the same order, as `ReadinessEngine.mean` / `sampleSD`.
    private static func mean(_ xs: [Double]) -> Double? {
        xs.isEmpty ? nil : xs.reduce(0, +) / Double(xs.count)
    }

    private static func sampleSD(_ xs: [Double]) -> Double? {
        guard xs.count >= 2, let m = mean(xs) else { return nil }
        let ss = xs.reduce(0) { $0 + ($1 - m) * ($1 - m) }
        return (ss / Double(xs.count - 1)).squareRoot()
    }
}
