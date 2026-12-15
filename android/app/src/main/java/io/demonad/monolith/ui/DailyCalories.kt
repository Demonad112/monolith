package io.demonad.monolith.ui

import com.noop.ui.AppViewModel
import com.noop.ui.CaloriesResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Per-day calories for the MONOLITH Today tile: upstream's #616 rule via the shared
 * [CaloriesResolver] (X4), so the tile and upstream Today can't drift. Off the main thread, empty on error.
 */
object DailyCalories {
    suspend fun load(vm: AppViewModel): Map<String, CaloriesResolver.Reading> = withContext(Dispatchers.IO) {
        runCatching { CaloriesResolver.byDay(vm.repo, vm.activeStrapId) }.getOrDefault(emptyMap())
    }
}
