package io.demonad.monolith.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noop.analytics.StrainScorer
import com.noop.data.DailyMetric
import com.noop.ui.AppViewModel
import com.noop.ui.NoopPrefs
import com.noop.ui.ProfileStore
import com.noop.ui.activeDayCycleStart
import java.time.LocalDate
import java.time.ZoneId

/**
 * The ONE Systemic Load resolver for the MONOLITH tabs (Today and Live), so the two cannot show different
 * loads for the same day. It follows upstream's live-Effort rule (#402/#1001): when [isToday], today's raw
 * HR integrated over the active day window with the daily pass's parameters, never below the stored daily
 * value ([StrainScorer.effectiveEffort]); any other day reads the stored value. Same rule as upstream's
 * Today ring.
 */
@Composable
fun rememberSystemicLoad(vm: AppViewModel, day: DailyMetric?, isToday: Boolean): Double? {
    val context = LocalContext.current
    val activeDayCycle by vm.activeDayCycle.collectAsStateWithLifecycle()
    val profile = remember { ProfileStore.from(context) }
    val dayCycleMode = NoopPrefs.dayCycleMode(context)
    var live by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(day?.day, isToday, activeDayCycle, dayCycleMode) {
        live = if (isToday && day != null) {
            val zone = ZoneId.systemDefault()
            val now = System.currentTimeMillis() / 1000
            val start = activeDayCycleStart(
                mode = dayCycleMode,
                confirmedOrSyntheticOnset = activeDayCycle?.onsetTs,
                calendarStart = LocalDate.now().atStartOfDay(zone).toEpochSecond(),
            )
            val hr = runCatching { vm.repo.hrSamplesUnion(vm.activeStrapId, start, now) }.getOrDefault(emptyList())
            val maxHr = profile.hrMaxOverride.takeIf { it > 0 }?.toDouble()
                ?: if (profile.age > 0) StrainScorer.tanakaHRmax(profile.age.toDouble()) else null
            StrainScorer.strain(
                hr = hr, maxHR = maxHr,
                restingHR = day.restingHr?.toDouble() ?: StrainScorer.defaultRestingHR,
                method = NoopPrefs.effortMethod(context), sex = profile.sex,
                banisterHook = StrainScorer.dailyBanisterHook, // B1 Lab hook; null unless enabled
            )
        } else null
    }
    return StrainScorer.effectiveEffort(live = if (isToday) live else null, stored = day?.strain)
}
