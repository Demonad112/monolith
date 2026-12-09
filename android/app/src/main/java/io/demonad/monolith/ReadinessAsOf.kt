package io.demonad.monolith

import com.noop.analytics.ReadinessEngine
import com.noop.data.DailyMetric

/**
 * [ReadinessEngine.evaluate] as it read on [day]. The engine's ACWR and monotony take the last 7 and 28
 * load values of whatever list they are given, so a list that holds days after [day] makes a past day
 * report today's training load. Upstream only evaluates the newest scored day, where nothing comes
 * after it. MONOLITH also reads past days (the Today day strip, the Phase Space trajectory), so every
 * MONOLITH caller goes through here: rows after [day] are dropped, and the engine stays the one ACWR
 * resolver.
 */
object ReadinessAsOf {
    fun evaluate(days: List<DailyMetric>, day: String): ReadinessEngine.Readiness =
        ReadinessEngine.evaluate(days.filter { it.day <= day }, today = day)
}
