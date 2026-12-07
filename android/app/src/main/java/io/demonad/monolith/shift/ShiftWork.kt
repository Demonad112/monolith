package io.demonad.monolith.shift

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.noop.analytics.CircadianEngine

/**
 * Shift-work mode (MONOLITH Phase 5): rotating shifts as a first-class setting.
 *
 * Two upstream pieces do the work. Days already follow sleep onset when upstream's Daily cycle is set
 * to "Sleep" (DayCycleMode.SLEEP_ONSET, upstream's default), so a 08:00–15:00 day sleep belongs to
 * the shift it followed. And CircadianEngine.planShift, which upstream ships but never puts on screen,
 * steps sleep and light timing from the current schedule to the next one. This file only turns two
 * clock times into the signed shift planShift takes.
 *
 * Shift-work mode does NOT change the day cycle itself: the Daily cycle card stays the one place that
 * setting is shown and changed. The mode reports when that setting works against it.
 */
object ShiftWork {
    /**
     * The signed clock shift from sleeping at [currentSleepHour] to sleeping at [targetSleepHour], the
     * short way round, in planShift's convention: POSITIVE = advance (earlier), NEGATIVE = delay (later).
     * A move of exactly 12 h is taken as a delay, the direction the body clock adapts to more easily.
     */
    fun signedShiftHours(currentSleepHour: Double, targetSleepHour: Double): Double {
        var later = (targetSleepHour - currentSleepHour) % 24.0
        if (later < 0) later += 24.0          // 0 ..< 24 hours later
        return if (later <= 12.0) -later else 24.0 - later
    }

    fun plan(currentSleepHour: Double, sleepLengthHours: Double, targetSleepHour: Double): CircadianEngine.JetLagPlan =
        CircadianEngine.planShift(
            shiftHours = signedShiftHours(currentSleepHour, targetSleepHour),
            currentSleepHour = currentSleepHour,
            currentWakeHour = (currentSleepHour + sleepLengthHours) % 24.0,
        )

    /** "07:30" for 7.5. */
    fun clock(hour: Double): String {
        val totalMin = Math.round(((hour % 24.0 + 24.0) % 24.0) * 60.0).toInt() % (24 * 60)
        return "%02d:%02d".format(totalMin / 60, totalMin % 60)
    }
}

/** Device-local prefs in `noop_prefs`, mirrored in snapshot state. Times are hours of day, 0.5 h steps. */
object ShiftWorkPrefs {
    private const val FILE = "noop_prefs"
    private const val K_ON = "monolith.shiftWork"
    private const val K_CUR = "monolith.shiftWork.currentSleep"
    private const val K_LEN = "monolith.shiftWork.sleepLength"
    private const val K_TGT = "monolith.shiftWork.targetSleep"

    var enabled by mutableStateOf(false); private set
    var currentSleepHour by mutableStateOf(23.0); private set
    var sleepLengthHours by mutableStateOf(7.5); private set
    var targetSleepHour by mutableStateOf(8.0); private set

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val p = prefs(ctx)
        enabled = p.getBoolean(K_ON, false)
        currentSleepHour = p.getFloat(K_CUR, 23f).toDouble()
        sleepLengthHours = p.getFloat(K_LEN, 7.5f).toDouble()
        targetSleepHour = p.getFloat(K_TGT, 8f).toDouble()
    }

    fun setEnabled(ctx: Context, v: Boolean) { enabled = v; prefs(ctx).edit().putBoolean(K_ON, v).apply() }

    fun setCurrentSleep(ctx: Context, h: Double) {
        currentSleepHour = wrap(h); prefs(ctx).edit().putFloat(K_CUR, currentSleepHour.toFloat()).apply()
    }

    fun setSleepLength(ctx: Context, h: Double) {
        sleepLengthHours = h.coerceIn(3.0, 12.0); prefs(ctx).edit().putFloat(K_LEN, sleepLengthHours.toFloat()).apply()
    }

    fun setTargetSleep(ctx: Context, h: Double) {
        targetSleepHour = wrap(h); prefs(ctx).edit().putFloat(K_TGT, targetSleepHour.toFloat()).apply()
    }

    private fun wrap(h: Double) = ((h % 24.0) + 24.0) % 24.0
}
