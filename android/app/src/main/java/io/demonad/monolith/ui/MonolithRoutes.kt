package io.demonad.monolith.ui

/** Upstream routes the MONOLITH tabs link into. Strings match `Destination.route` in AppRoot. */
object MonolithRoutes {
    /** Upstream's Today dashboard, kept whole as the "full dashboard" drill-in. */
    const val TODAY_FULL = "today"
    const val SLEEP_FULL = "sleep"
    const val LIVE_FULL = "live"
    const val COACH_FULL = "coach"
    const val STRESS = "stress"
    const val HEALTH = "health"
    const val HYDRATION = "hydration"
    const val VITAL_SIGNS = "vital_signs"
    const val WORKOUTS = "workouts"
    /** The Protocol Log (upstream's journal) is hosted on the Insights page. */
    const val PROTOCOL_LOG = "insights"
    const val ALARMS = "smart_alarm"
    const val DEVICES = "devices"
    const val BREATHE = "breathe"
    const val MORE = "more"
    const val SETTINGS = "settings"
}
