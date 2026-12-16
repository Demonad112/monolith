package io.demonad.monolith.lab

import com.noop.analytics.ChargeBaselines
import com.noop.analytics.HrvAnalyzer
import com.noop.analytics.StrainScorer
import com.noop.ingest.HealthConnectImporter
import io.demonad.monolith.automation.TaskerBridge
import io.demonad.monolith.weather.WeatherPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.lang.reflect.Modifier

/**
 * R1a: every opt-in switch MONOLITH ships reads `false` on a fresh `noop_prefs`, both as the stored
 * default and as the loaded state, and leaves the upstream hooks at their upstream values. Closes the
 * R1 decision table's pin gap (B3 `causalAlarm`, C5 `cvhrScreen`, E1 `outboundDoubleTap`, E1 inbound
 * pref default). A flip at R1 changes the default and this test in the same PR.
 */
@RunWith(RobolectricTestRunner::class)
class OptInDefaultsTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("noop_prefs", 0)

    /** The 7 `monolith.lab.*` switches. `quietHrrHistory` is B1's storage string, not a switch. */
    private val labSwitchKeys = setOf(
        MonolithLab.KEY_PERSONAL_QUIET_LOAD,
        MonolithLab.KEY_LIPPONEN_RR,
        MonolithLab.KEY_CAUSAL_ALARM,
        MonolithLab.KEY_CVHR_SCREEN,
        MonolithLab.KEY_HRV_SWS,
        MonolithLab.KEY_OWN_ONLY_CHARGE_BASELINE,
        MonolithLab.KEY_HC_SLEEP_GUARD,
    )

    private val otherSwitchKeys = setOf(
        WeatherPrefs.KEY_ENABLED,
        TaskerBridge.KEY_INBOUND,
        TaskerBridge.KEY_OUTBOUND,
    )

    @Before
    fun freshInstall() {
        // Turn everything ON first so a load that kept stale in-memory state would fail below.
        MonolithLab.setPersonalQuietLoad(context, true)
        MonolithLab.setLipponenRr(context, true)
        MonolithLab.setCausalAlarm(context, true)
        MonolithLab.setCvhrScreen(context, true)
        MonolithLab.setHrvSws(context, true)
        MonolithLab.setOwnOnlyChargeBaseline(context, true)
        MonolithLab.setHcSleepGuard(context, true)
        WeatherPrefs.setEnabled(context, true)
        TaskerBridge.setInbound(context, true)
        TaskerBridge.setOutbound(context, true)

        prefs.edit().clear().commit()
        MonolithLab.load(context)
        WeatherPrefs.load(context)
        TaskerBridge.load(context)
    }

    @After
    fun leaveClean() {
        prefs.edit().clear().commit()
        MonolithLab.load(context)
        WeatherPrefs.load(context)
        TaskerBridge.load(context)
    }

    @Test
    fun `MonolithLab declares exactly the seven pinned switches`() {
        val declared = MonolithLab::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .mapNotNull { f -> f.isAccessible = true; f.get(null) as? String }
            .filter { it.startsWith("monolith.lab.") && it != "monolith.lab.quietHrrHistory" }
            .toSet()
        // A new switch must be added here (and to the R1 table) with its default pinned.
        assertEquals(labSwitchKeys, declared)
    }

    @Test
    fun `every opt-in key reads false on a fresh noop_prefs`() {
        for (key in labSwitchKeys + otherSwitchKeys) {
            assertFalse("$key stored", prefs.contains(key))
            assertFalse("$key default", prefs.getBoolean(key, false))
        }
        assertFalse(WeatherPrefs.DEFAULT_ENABLED)
    }

    @Test
    fun `MonolithLab loads every switch off`() {
        assertFalse("B1 personalQuietLoad", MonolithLab.personalQuietLoad)
        assertFalse("B2 lipponenRr", MonolithLab.lipponenRr)
        assertFalse("B3 causalAlarm", MonolithLab.causalAlarm)
        assertFalse("C5 cvhrScreen", MonolithLab.cvhrScreen)
        assertFalse("F1 hrvSws", MonolithLab.hrvSws)
        assertFalse("Y1 ownOnlyChargeBaseline", MonolithLab.ownOnlyChargeBaseline)
        assertFalse("Y5 hcSleepGuard", MonolithLab.hcSleepGuard)
    }

    @Test
    fun `all-off load leaves the upstream hooks at upstream values`() {
        assertNull(MonolithLab.quietHook)
        assertNull(MonolithLab.lipponenCleaner)
        assertNull(StrainScorer.dailyBanisterHook)
        assertNull(HrvAnalyzer.windowCleaner)
        assertNull(HrvAnalyzer.nightlyHook)
        assertTrue(ChargeBaselines.seedFromImport)
        assertNull(HealthConnectImporter.sleepGuard)
    }

    @Test
    fun `weather and Tasker bridge load off`() {
        assertFalse("E2 weather", WeatherPrefs.enabled)
        assertFalse("E1 inboundBuzz", TaskerBridge.inboundEnabled)
        assertFalse("E1 outboundDoubleTap", TaskerBridge.outboundEnabled)
        assertEquals("", TaskerBridge.token)
    }
}
