package io.demonad.monolith.trace

import android.content.Context
import com.noop.analytics.StrainScorer
import com.noop.data.DailyMetric
import com.noop.data.HrSample
import com.noop.ui.NoopPrefs
import com.noop.ui.ProfileStore
import java.time.LocalDate
import java.time.ZoneId

/**
 * Effort for one day with the daily pass's parameters (AnalyticsEngine: HR-max override else Tanaka from
 * age, the day's resting HR else the default, the Effort method and sex from settings), over the calendar
 * day `[local midnight, +24 h)` clamped to now. The same parameter resolution as Today's live recompute.
 * The daily pass reads heart rate through its own owner resolution, so this can differ from a stored
 * value; the drawer compares the two and says so when they disagree.
 */
object EffortRecompute {
    suspend fun forDay(
        context: Context,
        day: DailyMetric,
        readHr: suspend (fromSec: Long, toSec: Long) -> List<HrSample>,
    ): Pair<Double?, String?> {
        val profile = ProfileStore.from(context)
        val start = LocalDate.parse(day.day).atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
        val end = minOf(start + 86_400L, System.currentTimeMillis() / 1000)
        val hr = runCatching { readHr(start, end) }.getOrDefault(emptyList())
        val maxHr = profile.hrMaxOverride.takeIf { it > 0 }?.toDouble()
            ?: if (profile.age > 0) StrainScorer.tanakaHRmax(profile.age.toDouble()) else null
        return LoadHrvTrace.effort(
            hr = hr,
            maxHR = maxHr,
            restingHR = day.restingHr?.toDouble() ?: StrainScorer.defaultRestingHR,
            method = NoopPrefs.effortMethod(context),
            sex = profile.sex,
            day = day.day,
        )
    }
}
