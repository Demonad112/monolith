package com.noop.ui

import com.noop.data.WhoopRepository

/**
 * #616: ONE calorie definition across the Today card, the Key-Metrics tile and the detail. Resolved per day,
 * IMPORTED-FIRST (the phone's Apple Health export, then Health Connect `activeKcal`), falling back to NOOP's
 * on-device HR estimate (`active_kcal` / `activeKcalEst`) only for days the phone didn't cover. A zero or
 * missing imported value is "not covered".
 *
 * MONOLITH (X4): extracted verbatim from `TodayScreen`'s `caloriesByDay` block so upstream Today and the
 * MONOLITH Today tile share it; the only addition is the per-day [Source] the MONOLITH tile names.
 */
object CaloriesResolver {
    enum class Source { APPLE_HEALTH, HEALTH_CONNECT, STRAP_ESTIMATE }

    data class Reading(val kcal: Double, val source: Source)

    /** [imported] is in priority order; a day's first positive imported value wins, else the on-device value. */
    fun merge(
        onDevice: Map<String, Double>,
        imported: List<Pair<Source, List<Pair<String, Double?>>>>,
    ): Map<String, Reading> {
        val phone = LinkedHashMap<String, Reading>()
        for ((source, rows) in imported) {
            for ((day, kcal) in rows) {
                if (kcal != null && kcal > 0) phone.putIfAbsent(day, Reading(kcal, source))
            }
        }
        return (onDevice.keys + phone.keys).mapNotNull { day ->
            (phone[day] ?: onDevice[day]?.let { Reading(it, Source.STRAP_ESTIMATE) })?.let { day to it }
        }.toMap()
    }

    /** Every day the repo has calories for. Throws what the repo throws; callers keep their own fallback. */
    suspend fun byDay(repo: WhoopRepository, strapDeviceId: String): Map<String, Reading> {
        val onDevice = repo.resolvedSeries("active_kcal", "my-whoop", "0000-00-00", "9999-99-99",
            strapDeviceId = strapDeviceId).points.associate { it.day to it.value }
        suspend fun imported(deviceId: String) =
            repo.appleDaily(deviceId, "0000-01-01", "9999-12-31").map { it.day to it.activeKcal }
        return merge(onDevice, listOf(
            Source.APPLE_HEALTH to imported("apple-health"),
            Source.HEALTH_CONNECT to imported("health-connect"),
        ))
    }
}
