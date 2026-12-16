package io.demonad.monolith.lab

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.noop.analytics.ChargeBaselines
import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.StrainScorer
import com.noop.ingest.HealthConnectImporter
import io.demonad.monolith.ingest.HcSleepGuard
import io.demonad.monolith.analytics.HrvSws
import io.demonad.monolith.analytics.LipponenCleaner
import com.noop.ui.NoopPrefs
import io.demonad.monolith.analytics.PersonalQuietHook
import io.demonad.monolith.analytics.QuietHrrStore
import java.time.LocalDate
import java.time.ZoneId

/**
 * MONOLITH Lab: scoring upgrades behind `monolith.lab.*` keys in `noop_prefs`, default OFF except Y1
 * (`ownOnlyChargeBaseline`) and Y5 (`hcSleepGuard`), flipped ON in R1b (STATE "R1 decision table"); their
 * Settings switches still turn them off. The upstream hooks keep their upstream defaults; only [load] installs
 * the Y1/Y5 values. Not in the `.noopbak` whitelist. Loaded once per process from `NoopApplication.onCreate`, so the daily
 * pass in the BLE service sees the same switches as the screens.
 */
object MonolithLab {
    const val KEY_PERSONAL_QUIET_LOAD = "monolith.lab.personalQuietLoad"
    const val KEY_LIPPONEN_RR = "monolith.lab.lipponenRr"
    const val KEY_CAUSAL_ALARM = "monolith.lab.causalAlarm"
    const val KEY_CVHR_SCREEN = "monolith.lab.cvhrScreen"
    const val KEY_HRV_SWS = "monolith.lab.hrvSws"
    const val KEY_OWN_ONLY_CHARGE_BASELINE = "monolith.lab.ownOnlyChargeBaseline"
    const val KEY_HC_SLEEP_GUARD = "monolith.lab.hcSleepGuard"

    /** R1b: default ON (evidence: the 2026-12-15 and Dec 16 backups, STATE "R1 decision table"). */
    const val DEFAULT_OWN_ONLY_CHARGE_BASELINE = true
    const val DEFAULT_HC_SLEEP_GUARD = true
    private const val KEY_QUIET_HISTORY = "monolith.lab.quietHrrHistory"
    private const val HISTORY_KEEP_DAYS = 60L

    var personalQuietLoad by mutableStateOf(false)
        private set

    var lipponenRr by mutableStateOf(false)
        private set

    /** F1: nightly HRV from SWS windows (pooled fallback). Applies on the next analysis pass. */
    var hrvSws by mutableStateOf(false)
        private set

    fun setHrvSws(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        hrvSws = on
        NoopPrefs.of(app).edit().putBoolean(KEY_HRV_SWS, on).apply()
        install(app)
    }

    /**
     * Y1: Charge baselines from own nights only (no imported seed). Installs
     * [ChargeBaselines.seedFromImport] = false; joins the pass snapshot, so the next pass re-scores.
     */
    var ownOnlyChargeBaseline by mutableStateOf(false)
        private set

    fun setOwnOnlyChargeBaseline(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        ownOnlyChargeBaseline = on
        NoopPrefs.of(app).edit().putBoolean(KEY_OWN_ONLY_CHARGE_BASELINE, on).apply()
        install(app)
    }

    /** Y5: Health Connect sleep without schedule records or double counting. Applies from the next import. */
    var hcSleepGuard by mutableStateOf(false)
        private set

    fun setHcSleepGuard(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        hcSleepGuard = on
        NoopPrefs.of(app).edit().putBoolean(KEY_HC_SLEEP_GUARD, on).apply()
        install(app)
    }

    /** Read live by `alarm/CausalAlarmRunner` each 30 s tick, so no reinstall is needed. */
    var causalAlarm by mutableStateOf(false)
        private set

    fun setCausalAlarm(ctx: Context, on: Boolean) {
        causalAlarm = on
        NoopPrefs.of(ctx.applicationContext).edit().putBoolean(KEY_CAUSAL_ALARM, on).apply()
    }

    /** C5: shows the CVHR card on the Sleep tab. Display only; nothing is stored or rescored. */
    var cvhrScreen by mutableStateOf(false)
        private set

