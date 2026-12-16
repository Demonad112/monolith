package io.demonad.monolith.ingest

import com.noop.ingest.HealthConnectImporter

/**
 * Y5 Lab `monolith.lab.hcSleepGuard` (default off): Health Connect sleep totals without double counting.
 *
 * Upstream sums every SleepSessionRecord on the wake day, so a stage-less bedtime-schedule record plus the
 * real night doubles the total (2026-12-15 backup: a 470 min schedule every day, Dec 3 ~934 min). Rule:
 * 1. Drop schedule-shaped records: no stages, and the same source wrote a stage-less record with the same
 *    local clock start and end (each within [CLOCK_TOLERANCE_MIN], across midnight) on at least
 *    [SCHEDULE_MIN_REPEATS] of the [SCHEDULE_LOOKBACK_DAYS] prior wake days. Their session rows go too.
 * 2. Per day and source: overlapping records collapse to min(union span, sum of their minutes); disjoint
 *    records still add (a nap plus a night).
 * 3. Per day: the max across sources (the #589 rule for steps and calories).
 * A day whose records are all dropped has no sleep total.
 */
object HcSleepGuard {
    const val CLOCK_TOLERANCE_MIN = 2
    const val SCHEDULE_MIN_REPEATS = 3
    const val SCHEDULE_LOOKBACK_DAYS = 7L

    data class Result(
        /** Guarded minutes per wake day; a day absent here has no sleep total. */
        val minutesByDay: Map<String, Double>,
        /** Indices into the input of the records whose session rows are kept. */
        val keptIndices: Set<Int>,
    )

    fun apply(records: List<HealthConnectImporter.HcSleepRecord>): Result {
        val kept = records.indices.filterNot { isScheduleShaped(records, it) }.toSet()
        val minutes = HashMap<String, Double>()
        kept.map { it to records[it] }.groupBy { it.second.day }.forEach { (day, rows) ->
            val best = rows.groupBy { it.second.source }.values.maxOf { sourceMinutes(it.map { r -> r.second }) }
            minutes[day] = best
        }
        return Result(minutes, kept)
    }

    internal fun isScheduleShaped(records: List<HealthConnectImporter.HcSleepRecord>, i: Int): Boolean {
        val r = records[i]
        if (r.staged) return false
        val day = java.time.LocalDate.parse(r.day)
        val window = (1..SCHEDULE_LOOKBACK_DAYS).map { day.minusDays(it).toString() }.toSet()
        val repeatDays = records.asSequence()
            .filter { it.source == r.source && !it.staged && it.day in window }
            .filter { clockClose(it.localStartMin, r.localStartMin) && clockClose(it.localEndMin, r.localEndMin) }
            .map { it.day }
            .toSet()
        return repeatDays.size >= SCHEDULE_MIN_REPEATS
    }

    internal fun clockClose(a: Int, b: Int): Boolean {
        val d = Math.floorMod(a - b, MIN_PER_DAY)
        return minOf(d, MIN_PER_DAY - d) <= CLOCK_TOLERANCE_MIN
    }

    /** Overlapping records collapse to min(union span, sum of minutes); disjoint clusters add. */
    internal fun sourceMinutes(rows: List<HealthConnectImporter.HcSleepRecord>): Double {
        var total = 0.0
        var clusterEnd = Long.MIN_VALUE
        var clusterStart = 0L
        var clusterSum = 0.0
        fun close() {
            if (clusterEnd != Long.MIN_VALUE) {
                total += minOf((clusterEnd - clusterStart) / 60.0, clusterSum)
            }
        }
        for (r in rows.sortedWith(compareBy({ it.startTs }, { it.endTs }))) {
            if (clusterEnd == Long.MIN_VALUE || r.startTs >= clusterEnd) {
                close()
                clusterStart = r.startTs
                clusterEnd = r.endTs
                clusterSum = r.minutes
            } else {
                clusterEnd = maxOf(clusterEnd, r.endTs)
                clusterSum += r.minutes
            }
        }
        close()
        return total
    }

    private const val MIN_PER_DAY = 24 * 60
}
