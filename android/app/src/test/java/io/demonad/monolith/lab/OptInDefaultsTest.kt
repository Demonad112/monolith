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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.lang.reflect.Modifier

/**
 * R1a: every opt-in switch MONOLITH ships has a pinned default on a fresh `noop_prefs`, both as the stored
 * default and as the loaded state, and the hooks it installs. Closes the R1 decision table's pin gap (B3
 * `causalAlarm`, C5 `cvhrScreen`, E1 `outboundDoubleTap`, E1 inbound pref default). A flip changes the
 * default and this test in the same PR.
 *
 * R1b flipped Y1 `ownOnlyChargeBaseline` and Y5 `hcSleepGuard` to default ON (STATE "R1 decision table").
 * Every other switch stays off. Turning both off still leaves every upstream hook at its upstream value.
 */
@RunWith(RobolectricTestRunner::class)
class OptInDefaultsTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("noop_prefs", 0)

    /** The 5 default-off `monolith.lab.*` switches. `quietHrrHistory` is B1's storage string, not a switch. */
    private val labOffKeys = setOf(
        MonolithLab.KEY_PERSONAL_QUIET_LOAD,
        MonolithLab.KEY_LIPPONEN_RR,
        MonolithLab.KEY_CAUSAL_ALARM,
        MonolithLab.KEY_CVHR_SCREEN,
        MonolithLab.KEY_HRV_SWS,
    )

    /** R1b: the 2 default-on `monolith.lab.*` switches. */
    private val labOnKeys = setOf(
        MonolithLab.KEY_OWN_ONLY_CHARGE_BASELINE,
        MonolithLab.KEY_HC_SLEEP_GUARD,
    )

    private val labSwitchKeys = labOffKeys + labOnKeys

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
        WeatherPrefs.load(context)
        TaskerBridge.load(context)
        // Leave the process-wide hooks at upstream values for other tests in this JVM (Y1/Y5 now load ON).
        MonolithLab.setOwnOnlyChargeBaseline(context, false)
        MonolithLab.setHcSleepGuard(context, false)
        MonolithLab.setPersonalQuietLoad(context, false)
        MonolithLab.setLipponenRr(context, false)
        MonolithLab.setHrvSws(context, false)
        prefs.edit().clear().commit()
    }

    private fun turnOffY1Y5() {
        MonolithLab.setOwnOnlyChargeBaseline(context, false)
        MonolithLab.setHcSleepGuard(context, false)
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
    fun `no opt-in key is stored on a fresh noop_prefs`() {
        for (key in labSwitchKeys + otherSwitchKeys) {
            assertFalse("$key stored", prefs.contains(key))
        }
        assertFalse(WeatherPrefs.DEFAULT_ENABLED)
        assertTrue(MonolithLab.DEFAULT_OWN_ONLY_CHARGE_BASELINE)
        assertTrue(MonolithLab.DEFAULT_HC_SLEEP_GUARD)
    }

    @Test
    fun `MonolithLab loads Y1 and Y5 on and every other switch off`() {
        assertFalse("B1 personalQuietLoad", MonolithLab.personalQuietLoad)
        assertFalse("B2 lipponenRr", MonolithLab.lipponenRr)
        assertFalse("B3 causalAlarm", MonolithLab.causalAlarm)
        assertFalse("C5 cvhrScreen", MonolithLab.cvhrScreen)
        assertFalse("F1 hrvSws", MonolithLab.hrvSws)
        assertTrue("Y1 ownOnlyChargeBaseline", MonolithLab.ownOnlyChargeBaseline)
        assertTrue("Y5 hcSleepGuard", MonolithLab.hcSleepGuard)
    }

    @Test
    fun `default load installs only the Y1 and Y5 hooks`() {
        assertNull(MonolithLab.quietHook)
        assertNull(MonolithLab.lipponenCleaner)
        assertNull(StrainScorer.dailyBanisterHook)
        assertNull(HrvAnalyzer.windowCleaner)
        assertNull(HrvAnalyzer.nightlyHook)
        assertFalse(ChargeBaselines.seedFromImport)
        assertNotNull(HealthConnectImporter.sleepGuard)
    }

    @Test
    fun `default load moves the G1 pass snapshot to ownbase so an update re-scores once`() {
        val mode = HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS)
        assertTrue(mode.ownOnlyCharge)
        assertEquals("whole+ownbase", mode.cacheKey)
        assertEquals("fp|nightly-hrv-v2:whole+ownbase", mode.watermark("fp"))
        // Differs from the pre-R1b all-off watermark, so the first pass after the update re-scores.
        assertNotEquals(HrvAnalyzer.NightlyHrvMode(false, null).watermark("fp"), mode.watermark("fp"))
        // Stable across loads: no re-score loop.
        MonolithLab.load(context)
        assertEquals(mode, HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS))
    }

    @Test
    fun `turning Y1 and Y5 off is stored and survives a reload`() {
        turnOffY1Y5()
        MonolithLab.load(context)
        assertFalse(prefs.getBoolean(MonolithLab.KEY_OWN_ONLY_CHARGE_BASELINE, true))
        assertFalse(prefs.getBoolean(MonolithLab.KEY_HC_SLEEP_GUARD, true))
        assertFalse(MonolithLab.ownOnlyChargeBaseline)
        assertFalse(MonolithLab.hcSleepGuard)
    }

    @Test
    fun `all-off load leaves the upstream hooks at upstream values`() {
        turnOffY1Y5()
        MonolithLab.load(context)
        assertNull(MonolithLab.quietHook)
        assertNull(MonolithLab.lipponenCleaner)
        assertNull(StrainScorer.dailyBanisterHook)
        assertNull(HrvAnalyzer.windowCleaner)
        assertNull(HrvAnalyzer.nightlyHook)
        assertTrue(ChargeBaselines.seedFromImport)
        assertNull(HealthConnectImporter.sleepGuard)
        assertEquals(
            HrvAnalyzer.NightlyHrvMode(false, null),
            HrvAnalyzer.NightlyHrvMode.current(false, StrainScorer.Method.EDWARDS),
        )
    }

    @Test
    fun `weather and Tasker bridge load off`() {
        assertFalse("E2 weather", WeatherPrefs.enabled)
        assertFalse("E1 inboundBuzz", TaskerBridge.inboundEnabled)
        assertFalse("E1 outboundDoubleTap", TaskerBridge.outboundEnabled)
        assertEquals("", TaskerBridge.token)
    }
}