    fun setCvhrScreen(ctx: Context, on: Boolean) {
        cvhrScreen = on
        NoopPrefs.of(ctx.applicationContext).edit().putBoolean(KEY_CVHR_SCREEN, on).apply()
    }

    /** The installed RR window cleaner while [lipponenRr] is on, else null. */
    @Volatile
    var lipponenCleaner: LipponenCleaner? = null
        private set

    fun setLipponenRr(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        lipponenRr = on
        NoopPrefs.of(app).edit().putBoolean(KEY_LIPPONEN_RR, on).apply()
        install(app)
    }

    /** The installed hook while [personalQuietLoad] is on, else null. */
    @Volatile
    var quietHook: PersonalQuietHook? = null
        private set

    fun load(ctx: Context) {
        val app = ctx.applicationContext
        personalQuietLoad = NoopPrefs.of(app).getBoolean(KEY_PERSONAL_QUIET_LOAD, false)
        lipponenRr = NoopPrefs.of(app).getBoolean(KEY_LIPPONEN_RR, false)
        causalAlarm = NoopPrefs.of(app).getBoolean(KEY_CAUSAL_ALARM, false)
        hrvSws = NoopPrefs.of(app).getBoolean(KEY_HRV_SWS, false)
        cvhrScreen = NoopPrefs.of(app).getBoolean(KEY_CVHR_SCREEN, false)
        ownOnlyChargeBaseline = NoopPrefs.of(app).getBoolean(KEY_OWN_ONLY_CHARGE_BASELINE, DEFAULT_OWN_ONLY_CHARGE_BASELINE)
        hcSleepGuard = NoopPrefs.of(app).getBoolean(KEY_HC_SLEEP_GUARD, DEFAULT_HC_SLEEP_GUARD)
        install(app)
    }

    fun setPersonalQuietLoad(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        personalQuietLoad = on
        NoopPrefs.of(app).edit().putBoolean(KEY_PERSONAL_QUIET_LOAD, on).apply()
        install(app)
    }

    private fun install(app: Context) {
        val hook = if (personalQuietLoad) quietHook ?: PersonalQuietHook(PrefsQuietStore(app), ZoneId.systemDefault()) else null
        quietHook = hook
        StrainScorer.dailyBanisterHook = hook
        val cleaner = if (lipponenRr) lipponenCleaner ?: LipponenCleaner(ZoneId.systemDefault()) else null
        lipponenCleaner = cleaner
        HrvAnalyzer.windowCleaner = cleaner
        HrvAnalyzer.nightlyHook = if (hrvSws) HrvSws.Hook() else null
        ChargeBaselines.seedFromImport = !ownOnlyChargeBaseline
        HealthConnectImporter.sleepGuard = if (hcSleepGuard) HC_SLEEP_GUARD else null
    }

    private val HC_SLEEP_GUARD = HealthConnectImporter.SleepGuard { records ->
        HcSleepGuard.apply(records).let { it.minutesByDay to it.keptIndices }
    }

    /** `day=value;day=value`, trimmed to the last [HISTORY_KEEP_DAYS] days on every write. */
    private class PrefsQuietStore(private val app: Context) : QuietHrrStore {
        override fun all(): Map<String, Double> = decode(NoopPrefs.of(app).getString(KEY_QUIET_HISTORY, null))

        @Synchronized
        override fun put(day: String, value: Double?) {
            val m = all().toMutableMap()
            if (value == null) m.remove(day) else m[day] = value
            val cutoff = LocalDate.now().minusDays(HISTORY_KEEP_DAYS).toString()
            NoopPrefs.of(app).edit().putString(KEY_QUIET_HISTORY, encode(m.filterKeys { it >= cutoff })).apply()
        }
    }

    internal fun encode(m: Map<String, Double>): String =
        m.toSortedMap().entries.joinToString(";") { "${it.key}=${it.value}" }

    internal fun decode(s: String?): Map<String, Double> =
        s.orEmpty().split(';').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null else part.substring(eq + 1).toDoubleOrNull()?.let { part.substring(0, eq) to it }
        }.toMap()
}
