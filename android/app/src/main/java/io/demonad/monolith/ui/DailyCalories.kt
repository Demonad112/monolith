package io.demonad.monolith.ui

import com.noop.ui.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Per-day calories for the MONOLITH Today tile, on upstream's #616 rule (the full dashboard's
 * `caloriesByDay`): the phone's imported active kcal first (Apple Health export, then Health Connect),
 * NOOP's on-device HR estimate only for days the phone didn't cover. Without this the tile read the HR
 * estimate alone and showed "--" on days Health Connect had a value.
 */
object DailyCalories {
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

    suspend fun load(vm: AppViewModel): Map<String, Reading> = withContext(Dispatchers.IO) {
        runCatching {
            val onDevice = vm.repo.resolvedSeries("active_kcal", "my-whoop", "0000-00-00", "9999-99-99",
                strapDeviceId = vm.activeStrapId).points.associate { it.day to it.value }
            suspend fun imported(deviceId: String) =
                vm.repo.appleDaily(deviceId, "0000-01-01", "9999-12-31").map { it.day to it.activeKcal }
            merge(onDevice, listOf(
                Source.APPLE_HEALTH to imported("apple-health"),
                Source.HEALTH_CONNECT to imported("health-connect"),
            ))
        }.getOrDefault(emptyMap())
    }
}
